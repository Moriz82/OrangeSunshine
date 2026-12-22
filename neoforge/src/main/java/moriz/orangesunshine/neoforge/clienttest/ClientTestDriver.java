package moriz.orangesunshine.neoforge.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.StreamSupport;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.clienttest.EffectScreenshotScenarios;
import moriz.orangesunshine.client.clienttest.RenderBackendScenarios;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.test.MissingArtChecks;
import moriz.orangesunshine.test.PlaytestDrugs;
import moriz.orangesunshine.test.PlaytestDrugs.Channel;
import moriz.orangesunshine.test.PlaytestDrugs.State;
import moriz.orangesunshine.test.PlaytestDrugs.Tier;
import moriz.orangesunshine.test.PlaytestResults;
import moriz.orangesunshine.test.PlaytestSubstances;
import moriz.orangesunshine.test.PlaytestVillagers;
import moriz.orangesunshine.test.ScreenshotChecks;
import moriz.orangesunshine.test.ScreenshotChecks.Shot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.textures.FluidSpriteCache;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client playtest driver for NeoForge (Plan 1b Task 5). NeoForge has no client GameTest API, so
 * this drives a real dev client the way Fabric's client GameTest runner does: a test thread waits
 * for client ticks and runs each step on the client thread or the integrated server thread.
 *
 * <p>The scenario {@code drugs} ({@code -D}{@value #SCENARIO_PROPERTY}{@code =drugs}, run
 * {@code clientPlaytest}, task {@code :neoforge:runClientPlaytest}):
 * <ol>
 * <li>Joins the singleplayer world {@value #WORLD} through {@code --quickPlaySingleplayer}. The
 * first run creates it in {@code run/saves}: a flat creative world with commands. Later runs
 * reuse it.</li>
 * <li>Prepares it like the Fabric playtests: no day and weather cycle, noon, clear, peaceful, no
 * drugs, the player at {@link #STAND} looking south.</li>
 * <li>{@code common_mods_profile}: the common mods are loaded exactly with {@code -PcommonMods=true}.</li>
 * <li>Every drug at the light and the heavy tier: {@code /drug @s set} through the integrated
 * server's command dispatcher, a shot with vanilla {@link Screenshot#grab} at the client's peak,
 * which must not be black.</li>
 * <li>{@link PlaytestSubstances#CASE} (Plan 3 Task 4): the debug dose of lsd at heavy, the
 * substance effect source on the client, and a shot at the peak of the old LSD drug that the
 * legacy bridge drives, which must not be black.</li>
 * <li>Every mod fluid as a source block (ruling P11: NeoForge draws fluids from its own client
 * fluid type extensions): a shot without missing texture, the fluid on the client, and the
 * fluid's NeoForge sprites.</li>
 * <li>{@code client_log_has_no_missing_art}: the client log names no missing model or texture
 * of the mod.</li>
 * </ol>
 * It then writes {@code build/playtest/neoforge-client/results.json} ({@link PlaytestResults},
 * {@code -common-mods} with the common-mods profile) and calls {@link Minecraft#stop()}. A check
 * that fails ({@link AssertionError}) fails alone. Any other exception stops the scenario and is
 * recorded as the failed check {@code run_completes}.
 *
 * <p>The scenario {@code effects} ({@code =effects}, run {@code clientEffects}, task
 * {@code :neoforge:runClientEffects}, Plan 4 Task 6) joins and prepares the same world and runs the shared effect
 * screenshot scenarios ({@link EffectScreenshotScenarios}) through {@link ThreadedScenarioHost}. They write
 * {@code build/playtest/effects-neoforge/results.json}, the shots under {@code build/playtest/effects/neoforge/},
 * {@code build/playtest/calibration.json} and, with {@code -Dorangesunshine.referenceDir}, the reference sheets.
 *
 * <p>This class is test code (ruling P2): the release jar leaves its package out
 * ({@code moriz.build.JarVerifier.TEST_CODE}), and FML finds {@code @Mod} classes by scanning the
 * mod jar, so production never loads it. In dev it registers nothing unless
 * {@value #SCENARIO_PROPERTY} is set.
 */
@Mod(value = OrangeSunshine.MOD_ID, dist = Dist.CLIENT)
public final class ClientTestDriver {
    /** The system property that names the scenario. Without it the driver stays off. */
    static final String SCENARIO_PROPERTY = "orangesunshine.clientTest";
    private static final String SUITE = "neoforge-client";
    /** Checks that fail because of a known finding (docs/playtest-findings.md), mapped to that finding. */
    private static final Map<String, String> KNOWN_GAPS = Map.of();
    /** The world folder in {@code run/saves} and its name. */
    private static final String WORLD = "os_playtest";
    /**
     * The mod ids of the NeoForge common-mods set (Plan 1b Global Constraints). They must match
     * the {@code runtimeOnly} list in {@code neoforge/build.gradle}. The required library
     * (mezzconfig) is left out.
     */
    private static final List<String> COMMON_MODS = List.of("sodium", "iris", "lithium", "jei", "jade", "appleskin");

    /** Superflat: bedrock at y -64, dirt -63 and -62, grass -61. The player stands here and looks south. */
    private static final Vec3 STAND = new Vec3(0.5, -60, 0.5);
    /** The drug shots look at the horizon over the empty plain. */
    private static final Vec3 HORIZON = new Vec3(0.5, -58.5, 40);
    /** The grass block in front of {@link #STAND} that the fluid shots replace. */
    private static final BlockPos GROUND = new BlockPos(0, -61, 2);
    /** Place without neighbour updates and without drops. */
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    /** Ticks for the game to load and for the world to be created or joined (5 minutes). */
    private static final int LOAD_TICKS = 6000;
    /** Ticks for the client to show a block change or a teleport and for its chunk sections to rebuild. */
    private static final int RENDER_TICKS = 100;
    /** The scenario, or {@code null} when the driver is off. */
    private final String scenario;
    private final boolean worldExisted;
    /** Client ticks, client steps and server steps of the scenario thread (shared with the effect scenarios). */
    private final ThreadedScenarioHost host = new ThreadedScenarioHost();
    private Thread thread;
    /** The client's option before the driver turned it off on the first client tick. */
    private boolean pauseOnLostFocus;
    /** Ignores real input from the first client tick to the end of the scenario. */
    private InputBlock input;
    /** The client's tutorial step before {@link #prepareWorld} turned it off, or {@code null} before that. */
    private TutorialSteps tutorialStep;

    public ClientTestDriver() {
        String property = System.getProperty(SCENARIO_PROPERTY);
        boolean on = property != null && !property.isBlank() && !FMLEnvironment.isProduction();
        this.scenario = on ? property : null;
        // Quick play has not run yet: the mods are built before the client.
        this.worldExisted = on && Files.isRegularFile(FMLPaths.GAMEDIR.get().resolve("saves").resolve(WORLD).resolve("level.dat"));
        if (on) {
            NeoForge.EVENT_BUS.addListener(this::onClientTick);
            OrangeSunshine.LOGGER.info("[playtest] client playtest driver on: scenario {}, world {} {}", scenario, WORLD,
                    worldExisted ? "exists" : "is created now");
        }
    }

    /**
     * Counts client ticks for {@link #waitTicks}. On the first tick, before quick play joins the
     * world, it turns off {@code pauseOnLostFocus}, blocks real input and starts the scenario thread.
     */
    private void onClientTick(ClientTickEvent.Post event) {
        host.onClientTick();
        if (thread == null) {
            // GameRenderer opens the pause screen 500 ms after the window loses focus, which also
            // pauses the integrated server. People switch windows while the game loads.
            Options options = Minecraft.getInstance().options;
            pauseOnLostFocus = options.pauseOnLostFocus;
            options.pauseOnLostFocus = false;
            input = new InputBlock(Minecraft.getInstance().getWindow().handle());
            input.engage();
            thread = Thread.ofPlatform().daemon().name("OrangeSunshine client playtest").start(this::run);
        }
    }

    private void run() {
        Minecraft minecraft = Minecraft.getInstance();
        PlaytestResults results = null;
        try {
            switch (scenario) {
                case "drugs" -> {
                    results = new PlaytestResults(SUITE, KNOWN_GAPS);
                    drugs(results);
                }
                case "effects" -> effects();
                default -> throw new IllegalArgumentException("unknown scenario " + scenario + " in " + SCENARIO_PROPERTY + " (known: drugs, effects)");
            }
        } catch (Throwable e) {
            OrangeSunshine.LOGGER.error("[playtest] the client playtest stopped", e);
            if (results != null) {
                results.record("run_completes", List.of("the playtest stopped: " + e));
            }
        } finally {
            try {
                if (results != null) {
                    results.finish();
                }
                onClient(client -> {
                    input.release();
                    client.options.pauseOnLostFocus = pauseOnLostFocus;
                    if (tutorialStep != null) {
                        client.options.tutorialStep = tutorialStep;
                    }
                    // The game saved the options with pauseOnLostFocus off when it finished
                    // loading. Save the restored options, so the run folder keeps the player's.
                    client.options.save();
                    return null;
                });
            } catch (Throwable e) {
                // runClientPlaytest fails when results.json is missing.
                OrangeSunshine.LOGGER.error("[playtest] the client playtest could not finish", e);
            } finally {
                minecraft.execute(minecraft::stop);
            }
        }
    }

    // The scenario effects

    /**
     * The effect screenshot harness (Plan 4 Task 6): the shared {@link EffectScreenshotScenarios} in the prepared
     * world. They write {@code build/playtest/effects-neoforge/results.json} themselves.
     */
    private void effects() {
        joinWorld();
        MinecraftServer server = onClient(Minecraft::getSingleplayerServer);
        prepareWorld(server);
        EffectScreenshotScenarios.run(host);
        RenderBackendScenarios.run(host);
    }

    // The scenario drugs

    private void drugs(PlaytestResults results) {
        joinWorld();
        MinecraftServer server = onClient(Minecraft::getSingleplayerServer);
        prepareWorld(server);
        results.record("common_mods_profile", commonModsProblems());
        for (Channel channel : PlaytestDrugs.all()) {
            for (Tier tier : List.of(Tier.LIGHT, Tier.HEAVY)) {
                String name = "drug_" + channel.name() + "_" + tier.label();
                results.run(name, () -> doseAndShoot(server, results, channel, tier, name));
            }
        }
        results.run(PlaytestSubstances.CASE, () -> substance(server, results));
        fluids(server, results);
        for (PlaytestVillagers.Scene scene : PlaytestVillagers.SCENES) {
            results.run(scene.name(), () -> villagers(server, results, scene));
        }
        results.record("client_log_has_no_missing_art",
                MissingArtChecks.logProblems(FMLPaths.GAMEDIR.get().resolve("logs").resolve("latest.log")));
    }

    /**
     * Waits until quick play has joined {@value #WORLD}. A missing world makes quick play show an
     * error screen, and the driver then creates the world.
     */
    private void joinWorld() {
        waitFor("the game has loaded", LOAD_TICKS, client -> {
            if (client.screen instanceof AccessibilityOnboardingScreen onboarding) {
                // A run directory without options.txt shows this screen before quick play.
                onboarding.onClose();
                return false;
            }
            return client.getOverlay() == null && (client.level != null || client.screen != null);
        });
        if (!worldExisted) {
            OrangeSunshine.LOGGER.info("[playtest] creating the world {}", WORLD);
            onClient(client -> {
                LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                        new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
                client.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                        WorldPresets::createFlatWorldDimensions, new TitleScreen());
                return null;
            });
        }
        waitFor("the player is in a singleplayer world", LOAD_TICKS, client -> client.level != null && client.player != null
                && client.screen == null && client.getSingleplayerServer() != null);
        String joined = onClient(client -> client.getSingleplayerServer().getWorldData().getLevelName());
        if (!WORLD.equals(joined)) {
            throw new IllegalStateException("the client joined the world " + joined + ", not " + WORLD);
        }
    }

    /**
     * Stops the day and weather cycle, random ticks and mobs, sets noon, clear weather and
     * peaceful, turns off command feedback, clears the drugs and the ground of an earlier run, and
     * puts the player at {@link #STAND}. The client shows no tutorial or other toast. The
     * tutorial step is restored at the end.
     */
    private void prepareWorld(MinecraftServer server) {
        onServer(server, minecraftServer -> {
            GameRules rules = minecraftServer.overworld().getGameRules();
            rules.set(GameRules.ADVANCE_TIME, false, minecraftServer);
            rules.set(GameRules.ADVANCE_WEATHER, false, minecraftServer);
            rules.set(GameRules.RANDOM_TICK_SPEED, 0, minecraftServer);
            rules.set(GameRules.SPAWN_MOBS, false, minecraftServer);
            rules.set(GameRules.SEND_COMMAND_FEEDBACK, false, minecraftServer);
            // Not /difficulty: it reports an unchanged difficulty as a failure in the chat.
            minecraftServer.setDifficulty(Difficulty.PEACEFUL, true);
            minecraftServer.overworld().setBlock(GROUND, Blocks.GRASS_BLOCK.defaultBlockState(), PLACE_FLAGS);
            return null;
        });
        for (String command : List.of("time set noon", "weather clear", "gamemode creative @s",
                String.format(Locale.ROOT, "tp @s %s %s %s 0 0", STAND.x, STAND.y, STAND.z), PlaytestDrugs.setAllCommand("@s", 0))) {
            runCommand(server, command);
        }
        onClient(client -> {
            tutorialStep = client.options.tutorialStep;
            // Not Tutorial.setStep, which saves the options. The next tick starts the step none.
            client.options.tutorialStep = TutorialSteps.NONE;
            client.getTutorial().stop();
            client.getToastManager().clear();
            client.options.hideGui = false;
            return null;
        });
        waitFor("the player stands at " + STAND, RENDER_TICKS, client -> client.player.position().distanceTo(STAND) < 0.01);
        waitFor("no drug of an earlier run is active on the client", PlaytestDrugs.CLEAR_TICKS, client ->
                PlaytestDrugs.states(client.player).values().stream().allMatch(state -> state.active() == 0));
        waitFor("the chunks around the player are drawn", LOAD_TICKS, client -> client.levelRenderer.hasRenderedAllSections());
        checkInputIsIgnored();
    }

    /** An Escape key press in the test window must not open the pause screen ({@link InputBlock}). */
    private void checkInputIsIgnored() {
        onClient(client -> {
            InputBlock.pressEscape(client.getWindow().handle());
            return null;
        });
        waitTicks(2);
        String screen = onClient(client -> client.screen == null ? null : client.screen.getClass().getName());
        if (screen != null) {
            throw new IllegalStateException("an Escape key press in the test window opened " + screen);
        }
    }

    private static List<String> commonModsProblems() {
        boolean expected = PlaytestResults.commonModsProfile();
        return COMMON_MODS.stream()
                .filter(id -> ModList.get().isLoaded(id) != expected)
                .map(id -> id + (expected ? " is not loaded with -PcommonMods=true" : " is loaded without -PcommonMods=true"))
                .toList();
    }

    /**
     * Doses {@code channel} at {@code tier} from the integrated server's command dispatcher
     * ({@code /drug @s dose} for a substance, {@code /drug @s set} for a game-only state), waits
     * for the dose on the client, puts a substance at its peak on the server
     * ({@link PlaytestDrugs#toPeak}; a state peaks on its own), waits for the client's peak (the
     * active value stops rising), takes the shot {@code name}, then clears the dose and waits
     * until the client's active value is 0. The player then loses every effect: heavy ketamine
     * gives darkness, which outlasts the drug by up to 60 ticks and would darken the next shot.
     */
    private List<String> doseAndShoot(MinecraftServer server, PlaytestResults results, Channel channel, Tier tier, String name) {
        List<String> problems = new ArrayList<>();
        // Some drugs turn the camera (alcohol sways it), so every dose starts from the horizon view.
        lookAt(HORIZON);
        runCommand(server, PlaytestDrugs.doseCommand("@s", channel, tier));
        try {
            int synced = waitFor("the client receives the " + channel + " dose", PlaytestDrugs.SYNC_TICKS,
                    client -> State.of(client.player, channel).dose() > 0);
            onServer(server, minecraftServer -> {
                PlaytestDrugs.toPeak(onlyPlayer(minecraftServer), channel);
                return null;
            });
            int peak = waitForPeak(channel.toString(), () -> onClient(client -> State.of(client.player, channel).active()));
            State atPeak = onClient(client -> State.of(client.player, channel));
            if (channel.isSubstance() && atPeak.active() < 1 - PlaytestDrugs.ACTIVE_TOLERANCE) {
                problems.add(channel + " is not at its peak on the client: " + atPeak);
            }
            problems.addAll(screenshot(results, name).luminanceProblems());
            OrangeSunshine.LOGGER.info("[playtest] {}: dose arrived after {} ticks, peak after {} more ticks, client {}",
                    name, synced, peak, atPeak);
        } finally {
            runCommand(server, PlaytestDrugs.clearCommand("@s", channel));
        }
        waitFor(channel + " clears on the client", PlaytestDrugs.CLEAR_TICKS, client -> State.of(client.player, channel).active() == 0);
        onServer(server, minecraftServer -> onlyPlayer(minecraftServer).removeAllEffects());
        return problems;
    }

    /**
     * Doses lsd at heavy through the dose engine ({@link PlaytestSubstances#doseLsdHeavyAtPeak}),
     * checks the client effect source, waits for the peak of the old LSD drug that the legacy
     * bridge drives, takes the shot, then clears the doses until the old LSD drug is 0 on the client.
     */
    private List<String> substance(MinecraftServer server, PlaytestResults results) {
        List<String> problems = new ArrayList<>();
        lookAt(HORIZON);
        onServer(server, minecraftServer -> {
            PlaytestSubstances.doseLsdHeavyAtPeak(onlyPlayer(minecraftServer));
            return null;
        });
        try {
            int synced = waitFor("the bridge drives the old LSD drug on the client", PlaytestDrugs.SYNC_TICKS,
                    client -> State.of(client.player, DrugType.LSD).dose() > 0);
            problems.addAll(onClient(client -> PlaytestSubstances.clientSourceProblems(client.player)));
            int peak = waitForPeak(DrugType.LSD);
            problems.addAll(screenshot(results, PlaytestSubstances.CASE).luminanceProblems());
            OrangeSunshine.LOGGER.info("[playtest] {}: bridge after {} ticks, peak after {} more ticks, client LSD {}",
                    PlaytestSubstances.CASE, synced, peak, onClient(client -> State.of(client.player, DrugType.LSD)));
        } finally {
            onServer(server, minecraftServer -> {
                PlaytestSubstances.clearDoses(onlyPlayer(minecraftServer));
                return null;
            });
        }
        waitFor("the old LSD drug clears on the client", PlaytestDrugs.CLEAR_TICKS,
                client -> State.of(client.player, DrugType.LSD).active() == 0);
        return problems;
    }

    /** Ticks until the client's active value of the old drug {@code type} stops rising and returns the ticks waited. */
    private int waitForPeak(DrugType type) {
        return waitForPeak(type.id().toString(), () -> onClient(client -> State.of(client.player, type).active()));
    }

    /** Ticks until {@code activeValue} (read on the client) stops rising and returns the ticks waited. */
    private int waitForPeak(String what, DoubleSupplier activeValue) {
        double previous = -1;
        for (int tick = 0; tick <= PlaytestDrugs.PEAK_TICKS; tick++) {
            double active = activeValue.getAsDouble();
            if (active > 0 && active <= previous) {
                return tick;
            }
            previous = active;
            waitTicks(1);
        }
        throw new AssertionError("the active value of " + what + " still rose after " + PlaytestDrugs.PEAK_TICKS + " ticks");
    }

    /** Every mod fluid as a source block in place of {@link #GROUND}, without the HUD. */
    private void fluids(MinecraftServer server, PlaytestResults results) {
        onClient(client -> client.options.hideGui = true);
        try {
            List<SimpleFluid> fluids = StreamSupport.stream(SimpleFluid.all().spliterator(), false)
                    .filter(fluid -> !fluid.isEmpty())
                    .sorted(Comparator.comparing(SimpleFluid::getId))
                    .toList();
            for (SimpleFluid fluid : fluids) {
                String name = "fluid_" + fluid.getId().getPath();
                results.run(name, () -> shootFluid(server, results, fluid.getPhysical().getStandingFluid(), name));
            }
        } finally {
            onClient(client -> client.options.hideGui = false);
        }
    }

    /**
     * Places the source block of {@code fluid}, looks at it and takes the shot {@code name}. The
     * shot must show no missing texture, the client must hold the fluid there, and the still and
     * flowing sprites of its NeoForge client extensions ({@link FluidSpriteCache}) must not be
     * the missing texture.
     */
    private List<String> shootFluid(MinecraftServer server, PlaytestResults results, Fluid fluid, String name) {
        BlockState block = fluid.defaultFluidState().createLegacyBlock();
        try {
            onServer(server, minecraftServer -> minecraftServer.overworld().setBlock(GROUND, block, PLACE_FLAGS));
            waitFor("the client shows the block of " + name, RENDER_TICKS, client -> client.level.getBlockState(GROUND) == block);
            waitFor("the chunk sections are drawn", RENDER_TICKS, client -> client.levelRenderer.hasRenderedAllSections());
            lookAt(Vec3.atCenterOf(GROUND).add(0, 0.5, 0));
            waitTicks(1);
            List<String> problems = new ArrayList<>(screenshot(results, name).artProblems());
            problems.addAll(onClient(client -> {
                FluidState placed = client.level.getFluidState(GROUND);
                if (placed.getType() != fluid) {
                    return List.of("the block of the fluid holds " + BuiltInRegistries.FLUID.getKey(placed.getType()) + " on the client");
                }
                TextureAtlasSprite[] sprites = FluidSpriteCache.getFluidSprites(client.level, GROUND, placed);
                List<String> missing = new ArrayList<>();
                for (int i = 0; i < sprites.length; i++) {
                    // Index 2 is the overlay sprite, which an extension may leave out (null).
                    if (sprites[i] == null ? i < 2 : MissingArtChecks.isMissing(sprites[i])) {
                        missing.add(List.of("still", "flowing", "overlay").get(i) + " sprite of " + placed + " is missing");
                    }
                }
                return missing;
            }));
            return problems;
        } finally {
            onServer(server, minecraftServer -> minecraftServer.overworld().setBlock(GROUND, Blocks.GRASS_BLOCK.defaultBlockState(), PLACE_FLAGS));
        }
    }

    /**
     * One case of {@link PlaytestVillagers#SCENES}, without the HUD: Dr. Fleur beside a vanilla
     * farmer, or a zombie ShmokeStackz and a zombie Dr. Fleur. The shot must show no missing
     * texture, and the client must show the expected villagers.
     */
    private List<String> villagers(MinecraftServer server, PlaytestResults results, PlaytestVillagers.Scene scene) {
        onClient(client -> client.options.hideGui = true);
        try {
            onServer(server, minecraftServer -> {
                scene.spawn().accept(minecraftServer.overworld());
                return null;
            });
            waitFor("the client shows " + scene.name(), RENDER_TICKS, client -> scene.shown().test(client.level));
            lookAt(PlaytestVillagers.LOOK_AT);
            waitTicks(5);
            List<String> problems = new ArrayList<>(screenshot(results, scene.name()).artProblems());
            problems.addAll(onClient(client -> scene.problems().apply(client.level)));
            return problems;
        } finally {
            onServer(server, minecraftServer -> {
                PlaytestVillagers.remove(minecraftServer.overworld());
                return null;
            });
            onClient(client -> client.options.hideGui = false);
        }
    }

    // Steps on the client and the server

    /**
     * Takes the shot {@code <suite folder>/<name>.png} of the last drawn frame with vanilla's
     * {@link Screenshot#grab}, waits until it is saved and measures it. {@code grab} writes to the
     * subfolder {@code screenshots}, so the shot is moved next to {@code results.json}.
     */
    private Shot screenshot(PlaytestResults results, String name) {
        String fileName = name + ".png";
        CompletableFuture<Component> saved = new CompletableFuture<>();
        onClient(client -> {
            Screenshot.grab(results.dir().toFile(), fileName, client.getMainRenderTarget(), 1, saved::complete);
            return null;
        });
        Component message = get(saved, "the screenshot " + fileName + " is saved");
        Path grabbed = results.dir().resolve(Screenshot.SCREENSHOT_DIR).resolve(fileName);
        if (!Files.isRegularFile(grabbed)) {
            throw new AssertionError("the screenshot " + fileName + " was not saved: " + message.getString());
        }
        Path file = results.dir().resolve(fileName);
        try {
            Files.move(grabbed, file, StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(grabbed.getParent());
        } catch (IOException e) {
            throw new UncheckedIOException("cannot move the screenshot " + grabbed, e);
        }
        return ScreenshotChecks.measure(file);
    }

    /** Runs {@code command} as the player through the integrated server's command dispatcher. */
    private void runCommand(MinecraftServer server, String command) {
        onServer(server, minecraftServer -> {
            minecraftServer.getCommands().performPrefixedCommand(onlyPlayer(minecraftServer).createCommandSourceStack(), command);
            return null;
        });
    }

    private static ServerPlayer onlyPlayer(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.size() != 1) {
            throw new IllegalStateException("expected one player on the server, found " + players.size());
        }
        return players.getFirst();
    }

    private void lookAt(Vec3 point) {
        onClient(client -> {
            client.player.lookAt(EntityAnchorArgument.Anchor.EYES, point);
            return null;
        });
    }

    /**
     * Ticks until {@code condition} holds on the client and returns the ticks waited. Throws an
     * {@link AssertionError} naming {@code what} and the client's state after {@code timeout} ticks.
     */
    private int waitFor(String what, int timeout, Predicate<Minecraft> condition) {
        for (int tick = 0; ; tick++) {
            if (onClient(condition::test)) {
                return tick;
            }
            if (tick >= timeout) {
                throw new AssertionError("timed out after " + timeout + " ticks waiting until " + what + " (" + onClient(ClientTestDriver::describe) + ")");
            }
            waitTicks(1);
        }
    }

    private static String describe(Minecraft client) {
        return "screen " + (client.screen == null ? "none" : client.screen.getClass().getName())
                + ", loading overlay " + (client.getOverlay() != null)
                + ", world " + (client.level == null ? "none" : client.level.dimension().identifier());
    }

    /** Waits until the client has ticked {@code count} more times. */
    private void waitTicks(int count) {
        host.waitTicks(count);
    }

    private <T> T onClient(Function<Minecraft, T> action) {
        return host.onClient(action);
    }

    private static <T> T onServer(MinecraftServer server, Function<MinecraftServer, T> action) {
        return ThreadedScenarioHost.onServer(server, action);
    }

    private static <T> T get(CompletableFuture<T> future, String what) {
        return ThreadedScenarioHost.get(future, what);
    }
}
