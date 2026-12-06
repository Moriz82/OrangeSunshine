package moriz.orangesunshine.fabric.clienttest;

import java.util.List;
import java.util.Locale;

import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.test.PlaytestDrugs.Channel;
import moriz.orangesunshine.test.PlaytestDrugs.State;
import moriz.orangesunshine.test.PlaytestResults;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/**
 * Steps that the Fabric client playtests share: the suite frame, the flat creative world and the
 * player's place in it, and reads of the one player.
 */
final class ClientPlaytests {
    /** Superflat: bedrock at y -64, dirt -63 and -62, grass -61. The player stands here and looks south. */
    static final Vec3 STAND = new Vec3(0.5, -60, 0.5);
    /** The drug shots look at the horizon over the empty plain. */
    static final Vec3 HORIZON = new Vec3(0.5, -58.5, 40);
    /** Ticks for the client to show a block change or a teleport and for its chunk section to rebuild. */
    static final int RENDER_TICKS = 100;

    private ClientPlaytests() {
    }

    /**
     * Runs the checks of one suite in {@code body}. An exception that escapes {@code body} stops
     * the suite: it is recorded as the check {@code run_completes} and thrown again, so the client
     * GameTest fails too. {@code results.json} is written in every case.
     */
    static void runSuite(PlaytestResults results, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException | AssertionError e) {
            results.record("run_completes", List.of("the playtest stopped: " + e));
            throw e;
        } finally {
            results.finish();
        }
    }

    /** Creates a flat creative world with commands. Close it to return to the title screen. */
    static TestSingleplayerContext createWorld(ClientGameTestContext context) {
        return context.worldBuilder()
                .adjustSettings(settings -> {
                    settings.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                    settings.setAllowCommands(true);
                })
                .create();
    }

    /**
     * Waits for the world to render, keeps crops at their age (random tick speed 0), turns off
     * command feedback in the chat, sets noon, clear weather and peaceful, and puts the player at
     * {@link #STAND}, looking south.
     */
    static void prepareWorld(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
        singleplayer.getClientWorld().waitForChunksRender();
        TestServerContext server = singleplayer.getServer();
        server.runOnServer(minecraftServer -> {
            GameRules rules = minecraftServer.overworld().getGameRules();
            // Crops keep the age the test gives them.
            rules.set(GameRules.RANDOM_TICK_SPEED, 0, minecraftServer);
            // No command feedback in the chat, so the screenshots show the world.
            rules.set(GameRules.SEND_COMMAND_FEEDBACK, false, minecraftServer);
        });
        server.runCommand("time set noon");
        server.runCommand("weather clear");
        server.runCommand("difficulty peaceful");
        server.runCommand(String.format(Locale.ROOT, "tp @a %s %s %s 0 0", STAND.x, STAND.y, STAND.z));
        context.waitFor(client -> client.player.position().distanceTo(STAND) < 0.01, RENDER_TICKS);
    }

    /** The only player on {@code server}. */
    static ServerPlayer onlyPlayer(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.size() != 1) {
            throw new AssertionError("expected one player on the server, found " + players.size());
        }
        return players.getFirst();
    }

    /** The client player's state of the old drug {@code type} (a game-only state, or an old drug the legacy bridge drives). */
    static State clientState(ClientGameTestContext context, DrugType type) {
        return context.computeOnClient(client -> State.of(client.player, type));
    }

    /** The client player's state of drug channel {@code channel}. */
    static State clientState(ClientGameTestContext context, Channel channel) {
        return context.computeOnClient(client -> State.of(client.player, channel));
    }

    /** Sends {@code command} as the client player, as typed in the chat. */
    static void sendCommand(ClientGameTestContext context, String command) {
        context.runOnClient(client -> client.player.connection.sendCommand(command));
    }

    static void setHideGui(ClientGameTestContext context, boolean hide) {
        context.runOnClient(client -> client.options.hideGui = hide);
    }

    static void lookAt(ClientGameTestContext context, Vec3 point) {
        context.runOnClient(client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, point));
    }
}
