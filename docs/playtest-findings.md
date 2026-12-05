# Playtest findings

This file is the hand-off list for Plans 3 to 6. Every finding has an owner plan, a severity, a
reproduction (suite, test or check, and a log or screenshot path) and a status from the Task 6
full run on 2026-12-04. In this file `task-6-logs/` and `task-6-shots/` mean the git-ignored
folders `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-6-logs/` and `task-6-shots/`.
Both folders come from one run of the nine playtest suites. Every suite passed (0 failed):
`server-fabric` 54, `server-neoforge` 55, `fabric-client-sp` 192, `fabric-client-ds` 3,
`fabric-client-sp-common-mods` 192, `fabric-client-ds-common-mods` 3,
`fabric-client-compat-common-mods` 2, `neoforge-client` 89 and `neoforge-client-common-mods` 89.
The two server suites also skip 137 (Fabric) and 254 (NeoForge) known-gap lines by design.
Every finding below still reproduces, except RC-25, which the playtest avoids by design.

Severity scale (every section): high means a survival player cannot get or keep something,
medium means a feature works in part or looks wrong, low means a minor loss.

Owner plans: Plan 3 is content (items, recipes, machines, loot, sounds, lang, models listed in
art batches). Plan 4 is render (drug visuals, shaders, overlays, screen effects). Plan 5 is art
that needs new textures or models. Plan 6 is compat (Sodium, Iris, JEI, Jade, Create, other mods).
"Owner decision, then Plan N" means the fix depends on a design choice that the owner has not made yet.

Count of the 35 findings (RC-1 to RC-34 and the village house templates). A finding with an open
owner decision counts under the plan that acts on it.

| Owner plan | high | medium | low | Total | Findings |
|---|---|---|---|---|---|
| Plan 3 | 6 | 15 | 10 | 31 | RC-1 to RC-27, RC-30, RC-32, RC-34, village house templates |
| Plan 4 | 0 | 1 | 2 | 3 | RC-28, RC-29, RC-33 |
| Plan 5 | 0 | 0 | 0 | 0 | none yet |
| Plan 6 | 0 | 0 | 1 | 1 | RC-31 |
| Total | 6 | 16 | 13 | 35 | |

Owner decisions (2026-12-04): RC-25, a barrel always places facing sideways (Plan 3). RC-29 and
RC-33, the maximum-dose visuals are too strong: the world must stay visible (Plan 4). RC-1 is decided (2026-12-03): the bong and rig
fill when water is added, like a water bottle, and the water runs out after x uses (Plan 3). Plan 3 Task 5
(2026-12-05) built it, so the bong and rig left RC-1.
Not counted: the Iris 1.10.8 crash on the NeoForge dev client (section below), which is a Plan 6
fact about the dev profile and has no RC id.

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

Results were the same on Fabric and NeoForge
(67 known gaps on each loader after fix round 1, 2026-12-03). Problem keys name the check, for
example `coffea/no_drops`, so a known gap does not hide a new problem of another check.

| Id | Test | Finding | Items | Owner plan | Severity | Status (Task 6 run, 2026-12-04) |
|---|---|---|---|---|---|---|
| RC-1 | `every_item_has_model_texture_and_name` | Since 1.21.4 the game ignores the `overrides` list of an item model. These models name override models that their item definition (`assets/orangesunshine/items/<id>.json`) never selects, so the filled, growth and in-use sprites never show. Owner decision 2026-12-03 for the bong and rig: they show the filled sprite when water is added, like a water bottle, and the water runs out after x uses. Plan 3 builds this. | bong, bottle, glass_chalice, morning_glory_lattice, obsidian_dust, paper_bag, peyote_joint, rig, shot_glass, stone_cup, wine_grape_lattice, wooden_mug | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-1]` in `task-6-logs/REPORT.md`, Fabric 13, NeoForge 13. Plan 3 Task 1 (2026-12-04) removed the `molotov_cocktail` item and its key, so 12 remain. Plan 3 Task 5 (2026-12-05) fixed bong and rig: their item definitions select the filled or empty sprite by the `orangesunshine:water_charges` component, so 10 remain. |
| RC-2 | `every_block_place_break_drops` | The block has no loot table, so it drops nothing when broken (feature spec 15.9). | agave_plant, ayahuasca, belladonna, coke_cake, cut_poppy, jimsonweed, juniper_wall_hanging_sign, tomatoes | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-2]` in `task-6-logs/REPORT.md`, Fabric 14, NeoForge 14. Plan 3 Task 1 (2026-12-04) renamed the block `ayahuasca_block` to `ayahuasca` (keys `ayahuasca/no_drops` and `ayahuasca/loot`). |
| RC-3 | `every_block_place_break_drops` | A coffea planted from coffea cherries (age 0) drops nothing when broken. Its loot table drops cherries only at age 1 to 7, so the player loses the planted cherry. 256 breaks gave nothing. | coffea | Plan 3 | low | reproduces: known-gap lines tagged `[RC-3]` in `task-6-logs/REPORT.md`, Fabric 1, NeoForge 1. |
| RC-4 | `every_block_place_break_drops` | The block needs the correct tool for drops, but no vanilla `mineable/*` tag names it. It drops nothing in survival with any tool. | mortar_pestle, psych_ore | Plan 3 | high | reproduces: known-gap lines tagged `[RC-4]` in `task-6-logs/REPORT.md`, Fabric 2, NeoForge 2. |
| RC-5 | `every_item_obtainable` | `AgavePlantBlock` and `NightshadeBlock` harvest only with an item in tag `c:shears`. Neither loader nor the mod defines that tag (the convention tag is `c:tools/shear`), so shears do nothing: the simulated shears use on every age popped no leaf on both loaders. The crops also have no loot table (RC-2). | agave_leaf, belladonna_leaf, jimsonweed_leaf, tomato_leaf | Plan 3 | high | reproduces: known-gap lines tagged `[RC-5]` in `task-6-logs/REPORT.md`, Fabric 4, NeoForge 4. |
| RC-6 | `every_item_obtainable` | The compound compressor, compound extractor and fridge are not restored yet, so the items that feature spec section 6 obtains from them have no source. | compressor: ammonia, codeine, diethylamine, ergopeptine_crystals, ketamine_powder, lsd_bottle, mda, mdma, pma, two_cb. Extractor: ergopeptines, ergot_alkaloids, ergotamine, furosemide, mescaline, naloxone, nic, salvia_extract, weed_extract. Fridge: bark_solution_4, dmt, opium_bottle_1, opium_bottle_2, opium_bottle_3 | Plan 3 | high | reproduces: known-gap lines tagged `[RC-6]` in `task-6-logs/REPORT.md`, Fabric 24, NeoForge 24. Plan 3 Task 1 (2026-12-04) renamed the item `lsd25` to `lsd_bottle`. |
| RC-7 | `every_item_obtainable` | Other sources that feature spec section 6 names do not exist yet: shears on a vanilla poppy and a glass bottle on a mature cut poppy (no code), shears on a mature San Pedro (feature spec 15.2: the loot table also never drops the plant), the ayahuasca vine drop (parked loot table), psych ore world generation (section 11, 15.15), the juniper hanging sign recipe, and the drying table recipes for dried shrooms (15.10). | cut_poppy, opium_bottle_0, san_pedro_plant, ayahuasca_block, psych_ore, juniper_hanging_sign, dried_brown_shrooms, dried_red_shrooms | Plan 3 | high | reproduces: known-gap lines tagged `[RC-7]` in `task-6-logs/REPORT.md`, Fabric 9, NeoForge 9. |
| RC-8 | `every_recipe_craftable` | The mash table recipe's ingredient is a `#c:` tag with no items, so the recipe can never be placed or made. | fluids/mash_table_with_banana, fluids/mash_table_with_corn, fluids/mash_table_with_pineapple, fluids/mash_table_with_rice | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-8]` in `task-6-logs/REPORT.md`, Fabric 4, NeoForge 4. |
| RC-9 | `every_consumable_applies_its_substance` | The crafted `cocaine_syringe` and `morphine_syringe` are empty injecting containers. The only drug fluids they can hold are drinkable ones, which injection refuses, so they apply no drug (feature spec 15.14). The only fill recipe that puts the injectable `cocaine` fluid into a syringe (`fluids/holder_with_cocaine`) is shadowed by `cocaine_syringe` (15.1), so no survival container consumes the cocaine fluid. The caffeine, bath salts and morning glory extract fill recipes work: their cases raise the drug on both loaders. | cocaine_syringe, morphine_syringe, fluid cocaine | Plan 3 | high | reproduces: known-gap lines tagged `[RC-9]` in `task-6-logs/REPORT.md`, Fabric 3, NeoForge 3. Plan 3 Task 5 (2026-12-05) fixed the syringes: each injects its own intravenous dose from the substance files and leaves an empty syringe. `cocaine/no_consumer` remains (1 gap). |
| RC-35 | `every_item_obtainable` | Plan 3 Task 6 registers `perc_30` early, because its counterfeit-pill rules (feature spec 4.7) need the item. Its survival sources come later: the compound compressor presses (`compound_compressor/perc_30`, `compound_compressor/perc_30_laced`) in Plan 3 Task 11, the Dr. Fleur and dealer trades in Plan 3 Task 14, and pharmacy loot in Plan 3 Task 13. | perc_30 | Plan 3 Tasks 11, 13, 14 | low | listed 2026-12-05 by Plan 3 Task 6. |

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

## Item dose GameTests (Plan 3 Task 5)

`moriz.orangesunshine.test.ItemDoseTests` uses every item source of the substance files
(`data/orangesunshine/substance/*.json`) on a mock server player and checks the units of its
tier. A device source (`via`) uses the device filled with water and the item in the off hand.
`SOURCE_GAPS` in that class is the exact known-gap list, like `RegistryCoverageTests.KNOWN_GAPS`.

| Id | Test | Finding | Items | Owner plan | Severity | Status (Task 5 run, 2026-12-05) |
|---|---|---|---|---|---|---|
| RC-34 | `every_feature_spec_dose_item_doses` | The substance files give `peyote` an oral dose, but `peyote` is a block item that only places the peyote plant, so eating it is not possible (feature spec judgment call 7). | peyote | Plan 3 Task 10 (makes it edible) | medium | reproduces: known gap `peyote/no_dose` on Fabric and NeoForge. |

## Machine, crop and command GameTests (Plan 1b Task 3)

`moriz.orangesunshine.test.MachineTests`, `CropTests` and `CommandTests` run every machine,
crop and mod command on both loaders. They use the same exact `KNOWN_GAPS` mechanism as the
registry coverage tests (`KnownGaps`): a test fails for a problem that its list does not name,
and for a listed gap that passes. Known gaps that still fail are in
`<loader>/build/playtest/server/results.json` and under "Known gaps" in `build/playtest/REPORT.md`.

Reproduce any finding with the same commands:

1. Run `./gradlew :fabric:runGametest` or `./gradlew :neoforge:runGameTestServer`.
2. Remove the finding's entries from `KNOWN_GAPS` in the class that the table names.
3. Run the same command again. The test fails and prints each problem key with what it found.

Severity uses the scale at the top of this file. The machine and crop gaps are the same on both
loaders. The command gaps differ by loader because of RC-22: Fabric has 70 new known gaps and
NeoForge has 187 (137 and 254 with the registry gaps, after Task 3 fix round 1, 2026-12-03).

| Id | Class, test | Finding | Problem keys | Owner plan | Severity | Status (Task 6 run, 2026-12-04) |
|---|---|---|---|---|---|---|
| RC-10 | `MachineTests`, `every_machine_processes_one_recipe` | The drying table ignores the recipe's `cookingTime`. Progress rises by 0.05 each tick, so every recipe is done after 20 ticks. `drying_table/brown_shrooms` (formerly `drying_table/brown_magic_mushrooms`) declares 100 ticks. | `drying/drying_table/time` | Plan 3 | low | reproduces: known-gap lines tagged `[RC-10]` in `task-6-logs/REPORT.md`, Fabric 2, NeoForge 2. Plan 3 Task 1 (2026-12-04) merged the iron drying table into the drying table (feature spec judgment call 3) and removed `drying/iron_drying_table/time`, so 1 remains. |
| RC-11 | `MachineTests`, `machine_hopper_round_trip_conserves_items` | `DryingTableBlockEntity.getSlotsForFace` gives the output slot (0) for `UP` and the input slots for every other face. So a hopper above puts the inputs into the output slot, where the table never dries them, and the hopper below sees only the empty input slots. After 312 ticks the table held 9 brown mushrooms and no magic mushrooms. No item is lost (`/hopper/count` passes). | `drying/drying_table/hopper/delivery` | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-11]` in `task-6-logs/REPORT.md`, Fabric 2, NeoForge 2. Plan 3 Task 1 (2026-12-04) removed the iron drying table and `drying/iron_drying_table/hopper/delivery`, so 1 remains. |
| RC-12 | `MachineTests`, `machine_hopper_round_trip_conserves_items` | The mortar and pestle and the mixing table are plain containers for a hopper. The hopper below pulls the input before the machine processes it (ergot and ergot powder came out unchanged). No item is lost (`/hopper/count` passes). | `mortar_pestle_recipe/mortar_pestle/hopper/delivery`, `mixing/mixing_table/hopper/delivery` | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-12]` in `task-6-logs/REPORT.md`, Fabric 2, NeoForge 2. |
| RC-13 | `MachineTests`, `every_machine_processes_one_recipe` | The mixing table has 1 input slot and matches only the first ingredient. `defat_ergot` declares ergot powder and eth_hcl, and the table makes it from ergot powder alone. | `mixing/mixing_table/inputs` | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-13]` in `task-6-logs/REPORT.md`, Fabric 1, NeoForge 1. |
| RC-14 | `MachineTests`, `machine_hopper_round_trip_conserves_items` | The mash tub's hopper inventory accepts fluid containers only. A hopper above delivers the water bucket but keeps every agave leaf. No item is lost (`/hopper/count` passes). | `mashing/mash_tub/hopper/delivery` | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-14]` in `task-6-logs/REPORT.md`, Fabric 1, NeoForge 1. |
| RC-15 | `MachineTests`, `machine_save_load_mid_process` | The mash tub does not save its stew. After a save and load at tick 15 of the stew, the tub made no agave in 345 ticks. The tub saves the count of the 7 supplied agave leaves, but only a new ingredient calls `checkIngredients`, which starts a stew. The saved solid contents survive (checked separately). | `mashing/mash_tub/resume` | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-15]` in `task-6-logs/REPORT.md`, Fabric 1, NeoForge 1. |
| RC-16 | `MachineTests`, `every_machine_processes_one_recipe` | The DISTILL and MATURE stages that the alcohol fluids declare (`getProcessStages`, the stages a recipe viewer shows) start below fermentation 2. `AlcoholicFluid.getProcessingTime` refuses both processes below `FERMENTATION_STEPS` (2), so the distillery and the barrel refuse every declared stage. Morning glory extract distills correctly. The test cannot tell whether the stages or the check are wrong. The same MATURE stages from full fermentation pass (`/fermented` cases, see the test choices). | `distill/distillery/<fluid>/stages` (15 fluids), `mature/acacia_barrel/<fluid>/stages` (13 fluids) | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-16]` in `task-6-logs/REPORT.md`, Fabric 28, NeoForge 28. |
| RC-17 | `MachineTests`, `every_machine_processes_one_recipe` | The declared FERMENT acetification stage of 9 alcohol fluids ends at fermentation 0 with vinegar. The mash tub makes vinegar but keeps fermentation 2. The stage also declares `ticksPerFermentation` for each step, but from full fermentation the mash tub needs `ticksUntilAcetification` (36000 ticks, not 48000) for 8 of them. | `ferment/mash_tub/<fluid>/output` for apple, corn, honey, juniper, pineapple, red_grapes, rice, sugar_cane, wheat_hop; `ferment/mash_tub/<fluid>/duration` for the same fluids except wheat_hop | Plan 3 | low | reproduces: known-gap lines tagged `[RC-17]` in `task-6-logs/REPORT.md`, Fabric 9, NeoForge 9. Plan 3 Task 7 (2026-12-05) added the step duration check (`/duration`), which found the 8 duration keys on both loaders. |
| RC-18 | `MachineTests`, `every_machine_processes_one_recipe` | Slurry never hardens into dirt. `SlurryFluid.process` returns `new ItemStack(Items.DIRT, tank.getStack().getCount() / FLUID_PER_DIRT)`. `tank.getStack()` is one filled container item, so the count is 1 / 4000 = 0. The slurry stays and the timer starts again. `BarrelBlockEntity` also does not override `onProcessCompleted`, so a barrel would discard the dirt. | `ferment/mash_tub/slurry/output`, `mature/acacia_barrel/slurry/output` | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-18]` in `task-6-logs/REPORT.md`, Fabric 2, NeoForge 2. |
| RC-2 | `CropTests`, `every_crop_grows_and_drops` | Same as RC-2 above: the crop has no loot table. | `agave_plant/loot`, `ayahuasca/loot`, `belladonna/loot`, `cut_poppy/loot`, `jimsonweed/loot`, `tomatoes/loot` | Plan 3 | medium | reproduces: counted in the [RC-2] line of the same RC id above. |
| RC-7 | `CropTests`, `every_crop_grows_and_drops` | Same as RC-7 above: the San Pedro loot table drops the plant at age 1 to 3 only, but a grown San Pedro is age 15. 64 breaks gave only seeds. | `san_pedro_plant/produce` | Plan 3 | high | reproduces: counted in the [RC-7] line of the same RC id above. |
| RC-19 | `CropTests`, `every_crop_grows_and_drops` | The coca loot table drops coca leaves at age 1 to 3 only, but a grown coca is age 12. 64 breaks of each grown state gave 52 seeds and no leaves. | `coca/produce` | Plan 3 | medium | reproduces: known-gap lines tagged `[RC-19]` in `task-6-logs/REPORT.md`, Fabric 1, NeoForge 1. |
| RC-20 | `CropTests`, `every_crop_grows_and_drops` | A grown hop drops cones only. Its loot table is an `alternatives` entry: cones at age 11 to 15, else seeds. A vanilla crop drops seeds at its maximum age as well. | `hop/seed` | Plan 3 | low | reproduces: known-gap lines tagged `[RC-20]` in `task-6-logs/REPORT.md`, Fabric 1, NeoForge 1. |
| RC-21 | `CropTests`, `bonemeal_advances_every_crop` | Bone meal does not grow morning glory. `VineStemBlock` extends `FlowerBlock` and is not a `BonemealableBlock`. | `morning_glory/bonemeal` | Plan 3 | low | reproduces: known-gap lines tagged `[RC-21]` in `task-6-logs/REPORT.md`, Fabric 1, NeoForge 1. |
| RC-22 | `CommandTests`, `drug_set_add_lock_unlock` and `drug_commands_reject_bad_input` (NeoForge only) | `DrugCommand` passes the drug `Identifier` as a translatable component argument for `lock`, `unlock` and every unknown-drug message. NeoForge checks the arguments and throws `IllegalArgumentException` ("TranslatableContents' arguments must be either a Component, Number, Boolean, or a String. Was given orangesunshine:lsd for commands.drug.success.lock.self"). The command fails with "An unexpected error occurred". On Fabric the same message shows `orangesunshine:lsd`. | NeoForge: `<sender>/<drug>/lock/threw` and `/unlock/threw` for every drug type and both senders, `<sender>/unknown_drug/{set,add,lock,get}/threw`. A command gets the `/threw` key only when it throws with this exception text (`CommandTests.RC_22_EXCEPTION`). Any other exception is `<case>/threw_other`, which is never a known gap. | Plan 3 | high | reproduces: known-gap lines tagged `[RC-22]` in `task-6-logs/REPORT.md`, Fabric 0, NeoForge 128. Reproduces on NeoForge only, as the finding says (Fabric has no `threw` line). |
| RC-23 | `CommandTests`, `drug_commands_reject_bad_input` (Fabric; on NeoForge RC-22 hides it) | `/drug` with an unknown drug sends its "not a valid drug type" message through `sendSuccess` and returns normally, so the result is a success (for example for `execute store success`). The `.other` message puts the target's name where the drug name belongs: "test-mock-player is not a valid drug type". | `<sender>/unknown_drug/{set,add,lock,get}/result` | Plan 3 | low | reproduces: known-gap lines tagged `[RC-23]` in `task-6-logs/REPORT.md`, Fabric 8, NeoForge 0. Reproduces on Fabric only: on NeoForge RC-22 throws first. |
| RC-24 | `CommandTests`, `drug_set_add_lock_unlock` and `drug_commands_reject_bad_input` | `/drug` sends message keys that `en_us.json` does not have. `DrugCommand.sendFeedback` derives `commands.drug.<key>.changed`, but the file has `lock.all.changed` and `unlock.changed` only, so `lock.changed` and `unlock.all.changed` are missing. `lockDrugs` uses the key `none` for an unknown drug, so `fail.none.self` and `fail.none.other` are missing. On NeoForge only `unlock.all.changed` shows: RC-22 throws before the other keys. | `lang/commands.drug.lock.changed`, `lang/commands.drug.unlock.all.changed`, `lang/commands.drug.fail.none.self`, `lang/commands.drug.fail.none.other` | Plan 3 | low | reproduces: known-gap lines tagged `[RC-24]` in `task-6-logs/REPORT.md`, Fabric 4, NeoForge 1. NeoForge shows 1 line because RC-22 throws first. |

Intended exceptions and test choices:

- `CropTests.NOT_BONEMEALABLE` lists `san_pedro_plant`: it extends `CactusBlock`, and bone meal does not grow a vanilla cactus either.
- A fluid process takes 30 to 100 minutes of game time, and slurry hardening takes 36000 ticks. The fluid cases set `timeProcessed` to 20 ticks before the end of each step. The tick that completes the step runs unchanged, so the real duration is not tested.
- Slurry needs `SlurryFluid.FLUID_PER_DIRT` (4000) of fluid before it processes, so every fluid case fills 4 buckets.
- The distillery case faces east with a flask on its east side, which the distillery needs for output.
- Each fluid case uses, for each fluid, the first declared stage that the fluid accepts. A fluid that refuses all its declared stages is the `/stages` problem.
- An alcohol fluid that refuses all its declared MATURE stages (RC-16) also runs them from full fermentation, key `<case>/fermented`. The acacia barrel matures all 13 such fluids, and each other barrel matures the best ranked one (agave). If the barrel refuses those stages too, the key is `/fermented/stages`. So every barrel has a case that must pass in all three machine tests, and slurry (RC-18) runs in the acacia barrel only.
- Each check has its own key suffix, so a known gap of one check does not hide a new problem of another. A run that throws is `<case>/threw`, and a machine that disappears is `<case>/gone`.
- The hopper test has two checks. `/hopper/delivery` needs the outputs in the bottom hopper and an empty top hopper. `/hopper/count` needs the hoppers, the machine and the dropped items around them to hold as many items as the outputs if the recipe ran, and as many as the inputs if it did not. Only `/hopper/delivery` has known gaps, so all 12 machine blocks must conserve items. A fluid case skips ahead only after every input is in the machine: a tank that has processed refuses fluid with other attributes, and in real time all buckets are in long before a step ends.
- The save test runs each case once without interruption first and records the slots, tanks, mash tub contents, the distillery's flask and the dropped items. A case without output in that run is `/reference`. The second run saves and loads mid-process and must end with exactly that record (`/final`), so a load that restores consumed inputs or doubles the output fails. A save whose progress equals that of a freshly placed machine is `/save`.
- The mash tub save test saves at tick 15, before the stew finishes. `MashTubBlockEntity.solidContents` and `PlacedDrinksBlock.Data` each have their own save and load check, and both pass.
- `/hallucinate` and `/vomit` pass on both loaders: each hallucination type sends one `MsgHallucinate`, and vomit sends a `MsgDrugProperties` with nausea.

Known problems that these tests cannot detect:

- An alcohol path from fermentation 2 through the distillery is not tested. The distillery runs the declared stages only (RC-16). The barrel runs them from full fermentation as well.
- The real process durations of the fluid machines (see the skip-ahead above).

## Fabric client playtests (Plan 1b Task 4)

`./gradlew :fabric:runClientGameTest` opens a real client window and runs the client GameTests
of the source set `fabric/src/gametest` (mod `orangesunshine-test`, never in the release jar).
`SingleplayerPlaytest` doses every drug at the light and the heavy tier, opens every machine screen
with a right-click, places every block entity with a renderer, every block with an item, every
crop at its first and last age and every mod fluid. `DedicatedServerPlaytest` checks that the
drug state syncs, survives a reconnect and follows the death and End rule (ruling P8). Each run
writes `fabric/build/playtest/fabric-client-sp/` and `fabric-client-ds/` (`-common-mods` with
`-PcommonMods=true`): `results.json` and one PNG per screenshot. The suites use the same
`KNOWN_GAPS` mechanism as the server GameTests. They have no known gaps.

Results on 2026-12-04: 192 passed in the singleplayer suite and 3 in the dedicated-server suite,
with and without `-PcommonMods=true`. No screenshot is all black (mean luminance above 0.05), no
block model or fluid uses the missing texture, and the client log has no missing-model or
missing-texture line for `orangesunshine`. The screenshots in the table are in the git-ignored
folder `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-shots/default/fabric-client-sp/` and are regenerated by every run under `fabric/build/playtest/`.

| Id | Test | Finding | Evidence | Owner plan | Severity | Status (Task 6 run, 2026-12-04) |
|---|---|---|---|---|---|---|
| RC-25 | `SingleplayerPlaytest`, `gui_<barrel>` | A barrel placed while the player looks down more than 45 degrees stands upright (`facing=down`). `BarrelBlock.onInteract` returns `FAIL` for a vertical facing, so a right-click opens no screen and the tap does not work. A player who places a barrel at their feet gets a barrel that only breaking and placing again can fix. The playtest now places each machine while looking at it from 2 blocks away (horizontal facing), so it does not fail. | `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-logs/full-default-5.log`: `gui_acacia_barrel: no screen 40 ticks after the right-click: ... acacia_barrel[facing=down,tapped=true]` | Plan 3 (owner decision 2026-12-04: a barrel always places facing sideways) | medium | not exercised: the playtest places each machine from the side by design. `BarrelBlock.onInteract` still returns `FAIL` for a vertical facing (`BarrelBlock.java:106`). Last seen in the Task 4 log under Evidence. |
| RC-26 | `SingleplayerPlaytest`, `block_<id>`, `be_peyote` | Art batch 2 model changes are confirmed in game, as listed in `art/batches/batch-2.md`. Item 1: San Pedro shows the peyote models (`block_san_pedro_plant_age15` equals `block_peyote_age3`). Item 3: coffea at age 7 shows `coffea_stage3`, with no cherries. Item 5: peyote, San Pedro and cut poppy draw their transparent pixels opaque (pale green or grey panels behind the plant). The automated checks found no missing model or texture, and a review of a sample of the shots found no mismatch outside the list. | `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-shots/default/fabric-client-sp/block_san_pedro_plant_age15.png`, `block_peyote_age3.png`, `be_peyote.png`, `block_coffea_age7.png`, `block_cut_poppy_age3.png` | Plan 3 | medium | reproduces: opened `task-6-shots/fabric-client-sp/block_san_pedro_plant_age15.png` (opaque pink and grey panels, peyote model), `block_coffea_age7.png` (no cherries) and `block_cut_poppy_age3.png` (opaque panels). `fabric-client-sp` passed 192 of 192. |
| RC-27 | `SingleplayerPlaytest`, `block_<id>`, `fluid_<id>` | Art batch 3 model changes are confirmed in game, as listed in `art/batches/batch-3.md`. Item 1: the iron drying table shows the wooden `drying_table_side` on its front. Item 2: the mixing table beaker looks opaque grey at the shot distance. Item 6: `red_grapes` and most other mod fluids show the orange 0xfeaa08 tint in the world. The automated checks found no missing model or texture, and a review of a sample of the shots found no mismatch outside the list. | `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-shots/default/fabric-client-sp/block_iron_drying_table.png`, `be_mixing_table.png`, `fluid_red_grapes.png` | Plan 3 | low | reproduces: opened `task-6-shots/fabric-client-sp/block_iron_drying_table.png` (wooden front), `be_mixing_table.png` (opaque grey beaker) and `fluid_red_grapes.png` (orange). `fabric-client-sp` passed 192 of 192. Plan 3 Task 1 (2026-12-04) removed the iron drying table, so item 1 no longer applies. |
| RC-28 | `SingleplayerPlaytest`, `drug_<id>_heavy` | At the peak of a heavy dose, 11 drugs leave the screen unchanged. Their mean luminance is 0.586 to 0.589 at both tiers (Task 6 run: 0.589 on Fabric, with peyote 0.592 and tobacco 0.587, and 0.557 on NeoForge), while every other drug moves it by 0.03 or more at the heavy tier: codeine, kratom, mda, mdma, mescaline, morphine, opium, pma and zero are plain `SimpleDrug`s with no effect, and peyote and tobacco show no change either. Feature spec ruling R24 gives mescaline the strongest visuals at the heavy tier. | `task-6-shots/fabric-client-sp/drug_mescaline_heavy.png`, `drug_peyote_heavy.png`, `drug_mdma_heavy.png`, `task-6-shots/neoforge-client/drug_mdma_heavy.png` | Plan 4 (feature spec 23) | medium | reproduces on both loaders (mean luminance in the finding text). Checked `task-6-shots/fabric-client-sp/drug_mescaline_light.png` and `drug_mescaline_heavy.png` (identical to the eye), `drug_peyote_heavy.png`, and `task-6-shots/neoforge-client/drug_mdma_heavy.png` (plain world). |
| RC-29 | `SingleplayerPlaytest`, `drug_dmt_heavy` | A heavy DMT dose turns the whole screen white at its peak (mean luminance 0.96 on Fabric, a pale pink-white 0.92 on NeoForge). Only the hotbar and the crosshair show. The check passes because it looks only for black frames. | `task-6-shots/fabric-client-sp/drug_dmt_heavy.png`, `task-6-shots/neoforge-client/drug_dmt_heavy.png` | Plan 4 (owner decision 2026-12-04: too strong, the world must stay visible) | low | reproduces on both loaders: opened `task-6-shots/fabric-client-sp/drug_dmt_heavy.png` (white) and `task-6-shots/neoforge-client/drug_dmt_heavy.png` (pale pink-white). |
| RC-30 | Client log, `SingleplayerPlaytest` drug doses | Four drug sound events have no entry in `assets/orangesunshine/sounds.json`, so these drugs play no sound. `PSSounds` registers `drug.salvia`, `drug.kratom`, `drug.ketamine` and `drug.two_cb` (`PSSounds.java` lines 47 to 50). | `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-logs/full-default-7.log` and `full-common-mods-1.log`: `Missing sound for event: orangesunshine:drug.ketamine`, `...drug.salvia`, `...drug.kratom`, `...drug.two_cb` | Plan 3 | low | reproduces: 4 `Missing sound for event` lines in each of `task-6-logs/fabric-client.log`, `fabric-client-common.log`, `neoforge-client.log` and `neoforge-client-common.log`. |
| RC-31 | Client log, `-PcommonMods=true` only | JEI counts duplicates in all three mod creative tabs. The tabs list variants of one item that differ only in their components: rift jars at five fill levels, the harmonium in 16 colours, every drink container with every fluid and the molotov cocktail with every fluid. The mod registers no JEI subtype interpreter, so JEI treats the variants of an item as one ingredient and shows one entry. Without JEI there is no duplicate: the component-aware server GameTest `creative_tabs_build_without_duplicates` passes on Fabric. | `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-logs/full-common-mods-1.log` (each line 3 times): `23 duplicate items were found in 'Orange Sunshine' creative tab's: displayItems`, `579 duplicate items were found in 'Orange Sunshine - Drinks' creative tab's: displayItems`, `96 duplicate items were found in 'Orange Sunshine - Weapons' creative tab's: displayItems` | Plan 6 (JEI compatibility) | low | reproduces with JEI: `task-6-logs/fabric-client-common.log` has the 3 lines 4 times (12 lines) and `neoforge-client-common.log` once (3 lines). `fabric-client.log` and `neoforge-client.log` have none. Plan 3 Task 1 (2026-12-04) removed the molotov cocktail and the Weapons tab, so two mod tabs remain. |
| RC-32 | Client log, both profiles | Fabric API warns `Dev warning - Untranslated Item Tags detected`. A static check finds 15 of the 41 item tags that the mod ships without a `tag.item.<namespace>.<path>` key in `en_us.json`: `c:bananas`, `c:corn`, `c:pineapples`, `c:rice`, `orangesunshine:chemistry` and its six sub-tags (`beakers`, `compounds`, `mixtures`, `reagents`, `tools`, `vials`), and `orangesunshine:drugs` with `drugs/cocaine`, `drugs/shrooms` and `drugs/weed`. Recipe viewers then show the raw tag id. The runtime list (`-Dfabric-tag-conventions-v2.missingTagTranslationWarning=VERBOSE`) was not produced. | `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-logs/full-default-7.log` and `full-common-mods-1.log`: `[Server thread/WARN] (TranslationConventionLogWarnings)` followed by `Dev warning - Untranslated Item Tags detected.` | Plan 3 | low | reproduces on Fabric: `task-6-logs/fabric-client.log` (2 warnings) and `fabric-client-common.log` (3). The NeoForge logs have none: the warning comes from Fabric API. |

Intended exceptions and test choices:

- The fluid `orangesunshine:empty` (`SimpleFluid.EMPTY_KEY`) stands for an empty tank and has no block by design, so the fluid shots leave it out.
- Every drug dose starts from the same horizon view, because some drugs turn the camera (alcohol sways it).
- The art check combines the baked models (missing model, missing-texture sprites), the fluid render handlers, the client log and a pixel count of the magenta and black missing-texture pattern. psych_ore uses the palette magenta and does not trip it.

Other WARN and ERROR lines in the final client logs are already findings or are not about the
mod: the San Pedro loot warning (`Unreachable entry`, RC-7 and feature spec 15.2), the four
`mash_table_with_*` recipes (RC-8), the offline dev account (`Failed to retrieve profile key pair`),
the run dir's `options.txt` (`Illegal option value 0 for Anisotropic Filtering`), and the
common-mods profile's own mods (Sodium shader link log, Iris refmaps, JEI's optional Amecs
mixin, AppleSkin's Mod Menu integration without Cloth Config).

### Client GameTest harness issue (not a product finding)

The client playtests run with `fabric.client.gametest.disableNetworkSynchronizer` set
(`fabric/build.gradle`). With the synchronizer on, the singleplayer suite crashed in 3 of 3 full
runs, each time right after a machine screen opened: the server thread waited 10 seconds and
threw `AssertionError: Network synchronizer in invalid state` after `Detected interfacing with
packets at a lower level` (`.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-logs/full-default.log`, `full-default-2.log`, `full-default-3.log`,
`crash-2026-12-04_00.22.42-server.txt`, `jstack-1.txt`).

Classification: a race in Fabric API (`fabric-client-gametest-api-v1` 4.3.5), not in the mod.
`NetworkSynchronizer.waitForPacketHandlers` checks "packets in flight and no handler queued"
outside its lock, then takes the lock and waits up to 10 seconds on a condition. The Netty thread
queues the handler, decrements the in-flight count and signals the condition. When that happens
between the check and the wait, the signal is lost. The server waits the full 10 seconds and then
marks the state invalid without checking the count again. The crash stack ends at line 138, the
`checkInvalid()` of that wait branch.

Evidence from fix round 1 (synchronizer on, 3 runs):

1. `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-logs/fix1-repro-1.log`: a repro test ran 25 vanilla barrel cycles and 25 mod acacia barrel cycles (place from the item, right-click, screenshot, Escape, clear the area), then every drug at both tiers, then 25 more cycles of each. No crash. This used the final test flow.
2. `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-logs/fix1-repro-2.log`: the final singleplayer and dedicated-server playtests passed in full (192 and 3).
3. `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-logs/fix1-repro-3.log`: the earlier test flow (no look at the spot before placing, one horizon view for all doses) crashed again, after the second machine screen opened (`gui_birch_barrel`). A tracer counted the packets at both pipeline ends and watched the serverbound in-flight count every 250 ms. It logs when the count stays above 0 for 1 second, and it logged nothing during the 10-second stall. The count was back at 0, which fits a lost signal, not a lost packet. A positive control for the watcher was not run.
4. The mod sends no serverbound packets, has no Netty code and no network mixins.

Limits: the vanilla barrel did not reproduce the crash, and neither did the mod barrel with the
final flow. The race depends on timing, so the test flow changes how often it hits, and passing
runs do not prove that it is gone. The playtests wait for conditions with timeouts, so they do not
need the synchronizer. Turn it back on when Fabric API fixes the race.

Open item (Task 6): the synchronizer is still off in `fabric/build.gradle:122`, and nothing in the build detects a Fabric API fix. On the next Fabric API update for 1.21.11 (above 4.3.5 of `fabric-client-gametest-api-v1`), read its change log for `NetworkSynchronizer`, remove the `disableNetworkSynchronizer` property and run `./gradlew :fabric:runClientGameTest` 3 times. Keep the property off if any run crashes with `Network synchronizer in invalid state`.

## Open test-harness items

Gaps in the playtest harness itself, not product findings, from the Plan 1b reviews (final review
of 2026-12-04, triage items in brackets). Each has an owner plan.

- Plan 4 [triage 10, M2]: clear the dose in `finally`. Fabric `SingleplayerPlaytest.doseAndShoot` sends `set 0` in `finally` but waits for the clear after the `try`, and NeoForge `ClientTestDriver.doseAndShoot` and Fabric `CommonModsPlaytest.allDrugsHeavy` skip the clear and `removeAllEffects` on an `AssertionError`, so a failed drug leaks into the next shot (ledger: "doseAndShoot/allDrugsHeavy skip clear+removeAllEffects on AssertionError (cascade false failures) and sync timeout drops collected problems").
- Plan 4 [triage 11]: share the camera constants and helpers between the loaders. `ClientTestDriver` duplicates `STAND`, `HORIZON`, `GROUND`, `PLACE_FLAGS`, `onlyPlayer`, `waitForPeak` and the profile check `commonModsProblems` (Fabric `PlaytestProfile`) from the Fabric playtests, and a camera drift breaks the RC-28 and RC-29 cross-loader comparisons.
- Plan 4 [triage 12]: give the magenta (missing texture) heuristic, the black-frame check and the client log scan a positive control (one missing texture, one black frame, one planted log line), and report the block entity types without a renderer and the non-machine blocks that the render checks skip silently.
- Plan 2 (rewrite) [T1a, deferred to Plan 2]: "JarVerifier rejectTestCode scans only .class slash-form (dotted names in resources slip)".
- Plan 2 (rewrite) [T1a, deferred to Plan 2 hardening]: "unhashed metadata redirects lack https check" (production smoke downloads in `dev-tools/prod-smoke`).
- Plan 6: add a NeoForge all-drugs-heavy check with Iris loaded. Only the Fabric `CommonModsPlaytest.allDrugsHeavyWithCommonMods` runs it, and Iris already needed a NeoForge-specific workaround (`enableB3DValidationLayer`, section "Common-mods dev profile").
- Decided (owner 2026-12-04): a release is one jar per target, only this mod, with no bundled dependencies. The build no longer produces a `-sources.jar`, so the test sources in it are no longer an issue.

## Common-mods and NeoForge client playtests (Plan 1b Task 5)

`CommonModsPlaytest` (Fabric client GameTest, suite `fabric-client-compat-common-mods`) runs
only with `-PcommonMods=true`. The singleplayer drug matrix of `SingleplayerPlaytest` already runs
with that profile (ruling P10), so this suite adds two checks. `allDrugsHeavyWithCommonMods` sets
every drug to the heavy tier at once and waits 200 ticks: the client must keep the world, match
the server, and the shot must not be black. `jeiRecipeScreen` opens JEI's recipe screen for
`orangesunshine:oak_barrel` as a player does it (hover the item in the inventory, press JEI's
show-recipe key) and takes a shot as evidence.

`./gradlew :neoforge:runClientPlaytest` starts a NeoForge dev client with the dev-only driver
`moriz.orangesunshine.neoforge.clienttest.ClientTestDriver` (never in the release jar, off unless
`-Dorangesunshine.clientTest` is set). The driver joins the flat creative world `os_playtest`
through quick play and creates it in `neoforge/run/saves` when it is missing. It doses every drug
at the light and the heavy tier through the integrated server's command dispatcher and takes a
shot at the client's peak. It places every mod fluid as a source block (ruling P11) and checks
the shot, the fluid on the client and the NeoForge fluid sprites. It then scans the client log for
missing art, writes `neoforge/build/playtest/neoforge-client/results.json` (`-common-mods` with
the profile) and stops the client. The task fails when a check fails.

Results on 2026-12-04, with and without `-PcommonMods=true`: 89 passed in the NeoForge suite (60
drug shots, 27 fluids, the profile check and the log check), 192 in the Fabric singleplayer suite,
3 in the Fabric dedicated-server suite and 2 in the compat suite. No shot is all black and no
fluid shot or NeoForge fluid sprite shows the missing texture.

The NeoForge client confirms these Fabric findings on NeoForge. They are not filed again:

- RC-28: at the heavy tier, codeine, kratom, mda, mdma, mescaline, morphine, opium, peyote, pma,
  tobacco and zero leave the screen unchanged (mean luminance within 0.02 of the light tier).
- RC-29: a heavy DMT dose turns the screen white (mean luminance 0.93).
- RC-27 item 6: `red_grapes`, `corn`, `potato`, `sugar_cane`, `tomato`, `wheat` and `wheat_hop`
  show the same orange colour in the world, also with Sodium (mean colour of the shot centre).
- RC-30: `Missing sound for event` for `drug.ketamine`, `drug.salvia`, `drug.kratom` and `drug.two_cb`.
- RC-31: JEI on NeoForge logs the same duplicate counts (23, 579 and 96) for the three mod tabs.
- RC-7 and RC-8: the San Pedro loot warning and the four `mash_table_with_*` recipe warnings.

| Id | Test | Finding | Evidence | Owner plan | Severity | Status (Task 6 run, 2026-12-04) |
|---|---|---|---|---|---|---|
| RC-33 | `CommonModsPlaytest`, `allDrugsHeavyWithCommonMods` | With every drug at the heavy tier, the screen shows no world after 200 ticks. Only the hotbar, the crosshair and Jade's tooltip are visible over a flat grey or white field. Two runs gave a mean luminance of 0.54 (grey with faint rings) and 0.78 (white with radial streaks). The client did not crash and kept 107 to 113 fps, with a server tick of 0.33 ms. The check passes because it looks only for crashes and black frames. | `task-6-shots/fabric-client-compat-common-mods/all_drugs_heavy.png` (Task 6 run), older: `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-5-shots/fabric-common-2/fabric-client-compat-common-mods/all_drugs_heavy.png` and `task-5-shots/fabric-common-1/...`, log `task-5-logs/fabric-common-2.log` | Plan 4 (owner decision 2026-12-04: too strong, the world must stay visible) | low | reproduces: opened `task-6-shots/fabric-client-compat-common-mods/all_drugs_heavy.png`. No world is visible, only the hotbar and Jade's "Grass Block" tooltip over a beige-grey field with radial streaks (mean luminance 0.78). `fabric-client-compat-common-mods` passed 2 of 2. |

Test choices:

- Power loses 5 % of its dose per tick (`PowerDrug`, decrease factor 0.95), and caffeine with
  cocaine above 0.1 sets sleep deprivation to 0 (`SleepDeprivationDrug.update`). Both doses fall
  to 0 within the 200 heavy ticks by design. `allDrugsHeavyWithCommonMods` therefore checks every
  dose right after the command and checks client-server agreement after the 200 ticks.
- A heavy ketamine dose gives vanilla darkness for 60 ticks, which outlasts the drug. The NeoForge
  driver and the compat suite remove the player's effects after each dose clears. Before this, the
  NeoForge `drug_kratom_light` shot showed the darkened sky after ketamine.
- The NeoForge driver hides the vanilla tutorial toast and sets peaceful through the server API,
  because `/difficulty` reports an unchanged difficulty as a failure in the chat. Its option
  changes are not saved to `neoforge/run/options.txt`.

## Village house templates (product finding, Plan 1b Task 2 review)

All 6 village house templates (`data/orangesunshine/structure/village/*/houses/*.nbt`) name their
mod blocks with `psychedelicraft:*` ids, for example `psychedelicraft:drying_table`,
`psychedelicraft:coffea` and `psychedelicraft:wine_grape_lattice`. No block is registered under
that namespace and no code remaps it. Vanilla `NbtUtils.readBlockState` turns an unknown block id
into air, so these blocks are missing when a house loads. The village template pool that would
place the houses is parked (`docs/parked-data`).

- Owner plan: Plan 3.
- Severity: medium (the houses lose their mod blocks once the pool is restored).
- Status (Task 6 run, 2026-12-04): reproduces. All 6 templates have `psychedelicraft:` ids (6, 21, 22, 19, 8 and 11 lines) and no `orangesunshine:` id.
- Reproduction: decompress a template with gzip and search for `psychedelicraft:`. Every one of
  `desert_hot_house_1`, `desert_hot_house_2`, `plains_hot_house_1`, `plains_hot_house_2`,
  `plains_lattice_wall_1` and `plains_vineyard` has such ids, and none has an `orangesunshine:` id.
