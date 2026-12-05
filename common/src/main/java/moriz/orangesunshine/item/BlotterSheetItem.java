package moriz.orangesunshine.item;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A printed, perforated blotter sheet (FS 6.1, judgment call 24): {@code lsd_blotter_sheet},
 * {@code orangesunshine_blotter_sheet} and {@code nbome_blotter_sheet}. Sneak + use tears off one
 * tab into the inventory, or drops it at the player when the inventory is full. The last tab
 * removes the sheet. Use without sneak tears nothing and shows {@link #TEAR_HINT}.
 *
 * <p>The tabs left are in {@link PSDataComponents#BLOTTER_TABS}. {@link #setTabs} also writes them
 * to {@code custom_model_data}, which the vanilla item definition reads to pick the model stage. A
 * sheet is not a dose source: it has no {@code consumable} component, and its tooltip shows the
 * hint, never a count (content rule).
 */
public class BlotterSheetItem extends Item {
    /** "Sneak and use to tear off a tab": the action-bar hint and the tooltip line. */
    public static final String TEAR_HINT = "item.orangesunshine.blotter_sheet.tear_hint";

    private final Supplier<Item> tab;

    public BlotterSheetItem(Item.Properties properties, Supplier<Item> tab) {
        super(properties);
        this.tab = tab;
    }

    /** The properties of a full sheet: stack size 1 and {@link BlotterTabs#FULL} tabs as default components. */
    public static Item.Properties fullSheet(Item.Properties properties) {
        return properties.stacksTo(1)
                .component(PSDataComponents.BLOTTER_TABS, BlotterTabs.FULL)
                .component(DataComponents.CUSTOM_MODEL_DATA, modelData(BlotterTabs.FULL));
    }

    /** The tabs left. A sheet without the component reads as full. */
    public static int tabs(ItemStack stack) {
        return stack.getOrDefault(PSDataComponents.BLOTTER_TABS, BlotterTabs.FULL);
    }

    /** Sets the tabs left and the model stage together. */
    public static void setTabs(ItemStack stack, int tabs) {
        if (tabs < 0 || tabs > BlotterTabs.FULL) {
            throw new IllegalArgumentException("a sheet has 0 to " + BlotterTabs.FULL + " tabs, not " + tabs);
        }
        stack.set(PSDataComponents.BLOTTER_TABS, tabs);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, modelData(tabs));
    }

    private static CustomModelData modelData(int tabs) {
        return new CustomModelData(List.of((float) tabs), List.of(), List.of(), List.of());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer) {
                player.displayClientMessage(Component.translatable(TEAR_HINT), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            tearOff(player, player.getItemInHand(hand));
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Gives one tab, then takes it off the sheet. The tab goes in first, so it never lands in the
     * slot of a sheet that its last tab empties.
     */
    private void tearOff(Player player, ItemStack sheet) {
        ItemStack torn = new ItemStack(tab.get());
        if (!player.getInventory().add(torn)) {
            player.drop(torn, false);
        }
        int left = tabs(sheet) - 1;
        if (left > 0) {
            setTabs(sheet, left);
        } else {
            sheet.shrink(1);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> consumer, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, consumer, flag);
        consumer.accept(Component.translatable(TEAR_HINT).withStyle(ChatFormatting.GRAY));
    }
}
