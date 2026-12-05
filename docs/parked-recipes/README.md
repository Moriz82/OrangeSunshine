# Parked recipes

dev-tools/migrate_data_1_21_11.py moved these recipes out of the data pack. They keep
their original (pre-1.21) JSON. Their recipe type has no registered serializer, they
name an item that is not registered, or they fail a 1.21 check (see the reason).

Plan 3 Task 8 restored the fridge, the compound extractor and the compound compressor.
It converted their 23 parked recipes (11 compound compressor, 10 compound extractor,
2 fridge) to the new format, under the feature spec 9.2 ids in
common/src/main/resources/data/orangesunshine/recipe/<machine>/, and deleted them here.
The legacy ids became lsd25 -> lsd_bottle, ald52 -> orangesunshine_bottle
(compound_compressor/orangesunshine_bottle), ergot -> ergorot_infected_wheat and
dried_cannabis_buds -> dried_weed_bud. Task 8 also added the three L12 fridge recipes
fridge/opium_bottle_1 to fridge/opium_bottle_3.

Plan 3 Task 10 restored four more and deleted them here: bottle (output 1, since the
bottle stacks to 1), peyote_seeds, and the two shroom drying recipes as
drying_table/dried_red_shrooms and drying_table/dried_brown_shrooms (type
orangesunshine:drying, no cooking time: the drying table uses the config time).

The files below remain.

| File (under <module>/src/main/resources/data) | Reason |
|---|---|
| orangesunshine/recipe/dried_tobacco_drying_table.json | type orangesunshine:drying_table_crafting has no registered serializer. Stays parked: feature spec 9.3 drops it as a duplicate of drying_table/tabacco_leaves. |
| orangesunshine/recipe/molotov_cocktail.json | result count 4 is larger than the max stack size of orangesunshine:molotov_cocktail (1). Stays parked: the remaster has no weapons (feature spec 9.3). |
