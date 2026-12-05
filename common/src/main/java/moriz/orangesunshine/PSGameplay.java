package moriz.orangesunshine;

import java.util.List;

import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.entity.PSTradeOffers;
import moriz.orangesunshine.platform.GameplayRegistryHelper;
import moriz.orangesunshine.platform.Services;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * The mod's furnace fuel, compost chances, flammable blocks, strippable logs and villager trades
 * ({@link PSTradeOffers#registerTrades}). {@link #bootstrap()} registers them on both loaders
 * through {@link Services#gameplay()}.
 *
 * <p>NeoForge reads fuel and compost chances only from data maps:
 * {@code neoforge/src/main/resources/data/neoforge/data_maps/item/furnace_fuels.json} and
 * {@code compostables.json}. {@code NeoForgeDataMapsTest} fails the build if those files differ
 * from {@link #FUELS} and {@link #COMPOSTABLES}. The two lists name items by id path, so that the
 * unit test can read them without the game registries.
 */
public final class PSGameplay {
    /** An item of the mod (id path) that burns in a furnace for {@code burnTicks}. */
    public record Fuel(String item, int burnTicks) {
    }

    /** An item of the mod (id path) that raises a composter's level with {@code chance}. */
    public record Compostable(String item, float chance) {
    }

    /** A block that burns, with the odds of vanilla {@code FireBlock.setFlammable}. */
    public record Flammable(Block block, int igniteOdds, int burnOdds) {
    }

    /** A log that an axe strips into {@code stripped}. */
    public record Strippable(Block log, Block stripped) {
    }

    public static final List<Fuel> FUELS = List.of(
            new Fuel("lattice", 700),
            new Fuel("smoking_pipe", 200),
            new Fuel("weed_joint", 20),
            new Fuel("peyote_joint", 20),
            new Fuel("cigar", 80),
            new Fuel("cigarette", 50),
            new Fuel("wooden_mug", 50));

    /**
     * Seeds and leaves compost like vanilla seeds and leaves (chance 0.3). Vomit is the only use
     * of the item (feature spec judgment call 12).
     */
    public static final List<Compostable> COMPOSTABLES = List.of(
            new Compostable("weed_seeds", 0.3F),
            new Compostable("tomato_leaf", 0.3F),
            new Compostable("vomit", 0.3F));

    private PSGameplay() {
    }

    /** The flammable blocks. A method, not a constant, so that reading the other lists does not load the blocks. */
    public static List<Flammable> flammables() {
        return List.of(
                new Flammable(PSBlocks.JUNIPER_LOG, 5, 5),
                new Flammable(PSBlocks.STRIPPED_JUNIPER_LOG, 5, 5),
                new Flammable(PSBlocks.JUNIPER_WOOD, 5, 5),
                new Flammable(PSBlocks.STRIPPED_JUNIPER_WOOD, 5, 5),
                new Flammable(PSBlocks.JUNIPER_LEAVES, 30, 60),
                new Flammable(PSBlocks.LATTICE, 5, 20),
                new Flammable(PSBlocks.WINE_GRAPE_LATTICE, 5, 20),
                new Flammable(PSBlocks.MORNING_GLORY_LATTICE, 5, 20));
    }

    /** The strippable logs. A method for the same reason as {@link #flammables()}. */
    public static List<Strippable> strippables() {
        return List.of(
                new Strippable(PSBlocks.JUNIPER_LOG, PSBlocks.STRIPPED_JUNIPER_LOG),
                new Strippable(PSBlocks.JUNIPER_WOOD, PSBlocks.STRIPPED_JUNIPER_WOOD));
    }

    /** Registers everything above. Call it once, after the blocks and items are registered. */
    public static void bootstrap() {
        GameplayRegistryHelper gameplay = Services.gameplay();
        FUELS.forEach(fuel -> gameplay.registerFuel(item(fuel.item()), fuel.burnTicks()));
        COMPOSTABLES.forEach(compostable -> gameplay.registerCompostable(item(compostable.item()), compostable.chance()));
        flammables().forEach(flammable -> gameplay.registerFlammable(flammable.block(), flammable.igniteOdds(), flammable.burnOdds()));
        strippables().forEach(strippable -> gameplay.registerStrippable(strippable.log(), strippable.stripped()));
        PSTradeOffers.registerTrades(gameplay);
    }

    /** The registered item {@code orangesunshine:<path>}. */
    public static Item item(String path) {
        Identifier id = OrangeSunshine.id(path);
        return BuiltInRegistries.ITEM.getOptional(id)
                .orElseThrow(() -> new IllegalStateException("no item " + id));
    }
}
