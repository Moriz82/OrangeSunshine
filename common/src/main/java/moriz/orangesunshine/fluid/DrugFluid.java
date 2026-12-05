package moriz.orangesunshine.fluid;

import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.influence.DrugInfluence;
import moriz.orangesunshine.fluid.alcohol.FluidAppearance;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.item.DrinkableItem;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.effect.GameOnlyEffects;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import moriz.orangesunshine.entity.drug.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

public class DrugFluid extends SimpleFluid implements ConsumableFluid, Combustable {
    protected final List<DrugInfluence> drugInfluences;
    protected final FoodProperties foodLevel;

    protected final moriz.orangesunshine.fluid.DrugFluid.Settings settings;

    protected final Map<String, Identifier> flowTextures = new HashMap<>();

    public DrugFluid(Identifier id, moriz.orangesunshine.fluid.DrugFluid.Settings settings) {
        super(id, settings);
        this.settings = settings;
        this.foodLevel = settings.foodLevel;
        this.drugInfluences = settings.drugInfluences;
    }

    /** Whether a player can drink this fluid ({@link ConsumptionType#DRINK}). */
    public boolean isDrinkable() {
        return settings.drinkable;
    }

    /** Whether a player can inject this fluid ({@link ConsumptionType#INJECT}). */
    public boolean isInjectable() {
        return settings.injectable;
    }

    @Nullable
    public FoodProperties getFoodLevel(ItemStack fluidStack) {
        return foodLevel;
    }

    public void getDrugInfluences(ItemStack fluidStack, List<DrugInfluence> list) {
        getDrugInfluencesPerLiter(fluidStack, influence -> {
            DrugInfluence clone = influence.clone();
            clone.setMaxInfluence(clone.getMaxInfluence() * FluidContainer.of(fluidStack).getLevel(fluidStack) / FluidVolumes.BUCKET);
            list.add(clone);
        });
    }

    public void getDrugInfluencesPerLiter(ItemStack stack, Consumer<DrugInfluence> consumer) {
        drugInfluences.forEach(consumer);
    }

    @Override
    public boolean canConsume(ItemStack fluidStack, LivingEntity entity, ConsumptionType type) {
        if (type == ConsumptionType.DRINK) {
            return settings.drinkable && (
                    !(entity instanceof Player)
                    || getFoodLevel(fluidStack) == null
                    || ((Player)entity).getFoodData().needsFood()
                );
        }

        return settings.injectable;
    }

    /**
     * The dose of one drink or injection of {@code fluidStack}: {@link SubstanceIndex#forFluid} with
     * this fluid's id and {@link #getDistillation} (ruling P3-R9).
     */
    public Optional<DoseLookup> getDose(ItemStack fluidStack, SubstanceIndex index) {
        return index.forFluid(getId(), getDistillation(fluidStack));
    }

    /** The distillation count that {@link SubstanceIndex#forFluid} reads. 0 except for alcohol. */
    protected int getDistillation(ItemStack fluidStack) {
        return 0;
    }

    /**
     * The legacy influences of the game-only states (FS 4.8, for example the warmth of a hot drink)
     * in {@code fluidStack}. Substances dose through {@link #getDose} instead.
     */
    public void getGameOnlyInfluences(ItemStack fluidStack, List<DrugInfluence> list) {
        List<DrugInfluence> all = new ArrayList<>();
        getDrugInfluences(fluidStack, all);
        for (DrugInfluence influence : all) {
            if (GameOnlyEffects.TYPES.contains(influence.getDrugType()) && influence.getMaxInfluence() > 0) {
                list.add(influence);
            }
        }
    }

    /** Doses the substance of the fluid ({@link #getDose}) and adds the game-only influences. */
    @Override
    public void consume(ItemStack fluidStack, LivingEntity entity, ConsumptionType type) {
        if (entity instanceof ServerPlayer player) {
            getDose(fluidStack, SubstanceManager.current()).ifPresent(dose -> DoseEngine.applyDose(player, dose));
        }
        DrugProperties.of(entity).ifPresent(drugProperties -> {
            List<DrugInfluence> gameOnly = new ArrayList<>();
            getGameOnlyInfluences(fluidStack, gameOnly);
            if (!gameOnly.isEmpty()) {
                drugProperties.addAll(gameOnly);
            }
        });

        if (type == ConsumptionType.DRINK) {
            if (foodLevel != null && entity instanceof Player player) {
                player.getFoodData().eat(foodLevel);
            }
        }
    }

    @Override
    public float getFireStrength(ItemStack fluidStack) {
        return getAlcohol(fluidStack) * FluidContainer.of(fluidStack).getLevel(fluidStack) / FluidVolumes.BUCKET * 2.0f;
    }

    @Override
    public float getExplosionStrength(ItemStack fluidStack) {
        return getAlcohol(fluidStack) * FluidContainer.of(fluidStack).getLevel(fluidStack) / FluidVolumes.BUCKET * 0.6f;
    }

    @Override
    public Optional<Identifier> getFlowTexture(ItemStack stack) {
        return Optional.ofNullable(settings.appearance.apply(stack))
                .map(FluidAppearance::still)
                .map(name -> flowTextures.computeIfAbsent(name, this::getFlowTexture));
    }

    protected Identifier getFlowTexture(String name) {
        return getId().withPath(p -> "block/fluid/" + name);
    }

    private float getAlcohol(ItemStack fluidStack) {
        float alcohol = 0.0f;

        List<DrugInfluence> drugInfluences = new ArrayList<>();
        getDrugInfluences(fluidStack, drugInfluences);

        for (DrugInfluence drugInfluence : drugInfluences) {
            if (drugInfluence.isOf(DrugType.ALCOHOL)) {
                alcohol += drugInfluence.getMaxInfluence();
            }
        }
        return Mth.clamp(alcohol, 0.0f, 1.0f);
    }

    /**
     * An injectable fluid goes only into an injecting container (a syringe), so a cup that a fill
     * recipe filled can be poured into an empty syringe (ruling P3-R26). Other fluids go into any
     * container but the wooden mug.
     */
    @Override
    public boolean isSuitableContainer(FluidContainer container) {
        return container != PSItems.WOODEN_MUG && (!settings.injectable
                || container instanceof DrinkableItem drinkable && drinkable.getConsumptionType() == ConsumptionType.INJECT);
    }

    public static class Settings extends SimpleFluid.Settings {
        private boolean drinkable;
        private boolean injectable;

        private List<DrugInfluence> drugInfluences = new ArrayList<>();
        private FoodProperties foodLevel;

        protected Function<ItemStack, FluidAppearance> appearance = stack -> null;

        public moriz.orangesunshine.fluid.DrugFluid.Settings drinkable() {
            drinkable = true;
            return this;
        }

        public moriz.orangesunshine.fluid.DrugFluid.Settings injectable() {
            injectable = true;
            return this;
        }

        public moriz.orangesunshine.fluid.DrugFluid.Settings influence(DrugInfluence... influences) {
            drugInfluences.addAll(List.of(influences));
            return this;
        }

        public moriz.orangesunshine.fluid.DrugFluid.Settings food(FoodProperties food) {
            this.foodLevel = food;
            return this;
        }

        public moriz.orangesunshine.fluid.DrugFluid.Settings appearance(FluidAppearance appearance) {
            this.appearance = stack -> appearance;
            return this;
        }
    }
}
