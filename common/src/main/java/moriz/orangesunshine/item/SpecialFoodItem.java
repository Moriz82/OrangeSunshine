package moriz.orangesunshine.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class SpecialFoodItem extends Item {
    public int eatSpeed;

    public SpecialFoodItem(Item.Properties settings, int eatSpeed) {
        super(settings);
        this.eatSpeed = eatSpeed;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return eatSpeed;
    }
}
