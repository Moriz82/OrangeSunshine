package moriz.orangesunshine.fabric.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.fabric.clienttest.PlaytestDrugs.State;
import moriz.orangesunshine.fabric.clienttest.PlaytestDrugs.Tier;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import org.lwjgl.glfw.GLFW;

/**
 * Client playtest against a dedicated server in the same JVM (Plan 1b Task 4): the drug state
 * syncs to the client, survives a reconnect, and follows the death and End rule after a respawn
 * with no client desync (Plan 1b Review Focus 2). {@code results.json} and the screenshots go to
 * {@code build/playtest/fabric-client-ds/}.
 *
 * <p>The rule (controller ruling P8, no config key exists yet): a player who respawns after death
 * starts with no drugs, and a player who leaves the End keeps them
 * ({@code DrugProperties.copyFrom}). {@code deathClearsOrKeepsDrugsPerConfig} checks both on the
 * server and checks that the client's {@code DrugProperties} matches the server afterwards.
 */
public class DedicatedServerPlaytest implements FabricClientGameTest {
    private static final String SUITE = "fabric-client-ds";
    /** Checks that fail because of a known finding (docs/playtest-findings.md), mapped to that finding. */
    private static final Map<String, String> KNOWN_GAPS = Map.of();

    /** Plan 1b: the client's drug state matches the server within 40 ticks. */
    private static final int SYNC_TICKS = 40;
    /** Ticks for a dimension change, the credits or the death screen. */
    private static final int SCREEN_TICKS = 600;
    /** The death screen enables its buttons after 20 ticks. */
    private static final int DEATH_SCREEN_BUTTON_DELAY = 20;
    /** The client must still match the server this many ticks after the respawn. */
    private static final int HOLD_TICKS = 20;
    /** How much of the LSD dose may decay while the test runs (0.00009 per tick, so about 550 ticks). */
    private static final double DOSE_DECAY_ALLOWANCE = 0.05;
    /** An exit portal on an obsidian floor in the End, away from the main island's centre. */
    private static final BlockPos END_EXIT = new BlockPos(100, 50, 0);

    @Override
    public void runTest(ClientGameTestContext context) {
        PlaytestResults results = new PlaytestResults(SUITE, KNOWN_GAPS);
        try (TestDedicatedServerContext server = context.worldBuilder().createServer()) {
            State beforeDisconnect;
            try (TestServerConnection connection = server.connect()) {
                connection.getClientWorld().waitForChunksRender();
                results.run("syncs", () -> syncs(context, server, results));
                beforeDisconnect = serverState(server, DrugType.LSD);
            }
            try (TestServerConnection connection = server.connect()) {
                connection.getClientWorld().waitForChunksRender();
                results.run("reconnectResumes", () -> reconnectResumes(context, server, results, beforeDisconnect));
                results.run("deathClearsOrKeepsDrugsPerConfig", () -> deathClearsOrKeepsDrugsPerConfig(context, server, results));
            }
        } catch (RuntimeException | AssertionError e) {
            results.record("run_completes", List.of("the playtest stopped: " + e));
            throw e;
        } finally {
            results.finish();
        }
    }

    /** The server doses the player with LSD at the common tier, and the client state matches within 40 ticks. */
    private static List<String> syncs(ClientGameTestContext context, TestDedicatedServerContext server, PlaytestResults results) {
        server.runCommand(PlaytestDrugs.setCommand("@a", DrugType.LSD, Tier.COMMON.value));
        int ticks = waitUntilClientMatches(context, server, "the client's LSD dose matches the server",
                () -> serverState(server, DrugType.LSD).dose() > 0);
        OrangeSunshine.LOGGER.info("[playtest] syncs: client matched the server after {} ticks, server LSD {}", ticks, serverState(server, DrugType.LSD));
        context.waitTicks(SYNC_TICKS);
        return Screenshots.take(context, results.dir(), "ds_lsd_common").luminanceProblems();
    }

    /**
     * After a disconnect and a new connection, the server still has the dose it had before, and
     * the client gets it back and shows the effects (its active value rises again).
     */
    private static List<String> reconnectResumes(ClientGameTestContext context, TestDedicatedServerContext server, PlaytestResults results, State before) {
        List<String> problems = new ArrayList<>();
        State after = serverState(server, DrugType.LSD);
        if (before.dose() <= 0) {
            problems.add("no LSD dose before the disconnect (" + before + ")");
        }
        if (Math.abs(after.dose() - before.dose()) > PlaytestDrugs.DOSE_TOLERANCE) {
            problems.add("the server's LSD dose changed over the reconnect: before " + before + ", after " + after);
        }
        int ticks = waitUntilClientMatches(context, server, "the client's drug state matches the server after the reconnect",
                () -> clientState(context, DrugType.LSD).active() > 0);
        OrangeSunshine.LOGGER.info("[playtest] reconnectResumes: client matched after {} ticks: server {}, client {}",
                ticks, serverState(server, DrugType.LSD), clientState(context, DrugType.LSD));
        problems.addAll(Screenshots.take(context, results.dir(), "ds_lsd_reconnected").luminanceProblems());
        return problems;
    }

    /**
     * Leaving the End keeps the drugs, and a respawn after death starts with none (ruling P8).
     * After each respawn the client's drug state must match the server and keep matching.
     */
    private static List<String> deathClearsOrKeepsDrugsPerConfig(ClientGameTestContext context, TestDedicatedServerContext server, PlaytestResults results) {
        List<String> problems = new ArrayList<>();

        // Leave the End through the exit portal: the credits roll, closing them respawns the
        // player with all data kept (PlayerList.respawn with keepAllPlayerData).
        State beforeEnd = serverState(server, DrugType.LSD);
        server.runOnServer(minecraftServer -> {
            ServerLevel end = minecraftServer.getLevel(Level.END);
            for (BlockPos pos : BlockPos.betweenClosed(END_EXIT.offset(-2, -1, -2), END_EXIT.offset(2, 2, 2))) {
                end.setBlock(pos, pos.getY() < END_EXIT.getY() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            ServerPlayer player = onlyPlayer(minecraftServer);
            player.teleportTo(end, END_EXIT.getX() + 0.5, END_EXIT.getY(), END_EXIT.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
        });
        context.waitFor(client -> client.level != null && client.level.dimension() == Level.END && client.screen == null, SCREEN_TICKS);
        server.runOnServer(minecraftServer -> minecraftServer.getLevel(Level.END).setBlock(END_EXIT, Blocks.END_PORTAL.defaultBlockState(), Block.UPDATE_ALL));
        context.waitForScreen(WinScreen.class);
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitFor(client -> client.screen == null && client.level != null && client.level.dimension() == Level.OVERWORLD
                && client.player != null && client.player.isAlive(), SCREEN_TICKS);
        State afterEnd = serverState(server, DrugType.LSD);
        if (afterEnd.dose() <= 0 || afterEnd.dose() < beforeEnd.dose() - DOSE_DECAY_ALLOWANCE) {
            problems.add("leaving the End did not keep the LSD dose: before " + beforeEnd + ", after " + afterEnd);
        }
        problems.addAll(matchesAfterRespawn(context, server, "leaving the End"));
        problems.addAll(Screenshots.take(context, results.dir(), "ds_left_end").luminanceProblems());

        // Death: /kill, then the respawn button of the death screen.
        server.runCommand("kill @a");
        context.waitForScreen(DeathScreen.class);
        context.waitTicks(DEATH_SCREEN_BUTTON_DELAY + 5);
        context.clickScreenButton("deathScreen.respawn");
        context.waitFor(client -> client.screen == null && client.player != null && client.player.isAlive(), SCREEN_TICKS);
        List<String> notCleared = server.computeOnServer(minecraftServer -> PlaytestDrugs.states(onlyPlayer(minecraftServer))).entrySet().stream()
                .filter(entry -> entry.getValue().dose() != 0 || entry.getValue().active() != 0)
                .map(entry -> entry.getKey().id().getPath() + " " + entry.getValue())
                .toList();
        if (!notCleared.isEmpty()) {
            problems.add("the respawn after death kept drugs on the server: " + String.join(", ", notCleared));
        }
        problems.addAll(matchesAfterRespawn(context, server, "the respawn after death"));
        problems.addAll(Screenshots.take(context, results.dir(), "ds_respawned_after_death").luminanceProblems());
        return problems;
    }

    /** The client's drug state matches the server within 40 ticks and still matches {@link #HOLD_TICKS} later. */
    private static List<String> matchesAfterRespawn(ClientGameTestContext context, TestDedicatedServerContext server, String when) {
        try {
            waitUntilClientMatches(context, server, "the client's drug state matches the server after " + when, () -> true);
        } catch (AssertionError e) {
            return List.of(String.valueOf(e.getMessage()));
        }
        context.waitTicks(HOLD_TICKS);
        List<String> mismatches = mismatches(context, server);
        return mismatches.isEmpty() ? List.of() : List.of("client desync " + HOLD_TICKS + " ticks after " + when + ": " + String.join("; ", mismatches));
    }

    /**
     * Ticks until {@code ready} holds and every drug of the client matches the server, for at
     * most 40 ticks. The failure names the drugs that still differ.
     */
    private static int waitUntilClientMatches(ClientGameTestContext context, TestDedicatedServerContext server, String what, BooleanSupplier ready) {
        try {
            return Ticks.until(context, SYNC_TICKS, what, () -> ready.getAsBoolean() && mismatches(context, server).isEmpty());
        } catch (AssertionError e) {
            throw new AssertionError(e.getMessage() + ": " + String.join("; ", mismatches(context, server)), e);
        }
    }

    private static List<String> mismatches(ClientGameTestContext context, TestDedicatedServerContext server) {
        return PlaytestDrugs.mismatches(
                server.computeOnServer(minecraftServer -> PlaytestDrugs.states(onlyPlayer(minecraftServer))),
                context.computeOnClient(client -> PlaytestDrugs.states(client.player)));
    }

    private static State serverState(TestDedicatedServerContext server, DrugType type) {
        return server.computeOnServer(minecraftServer -> State.of(onlyPlayer(minecraftServer), type));
    }

    private static State clientState(ClientGameTestContext context, DrugType type) {
        return context.computeOnClient(client -> State.of(client.player, type));
    }

    private static ServerPlayer onlyPlayer(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.size() != 1) {
            throw new AssertionError("expected one player on the server, found " + players.size());
        }
        return players.getFirst();
    }
}
