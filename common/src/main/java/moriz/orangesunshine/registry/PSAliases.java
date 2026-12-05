package moriz.orangesunshine.registry;

import java.util.Map;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.platform.RegistryHelper;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * Old ids that load as the canonical ids (feature spec section 14), so worlds and data from the
 * 1.20.1 (R) and 1.12.2 (L12) versions keep their items, blocks, entities and villager
 * professions. Each table maps an old id path in this mod's namespace to the canonical id: a path
 * in this mod's namespace, or a full id with its namespace.
 *
 * <p>The tables are plain data, so tests read them without a Minecraft bootstrap.
 *
 * <p>Rows of section 14 that are not here:
 * <ul>
 *   <li>The L12 item rows {@code weed}, {@code weed_seed}, {@code lsd}, {@code orangesunshine} and
 *       {@code psych_legs}: the 1.12.2 item registry ({@code ModItems}) has none of these ids.</li>
 *   <li>Entity {@code molotov_cocktail}: the entity is discarded. Minecraft drops an entity with an
 *       unknown type when it loads a chunk.</li>
 *   <li>The substance rows: the substance definitions list them as {@code aliases}, and the
 *       substance state ({@code SubstanceState}, {@code DrugProperties}) resolves saved ids through
 *       them. {@link #DRUG_TYPES} keeps the renamed R drug id {@code coccaine} loading in the legacy
 *       drug map and drug influences.</li>
 * </ul>
 */
public final class PSAliases {
    /** Item aliases: R renames, then removed items (psych gear, molotov, iron drying table). */
    public static final Map<String, String> ITEMS = Map.ofEntries(
            Map.entry("cannabis_buds", "weed_bud"),
            Map.entry("cannabis_leaf", "weed_leaf"),
            Map.entry("cannabis_seeds", "weed_seeds"),
            Map.entry("dried_cannabis_buds", "dried_weed_bud"),
            Map.entry("dried_cannabis_leaf", "dried_weed_leaf"),
            Map.entry("joint", "weed_joint"),
            Map.entry("coca_leaves", "coca_leaf"),
            Map.entry("lsd25", "lsd_bottle"),
            Map.entry("ald52", "orangesunshine_bottle"),
            Map.entry("ergot", "ergorot_infected_wheat"),
            Map.entry("red_magic_mushrooms", "red_shrooms"),
            Map.entry("brown_magic_mushrooms", "brown_shrooms"),
            Map.entry("psych_axe", "psych_ingot"),
            Map.entry("psych_boots", "psych_ingot"),
            Map.entry("psych_chest", "psych_ingot"),
            Map.entry("psych_helmet", "psych_ingot"),
            Map.entry("psych_hoe", "psych_ingot"),
            Map.entry("psych_leggings", "psych_ingot"),
            Map.entry("psych_pic", "psych_ingot"),
            Map.entry("psych_shovel", "psych_ingot"),
            Map.entry("psych_sword", "psych_ingot"),
            Map.entry("molotov_cocktail", "bottle"),
            Map.entry("iron_drying_table", "drying_table"));

    /** Block aliases: R renames, the merged iron drying table, then the L12 crop blocks. */
    public static final Map<String, String> BLOCKS = Map.ofEntries(
            Map.entry("cannabis", "weed"),
            Map.entry("tobacco", "tobacco_plant"),
            Map.entry("peyote", "peyote_plant"),
            Map.entry("ayahuasca_block", "ayahuasca"),
            Map.entry("iron_drying_table", "drying_table"),
            Map.entry("weed_crop", "weed"),
            Map.entry("coca_crop", "coca"),
            Map.entry("tobacco_crop", "tobacco_plant"),
            Map.entry("peyote_crop", "peyote_plant"),
            Map.entry("san_pedro_crop", "san_pedro_plant"),
            Map.entry("ayahuasca_crop", "ayahuasca"),
            Map.entry("red_mushroom_crop", "red_shrooms"),
            Map.entry("brown_mushroom_crop", "brown_shrooms"));

    /** Entity type aliases. The L12 ShmokeStackz entity becomes a villager (feature spec judgment call 5). */
    public static final Map<String, String> ENTITY_TYPES = Map.of(
            "shmoke_stackz", "minecraft:villager");

    /** Villager profession aliases (L12). */
    public static final Map<String, String> VILLAGER_PROFESSIONS = Map.of(
            "shmoke_stackz", "shmokestackz");

    /**
     * Interim drug type alias for the legacy drug map and drug influences in saved drug state
     * ({@code DrugProperties.fromNbt} and {@code DrugInfluence.fromNbt} look drug ids up in
     * {@link DrugType#REGISTRY}). The substance state migrates through the substance aliases of
     * feature spec section 14 (Plan 3 Task 3). This alias goes when the legacy drug map and drug
     * influences go.
     */
    public static final Map<String, String> DRUG_TYPES = Map.of(
            "coccaine", "cocaine");

    private PSAliases() {
    }

    /** Adds every alias through the loader. Call it during mod initialization. */
    public static void register(RegistryHelper helper) {
        register(helper, BuiltInRegistries.ITEM, ITEMS);
        register(helper, BuiltInRegistries.BLOCK, BLOCKS);
        register(helper, BuiltInRegistries.ENTITY_TYPE, ENTITY_TYPES);
        register(helper, BuiltInRegistries.VILLAGER_PROFESSION, VILLAGER_PROFESSIONS);
        // Interim: kept while the legacy drug map and drug influences load drug type ids.
        register(helper, DrugType.REGISTRY, DRUG_TYPES);
    }

    private static <T> void register(RegistryHelper helper, Registry<T> registry, Map<String, String> aliases) {
        aliases.forEach((from, to) -> helper.addAlias(registry, OrangeSunshine.id(from),
                to.indexOf(':') < 0 ? OrangeSunshine.id(to) : Identifier.parse(to)));
    }
}
