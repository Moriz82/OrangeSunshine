package moriz.orangesunshine.fabric.clienttest;

import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.HORIZON;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.RENDER_TICKS;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.clientState;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.lookAt;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.onlyPlayer;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.sendCommand;
import static moriz.orangesunshine.fabric.clienttest.ClientPlaytests.setHideGui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleSupplier;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.AlcoholicFluid;
import moriz.orangesunshine.fluid.FluidVolumes;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.item.PSItems;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import moriz.orangesunshine.test.PlaytestDrugs;
import moriz.orangesunshine.test.PlaytestDrugs.Channel;
import moriz.orangesunshine.test.PlaytestDrugs.State;
import moriz.orangesunshine.test.PlaytestDrugs.Tier;
import moriz.orangesunshine.test.PlaytestResults;
import moriz.orangesunshine.test.PlaytestSubstances;
import moriz.orangesunshine.test.PlaytestVillagers;
import moriz.orangesunshine.test.ScreenshotChecks.Shot;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.lwjgl.glfw.GLFW;

/**
 * Client playtest in a singleplayer world (Plan 1b Task 4): a flat creative world, every drug
 * channel (game-only state and substance, Plan 3 Task 16) at the light and the heavy tier, a
 * substance dose (Plan 3 Task 4), every machine screen, every block entity renderer, and the
 * in-game check of art batches 2 and 3 (every block, crop and fluid). Each part takes its cases
 * from the registries of the {@code orangesunshine} namespace. Last, Dr. Fleur (Plan 3 Task 14)
 * stands beside a vanilla farmer. Screenshots and
 * {@code results.json} go to {@code build/playtest/fabric-client-sp/}.
 *
 * <p>The player stands at {@link ClientPlaytests#STAND} and looks south. Each case puts its
 * blocks in front of the player, on or in the grass block {@link #GROUND}, and clears
 * {@link #AREA_FROM} to {@link #AREA_TO} afterwards.
 */
public class SingleplayerPlaytest implements FabricClientGameTest {
    private static final String SUITE = "fabric-client-sp";
    /** Checks that fail because of a known finding (docs/playtest-findings.md), mapped to that finding. */
    private static final Map<String, String> KNOWN_GAPS = Map.of();

    /** The grass block in front of {@link ClientPlaytests#STAND}. */
    private static final BlockPos GROUND = new BlockPos(0, -61, 2);
    private static final BlockPos TARGET = GROUND.above();
    /** The space a placed block may take: a mash tub is 3 by 3, a door 2 high. */
    private static final BlockPos AREA_FROM = new BlockPos(-2, -61, 1);
    private static final BlockPos AREA_TO = new BlockPos(2, -56, 4);
    /** Place without neighbour updates, so a plant off its soil stays, and without drops. */
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    /** Ticks for a screen to open after the right-click. */
    private static final int SCREEN_TICKS = 40;

    @Override
    public void runTest(ClientGameTestContext context) {
        PlaytestResults results = new PlaytestResults(SUITE, KNOWN_GAPS);
        ClientPlaytests.runSuite(results, () -> {
            try {
                results.record("common_mods_profile", PlaytestProfile.problems());
                try (TestSingleplayerContext singleplayer = ClientPlaytests.createWorld(context)) {
                    TestServerContext server = singleplayer.getServer();
                    ClientPlaytests.prepareWorld(context, singleplayer);
                    clearArea(server);
                    singleplayer.getClientWorld().waitForChunksRender();
                    drugs(context, server, results);
                    substance(context, server, results);
                    machines(context, server, results);
                    blockEntities(context, server, results);
                    blockArt(context, server, results);
                    villagers(context, server, results);
                    controlsAndTooltip(context, results);
                }
                results.record("client_log_has_no_missing_art", MissingArt.logProblems());
            } finally {
                // The option outlives the world: the next playtest starts with the HUD shown.
                setHideGui(context, false);
            }
        });
    }

    // Controls and tooltips

    /**
     * Final review D I-3 and B I-3: every key mapping of the mod and its category translate (the
     * Controls screen shows no raw key), with a shot of the Controls screen, and a shot of a drink
     * tooltip that shows its fill level, strength and age in words (ruling P3-R62).
     */
    private static void controlsAndTooltip(ClientGameTestContext context, PlaytestResults results) {
        results.record("key_mappings_translate", context.computeOnClient(client -> {
            List<String> problems = new ArrayList<>();
            int ours = 0;
            for (KeyMapping mapping : client.options.keyMappings) {
                String category = mapping.getCategory().id().toLanguageKey("key.category");
                if (!mapping.getName().startsWith("key." + OrangeSunshine.MOD_ID + ".") && !mapping.getCategory().id().getNamespace().equals(OrangeSunshine.MOD_ID)) {
                    continue;
                }
                ours++;
                if (!I18n.exists(mapping.getName())) {
                    problems.add(mapping.getName() + " has no translation");
                }
                if (!I18n.exists(category)) {
                    problems.add(category + " (category of " + mapping.getName() + ") has no translation");
                }
            }
            if (ours == 0) {
                problems.add("no key mapping of the mod is registered");
            }
            return problems;
        }));
        context.setScreen(() -> new KeyBindsScreen(null, Minecraft.getInstance().options));
        context.waitTicks(RENDER_TICKS);
        Screenshots.take(context, results.dir(), "controls_key_binds");
        context.setScreen(() -> new TooltipScreen(drink()));
        context.waitTicks(RENDER_TICKS);
        Screenshots.take(context, results.dir(), "drink_tooltip");
        context.setScreen(() -> null);
    }

    /** A wooden mug, half full of distilled, matured wheat. */
    private static ItemStack drink() {
        MutableFluidContainer mug = MutableFluidContainer.of(new ItemStack(PSItems.WOODEN_MUG)).withFluid(PSFluids.WHEAT).withLevel(FluidVolumes.MUG / 2);
        AlcoholicFluid.FERMENTATION.set(mug, AlcoholicFluid.FERMENTATION_STEPS);
        AlcoholicFluid.DISTILLATION.set(mug, 2);
        AlcoholicFluid.MATURATION.set(mug, 4);
        return mug.asStack();
    }

    /** An empty screen that shows the tooltip of one stack in its middle. */
    private static final class TooltipScreen extends Screen {
        private final ItemStack stack;

        TooltipScreen(ItemStack stack) {
            super(Component.empty());
            this.stack = stack;
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            graphics.setTooltipForNextFrame(font, stack, width / 2 - 60, height / 2);
        }
    }

    // Drugs

    /**
     * Each drug channel ({@link PlaytestDrugs#all}: every game-only state and every substance) at
     * the light and at the heavy tier ({@link Tier}). The player doses with {@code /drug @s dose}
     * (a substance) or {@code /drug @s set} (a state). A substance is then put at its peak on the
     * server ({@link PlaytestDrugs#toPeak}); a state peaks on its own. The shot is taken at the
     * peak of the active value on the client, and the dose is then cleared until the active value
     * is 0 again.
     */
    private static void drugs(ClientGameTestContext context, TestServerContext server, PlaytestResults results) {
        setHideGui(context, false);
        for (Channel channel : PlaytestDrugs.all()) {
            for (Tier tier : List.of(Tier.LIGHT, Tier.HEAVY)) {
                String name = "drug_" + channel.name() + "_" + tier.label();
                results.run(name, () -> doseAndShoot(context, server, results, channel, tier, name));
            }
        }
    }

    private static List<String> doseAndShoot(ClientGameTestContext context, TestServerContext server, PlaytestResults results, Channel channel,
            Tier tier, String name) {
        List<String> problems = new ArrayList<>();
        // Some drugs turn the camera (alcohol sways it), so every dose starts from the horizon view.
        lookAt(context, HORIZON);
        sendCommand(context, PlaytestDrugs.doseCommand("@s", channel, tier));
        try {
            int synced = Ticks.until(context, PlaytestDrugs.SYNC_TICKS, "the client receives the " + channel + " dose",
                    () -> clientState(context, channel).dose() > 0);
            server.runOnServer(minecraftServer -> PlaytestDrugs.toPeak(onlyPlayer(minecraftServer), channel));
            int peak = waitForPeak(context, channel);
            State atPeak = clientState(context, channel);
            if (channel.isSubstance() && atPeak.active() < 1 - PlaytestDrugs.ACTIVE_TOLERANCE) {
                problems.add(channel + " is not at its peak on the client: " + atPeak);
            }
            Shot shot = Screenshots.take(context, results.dir(), name);
            problems.addAll(shot.luminanceProblems());
            OrangeSunshine.LOGGER.info("[playtest] {}: dose arrived after {} ticks, peak after {} more ticks, client {}",
                    name, synced, peak, atPeak);
        } finally {
            sendCommand(context, PlaytestDrugs.clearCommand("@s", channel));
        }
        Ticks.until(context, PlaytestDrugs.CLEAR_TICKS, channel + " clears on the client", () -> clientState(context, channel).active() == 0);
        return problems;
    }

    /**
     * {@link PlaytestSubstances#CASE}: the debug dose of lsd at heavy on the server. The client must
     * have the substance effect source and the legacy bridge must drive the old LSD drug, so the
     * shot at its peak still shows the post shaders. The doses are then cleared until the old LSD
     * drug is 0 again on the client.
     */
    private static void substance(ClientGameTestContext context, TestServerContext server, PlaytestResults results) {
        results.run(PlaytestSubstances.CASE, () -> {
            List<String> problems = new ArrayList<>();
            lookAt(context, HORIZON);
            server.runOnServer(minecraftServer -> PlaytestSubstances.doseLsdHeavyAtPeak(onlyPlayer(minecraftServer)));
            try {
                int synced = Ticks.until(context, PlaytestDrugs.SYNC_TICKS, "the bridge drives the old LSD drug on the client",
                        () -> clientState(context, DrugType.LSD).dose() > 0);
                problems.addAll(context.computeOnClient(client -> PlaytestSubstances.clientSourceProblems(client.player)));
                int peak = waitForPeak(context, DrugType.LSD);
                Shot shot = Screenshots.take(context, results.dir(), PlaytestSubstances.CASE);
                problems.addAll(shot.luminanceProblems());
                OrangeSunshine.LOGGER.info("[playtest] {}: bridge after {} ticks, peak after {} more ticks, client LSD {}",
                        PlaytestSubstances.CASE, synced, peak, clientState(context, DrugType.LSD));
            } finally {
                server.runOnServer(minecraftServer -> PlaytestSubstances.clearDoses(onlyPlayer(minecraftServer)));
            }
            Ticks.until(context, PlaytestDrugs.CLEAR_TICKS, "the old LSD drug clears on the client",
                    () -> clientState(context, DrugType.LSD).active() == 0);
            return problems;
        });
    }

    /** Ticks until the client's active value of the old drug {@code type} stops rising and returns the ticks waited. */
    private static int waitForPeak(ClientGameTestContext context, DrugType type) {
        return waitForPeak(type.id().toString(), () -> clientState(context, type).active(), context);
    }

    /** Ticks until the client's active value of {@code channel} stops rising and returns the ticks waited. */
    private static int waitForPeak(ClientGameTestContext context, Channel channel) {
        return waitForPeak(channel.toString(), () -> clientState(context, channel).active(), context);
    }

    private static int waitForPeak(String what, DoubleSupplier activeValue, ClientGameTestContext context) {
        double previous = -1;
        for (int tick = 0; tick <= PlaytestDrugs.PEAK_TICKS; tick++) {
            double active = activeValue.getAsDouble();
            if (active > 0 && active <= previous) {
                return tick;
            }
            previous = active;
            context.waitTick();
        }
        throw new AssertionError("the active value of " + what + " still rose after " + PlaytestDrugs.PEAK_TICKS + " ticks");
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

    // Villagers

    /**
     * The villager cases of {@link PlaytestVillagers#SCENES}, without the HUD: Dr. Fleur beside a
     * vanilla farmer ({@link PlaytestVillagers#CASE}), then a zombie ShmokeStackz and a zombie
     * Dr. Fleur ({@link PlaytestVillagers#ZOMBIE_CASE}). Each shot must show no missing texture,
     * and the client must show the expected villagers.
     */
    private static void villagers(ClientGameTestContext context, TestServerContext server, PlaytestResults results) {
        setHideGui(context, true);
        for (PlaytestVillagers.Scene scene : PlaytestVillagers.SCENES) {
            results.run(scene.name(), () -> {
                try {
                    server.runOnServer(minecraftServer -> scene.spawn().accept(minecraftServer.overworld()));
                    context.waitFor(client -> scene.shown().test(client.level), RENDER_TICKS);
                    lookAt(context, PlaytestVillagers.LOOK_AT);
                    context.waitTicks(5);
                    List<String> problems = new ArrayList<>(Screenshots.take(context, results.dir(), scene.name()).artProblems());
                    problems.addAll(context.computeOnClient(client -> scene.problems().apply(client.level)));
                    return problems;
                } finally {
                    server.runOnServer(minecraftServer -> PlaytestVillagers.remove(minecraftServer.overworld()));
                }
            });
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

    // Client helpers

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
