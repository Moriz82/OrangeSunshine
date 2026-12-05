package moriz.orangesunshine.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** An {@link EdibleItem} with one fixed tooltip line, such as the {@code nbome_blotter} tab (FS 5.2). */
public class DescribedEdibleItem extends EdibleItem {
    private final String tooltipKey;

    public DescribedEdibleItem(Item.Properties settings, String tooltipKey) {
        super(settings);
        this.tooltipKey = tooltipKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> consumer, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, consumer, flag);
        consumer.accept(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
    }
}
