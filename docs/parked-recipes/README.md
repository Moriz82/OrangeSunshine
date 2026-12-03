# Parked recipes

dev-tools/migrate_data_1_21_11.py moved these recipes out of the data pack. They keep
their original (pre-1.21) JSON. Their recipe type has no registered serializer, they
name an item that is not registered, or they fail a 1.21 check (see the reason).
Plan 3 restores the machines (compound compressor, compound extractor, drying table,
fridge) and the missing items, then converts and restores these files.

| File (under <module>/src/main/resources/data) | Reason |
|---|---|
| orangesunshine/recipe/ald52_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/ammonia_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/bark_solution_4_fridge.json | type orangesunshine:fridge_crafting has no registered serializer |
| orangesunshine/recipe/bottle.json | result count 8 is larger than the max stack size of orangesunshine:bottle (1) |
| orangesunshine/recipe/codeine_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/diethylamine_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/dmt_fridge.json | type orangesunshine:fridge_crafting has no registered serializer |
| orangesunshine/recipe/dried_tobacco_drying_table.json | type orangesunshine:drying_table_crafting has no registered serializer |
| orangesunshine/recipe/dry_brown_mushroom_drying_table.json | type orangesunshine:drying_table_crafting has no registered serializer |
| orangesunshine/recipe/dry_red_mushroom_drying_table.json | type orangesunshine:drying_table_crafting has no registered serializer |
| orangesunshine/recipe/ergopeptine_crystals_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/ergopeptines.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
| orangesunshine/recipe/ergot_alkaloids.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
| orangesunshine/recipe/ergotamine_compound_extractor.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
| orangesunshine/recipe/furosemide_compound_extractor.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
| orangesunshine/recipe/hot_coffee.json | smelting_receptical without an item ingredient |
| orangesunshine/recipe/ketamine_powder_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/lsd_bottle_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/mda_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/mdma_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/mescaline_compound_extractor.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
| orangesunshine/recipe/mescaline_compound_extractor2.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
| orangesunshine/recipe/molotov_cocktail.json | result count 4 is larger than the max stack size of orangesunshine:molotov_cocktail (1) |
| orangesunshine/recipe/naloxone_compound_extractor.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
| orangesunshine/recipe/nicotine_compound_extractor.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
| orangesunshine/recipe/peyote_seeds.json | names an unregistered item |
| orangesunshine/recipe/pma_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/salvia_extract_compound_extractor.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
| orangesunshine/recipe/two_cb_compound_compressor.json | type orangesunshine:compound_compressor_crafting has no registered serializer |
| orangesunshine/recipe/weed_extract_compound_extractor.json | type orangesunshine:compound_extractor_crafting has no registered serializer |
