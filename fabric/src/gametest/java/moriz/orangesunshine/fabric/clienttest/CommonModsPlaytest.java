package moriz.orangesunshine.fabric.clienttest;

import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.HORIZON;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.lookAt;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.onlyPlayer;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.sendCommand;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.setHideGui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.blaze3d.platform.Window;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.test.PlaytestDrugs;
import moriz.orangesunshine.test.PlaytestDrugs.Channel;
import moriz.orangesunshine.test.PlaytestDrugs.State;
import moriz.orangesunshine.test.PlaytestDrugs.Tier;
import moriz.orangesunshine.test.PlaytestResults;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Client playtest with the common mods (Plan 1b Task 5). It runs only when the common-mods
 * profile is loaded ({@code -PcommonMods=true}, checked by Sodium). The singleplayer drug matrix
 * of {@link SingleplayerPlaytest} already runs with that profile (ruling P10), so this suite adds
 * two checks in a flat creative world:
 * <ul>
 * <li>{@code allDrugsHeavyWithCommonMods}: every drug at the heavy tier at once for 200 ticks,
 * with overdose and interaction damage switched off for the scenario. The client keeps the world
 * and matches the server, the player keeps full health, and the shot is not black.</li>
 * <li>{@code jeiRecipeScreen}: JEI's recipe screen for one item of the mod, opened as a player
 * does it (hover the item in the inventory, press JEI's key). The shot is evidence only: the
 * JEI integration comes in Plan 6.</li>
 * </ul>
 * Screenshots and {@code results.json} go to {@code build/playtest/fabric-client-compat-common-mods/}.
 */
public class CommonModsPlaytest implements FabricClientGameTest {
    private static final String SUITE = "fabric-client-compat";
    /** Checks that fail because of a known finding (docs/playtest-findings.md), mapped to that finding. */
    private static final Map<String, String> KNOWN_GAPS = Map.of();

    /** Every drug stays at the heavy tier this long (Plan 1b Task 5). */
    private static final int ALL_HEAVY_TICKS = 200;
    /** Ticks for a game mode change, a screen or an inventory change to reach the client. */
    private static final int SCREEN_TICKS = 100;
    /** The item for JEI: it has a shaped crafting recipe (data/orangesunshine/recipe/oak_barrel.json). */
    private static final Identifier JEI_ITEM = OrangeSunshine.id("oak_barrel");
    /** JEI's key "Show Recipe for Hovered Ingredient" (default R). */
    private static final String JEI_SHOW_RECIPE_KEY = "key.jei.showRecipe";
    /** JEI's recipe screen class. The playtest does not compile against JEI. */
    private static final String JEI_RECIPES_SCREEN = "mezz.jei.gui.recipes.RecipesGui";
    /** The inventory screen's image size ({@code AbstractContainerScreen.imageWidth} and {@code imageHeight}). */
    private static final int INVENTORY_WIDTH = 176;
    private static final int INVENTORY_HEIGHT = 166;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!FabricLoader.getInstance().isModLoaded("sodium")) {
            OrangeSunshine.LOGGER.info("[playtest] {}: skipped, the common mods are not loaded (-PcommonMods=true runs it)", SUITE);
            return;
        }
        PlaytestResults results = new PlaytestResults(SUITE, KNOWN_GAPS);
        ClientPlaytests.runSuite(results, () -> {
            try (TestSingleplayerContext singleplayer = ClientPlaytests.createWorld(context)) {
                TestServerContext server = singleplayer.getServer();
                ClientPlaytests.prepareWorld(context, singleplayer);
                setHideGui(context, false);
                results.run("allDrugsHeavyWithCommonMods", () -> allDrugsHeavy(context, server, results));
                results.run("jeiRecipeScreen", () -> jeiRecipeScreen(context, server, results));
            }
        });
    }

    /**
     * The server runs {@code /drug @s set all} at the heavy tier for the player: every game-only
     * state at level 1 and every substance at heavy (Plan 3 Task 16). That dose is a visual stress
     * test, not a survival case: for the scenario the server turns off the config switches
     * {@code balancing.substances.overdose}, {@code interactionDamage} and
     * {@code lethalInteractions} (FS 13), so no overdose line and no dangerous pair hurts or kills
     * the player, and restores them afterwards (Plan 3 Task 17). Every drug channel must have a
     * dose right after the command, and the client must match the server within 40 ticks. After
     * 200 more ticks the client must still be in the world with a live player at full health,
     * still match the server, and the shot {@code all_drugs_heavy} must not be black. Some doses
     * fall in that time by design: power loses 5 % per tick, and heavy caffeine and cocaine reset
     * sleep deprivation to 0 (FS 4.8, existing behaviour). So only the match with the server is
     * checked then, not each dose. Since Task 17 the server resets sleep deprivation as the client
     * does ({@code LegacyDrugBridge.drive}). Before, only the client reset it, and the match check
     * failed. The frame rate and the tick times are logged as evidence, not checked.
     */
    private static List<String> allDrugsHeavy(ClientGameTestContext context, TestServerContext server, PlaytestResults results) {
        List<String> problems = new ArrayList<>();
        lookAt(context, HORIZON);
        // Command and read in one server task, so no drug ticks between them.
        SubstanceConfig substances = OrangeSunshine.getConfig().balancing.substances;
        boolean[] switches = {substances.overdose, substances.interactionDamage, substances.lethalInteractions};
        // Final review D M-3: the switches go off inside the try, so the finally restores them if the dose fails.
        try {
            server.runOnServer(minecraftServer -> {
                substances.overdose = false;
                substances.interactionDamage = false;
                substances.lethalInteractions = false;
            });
            Map<Channel, State> dosed = server.computeOnServer(minecraftServer -> {
                ServerPlayer player = onlyPlayer(minecraftServer);
                minecraftServer.getCommands().performPrefixedCommand(player.createCommandSourceStack(),
                        PlaytestDrugs.setAllCommand("@s", Tier.HEAVY.value));
                return PlaytestDrugs.states(player);
            });
            dosed.forEach((type, state) -> {
                if (state.dose() <= 0) {
                    problems.add(type.name() + " has no dose after the command: " + state);
                }
            });
            int synced = Ticks.until(context, PlaytestDrugs.SYNC_TICKS, "the client matches every heavy dose of the server",
                    () -> mismatches(context, server).isEmpty());
            context.waitTicks(ALL_HEAVY_TICKS);
            String lost = context.computeOnClient(client -> client.level == null || client.player == null ? "the client left the world"
                    : !client.player.isAlive() ? "the player died"
                    : client.player.getHealth() < client.player.getMaxHealth() ? "the player took damage (health " + client.player.getHealth() + ")"
                    : client.screen != null ? "the screen " + client.screen.getClass().getName() + " opened"
                    : null);
            if (lost != null) {
                problems.add(lost + " with every drug at heavy");
            }
            problems.addAll(Screenshots.take(context, results.dir(), "all_drugs_heavy").luminanceProblems());
            problems.addAll(mismatches(context, server));
            long active = server.computeOnServer(minecraftServer -> PlaytestDrugs.states(onlyPlayer(minecraftServer)).values().stream()
                    .filter(state -> state.active() > 0)
                    .count());
            String frames = context.computeOnClient(client -> String.format(Locale.ROOT, "%d fps, frame time %.1f ms",
                    client.getFps(), client.getFrameTimeNs() / 1e6));
            double serverTickMs = server.computeOnServer(minecraftServer -> minecraftServer.getAverageTickTimeNanos() / 1e6);
            OrangeSunshine.LOGGER.info("[playtest] allDrugsHeavyWithCommonMods: client matched after {} ticks; after {} ticks: {} of {} drugs active, client {}, server tick {} ms",
                    synced, ALL_HEAVY_TICKS, active, dosed.size(), frames, String.format(Locale.ROOT, "%.2f", serverTickMs));
        } finally {
            sendCommand(context, PlaytestDrugs.setAllCommand("@s", 0));
            server.runOnServer(minecraftServer -> {
                substances.overdose = switches[0];
                substances.interactionDamage = switches[1];
                substances.lethalInteractions = switches[2];
            });
        }
        Ticks.until(context, PlaytestDrugs.CLEAR_TICKS, "every drug clears on the client", () -> context.computeOnClient(client ->
                PlaytestDrugs.states(client.player).values().stream().allMatch(state -> state.active() == 0)));
        // Heavy ketamine gives darkness, which outlasts the drug by up to 60 ticks and would darken the next shot.
        server.runOnServer(minecraftServer -> onlyPlayer(minecraftServer).removeAllEffects());
        return problems;
    }

    /** The drugs whose client state does not match the server state. */
    private static List<String> mismatches(ClientGameTestContext context, TestServerContext server) {
        Map<Channel, State> serverStates = server.computeOnServer(minecraftServer -> PlaytestDrugs.states(onlyPlayer(minecraftServer)));
        return PlaytestDrugs.mismatches(serverStates, context.computeOnClient(client -> PlaytestDrugs.states(client.player)));
    }

    /**
     * Opens JEI's recipe screen for {@link #JEI_ITEM}: the item goes to hotbar slot 0, the player
     * (in survival mode, since creative mode opens the creative inventory) opens the inventory,
     * hovers the slot and presses JEI's show-recipe key. Takes the shot {@code jei_recipes_<item>}.
     */
    private static List<String> jeiRecipeScreen(ClientGameTestContext context, TestServerContext server, PlaytestResults results) {
        Item item = BuiltInRegistries.ITEM.getValue(JEI_ITEM);
        if (item == Items.AIR) {
            return List.of(JEI_ITEM + " is not an item");
        }
        KeyMapping showRecipe = context.computeOnClient(client -> Arrays.stream(client.options.keyMappings)
                .filter(key -> key.getName().equals(JEI_SHOW_RECIPE_KEY))
                .findFirst()
                .orElse(null));
        if (showRecipe == null) {
            return List.of("JEI registers no key " + JEI_SHOW_RECIPE_KEY);
        }
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraftServer -> onlyPlayer(minecraftServer).getInventory().setItem(0, new ItemStack(item)));
        try {
            context.waitFor(client -> !client.player.hasInfiniteMaterials() && client.player.getInventory().getItem(0).is(item), SCREEN_TICKS);
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitForScreen(InventoryScreen.class);
            hoverHotbarSlot(context, 0);
            context.waitTicks(2);
            context.getInput().pressKey(showRecipe);
            try {
                context.waitFor(client -> client.screen != null && client.screen.getClass().getName().equals(JEI_RECIPES_SCREEN), SCREEN_TICKS);
            } catch (AssertionError e) {
                String screen = context.computeOnClient(client -> client.screen == null ? "no screen" : client.screen.getClass().getName());
                return List.of("JEI's recipe screen did not open for " + JEI_ITEM + " (open: " + screen + "): " + e.getMessage());
            }
            // The recipe layouts draw on the next frames.
            context.waitTicks(5);
            return Screenshots.take(context, results.dir(), "jei_recipes_" + JEI_ITEM.getPath()).luminanceProblems();
        } finally {
            context.setScreen(() -> null);
            server.runOnServer(minecraftServer -> onlyPlayer(minecraftServer).getInventory().setItem(0, ItemStack.EMPTY));
            server.runCommand("gamemode creative @a");
        }
    }

    /**
     * Moves the cursor to the middle of hotbar slot {@code index} of the open inventory screen. The
     * screen centres its image ({@code leftPos} and {@code topPos} are protected), and the recipe
     * book of a new world is closed. {@code TestInput.setCursorPos} takes window coordinates, which
     * {@code MouseHandler} scales by the GUI size over the window size.
     */
    private static void hoverHotbarSlot(ClientGameTestContext context, int index) {
        double[] cursor = context.computeOnClient(client -> {
            InventoryScreen screen = (InventoryScreen) client.screen;
            Slot slot = screen.getMenu().slots.stream()
                    .filter(candidate -> candidate.container == client.player.getInventory() && candidate.getContainerSlot() == index)
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("the inventory screen has no hotbar slot " + index));
            double guiX = (screen.width - INVENTORY_WIDTH) / 2 + slot.x + 8;
            double guiY = (screen.height - INVENTORY_HEIGHT) / 2 + slot.y + 8;
            Window window = client.getWindow();
            return new double[] {
                    guiX * window.getScreenWidth() / window.getGuiScaledWidth(),
                    guiY * window.getScreenHeight() / window.getGuiScaledHeight()};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
    }
}
