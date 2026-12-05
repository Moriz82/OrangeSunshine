package moriz.orangesunshine.item;

import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.component.DataComponents;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.influence.DrugInfluence;
import moriz.orangesunshine.substance.DoseEngine;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * An item that is eaten or drunk. Its dose comes from the substance files (FS 4.2,
 * {@link DoseEngine#applyItemDose}). An item of a game-only state (FS 4.8, {@code jolly_rancher})
 * keeps its legacy drug influence instead.
 */
public class EdibleItem extends Item {
    public static final FoodProperties NON_FILLING_EDIBLE = new FoodProperties.Builder().nutrition(0).saturationModifier(0.1F).alwaysEdible().build();
    public static final FoodProperties HAS_MUFFIN = new FoodProperties.Builder().nutrition(2).saturationModifier(0.1F).alwaysEdible().build();
    public static final FoodProperties TOMATO = new FoodProperties.Builder().nutrition(1).saturationModifier(1.9F).alwaysEdible().build();

    @Nullable
    private final DrugInfluence gameOnlyState;
    @Nullable
    private final ItemUseAnimation useAnimation;

    public EdibleItem(Item.Properties settings) {
        this(settings, null, null);
    }

    public EdibleItem(Item.Properties settings, @Nullable ItemUseAnimation useAnimation) {
        this(settings, useAnimation, null);
    }

    /** An item of a game-only state (FS 4.8): eating it adds a copy of {@code gameOnlyState}. */
    public EdibleItem(Item.Properties settings, DrugInfluence gameOnlyState) {
        this(settings, null, gameOnlyState);
    }

    private EdibleItem(Item.Properties settings, @Nullable ItemUseAnimation useAnimation, @Nullable DrugInfluence gameOnlyState) {
        super(settings);
        this.gameOnlyState = gameOnlyState;
        this.useAnimation = useAnimation;
    }

    /** The legacy influence of a game-only state (FS 4.8) that eating this item adds. Empty for substance items. */
    public Optional<DrugInfluence> getGameOnlyState() {
        return Optional.ofNullable(gameOnlyState);
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return useAnimation != null ? useAnimation : super.getUseAnimation(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        DoseEngine.applyItemDose(user, stack, ItemStack.EMPTY);
        ItemStack remainder = super.finishUsingItem(stack, level, user);

        if (stack.get(DataComponents.FOOD) == null && user.hasInfiniteMaterials() && !remainder.isEmpty()) {
            remainder.shrink(1);
        }

        if (gameOnlyState != null) {
            DrugProperties.of(user).ifPresent(drugProperties -> drugProperties.addToDrug(gameOnlyState.clone()));
        }
        return remainder;
    }
}
