package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.PSConfig;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.fluid.AlcoholicFluid;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.item.BongItem;
import moriz.orangesunshine.item.PSDataComponents;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.DoseSource;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.PotencyTooltip;
import moriz.orangesunshine.substance.SecondaryLookup;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceRoute;
import moriz.orangesunshine.substance.SubstanceState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * GameTests for item doses (Plan 3 Task 5): every FS 4.2 item source doses its substance through
 * {@code DoseEngine.applyDose}, the potency tooltip, the device hint, and the bong and rig water
 * charges (FS 16.5). Expected doses come from the loaded substance files, not from the item code.
 */
final class ItemDoseTests {
    static final String EVERY_SOURCE = "every_feature_spec_dose_item_doses";
    static final String THREE_RIPS = "three_bong_rips_are_common";
    static final String BOTTLE = "bottle_is_heavy";
    static final String AYAHUASCA = "ayahuasca_is_drinkable";
    static final String TOOLTIP = "potency_tooltip_has_no_numbers";
    static final String EMPTY_HINT = "empty_bong_shows_hint";
    static final String WATER = "bong_fills_from_water_and_empties_after_configured_uses";
    static final String EMPTY_BONG = "empty_bong_cannot_be_smoked";
    static final String UNFERMENTED = "unfermented_drink_gives_no_alcohol";

    /** Where the known gaps are described. */
    static final String FINDINGS = "docs/playtest-findings.md (Item dose GameTests)";

    /** Known gaps of {@link #EVERY_SOURCE}, exact like the other {@link KnownGaps} lists. */
    static final Map<String, String> SOURCE_GAPS = new KnownGaps.Builder().build();

    /** Ticks to let the breath of smoke end between two rips (at most 30, {@code BongItem}). */
    private static final int MAX_SMOKE_TICKS = 100;

    private static final Pattern FORMAT_ARGUMENT = Pattern.compile("%(?:(\\d+)\\$)?s");

    private ItemDoseTests() {
    }

    // ------------------------------------------------------------------------------------------
    // every_feature_spec_dose_item_doses
    // ------------------------------------------------------------------------------------------

    /**
     * Every item source of every substance file (FS 4.2) doses its substance by the units of its tier
     * when a player uses it, and each secondary dose by its own tier. A {@code via} source holds the
     * device in the main hand (a bong or rig filled with water) and the item in the off hand. A block
     * item places its block and the player uses the block with an empty hand ({@code coke_cake}).
     * A source whose item or device is not registered is a problem.
     */
    static void everyFeatureSpecDoseItemDoses(GameTestHelper helper) {
        KnownGaps.start();
        SubstanceIndex index = SubstanceManager.current();
        Map<String, String> problems = new TreeMap<>();
        int checked = 0;
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            for (int s = 0; s < index.size(); s++) {
                for (SubstanceRoute route : index.get(s).routes()) {
                    for (DoseSource source : route.sources()) {
                        if (source.item().isEmpty()) {
                            continue;
                        }
                        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(source.item().get());
                        Optional<Item> device = source.via().flatMap(BuiltInRegistries.ITEM::getOptional);
                        if (item.isEmpty() || source.via().isPresent() && device.isEmpty()) {
                            problems.put(source.via().map(via -> via.getPath() + " + ").orElse("") + source.item().get().getPath(),
                                    "not a registered item or device");
                            continue;
                        }
                        String name = source.via().map(via -> via.getPath() + " + ").orElse("") + source.item().get().getPath();
                        checked++;
                        try {
                            reset(player);
                            if (device.isPresent()) {
                                player.setItemInHand(InteractionHand.MAIN_HAND, device(device.get()));
                                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(item.get()));
                            } else {
                                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item.get()));
                            }
                            useOnce(helper, player);
                            checkUnits(index, state(player), s, source.tier(), name, problems);
                            for (SecondaryLookup also : index.forItem(new ItemStack(device.orElse(item.get())), new ItemStack(item.get()))
                                    .map(DoseLookup::also).orElse(List.of())) {
                                checkUnits(index, state(player), also.substance(), also.tier(), name + " (also)", problems);
                            }
                        } catch (RuntimeException e) {
                            problems.put(name + "/threw", e.toString());
                        }
                    }
                }
            }
        }
        OrangeSunshine.LOGGER.info("[{}] {} item sources checked", EVERY_SOURCE, checked);
        helper.assertTrue(checked > 0, "no item source of a substance file is registered");
        KnownGaps.finish(helper, EVERY_SOURCE, SOURCE_GAPS, FINDINGS, problems);
    }

    private static void checkUnits(SubstanceIndex index, SubstanceState state, int s, PotencyTier tier, String name, Map<String, String> problems) {
        float units = state.effectiveUnits(s);
        String substance = index.get(s).id().getPath();
        if (state.phase(s) == Phase.NONE || units == 0f) {
            problems.putIfAbsent(name + "/no_dose", "using it did not dose " + substance);
        } else if (units != tier.units()) {
            problems.put(name + "/units", substance + " has " + units + " units, expected " + tier.units() + " (" + tier.getSerializedName() + ")");
        }
    }

    // ------------------------------------------------------------------------------------------
    // Single cases
    // ------------------------------------------------------------------------------------------

    /** FS 3.1 owner example: three bong rips of dried weed bud are common. */
    static void threeBongRipsAreCommon(GameTestHelper helper) {
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            reset(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, device(PSItems.BONG));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(PSItems.DRIED_WEED_BUD, 3));
            for (int rip = 1; rip <= 3; rip++) {
                helper.assertTrue(useOnce(helper, player).consumesAction(), "bong rip " + rip + " starts");
                breatheOut(player);
            }
            int cannabis = index("cannabis");
            helper.assertValueEqual(Optional.of(PotencyTier.COMMON), state(player).tier(cannabis), "cannabis tier after three rips");
            helper.assertValueEqual(3f, state(player).effectiveUnits(cannabis), "cannabis units after three rips");
            helper.assertTrue(player.getOffhandItem().isEmpty(), "three rips use the three buds");
        }
        helper.succeed();
    }

    /** FS 3.1 owner example: a bottle is heavy. */
    static void bottleIsHeavy(GameTestHelper helper) {
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            for (Item bottle : List.of(PSItems.LSD_BOTTLE, PSItems.ORANGESUNSHINE_BOTTLE)) {
                String substance = bottle == PSItems.LSD_BOTTLE ? "lsd" : "ald52";
                reset(player);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bottle));
                helper.assertValueEqual(ItemUseAnimation.DRINK, player.getMainHandItem().getUseAnimation(), bottle + " use animation");
                helper.assertTrue(useOnce(helper, player).consumesAction(), bottle + " is drunk");
                helper.assertValueEqual(Optional.of(PotencyTier.HEAVY), state(player).tier(index(substance)), substance + " tier after " + bottle);
            }
        }
        helper.succeed();
    }

    /** Issue #2: ayahuasca is a drink, and the bong and the pipe no longer take it (FS 4.2). */
    static void ayahuascaIsDrinkable(GameTestHelper helper) {
        int ayahuasca = index("ayahuasca");
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            reset(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PSItems.AYAHUASCA));
            helper.assertValueEqual(ItemUseAnimation.DRINK, player.getMainHandItem().getUseAnimation(), "ayahuasca use animation");
            helper.assertTrue(useOnce(helper, player).consumesAction(), "ayahuasca is drunk");
            helper.assertValueEqual(PotencyTier.STRONG.units(), state(player).effectiveUnits(ayahuasca), "ayahuasca units after drinking");

            for (Item device : List.of(PSItems.BONG, PSItems.SMOKING_PIPE, PSItems.RIG)) {
                reset(player);
                player.setItemInHand(InteractionHand.MAIN_HAND, device(device));
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(PSItems.AYAHUASCA));
                helper.assertTrue(!useOnce(helper, player).consumesAction(), device + " refuses ayahuasca");
                helper.assertValueEqual(0, DoseTests.activeSubstances(state(player)), "substances dosed by " + device + " + ayahuasca");
                helper.assertValueEqual(1, player.getOffhandItem().getCount(), "ayahuasca left after " + device);
            }
        }
        helper.succeed();
    }

    /** Ruling P3-R17 (Task 5 review): fresh juice gives no alcohol, and the fermented drink gives its tier. */
    static void unfermentedDrinkGivesNoAlcohol(GameTestHelper helper) {
        int alcohol = index("alcohol");
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            for (int fermentation : new int[] {0, AlcoholicFluid.FERMENTATION_STEPS}) {
                String name = "red_grapes at fermentation " + fermentation;
                reset(player);
                player.setItemInHand(InteractionHand.MAIN_HAND, AlcoholicFluid.FERMENTATION.set(cupOf(PSFluids.RED_GRAPES), fermentation));
                helper.assertTrue(useOnce(helper, player).consumesAction(), name + " is drunk");
                Optional<PotencyTier> expected = fermentation == 0 ? Optional.empty() : Optional.of(PotencyTier.LIGHT);
                helper.assertValueEqual(expected, state(player).tier(alcohol), "alcohol tier after " + name);
            }
        }
        helper.succeed();
    }

    /**
     * FS 3.1 and the content rule: every dose item and filled drug container shows
     * {@code Potency: <tier>} with the tier of its use, a device also shows the hint, and no tooltip
     * line has a number.
     */
    static void potencyTooltipHasNoNumbers(GameTestHelper helper) {
        SubstanceIndex index = SubstanceManager.current();
        JsonObject lang = RegistryCoverageTests.readModJson("assets/orangesunshine/lang/en_us.json")
                .filter(JsonElement::isJsonObject)
                .map(JsonElement::getAsJsonObject)
                .orElseThrow(() -> helper.assertionException("the mod has no assets/orangesunshine/lang/en_us.json"));
        List<String> problems = new ArrayList<>();
        int checked = 0;
        for (int s = 0; s < index.size(); s++) {
            for (SubstanceRoute route : index.get(s).routes()) {
                for (DoseSource source : route.sources()) {
                    Optional<ItemStack[]> hands = hands(source);
                    if (hands.isEmpty()) {
                        problems.add(index.get(s).id() + " source " + source.item().or(source::fluid).orElseThrow()
                                + source.via().map(via -> " via " + via).orElse("") + ": not a registered item, device or fluid");
                        continue;
                    }
                    ItemStack main = hands.get()[0];
                    String name = BuiltInRegistries.ITEM.getKey(main.getItem()).getPath() + " " + source.item().or(source::fluid).orElseThrow();
                    List<Component> lines = PotencyTooltip.lines(main, hands.get()[1], index);
                    checked++;
                    if (!hasPotency(lines, source.tier())) {
                        problems.add(name + ": no line " + PotencyTooltip.POTENCY + " with " + source.tier().tooltipKey() + " in " + lines);
                    }
                    if (source.via().isPresent() && !hasKey(lines, PotencyTooltip.DEVICE_HINT)) {
                        problems.add(name + ": no device hint in " + lines);
                    }
                    checkText(lines, lang, name, problems);
                }
            }
        }
        for (Item device : List.of(PSItems.BONG, PSItems.SMOKING_PIPE, PSItems.RIG)) {
            List<Component> lines = PotencyTooltip.lines(new ItemStack(device), ItemStack.EMPTY, index);
            if (!hasKey(lines, PotencyTooltip.DEVICE_HINT) || hasKey(lines, PotencyTooltip.POTENCY)) {
                problems.add(device + " with an empty off hand: expected only the device hint, got " + lines);
            }
            checkText(lines, lang, device + " with an empty off hand", problems);
        }
        helper.assertTrue(checked > 0, "no dose source to check");
        helper.assertTrue(problems.isEmpty(), problems.size() + " tooltip problems: " + String.join("; ", problems));
        helper.succeed();
    }

    /**
     * The stacks of one source as the player holds them: the item (or the device with the item in
     * the off hand), or a stone cup of the fluid at the source's distillation (fully fermented for
     * alcohol, ruling P3-R17). Empty when the item,
     * device or fluid is not registered, which the caller reports as a problem.
     */
    private static Optional<ItemStack[]> hands(DoseSource source) {
        if (source.fluid().isPresent()) {
            SimpleFluid fluid = SimpleFluid.byId(source.fluid().get());
            if (fluid.isEmpty()) {
                return Optional.empty();
            }
            ItemStack filled = cupOf(fluid);
            if (fluid instanceof AlcoholicFluid) {
                filled = AlcoholicFluid.FERMENTATION.set(filled, AlcoholicFluid.FERMENTATION_STEPS);
                filled = AlcoholicFluid.DISTILLATION.set(filled, source.distillation());
            }
            return Optional.of(new ItemStack[] {filled, ItemStack.EMPTY});
        }
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(source.item().orElseThrow());
        Optional<Item> device = source.via().flatMap(BuiltInRegistries.ITEM::getOptional);
        if (item.isEmpty() || source.via().isPresent() && device.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(device.isPresent()
                ? new ItemStack[] {new ItemStack(device.get()), new ItemStack(item.get())}
                : new ItemStack[] {new ItemStack(item.get()), ItemStack.EMPTY});
    }

    /** A full stone cup of {@code fluid}. */
    private static ItemStack cupOf(SimpleFluid fluid) {
        ItemStack cup = new ItemStack(PSItems.STONE_CUP);
        return FluidContainer.of(cup).toMutable(cup).withFluid(fluid).withLevel(Integer.MAX_VALUE).asStack();
    }

    private static boolean hasPotency(List<Component> lines, PotencyTier tier) {
        for (Component line : lines) {
            if (line.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(PotencyTooltip.POTENCY)
                    && translatable.getArgs().length == 1 && translatable.getArgs()[0] instanceof Component word
                    && word.getContents() instanceof TranslatableContents tierKey && tierKey.getKey().equals(tier.tooltipKey())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasKey(List<Component> lines, String key) {
        return lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key));
    }

    /** Each line's English text exists in the mod's lang file and has no digit (content rule, owner: words only). */
    private static void checkText(List<Component> lines, JsonObject lang, String name, List<String> problems) {
        for (Component line : lines) {
            List<String> missing = new ArrayList<>();
            String text = english(line, lang, missing);
            if (!missing.isEmpty()) {
                problems.add(name + ": en_us.json has no " + missing);
            }
            if (text.chars().anyMatch(Character::isDigit)) {
                problems.add(name + ": the line \"" + text + "\" has a number");
            }
        }
    }

    /** The English text of {@code component} from the mod's lang file. Keys that the file lacks go to {@code missing}. */
    private static String english(Component component, JsonObject lang, List<String> missing) {
        StringBuilder text = new StringBuilder();
        if (component.getContents() instanceof TranslatableContents translatable) {
            String template = translatable.getKey();
            if (lang.has(template)) {
                template = lang.get(template).getAsString();
            } else {
                missing.add(template);
            }
            Object[] args = translatable.getArgs();
            Matcher matcher = FORMAT_ARGUMENT.matcher(template);
            int next = 0;
            StringBuilder formatted = new StringBuilder();
            while (matcher.find()) {
                int arg = matcher.group(1) != null ? Integer.parseInt(matcher.group(1)) - 1 : next++;
                Object value = arg >= 0 && arg < args.length ? args[arg] : "";
                matcher.appendReplacement(formatted, Matcher.quoteReplacement(
                        value instanceof Component nested ? english(nested, lang, missing) : String.valueOf(value)));
            }
            matcher.appendTail(formatted);
            text.append(formatted);
        } else if (component.getContents() instanceof PlainTextContents plain) {
            text.append(plain.text());
        }
        for (Component sibling : component.getSiblings()) {
            text.append(english(sibling, lang, missing));
        }
        return text.toString();
    }

    /** Issue: CurseForge users could not find the off hand. A device with an empty or unsupported off hand shows the hint (FS 4.2). */
    static void emptyBongShowsHint(GameTestHelper helper) {
        for (ItemStack offHand : List.of(ItemStack.EMPTY, new ItemStack(PSItems.LSD_BLOTTER))) {
            for (Item device : List.of(PSItems.BONG, PSItems.SMOKING_PIPE, PSItems.RIG)) {
                List<Component> overlay = new ArrayList<>();
                ServerPlayer player = recordingPlayer(helper, overlay);
                player.setItemInHand(InteractionHand.MAIN_HAND, device(device));
                player.setItemInHand(InteractionHand.OFF_HAND, offHand.copy());
                String name = device + " with " + (offHand.isEmpty() ? "an empty off hand" : offHand.getItem() + " in the off hand");
                helper.assertTrue(!useOnce(helper, player).consumesAction(), name + " is refused");
                helper.assertTrue(hasKey(overlay, PotencyTooltip.DEVICE_HINT), name + ": action bar shows the device hint, got " + overlay);
                helper.assertValueEqual(0, DoseTests.activeSubstances(state(player)), "substances dosed by " + name);
            }
        }
        helper.succeed();
    }

    /**
     * FS 16.5: using a bong or rig on a water source fills it with {@code bongWaterUses} charges, like
     * a glass bottle. Each rip uses one, and an empty bong refuses the next rip. The fill recipes fill
     * it too. The smoking pipe holds no water.
     */
    static void bongFillsFromWaterAndEmptiesAfterConfiguredUses(GameTestHelper helper) {
        helper.assertValueEqual(8, new PSConfig().balancing.bongWaterUses, "default bong_water_uses");
        int uses = BongItem.maxWaterCharges();
        helper.assertValueEqual(Math.max(1, OrangeSunshine.getConfig().balancing.bongWaterUses), uses, "water charges of a filled bong");
        ServerLevel level = helper.getLevel();
        int cannabis = index("cannabis");
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            reset(player);
            helper.setBlock(RegistryCoverageTests.TARGET, Blocks.WATER);
            player.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(RegistryCoverageTests.TARGET.above())));
            player.setXRot(90f);
            player.setYRot(0f);
            try {
                for (Item device : List.of(PSItems.BONG, PSItems.RIG, PSItems.SMOKING_PIPE)) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(device));
                    InteractionResult result = player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
                    boolean holdsWater = device != PSItems.SMOKING_PIPE;
                    helper.assertValueEqual(holdsWater, result.consumesAction(), device + " used on water fills it");
                    helper.assertValueEqual(holdsWater ? uses : 0, BongItem.waterCharges(player.getMainHandItem()), device + " charges after filling");
                    player.stopUsingItem();
                }
            } finally {
                helper.setBlock(RegistryCoverageTests.TARGET, Blocks.AIR);
            }

            reset(player);
            player.setXRot(-90f);
            ItemStack bong = new ItemStack(PSItems.BONG);
            BongItem.fillWithWater(bong);
            player.setItemInHand(InteractionHand.MAIN_HAND, bong);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(PSItems.DRIED_WEED_BUD, uses + 1));
            for (int rip = 1; rip <= uses; rip++) {
                helper.assertTrue(useOnce(helper, player).consumesAction(), "rip " + rip + " of " + uses + " starts");
                helper.assertValueEqual(uses - rip, BongItem.waterCharges(player.getMainHandItem()), "charges after rip " + rip);
                breatheOut(player);
            }
            helper.assertTrue(!player.getMainHandItem().has(PSDataComponents.WATER_CHARGES), "an empty bong has no water component");
            float units = state(player).effectiveUnits(cannabis);
            helper.assertTrue(!useOnce(helper, player).consumesAction(), "the empty bong refuses rip " + (uses + 1));
            helper.assertValueEqual(units, state(player).effectiveUnits(cannabis), "cannabis units after the refused rip");
            helper.assertValueEqual(1, player.getOffhandItem().getCount(), "buds left after the refused rip");
        }

        for (String recipe : List.of("bong_fill", "rig_fill")) {
            Optional<RecipeHolder<?>> holder = level.getServer().getRecipeManager()
                    .byKey(ResourceKey.create(Registries.RECIPE, OrangeSunshine.id(recipe)));
            helper.assertTrue(holder.isPresent() && holder.get().value() instanceof CraftingRecipe, recipe + " is a crafting recipe");
            Item device = recipe.equals("bong_fill") ? PSItems.BONG : PSItems.RIG;
            ItemStack result = ((CraftingRecipe) holder.get().value()).assemble(
                    CraftingInput.of(2, 1, List.of(new ItemStack(device), new ItemStack(Items.WATER_BUCKET))), level.registryAccess());
            result.onCraftedBySystem(level);
            helper.assertValueEqual(uses, BongItem.waterCharges(result), recipe + " result charges");
        }
        helper.succeed();
    }

    /** FS 16.5: a bong or rig without water cannot be used, shows the hint and doses nothing. */
    static void emptyBongCannotBeSmoked(GameTestHelper helper) {
        for (Item device : List.of(PSItems.BONG, PSItems.RIG)) {
            List<Component> overlay = new ArrayList<>();
            ServerPlayer player = recordingPlayer(helper, overlay);
            Item smoked = device == PSItems.BONG ? PSItems.DRIED_WEED_BUD : PSItems.WEED_EXTRACT;
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(device));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(smoked));
            helper.assertTrue(!useOnce(helper, player).consumesAction(), "an empty " + device + " is refused");
            helper.assertTrue(hasKey(overlay, PotencyTooltip.DEVICE_HINT), "empty " + device + ": action bar shows the device hint, got " + overlay);
            helper.assertValueEqual(0, DoseTests.activeSubstances(state(player)), "substances dosed by an empty " + device);
            helper.assertValueEqual(1, player.getOffhandItem().getCount(), smoked + " left after the refused use");
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------------------------------

    private static int index(String path) {
        return SubstanceManager.current().indexOf(OrangeSunshine.id(path));
    }

    static SubstanceState state(ServerPlayer player) {
        return DrugProperties.of(player).getSubstances();
    }

    /** A device stack ready to smoke: a bong or rig filled with water. */
    static ItemStack device(Item item) {
        ItemStack stack = new ItemStack(item);
        if (item instanceof BongItem bong && bong.holdsWater()) {
            BongItem.fillWithWater(stack);
        }
        return stack;
    }

    /** A fresh drug state, full health, hungry, not using an item. */
    static void reset(ServerPlayer player) {
        DrugProperties.of(player).copyFrom(new DrugProperties(player), true);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(0);
        player.stopUsingItem();
    }

    /** Ticks the drug state until the breath of smoke of the last rip ends, so the next rip can start. */
    static void breatheOut(ServerPlayer player) {
        DrugProperties properties = DrugProperties.of(player);
        for (int tick = 0; tick < MAX_SMOKE_TICKS && properties.isBreathingSmoke(); tick++) {
            player.tickCount++;
            properties.onTick();
        }
    }

    /**
     * One use of the main-hand item as the server runs it: {@code use}, then {@code finishUsingItem}
     * when the player started using it. A block item that is not eaten (no consumable component)
     * instead places its block on {@link RegistryCoverageTests#TARGET} and the player uses the
     * block with an empty hand. An edible block item (shrooms, like sweet berries) is eaten.
     */
    static InteractionResult useOnce(GameTestHelper helper, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof BlockItem block && !main.has(DataComponents.CONSUMABLE)) {
            helper.setBlock(RegistryCoverageTests.TARGET, block.getBlock());
            BlockPos pos = helper.absolutePos(RegistryCoverageTests.TARGET);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            try {
                return level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            } finally {
                RegistryCoverageTests.clearArea(helper);
            }
        }
        InteractionResult result = main.use(level, player, InteractionHand.MAIN_HAND);
        if (result.consumesAction() && player.isUsingItem()) {
            ItemStack remainder = player.getUseItem().finishUsingItem(level, player);
            player.stopUsingItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, remainder);
        }
        return result;
    }

    /** A server player that is not in the player list and records its action-bar messages. */
    private static ServerPlayer recordingPlayer(GameTestHelper helper, List<Component> overlay) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-hint"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public void displayClientMessage(Component message, boolean actionBar) {
                if (actionBar) {
                    overlay.add(message);
                }
            }
        };
        reset(player);
        return player;
    }
}
