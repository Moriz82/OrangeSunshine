package moriz.orangesunshine.item;

import java.util.List;
import java.util.function.Consumer;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.item.PSDataComponents.PillContents;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Route;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceRoute;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A prescription pill that may be counterfeit (FS 4.7, judgment call 19): {@code perc_30}. Its own
 * dose comes from the substance files like any {@link EdibleItem}. The hidden component
 * {@link PSDataComponents#PILL_CONTENTS} decides whether it is laced: {@code fentanyl} always is,
 * {@code unknown} rolls {@code counterfeitLaceChance} at use, and a pill without it is genuine.
 *
 * <p>A laced pill also doses fentanyl at the strong tier and sends {@link #LACED_MESSAGE}. The rest
 * of the stack then holds {@code fentanyl} and {@link PSDataComponents#PILL_CONTENTS_KNOWN}, so its
 * tooltip shows {@link #CONTENTS_FENTANYL}. Before that, every pill shows the same tooltip.
 */
public class PillItem extends EdibleItem {
    /** "That PERC-30 was not what it seemed" (FS 4.7), on the action bar after a laced use. */
    public static final String LACED_MESSAGE = "message.orangesunshine.perc_30_laced";
    /** "Contents: fentanyl" (FS 4.7), the tooltip line of a known laced stack. */
    public static final String CONTENTS_FENTANYL = "tooltip.orangesunshine.pill_contents.fentanyl";
    /** FS 4.7: a laced pill adds fentanyl at this tier. */
    public static final PotencyTier LACED_TIER = PotencyTier.STRONG;

    public PillItem(Item.Properties settings) {
        super(settings);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        boolean laced = user instanceof ServerPlayer player && isLaced(stack, player.getRandom());
        ItemStack remainder = super.finishUsingItem(stack, level, user);
        if (laced) {
            ServerPlayer player = (ServerPlayer) user;
            doseFentanyl(player);
            player.displayClientMessage(Component.translatable(LACED_MESSAGE), true);
            if (!remainder.isEmpty() && remainder.is(this)) {
                remainder.set(PSDataComponents.PILL_CONTENTS, PillContents.FENTANYL);
                remainder.set(PSDataComponents.PILL_CONTENTS_KNOWN, true);
            }
        }
        return remainder;
    }

    private static boolean isLaced(ItemStack stack, RandomSource random) {
        return switch (stack.getOrDefault(PSDataComponents.PILL_CONTENTS, PillContents.GENUINE)) {
            case GENUINE -> false;
            case FENTANYL -> true;
            case UNKNOWN -> random.nextFloat() < OrangeSunshine.getConfig().balancing.substances.counterfeitLaceChance;
        };
    }

    /** Fentanyl on the oral route when it has one, else on its first route (as secondary doses do). */
    private static void doseFentanyl(ServerPlayer player) {
        SubstanceIndex index = SubstanceManager.current();
        int fentanyl = index.indexOf(OrangeSunshine.id("fentanyl"));
        if (fentanyl < 0) {
            OrangeSunshine.LOGGER.warn("A laced PERC-30 found no fentanyl substance; only its own dose applies");
            return;
        }
        List<SubstanceRoute> routes = index.get(fentanyl).routes();
        Route route = routes.stream().anyMatch(candidate -> candidate.route() == Route.ORAL) ? Route.ORAL : routes.get(0).route();
        DoseEngine.applyDose(player, new DoseLookup(fentanyl, route, LACED_TIER, List.of()));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> consumer, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, consumer, flag);
        if (Boolean.TRUE.equals(stack.get(PSDataComponents.PILL_CONTENTS_KNOWN))
                && stack.get(PSDataComponents.PILL_CONTENTS) == PillContents.FENTANYL) {
            consumer.accept(Component.translatable(CONTENTS_FENTANYL).withStyle(ChatFormatting.RED));
        }
    }
}
