package moriz.orangesunshine.fabric.clienttest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.fabric.clienttest.PlaytestDrugs.State;
import moriz.orangesunshine.fabric.clienttest.PlaytestDrugs.Tier;
import moriz.orangesunshine.fabric.clienttest.Screenshots.Shot;
import moriz.orangesunshine.fluid.SimpleFluid;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.lwjgl.glfw.GLFW;

/**
 * Client playtest in a singleplayer world (Plan 1b Task 4): a flat creative world, every drug at
 * the light and the heavy tier, every machine screen, every block entity renderer, and the
 * in-game check of art batches 2 and 3 (every block, crop and fluid). Each part takes its cases
 * from the registries of the {@code orangesunshine} namespace. Screenshots and
 * {@code results.json} go to {@code build/playtest/fabric-client-sp/}.
 *
 * <p>The player stands at {@link #STAND} and looks south. Each case puts its blocks in front of
 * the player, on or in the grass block {@link #GROUND}, and clears {@link #AREA_FROM} to
 * {@link #AREA_TO} afterwards.
 */
public class SingleplayerPlaytest implements FabricClientGameTest {
    private static final String SUITE = "fabric-client-sp";
    /** Checks that fail because of a known finding (docs/playtest-findings.md), mapped to that finding. */
    private static final Map<String, String> KNOWN_GAPS = Map.of();

    /** Superflat: bedrock at y -64, dirt -63 and -62, grass -61. */
    private static final Vec3 STAND = new Vec3(0.5, -60, 0.5);
    private static final BlockPos GROUND = new BlockPos(0, -61, 2);
    private static final BlockPos TARGET = GROUND.above();
    /** The space a placed block may take: a mash tub is 3 by 3, a door 2 high. */
    private static final BlockPos AREA_FROM = new BlockPos(-2, -61, 1);
    private static final BlockPos AREA_TO = new BlockPos(2, -56, 4);
    /** The drug shots look at the horizon over the empty plain. */
    private static final Vec3 HORIZON = new Vec3(0.5, -58.5, 40);
    /** Place without neighbour updates, so a plant off its soil stays, and without drops. */
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    /** Ticks for the client to receive a dose (Plan 1b: client state matches within 40 ticks). */
    private static final int SYNC_TICKS = 40;
    /** Ticks for a drug to reach its peak (the active value rises for about 47 ticks at heavy). */
    private static final int PEAK_TICKS = 200;
    /** Ticks for a cleared drug to reach 0 again. */
    private static final int CLEAR_TICKS = 200;
    /** Ticks for a screen to open after the right-click. */
    private static final int SCREEN_TICKS = 40;
    /** Ticks for the client to show a block change and for its chunk section to rebuild. */
    private static final int RENDER_TICKS = 100;

    @Override
    public void runTest(ClientGameTestContext context) {
        PlaytestResults results = new PlaytestResults(SUITE, KNOWN_GAPS);
        try {
            results.record("common_mods_profile", PlaytestProfile.problems());
            try (TestSingleplayerContext singleplayer = context.worldBuilder()
                    .adjustSettings(settings -> {
                        settings.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                        settings.setAllowCommands(true);
                    })
                    .create()) {
                TestServerContext server = singleplayer.getServer();
                prepareWorld(context, singleplayer, server);
                drugs(context, results);
                machines(context, server, results);
                blockEntities(context, server, results);
                blockArt(context, server, results);
            }
            results.record("client_log_has_no_missing_art", MissingArt.logProblems());
        } catch (RuntimeException | AssertionError e) {
            results.record("run_completes", List.of("the playtest stopped: " + e));
            throw e;
        } finally {
            // The option outlives the world: the next playtest starts with the HUD shown.
            setHideGui(context, false);
            results.finish();
        }
    }

    private static void prepareWorld(ClientGameTestContext context, TestSingleplayerContext singleplayer, TestServerContext server) {
        singleplayer.getClientWorld().waitForChunksRender();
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
        clearArea(server);
        singleplayer.getClientWorld().waitForChunksRender();
    }

    // Drugs

    /**
     * Each drug at the light and at the heavy tier ({@link Tier}): the player doses with
     * {@code /drug @s set}, the shot is taken at the peak of the active value on the client, and
     * the dose is then set to 0 until the active value is 0 again.
     */
    private static void drugs(ClientGameTestContext context, PlaytestResults results) {
        setHideGui(context, false);
        for (DrugType type : PlaytestDrugs.all()) {
            for (Tier tier : List.of(Tier.LIGHT, Tier.HEAVY)) {
                String name = "drug_" + type.id().getPath() + "_" + tier.label();
                results.run(name, () -> doseAndShoot(context, results, type, tier, name));
            }
        }
    }

    private static List<String> doseAndShoot(ClientGameTestContext context, PlaytestResults results, DrugType type, Tier tier, String name) {
        List<String> problems = new ArrayList<>();
        // Some drugs turn the camera (alcohol sways it), so every dose starts from the horizon view.
        lookAt(context, HORIZON);
        sendCommand(context, PlaytestDrugs.setCommand("@s", type, tier.value));
        try {
            int synced = Ticks.until(context, SYNC_TICKS, "the client receives the " + type.id() + " dose", () -> clientState(context, type).dose() > 0);
            int peak = waitForPeak(context, type);
            Shot shot = Screenshots.take(context, results.dir(), name);
            problems.addAll(shot.luminanceProblems());
            OrangeSunshine.LOGGER.info("[playtest] {}: dose arrived after {} ticks, peak after {} more ticks, client {}",
                    name, synced, peak, clientState(context, type));
        } finally {
            sendCommand(context, PlaytestDrugs.setCommand("@s", type, 0));
        }
        Ticks.until(context, CLEAR_TICKS, type.id() + " clears on the client", () -> clientState(context, type).active() == 0);
        return problems;
    }

    /** Ticks until the client's active value stops rising and returns the ticks waited. */
    private static int waitForPeak(ClientGameTestContext context, DrugType type) {
        double previous = -1;
        for (int tick = 0; tick <= PEAK_TICKS; tick++) {
            double active = clientState(context, type).active();
            if (active > 0 && active <= previous) {
                return tick;
            }
            previous = active;
            context.waitTick();
        }
        throw new AssertionError("the active value of " + type.id() + " still rose after " + PEAK_TICKS + " ticks");
    }

    private static State clientState(ClientGameTestContext context, DrugType type) {
        return context.computeOnClient(client -> State.of(client.player, type));
    }

    // Machines

    /**
     * Each block with a block entity of the mod is placed from its item and right-clicked with an
     * empty hand. A block that opens a screen is a machine and gets the shot {@code gui_<id>}.
     * A block that opens nothing fails when its block entity is a {@link MenuProvider} or when
     * another block of its block entity type opens a screen. Every menu type of the mod must
     * open from some block ({@code every_menu_opens_from_a_block}).
     */
    private static void machines(ClientGameTestContext context, TestServerContext server, PlaytestResults results) {
        setHideGui(context, false);
        Map<Block, BlockEntity> candidates = context.computeOnClient(client -> machineCandidates());
        Map<BlockEntityType<?>, Set<MenuType<?>>> menusByType = new LinkedHashMap<>();
        Map<Block, String> opensNothing = new LinkedHashMap<>();
        Set<MenuType<?>> opened = new LinkedHashSet<>();
        candidates.forEach((block, blockEntity) -> {
            String name = "gui_" + path(block);
            try {
                placeFromItem(context, server, block);
                Optional<MenuType<?>> menu = rightClickForScreen(context, results, name);
                menu.ifPresentOrElse(type -> {
                    opened.add(type);
                    menusByType.computeIfAbsent(blockEntity.getType(), key -> new LinkedHashSet<>()).add(type);
                }, () -> opensNothing.put(block, "right-click opens no screen"));
            } catch (AssertionError e) {
                opensNothing.put(block, String.valueOf(e.getMessage()));
            } finally {
                closeScreen(context);
                clearArea(server);
            }
        });
        opensNothing.forEach((block, reason) -> {
            BlockEntity blockEntity = candidates.get(block);
            if (blockEntity instanceof MenuProvider || menusByType.containsKey(blockEntity.getType())) {
                results.record("gui_" + path(block), List.of(reason + ", but its block entity "
                        + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType()) + " has a menu"));
            } else {
                OrangeSunshine.LOGGER.info("[playtest] {} is not a machine: {}", path(block), reason);
            }
        });
        results.record("every_menu_opens_from_a_block", BuiltInRegistries.MENU.stream()
                .filter(type -> isOurs(BuiltInRegistries.MENU.getKey(type)) && !opened.contains(type))
                .map(type -> BuiltInRegistries.MENU.getKey(type) + " opened from no block")
                .toList());
    }

    /** The mod's blocks that place from their own item and have a block entity of the mod, with that block entity. */
    private static Map<Block, BlockEntity> machineCandidates() {
        Map<Block, BlockEntity> candidates = new LinkedHashMap<>();
        for (Block block : modBlocks()) {
            if (block instanceof EntityBlock entityBlock && block.asItem() instanceof BlockItem item && item.getBlock() == block) {
                BlockEntity blockEntity = entityBlock.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
                if (blockEntity != null && isOurs(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType()))) {
                    candidates.put(block, blockEntity);
                }
            }
        }
        return candidates;
    }

    /**
     * Right-clicks the block at {@link #TARGET} with an empty hand. The crosshair may rest on
     * another block of the mod: a mash tub places edge blocks around its centre, and they
     * pass the click to it. If a container screen opens, takes the shot {@code name} and returns the menu type.
     */
    private static Optional<MenuType<?>> rightClickForScreen(ClientGameTestContext context, PlaytestResults results, String name) {
        BlockPos aim = context.computeOnClient(client -> client.level.getBlockState(TARGET).isAir() ? null : TARGET);
        if (aim == null) {
            throw new AssertionError("nothing at " + TARGET.toShortString() + " to right-click");
        }
        lookAtBlock(context, aim);
        Ticks.until(context, 5, "the crosshair is on a block of the mod", () -> context.computeOnClient(client ->
                client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                        && isOurs(BuiltInRegistries.BLOCK.getKey(client.level.getBlockState(hit.getBlockPos()).getBlock()))));
        context.getInput().pressKey(options -> options.keyUse);
        for (int tick = 0; tick < SCREEN_TICKS; tick++) {
            context.waitTick();
            if (context.computeOnClient(client -> client.screen != null)) {
                break;
            }
        }
        if (!context.computeOnClient(client -> client.screen instanceof AbstractContainerScreen<?>)) {
            String screen = context.computeOnClient(client -> client.screen == null ? null : client.screen.getClass().getName());
            if (screen != null) {
                throw new AssertionError("right-click opens " + screen + ", not a container screen");
            }
            OrangeSunshine.LOGGER.info("[playtest] {}: no screen {} ticks after the right-click: {}", name, SCREEN_TICKS, context.computeOnClient(client ->
                    "hit " + client.hitResult.getType() + " " + (client.hitResult instanceof BlockHitResult hit ? hit.getBlockPos().toShortString() + " " + client.level.getBlockState(hit.getBlockPos()) : "")
                            + ", player at " + client.player.position() + ", using item " + client.player.isUsingItem()
                            + ", hands busy " + client.player.isHandsBusy() + ", sneaking " + client.player.isShiftKeyDown()
                            + ", main hand " + client.player.getMainHandItem()));
            return Optional.empty();
        }
        // The menu data (block position, tank contents) arrives with the screen and the next ticks.
        context.waitTicks(2);
        MenuType<?> type = context.computeOnClient(client -> client.player.containerMenu.getType());
        Shot shot = Screenshots.take(context, results.dir(), name);
        results.record(name, shot.luminanceProblems());
        return Optional.of(type);
    }

    private static void closeScreen(ClientGameTestContext context) {
        if (context.computeOnClient(client -> client.screen != null)) {
            context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
            context.waitFor(client -> client.screen == null, SCREEN_TICKS);
        }
    }

    // Block entities

    /**
     * Each block entity type of the mod with a renderer: its first valid block of the mod is
     * placed and gets the shot {@code be_<id>}.
     */
    private static void blockEntities(ClientGameTestContext context, TestServerContext server, PlaytestResults results) {
        setHideGui(context, true);
        List<BlockEntityType<?>> types = BuiltInRegistries.BLOCK_ENTITY_TYPE.stream()
                .filter(type -> isOurs(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type)))
                .sorted(Comparator.comparing(BuiltInRegistries.BLOCK_ENTITY_TYPE::getKey))
                .toList();
        for (BlockEntityType<?> type : types) {
            String name = "be_" + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).getPath();
            Optional<BlockState> state = modBlocks().stream().map(Block::defaultBlockState).filter(type::isValid).findFirst();
            if (state.isEmpty()) {
                results.record(name, List.of("no block of the mod is valid for this block entity type"));
                continue;
            }
            boolean rendered = context.computeOnClient(client -> client.getBlockEntityRenderDispatcher()
                    .getRenderer(type.create(BlockPos.ZERO, state.get())) != null);
            if (rendered) {
                results.run(name, () -> {
                    try {
                        placeState(context, server, TARGET, state.get());
                        List<String> problems = new ArrayList<>(Screenshots.take(context, results.dir(), name).artProblems());
                        if (!context.computeOnClient(client -> client.level.getBlockEntity(TARGET) != null
                                && client.level.getBlockEntity(TARGET).getType() == type)) {
                            problems.add("the client has no " + name.substring(3) + " block entity at the placed block");
                        }
                        return problems;
                    } finally {
                        clearArea(server);
                    }
                });
            }
        }
    }

    // Art batches 2 and 3

    /**
     * Every block of the mod with an item, every crop at age 0 and at its last age, and every
     * fluid of the mod as a source: each gets a shot ({@code block_<id>}, {@code block_<id>_age<n>},
     * {@code fluid_<id>}) that must show no missing texture, and each placed block state must have
     * a model whose textures all resolve. {@code block_models_resolve} checks every state of every
     * block of the mod the same way, also the ones without an item.
     */
    private static void blockArt(ClientGameTestContext context, TestServerContext server, PlaytestResults results) {
        setHideGui(context, true);
        List<BlockState> allStates = modBlocks().stream().flatMap(block -> block.getStateDefinition().getPossibleStates().stream()).toList();
        results.record("block_models_resolve", context.computeOnClient(client -> MissingArt.modelProblems(client, allStates)));
        for (Block block : modBlocks()) {
            Optional<IntegerProperty> age = ageProperty(block);
            if (age.isPresent()) {
                List<Integer> ages = age.get().getPossibleValues();
                for (int value : new LinkedHashSet<>(List.of(ages.getFirst(), ages.getLast()))) {
                    String name = "block_" + path(block) + "_age" + value;
                    BlockState state = block.defaultBlockState().setValue(age.get(), value);
                    results.run(name, () -> shootBlock(context, server, results, name, () -> placeState(context, server, TARGET, state)));
                }
            } else if (block.asItem() != Items.AIR) {
                String name = "block_" + path(block);
                results.run(name, () -> shootBlock(context, server, results, name, () -> {
                    if (block.asItem() instanceof BlockItem item && item.getBlock() == block) {
                        placeFromItem(context, server, block);
                    } else {
                        // A wall sign or other variant whose item places another block.
                        placeState(context, server, TARGET, block.defaultBlockState());
                    }
                }));
            }
        }
        for (Fluid fluid : modSourceFluids()) {
            String name = "fluid_" + BuiltInRegistries.FLUID.getKey(fluid).getPath();
            results.run(name, () -> {
                try {
                    placeState(context, server, GROUND, fluid.defaultFluidState().createLegacyBlock());
                    lookAt(context, Vec3.atCenterOf(GROUND).add(0, 0.5, 0));
                    context.waitTick();
                    List<String> problems = new ArrayList<>(Screenshots.take(context, results.dir(), name).artProblems());
                    FluidState placed = context.computeOnClient(client -> client.level.getFluidState(GROUND));
                    if (placed.getType() != fluid) {
                        problems.add("the block of the fluid holds " + BuiltInRegistries.FLUID.getKey(placed.getType()) + " on the client");
                    }
                    problems.addAll(context.computeOnClient(client -> MissingArt.fluidProblems(client, GROUND, placed)));
                    return problems;
                } finally {
                    clearArea(server);
                }
            });
        }
    }

    /** Places a block with {@code place}, looks at it and takes the shot {@code name}. */
    private static List<String> shootBlock(ClientGameTestContext context, TestServerContext server, PlaytestResults results, String name, Runnable place) {
        try {
            place.run();
            List<BlockState> placed = server.computeOnServer(minecraftServer -> placedStates(minecraftServer.overworld()));
            if (placed.isEmpty()) {
                return List.of("nothing was placed");
            }
            lookAtBlock(context, TARGET);
            context.waitTick();
            List<String> problems = new ArrayList<>(Screenshots.take(context, results.dir(), name).artProblems());
            problems.addAll(context.computeOnClient(client -> MissingArt.modelProblems(client, placed)));
            return problems;
        } finally {
            clearArea(server);
        }
    }

    // World helpers

    /**
     * Places {@code block} from its item on the top of {@link #GROUND}, as a right-click of the
     * player would (the item's own placement: facing, the other half of a door, the parts of a
     * mash tub). The player first looks at that spot, so the facing does not depend on where
     * an earlier step left the view. Falls back to the default state when the item places
     * nothing there, for example a plant that needs other soil.
     */
    private static void placeFromItem(ClientGameTestContext context, TestServerContext server, Block block) {
        InteractionResult result = server.computeOnServer(minecraftServer -> {
            ServerPlayer player = onlyPlayer(minecraftServer);
            ItemStack stack = new ItemStack(block.asItem());
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(GROUND).add(0, 0.5, 0), Direction.UP, GROUND, false);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, hit.getLocation());
            return stack.useOn(new UseOnContext(player.level(), player, InteractionHand.MAIN_HAND, stack, hit));
        });
        if (!result.consumesAction() || server.computeOnServer(minecraftServer -> minecraftServer.overworld().getBlockState(TARGET).isAir())) {
            OrangeSunshine.LOGGER.info("[playtest] the item of {} places nothing on grass ({}), placing its default state", path(block), result);
            placeState(context, server, TARGET, block.defaultBlockState());
        } else {
            waitForClientBlock(context, TARGET, server.computeOnServer(minecraftServer -> minecraftServer.overworld().getBlockState(TARGET)));
        }
    }

    /** Sets {@code state} at {@code pos} without neighbour updates and waits until the client shows it. */
    private static void placeState(ClientGameTestContext context, TestServerContext server, BlockPos pos, BlockState state) {
        server.runOnServer(minecraftServer -> minecraftServer.overworld().setBlock(pos, state, PLACE_FLAGS));
        waitForClientBlock(context, pos, state);
    }

    private static void waitForClientBlock(ClientGameTestContext context, BlockPos pos, BlockState state) {
        context.waitFor(client -> client.level.getBlockState(pos) == state, RENDER_TICKS);
        context.waitFor(client -> client.levelRenderer.hasRenderedAllSections(), RENDER_TICKS);
    }

    /** The non-air block states in the area, as placed (multi-block structures give several). */
    private static List<BlockState> placedStates(ServerLevel level) {
        List<BlockState> states = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(AREA_FROM.above(), AREA_TO)) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                states.add(state);
            }
        }
        return states;
    }

    /** Removes everything above the grass in the area, puts the grass back and removes dropped items. */
    private static void clearArea(TestServerContext server) {
        server.runOnServer(minecraftServer -> {
            ServerLevel level = minecraftServer.overworld();
            for (BlockPos pos : BlockPos.betweenClosed(AREA_FROM, AREA_TO)) {
                BlockState state = pos.getY() == GROUND.getY() ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
                if (level.getBlockState(pos) != state) {
                    level.setBlock(pos, state, PLACE_FLAGS);
                }
            }
        });
        server.runCommand("kill @e[type=minecraft:item]");
    }

    private static ServerPlayer onlyPlayer(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.size() != 1) {
            throw new AssertionError("expected one player, found " + players.size());
        }
        return players.getFirst();
    }

    // Client helpers

    private static void sendCommand(ClientGameTestContext context, String command) {
        context.runOnClient(client -> client.player.connection.sendCommand(command));
    }

    private static void setHideGui(ClientGameTestContext context, boolean hide) {
        context.runOnClient(client -> client.options.hideGui = hide);
    }

    private static void lookAt(ClientGameTestContext context, Vec3 point) {
        context.runOnClient(client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, point));
    }

    /** Looks at the middle of the block's outline, so a small block (a flask) is hit too. */
    private static void lookAtBlock(ClientGameTestContext context, BlockPos pos) {
        Vec3 point = context.computeOnClient(client -> {
            VoxelShape shape = client.level.getBlockState(pos).getShape(client.level, pos);
            return shape.isEmpty() ? Vec3.atCenterOf(pos) : shape.bounds().getCenter().add(Vec3.atLowerCornerOf(pos));
        });
        lookAt(context, point);
    }

    // Registry helpers

    private static List<Block> modBlocks() {
        return BuiltInRegistries.BLOCK.stream()
                .filter(block -> isOurs(BuiltInRegistries.BLOCK.getKey(block)))
                .sorted(Comparator.comparing(BuiltInRegistries.BLOCK::getKey))
                .toList();
    }

    /**
     * The mod's fluids that are sources (each mod fluid has a source and a flowing fluid). The
     * fluid {@link SimpleFluid#EMPTY_KEY} is left out: it stands for an empty tank and has no
     * block by design ({@code PhysicalFluid}), so it never shows in the world.
     */
    private static List<Fluid> modSourceFluids() {
        return BuiltInRegistries.FLUID.stream()
                .filter(fluid -> isOurs(BuiltInRegistries.FLUID.getKey(fluid)) && fluid.isSource(fluid.defaultFluidState()))
                .filter(fluid -> !BuiltInRegistries.FLUID.getKey(fluid).equals(SimpleFluid.EMPTY_KEY))
                .sorted(Comparator.comparing(BuiltInRegistries.FLUID::getKey))
                .toList();
    }

    /** A crop: a block with the integer property {@code age}. */
    private static Optional<IntegerProperty> ageProperty(Block block) {
        return block.getStateDefinition().getProperties().stream()
                .filter(property -> property instanceof IntegerProperty && property.getName().equals("age"))
                .map(IntegerProperty.class::cast)
                .findFirst();
    }

    private static boolean isOurs(Identifier id) {
        return id != null && id.getNamespace().equals(OrangeSunshine.MOD_ID);
    }

    private static String path(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }
}
