# Plan 1b: End-to-End Playtest Suites Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Automated playtests that exercise every Orange Sunshine item, block, recipe, machine, command and drug, in four settings: server GameTests on both loaders, a real client in singleplayer, a real client connected to a dedicated server, and a real client running with the mods most players use.

**Architecture:**
- Server-side coverage is data-driven. Tests iterate the `orangesunshine` namespace in each registry, so new content is covered automatically with no per-item test code.
- Client coverage uses the Fabric Client GameTest API (singleplayer and dedicated-server contexts, screenshots).
- NeoForge has no client test API. It gets an in-mod client test driver, enabled by a system property, that runs the same scripted scenarios and writes a JSON result file.
- A "common mods" Gradle profile adds the popular mods as runtime-only dependencies in the dev runs.

**Tech Stack:** Fabric GameTest and Client GameTest API (Fabric API `0.141.6+1.21.11` or newer), NeoForge GameTest (`RegisterGameTestsEvent`), JUnit 5, Python 3 (stdlib) for result aggregation.

**Spec:** `docs/superpowers/specs/2026-12-03-orangesunshine-remaster-design.md`, section 16 (Verification) and section 15 (Compatibility). API research: `.superpowers/research/client-e2e-testing.md`.

## Global Constraints

- All Plan 1 Global Constraints apply: the storage rule, never pushing, Mojang mappings, `common` free of loader APIs, and so on.
- Test code never ships in release jars. `verifyReleaseJar` must still pass, and `common` test helpers live in a test source set or behind a dev-only entrypoint.
- Tests are data-driven over the registries. Hard-coded item lists are allowed only for expected exceptions, and each exception carries a comment with its reason.
- The common-mods profile is enabled with `-PcommonMods=true`. Without the flag, the dev runs stay vanilla plus the loader API.
- Common-mods set (Modrinth Maven, versions pinned in `gradle.properties`, coordinates from the research file):
  - **Fabric:** Sodium, Iris (no shaderpack), Lithium, ModMenu, JEI, Jade and AppleSkin.
  - **NeoForge:** Sodium, Iris, Lithium, JEI, Jade and AppleSkin.
  - **Excluded:** EMI, because it has no 1.21.11 build. REI is optional and off by default, because it conflicts with JEI.
- Screenshots go to `build/playtest/<suite>/`. They are evidence, not golden-image assertions. Golden comparison is out of scope until art is final (Plan 5).
- Every suite writes a machine-readable summary to `build/playtest/<suite>/results.json` (`{"suite","passed","failed","skipped","failures":[{"test","message"}]}`). `dev-tools/playtest/report.py` merges these into `build/playtest/REPORT.md`.

## Review Focus

1. **Items with no way to obtain them.** Every item must be obtainable in survival: by recipe, loot, worldgen, trade or crop drop. Task 2 adds `everyItemObtainable`, and its failure list is the to-do list for Plan 3.
2. **Drug state on death and respawn.** Effects must clear or persist as the config says, with no client desync. Task 4 adds `deathClearsOrKeepsDrugsPerConfig` on a dedicated server.
3. **Machines and hoppers.** A machine must accept input and give output through hoppers without duplicating or deleting items. Task 3 adds `machineHopperRoundTripConservesItems`.
4. **Block entities reloaded mid-process.** A machine saved and reloaded halfway through processing must resume, not reset or duplicate. Task 3 adds `machineSaveLoadMidProcess`.
5. **Many drugs at once.** All drugs active together at heavy potency, with every shader on, must not crash or drop to a black screen with Sodium and Iris loaded. Task 5 adds `allDrugsHeavyWithCommonMods`.

---

### Task 1: Common-mods profile and playtest report

**Files:**
- Modify: `fabric/build.gradle`. Under `if (providers.gradleProperty('commonMods').getOrElse('false') == 'true')`, add `modLocalRuntime "maven.modrinth:<slug>:<version>"` for each Fabric mod in the common-mods set. Add the Modrinth Maven repository with `content { includeGroup 'maven.modrinth' }`.
- Modify: `neoforge/build.gradle`. Add the same guard, with `runtimeOnly "maven.modrinth:<slug>:<version>"` for each NeoForge mod.
- Modify: `gradle.properties` to pin each version (keys `cm_sodium_fabric`, `cm_iris_fabric`, and so on).
- Create: `dev-tools/playtest/report.py` (stdlib only, run with `python3 -I`). It merges `build/playtest/*/results.json` from both loader modules into `build/playtest/REPORT.md`, with a table of suite, passed, failed and skipped, followed by every failure.
- Test: `dev-tools/playtest/test_report.py` (unittest) with fixtures for two suites, one of them failing.

- [ ] **Step 1:** Write `test_report.py`. Assert that REPORT.md contains each suite row and each failure message.
- [ ] **Step 2:** Run `python3 -I -m unittest discover -s dev-tools/playtest -p test_report.py`. Expected: FAIL.
- [ ] **Step 3:** Implement `report.py` and the Gradle profile.
- [ ] **Step 4:** Verify:
  1. The report test passes.
  2. Run `./gradlew :fabric:runClient -PcommonMods=true` and `:neoforge:runClient -PcommonMods=true`. Each reaches the title screen. The log lists the loaded mods (sodium, iris, lithium, jei, jade, appleskin, plus modmenu on Fabric).
  3. Without the flag, none of them load.
- [ ] **Step 5:** Commit: `test: common-mods dev profile and playtest report`.

### Task 2: Registry-wide server GameTests (every item and block)

**Files:**
- Create: `common/src/main/java/moriz/orangesunshine/test/RegistryCoverageTests.java`. It holds static test methods registered in `PSGameTests.ALL`:
  - `everyItemHasModelTextureAndName`: for each item in the `orangesunshine` namespace, check:
    - a lang entry exists: the `en_us.json` file opened through `openModResource` has the key `item.orangesunshine.<id>` or `block.orangesunshine.<id>`;
    - an item model definition exists: `assets/orangesunshine/items/<id>.json` is present in the mod jar, opened through `openModResource`;
    - the models and textures that definition references exist. Add `Optional<InputStream> openModResource(String path)` to `PlatformHelper` for this.
  - `everyBlockPlaceBreakDrops`: for each block with an item form, place it on a valid support (farmland for crops, dirt for plants, stone for the rest), break it with `destroyBlock(pos, true)` as a player with the correct tool, and assert that the drops match its loot table (at least one item, or an empty table listed as an intended exception).
  - `everyItemObtainable`: build the set of obtainable items from:
    - recipe outputs (`RecipeManager`);
    - loot table outputs (walk the `orangesunshine` and `minecraft` loot tables through `LootTableAccessor` pools from Plan 1 Task 3);
    - villager trades;
    - crop and block drops.

    Fail with the list of unobtainable items.
  - `everyRecipeCraftable`: for each `orangesunshine` crafting recipe, build a `CraftingInput` from its ingredients (first matching stack of each ingredient), assert `recipe.matches(input, level)`, and assert that `assemble` gives the declared result.
  - `everyConsumableAppliesItsSubstance`: for each item whose use applies a drug, take a mock server player, use the item through the item's own use path (`finishUsingItem` or `use`), and assert that the player's `DrugProperties` level for the expected drug is above 0. The item-to-drug map comes from the code, not from the test.
- Modify: `common/src/main/java/moriz/orangesunshine/platform/PlatformHelper.java` to add `openModResource`, with both implementations.

- [ ] **Step 1:** Write the 5 tests and register them.
- [ ] **Step 2:** Run `./gradlew :fabric:runGametest :neoforge:runGameTestServer`.
  - Expected: the tests run.
  - Failures are real findings. Record each failing item in `build/playtest/server/results.json` and in `docs/playtest-findings.md`.
  - Do not weaken a test to make it pass. A known gap that Plan 3 owns (for example, the parked machine recipes) goes on an explicit `KNOWN_GAPS` list with a link to `docs/playtest-findings.md`. The test still fails for anything not on that list.
- [ ] **Step 3:** Commit: `test: registry-wide GameTests for items, blocks, recipes, obtainability and consumables`.

### Task 3: Machine, crop and command GameTests

**Files:**
- Create: `common/src/main/java/moriz/orangesunshine/test/MachineTests.java`:
  - `everyMachineProcessesOneRecipe`: for each custom recipe type (`drying`, `mashing`, `mortar_pestle_recipe`, `mixing`, the fluid recipe types, and later the Plan 3 machines), place the machine block, insert the first recipe's inputs (items through `Container`, fluids through the machine's fluid API), tick until done or for 2× the recipe time, and assert the output.
  - `machineHopperRoundTripConservesItems`: insert inputs with a hopper above, extract with a hopper below, and assert that the total item count before equals the total after (inputs consumed only as the recipe defines).
  - `machineSaveLoadMidProcess`: start processing, save the block entity with `saveWithFullMetadata`, load it into a new block entity, and assert that the progress and the inventory are equal.
- Create: `common/.../test/CropTests.java`:
  - `everyCropGrowsAndDrops`: for each crop block, set it to max age through `CropBlock`-like age properties, break it, and assert at least 1 produce and at least 1 seed where the loot table defines seeds.
  - `bonemealAdvancesEveryCrop`.
- Create: `common/.../test/CommandTests.java`:
  - `drugSetAddLockUnlock`: valid arguments change the state.
  - `drugCommandsRejectBadInput`: an unknown drug, a negative amount and a non-player target each return a failure result and do not throw.
  - `hallucinateAndVomit`: the commands succeed and send their payloads, using `RecordingNetworkHelper` from Plan 1 Task 7.

- [ ] **Step 1:** Write the tests.
- [ ] **Step 2:** Run both loaders' GameTests. Record the findings as in Task 2.
- [ ] **Step 3:** Commit: `test: machine, crop and command GameTests`.

### Task 4: Fabric client playtests (singleplayer and dedicated server)

**Files:**
- Create: the `fabric/src/gametest/` source set through `fabricApi.configureTests { createSourceSet = true; modId = 'orangesunshine-test'; eula = true }`. Follow the research file for the 1.21.11 API names.
- Create: `fabric/src/gametest/java/moriz/orangesunshine/fabric/clienttest/SingleplayerPlaytest.java` (`FabricClientGameTest`):
  1. Create a flat creative world.
  2. For each drug, run `/drug set @s <drug> <level>` at a light and at a heavy level. Wait for the peak tick count, take a screenshot named `drug_<id>_<level>`, then clear the effect.
  3. For each machine, place it, open its screen with a simulated right-click, and take a screenshot `gui_<id>`.
  4. For each block entity with a renderer, place it and take a screenshot `be_<id>`.
  5. Assert that no screenshot is all black: mean luminance above 0.05, computed from the `NativeImage`.
  6. Write `build/playtest/fabric-client-sp/results.json`.
- Create: `fabric/src/gametest/java/.../DedicatedServerPlaytest.java`:
  1. Start the dedicated-server context and connect.
  2. On the server, apply LSD at the common tier to the connected player. Assert that the client-side `DrugProperties` matches within 40 ticks (`syncs`).
  3. Disconnect and reconnect while the drug is active. Assert that the effects resume (Plan 1 Review Focus 2).
  4. Kill the player with `/kill`. Assert the death and respawn behaviour of `deathClearsOrKeepsDrugsPerConfig`.
  5. Write `build/playtest/fabric-client-ds/results.json`.
- Modify: `fabric/build.gradle` so `runClientGameTest` honours `-PcommonMods=true` (the profile from Task 1).

- [ ] **Step 1:** Write both playtests.
- [ ] **Step 2:** Run `./gradlew :fabric:runClientGameTest`. Expected: both pass, or real findings are recorded in `docs/playtest-findings.md` with screenshot paths.
- [ ] **Step 3:** Commit: `test: Fabric client playtests for singleplayer and dedicated server`.

### Task 5: Common-mods client playtest and NeoForge client driver

**Files:**
- Create: `fabric/src/gametest/java/.../CommonModsPlaytest.java`. It runs only when the common-mods profile is active (check `FabricLoader.isModLoaded("sodium")`).
  - Repeat the singleplayer drug matrix with Sodium, Iris (no pack), Lithium, JEI, Jade and AppleSkin loaded.
  - Add `allDrugsHeavyWithCommonMods`: every drug at the heavy tier at once for 200 ticks. Assert no crash and a non-black screenshot.
  - Open JEI's recipe screen for one Orange Sunshine item. Take a screenshot as evidence. Integration comes in Plan 6.
- Create: `neoforge/src/main/java/moriz/orangesunshine/neoforge/clienttest/ClientTestDriver.java`. It is active only when `-Dorangesunshine.clientTest=<scenario>` is set, and it is never registered otherwise.
  - The scenario `drugs` does the following:
    1. Join a pre-generated singleplayer world through `--quickPlaySingleplayer`.
    2. Run each `/drug set` from the integrated server's command dispatcher.
    3. Capture the screen with vanilla `Screenshot.grab` at the peak.
    4. Write `build/playtest/neoforge-client/results.json`.
    5. Call `Minecraft.stop()`.
  - Any exception is recorded as a failure.
- Modify: `neoforge/build.gradle` to add a run `clientPlaytest` (`client()`, systemProperty `orangesunshine.clientTest=drugs`) and the Gradle task `:neoforge:runClientPlaytest`.
- Modify: `dev-tools/playtest/report.py` so it covers all suites.

- [ ] **Step 1:** Implement both.
- [ ] **Step 2:** Run these commands:
  - `./gradlew :fabric:runClientGameTest -PcommonMods=true`
  - `./gradlew :neoforge:runClientPlaytest`
  - `./gradlew :neoforge:runClientPlaytest -PcommonMods=true`
  - `python3 -I dev-tools/playtest/report.py`

  Expected: REPORT.md lists every suite. Findings are recorded.
- [ ] **Step 3:** Commit: `test: common-mods playtest and NeoForge client playtest driver`.

### Task 6: Findings triage

**Files:**
- Modify: `docs/playtest-findings.md`. Give each finding an owner plan (Plan 3 content, Plan 4 render, Plan 6 compat), a severity, and a reproduction (suite, test, screenshot).

- [ ] **Step 1:** Run the full matrix once more and regenerate REPORT.md.
- [ ] **Step 2:** Update `docs/playtest-findings.md`.
- [ ] **Step 3:** Commit: `docs: playtest findings triage`.
