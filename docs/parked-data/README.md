# Parked data

dev-tools/migrate_data_1_21_11.py could not keep this data loadable on 1.21.11. Each
file here is the original (pre-1.21) JSON. Parked advancements were removed from the data
pack. A loot table was removed when it names an unregistered block or only drops an
unregistered item. Otherwise only the named entries were removed from the migrated loot
table or template pool. Plan 3 restores the missing triggers, blocks, items and
structure references.

| File (under <module>/src/main/resources/data) | Reason |
|---|---|
| orangesunshine/advancement/all_drugs.json | trigger orangesunshine:drug_effects_changed is not registered |
| orangesunshine/advancement/drink_basi.json | parent orangesunshine:wash_sugar_cane is parked |
| orangesunshine/advancement/drink_beer.json | parent orangesunshine:wash_beer is parked |
| orangesunshine/advancement/drink_brandy.json | parent orangesunshine:wash_grapes is parked |
| orangesunshine/advancement/drink_mature_beer.json | parent orangesunshine:drink_beer is parked |
| orangesunshine/advancement/drink_rum.json | parent orangesunshine:wash_sugar_cane is parked |
| orangesunshine/advancement/drink_wine.json | parent orangesunshine:wash_grapes is parked |
| orangesunshine/advancement/feed_a_villager.json | trigger orangesunshine:custom is not registered |
| orangesunshine/advancement/hangover.json | trigger orangesunshine:custom is not registered |
| orangesunshine/advancement/wash_beer.json | trigger orangesunshine:mashed_item is not registered |
| orangesunshine/advancement/wash_grapes.json | trigger orangesunshine:mashed_item is not registered |
| orangesunshine/advancement/wash_sugar_cane.json | trigger orangesunshine:mashed_item is not registered |
| orangesunshine/loot_table/blocks/ayahuasca.json | names an unregistered block (file removed) |
| orangesunshine/loot_table/blocks/brown_shrooms.json | only drops an unregistered item (file removed) |
| orangesunshine/loot_table/blocks/peyote_plant.json | names an unregistered block (file removed) |
| orangesunshine/loot_table/blocks/phosphorus_ore.json | only drops an unregistered item. Replaced by a new table that drops orangesunshine:phosphorus (ruling R29) |
| orangesunshine/loot_table/blocks/pyrolusite.json | only drops an unregistered item. Replaced by a new table that drops orangesunshine:manganese_dioxide (ruling R29) |
| orangesunshine/loot_table/blocks/red_shrooms.json | only drops an unregistered item (file removed) |
| orangesunshine/loot_table/blocks/salt_deposit.json | only drops an unregistered item. Replaced by a new table that drops orangesunshine:salt (ruling R29) |
| orangesunshine/loot_table/blocks/sulfur_ore.json | only drops an unregistered item. Replaced by a new table that drops orangesunshine:sulfur (ruling R29) |
| orangesunshine/loot_table/blocks/tobacco_plant.json | names an unregistered block (file removed) |
| orangesunshine/loot_table/blocks/weed.json | names an unregistered block (file removed) |
| orangesunshine/worldgen/template_pool/village/plains/houses.json | elements name missing structure templates: orangesunshine:village/plains/houses/lattice_wall_1 |
