package moriz.orangesunshine.substance;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import moriz.orangesunshine.fluid.DrugFluid;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.item.BongItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The tooltip lines of a dose (FS 4.2 and 16.4): {@code Potency: <tier>} for an item, a filled
 * fluid container or a smoking device with something to smoke in the off hand. A smoking device
 * also shows {@link #DEVICE_HINT}. The lines name the tier word only, never units or numbers.
 */
public final class PotencyTooltip {
    /** {@code Potency: %s}, where {@code %s} is the tier word ({@link PotencyTier#tooltipKey()}). */
    public static final String POTENCY = "tooltip.orangesunshine.potency";
    /** "Hold something to smoke in your off hand": the device tooltip and action-bar hint. */
    public static final String DEVICE_HINT = "tooltip.orangesunshine.device_hint";

    private PotencyTooltip() {
    }

    /** The lines to append to the tooltip of {@code stack}. {@code offHand} is the player's off-hand stack. */
    public static List<Component> lines(ItemStack stack, ItemStack offHand, SubstanceIndex index) {
        List<Component> lines = new ArrayList<>(2);
        if (stack.getItem() instanceof BongItem) {
            index.forItem(stack, offHand).ifPresent(dose -> lines.add(potency(dose.tier())));
            lines.add(Component.translatable(DEVICE_HINT).withStyle(ChatFormatting.GRAY));
            return lines;
        }
        dose(stack, index).ifPresent(dose -> lines.add(potency(dose.tier())));
        return lines;
    }

    private static Optional<DoseLookup> dose(ItemStack stack, SubstanceIndex index) {
        Optional<DoseLookup> own = index.forItem(stack, ItemStack.EMPTY);
        if (own.isPresent() || stack.isEmpty()) {
            return own;
        }
        SimpleFluid fluid = FluidContainer.of(stack).getFluid(stack);
        return fluid instanceof DrugFluid drug ? drug.getDose(stack, index) : Optional.empty();
    }

    private static Component potency(PotencyTier tier) {
        return Component.translatable(POTENCY, Component.translatable(tier.tooltipKey())).withStyle(ChatFormatting.GRAY);
    }
}
