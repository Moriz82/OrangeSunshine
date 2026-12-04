# Playtest findings

## Common-mods dev profile (`-PcommonMods=true`)

- No common mod was dropped. Every mod in the planned set has a 1.21.11 build on its loader.
- EMI has no 1.21.11 build on any loader. It is not in the set. REI stays off by default.
- Mod Menu has no NeoForge build, so the NeoForge set has no Mod Menu.
- JEI, mezzconfig and AppleSkin use Modrinth version ids in `gradle.properties`. Their
  `version_number` is the same on both loaders, and Gradle resolved the NeoForge jar for the Fabric run.
- Iris 1.10.8 on NeoForge crashes the dev client (`ClassCastException`, `ValidationGpuDevice` to
  `GlDevice`). The NeoForge dev run wraps the GPU device in a validation layer. A flag run sets
  `enableB3DValidationLayer = false` in `neoforge/run/config/neoforge-client.toml` and restores the file after the run.
- `:neoforge:runGameTestServer` wrote no JUnit XML before Plan 1b Task 2. The run now passes
  vanilla's `--report` option, which writes `neoforge/build/gametest/junit.xml`.
  `dev-tools/playtest/report.py` reads it as the `server-neoforge` suite.

## Registry coverage GameTests (Plan 1b Task 2)

`moriz.orangesunshine.test.RegistryCoverageTests` checks every item, block and recipe of the
`orangesunshine` namespace on both loaders. Each finding below is on the exact `KNOWN_GAPS` list
in that class, so the tests pass while the gap exists. A test fails when a new problem appears,
or when a listed gap passes (then remove its entry). Every known gap that still fails is listed
in `<loader>/build/playtest/server/results.json` (suite `server-<loader>-known-gaps`) and under
"Known gaps" in `build/playtest/REPORT.md`.

Reproduce any finding with the same commands:

1. Run `./gradlew :fabric:runGametest` or `./gradlew :neoforge:runGameTestServer`.
2. Remove the finding's entries from `RegistryCoverageTests.KNOWN_GAPS`.
3. Run the same command again. The test named in the finding fails and names each item.

Severity: high means a survival player cannot get or keep something, medium means a feature
works in part or looks wrong, low means a minor loss. Results were the same on Fabric and NeoForge
(67 known gaps on each loader after fix round 1, 2026-12-03). Problem keys name the check, for
example `coffea/no_drops`, so a known gap does not hide a new problem of another check.

| Id | Test | Finding | Items | Owner | Severity |
|---|---|---|---|---|---|
| RC-1 | `every_item_has_model_texture_and_name` | Since 1.21.4 the game ignores the `overrides` list of an item model. These models name override models that their item definition (`assets/orangesunshine/items/<id>.json`) never selects, so the filled, growth and in-use sprites never show. The filled bong and rig sprites wait for an owner decision. | bong, bottle, glass_chalice, molotov_cocktail, morning_glory_lattice, obsidian_dust, paper_bag, peyote_joint, rig, shot_glass, stone_cup, wine_grape_lattice, wooden_mug | Plan 3 (owner decision for bong and rig) | medium |
| RC-2 | `every_block_place_break_drops` | The block has no loot table, so it drops nothing when broken (feature spec 15.9). | agave_plant, ayahuasca_block, belladonna, coke_cake, cut_poppy, jimsonweed, juniper_wall_hanging_sign, tomatoes | Plan 3 | medium |
| RC-3 | `every_block_place_break_drops` | A coffea planted from coffea cherries (age 0) drops nothing when broken. Its loot table drops cherries only at age 1 to 7, so the player loses the planted cherry. 256 breaks gave nothing. | coffea | Plan 3 | low |
| RC-4 | `every_block_place_break_drops` | The block needs the correct tool for drops, but no vanilla `mineable/*` tag names it. It drops nothing in survival with any tool. | mortar_pestle, psych_ore | Plan 3 | high |
| RC-5 | `every_item_obtainable` | `AgavePlantBlock` and `NightshadeBlock` harvest only with an item in tag `c:shears`. Neither loader nor the mod defines that tag (the convention tag is `c:tools/shear`), so shears do nothing: the simulated shears use on every age popped no leaf on both loaders. The crops also have no loot table (RC-2). | agave_leaf, belladonna_leaf, jimsonweed_leaf, tomato_leaf | Plan 3 | high |
| RC-6 | `every_item_obtainable` | The compound compressor, compound extractor and fridge are not restored yet, so the items that feature spec section 6 obtains from them have no source. | compressor: ammonia, codeine, diethylamine, ergopeptine_crystals, ketamine_powder, lsd25, mda, mdma, pma, two_cb. Extractor: ergopeptines, ergot_alkaloids, ergotamine, furosemide, mescaline, naloxone, nic, salvia_extract, weed_extract. Fridge: bark_solution_4, dmt, opium_bottle_1, opium_bottle_2, opium_bottle_3 | Plan 3 | high |
| RC-7 | `every_item_obtainable` | Other sources that feature spec section 6 names do not exist yet: shears on a vanilla poppy and a glass bottle on a mature cut poppy (no code), shears on a mature San Pedro (feature spec 15.2: the loot table also never drops the plant), the ayahuasca vine drop (parked loot table), psych ore world generation (section 11, 15.15), the juniper hanging sign recipe, and the drying table recipes for dried shrooms (15.10). | cut_poppy, opium_bottle_0, san_pedro_plant, ayahuasca_block, psych_ore, juniper_hanging_sign, dried_brown_shrooms, dried_red_shrooms | Plan 3 | high |
| RC-8 | `every_recipe_craftable` | The mash table recipe's ingredient is a `#c:` tag with no items, so the recipe can never be placed or made. | fluids/mash_table_with_banana, fluids/mash_table_with_corn, fluids/mash_table_with_pineapple, fluids/mash_table_with_rice | Plan 3 | medium |
| RC-9 | `every_consumable_applies_its_substance` | The crafted `cocaine_syringe` and `morphine_syringe` are empty injecting containers. The only drug fluids they can hold are drinkable ones, which injection refuses, so they apply no drug (feature spec 15.14). The only fill recipe that puts the injectable `cocaine` fluid into a syringe (`fluids/holder_with_cocaine`) is shadowed by `cocaine_syringe` (15.1), so no survival container consumes the cocaine fluid. The caffeine, bath salts and morning glory extract fill recipes work: their cases raise the drug on both loaders. | cocaine_syringe, morphine_syringe, fluid cocaine | Plan 3 | high |

Intended exceptions are not gaps. `RegistryCoverageTests.SOURCES_OUTSIDE_SIMULATION` lists the
items whose only source the test does not simulate, each with its reason: vomit and bag_o_vomit
(`Stomach`), fruiting_juniper_leaves (random tick of juniper leaves), and the two lattice crop
states that feature spec section 6 marks creative only. `CODE_ROLLED_LOOT_TABLES` lists the two
`blocks/*_lattice_farming` loot tables that no block owns: `BurdenedLatticeBlock.useItemOn` rolls
them when shears cut a grown lattice, and the block use simulation counts their items that way.
Every other unowned `blocks/*` table fails `every_item_obtainable` as `loot <table>/orphan`.
The belladonna and jimsonweed extracts are drinkable: the `ChemicalExtractFluid` constructor calls
`settings.drinkable()`, and their cases raise atropine on both loaders.

Known problems that these server tests cannot detect:

- The Fabric keybind lang entries are missing. The keybinds are registered on the client only,
  so the server item test does not see them. The client playtests (Plan 1b Task 4 or 5) own this.
- `san_pedro_plant`'s unreachable loot pools (15.2) show only as RC-7: the placement test checks
  that drops are a subset of the table, not that every entry can drop.

## Village house templates (product finding, Plan 1b Task 2 review)

All 6 village house templates (`data/orangesunshine/structure/village/*/houses/*.nbt`) name their
mod blocks with `psychedelicraft:*` ids, for example `psychedelicraft:drying_table`,
`psychedelicraft:coffea` and `psychedelicraft:wine_grape_lattice`. No block is registered under
that namespace and no code remaps it. Vanilla `NbtUtils.readBlockState` turns an unknown block id
into air, so these blocks are missing when a house loads. The village template pool that would
place the houses is parked (`docs/parked-data`).

- Owner: Plan 3.
- Severity: medium (the houses lose their mod blocks once the pool is restored).
- Reproduction: decompress a template with gzip and search for `psychedelicraft:`. Every one of
  `desert_hot_house_1`, `desert_hot_house_2`, `plains_hot_house_1`, `plains_hot_house_2`,
  `plains_lattice_wall_1` and `plains_vineyard` has such ids, and none has an `orangesunshine:` id.
