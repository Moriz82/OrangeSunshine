package moriz.orangesunshine;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public interface PSTags {
    TagKey<Block> BARRELS = of("barrels");
    TagKey<Block> DRYING_TABLES = of("drying_tables");

    static TagKey<Block> of(String name) {
        return TagKey.create(Registries.BLOCK, OrangeSunshine.id(name));
    }

    interface Items {
        TagKey<Item> BOTTLES = of("bottles");
        TagKey<Item> BARRELS = of("barrels");
        TagKey<Item> PLACEABLE = of("placeable");
        TagKey<Item> DRINK_RECEPTICALS = of("drink_recepticals");
        TagKey<Item> SUITABLE_HOT_DRINK_RECEPTICALS = of("suitable_hot_drink_recepticals");
        TagKey<Item> SUITABLE_ALCOHOLIC_DRINK_RECEPTICALS = of("suitable_alcoholic_drink_recepticals");
        TagKey<Item> CAN_GO_INTO_PAPER_BAG = of("can_go_into_paper_bag");
        TagKey<Item> DRUG_CROP_SEEDS = of("drug_crop_seeds");
        TagKey<Item> CHEMISTRY = of("chemistry");
        TagKey<Item> COMPOUNDS = of("chemistry/compounds");
        TagKey<Item> MIXTURES = of("chemistry/mixtures");
        TagKey<Item> BEAKERS = of("chemistry/beakers");
        TagKey<Item> VIALS = of("chemistry/vials");
        TagKey<Item> REAGENTS = of("chemistry/reagents");
        TagKey<Item> CHEMISTRY_TOOLS = of("chemistry/tools");
        /** The convention tag {@code c:tools/shear}: Fabric API and NeoForge both fill it with the vanilla shears. */
        TagKey<Item> SHEAR_TOOLS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "tools/shear"));

        static TagKey<Item> of(String name) {
            return TagKey.create(Registries.ITEM, OrangeSunshine.id(name));
        }
    }

    interface Entities {
        TagKey<EntityType<?>> MULTIPLE_ENTITY_HALLUCINATIONS = of("multiple_entity_hallucinations");
        TagKey<EntityType<?>> SINGLE_ENTITY_HALLUCINATIONS = of("single_entity_hallucinations");

        static TagKey<EntityType<?>> of(String name) {
            return TagKey.create(Registries.ENTITY_TYPE, OrangeSunshine.id(name));
        }
    }

    static void bootstrap() {}
}
