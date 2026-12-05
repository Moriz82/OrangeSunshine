package moriz.orangesunshine.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import org.joml.Vector3f;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.influence.DrugInfluence;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.PotencyTooltip;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A smoking device: bong, smoking pipe or rig (FS 4.2). Hold it in the main hand and the substance
 * in the off hand, then use it: one use smokes one off-hand item and doses it through the substance
 * files ({@code via} sources). A use with an empty or unsupported off hand shows the action-bar hint
 * {@link PotencyTooltip#DEVICE_HINT}.
 *
 * <p>The bong and the rig hold water (FS 16.5): using one on a water source fills it to
 * {@link #maxWaterCharges()} charges, like a glass bottle, and so do the {@code bong_fill} and
 * {@code rig_fill} recipes. Each rip or dab uses one charge. Without water it cannot be used and
 * shows the hint. The charges are the {@link PSDataComponents#WATER_CHARGES} component, which an
 * empty stack does not have.
 *
 * <p>A game-only state (FS 4.8, harmonium) keeps its legacy consumable ({@link #consumes}).
 */
public class BongItem extends Item {
    /** Legacy off-hand consumables of the game-only states (FS 4.8). Substances come from the substance files. */
    public final List<Consumable> consumables = new ArrayList<>();

    private final boolean holdsWater;

    public BongItem(Item.Properties settings, boolean holdsWater) {
        super(settings);
        this.holdsWater = holdsWater;
    }

    /** Adds a legacy consumable of a game-only state (FS 4.8). */
    public BongItem consumes(Consumable consumable) {
        consumables.add(consumable);
        return this;
    }

    /** True for the bong and the rig, which need water (FS 16.5). */
    public boolean holdsWater() {
        return holdsWater;
    }

    /** The water charges of {@code stack}, 0 when it holds no water. */
    public static int waterCharges(ItemStack stack) {
        return stack.getOrDefault(PSDataComponents.WATER_CHARGES, 0);
    }

    /** The charges of a filled bong or rig: config {@code bongWaterUses} (FS 16.5 {@code bong_water_uses}), at least 1. */
    public static int maxWaterCharges() {
        return Math.max(1, OrangeSunshine.getConfig().balancing.bongWaterUses);
    }

    /** Fills {@code stack} with {@link #maxWaterCharges()} charges. */
    public static void fillWithWater(ItemStack stack) {
        stack.set(PSDataComponents.WATER_CHARGES, maxWaterCharges());
    }

    private static void useWaterCharge(ItemStack stack) {
        int charges = waterCharges(stack) - 1;
        if (charges > 0) {
            stack.set(PSDataComponents.WATER_CHARGES, charges);
        } else {
            stack.remove(PSDataComponents.WATER_CHARGES);
        }
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TOOT_HORN;
    }

    /**
     * The fill recipes write a fixed number of charges. Crafting sets the configured number
     * ({@link #maxWaterCharges()}) on a result that holds water.
     */
    @Override
    public void onCraftedPostProcess(ItemStack stack, Level level) {
        super.onCraftedPostProcess(stack, level);
        if (holdsWater && stack.has(PSDataComponents.WATER_CHARGES)) {
            fillWithWater(stack);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player) || !hasWater(stack)) {
            return stack;
        }
        InteractionHand hand = entity.getUsedItemHand();
        ItemStack smoked = player.getItemInHand(otherHand(hand));
        Optional<DoseLookup> dose = SubstanceManager.forLevel(level).forItem(stack, smoked);
        Optional<Consumable> consumable = dose.isPresent() ? Optional.empty() : gameOnlyConsumable(smoked);
        if (dose.isEmpty() && consumable.isEmpty()) {
            return stack;
        }
        DrugProperties properties = DrugProperties.of(player);
        if (dose.isPresent() && player instanceof ServerPlayer serverPlayer) {
            DoseEngine.applyDose(serverPlayer, dose.get());
        }
        consumable.ifPresent(legacy -> properties.addAll(legacy.drugInfluences().apply(smoked)));
        Vector3f smokeColor = consumable.map(Consumable::smokeColor).orElse(SmokeableItem.WHITE);
        smoked.consume(1, entity);
        if (holdsWater) {
            useWaterCharge(stack);
        }
        stack.hurtAndBreak(1, entity, hand);
        properties.startBreathingSmoke(10 + level.random.nextInt(10), smokeColor);
        return stack;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (holdsWater && waterCharges(stack) < maxWaterCharges() && fillFromWater(level, player, stack)) {
            return InteractionResult.SUCCESS;
        }
        if (DrugProperties.of(player).isBreathingSmoke()) {
            return InteractionResult.FAIL;
        }
        if (!hasWater(stack) || !canSmoke(level, stack, player.getItemInHand(otherHand(hand)))) {
            showDeviceHint(player);
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    /** Fills the stack when the player looks at a water source in reach, like a glass bottle. */
    private boolean fillFromWater(Level level, Player player, ItemStack stack) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK || !level.mayInteract(player, hit.getBlockPos())
                || !level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
            return false;
        }
        level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PICKUP, hit.getBlockPos());
        fillWithWater(stack);
        return true;
    }

    private boolean hasWater(ItemStack stack) {
        return !holdsWater || waterCharges(stack) > 0;
    }

    private boolean canSmoke(Level level, ItemStack device, ItemStack smoked) {
        return SubstanceManager.forLevel(level).forItem(device, smoked).isPresent() || gameOnlyConsumable(smoked).isPresent();
    }

    private Optional<Consumable> gameOnlyConsumable(ItemStack smoked) {
        if (smoked.isEmpty()) {
            return Optional.empty();
        }
        for (Consumable consumable : consumables) {
            if (ItemStack.isSameItem(smoked, consumable.consumedItem())) {
                return Optional.of(consumable);
            }
        }
        return Optional.empty();
    }

    /** The action-bar hint of an unusable device (FS 4.2). The server sends it, so it shows once. */
    private static void showDeviceHint(Player player) {
        if (player instanceof ServerPlayer) {
            player.displayClientMessage(Component.translatable(PotencyTooltip.DEVICE_HINT), true);
        }
    }

    private static InteractionHand otherHand(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 30;
    }

    /** A legacy off-hand consumable of a game-only state (FS 4.8): the item and the influences it adds. */
    public record Consumable(
            ItemStack consumedItem,
            Function<ItemStack, List<DrugInfluence>> drugInfluences,
            Vector3f smokeColor
    ) {
        public Consumable(ItemStack consumedItem, Function<ItemStack, DrugInfluence> drugInfluences) {
            this(consumedItem, stack -> List.of(drugInfluences.apply(stack)), SmokeableItem.WHITE);
        }
    }
}
