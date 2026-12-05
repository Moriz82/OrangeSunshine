package moriz.orangesunshine.item;

import moriz.orangesunshine.fluid.ConsumableFluid;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * A syringe. An empty {@code syringe} injects the fluid it holds. A filled syringe item with its own
 * dose in the substance files ({@code cocaine_syringe}, {@code morphine_syringe}, intravenous, FS
 * 4.2 and 15.14) injects that dose and leaves an empty syringe.
 */
public class InjectableItem extends DrinkableItem {
    public static final int FLUID_PER_INJECTION = 10;
    private static final int DEFAULT_USE_TIME = 32;

    public InjectableItem(Item.Properties settings, int capacity) {
        super(settings, capacity, FLUID_PER_INJECTION, DEFAULT_USE_TIME, ConsumableFluid.ConsumptionType.INJECT);
    }

    private static boolean hasOwnDose(Level level, ItemStack stack) {
        return SubstanceManager.forLevel(level).forItem(stack, ItemStack.EMPTY).isPresent();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hasOwnDose(level, player.getItemInHand(hand))) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!DoseEngine.applyItemDose(entity, stack, ItemStack.EMPTY)) {
            return super.finishUsingItem(stack, level, entity);
        }
        if (entity.hasInfiniteMaterials()) {
            return stack;
        }
        stack.shrink(1);
        ItemStack syringe = new ItemStack(PSItems.SYRINGE);
        if (stack.isEmpty()) {
            return syringe;
        }
        if (entity instanceof Player player && !player.getInventory().add(syringe)) {
            player.drop(syringe, false);
        }
        return stack;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return getFluid(stack).isEmpty() && this != PSItems.SYRINGE ? ItemUseAnimation.BOW : super.getUseAnimation(stack);
    }
}
