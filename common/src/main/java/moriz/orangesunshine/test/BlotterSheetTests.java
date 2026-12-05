package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.item.BlotterSheetItem;
import moriz.orangesunshine.item.BlotterTabs;
import moriz.orangesunshine.item.PSDataComponents;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.Vec3;

/**
 * GameTests of the perforated blotter sheets (feature spec 6.1, judgment call 24): sneak + use
 * tears one tab off a printed sheet, the model stage follows the tabs left, the last tab removes
 * the sheet, a torn tab is a common dose, a sheet is never a dose, a full inventory drops the tab,
 * and a crafted sheet is full.
 */
final class BlotterSheetTests {
    static final String TEAR = "tearing_tab_lowers_count";
    static final String MODEL_STAGE = "sheet_model_stage_matches_count";
    static final String LAST_TAB = "last_tab_removes_sheet";
    static final String TAB_POTENCY = "tab_gives_common_potency";
    static final String NOT_EDIBLE = "sheet_cannot_be_eaten";
    static final String FULL_INVENTORY = "full_inventory_drops_tab";
    static final String CRAFTED_FULL = "crafted_sheet_is_full";

    /** Each printed sheet, the dose that prints it, the tab it gives and the substance of that tab (FS 6.1, FS 6, FS 9.2). */
    private record Printed(String sheet, String dose, String tab, String substance) {
    }

    private static final List<Printed> PRINTED = List.of(
            new Printed("lsd_blotter_sheet", "lsd_bottle", "lsd_blotter", "lsd"),
            new Printed("orangesunshine_blotter_sheet", "orangesunshine_bottle", "orangesunshine_blotter", "ald52"),
            new Printed("nbome_blotter_sheet", "bitter_ink", "nbome_blotter", "25b_nbome"));

    /** Where the test player stands, inside the test structure, so a dropped tab lands there. */
    private static final Vec3 PLAYER_POS = new Vec3(1.5, 2, 1.5);
    /** A dropped tab is found this many blocks around the player. */
    private static final double DROP_SEARCH = 3;

    private BlotterSheetTests() {
    }

    /** A survival server player in the test structure that records its action-bar messages. */
    private static ServerPlayer player(GameTestHelper helper, List<Component> overlay) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-sheet"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public void displayClientMessage(Component message, boolean actionBar) {
                if (actionBar) {
                    overlay.add(message);
                }
            }
        };
        // The test server's default game mode gives infinite materials: a full inventory would then swallow the tab.
        player.getAbilities().instabuild = false;
        player.setPos(helper.absoluteVec(PLAYER_POS));
        ItemDoseTests.reset(player);
        return player;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return player(helper, new ArrayList<>());
    }

    /** Sneak + use with the main-hand sheet, as the server runs it. */
    private static void tear(GameTestHelper helper, ServerPlayer player) {
        player.setShiftKeyDown(true);
        ItemDoseTests.useOnce(helper, player);
        player.setShiftKeyDown(false);
    }

    private static int count(ServerPlayer player, Item item) {
        int count = 0;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(item)) {
                count += inventory.getItem(slot).getCount();
            }
        }
        return count;
    }

    /** FS 6.1: sneak + use tears one tab off a new sheet into the inventory. */
    static void tearingTabLowersCount(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack sheet = new ItemStack(PSItems.LSD_BLOTTER_SHEET);
        helper.assertValueEqual(BlotterTabs.FULL, BlotterSheetItem.tabs(sheet), "tabs of a new sheet");
        player.setItemInHand(InteractionHand.MAIN_HAND, sheet);
        tear(helper, player);
        helper.assertValueEqual(BlotterTabs.FULL - 1, BlotterSheetItem.tabs(player.getMainHandItem()), "tabs after one tear");
        helper.assertValueEqual(1, count(player, PSItems.LSD_BLOTTER), "lsd_blotter tabs in the inventory");
        helper.succeed();
    }

    /** FS 6.1: the sheet writes its tab count into custom_model_data, and the item definition selects the matching stage. */
    static void sheetModelStageMatchesCount(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        JsonObject definition = RegistryCoverageTests.readModJson("assets/orangesunshine/items/lsd_blotter_sheet.json")
                .orElseThrow(() -> helper.assertionException("items/lsd_blotter_sheet.json is missing")).getAsJsonObject();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PSItems.LSD_BLOTTER_SHEET));
        int torn = 0;
        for (int[] step : new int[][] {{1, 15}, {3, 12}, {11, 1}}) {
            for (int i = 0; i < step[0]; i++) {
                tear(helper, player);
                torn++;
            }
            ItemStack sheet = player.getMainHandItem();
            int tabs = step[1];
            helper.assertValueEqual(tabs, BlotterSheetItem.tabs(sheet), "tabs after " + torn + " tears");
            CustomModelData data = sheet.get(DataComponents.CUSTOM_MODEL_DATA);
            Float stage = data == null ? null : data.getFloat(0);
            helper.assertValueEqual((float) tabs, stage, "custom_model_data floats[0] after " + torn + " tears");
            helper.assertValueEqual("orangesunshine:item/lsd_blotter_sheet" + BlotterTabs.modelSuffix(tabs),
                    selectedModel(definition, stage), "model after " + torn + " tears");
        }
        tear(helper, player);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "tearing the last tab consumes the sheet, hand holds " + player.getMainHandItem());
        helper.assertValueEqual(BlotterTabs.FULL, count(player, PSItems.LSD_BLOTTER), "lsd_blotter tabs from a whole sheet");
        helper.succeed();
    }

    /** The model a {@code minecraft:range_dispatch} definition selects for {@code value}: the highest threshold at or below it, else the fallback. */
    private static String selectedModel(JsonObject definition, float value) {
        JsonObject model = definition.getAsJsonObject("model");
        JsonObject selected = model.getAsJsonObject("fallback");
        float best = Float.NEGATIVE_INFINITY;
        for (JsonElement element : model.getAsJsonArray("entries")) {
            float threshold = element.getAsJsonObject().get("threshold").getAsFloat();
            if (threshold <= value && threshold > best) {
                best = threshold;
                selected = element.getAsJsonObject().getAsJsonObject("model");
            }
        }
        return selected.get("model").getAsString();
    }

    /** FS 6.1: tearing the last tab removes the sheet and gives the tab. */
    static void lastTabRemovesSheet(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack sheet = new ItemStack(PSItems.LSD_BLOTTER_SHEET);
        BlotterSheetItem.setTabs(sheet, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, sheet);
        tear(helper, player);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "main hand after the last tab holds " + player.getMainHandItem());
        helper.assertValueEqual(1, count(player, PSItems.LSD_BLOTTER), "lsd_blotter tabs in the inventory");
        helper.succeed();
    }

    /** FS 6.1 and 4.2: one tab torn from each printed sheet and eaten is a common dose of its substance. */
    static void tabGivesCommonPotency(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (Printed printed : PRINTED) {
            ItemDoseTests.reset(player);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item(helper, printed.sheet())));
            tear(helper, player);
            Item tab = item(helper, printed.tab());
            helper.assertValueEqual(1, count(player, tab), printed.tab() + " torn from " + printed.sheet());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tab));
            ItemDoseTests.useOnce(helper, player);
            int substance = SubstanceManager.current().indexOf(OrangeSunshine.id(printed.substance()));
            helper.assertTrue(substance >= 0, "substance " + printed.substance() + " is loaded");
            helper.assertValueEqual(Optional.of(PotencyTier.COMMON), ItemDoseTests.state(player).tier(substance),
                    printed.substance() + " tier after one " + printed.tab());
        }
        helper.succeed();
    }

    /** FS 6.1: a sheet is not a dose source. Use without sneak tears nothing, doses nothing and shows the hint. */
    static void sheetCannotBeEaten(GameTestHelper helper) {
        List<Component> overlay = new ArrayList<>();
        ServerPlayer player = player(helper, overlay);
        for (Printed printed : PRINTED) {
            ItemStack sheet = new ItemStack(item(helper, printed.sheet()));
            helper.assertFalse(sheet.has(DataComponents.CONSUMABLE), printed.sheet() + " has a consumable component");
            helper.assertValueEqual(Optional.empty(), SubstanceManager.current().forItem(sheet, ItemStack.EMPTY), printed.sheet() + " dose lookup");
            ItemDoseTests.reset(player);
            player.getInventory().clearContent();
            overlay.clear();
            player.setItemInHand(InteractionHand.MAIN_HAND, sheet);
            ItemDoseTests.useOnce(helper, player);
            helper.assertValueEqual(BlotterTabs.FULL, BlotterSheetItem.tabs(player.getMainHandItem()), printed.sheet() + " tabs after use without sneak");
            helper.assertValueEqual(0, count(player, item(helper, printed.tab())), printed.tab() + " tabs after use without sneak");
            SubstanceState state = ItemDoseTests.state(player);
            int substance = SubstanceManager.current().indexOf(OrangeSunshine.id(printed.substance()));
            helper.assertValueEqual(0f, state.units(substance), printed.substance() + " units after using " + printed.sheet());
            helper.assertValueEqual(1L, ConsequenceTests.countKey(overlay, BlotterSheetItem.TEAR_HINT), "tear hints after using " + printed.sheet());
            List<Component> tooltip = sheet.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
            helper.assertTrue(tooltip.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents translatable
                    && translatable.getKey().equals(BlotterSheetItem.TEAR_HINT)), printed.sheet() + " tooltip has the tear hint: " + tooltip);
        }
        JsonObject lang = RegistryCoverageTests.readModJson("assets/orangesunshine/lang/en_us.json")
                .orElseThrow(() -> helper.assertionException("lang/en_us.json is missing")).getAsJsonObject();
        helper.assertValueEqual("Sneak and use to tear off a tab",
                lang.has(BlotterSheetItem.TEAR_HINT) ? lang.get(BlotterSheetItem.TEAR_HINT).getAsString() : null, BlotterSheetItem.TEAR_HINT);
        helper.succeed();
    }

    /** FS 6.1: with a full inventory the torn tab drops at the player. */
    static void fullInventoryDropsTab(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        Inventory inventory = player.getInventory();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PSItems.LSD_BLOTTER_SHEET));
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot != inventory.getSelectedSlot()) {
                inventory.setItem(slot, new ItemStack(Items.DIRT, Items.DIRT.getDefaultMaxStackSize()));
            }
        }
        tear(helper, player);
        helper.assertValueEqual(BlotterTabs.FULL - 1, BlotterSheetItem.tabs(player.getMainHandItem()), "tabs after one tear");
        List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(DROP_SEARCH),
                entity -> entity.getItem().is(PSItems.LSD_BLOTTER));
        helper.assertValueEqual(1, dropped.stream().mapToInt(entity -> entity.getItem().getCount()).sum(), "lsd_blotter tabs dropped at the player");
        dropped.forEach(ItemEntity::discard);
        helper.succeed();
    }

    /** FS 6.1 and 9.2: blank sheet + the dose of the single tab crafts a full printed sheet through its own recipe. */
    static void craftedSheetIsFull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Printed printed : PRINTED) {
            CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(PSItems.BLOTTER_SHEET), new ItemStack(item(helper, printed.dose()))));
            RecipeHolder<CraftingRecipe> recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .orElseThrow(() -> helper.assertionException("blotter_sheet + " + printed.dose() + " matches no crafting recipe"));
            helper.assertValueEqual(OrangeSunshine.id(printed.sheet()), recipe.id().identifier(), "recipe of blotter_sheet + " + printed.dose());
            ItemStack result = recipe.value().assemble(input, level.registryAccess());
            helper.assertTrue(result.is(item(helper, printed.sheet())), printed.sheet() + " recipe made " + result);
            helper.assertValueEqual(BlotterTabs.FULL, result.get(PSDataComponents.BLOTTER_TABS), printed.sheet() + " blotter_tabs of the crafted sheet");
        }
        helper.succeed();
    }

    private static Item item(GameTestHelper helper, String path) {
        return BuiltInRegistries.ITEM.getOptional(OrangeSunshine.id(path))
                .orElseThrow(() -> helper.assertionException("item orangesunshine:" + path + " is not registered"));
    }
}
