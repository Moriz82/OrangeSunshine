package moriz.orangesunshine.fluid;

import moriz.orangesunshine.PSTags;
import moriz.orangesunshine.config.PSConfig;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.influence.DrugInfluence;
import moriz.orangesunshine.fluid.alcohol.DrinkType;
import moriz.orangesunshine.fluid.alcohol.DrinkTypes;
import moriz.orangesunshine.fluid.alcohol.Maturity;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.fluid.container.Resovoir;
import moriz.orangesunshine.fluid.physical.FluidStateManager;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.util.MathUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.google.common.base.Suppliers;

public class AlcoholicFluid extends DrugFluid implements Processable {
    public static final Attribute<Integer> DISTILLATION = Attribute.ofInt("distillation", 0, 16);
    public static final Attribute<Integer> MATURATION = Attribute.ofInt("maturation", 0, 16);

    /** The fermentation of a fully fermented drink. */
    public static final int FERMENTATION_STEPS = 2;
    public static final Attribute<Integer> FERMENTATION = Attribute.ofInt("fermentation", 0, FERMENTATION_STEPS);
    public static final Attribute<Boolean> VINEGAR = Attribute.ofBoolean("vinegar");

    final moriz.orangesunshine.fluid.AlcoholicFluid.Settings settings;

    public AlcoholicFluid(Identifier id, moriz.orangesunshine.fluid.AlcoholicFluid.Settings settings) {
        super(id, settings.drinkable().with(createVariantProperty(settings)));
        this.settings = settings;
    }

    private static FluidStateManager.FluidProperty<Integer> createVariantProperty(moriz.orangesunshine.fluid.AlcoholicFluid.Settings settings) {
        int maxVariant = Math.max(0, settings.states.get().size() - 1);
        return new FluidStateManager.FluidProperty<>(IntegerProperty.create("variant", 0, maxVariant), (stack, variant) ->
                settings.states.get().get(Mth.clamp(variant, 0, maxVariant)).apply(stack),
                stack -> settings.states.get().stream()
                        .filter(s -> s.entry().predicate().test(stack))
                        .findFirst()
                        .map(match -> settings.states.get().indexOf(match))
                        .orElse(0)
        );
    }

    protected int getDistilledColor() {
        return settings.distilledColor;
    }

    protected int getMatureColor() {
        return settings.matureColor;
    }

    /** Ruling P3-R9: the alcohol sources pick their tier by the distillation count of the drink. */
    @Override
    protected int getDistillation(ItemStack fluidStack) {
        return DISTILLATION.get(fluidStack);
    }

    /**
     * Ruling P3-R17: a drink doses alcohol only once it holds alcohol (fermented, distilled or
     * matured). Fresh juice and mash give none, as in the legacy formula ({@link #alcoholPerLiter}).
     */
    @Override
    public Optional<DoseLookup> getDose(ItemStack fluidStack, SubstanceIndex index) {
        return alcoholPerLiter(fluidStack) > 0 ? super.getDose(fluidStack, index) : Optional.empty();
    }

    /** The legacy alcohol amount per liter of {@code stack}: 0 until it ferments, distills or matures. */
    private double alcoholPerLiter(ItemStack stack) {
        return settings.fermentationAlcohol * (FERMENTATION.get(stack) / (double) FERMENTATION_STEPS)
                + settings.distillationAlcohol * MathUtils.progress(DISTILLATION.get(stack))
                + settings.maturationAlcohol * MathUtils.progress(MATURATION.get(stack) * 0.2F);
    }

    @Override
    public void getDrugInfluencesPerLiter(ItemStack stack, Consumer<DrugInfluence> consumer) {
        super.getDrugInfluencesPerLiter(stack, consumer);

        consumer.accept(new DrugInfluence(settings.drugType, 20, 0.003, 0.002, alcoholPerLiter(stack)));
        settings.variants.find(stack).extraDrug().ifPresent(drug -> {
            consumer.accept(drug.clone());
        });
    }

    @Override
    public int getProcessingTime(Resovoir tank, ProcessType type, @Nullable Resovoir complement) {
        if (type == ProcessType.DISTILL) {
            if (FERMENTATION.get(tank.getContents()) < FERMENTATION_STEPS || MATURATION.get(tank.getContents()) != 0) {
                return UNCONVERTABLE;
            }

            return settings.tickInfo.get().ticksPerDistillation;
        }

        if (type == ProcessType.MATURE) {
            if (FERMENTATION.get(tank.getContents()) < FERMENTATION_STEPS) {
                return UNCONVERTABLE;
            }
            return settings.tickInfo.get().ticksPerMaturation;
        }

        if (type == ProcessType.FERMENT) {
            if (FERMENTATION.get(tank.getContents()) < FERMENTATION_STEPS) {
                return settings.tickInfo.get().ticksPerFermentation;
            }
            return settings.tickInfo.get().ticksUntilAcetification;
        }

        return UNCONVERTABLE;
    }

    @Override
    public ItemStack process(Resovoir tank, ProcessType type, @Nullable Resovoir complement) {
        MutableFluidContainer contents = tank.getContents();

        if (type == ProcessType.DISTILL) {
            int fermentation = FERMENTATION.get(contents);


            if (fermentation < FERMENTATION_STEPS) {
                return ItemStack.EMPTY;
            }

            int distillation = DISTILLATION.get(contents);

            DISTILLATION.set(contents, distillation + 1);

            contents.drain(Mth.floor(contents.getLevel() * MathUtils.progress(distillation, 0.5F)));
            return PSFluids.SLURRY.getDefaultStack(1);
        }

        if (type == ProcessType.MATURE) {
            MATURATION.set(contents, MATURATION.get(contents) + 1);
        }

        if (type == ProcessType.FERMENT) {
            int fermentation = FERMENTATION.get(contents);

            if (fermentation < FERMENTATION_STEPS) {
                FERMENTATION.set(contents, fermentation + 1);
            } else {
                VINEGAR.set(contents, true);
            }
        }

        return ItemStack.EMPTY;
    }

    /**
     * The stages the machines run, as {@link #getProcessingTime} and {@link #process} define them
     * (RC-16, RC-17). A drink ferments in the mash tub first. The distillery and the barrel take
     * it only when it is fully fermented, and the distillery only before it matures. A fully
     * fermented drink turns into vinegar in the mash tub after {@code ticksUntilAcetification} and
     * keeps its fermentation. The stages run between the drink types the variants declare.
     */
    @Override
    public void getProcessStages(ProcessType type, ProcessStageConsumer consumer) {
        PSConfig.Balancing.FluidProperties.TickInfo ticks = settings.tickInfo.get();
        if (type == ProcessType.DISTILL) {
            fermentedStages(ticks.ticksPerDistillation, DrinkTypes.State::distillation,
                    DrinkTypes.State::maturation, from -> from.maturation() == 0, consumer);
        }

        if (type == ProcessType.MATURE) {
            fermentedStages(ticks.ticksPerMaturation, DrinkTypes.State::maturation,
                    DrinkTypes.State::distillation, from -> true, consumer);
        }

        if (type == ProcessType.FERMENT) {
            generateRecipeConversions(DrinkTypes.State::fermentation,
                    DrinkTypes.State::distillation,
                    DrinkTypes.State::maturation, (from, to, change) -> consumer.accept(ticks.ticksPerFermentation, change,
                            stack -> List.of(from.apply(stack)), stack -> List.of(to.apply(stack))));
            acetificationStages(ticks.ticksUntilAcetification, consumer);
        }
    }

    /**
     * The stages of a process that needs a fully fermented drink: each conversion between the
     * declared drink types, from full fermentation, if the machine {@code accepts} its start.
     */
    private void fermentedStages(int time, Function<DrinkTypes.State, Integer> valueGetter,
            Function<DrinkTypes.State, Integer> fixed, Predicate<DrinkTypes.State> accepts, ProcessStageConsumer consumer) {
        Set<List<Integer>> emitted = new HashSet<>();
        generateRecipeConversions(valueGetter, fixed, DrinkTypes.State::fermentation, (from, to, change) -> {
            DrinkTypes.State start = fullyFermented(from);
            DrinkTypes.State end = fullyFermented(to);
            if (accepts.test(start) && emitted.add(List.of(start.distillation(), start.maturation(), end.distillation(), end.maturation()))) {
                consumer.accept(time, change, stack -> List.of(start.apply(stack)), stack -> List.of(end.apply(stack)));
            }
        });
    }

    /** One step from full fermentation to vinegar for each distillation and maturation of the declared drink types. */
    private void acetificationStages(int time, ProcessStageConsumer consumer) {
        Set<List<Integer>> emitted = new HashSet<>();
        settings.states.get().stream().filter(state -> !state.vinegar()).forEach(state -> {
            DrinkTypes.State start = fullyFermented(state);
            if (emitted.add(List.of(start.distillation(), start.maturation()))) {
                DrinkTypes.State end = new DrinkTypes.State(start.distillation(), start.maturation(), start.fermentation(), true, start.entry());
                consumer.accept(time, 1, stack -> List.of(start.apply(stack)), stack -> List.of(end.apply(stack)));
            }
        });
    }

    private static DrinkTypes.State fullyFermented(DrinkTypes.State state) {
        return new DrinkTypes.State(state.distillation(), state.maturation(), FERMENTATION_STEPS, state.vinegar(), state.entry());
    }

    private interface Conversion {
        void accept(DrinkTypes.State from, DrinkTypes.State to, int change);
    }

    /**
     * Each pair of declared drink types (not vinegar) that differ only in {@code valueGetter},
     * from the lower to the higher value.
     */
    private void generateRecipeConversions(Function<DrinkTypes.State, Integer> valueGetter,
            Function<DrinkTypes.State, Integer> fixA,
            Function<DrinkTypes.State, Integer> fixB,
            Conversion consumer) {
        List<DrinkTypes.State> states = settings.states.get();
        for (DrinkTypes.State state : states) {
            if (state.vinegar()) {
                continue;
            }
            states.stream()
                    .filter(s -> fixA.apply(s).equals(fixA.apply(state))
                            && fixB.apply(s).equals(fixB.apply(state))
                            && !s.vinegar())
                    .forEach(s -> {
                        int difference = valueGetter.apply(state) - valueGetter.apply(s);
                        if (difference > 0) {
                            consumer.accept(s, state, difference);
                        }
                    });
        }
    }

    @Override
    public int getHash(ItemStack stack) {
        return Objects.hash(this, getDrinkType(stack));
    }

    /** The drink that {@code stack} shows: the first variant whose state predicate matches its attributes. */
    public DrinkType getDrinkType(ItemStack stack) {
        return settings.variants.find(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        return getDrinkType(stack).getName(Component.translatable(getTranslationKey()));
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable Level world, List<Component> tooltip, Item.TooltipContext context) {

        int distillation = DISTILLATION.get(stack);
        int maturation = MATURATION.get(stack);
        int fermentation = FERMENTATION.get(stack);

        // Ruling P3-R62: words only. Strength from the distillations, the fermentation stage, and the age.
        if (distillation > 0) {
            String strength = distillation == 1 ? "distilled" : distillation == 2 ? "twice" : "many";
            tooltip.add(Component.translatable("orangesunshine.alcohol.strength." + strength).withStyle(ChatFormatting.GRAY));
        }

        if (fermentation > 0) {
            String stage = fermentation >= FERMENTATION_STEPS ? "full" : "partial";
            tooltip.add(Component.translatable("orangesunshine.alcohol.fermentation." + stage).withStyle(ChatFormatting.GRAY));
        }

        if (maturation > 0) {
            tooltip.add(Component.translatable("orangesunshine.alcohol.age", Maturity.getMaturity(maturation).getName()).withStyle(ChatFormatting.GRAY));
        }

        //if (distillation > 0 || maturation > 0 || fermentation > 0) {
        //    tooltip.add(Component.empty());
        //    tooltip.add(settings.profile.getFlavour(distillation, fermentation, maturation));
        //}
    }

    @Override
    public int getColor(ItemStack stack) {
        return MathUtils.mixColors(
                MathUtils.mixColors(
                        super.getColor(stack),
                        getDistilledColor(),
                        MathUtils.progress(DISTILLATION.get(stack))
                ),
                getMatureColor(),
                MathUtils.progress(MATURATION.get(stack) * 0.2F)
        );
    }

    @Override
    public Identifier getSymbol(ItemStack stack) {
        return settings.variants.find(stack).getSymbol(getId());
    }

    @Override
    public void getDefaultStacks(FluidContainer container, Consumer<ItemStack> consumer) {
        settings.states.get().forEach(state -> consumer.accept(state.apply(getDefaultStack(container))));
    }

    @SuppressWarnings("deprecation")
    @Override
    public boolean isSuitableContainer(FluidContainer container) {
        return container.asItem().builtInRegistryHolder().is(PSTags.Items.SUITABLE_ALCOHOLIC_DRINK_RECEPTICALS);
    }

    public static class Settings extends DrugFluid.Settings {
        protected DrinkTypes variants = DrinkTypes.empty();

        private double fermentationAlcohol;
        private double distillationAlcohol;
        private double maturationAlcohol;

        private int matureColor = 0xcc592518;
        private int distilledColor = 0x33ffffff;

        DrugType drugType = DrugType.ALCOHOL;

        final Supplier<List<DrinkTypes.State>> states = Suppliers.memoize(() -> variants.streamStates().toList());

        public Supplier<PSConfig.Balancing.FluidProperties.TickInfo> tickInfo;

        public Settings() {
            this.appearance = stack -> variants.find(stack).appearance();
        }

        public moriz.orangesunshine.fluid.AlcoholicFluid.Settings drug(DrugType drug) {
            this.drugType = drug;
            return this;
        }

        public moriz.orangesunshine.fluid.AlcoholicFluid.Settings matureColor(int matureColor) {
            this.matureColor = matureColor;
            return this;
        }

        public moriz.orangesunshine.fluid.AlcoholicFluid.Settings distilledColor(int distilledColor) {
            this.distilledColor = distilledColor;
            return this;
        }

        public moriz.orangesunshine.fluid.AlcoholicFluid.Settings variants(DrinkTypes variants) {
            this.variants = variants;
            return this;
        }

        public moriz.orangesunshine.fluid.AlcoholicFluid.Settings alcohol(double fermentationAlcohol, double distillationAlcohol, double maturationAlcohol) {
            this.fermentationAlcohol = fermentationAlcohol;
            this.distillationAlcohol = distillationAlcohol;
            this.maturationAlcohol = maturationAlcohol;
            return this;
        }

        public moriz.orangesunshine.fluid.AlcoholicFluid.Settings tickRate(Supplier<PSConfig.Balancing.FluidProperties.TickInfo> tickInfo) {
            this.tickInfo = tickInfo;
            return this;
        }
    }
}
