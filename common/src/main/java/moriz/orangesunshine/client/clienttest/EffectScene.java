package moriz.orangesunshine.client.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.effect.EffectOverrides;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.entity.drug.DrugProperties;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Options;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The fixed test scene of the effect screenshots (Plan 4 Task 6). It expects a flat world with commands and builds
 * everything by command, so both loaders get the same scene: a grass floor at y 4 under the camera, a 9 x 9
 * structure of varied blocks with a water pool, clear weather at time 6000 with ticks frozen, the player at
 * (0, 5, 0) looking south and 10 degrees down, the GUI hidden, FOV 70, no clouds, minimal particles and
 * {@code EffectOverrides.seed(42)}. {@link #tearDown} removes the scene and restores the options.
 */
public final class EffectScene {
    /** The seed every scenario forces ({@code EffectOverrides.seed}). */
    public static final int SEED = 42;
    /** Ticks for the client to show a teleport or block change and for its chunk sections to rebuild. */
    static final int RENDER_TICKS = 200;
    /** Settle ticks after the sections report rendered, so the last section uploads are drawn. */
    static final int SETTLE_TICKS = 10;
    /** The {@link Variant#MOTION} armour stand speed: 3 blocks per second. */
    static final double MOTION_BLOCKS_PER_TICK = 3.0 / 20.0;
    private static final String MOTION_TAG = "os_effect_motion";

    /** The far floor of {@link Variant#SURFACES_FAR} and its strip across the 60-block wraps at x 2040 and 2100. */
    private static final int FAR_X = 2000;
    private static final int FAR_Y = 64;
    private static final int FAR_Z = -1500;
    private static final int FAR_STRIP_END_X = 2110;

    /** The palette of the 9 x 9 structure, row by row from the camera. */
    private static final String[] STRUCTURE_BLOCKS = {"stone_bricks", "oak_planks", "bricks", "white_wool", "cobblestone",
            "red_wool", "spruce_planks", "blue_wool", "sandstone", "yellow_wool", "andesite", "green_wool", "mossy_cobblestone",
            "orange_wool", "polished_granite", "black_wool"};
    /** The floor palette of {@link Variant#SURFACES} (grass, gravel, moss, podzol and log faces). */
    private static final String[] SURFACE_BLOCKS = {"grass_block", "gravel", "moss_block", "podzol", "oak_log[axis=x]"};

    /** The scene variants. {@link #DAY} is the default and the baseline of the existing checks. */
    public enum Variant {
        DAY,
        /** Adds a 9 x 9 floor of grass, gravel, moss, podzol and log faces and looks down 45 degrees. */
        SURFACES,
        /**
         * The {@link #SURFACES} floor at (2000, 64, -1500) with a 3-block strip of it along +x to x 2110 (across the
         * 60-block wraps at 2040 and 2100), the camera at (2000.5, 70, -1500.5) looking down 45 degrees.
         */
        SURFACES_FAR,
        /** Time 18000, glowstone, lanterns and torches behind leaves. */
        NIGHT_LIGHTS,
        /** Ticks run, and a no-AI armour stand crosses the view at 3 blocks per second ({@link #advanceMotion}). */
        MOTION,
        /**
         * The test hallucination ({@code /hallucinate orangesunshine:single_entity}) in front of the camera. The
         * legacy hallucination renderer draws it only while drugged, so the sober baseline shows the plain scene.
         * Task 12 draws it through entity render state from the effect intensities.
         */
        ENTITIES
    }

    private static Saved saved;

    private EffectScene() {
    }

    /** Builds the scene for {@code variant}, moves the camera and waits until the world is drawn. */
    public static void setUp(ScenarioHost host, Variant variant) {
        applyOptions(host);
        // Controller finding C1: the block-light flicker stays at 0 while a scene is up.
        LightPin.pinned = true;
        host.onClient(client -> {
            EffectOverrides.clear();
            EffectOverrides.seed(SEED);
            return null;
        });
        // The volumes are filled by command, so their chunks must be loaded wherever the player is (Task 8: a fill in
        // an unloaded chunk fails "That position is not loaded").
        loadOrigin(host);
        List<String> commands = new ArrayList<>();
        commands.add("tick unfreeze");
        // P4-R13: a status effect left on the player (the smoker's cough Slowness from a world reused across runs)
        // changes the FOV modifier and so the camera of every shot.
        commands.add("effect clear @s");
        commands.add("weather clear");
        commands.add("time set " + (variant == Variant.NIGHT_LIGHTS ? 18000 : 6000));
        commands.add("kill @e[tag=" + MOTION_TAG + "]");
        commands.add("kill @e[type=minecraft:item]");
        clearVolumes(commands);
        buildBase(commands);
        Vec3 camera = new Vec3(0.5, 5, 0.5);
        float pitch = 10f;
        switch (variant) {
            case DAY, ENTITIES -> {
            }
            case SURFACES -> {
                surfaceFloor(commands, -4, 4, 0, 8, 4);
                pitch = 45f;
            }
            case SURFACES_FAR -> {
                camera = new Vec3(FAR_X + 0.5, FAR_Y + 6, FAR_Z + 0.5);
                pitch = 45f;
            }
            case NIGHT_LIGHTS -> nightLights(commands);
            case MOTION -> commands.add(String.format(Locale.ROOT,
                    "summon minecraft:armor_stand -3.5 5 9.5 {NoAI:1b,NoGravity:1b,Invulnerable:1b,ShowArms:1b,Tags:[\"%s\"]}", MOTION_TAG));
        }
        for (String command : commands) {
            host.command(command);
        }
        // The camera of SURFACES_FAR hangs in the air: the player flies, so it does not fall.
        host.onClient(client -> {
            client.player.getAbilities().flying = true;
            client.player.onUpdateAbilities();
            return null;
        });
        teleport(host, camera, pitch);
        if (variant == Variant.SURFACES_FAR) {
            // The far chunks load once the player is there. Forceload keeps the strip loaded for the fills.
            loadFar(host);
            // A stone layer under the floor, so the gravel does not fall.
            host.command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:stone", FAR_X - 4, FAR_Y - 1, FAR_Z, FAR_X + 4, FAR_Y - 1, FAR_Z + 8));
            host.command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:stone", FAR_X + 5, FAR_Y - 1, FAR_Z + 3, FAR_STRIP_END_X, FAR_Y - 1, FAR_Z + 5));
            surfaceFloor(host, FAR_X - 4, FAR_X + 4, FAR_Z, FAR_Z + 8, FAR_Y);
            surfaceFloor(host, FAR_X + 5, FAR_STRIP_END_X, FAR_Z + 3, FAR_Z + 5, FAR_Y);
        }
        if (variant == Variant.ENTITIES) {
            host.command("hallucinate orangesunshine:single_entity 0 5 5");
            // The client adds the hallucination on its next drug update, before the ticks freeze.
            host.waitTicks(10);
        }
        host.command("tick freeze");
        if (variant == Variant.MOTION) {
            host.command("tick unfreeze");
        }
        waitForWorld(host, camera, variant == Variant.SURFACES_FAR);
    }

    /** {@link Variant#MOTION}: moves the armour stand by command each tick for {@code ticks} ticks, back and forth over x -3.5 to 4.5. */
    public static void advanceMotion(ScenarioHost host, int ticks) {
        for (int i = 0; i < ticks; i++) {
            host.command(String.format(Locale.ROOT, "execute as @e[tag=%s,limit=1] at @s run tp @s %s ~ ~",
                    MOTION_TAG, "~" + MOTION_BLOCKS_PER_TICK));
            host.command(String.format(Locale.ROOT, "execute as @e[tag=%s,limit=1] at @s if entity @s[x=4.5,dx=100] run tp @s -3.5 ~ ~", MOTION_TAG));
            host.waitTicks(1);
        }
    }

    /** Turns the camera to {@code yaw} degrees (south is 0) at {@code pitch} and waits until the client has it. */
    public static void look(ScenarioHost host, float yaw, float pitch) {
        host.command(String.format(Locale.ROOT, "tp @s ~ ~ ~ %s %s", yaw, pitch));
        host.waitUntil(() -> host.onClient(client -> Math.abs(client.player.getYRot() - yaw) < 1e-3f
                && Math.abs(client.player.getXRot() - pitch) < 1e-3f), RENDER_TICKS);
        host.waitTicks(2);
    }

    /**
     * Removes the scene and the {@link Variant#ENTITIES} hallucination, unfreezes ticks, sets noon, clears the
     * overrides and restores the client options.
     */
    public static void tearDown(ScenarioHost host) {
        loadOrigin(host);
        loadFar(host);
        List<String> commands = new ArrayList<>();
        commands.add("kill @e[tag=" + MOTION_TAG + "]");
        clearVolumes(commands);
        commands.add(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:air", FAR_X - 4, FAR_Y - 1, FAR_Z, FAR_X + 4, FAR_Y, FAR_Z + 8));
        commands.add(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:air", FAR_X + 5, FAR_Y - 1, FAR_Z + 3, FAR_STRIP_END_X, FAR_Y, FAR_Z + 5));
        commands.add("tick unfreeze");
        commands.add("time set noon");
        commands.add("forceload remove all");
        for (String command : commands) {
            host.command(command);
        }
        host.onClient(client -> {
            EffectOverrides.clear();
            // The test hallucination lives only on the client: no command removes it.
            if (client.player != null) {
                DrugProperties.of(client.player).getHallucinations().getEntities().clear();
            }
            return null;
        });
        restoreOptions(host);
        LightPin.pinned = false;
    }

    // Loading

    /** Forceloads the origin volume and waits until its corners are loaded. */
    private static void loadOrigin(ScenarioHost host) {
        host.command("forceload add -12 -4 12 24");
        waitLoaded(host, -12, -4);
        waitLoaded(host, 12, 24);
    }

    /** Forceloads the {@link Variant#SURFACES_FAR} floor and strip and waits until their corners are loaded. */
    private static void loadFar(ScenarioHost host) {
        host.command(String.format(Locale.ROOT, "forceload add %d %d %d %d", FAR_X - 8, FAR_Z - 8, FAR_STRIP_END_X + 8, FAR_Z + 16));
        waitLoaded(host, FAR_X - 8, FAR_Z - 8);
        waitLoaded(host, FAR_STRIP_END_X + 8, FAR_Z + 16);
    }

    /** Ticks until the server has the chunk of ({@code x}, {@code z}) loaded: {@code execute if loaded} fails until then. */
    private static void waitLoaded(ScenarioHost host, int x, int z) {
        String probe = String.format(Locale.ROOT, "execute if loaded %d 0 %d", x, z);
        for (int tick = 0; ; tick++) {
            try {
                host.command(probe);
                return;
            } catch (AssertionError e) {
                if (tick >= RENDER_TICKS) {
                    throw new AssertionError("the chunk at " + x + ", " + z + " is not loaded after " + RENDER_TICKS + " ticks", e);
                }
                host.waitTicks(1);
            }
        }
    }

    // Building

    private static void clearVolumes(List<String> commands) {
        // The ground goes last. Without it the lanterns and torches of a night scene break, and their items and break
        // particles stay in the next picture, because the ticks freeze.
        commands.add("fill -12 5 -4 12 12 24 minecraft:air");
        commands.add("fill -12 3 -4 12 4 24 minecraft:air");
    }

    private static void buildBase(List<String> commands) {
        // Two layers, so the water pool holds.
        commands.add("fill -12 3 -4 12 3 24 minecraft:stone");
        commands.add("fill -12 4 -4 12 4 24 minecraft:grass_block");
        // The 9 x 9 structure in front of the camera: a patterned floor and pillars of varied blocks and heights.
        for (int dz = 0; dz < 9; dz++) {
            for (int dx = 0; dx < 9; dx++) {
                String block = STRUCTURE_BLOCKS[(dx * 7 + dz * 3) % STRUCTURE_BLOCKS.length];
                commands.add(String.format(Locale.ROOT, "setblock %d 4 %d minecraft:%s", dx - 4, dz + 6, block));
            }
        }
        commands.add("fill -1 4 9 1 4 11 minecraft:water");
        for (int dx = 0; dx < 9; dx += 2) {
            int height = 1 + (dx * 5) % 4;
            String block = STRUCTURE_BLOCKS[(dx + 3) % STRUCTURE_BLOCKS.length];
            commands.add(String.format(Locale.ROOT, "fill %d 5 14 %d %d 14 minecraft:%s", dx - 4, dx - 4, 4 + height, block));
        }
        commands.add("fill -3 5 12 -2 6 12 minecraft:glass");
        commands.add("fill 2 5 12 3 6 12 minecraft:oak_leaves[persistent=true]");
        commands.add("setblock 2 5 7 minecraft:gold_block");
        commands.add("setblock -4 5 6 minecraft:oak_log");
        commands.add("setblock 4 5 6 minecraft:birch_log");
    }

    private static void surfaceFloor(List<String> commands, int x0, int x1, int z0, int z1, int y) {
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                commands.add(String.format(Locale.ROOT, "setblock %d %d %d minecraft:%s", x, y, z, surfaceBlock(x, z)));
            }
        }
    }

    private static void surfaceFloor(ScenarioHost host, int x0, int x1, int z0, int z1, int y) {
        List<String> commands = new ArrayList<>();
        surfaceFloor(commands, x0, x1, z0, z1, y);
        for (String command : commands) {
            host.command(command);
        }
    }

    /** A fixed irregular pattern, so the floor has no 60-block period of its own. */
    private static String surfaceBlock(int x, int z) {
        int h = Math.floorMod(x * 73856093 ^ z * 19349663, 1000);
        return SURFACE_BLOCKS[h % SURFACE_BLOCKS.length];
    }

    private static void nightLights(List<String> commands) {
        // A leaf screen with gaps: the lights behind it show through.
        for (int y = 5; y <= 7; y++) {
            for (int x = -4; x <= 4; x++) {
                if ((x + y) % 2 == 0) {
                    commands.add(String.format(Locale.ROOT, "setblock %d %d 11 minecraft:oak_leaves[persistent=true]", x, y));
                }
            }
        }
        commands.add("fill -4 5 12 4 7 12 minecraft:air");
        commands.add("setblock -3 6 12 minecraft:glowstone");
        commands.add("setblock 3 6 12 minecraft:glowstone");
        commands.add("setblock -1 5 12 minecraft:lantern");
        commands.add("setblock 1 5 12 minecraft:lantern");
        commands.add("setblock 0 5 12 minecraft:torch");
        commands.add("setblock 0 5 5 minecraft:torch");
        commands.add("setblock -2 5 6 minecraft:lantern");
    }

    /**
     * The block light at one place of {@link Variant#NIGHT_LIGHTS} as the client and the server know it, and the least
     * value the client must have.
     */
    record LightProbe(String place, int x, int y, int z, int expected, int client, int server) {
    }

    /** Reads the block light beside the lights of {@link Variant#NIGHT_LIGHTS} and on the grass at the frame bottom. */
    static List<LightProbe> nightProbes(ScenarioHost host) {
        return List.of(
                probe(host, "above the near lantern", -2, 6, 6, 14),
                probe(host, "above the near torch", 0, 6, 5, 13),
                probe(host, "above the far lantern", 1, 6, 12, 14),
                probe(host, "on the grass at the frame bottom", 0, 5, 2, 11));
    }

    private static LightProbe probe(ScenarioHost host, String place, int x, int y, int z, int expected) {
        BlockPos pos = new BlockPos(x, y, z);
        return host.onClient(client -> {
            IntegratedServer server = client.getSingleplayerServer();
            return new LightProbe(place, x, y, z, expected, client.level.getBrightness(LightLayer.BLOCK, pos),
                    server == null ? -1 : server.overworld().getBrightness(LightLayer.BLOCK, pos));
        });
    }

    private static void teleport(ScenarioHost host, Vec3 camera, float pitch) {
        host.command(String.format(Locale.ROOT, "tp @s %s %s %s 0 %s", camera.x, camera.y, camera.z, pitch));
        host.waitUntil(() -> host.onClient(client -> client.player.position().distanceTo(camera) < 0.01
                && Math.abs(client.player.getXRot() - pitch) < 1e-3f && Math.abs(client.player.getYRot()) < 1e-3f), RENDER_TICKS);
    }

    /**
     * Waits until the scene is drawn and lit (controller finding C2): the chunk sections render, the server light
     * engine has finished the scene chunks and has sent their light, the client light engine has no pending work, and
     * the sections the light changed are rebuilt. Each wait fails with its name at its cap.
     */
    private static void waitForWorld(ScenarioHost host, Vec3 camera, boolean far) {
        int cx = (int) Math.floor(camera.x) >> 4;
        int cz = (int) Math.floor(camera.z) >> 4;
        waitFor(host, "the camera chunk sections render", () -> host.onClient(client -> client.level != null
                && client.level.hasChunk(cx, cz) && client.levelRenderer.hasRenderedAllSections()), RENDER_TICKS * 3);
        if (far) {
            sendLight(host, FAR_X - 8, FAR_Z - 8, FAR_STRIP_END_X + 8, FAR_Z + 16);
        } else {
            sendLight(host, -12, -4, 12, 24);
        }
        host.waitTicks(SETTLE_TICKS);
        waitFor(host, "the client light engine has no pending work", () -> host.onClient(client ->
                !client.level.getLightEngine().hasLightWork()), RENDER_TICKS);
        // Fabric: a freshly generated far chunk can reach the client before its sky light (review M11, a black
        // SURFACES_FAR floor). The top of the column under the camera is open to the sky, so it needs sky light.
        BlockPos column = BlockPos.containing(camera.x, 0, camera.z);
        waitFor(host, "the client has sky light on the ground under the camera", () -> host.onClient(client -> {
            int top = client.level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
            return client.level.getBrightness(LightLayer.SKY, column.atY(top)) > 0;
        }), RENDER_TICKS * 3);
        host.waitTicks(SETTLE_TICKS);
        waitFor(host, "the relit sections render", () -> host.onClient(client ->
                client.levelRenderer.hasRenderedAllSections()), RENDER_TICKS);
        host.waitFrames(3);
    }

    /**
     * Sends the client the finished light of every scene chunk between two block columns (review M11, controller
     * finding C2). A scene is built while the player is far away, and the chunks can reach the client before the server
     * light engine has worked through the build. The server then sends no light update: {@code ChunkHolder} sends
     * light only to players at the edge of their view distance, because a client computes the light of each block
     * change it receives, and here the blocks came with the chunk. The client light stayed 0 for good beside the
     * night lanterns and on the far floor. So the server waits for its light engine and sends all light sections.
     */
    private static void sendLight(ScenarioHost host, int x0, int z0, int x1, int z1) {
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(x0 >> 4, z0 >> 4), new ChunkPos(x1 >> 4, z1 >> 4)).toList();
        CompletableFuture<?> sent = host.onClient(client -> {
            IntegratedServer server = client.getSingleplayerServer();
            if (server == null) {
                return CompletableFuture.completedFuture(null);
            }
            ServerLevel level = server.overworld();
            CompletableFuture<?>[] lit = chunks.stream()
                    .map(c -> level.getChunkSource().getLightEngine().waitForPendingTasks(c.x, c.z))
                    .toArray(CompletableFuture[]::new);
            return CompletableFuture.allOf(lit).thenRunAsync(() -> {
                for (ServerPlayer player : level.players()) {
                    for (ChunkPos chunk : chunks) {
                        player.connection.send(new ClientboundLightUpdatePacket(chunk, level.getChunkSource().getLightEngine(), null, null));
                    }
                }
            }, server);
        });
        waitFor(host, "the server light engine finishes the scene and sends its light", sent::isDone, RENDER_TICKS);
        sent.join();
    }

    private static void waitFor(ScenarioHost host, String what, BooleanSupplier condition, int maxTicks) {
        for (int tick = 0; !condition.getAsBoolean(); tick++) {
            if (tick >= maxTicks) {
                throw new AssertionError("scene setup: " + what + " did not happen within " + maxTicks + " ticks");
            }
            host.waitTicks(1);
        }
    }

    // Options

    private record Saved(boolean hideGui, int fov, CloudStatus clouds, ParticleStatus particles, boolean smokersCough,
            InactivityFpsLimit inactivityFpsLimit) {
    }

    /** The substance config the integrated or in-process server reads. The scene client and server share one JVM. */
    private static SubstanceConfig substances() {
        return OrangeSunshine.getConfig().balancing.substances;
    }

    private static void applyOptions(ScenarioHost host) {
        host.onClient(client -> {
            Options options = client.options;
            if (saved == null) {
                saved = new Saved(options.hideGui, options.fov().get(), options.cloudStatus().get(), options.particles().get(),
                        substances().smokersCough, options.inactivityFpsLimit().get());
            }
            // P4-R13: a smoking history saved in the test world makes the smoker's cough add a random Slowness, which
            // zooms the camera. The cough is off while the scene is up, as in DoseTests.
            substances().smokersCough = false;
            options.hideGui = true;
            options.fov().set(70);
            options.cloudStatus().set(CloudStatus.OFF);
            options.particles().set(ParticleStatus.MINIMAL);
            // The scenarios send no input, so the AFK limit would hold the client at 30 fps after 60 s and at 10 fps
            // after 10 min. Frame-rate checks (review I18 and I19) need the real rate.
            options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
            return null;
        });
    }

    private static void restoreOptions(ScenarioHost host) {
        Saved s = saved;
        if (s == null) {
            return;
        }
        host.onClient(client -> {
            Options options = client.options;
            options.hideGui = s.hideGui();
            options.fov().set(s.fov());
            options.cloudStatus().set(s.clouds());
            options.particles().set(s.particles());
            substances().smokersCough = s.smokersCough();
            options.inactivityFpsLimit().set(s.inactivityFpsLimit());
            return null;
        });
        saved = null;
    }
}
