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
Every open finding below still reproduces, except a finding that a later task fixed in the code
and that waits only on a live client check: its status says so, and the section "Plan 3 client
playtest" lists the shot or action that closes it. A section or finding marked fixed records what
a later task closed.

Severity scale (every section): high means a survival player cannot get or keep something,
medium means a feature works in part or looks wrong, low means a minor loss.

Owner plans: Plan 3 is content (items, recipes, machines, loot, sounds, lang, models listed in
art batches). Plan 4 is render (drug visuals, shaders, overlays, screen effects). Plan 5 is art
that needs new textures or models. Plan 6 is compat (Sodium, Iris, JEI, Jade, Create, other mods).
"Owner decision, then Plan N" means the fix depends on a design choice that the owner has not made yet.

Count of the 6 findings (RC-26 to RC-29, RC-31 and RC-33; RC-34 was fixed by Plan 3 Task 10, the village house templates by Plan 3 Task 13, RC-1, RC-30 and RC-32 by Plan 3 Task 15, RC-22 to RC-24 by Plan 3 Task 16, RC-8 closed as compat by design and RC-40 fixed by Plan 3 Task 17). RC-26 and RC-27 are fixed in the code and wait only on a NeoForge client check (section "Plan 3 client playtest"). A finding with an open
owner decision counts under the plan that acts on it. The count leaves out the rows of the
open table in section "Plan 3 client playtest": each is a live check of a fix or a review, not a
finding that reproduces.

| Owner plan | high | medium | low | Total | Findings |
|---|---|---|---|---|---|
| Plan 3 | 0 | 1 | 1 | 2 | RC-26, RC-27 |
| Plan 4 | 0 | 1 | 2 | 3 | RC-28, RC-29, RC-33 |
| Plan 5 | 0 | 0 | 0 | 0 | none yet |
| Plan 6 | 0 | 0 | 1 | 1 | RC-31 |
| Total | 0 | 2 | 4 | 6 | |

Owner decisions (2026-12-04): RC-25, a barrel always places facing sideways (Plan 3). Plan 3 Task 7
(2026-12-05) built it, so RC-25 left the list. RC-29 and
RC-33, the maximum-dose visuals are too strong: the world must stay visible (Plan 4). RC-1 is decided (2026-12-03): the bong and rig
fill when water is added, like a water bottle, and the water runs out after x uses (Plan 3). Plan 3 Task 5
(2026-12-05) built it, so the bong and rig left RC-1. Ruling P3-R26 (2026-12-05), RC-9: the cup that
`fluids/holder_with_cocaine` fills is a preparation vessel. The player pours it into an empty syringe
(`fluids/pour_drink`) and injects the syringe. Plan 3 Task 7 fix round 1 (2026-12-05) lets a syringe hold an
injectable fluid, so `cocaine/no_consumer` passes and RC-9 left the list (the syringes were fixed in Plan 3 Task 5).
Plan 3 Task 8 (2026-12-05) fixed the machine findings RC-10 to RC-12 and RC-14 to RC-18, so they left the list.
Ruling P3-R29 (2026-12-05), RC-10: the drying table follows feature spec 8. Drying takes the config
`dryingTableTickDuration` (16 minutes by default) and advances only while the table sees the sky. A recipe
`cookingTime` stays an optional data-pack override, and the shipped drying recipes set none.
It also restored the fridge, the compound extractor and the compound compressor with their 26 recipes, so RC-6 left the list.
For RC-16 and RC-17 the declared fluid stages now follow the machines and feature spec 5.1: a drink ferments
in the mash tub first, then distills and matures. A fully fermented drink turns into vinegar after
`ticksUntilAcetification` and keeps its fermentation.
Plan 3 Task 17 (2026-12-05) closed RC-8 as compat by design (section "Registry coverage GameTests")
and found and fixed RC-40: with every drug at heavy, the client reset sleep deprivation and the
server kept it (`allDrugsHeavyWithCommonMods`: "sleep_deprivation: server dose 1.0000 active
1.0000, client dose 0.0000 active 0.9050"). FS 4.8 keeps the existing rule that caffeine or
cocaine above 0.1 resets sleep deprivation, but only the client drives the old caffeine and
cocaine drugs from the substances (ruling P3-R14). Commit `b67251d3` makes `SleepDeprivationDrug`
read `LegacyDrugBridge.drive` on both sides, and the GameTest
`stimulant_clears_sleep_deprivation_on_server` keeps it. The same task closed three routed review
minors: juniper boats are in the vanilla boat tags and dispensers place them (`b79cd14a`), the
drink container sprites read the fluid (`d581f69f`), and the NeoForge client stops at once when it
finds no primary monitor (`db22351f`, section "Plan 3 client playtest").
Plan 3 Task 16 (2026-12-05) fixed RC-22 to RC-24, so they left the list. `/drug` passes only strings, numbers and components as message arguments, a bad argument throws a translated error (the command fails), and every message key it sends is in `en_us.json`. `CommandTests` has no known gaps on either loader now.
Plan 3 Task 15 (2026-12-05) fixed RC-1, RC-30 and RC-32, so they left the list. It also fixed RC-26 and RC-27 in the code. They stay open until the NeoForge client confirms them.
RC-1: the item definitions of the last 10 items select their state models. The five drink
containers test the mod property `orangesunshine:has_fluid`, which reads the fluid of the stack
(Plan 3 Task 17, commit `d581f69f`, Task 15 review minor M-2; Task 15 tested `minecraft:custom_data`, which any
unrelated custom data also set; GameTest `filled_sprites_key_on_fluid_contents`), the
two lattice crop items select `minecraft:block_state` `age`, `obsidian_dust` tests
`minecraft:using_item`, and the paper bag reads custom model data that `PaperBagItem.setContents`
sets (1 filled, 2 overflowing). No model keeps an `overrides` list (`ItemModelDefinitionTest`), and
the 10 `<id>/overrides` keys left `KNOWN_GAPS`. RC-26: coffea age N shows `coffea_stageN`; San
Pedro (own models), the cutout layer of peyote, San Pedro and cut poppy were already in place. RC-27:
the mixing table draws in the translucent layer, and red grapes, tomato, wheat, wheat hop, corn,
potato and sugar cane have their own fluid tints. The Fabric client shots of Task 15 confirm both.
The NeoForge client run of Task 15 stopped with "Failed to locate a primary monitor" (display
asleep), so the Plan 3 client playtest confirms them on NeoForge. RC-30: `sounds.json` has `drug.salvia`, `drug.kratom`, `drug.ketamine` and
`drug.two_cb` (the Task 15 Fabric client log has no `Missing sound for event` line). RC-32: the 15
item tags have `tag.item.*` names (the Fabric client log has no `Untranslated Item Tags` warning).
`ArtBatchModelTest` and `AssetKeysTest` keep these fixes.
Plan 3 Task 13 (2026-12-05) fixed RC-2 to RC-5 and RC-19 to RC-21, so they left the list. The seven
blocks of RC-2 have loot tables (feature spec 15.9), a planted coffea gives its cherry back (RC-3),
`mortar_pestle` and `psych_ore` are in `minecraft:mineable/pickaxe` (RC-4), the agave and nightshade
crops harvest with the convention tag `c:tools/shear` (RC-5), a grown coca drops leaves (RC-19), a
grown hop drops seeds (RC-20) and bone meal ages morning glory (RC-21). The San Pedro loot table
has no duplicate pools (feature spec 15.2), so its `Unreachable entry` warning is gone. Its drops
follow ruling P3-R41, which replaces the 15.2 rule "san_pedro on every break": shears drop only the
cutting, the planted segment (on sand) gives back its one `san_pedro_seeds`, every other segment
drops `san_pedro`, and a grown segment also drops seeds. So a planted seed never comes back as
`san_pedro`, which crafts into 4 seeds. The same task closed RC-7:
the `cut_poppy` block drops its item, and world generation places the ayahuasca vine (its loot
table drops `ayahuasca_block`), `psych_ore` and `mushroom_cubensis` (feature spec section 11).
It also closed RC-39: the new `orangesunshine:chests/pharmacy` table drops `oxycodone`, `perc_30`,
`valium`, `xanax` and `steroids`, and both loaders inject it into the vanilla village temple,
dungeon and mineshaft chests, together with the mod chest tables (feature spec 15.8).
Plan 3 Task 13b (2026-12-05) closed RC-38, which this count never held: `juniper_boat` and
`juniper_chest_boat` are boat items that place the new `orangesunshine:juniper_boat` and
`orangesunshine:juniper_chest_boat` entities (ruling P3-R33), so `every_item_has_use` has no
known gap left.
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
`orangesunshine` namespace on both loaders. Until Plan 3 Task 17 each finding of this section was
on the exact `KNOWN_GAPS` list in that class, so the tests passed while the gap existed. A test
fails when a new problem appears, or when a listed gap passes (then remove its entry). The list is
empty now. The only row below (RC-8) is on `COMPAT_TAG_RECIPES`. Every known gap that still fails is listed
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
| RC-8 | `every_recipe_craftable` | The mash table recipe's ingredient is a `#c:` tag with no items, so the recipe can never be placed or made. | fluids/mash_table_with_banana, fluids/mash_table_with_corn, fluids/mash_table_with_pineapple, fluids/mash_table_with_rice | Plan 3 | medium | closed as compat by design (Plan 3 Task 17, 2026-12-05, commit `c57b36b8`): the four recipes are FS 9.2 rows whose only ingredient is the convention tag `c:bananas`, `c:corn`, `c:pineapples` or `c:rice`, which another mod fills. `RegistryCoverageTests.COMPAT_TAG_RECIPES` lists them: `every_recipe_craftable` excuses a listed recipe only while its tag is empty and every ingredient is that tag, and fails when a listed recipe is missing or stops using its tag. `every_item_obtainable` excuses the four fluids only while the tag is empty. The owner can overrule this (for example, add mod items to the tags); then remove the entries. Task 6 run: Fabric 4, NeoForge 4 known-gap lines; Task 17 run: 0. |

Plan 3 Task 17 (2026-12-05) emptied `KNOWN_GAPS` and made `every_item_obtainable` a fixed point.
An item, block or fluid counts as obtainable only when one of its sources has every input
obtainable: a recipe needs its ingredients, its machine and its input fluids (a distilled fluid
also needs the distillery and a flask), a block loot table its block placed, a trade only the
items it costs (not the job site block or the trader), and a filled container a fluid that is
obtainable itself. An entity or other non-block loot table needs nothing. Fluids start from their
real sources (mash tub, fill recipes, machines, vanilla water and lava). The test also simulates
a closing reality rift (with `riftSaltDropChance` 1), so `rift_salt` left the list below. That
source needs a `rift_jar`: a spawned rift (size up to 1) turns critical and closes only after a
rift jar release grows it above size 3 (`RiftJarBlockEntity`, `addToRift`; fix round 1 of Task 17,
which showed that `rift_salt`, `void_paste` and `fentanyl_powder` fall out when `rift_jar` has no
source). Limits: the seed holds every non-mod item, creative-only vanilla items included, and
only the `distillation` attribute is modelled, not fermentation or maturation
(`RegistryCoverageTests` javadoc).

Intended exceptions are not gaps. `RegistryCoverageTests.SOURCES_OUTSIDE_SIMULATION` lists the
five items whose only source the test does not simulate, each with its reason: vomit and
bag_o_vomit (`Stomach`), fruiting_juniper_leaves (random tick of juniper leaves), and the two
lattice crop states that feature spec section 6 marks creative only. The list is exact: a listed
item that a simulated source gives fails the test. `CODE_ROLLED_LOOT_TABLES` lists the two
`blocks/*_lattice_farming` loot tables that no block owns: `BurdenedLatticeBlock.useItemOn` rolls
them when shears cut a grown lattice, and the block use simulation counts their items that way.
Every other unowned `blocks/*` table fails `every_item_obtainable` as `loot <table>/orphan`.
The belladonna and jimsonweed extracts are drinkable: the `ChemicalExtractFluid` constructor calls
`settings.drinkable()`, and their cases raise atropine on both loaders.

Known problems that these server tests cannot detect:

- RC-41 (Plan 3, low, both loaders): the two key mappings (`key.orangesunshine.debug` and
  `key.orangesunshine.drug_debug`) and their category (`key.category.orangesunshine.orangesunshine`)
  had no `en_us.json` entry, so the Controls screen showed the raw keys on Fabric and NeoForge. The
  key mappings are registered on the client only, so the server tests did not see them. Fixed (Plan
  3 final fix wave, 2026-12-06, commit `ef66a368`): the three keys are in `en_us.json`, the JUnit
  test `KeyMappingLangTest` fails on a key mapping or category of either loader without a lang key,
  and the Fabric client check `key_mappings_translate` and the shot `controls_key_binds` confirm it.
- Unreachable loot entries: the placement test checks that drops are a subset of the table, not
  that every entry can drop. Plan 3 Task 13 rewrote the San Pedro table (15.2) and added the
  GameTest `san_pedro_loot_has_no_duplicate_pools`. Its fix round 1 removed the same warning from
  the `ayahuasca` and `peyote_plant` tables, and `all_loot_tables_load` now fails on any vanilla
  loot validation problem in a mod table.
- First sources in a closed loop: fixed. Before Plan 3 Task 17 the obtainability test did not
  chain sources, so it missed that `rye` came only from `rye_crop` and `rye_seed` only from `rye`,
  and that the `ayahuasca` brew needed `ayahuasca_block`, which came only from the vine. Plan 3
  Task 13 added the first sources (short and tall grass drop `rye_seed`, ruling P3-R32, and world
  generation places the vine), and the Task 17 fixed point now fails on any such loop.

## Item dose GameTests (Plan 3 Task 5)

`moriz.orangesunshine.test.ItemDoseTests` uses every item source of the substance files
(`data/orangesunshine/substance/*.json`) on a mock server player and checks the units of its
tier. A device source (`via`) uses the device filled with water and the item in the off hand.
`SOURCE_GAPS` in that class is the exact known-gap list, like `RegistryCoverageTests.KNOWN_GAPS`.

No finding is open. Plan 3 Task 11 (2026-12-05) made `crystal_meth` a dose item, so RC-37
(`crystal_meth/no_dose` and `crystal_meth/refused`) left both lists. The same task closed
RC-35 (`perc_30` is now the output of the pill press recipes) and RC-36 (`glassmelt_base`
is now a mixing recipe output). Plan 3 Tasks 13 and 14 added their villager trades and loot.
Since the Plan 3 final fix wave (2026-12-06) a source whose item, device or fluid is not
registered fails the test, and `every_substance_source_item_is_registered` checks the 26 fluid
ids of the 56 fluid sources.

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
loaders. The command gaps differed by loader because of RC-22: Fabric had 70 new known gaps and
NeoForge 187 (137 and 254 with the registry gaps, after Task 3 fix round 1, 2026-12-03). Plan 3
Task 16 (2026-12-05) fixed RC-22 to RC-24, so `CommandTests` has no known gaps on either loader.

| Id | Class, test | Finding | Problem keys | Owner plan | Severity | Status (Task 6 run, 2026-12-04) |
|---|---|---|---|---|---|---|
| RC-22 | `CommandTests`, `drug_set_add_lock_unlock` and `drug_commands_reject_bad_input` (NeoForge only) | `DrugCommand` passes the drug `Identifier` as a translatable component argument for `lock`, `unlock` and every unknown-drug message. NeoForge checks the arguments and throws `IllegalArgumentException` ("TranslatableContents' arguments must be either a Component, Number, Boolean, or a String. Was given orangesunshine:lsd for commands.drug.success.lock.self"). The command fails with "An unexpected error occurred". On Fabric the same message shows `orangesunshine:lsd`. | NeoForge: `<sender>/<drug>/lock/threw` and `/unlock/threw` for every drug type and both senders, `<sender>/unknown_drug/{set,add,lock,get}/threw`. A command gets the `/threw` key only when it throws with this exception text (`CommandTests.RC_22_EXCEPTION`). Any other exception is `<case>/threw_other`, which is never a known gap. | Plan 3 | high | fixed (Plan 3 Task 16, 2026-12-05): every `/drug` message argument is a string, number or component. The NeoForge `threw` keys left `KNOWN_GAPS`, and `drug_set_add_lock_unlock` and `drug_commands_reject_bad_input` pass on NeoForge with no known gaps. Task 6 run: Fabric 0, NeoForge 128 lines. |
| RC-23 | `CommandTests`, `drug_commands_reject_bad_input` (Fabric; on NeoForge RC-22 hides it) | `/drug` with an unknown drug sends its "not a valid drug type" message through `sendSuccess` and returns normally, so the result is a success (for example for `execute store success`). The `.other` message puts the target's name where the drug name belongs: "test-mock-player is not a valid drug type". | `<sender>/unknown_drug/{set,add,lock,get}/result` | Plan 3 | low | fixed (Plan 3 Task 16, 2026-12-05): an unknown drug throws `commands.drug.fail.unknown` with the drug id, so the command fails on both loaders. Task 6 run: Fabric 8, NeoForge 0 lines. |
| RC-24 | `CommandTests`, `drug_set_add_lock_unlock` and `drug_commands_reject_bad_input` | `/drug` sends message keys that `en_us.json` does not have. `DrugCommand.sendFeedback` derives `commands.drug.<key>.changed`, but the file has `lock.all.changed` and `unlock.changed` only, so `lock.changed` and `unlock.all.changed` are missing. `lockDrugs` uses the key `none` for an unknown drug, so `fail.none.self` and `fail.none.other` are missing. On NeoForge only `unlock.all.changed` shows: RC-22 throws before the other keys. | `lang/commands.drug.lock.changed`, `lang/commands.drug.unlock.all.changed`, `lang/commands.drug.fail.none.self`, `lang/commands.drug.fail.none.other` | Plan 3 | low | fixed (Plan 3 Task 16, 2026-12-05): `en_us.json` has `lock.changed` and `unlock.all.changed`, and the `fail.none` keys are gone (an unknown drug now throws). Task 6 run: Fabric 4, NeoForge 1 lines. |

Intended exceptions and test choices:

- `CropTests.NOT_BONEMEALABLE` lists `san_pedro_plant`: it extends `CactusBlock`, and bone meal does not grow a vanilla cactus either.
- A fluid process takes 30 to 100 minutes of game time, and slurry hardening takes 36000 ticks. The fluid cases set `timeProcessed` to 20 ticks before the end of each step. The tick that completes the step runs unchanged, so the real duration is not tested.
- Slurry needs `SlurryFluid.FLUID_PER_DIRT` (4000) of fluid before it processes, so every fluid case fills 4 buckets.
- The distillery case faces east with a flask on its east side, which the distillery needs for output.
- Each fluid case uses, for each fluid, the first declared stage that the fluid accepts. A fluid that refuses all its declared stages is the `/stages` problem.
- The first block of each fluid machine (the acacia barrel, the distillery, the mash tub) runs every fluid. Each other barrel runs the best ranked stage only.
- Each check has its own key suffix, so a known gap of one check does not hide a new problem of another. A run that throws is `<case>/threw`, and a machine that disappears is `<case>/gone`.
- The hopper test has two checks. `/hopper/delivery` needs the outputs in the bottom hopper and an empty top hopper. `/hopper/count` needs the hoppers, the machine and the dropped items around them to hold as many items as the outputs if the recipe ran, and as many as the inputs if it did not. Neither check has known gaps, so every machine block must deliver and conserve items. A hopper run of the mash tub also waits for the stew: the empty bucket comes out before the stew is done. A fluid case skips ahead only after every input is in the machine: a tank that has processed refuses fluid with other attributes, and in real time all buckets are in long before a step ends.
- The save test runs each case once without interruption first and records the slots, tanks, mash tub contents, the distillery's flask and the dropped items. A case without output in that run is `/reference`. The second run saves and loads mid-process and must end with exactly that record (`/final`), so a load that restores consumed inputs or doubles the output fails. A save whose progress equals that of a freshly placed machine is `/save`.
- The mash tub save test saves at tick 15, before the stew finishes. `MashTubBlockEntity.solidContents` and `PlacedDrinksBlock.Data` each have their own save and load check, and both pass.
- `/hallucinate` and `/vomit` pass on both loaders: each hallucination type sends one `MsgHallucinate`, and vomit sends a `MsgDrugProperties` with nausea.

Known problems that these tests cannot detect:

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
| RC-26 | `SingleplayerPlaytest`, `block_<id>`, `be_peyote` | Art batch 2 model changes are confirmed in game, as listed in `art/batches/batch-2.md`. Item 1: San Pedro shows the peyote models (`block_san_pedro_plant_age15` equals `block_peyote_age3`). Item 3: coffea at age 7 shows `coffea_stage3`, with no cherries. Item 5: peyote, San Pedro and cut poppy draw their transparent pixels opaque (pale green or grey panels behind the plant). The automated checks found no missing model or texture, and a review of a sample of the shots found no mismatch outside the list. | `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-shots/default/fabric-client-sp/block_san_pedro_plant_age15.png`, `block_peyote_age3.png`, `be_peyote.png`, `block_coffea_age7.png`, `block_cut_poppy_age3.png` | Plan 3 | medium | reproduces: opened `task-6-shots/fabric-client-sp/block_san_pedro_plant_age15.png` (opaque pink and grey panels, peyote model), `block_coffea_age7.png` (no cherries) and `block_cut_poppy_age3.png` (opaque panels). `fabric-client-sp` passed 192 of 192. Plan 3 Task 15 (2026-12-05) fixed it in the code. The Fabric client shots of Task 15 confirm it (`fabric-client-sp` 204 of 204). Fixed in the code, waits on a NeoForge client check: the Task 17 NeoForge client run passed (`neoforge-client` 116 of 116), but that suite takes no block shots, so it cannot show the San Pedro, coffea or cutout models (section "Plan 3 client playtest"). |
| RC-27 | `SingleplayerPlaytest`, `block_<id>`, `fluid_<id>` | Art batch 3 model changes are confirmed in game, as listed in `art/batches/batch-3.md`. Item 1: the iron drying table shows the wooden `drying_table_side` on its front. Item 2: the mixing table beaker looks opaque grey at the shot distance. Item 6: `red_grapes` and most other mod fluids show the orange 0xfeaa08 tint in the world. The automated checks found no missing model or texture, and a review of a sample of the shots found no mismatch outside the list. | `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-shots/default/fabric-client-sp/block_iron_drying_table.png`, `be_mixing_table.png`, `fluid_red_grapes.png` | Plan 3 | low | reproduces: opened `task-6-shots/fabric-client-sp/block_iron_drying_table.png` (wooden front), `be_mixing_table.png` (opaque grey beaker) and `fluid_red_grapes.png` (orange). `fabric-client-sp` passed 192 of 192. Plan 3 Task 1 (2026-12-04) removed the iron drying table, so item 1 no longer applies. Plan 3 Task 15 (2026-12-05) fixed it in the code. The Fabric client shots of Task 15 confirm it (`fabric-client-sp` 204 of 204). Task 17 NeoForge client run (`neoforge-client` 116 of 116): item 6 confirmed, `fluid_red_grapes.png` is dark red and the shot centres of `corn`, `potato`, `sugar_cane`, `tomato`, `wheat` and `wheat_hop` have 7 different colours, none orange. Item 2 waits on a NeoForge client check: the suite takes no `be_mixing_table` shot (section "Plan 3 client playtest"). |
| RC-28 | `SingleplayerPlaytest`, `drug_<id>_heavy` | At the peak of a heavy dose, 11 drugs leave the screen unchanged. Their mean luminance is 0.586 to 0.589 at both tiers (Task 6 run: 0.589 on Fabric, with peyote 0.592 and tobacco 0.587, and 0.557 on NeoForge), while every other drug moves it by 0.03 or more at the heavy tier: codeine, kratom, mda, mdma, mescaline, morphine, opium, pma and zero are plain `SimpleDrug`s with no effect, and peyote and tobacco show no change either. Feature spec ruling R24 gives mescaline the strongest visuals at the heavy tier. | `task-6-shots/fabric-client-sp/drug_mescaline_heavy.png`, `drug_peyote_heavy.png`, `drug_mdma_heavy.png`, `task-6-shots/neoforge-client/drug_mdma_heavy.png` | Plan 4 (feature spec 23) | medium | reproduces on both loaders (mean luminance in the finding text). Checked `task-6-shots/fabric-client-sp/drug_mescaline_light.png` and `drug_mescaline_heavy.png` (identical to the eye), `drug_peyote_heavy.png`, and `task-6-shots/neoforge-client/drug_mdma_heavy.png` (plain world). |
| RC-29 | `SingleplayerPlaytest`, `drug_dmt_heavy` | A heavy DMT dose turns the whole screen white at its peak (mean luminance 0.96 on Fabric, a pale pink-white 0.92 on NeoForge). Only the hotbar and the crosshair show. The check passes because it looks only for black frames. | `task-6-shots/fabric-client-sp/drug_dmt_heavy.png`, `task-6-shots/neoforge-client/drug_dmt_heavy.png` | Plan 4 (owner decision 2026-12-04: too strong, the world must stay visible) | low | reproduces on both loaders: opened `task-6-shots/fabric-client-sp/drug_dmt_heavy.png` (white) and `task-6-shots/neoforge-client/drug_dmt_heavy.png` (pale pink-white). |
| RC-31 | Client log, `-PcommonMods=true` only | JEI counts duplicates in all three mod creative tabs. The tabs list variants of one item that differ only in their components: rift jars at five fill levels, the harmonium in 16 colours, every drink container with every fluid and the molotov cocktail with every fluid. The mod registers no JEI subtype interpreter, so JEI treats the variants of an item as one ingredient and shows one entry. Without JEI there is no duplicate: the component-aware server GameTest `creative_tabs_build_without_duplicates` passes on Fabric. | `.superpowers/sdd/2026-12-03-plan-1b-e2e-playtests/task-4-logs/full-common-mods-1.log` (each line 3 times): `23 duplicate items were found in 'Orange Sunshine' creative tab's: displayItems`, `579 duplicate items were found in 'Orange Sunshine - Drinks' creative tab's: displayItems`, `96 duplicate items were found in 'Orange Sunshine - Weapons' creative tab's: displayItems` | Plan 6 (JEI compatibility) | low | reproduces with JEI: `task-6-logs/fabric-client-common.log` has the 3 lines 4 times (12 lines) and `neoforge-client-common.log` once (3 lines). `fabric-client.log` and `neoforge-client.log` have none. Plan 3 Task 1 (2026-12-04) removed the molotov cocktail and the Weapons tab, so two mod tabs remain. |

Intended exceptions and test choices:

- The fluid `orangesunshine:empty` (`SimpleFluid.EMPTY_KEY`) stands for an empty tank and has no block by design, so the fluid shots leave it out.
- Every drug dose starts from the same horizon view, because some drugs turn the camera (alcohol sways it).
- The art check combines the baked models (missing model, missing-texture sprites), the fluid render handlers, the client log and a pixel count of the magenta and black missing-texture pattern. psych_ore uses the palette magenta and does not trip it.

Other WARN and ERROR lines in the final client logs are already findings or are not about the
mod: the San Pedro loot warning (`Unreachable entry`, RC-7 and feature spec 15.2, gone since Plan
3 Task 13), the four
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

## Plan 3 client playtest

Plan 3 Task 17 (2026-12-05) ran the client suites on the final Plan 3 code. Fabric:
`fabric-client-sp` 228 of 228, `fabric-client-ds` 3 of 3, and with `-PcommonMods=true`
`fabric-client-sp-common-mods` 228 of 228, `fabric-client-ds-common-mods` 3 of 3 and
`fabric-client-compat-common-mods` 2 of 2. NeoForge: `neoforge-client` 116 of 116 (run under
`caffeinate -u`). Logs: `.superpowers/sdd/2026-12-03-plan-3-content-1.21.11/task-17-*client*.log`.

Confirmed in this run:

- The Dr. Fleur villager renders on NeoForge (`neoforge/build/playtest/neoforge-client/villager_dr_fleur.png`):
  sunflower head with the eye in the seed disc, white lab coat, thumbs-up hand and blue
  clipboard, next to a vanilla farmer. The owner approved the Dr. Fleur look on 2026-12-05.
- The fixed zombie Dr. Fleur overlay (Plan 3 Task 14 fix round): `zombie_villager_professions.png`
  on Fabric and NeoForge shows a white coat front with the blue tie, grey trousers and black
  shoes. The zombie ShmokeStackz wears the green leaf robe.
- RC-27 item 6 on NeoForge (see the RC-27 row).
- The NeoForge watchdog for "Failed to find a primary monitor" (commit `db22351f`): with the
  line added to `neoforge/run/logs/latest.log` during a `:neoforge:runClient` start, the build
  logged the cause, stopped the client JVM about 1 second later and failed with exit value 137
  (`task-17-watchdog-check2.log`). The display was awake in this run, so the real dialog did
  not occur. A row below keeps the check against the real dialog open.

Still waiting on a live client check (each fixed or built in the code):

| Item | Why it is open | Shot or action that closes it |
|---|---|---|
| RC-26 on NeoForge | `ClientTestDriver` takes no block shots. | NeoForge shots or a look in `./gradlew :neoforge:runClient` at a San Pedro plant at age 15, peyote at age 3 and its block entity, coffea at age 7 (cherries) and cut poppy at age 3 (no opaque panels), like the Fabric `block_*` and `be_peyote` shots. |
| RC-27 item 2 on NeoForge | No NeoForge `be_mixing_table` shot. | A NeoForge look at a placed mixing table: the beaker is translucent, not opaque grey. |
| Juniper boats (RC-38, Plan 3 Task 13b) | No client suite takes a boat shot. The server checks the entities, the tags and the dispenser, and both clients log `ENTITY_RENDERER_CHECK_OK` with a renderer for both boat types. | On each loader, place `juniper_boat` and `juniper_chest_boat` on water: the juniper texture, the chest, the paddles and riding. |
| NeoForge watchdog against the real FML dialog (commit `db22351f`) | Proven only with a planted log line. It is not yet shown that FML writes its "Failed to find a primary monitor" line into `neoforge/run/logs/latest.log` before the dialog blocks. | With the display asleep (no `caffeinate -u`), start `./gradlew --no-watch-fs :neoforge:runClient`: expect the line ":neoforge:runClient: the client found no primary monitor ..." and a non-zero exit (137) within 90 s, not a hanging dialog. |
| NeoForge common-mods client suite | `neoforge-client-common-mods` last ran in the Task 6 run (89 of 89), before every Plan 3 change. Plan 3 Task 17 ran only `neoforge-client`. Iris on NeoForge needs the validation-layer workaround. | Under `caffeinate -u`, run `./gradlew --no-watch-fs :neoforge:runClientPlaytest -PcommonMods=true`: the suite passes with no crash and no black frame. |
| Owner review of the Plan 3 placeholder contact sheets (Plan 3 exit criterion 5) | The Plan 3 final fix wave (2026-12-06) made the sheets. The owner has not reviewed them. | The owner reviews `art/contact-sheets/plan-3-placeholders-1.png`, `plan-3-placeholders-2.png` and `plan-3-placeholders-3.png` (94 item and block textures that Plan 3 added or copied as placeholders, each tile labelled with its id and its source). |
| Drink container sprites (Task 15 M-2, commit `d581f69f`) | The server test checks the item definitions and the fluid read, not the drawn sprite. | On each loader, hold an empty and a filled `wooden_mug`, `bottle`, `glass_chalice`, `shot_glass` and `stone_cup`: only the filled one shows the filled sprite, also when the empty one has other custom data. |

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
- RC-27 item 6 (fixed by Plan 3 Task 15): `red_grapes`, `corn`, `potato`, `sugar_cane`, `tomato`, `wheat` and `wheat_hop`
  show the same orange colour in the world, also with Sodium (mean colour of the shot centre).
- RC-30 (fixed by Plan 3 Task 15): `Missing sound for event` for `drug.ketamine`, `drug.salvia`, `drug.kratom` and `drug.two_cb`.
- RC-31: JEI on NeoForge logs the same duplicate counts (23, 579 and 96) for the three mod tabs.
- RC-7 and RC-8: the San Pedro loot warning (fixed by Plan 3 Task 13) and the four `mash_table_with_*` recipe warnings.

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

## Village house templates (product finding, Plan 1b Task 2 review, fixed)

All 6 village house templates (`data/orangesunshine/structure/village/*/houses/*.nbt`) name their
mod blocks with `psychedelicraft:*` ids, for example `psychedelicraft:drying_table`,
`psychedelicraft:coffea` and `psychedelicraft:wine_grape_lattice`. No block is registered under
that namespace and no code remaps it. Vanilla `NbtUtils.readBlockState` turns an unknown block id
into air, so these blocks are missing when a house loads. The village template pool that would
place the houses is parked (`docs/parked-data`).

- Owner plan: Plan 3.
- Severity: medium (the houses lose their mod blocks once the pool is restored).
- Status (Task 6 run, 2026-12-04): reproduces. All 6 templates have `psychedelicraft:` ids (6, 21, 22, 19, 8 and 11 lines) and no `orangesunshine:` id.
- Fixed (Plan 3 Task 13, 2026-12-05, ruling P3-R38): `dev-tools/rename_template_palettes.py`
  rewrote the ids to the canonical `orangesunshine:` ids (palette names by the block aliases of
  feature spec section 14, other strings by the item aliases). The plains pool names
  `plains_lattice_wall_1` again and left `docs/parked-data`. The GameTests
  `village_templates_name_registered_blocks` and `vanilla_village_pools_have_mod_houses` check
  the palettes and the vanilla village pools. The finding left the count.
- Reproduction: decompress a template with gzip and search for `psychedelicraft:`. Every one of
  `desert_hot_house_1`, `desert_hot_house_2`, `plains_hot_house_1`, `plains_hot_house_2`,
  `plains_lattice_wall_1` and `plains_vineyard` has such ids, and none has an `orangesunshine:` id.
