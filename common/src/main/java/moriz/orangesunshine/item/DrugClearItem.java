package moriz.orangesunshine.item;

import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.substance.ConsequenceTicker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * An antidote injection (FS 4.7). {@code naloxone} clears every opioid and starts the withdrawal
 * ({@link ConsequenceTicker#naloxone}). {@code furosemide} flushes the oral doses still waiting in
 * the stomach ({@link moriz.orangesunshine.entity.drug.Stomach#flushPending}). Both leave an empty
 * syringe.
 */
public class DrugClearItem extends Item {

    ItemUseAnimation action = ItemUseAnimation.NONE;
    int useTime = 0;
    public DrugClearItem(Item.Properties settings, ItemUseAnimation action, int useTime) {
        super(settings.stacksTo(1));
        this.action = action;
        this.useTime = useTime;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return action;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return stack;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (stack.is(PSItems.NALOXONE)) {
                ConsequenceTicker.naloxone(serverPlayer);
            } else if (stack.is(PSItems.FUROSEMIDE)) {
                DrugProperties.of(serverPlayer).getStomach().flushPending();
            }
        }
        return PSItems.SYRINGE.getDefaultInstance();
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return useTime;
    }
}
