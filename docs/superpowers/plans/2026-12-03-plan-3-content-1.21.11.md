# Plan 3: Realism Engine and Content Restoration (1.21.11) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement `docs/feature-spec.md` on 1.21.11 for Fabric and NeoForge: canonical ids with aliases, the data-driven substance engine (potency, dose stacking, timelines, tolerance, interactions), restored machines and recipes, the approved synthetic chains, ShmokeStackz and Dr. Fleur, worldgen and loot fixes, how-to books and the known bug fixes (design phase 3).

**Architecture:**
- Substances are data files `data/orangesunshine/substance/<id>.json`, read by a codec-based server reload listener (`SubstanceManager`) and sent to clients in one definitions payload. Per-player state is a compact array per substance index inside `DrugProperties`, synced through the existing `MsgDrugProperties` payload only when a dose, tier or phase changes.
- Common code evaluates effect intensities from the state (`EffectEvaluator` writes into Plan 4's `EffectSink`). Plan 3 implements Plan 4's contract: `moriz.orangesunshine.effect.ServerEffectSource` and `moriz.orangesunshine.client.effect.ClientEffectSource`. Plan 4's `EffectFrameBuilder` calls the client source once per frame, and Plan 4's `PhysicalEffects` calls the server source each tick. Plan 3 defines no `EffectFrame`, `EffectIntensities`, `EffectSink` or `EffectKey`. Until Plan 4 deletes the old shaders, a `LegacyDrugBridge` feeds the old `DrugType` channels so the current shaders keep working.
- **Data files are hand-written JSON in this plan.** Plan 2 owns datagen. If Plan 2's datagen has landed when this plan runs, add each recipe, loot table, tag and worldgen file through the matching datagen provider instead (same path, same content). Substance files stay hand-written until Plan 2 adds a `SubstanceProvider` that emits identical files. This is a temporary, accepted deviation from spec section 9 ("no hand-written data").

**Tech Stack:** Java 21, Minecraft 1.21.11 (Mojang mappings), Fabric Loom remap, ModDevGradle, Fabric API, NeoForge 21.11.x, Mojang DataFixerUpper codecs, JUnit 5, vanilla GameTest.

**Spec:** `docs/superpowers/specs/2026-12-03-orangesunshine-remaster-design.md` (sections 4, 8, 9, 11A, 12, 15, 17), `docs/effect-library.md` (the authority for effect ids and modules) and `docs/feature-spec.md` (the content source of truth; section numbers below like "FS 4.2" point into it).

## Plan series (one plan per subsystem)

1. Hygiene, license, native build, platform layer, data migration, networking, NeoForge parity, release-jar safety, CI. (Plan 1b: end-to-end playtests.)
2. Stonecutter multi-version setup, datagen for all data, and the 26.x node.
3. **This plan:** feature spec, then realism engine plus content restoration.
4. Effect library and rendering rewrite (R2/R3), performance targets. Defines the effect contract and `EffectFrame`. Consumes Plan 3's effect sources.
5. Art remaster (16× true-to-life), in batches.
6. Compat (recipe viewers, Jade, Create, shader and optimization mods).
7. Backport nodes 1.21.1 and 1.20.1.
8. Legacy parity 1.16.5, then 1.12.2.
9. Release per target.

## Global Constraints

- Mod ID `orangesunshine`. Package root `moriz.orangesunshine`. Minecraft `1.21.11`. Java `21`. Mojang mappings.
- `common` must not import `net.fabricmc.*`, `net.neoforged.*`, `net.minecraftforge.*` or `com.sollace.*`. The build enforces this, because `common` has none of them on its classpath.
- No Architectury plugins or Architectury API. Forge is a third loader on every version (owner 2026-12-04). Plan 1c adds the `forge` module on 1.21.11. A task that runs after Plan 1c implements each new platform hook on Fabric, Forge and NeoForge, and its verification command adds the Forge GameTest run.
- License `GPL-3.0-only`. Authors: `Moriz, lolrow, TripleHeadedSheep`. Keep the upstream notices: Lukas Tenbrink (MIT, 2014 to 2022), Sollace (MIT).
- **Storage rule:** run every Gradle command with `GRADLE_USER_HOME=/Volumes/SillyM.2/.gradle-home`. The repo lives at `/Volumes/SillyM.2/Projects/OrangeSunshine`. Nothing heavy goes on the internal disk.
- Commit on branch `main-remastered` (one project and one branch for every version, owner 2026-12-04). The owner approved pushing this branch on 2026-12-04. **Never publish or upload a release** without explicit owner approval.
- Resolve plugin and dependency versions at execution time: the latest stable Fabric Loom remap plugin, Fabric Loader, Fabric API for 1.21.11, ModDevGradle 2.x, NeoForge 21.11.x and NeoForm for 1.21.11. Record the chosen versions in `gradle.properties`.
- Keep the existing package layout. Moving files between modules keeps their package names.

Plan 3 additions:

- **Gate.** Open: the owner approved `docs/feature-spec.md` on 2026-12-03. FS section 16 answers are applied (16.1–16.5).
- **Content rule (FS section 1).** No quantities, temperatures, conditions or procedure text in any lang string, tooltip or book page. New synthetic chains use exactly the approved items and machines. Task 15 adds a test that scans the lang file.
- **Ids.** Every new or renamed id is the canonical id from FS sections 6, 7 and 14. Effect ids follow `orangesunshine:<visual|auditory|physical|cognitive>/<snake_case wiki name>` and are checked against `docs/effect-library.md` (`Effects.isKnown`), which wins over FS 4.10 when they differ.
- **Effect contract with Plan 4 (fixed names).** Plan 4 Tasks 1 to 3 land before Plan 3 Task 2, because Tasks 2 and 4 use and implement their interfaces: `Effects`, `EffectKey`, `EffectSink`, `EffectIntensities` (package `moriz.orangesunshine.effect`), `ServerEffectSource`, `EffectSources.setServer` (same package), and `ClientEffectSource`, `ClientEffectSources.set`, `EffectFrame` (package `moriz.orangesunshine.client.effect`). Plan 3 uses these names and signatures exactly and never declares a second type with one of these simple names. Plan 3 owns substance data, doses, timelines, tolerance, interactions, overdose and the intensities it writes. Plan 4 owns every visual, auditory and cognitive module and the hallucination rendering. Physical modules are Plan 4 as well, as the library says (attributes, nausea sway, vomit trigger, appetite). The library omits `cognitive/compulsive_redosing` as a module, so Plan 3 owns the craving mechanic (Task 6).
- **Seizure depiction (decided, owner 2026-12-03, FS judgment call 25).** `physical/seizure` is a module in the library (no-flash collapse event). Plan 3 owns the trigger, chance and cooldown (Task 6). Plan 4 Task 13 owns the client presentation. The 3 Hz flash limit (R23) applies.
- **Tests.** Every task adds GameTests to `PSGameTests.ALL` as `PSGameTests.Entry(name, test, maxTicks)` (Plan 1b). `maxTicks` is the time limit of the test on both loaders: the test calls `succeed()` within it. `new Entry(name, test)` uses `PSGameTests.MAX_TICKS` (20). A test that needs more game ticks gives its own limit, as `MachineTests` (`MACHINE_MAX_TICKS`) and `CropTests` (`CROP_MAX_TICKS`) do, and runs its phases on real server ticks with `TickSteps.run`. Each entry needs a Fabric `@GameTest` stub of the same camel-case name in `FabricGameTests`, with `maxTicks` equal to the entry's limit. The Fabric run fails when a stub is missing or has another limit. Pure logic gets JUnit tests in `common/src/test/java` (no Minecraft bootstrap).
- **Verification command** for every task: `./gradlew :common:test :common:allocTest :fabric:runGametest :neoforge:runGameTestServer` (with the storage rule). Expected: all pass on both loaders.
- **Known gaps (Plan 1b).** A task that fixes an RC finding, or that renames or removes an id, removes or renames the KNOWN_GAPS keys that name it and updates the matching `docs/playtest-findings.md` rows and statuses in the same commit (Task 1 touches `molotov_cocktail/overrides`, `drying/iron_drying_table/*`, `ayahuasca_block/*` and the `lsd25` keys). A task that registers an item whose source comes in a later task adds that item to the OBTAINABLE KNOWN_GAPS with the later task named. The later task removes it. The lists are in `RegistryCoverageTests`, `MachineTests`, `CropTests` and `CommandTests`. They are exact: a listed gap that passes fails the verification command with "listed in KNOWN_GAPS but passes now".
- **First new fluid (Plan 1b final review, triage 7).** No task below names a new fluid. The first task that registers one, or that leaves a `SimpleFluid` without a physical fluid, first changes the NeoForge client driver (`ClientTestDriver`) to list the mod fluids from `BuiltInRegistries.FLUID`, as the Fabric `SingleplayerPlaytest` does. The driver lists them through `SimpleFluid.all()` now: a fluid without a physical form throws a `NullPointerException` there and stops the whole NeoForge scenario (`run_completes`), and the NeoForge set differs from the Fabric set.
- `EXPECTED_RECIPE_COUNT` in `PSGameTests` changes with every task that adds or removes recipe files. The final value is 214 (FS section 9).

## Review Focus

1. **Old worlds with R ids.** A save made on R, with `cannabis_buds` stacks, an `iron_drying_table` block and `coccaine` drug state, must load with canonical ids and lose nothing. Task 1 adds `legacyItemStackLoadsAsCanonical` and `legacyBlockStateLoadsAsCanonical`. Task 3 adds `legacyDrugStateMigrates`.
2. **A broken or overriding datapack.** A malformed substance file must be logged and skipped, not crash the reload. A saved state for a substance that no longer exists must stay dormant and come back when the file returns. Task 2 adds `malformedSubstanceFileIsSkipped` and Task 3 adds `unknownSubstanceInSavedStateIsKept`.
3. **Death and respawn while dosed.** Doses clear on death (as today), tolerance survives, and the client gets the new state at once. Task 3 adds `respawnClearsDosesKeepsTolerance`.
4. **Redose spam.** Holding use on a bong or eating a whole stack must not grow units without bound or send a packet per tick. Task 3 adds `unitsAreCappedAtThreeHeavy` and `rapidRedoseSendsOnlyTierChanges`.
5. **Machine broken mid-process.** Breaking a fridge, compound extractor, compound compressor, bunsen burner or tray drops all inputs, the output and nothing extra. Task 8 adds `brokenMachineDropsContents`.

---

### Task 1: Canonical ids and registry aliases

**Files:**
- Create: `common/.../platform/RegistryHelper.java` with `<T> void addAlias(Registry<T> registry, Identifier from, Identifier to)`. Expose it as `Services.registries()`.
- Create: `fabric/.../fabric/platform/FabricRegistryHelper.java`. Use Fabric API registry aliases if Fabric API for 1.21.11 has them. Otherwise add a common mixin `mixin/MappedRegistryAliasMixin.java` on `MappedRegistry` (`getValue(Identifier)`, `get(ResourceKey)`, `containsKey`) that resolves through an alias map, and have the Fabric helper fill that map.
- Create: `neoforge/.../neoforge/platform/NeoForgeRegistryHelper.java` using `Registry#addAlias`.
- Create: `common/.../registry/PSAliases.java` with `static void register(RegistryHelper helper)`. It holds every row of FS section 14 for the item, block, entity and villager profession registries.
- Create: `dev-tools/rename_canonical_ids.py` (run with `python3 -I`, one time). It renames the R ids in FS 14 across `common/src/main/resources` (item and block models, item definitions, blockstates, lang keys, recipes, loot tables, tags, advancements) and prints every changed file. Rename block ids only in blockstates, block models, block loot tables, block tags and `block.*` lang keys. Item ids `ayahuasca_block`, `peyote` and `tobacco` stay. The script also renames recipe file paths. Texture files that already exist under the canonical name (FS: R orphan textures such as `item/weed_bud`) are reused, and the R copies are deleted.
- Modify: `item/PSItems.java`, `block/PSBlocks.java` (register under canonical ids; register block `ayahuasca` with block item `ayahuasca_block`, FS judgment call 8), `entity/drug/DrugType.java` (`coccaine` becomes `cocaine`).
- Remove: the psych armor and tool items, `molotov_cocktail` (item, entity, damage source use, config `disableMolotovs`), `iron_drying_table` (block, item and config `ironDryingTableTickDuration`), and their recipes (FS 9.3). Keep the damage types `molotov` and `self_molotov` registered. Also update `PSGameTests` (`drugDealerPoiMatchesDryingTables` keeps only `DRYING_TABLE`, drop the molotov tracking assert, rename the `BLOCKS_WITHOUT_LOOT_TABLE` key to `ayahuasca`), the Fabric EMI and Mod Menu compat, `PSTradeOffers`, `PSBlockEntities`, `PSItemGroups` and `PSRenderers`.
- Test: `PSGameTests`, `common/src/test/java/moriz/orangesunshine/registry/AliasTableTest.java`.

**Interfaces:**
- Produces: `Services.registries().addAlias(...)`; `PSAliases.ITEMS`, `PSAliases.BLOCKS` as `Map<String, String>` (old path to canonical path) for later tests.

- [ ] **Step 1: Write the failing tests.**

```java
@Test void everyAliasTargetIsCanonical() { PSAliases.ITEMS.forEach((from, to) -> assertFalse(PSAliases.ITEMS.containsKey(to), from)); }
```

```java
static void aliasesResolve(GameTestHelper h) {
    PSAliases.ITEMS.forEach((from, to) -> h.assertValueEqual(BuiltInRegistries.ITEM.getValue(OrangeSunshine.id(from)), BuiltInRegistries.ITEM.getValue(OrangeSunshine.id(to)), from));
    h.assertTrue(BuiltInRegistries.BLOCK.getValue(OrangeSunshine.id("iron_drying_table")) == PSBlocks.DRYING_TABLE, "iron drying table alias");
    h.succeed();
}
static void legacyItemStackLoadsAsCanonical(GameTestHelper h) { /* parse ItemStack.CODEC from {"id":"orangesunshine:cannabis_buds","count":5}; assert item is WEED_BUD and count 5 */ }
static void legacyBlockStateLoadsAsCanonical(GameTestHelper h) { /* BlockState.CODEC from {"Name":"orangesunshine:cannabis","Properties":{"age":"3"}}; assert block WEED and age 3 */ }
static void removedItemsAliasToHarmlessItems(GameTestHelper h) { /* psych_sword -> psych_ingot, molotov_cocktail -> bottle; no psych tool or armor item is registered */ }
```

- [ ] **Step 2:** Run the verification command. Expected: the new tests FAIL.
- [ ] **Step 3:** Run `python3 -I dev-tools/rename_canonical_ids.py`, review `git diff --stat`, then implement the helpers, the alias table and the removals.
- [ ] **Step 4:** Run the verification command. Expected: all pass, including the Plan 1 data tests (`allRecipesLoad`, `allLootTablesLoad`, `allAdvancementsLoad`) with the renamed ids. Set `EXPECTED_RECIPE_COUNT` to 146 (158 minus the 12 removed recipes).
- [ ] **Step 5:** Commit: `feat: canonical 1.16.5 ids with registry aliases; remove armor, tools and molotov`.

### Task 2: Substance data format, codec and definitions sync

**Files:**
- Create in `common/.../substance/`:
  - `PotencyTier.java`: enum `THRESHOLD(0.5f)`, `LIGHT(1f)`, `COMMON(3f)`, `STRONG(6f)`, `HEAVY(10f)`; `float units()`; `static Optional<PotencyTier> ofUnits(float effectiveUnits)` (bands from FS 3.1); `String tooltipKey()` = `tooltip.orangesunshine.potency.<name>`; `Codec<PotencyTier> CODEC` (lower-case names).
  - `Route.java`: enum `ORAL, SUBLINGUAL, SMOKED, INSUFFLATED, INTRAVENOUS, INTRAMUSCULAR`, with `CODEC`.
  - `Phase.java`: enum `NONE, ONSET, COMEUP, PEAK, OFFSET, AFTER`.
  - `Timeline.java`: `record Timeline(float onset, float comeup, float peak, float offset, float after)` in wiki minutes; `int[] toTicks(float timeScale, int minActiveTicks)` (FS 3.2 formula and scale-up); `static float curve(Phase phase, int ticksInPhase, int[] ticks)`.
  - `DoseSource.java`: `record DoseSource(Optional<Identifier> item, Optional<Identifier> via, Optional<Identifier> fluid, PotencyTier tier, List<SecondaryDose> also, int distillation)`. `via` is the device (bong, smoking_pipe, rig) when `item` is the off-hand item. `also` and `distillation` come from ruling P3-R9 (`record SecondaryDose(Identifier substance, PotencyTier tier)`; `distillation` only on fluid sources).
  - `SubstanceRoute.java`: `record SubstanceRoute(Route route, Timeline timeline, List<DoseSource> sources)`.
  - `EffectEntry.java`: `record EffectEntry(Identifier effect, float weight, PotencyTier start, boolean afterOnly)`. `effect` is a library id (`Effects.isKnown`). Omitted ids are legal and write nothing. Aliased ids write to their target module.
  - `ToleranceSpec.java`: `record ToleranceSpec(float halfLifeDays, float baselineDays, float gain, Optional<String> group, List<String> receivesFrom)`. `group` is the FS 4.4 cross-tolerance group. `receivesFrom` lists the groups that give this substance half their gain without receiving any back (FS 4.4: `mda` from serotonergic_psychedelic, `two_cb` from serotonergic_psychedelic, the benzodiazepines from gabaergic_depressant).
  - `RiskLevel.java`: enum `CAUTION, UNSAFE, DANGEROUS`. `InteractionSpec.java`: `record InteractionSpec(String with, RiskLevel level)` where `with` is a substance id or `#group`.
  - `OverdoseSpec.java`: `record OverdoseSpec(float lineUnits, ResourceKey<DamageType> damage)`.
  - `Substance.java`: `record Substance(Identifier id, Optional<String> wikiPage, List<String> aliases, List<String> groups, List<SubstanceRoute> routes, ToleranceSpec tolerance, List<InteractionSpec> interactions, Optional<OverdoseSpec> overdose, List<EffectEntry> effects, OptionalInt tintRgb, Optional<GeometryStyle> geometryStyle)` (`GeometryStyle` is `LATTICE, FRACTAL, ORGANIC, MECHANICAL`, in that order, passed to `EffectSink.setGeometryStyle` as its ordinal; `tintRgb` feeds `EffectSink.setTintRgb`) with `static final Codec<Substance> CODEC`. `groups` are the FS 4.5 interaction classes (`psychedelic`, `stimulant`, `opioid`, `benzodiazepine`, `depressant`, `dissociative`, `deliriant`, `maoi`), separate from the tolerance group. `aliases` are the old drug ids of FS 14. Ordinals are fixed: LATTICE 0, FRACTAL 1, ORGANIC 2, MECHANICAL 3. Plan 4 reads the same order.
  - `SubstanceIndex.java`: immutable snapshot. `int size()`, `int indexOf(Identifier idOrAlias)` (-1 when unknown), `Substance get(int index)`, `Optional<DoseLookup> forItem(ItemStack main, ItemStack offHand)`, `Optional<DoseLookup> forFluid(Identifier fluid, int distillation)` (ruling P3-R9: highest source `distillation` ≤ the count), `EffectKey[] effectKeys(int substance)` (one entry per `EffectEntry`, resolved once at build with `Effects.resolve`, `null` for an omitted id). Index order is the sorted substance id order. Effect indexes come from Plan 4's `Effects` registry, not from Plan 3.
  - `DoseLookup.java`: `record DoseLookup(int substance, Route route, PotencyTier tier, List<SecondaryLookup> also)` with `record SecondaryLookup(int substance, Route route, PotencyTier tier)` (ruling P3-R9).
  - `SubstanceManager.java`: `SimpleJsonResourceReloadListener<Substance>` on directory `substance`. `static SubstanceIndex current()` on the server; `static void acceptFromServer(List<Substance>)` on the client. The client keeps its own index (`SubstanceManager.client()`).
- Create: `network/MsgSubstanceDefinitions.java`: `record MsgSubstanceDefinitions(List<Substance> substances)` with `TYPE` and `STREAM_CODEC` (`ByteBufCodecs.fromCodecWithRegistries(Substance.CODEC)` list). Send it on player join and after a datapack reload.
- Modify: `platform/PlatformHelper.java` add `void registerServerReloadListener(Identifier id, PreparableReloadListener listener)`. Modify `platform/EventHelper.java` add `void onDatapackSync(Consumer<ServerPlayer> callback)`. Implement both on Fabric (`ResourceManagerHelper` SERVER_DATA, `ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS`) and NeoForge (`AddServerReloadListenersEvent`, `OnDatapackSyncEvent`).
- Create: `common/src/main/resources/data/orangesunshine/substance/<id>.json` for the 36 substances of FS 4.1, written by hand from FS 4.1 (tolerance), 4.2 (sources and tiers), 4.3 (wiki minutes, not ticks), 4.4 (groups), 4.5 (interactions), 4.6 (overdose) and 4.9 and 4.10 (effects, start tiers, overrides). Example shape:

```json
{
  "wiki_page": "LSD",
  "aliases": ["lsd_bottle", "lsd_blotter"],
  "groups": ["psychedelic"],
  "routes": [{"route": "sublingual", "timeline": {"onset": 22.5, "comeup": 67.5, "peak": 240, "offset": 240, "after": 1800},
              "sources": [{"item": "orangesunshine:lsd_blotter", "tier": "common"}]}],
  "tolerance": {"half_life_days": 2, "baseline_days": 5, "gain": 0.6, "group": "serotonergic_psychedelic", "receives_from": []},
  "interactions": [{"with": "atropine", "level": "unsafe"}, {"with": "#stimulant", "level": "caution"}],
  "tint": 16755200,
  "effects": [{"effect": "orangesunshine:visual/visual_drifting", "start": "light"}, {"effect": "orangesunshine:visual/geometry", "start": "light"}]
}
```

- Test: `common/src/test/java/moriz/orangesunshine/substance/TimelineTest.java`, `PotencyTierTest.java`, `SubstanceFilesTest.java`; GameTests.

**Interfaces:**
- Consumes: Plan 4 `Effects`, `EffectKey`.
- Produces: all records above; `SubstanceManager.current()`; `SubstanceIndex.forItem/forFluid/indexOf/effectKeys`.

- [ ] **Step 1: Write the failing tests.**

```java
@Test void tierBandsMatchFeatureSpec() { assertEquals(Optional.empty(), PotencyTier.ofUnits(0.4f)); assertEquals(LIGHT, PotencyTier.ofUnits(1f).orElseThrow()); assertEquals(COMMON, PotencyTier.ofUnits(3f).orElseThrow()); assertEquals(HEAVY, PotencyTier.ofUnits(10f).orElseThrow()); }
@Test void lsdSublingualTicks() { assertArrayEquals(new int[]{375, 1125, 4000, 4000, 30000}, new Timeline(22.5f, 67.5f, 240, 240, 1800).toTicks(1f, 1200)); }
@Test void dmtScalesUpToMinActive() { int[] t = new Timeline(0.5f, 2, 5, 3.5f, 35).toTicks(1f, 1200); assertEquals(1200, t[0] + t[1] + t[2] + t[3], 2); assertEquals(583, t[4]); }
@Test void curveIsOneThroughPeak() { assertEquals(1f, Timeline.curve(Phase.PEAK, 10, new int[]{10, 10, 10, 10, 10})); assertEquals(0f, Timeline.curve(Phase.ONSET, 0, new int[]{10, 10, 10, 10, 10})); }
@Test void every36SubstanceFileParses() { /* read each JSON under data/orangesunshine/substance with Gson, decode Substance.CODEC via JsonOps, assert 36 files and no error */ }
@Test void everyEffectIdIsWellFormed() { /* every effects[].effect matches ^orangesunshine:(visual|auditory|physical|cognitive)/[a-z0-9_]+$ */ }
@Test void everyEffectIdIsKnownToTheLibrary() { /* every effects[].effect satisfies Effects.isKnown (Plan 4 Task 1), so no id is unknown to docs/effect-library.md */ }
```

```java
static void substancesLoaded(GameTestHelper h) { h.assertValueEqual(SubstanceManager.current().size(), 36, "substances"); h.assertTrue(SubstanceManager.current().indexOf(OrangeSunshine.id("coccaine")) == SubstanceManager.current().indexOf(OrangeSunshine.id("cocaine")), "alias"); h.succeed(); }
static void blotterLooksUpLsdCommon(GameTestHelper h) { /* forItem(new ItemStack(LSD_BLOTTER), EMPTY) == DoseLookup(indexOf(lsd), SUBLINGUAL, COMMON) */ }
static void bongLooksUpOffHand(GameTestHelper h) { /* forItem(BONG, DRIED_WEED_BUD) == cannabis SMOKED LIGHT; forItem(BONG, EMPTY) is empty */ }
static void malformedSubstanceFileIsSkipped(GameTestHelper h) { /* feed the listener's prepare/apply a map with one bad JsonElement plus lsd; assert index has lsd and size 1, no throw */ }
static void definitionsPayloadRoundTrip(GameTestHelper h) { /* encode and decode MsgSubstanceDefinitions with all substances; assert equal */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement the records, codecs, listener, payload, platform hooks and the 36 JSON files.
- [ ] **Step 4:** Run the verification command. Expected: all pass.
- [ ] **Step 5:** Commit: `feat: data-driven substance definitions with codec and client sync`.

### Task 3: Dose state, timelines and stacking

**Files:**
- Modify: `entity/drug/DrugProperties.java` `copyFrom`: on death keep tolerance, clear doses, send the full state.
- Create: `substance/SubstanceState.java`: compact arrays sized to the index: `float[] units`, `byte[] phase`, `int[] ticksInPhase`, `byte[] route`, `float[] tolerance`. Methods: `void resize(SubstanceIndex)`, `void dose(int s, Route r, PotencyTier t, float maxUnits)`, `boolean tick(SubstanceIndex idx, SubstanceConfig cfg)` (returns true when a tier or phase changed), `Optional<PotencyTier> tier(int s)`, `Phase phase(int s)`, `float effectiveUnits(int s)`, `float tolerance(int s, long gameTime)`, `void clearDoses()`, `void toNbt(CompoundTag)` and `void fromNbt(CompoundTag, SubstanceIndex)` keyed by substance id. Unknown ids in a saved tag go to a `Map<Identifier, CompoundTag> dormant` and are written back unchanged.
- Create: `substance/DoseEngine.java`: `static void applyDose(ServerPlayer player, DoseLookup dose)`, `static void tickPlayer(ServerPlayer player)`. `applyDose` also applies every `dose.also()` entry (`SecondaryLookup(substance, route, tier)`, ruling P3-R9: sourin_air gives caffeine, peyote_joint gives nicotine, both at threshold).
- Create: `config/SubstanceConfig.java` (the `PSConfig.balancing.substances` block of FS 13: `timeScale` 1.0, `minActiveTicks` 1200, `interactionDamage` true, `lethalInteractions` true, `overdose` true, `counterfeitLaceChance` 0.3, `ergotDropChance` 0.05, `riftSaltDropChance` 0.25, `smokersCough` true).
- Modify: `entity/drug/DrugProperties.java`: own a `SubstanceState`; tick it in `onTick`; save it under key `substances`; mark dirty only when `tick` or `dose` reports a change, so `MsgDrugProperties` goes out only then; migrate a saved R drug map (`coccaine` and the other old ids through the substance aliases) into a `COMMON` dose of the mapped substance.
- Rules (FS 3.1): stacking adds units; a dose in onset or come-up keeps the phase; a dose in peak or offset restarts the come-up; a dose in after-effects starts a new timeline. Units are capped at 30 (three heavy doses).
- Rule (FS 3.4): only players with an active substance tick. `SubstanceState` stores the game time of its last tolerance update (`long toleranceTime`) and applies the decay lazily when the player is next dosed, ticked or saved.
- Test: `common/src/test/java/moriz/orangesunshine/substance/SubstanceStateTest.java` (uses a small hand-built `SubstanceIndex`), GameTests.

**Interfaces:**
- Consumes: Task 2 records.
- Produces: `DrugProperties.getSubstances()` returning `SubstanceState`; `DoseEngine.applyDose(ServerPlayer, DoseLookup)`.

- [ ] **Step 1: Write the failing tests.**

```java
@Test void threeRipsAreCommon() { var s = stateWithCannabis(); for (int i = 0; i < 3; i++) s.dose(0, SMOKED, LIGHT, 30); assertEquals(COMMON, s.tier(0).orElseThrow()); }
@Test void oneRipIsLight() { var s = stateWithCannabis(); s.dose(0, SMOKED, LIGHT, 30); assertEquals(LIGHT, s.tier(0).orElseThrow()); }
@Test void unitsAreCappedAtThreeHeavy() { var s = stateWithCannabis(); for (int i = 0; i < 64; i++) s.dose(0, SMOKED, HEAVY, 30); assertEquals(30f, s.effectiveUnits(0)); }
@Test void phasesAdvanceAndEnd() { /* dose, tick through every phase of the cannabis smoked timeline, assert phase order ONSET..AFTER then NONE and units 0 */ }
@Test void peakRedoseRestartsComeup() { /* dose, tick into PEAK, dose again, assert phase COMEUP */ }
@Test void toleranceDecaysLazily() { /* tolerance 0.6 at time 0, no ticks; read at one half-life later: 0.3 */ }
```

```java
static void doseSyncsOnlyOnChange(GameTestHelper h) { /* RecordingNetworkHelper; dose a mock player; tick 10 times inside the onset; assert exactly 1 MsgDrugProperties sent */ }
static void rapidRedoseSendsOnlyTierChanges(GameTestHelper h) { /* 5 light doses in one tick then 1 tick: assert one message, tier COMMON */ }
static void respawnClearsDosesKeepsTolerance(GameTestHelper h) { /* dose lsd, set tolerance 0.4, copyFrom(old, alive=false); assert units 0, tolerance 0.4, a full-state message sent */ }
static void legacyDrugStateMigrates(GameTestHelper h) { /* load a DrugProperties tag holding the R `Drugs` tag with entry `orangesunshine:coccaine` at value 0.5; assert cocaine tier COMMON */ }
static void unknownSubstanceInSavedStateIsKept(GameTestHelper h) { /* load tag with substance "orangesunshine:removed_one"; save again; assert the entry is still present */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement the state, engine, config block and `DrugProperties` changes.
- [ ] **Step 4:** Run the verification command. Expected: all pass, and the Plan 1 tests `drugPropertiesSaveLoadRoundTrip` and `syncOnJoinSendsFullState` still pass.
- [ ] **Step 5:** Commit: `feat: per-player substance state with dose stacking and change-only sync`.

### Task 4: Effect sources for Plan 4 and the legacy bridge

**Files:**
- Create: `substance/effect/EffectEvaluator.java` (common): `static void evaluate(SubstanceState state, SubstanceIndex index, float partialTick, EffectSink out)`. Per FS 3.1: intensity = curve x tier ramp (0 below the effect's start tier, linear to 1 at heavy) x weight; after-only effects use the after phase. For each `EffectKey` from `SubstanceIndex.effectKeys` it calls `out.add(key, value)` (Plan 4 combines several substances as `1 - (1 - a)(1 - b)`, so there is no "maximum wins" rule here). The substance with the highest `visual/colour_tinting` intensity calls `out.setTintRgb(substance.tintRgb)`. The substance with the highest `visual/geometry` intensity calls `out.setGeometryStyle(style.ordinal())`. No allocation. Skip `physical/seizure`. Only `SeizureTrigger` writes it.
- Create: `substance/effect/SubstanceServerSource.java` (common): `implements ServerEffectSource` (`isActive(ServerPlayer)`: the player has any dose or any `ConsequenceState` entry, `write(ServerPlayer, EffectSink)`: `EffectEvaluator.evaluate` at partial tick 0, then the consequence contributions of Task 6).
- Create: `client/effect/SubstanceClientSource.java` (common): `implements ClientEffectSource` (`isActive(AbstractClientPlayer)`, `write(AbstractClientPlayer, float partialTick, EffectSink)`). It reads the player's synced `SubstanceState`, so it serves the local player and remote players (Plan 4 Task 14). The local-player write must not allocate. `SubstanceClientSource` and `SubstanceServerSource` also write the FS 4.8 game-only states (`sugar`, `warmth`, `sleep_deprivation`, `power`, `zero`, `harmonium`) through Plan 4's `LegacyEffectMapping`.
- Modify: common init and client init. Call `EffectSources.setServer(new SubstanceServerSource())` and `ClientEffectSources.set(new SubstanceClientSource())`. These calls replace Plan 4's legacy default sources.
- Create: `substance/LegacyDrugBridge.java`: `static void apply(SubstanceState state, SubstanceIndex index, DrugProperties props)`, called every client tick (the old shaders are client-side). It sets the old `DrugType` value for each active substance to curve x tier fraction (map: cannabis -> CANNABIS, nicotine -> TOBACCO, cocaine -> COCAINE, lsd/ald52/lsa/25b_nbome -> LSD, psilocybin -> RED_SHROOMS, mescaline -> MESCALINE, dmt/5_meo_dmt/ayahuasca -> DMT, opium -> OPIUM, morphine/heroin/oxycodone/fentanyl -> MORPHINE, codeine -> CODEINE, kratom -> KRATOM, alcohol -> ALCOHOL, kava -> KAVA, caffeine -> CAFFEINE, atropine -> ATROPINE, salvia -> SALVIA, ketamine/pcp -> KETAMINE, two_cb -> TWO_CB, mdma -> MDMA, mda -> MDA, pma -> PMA, methamphetamine/flakka/bath_salts -> BATH_SALTS, diazepam/alprazolam -> ALCOHOL at half). It exists only so the old shaders keep working until Plan 4 Task 7 removes them. Plan 4 Task 20 deletes this class together with its own `LegacyEffectMapping`, `LegacyInputs`, `LegacyServerSource` and `LegacyClientSource`. Plan 3 does not write a second mapping from `DrugProperties` to intensities. The bridge sets `getDrug(type).setDesiredValue(v)` directly, with no criteria trigger and no `markDirty`.
- Remove: the per-item `DrugInfluence` application paths are replaced in Task 5. `DrugInfluence` stays for the game-only states (FS 4.8).
- Test: `common/src/test/java/moriz/orangesunshine/substance/EffectEvaluatorTest.java`, GameTests.

**Interfaces:**
- Consumes (Plan 4, exact names): `Effects`, `EffectKey`, `EffectSink { add(EffectKey, float); setTintRgb(int); setGeometryStyle(int) }`, `MutableEffectIntensities` (test helper as the sink), `ServerEffectSource { boolean isActive(ServerPlayer); void write(ServerPlayer, EffectSink); }`, `EffectSources.setServer(ServerEffectSource)`, `ClientEffectSource { boolean isActive(AbstractClientPlayer); void write(AbstractClientPlayer, float partialTick, EffectSink); }`, `ClientEffectSources.set(ClientEffectSource)`; `SubstanceState`, `SubstanceIndex`.
- Produces: `EffectEvaluator.evaluate`, `SubstanceServerSource`, `SubstanceClientSource`. Plan 4 reads nothing else from Plan 3.

- [ ] **Step 1: Write the failing tests.**

```java
@Test void effectBelowStartTierIsZero() { /* lsd at LIGHT, effect ego_death (an alias of memory_suppression) start HEAVY: sink.get(Effects.MEMORY_SUPPRESSION) == 0 */ }
@Test void effectAtHeavyPeakIsWeight() { /* lsd at HEAVY in PEAK, visual_drifting weight 1: sink.get(Effects.VISUAL_DRIFTING) == 1 */ }
@Test void twoSubstancesCombineAsProbabilisticOr() { /* lsd and psilocybin both give 0.5 to visual_drifting: result 0.75 */ }
@Test void aliasedEffectWritesToTarget() { /* an entry with cognitive/paranoia writes visual/shadow_people */ }
@Test void omittedEffectWritesNothing() { /* an entry with physical/teeth_grinding leaves the sink empty */ }
@Test void soberFrameIsSober() { var out = new MutableEffectIntensities(); EffectEvaluator.evaluate(emptyState(), index(), 0f, out); assertTrue(out.isEmpty()); }
@Test void strongestTintingSubstanceSetsTint() { /* two substances with different tintRgb: the one with the higher colour_tinting intensity wins */ }
@Tag("alloc") @Test void evaluateDoesNotAllocate() { AllocationProbe.assertNoAllocation("evaluate", () -> EffectEvaluator.evaluate(state, index, 0.5f, out), 20_000, 100_000); }
```

```java
static void bridgeDrivesLegacyChannel(GameTestHelper h) { /* dose lsd common, tick into peak via engine loop; assert props.getDrugValue(DrugType.LSD) > 0 */ }
static void serverSourceReportsDosedPlayer(GameTestHelper h) { /* dose lsd and set its phase to PEAK through the test hook; EffectSources.server().isActive(player) is true and write gives visual_drifting > 0; sober player: isActive is false */ }
static void sourcesReplaceLegacyDefaults(GameTestHelper h) { /* after init, EffectSources.server() is a SubstanceServerSource and ClientEffectSources.get() is a SubstanceClientSource */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement. Plan 4 `ClientEffects.beginFrame` already calls the client source once per frame, so Plan 3 adds no frame hook.
- [ ] **Step 4:** Run the verification command and `./gradlew :fabric:smokeClient :neoforge:smokeClient`. Expected: all pass, and the client smoke still shows post shaders (or the R2 backend output, if Plan 4 Task 7 has landed) after `/drug @s dose lsd heavy` (Task 16 adds the command; until then use a debug dose call in the smoke harness).
- [ ] **Step 5:** Commit: `feat: substance effect sources for the Plan 4 contract`.

### Task 5: Item doses, potency tooltips and device hints

**Files:**
- Modify the consumable item classes to dose through `SubstanceManager.current().forItem(...)` and `DoseEngine.applyDose`: `EdibleItem`, `DrinkableItem`, `ProxyDrinkableItem` (fluid lookup), `SmokeableItem`, `BongItem` (bong, smoking_pipe, rig: off-hand item, one use per click), `InjectableItem` (fixes FS 15.14), `CocainePowderItem`, and the `EdibleCompoundItem` registrations in `PSItems`. Fluids: `DrugFluid` doses via `forFluid(fluid, distillation)`, passing `AlcoholicFluid.DISTILLATION.get(stack)` for alcohol and 0 otherwise (ruling P3-R9).
- Make usable: `nic` (drink), `weed_extract` (eat), `ayahuasca` (drink, issue #2; remove it from the bong and pipe maps), `coffee_beans`, `dried_coca_leaves`, `salvia_leaves`, `kava_root` (eat), `dried_weed_leaf` and `cocaine_rock` (pipe and bong). Every row of FS 4.2 must work.
- Create: `substance/PotencyTooltip.java`: `static List<Component> lines(ItemStack stack, ItemStack offHand, SubstanceIndex index)`. Returns `Potency: <tier>` for doses, and for bong, smoking_pipe and rig the line `tooltip.orangesunshine.device_hint` ("Hold something to smoke in your off hand"). No numbers.
- Modify: `platform/ClientHelper.java` add `void addTooltipListener(TooltipListener listener)` (`@FunctionalInterface TooltipListener { void append(ItemStack stack, List<Component> lines); }`). Fabric: `ItemTooltipCallback.EVENT`. NeoForge: `ItemTooltipEvent`.
- Modify: `BongItem`: using it with an empty or unsupported off hand shows the device hint on the action bar.
- Modify: `BongItem` and the rig (FS 16.5, owner 2026-12-03): a water-charge data component (`orangesunshine:water_charges`, int). Using the item on a water source fills it to `bong_water_uses` (config, default 8) like a glass bottle (fill sound, `GameEvent.FLUID_PICKUP`); `bong_fill` / `rig_fill` also fill it. Each rip or dab uses one charge; at 0 it cannot be used and shows the device hint. The item definition selects `filled_bong` / `filled_rig` while charges > 0 (a `minecraft:condition` on a custom property or `minecraft:has_component` style check). Tests: `bongFillsFromWaterAndEmptiesAfterConfiguredUses`, `emptyBongCannotBeSmoked`.
- Modify: `assets/orangesunshine/lang/en_us.json`: potency and hint keys.
- Port: the Plan 1b tests that read the legacy dose API. They are the consumables test `RegistryCoverageTests.everyConsumableAppliesItsSubstance` (reads `EdibleItem.getDrugInfluence`, `SmokeableItem.getDrugInfluences`, `BongItem.consumables` and `DrugFluid.getDrugInfluencesPerLiter`), `CommandTests` (`/drug set|add|lock|get`, reads `SimpleDrug.getDesiredValue`) and `PlaytestDrugs` (`Tier` holds the legacy values 0 to 1 for `/drug set`, `State` reads `SimpleDrug.getDesiredValue`). Both client drivers use `PlaytestDrugs`: the Fabric client playtests in `fabric/src/gametest` and the NeoForge `ClientTestDriver`. Port each one that this task's change breaks in this task, with every check as strong as before on the new dose state. Do not skip or weaken them.
- Test: GameTests.

**Interfaces:**
- Consumes: `SubstanceIndex.forItem/forFluid`, `DoseEngine.applyDose`.
- Produces: `PotencyTooltip.lines(...)`.

- [ ] **Step 1: Write the failing tests.**

```java
static void everyFeatureSpecDoseItemDoses(GameTestHelper h) { /* for each source item in every substance file that is registered: mock player, give the item (and device in main hand when "via" is set), call the item's use/finishUsingItem; assert that substance's units increased by the tier's units. Items of Tasks 9, 11 and 12 are skipped until registered; Task 17 makes an unregistered source a failure. */ }
static void threeBongRipsAreCommon(GameTestHelper h) { /* bong main hand, dried_weed_bud off hand, use 3 times; assert cannabis tier COMMON */ }
static void bottleIsHeavy(GameTestHelper h) { /* drink lsd_bottle; assert lsd tier HEAVY */ }
static void ayahuascaIsDrinkable(GameTestHelper h) { /* finishUsingItem on ayahuasca; assert ayahuasca units > 0; BongItem rejects ayahuasca */ }
static void potencyTooltipHasNoNumbers(GameTestHelper h) { /* for every dose item: lines(...) contains the tier key; no line text contains a digit */ }
static void emptyBongShowsHint(GameTestHelper h) { /* use bong with empty off hand; assert the player received the hint action-bar message and no dose */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the verification command. Expected: all pass.
- [ ] **Step 5:** Commit: `feat: item doses, potency tooltips and smoking device hints`.

### Task 6: Tolerance, interactions, overdose, antidotes and counterfeit pills

**Files:**
- Create: `substance/ToleranceModel.java` (pure): `static float afterDose(float tolerance, float gain, float units)`, `static float decay(float tolerance, float halfLifeTicks, int ticks)`, clamped to -0.3 and 0.9. Cross-tolerance: half the gain to the other members of `tolerance.group` and to every substance whose `receivesFrom` names that group.
- Create: `substance/InteractionResolver.java` (pure): `static Optional<RiskLevel> risk(Substance a, Substance b)`, which checks both sides' `interactions` against ids and `#group` entries and returns the higher level.
- Create: `substance/ConsequenceTicker.java`: `static void tick(ServerPlayer player, SubstanceState state, SubstanceIndex index, SubstanceConfig cfg)`. Applies FS 4.5 (Caution, Unsafe, Dangerous effects, damage intervals, damage type per pair) and FS 4.6 (overdose lines and damage types, `in_sleep` for sleeping at heavy depressant tier). It keeps a per-player `ConsequenceState` (timed contributions) that `SubstanceServerSource` and `SubstanceClientSource` write into the `EffectSink`: `physical/nausea` and `cognitive/anxiety` (an alias of `physical/increased_heart_rate`). It applies Slowness as a vanilla mob effect. The FS 4.5 Unsafe vomit is a direct `Stomach` vomit request once per minute from `ConsequenceTicker` (Plan 3 owns it), not a nausea level. FS strong-tier vomiting comes from each listed substance's `physical/nausea` entry reaching at least 0.8 at the strong tier, so the Plan 4 library trigger (Task 16, chance 0.0005 per tick above 0.8) fires. Apart from the Unsafe request, `ConsequenceTicker` does not trigger vomiting itself.
- Modify: `item/PSDataComponents.java`: `DataComponentType<PillContents> PILL_CONTENTS` (`enum PillContents { GENUINE, UNKNOWN, FENTANYL }`) and `DataComponentType<Boolean> PILL_CONTENTS_KNOWN`.
- Modify: `DrugClearItem`: `naloxone` sets every `opioid` group substance to 0 units and applies withdrawal (600 ticks of nausea and anxiety at 0.6). `furosemide` calls a new `Stomach.flushPending()`.
- Implement the PERC-30 rules of FS 4.7: roll `UNKNOWN` at use with `counterfeitLaceChance`; `FENTANYL` always laces; after a laced use send `message.orangesunshine.perc_30_laced` and set `PILL_CONTENTS_KNOWN` on the rest of the stack. Before the first use the tooltip is identical for all three values.
- Implement the smoker's cough (FS judgment call 20) behind `smokersCough`.
- Implement the craving mechanic for `cognitive/compulsive_redosing` (FS 4.10). The library omits it as a module, so Plan 3 owns it: a hint message and a HUD icon when a dose wears off.
- Classic psychedelics (FS judgment call 23, ruling R24) have no `overdose` entry, so they never take overdose damage. Their heavy tier only raises intensities and the bad-trip effects. 25B-NBOMe keeps its damage overdose. Its `physical/seizure` is decided (see the seizure rule below).
- Create: `substance/SeizureTrigger.java`: `static boolean shouldTrigger(Substance s, PotencyTier tier, boolean overdoseLineCrossed, long ticksSinceLast, float roll, SubstanceConfig cfg)` (pure) and `tick(ServerPlayer, SubstanceState, SubstanceIndex, SubstanceConfig)`. Seizure rule (FS judgment call 25): a substance whose FS 4.9 list includes `physical/seizure` (25b_nbome, methamphetamine, flakka, mdma, mda, pma, atropine) can trigger at heavy tier, or when its overdose line is crossed. Classic psychedelics never trigger (R24), and no benzodiazepine withdrawal is modelled. Roll once per second with `balancing.seizure.chancePerSecond` (default 0.04), then a cooldown `balancing.seizure.cooldownTicks` (default 2400). A trigger sets `physical/seizure` to 1.0 for `balancing.seizure.collapseTicks` (default 100), then 200 ticks of slowness and `physical/nausea` at 0.6 (dazed). It deals no damage. `SubstanceConfig` holds the three `balancing.seizure` values (added to FS 13 with a note to the owner).
- Test: `SeizureTriggerTest.java` (JUnit) and GameTest `seizureTriggersAtHeavyFlakka`.
- `Stomach.java` is also edited by Plan 4 Task 16 (appetite and nausea vomit trigger). This task only adds `flushPending()`. Land this task first and keep the two changes in separate methods.
- Test: `ToleranceModelTest.java`, `InteractionResolverTest.java` (JUnit), GameTests.

**Interfaces:**
- Consumes: `SubstanceState`, `Substance.tolerance/interactions/overdose`.
- Produces: `PSDataComponents.PILL_CONTENTS`, `PSDataComponents.PILL_CONTENTS_KNOWN`.

- [ ] **Step 1: Write the failing tests.**

```java
@Test void toleranceHalvesInHalfLife() { assertEquals(0.3f, ToleranceModel.decay(0.6f, 1000f, 1000), 1e-4); }
@Test void reverseToleranceFloor() { float t = 0; for (int i = 0; i < 20; i++) t = ToleranceModel.afterDose(t, -0.05f, 3f); assertEquals(-0.3f, t, 1e-4); }
@Test void alcoholAndOpioidAreDangerous() { assertEquals(DANGEROUS, InteractionResolver.risk(alcohol(), morphine()).orElseThrow()); }
@Test void seizureOnlyForListedSubstancesAtHeavy() { assertTrue(SeizureTrigger.shouldTrigger(flakka(), HEAVY, false, 9999, 0f, cfg())); assertFalse(SeizureTrigger.shouldTrigger(flakka(), COMMON, false, 9999, 0f, cfg())); assertFalse(SeizureTrigger.shouldTrigger(lsd(), HEAVY, false, 9999, 0f, cfg())); }
@Test void seizureRespectsCooldown() { assertFalse(SeizureTrigger.shouldTrigger(flakka(), HEAVY, false, 100, 0f, cfg())); }
@Test void nicotineHasNoInteractions() { assertTrue(InteractionResolver.risk(nicotine(), cocaine()).isEmpty()); }
```

```java
static void crossToleranceReducesMushrooms(GameTestHelper h) { /* dose lsd common, finish timeline; dose psilocybin common; assert psilocybin effective units < 3 */ }
static void dangerousPairDealsRespiratoryDamage(GameTestHelper h) { /* alcohol strong + morphine strong on a mock player; tick 100 via engine loop; assert health dropped and last damage type is respiratory_failure */ }
static void opioidOverdoseLine(GameTestHelper h) { /* morphine 15 units: damage respiratory_failure; 14 units: none */ }
static void classicPsychedelicsNeverDealOverdoseDamage(GameTestHelper h) { /* for lsd, ald52, psilocybin, mescaline, lsa, dmt, 5_meo_dmt, two_cb: no overdose entry in the substance file; 30 units for 200 ticks: health unchanged */ }
static void drugWearOffShowsCraving(GameTestHelper h) { /* dose cocaine, run the timeline to its end; assert the craving hint message and HUD icon flag */ }
static void seizureTriggersAtHeavyFlakka(GameTestHelper h) { /* config chancePerSecond 1.0; dose flakka at heavy; tick 40; assert effect source physical/seizure = 1.0, then seizure back to 0 after collapseTicks and slowness plus nausea present; assert a second trigger inside cooldownTicks does not fire; assert lsd at heavy never triggers */ }
static void naloxoneClearsOpioids(GameTestHelper h) { /* dose heroin and morphine; inject naloxone; assert both 0 units and nausea present */ }
static void furosemideFlushesStomach(GameTestHelper h) { /* eat an oral dose during its delay; inject furosemide; tick; assert no units */ }
static void lacedPerc30RevealsOnlyAfterUse(GameTestHelper h) { /* stack of 3 FENTANYL perc_30: tooltip equals genuine tooltip; use one: fentanyl units > 0, remaining stack has PILL_CONTENTS_KNOWN */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the verification command. Expected: all pass.
- [ ] **Step 5:** Commit: `feat: tolerance, interactions, overdose, antidotes and counterfeit pills`.

### Task 7: Recipe bug fixes and the three-input mixing table

**Files:**
- Modify: `test/MachineTests.java` (`RECIPE_MACHINES` and `recipeCase`).
- Modify: `recipe/SmeltingFluidRecipe.java` and `recipe/FluidAwareShapelessRecipe.java`: replace the `Ingredient.of(Stream.of())` sentinel with `Optional<Ingredient>` and fluid-only matching (FS 15.5). Restore `fluids/hot_coffee` from `docs/parked-recipes`.
- Modify: `recipe/FillRecepticalRecipe.java`: match only an empty container or one with the same fluid (FS 15.7).
- Modify: `block/BarrelBlock.java` (RC-25, owner decision 2026-12-04): a barrel always places facing sideways (the horizontal direction opposite the player), never `up` or `down`, also when the player looks straight down. Add GameTest `barrelPlacedLookingDownFacesSideways` (place with the player looking down, assert a horizontal `facing` and that a right-click opens the barrel screen). Remove the RC-25 rows and keys per the Known gaps constraint.
- Modify: `fluids/holder_with_cocaine.json` receptical to a new tag `#orangesunshine:cocaine_recepticals` without `syringe`; clear `SHADOWED_CRAFTING_RECIPES` (FS 15.1).
- Modify: `recipe/MixingTableRecipe.java` to `implements Recipe<MachineInput>` with an unordered full match of 1 to 3 ingredients, and `block/entity/MixingTableBlockEntity.java` plus its menu to 3 input slots and 1 output (FS 15.6). `MachineInput` comes from Task 8; create it here: `record MachineInput(List<ItemStack> items) implements RecipeInput`.
- Test: GameTests.

**Interfaces:**
- Produces: `recipe/MachineInput.java`; `MixingTableRecipe.matches(MachineInput, Level)`.

- [ ] **Step 0: Plan 1b machine harness first (final review, triage 4 to 6).** This is the first task that changes machine behavior, so fix three gaps of Plan 1b `MachineTests` before the machine work. Then run the verification command. Expected: all pass, with the same known gaps.
  1. Tick budget: at test start, add up the tick budget of every case and fail with the list of cases when the sum exceeds `PSGameTests.MACHINE_MAX_TICKS` (or log the progress of each case). An overflow now ends in a bare GameTest timeout without a problem list or known-gap record. The RC-16 fix turns about 28 refused fluid stages into running cases, and Tasks 8 and 9 add machines.
  2. Stage durations: the fluid skip-ahead (`FluidCase.beforeTick`) asserts `getTimeNeeded() == stage.time()` before it skips. Without it the fluid cases cannot verify the barrel and distillery durations that the RC-16 fix changes.
  3. Machine grouping: `MachineTests.machineBlocks` groups blocks by the exact class of their block entity (`getClass()`). A machine whose block entity subclasses an existing one gets no case and no failure. Group by type, or fail for every mod block entity class without a case, so every new machine block fails until it has a case, as the `MachineTests` Javadoc says.

- [ ] **Step 1: Write the failing tests.**

```java
static void fluidOnlyRecipeLoadsAndMatches(GameTestHelper h) { /* hot_coffee loads; a filled container of coffee matches; an empty container does not */ }
static void fillDoesNotReplaceOtherFluid(GameTestHelper h) { /* glass bottle holding beer + coffee fill inputs: no recipe matches */ }
static void cocaineFillRecipeReachable(GameTestHelper h) { /* the fill recipe's own grid returns holder_with_cocaine; the syringe grid returns cocaine_syringe */ }
static void mixingNeedsAllIngredients(GameTestHelper h) { /* de_ionized_water alone matches nothing; de_ionized_water + vinegar gives eth_hcl in any slot order */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement. Update `EXPECTED_RECIPE_COUNT` (+1).
- [ ] **Step 4:** Run the verification command. Expected: all pass, including `customCraftingRecipesMatchOwnInputs`.
- [ ] **Step 5:** Commit: `fix: fluid recipe crash path, fill overwrite, shadowed cocaine fill and mixing table matching`.

### Task 8: Restored machines (fridge, compound extractor, compound compressor) and parked recipes

**Files:**
- Fix RC-10 (drying table ignores `cookingTime`), RC-11 (drying table hopper faces), RC-12 (mortar and mixing table hopper pull), RC-14 (mash tub hopper accepts only containers), RC-15 (mash tub does not save its stew), RC-16 (alcohol DISTILL and MATURE stages), RC-17 (acetification stage ends at fermentation 0), RC-18 (slurry never hardens into dirt). (remove its KNOWN_GAPS keys per the Known gaps constraint).
- Modify: `test/MachineTests.java` (`RECIPE_MACHINES` and `recipeCase`).
- Create: `block/entity/ProcessingMachineBlockEntity.java` (abstract): `inputSlots` (constructor argument), 1 output slot, `WorldlyContainer` (inputs from top and sides, output from below), saved progress, early return when no recipe matches, `static void serverTick(Level, BlockPos, BlockState, ProcessingMachineBlockEntity)`, drops all contents when the block is removed.
- Create: `recipe/MachineRecipe.java`: `record`-style recipe with `List<Ingredient> ingredients`, `ItemStack result` (same result codec as `DryingRecipe`), `int processingTime`; `matches(MachineInput, Level)` is the FS 8 rule (every ingredient present in any slot, no unrelated items). `MachineRecipe.Serializer(int defaultTicks)`.
- Modify: `recipe/PSRecipes.java`: types and serializers `fridge`, `compound_extractor`, `compound_compressor` (default 1000 ticks).
- Create: `FridgeBlockEntity`, `CompoundExtractorBlockEntity`, `CompoundCompressorBlockEntity` (9 inputs), their blocks become `BaseEntityBlock`s; `screen/ProcessingMachineMenu.java` (slot count from the block entity); register menu types in `PSScreenHandlers`; screens through `Services.client().registerMenuScreen`. Use the L16 GUI textures if they exist under `assets/orangesunshine/textures/gui/`, else a placeholder (Plan 5 draws the art).
- Move and convert: the 23 parked machine recipes of FS 9.2 from `docs/parked-recipes/orangesunshine/recipe/` into `common/src/main/resources/data/orangesunshine/recipe/<machine>/<name>.json` in the new format (ids from FS 9.2; `drying_table_crafting` becomes `drying`). Add the new fridge, compound extractor and compound compressor recipes of FS 9.2 that use only existing items (L12 opium fridge chain, `compound_extractor/psilocybin` waits for Task 10). Delete the moved files from `docs/parked-recipes` and update its README.
- Test: GameTests.

**Interfaces:**
- Consumes: `MachineInput` (Task 7).
- Produces: `ProcessingMachineBlockEntity`, `MachineRecipe`, `MachineRecipe.Serializer`, `PSRecipes.FRIDGE_TYPE`, `COMPOUND_EXTRACTOR_TYPE`, `COMPOUND_COMPRESSOR_TYPE`, `ProcessingMachineMenu`.

- [ ] **Step 1: Write the failing tests.**

```java
static void fridgeProcessesBarkSolution(GameTestHelper h) { /* place fridge, insert bark_solution_3, call serverTick 1000 times; assert output bark_solution_4 and input empty */ }
static void extractorProcessesWeedExtract(GameTestHelper h) { /* dried_weed_bud -> weed_extract */ }
static void compressorProcessesLsdBottle(GameTestHelper h) { /* diethylamine + lysergic_acid in slots 4 and 0 -> lsd_bottle */ }
static void machineRejectsExtraItems(GameTestHelper h) { /* dried_weed_bud + dirt: no progress after 1000 ticks */ }
static void idleMachineDoesNoWork(GameTestHelper h) { /* empty machine: serverTick does not mark the chunk dirty or change progress */ }
static void brokenMachineDropsContents(GameTestHelper h) { /* 3 inputs, partial progress, destroyBlock; assert the 3 input stacks and the machine item drop, nothing else */ }
static void parkedRecipesAllRestored(GameTestHelper h) { /* every FS 9.2 id with type fridge, compound_extractor or compound_compressor is loaded */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement. Update `EXPECTED_RECIPE_COUNT` (+26, 173).
- [ ] **Step 4:** Run the verification command. Expected: all pass. Plan 1b `everyMachineProcessesOneRecipe` and the hopper and reload tests include the three machines and pass.
- [ ] **Step 5:** Commit: `feat: restore fridge, compound extractor and compound compressor with menus and recipes`.

### Task 9: Bunsen burner and tray machines

**Files:**
- Modify: `test/MachineTests.java` (`RECIPE_MACHINES` and `recipeCase`).
- Create: `BunsenBurnerBlockEntity` (2 inputs) and `TrayBlockEntity` (1 input), both `ProcessingMachineBlockEntity`; make the blocks entity blocks; menus and screens as in Task 8.
- Modify: `PSRecipes`: types and serializers `bunsen_burner` (default 400 ticks) and `tray` (default 600 ticks), both `MachineRecipe.Serializer`.
- Recipes: `bunsen_burner/shard_slurry` and `tray/crystal_meth` (FS 9.2). Register their items `glassmelt_base`, `shard_slurry` and `crystal_meth` in `PSItems` now as plain items. Add `glassmelt_base` to OBTAINABLE KNOWN_GAPS until Task 11. Task 11 adds the rest of the meth chain and makes `crystal_meth` a dose item.
- Test: GameTests.

**Interfaces:**
- Produces: `PSRecipes.BUNSEN_BURNER_TYPE`, `PSRecipes.TRAY_TYPE`.

- [ ] **Step 1: Write the failing tests.**

```java
static void bunsenBurnerProcessesOneRecipe(GameTestHelper h) { /* glassmelt_base -> shard_slurry after 400 serverTick calls */ }
static void trayProcessesOneRecipe(GameTestHelper h) { /* shard_slurry -> crystal_meth after 600 calls */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement. Update `EXPECTED_RECIPE_COUNT` (+2).
- [ ] **Step 4:** Run the verification command. Expected: all pass, and `brokenMachineDropsContents` covers both new machines.
- [ ] **Step 5:** Commit: `feat: bunsen burner and tray processing machines`.

### Task 10: Restored crops and items, every item has a use

**Files:**
- Blocks and items (FS 6 and 7): `red_shrooms` and `brown_shrooms` crop blocks (placeable by their item, edible like sweet berries), `peyote_plant` with `peyote_seeds`, `peyote` as a food item, `ayahuasca` vine block with block item `ayahuasca_block`, `rye_crop` with `rye` and `rye_seed`, `mushroom_cubensis` block and item, `psilocybin` item, the wild `kava_plant` block (drops `kava_root`, a kava dose item, FS 6 and 7, ruling R24). Use the 1.12.2 and 1.16.5 textures named in the inventory; placeholders where none exist.
- Mechanics: breaking mature wheat or rye drops `ergorot_infected_wheat` with `ergotDropChance`; shears on a vanilla poppy gives `cut_poppy` and a glass bottle on a mature `cut_poppy` gives `opium_bottle_0` (L16 mechanic, add if R lacks it); shears on a mature San Pedro gives `san_pedro_plant`.
- Recipes (FS 9.2): `weed_seeds`, `rye_seed`, `compound_extractor/psilocybin`, the changed `ayahuasca` recipe, the rolling paper changes, the shroom drying recipes, `peyote_seeds`, `bottle` (output 1), and the FS 2 judgment call 12 recipes (`lysergic_acid_from_ergopeptines`, `mixing/dissolved_ergopeptines_acid`, `gunpowder_from_sulfur`, `leather_from_salt`, `purple_glass_from_manganese`), and the new recipes `juniper_hanging_sign` and `stripped_juniper_wood` (new, missing on R). Tag `#orangesunshine:mash_grains` (wheat, rye) in `mash_table_with_wheat`.
- Tags: remove `"required": false` from `tags/item/drugs/shrooms.json` (FS 15.10). Compost values for `tomato_leaf` and `vomit`.
- Test: GameTests.

**Interfaces:**
- Produces: `PSBlocks.RED_SHROOMS`, `BROWN_SHROOMS`, `PEYOTE_PLANT`, `AYAHUASCA`, `RYE_CROP`, `MUSHROOM_CUBENSIS`, `KAVA_PLANT`; `PSItems.PEYOTE_SEEDS`, `RYE`, `RYE_SEED`, `PSILOCYBIN`, `KAVA_ROOT`.

- [ ] **Step 1: Write the failing tests.**

```java
static void shroomsTagResolvesBothItems(GameTestHelper h) { /* tag drugs/shrooms contains RED_SHROOMS and BROWN_SHROOMS and the JSON has no "required" field */ }
static void peyoteSeedsPlacePeyotePlant(GameTestHelper h) { /* use peyote_seeds on sand: block is PEYOTE_PLANT */ }
static void kavaPlantDropsRoot(GameTestHelper h) { /* break kava_plant; assert kava_root dropped; eating kava_root gives kava tier LIGHT */ }
static void matureWheatCanDropErgot(GameTestHelper h) { /* config ergotDropChance 1.0; break mature wheat; assert ergorot_infected_wheat dropped */ }
static void everyItemHasAUse(GameTestHelper h) { /* for every orangesunshine item: it is a dose source, a recipe ingredient, a BlockItem, a tool or container in the FS 6 manual-use list, or compostable; collect failures; assert empty */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement. Update `EXPECTED_RECIPE_COUNT` (+14, 189).
- [ ] **Step 4:** Run the verification command. Expected: all pass.
- [ ] **Step 5:** Commit: `feat: restore shrooms, peyote seeds, ayahuasca vine, rye, cubensis and wild kava; give every item a use`.

### Task 11: Synthetic chains, shared materials and prescription items

**Files:**
- Items (FS 6, FS 5.2): `psych_dust`, `sunshine_spirit`, `rift_salt`, `void_paste`, `fentanyl_powder`, `angel_wash`, `wet_joint`, `angel_dust`, `bitter_ink`, `nbome_blotter`, `fizz_grit`, `flakka_gravel`, `shade_oil`, `black_tar`, `rose_dust`, `pill_binder`, `perc_30`, `oxycodone`, `valium`, `xanax`, `steroids` (and the three meth items from Task 9). `nbome_blotter` (display name `25B Blotter`) tooltip: `Bitter. Numbs the tongue.` New dose items use the Task 5 item class that matches their FS 4.2 route.
- Recipes: every row of FS 9.2 marked "new (shared)", "new (meth)", "new (fentanyl)", "new (PCP)", "new (25B-NBOMe)", "new (flakka)", "new (heroin)", "new (2C-B)", "new (pill press)", "new (counterfeit)" and "new (genuine press)", except the rows that also say "blotter sheets" (Task 12) and except the 2 meth rows of Task 9. Mixing recipes use the third input from FS judgment call 1 (ruled R24): glass pane for meth, feather for PCP.
- Mechanic: `RealityRiftEntity` drops `rift_salt` with `riftSaltDropChance` when it finishes closing (the `discard()` at the end of the closing phase).
- Substance files: confirm the new items appear as sources in the Task 2 JSON (they were written there from FS 4.2).
- Test: GameTests.

**Interfaces:**
- Consumes: `MachineRecipe` types (Tasks 8, 9), `PSDataComponents.PILL_CONTENTS` (Task 6).

- [ ] **Step 1: Write the failing tests.**

```java
static void everySyntheticChainCompletes(GameTestHelper h) { /* for each FS 5.2 chain: start from its raw inputs, run each step through its recipe type (RecipeManager lookup with MachineInput or CraftingInput), assert the final product item */ }
static void glassmeltAndAngelWashDiffer(GameTestHelper h) { /* psych_dust + sunshine_spirit alone matches neither; with glass pane -> glassmelt_base; with feather -> angel_wash */ }
static void pressedFentanylPillIsLaced(GameTestHelper h) { /* compressor recipe perc_30_laced result has PILL_CONTENTS FENTANYL; genuine press has none */ }
static void closingRiftDropsSalt(GameTestHelper h) { /* riftSaltDropChance 1.0; spawn rift, set closing, tick until discarded; assert rift_salt item entity */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement. Update `EXPECTED_RECIPE_COUNT` (+21, 210).
- [ ] **Step 4:** Run the verification command. Expected: all pass.
- [ ] **Step 5:** Commit: `feat: approved synthetic chains, shared materials and prescription items`.

### Task 12: Blotter sheets

FS 6.1 holds the rules (owner addition 2026-12-03). Tabs tear off with sneak + use. No crafting recipe tears tabs.

**Files:**
- Modify: `item/PSDataComponents.java`: add `DataComponentType<Integer> BLOTTER_TABS` (`orangesunshine:blotter_tabs`, codec `ExtraCodecs.intRange(0, 16)`, stream codec `ByteBufCodecs.VAR_INT`).
- Create: `item/BlotterTabs.java` (no Minecraft imports, so JUnit can load it): `static final int FULL = 16`; `static String modelSuffix(int tabsLeft)` returns `_tabs_<tabsLeft>` for 1 to 16 (owner: one visible tab square per use) and throws for values outside 1 to 16. Tear order: bottom-right first, row by row right-to-left, bottom row upward.
- Create: `item/BlotterSheetItem.java`: `BlotterSheetItem(Item.Properties properties, Supplier<Item> tab)`; `static int tabs(ItemStack)`; `static void setTabs(ItemStack, int)` writes `BLOTTER_TABS` and `DataComponents.CUSTOM_MODEL_DATA` (floats `[tabs]`) together. `use`: when the player is sneaking, remove one tab and give one `tab` item (drop it at the player when the inventory is full); the last tab removes the sheet. Without sneak, send the action-bar hint and tear nothing.
- Modify: `item/PSItems.java`: `blotter_sheet` (plain item, stack 64); `lsd_blotter_sheet`, `orangesunshine_blotter_sheet` and `nbome_blotter_sheet` as `BlotterSheetItem` with tab items `lsd_blotter`, `orangesunshine_blotter` and `nbome_blotter`, stack size 1, default components `BLOTTER_TABS` 16 and `CUSTOM_MODEL_DATA` `[16]`, no `consumable` component.
- Create: `assets/orangesunshine/items/<sheet>.json` for the three printed sheets: `minecraft:range_dispatch` on `minecraft:custom_model_data` index 0 with thresholds 1 to 16 selecting `item/<sheet>_tabs_1` to `item/<sheet>_tabs_16`, fallback `_tabs_16`. Create the 48 per-tab models (16 per printed sheet), the `blotter_sheet` item definition and model, and the lang names and hint keys (`item.orangesunshine.blotter_sheet.tear_hint` = `Sneak and use to tear off a tab`, used on the action bar and as the sheet tooltip line). Use the art stream's sprites when they land, placeholders before.
- Recipes: the four FS 9.2 rows marked "blotter sheets" (`blotter_sheet`, `lsd_blotter_sheet`, `orangesunshine_blotter_sheet`, `nbome_blotter_sheet`).
- Test: `common/src/test/java/moriz/orangesunshine/item/BlotterSheetModelTest.java`, GameTests.

**Interfaces:**
- Consumes: `PSDataComponents` (Task 6), `nbome_blotter` (Task 11), the tab dose path through `EdibleItem` (Task 5).
- Produces: `PSDataComponents.BLOTTER_TABS`, `BlotterSheetItem.tabs/setTabs`, `BlotterTabs.modelSuffix`.

- [ ] **Step 1: Write the failing tests.**

```java
@Test void suffixPerTab() { assertEquals("_tabs_16", BlotterTabs.modelSuffix(16)); assertEquals("_tabs_15", BlotterTabs.modelSuffix(15)); assertEquals("_tabs_1", BlotterTabs.modelSuffix(1)); assertThrows(IllegalArgumentException.class, () -> BlotterTabs.modelSuffix(0)); }
@Test void itemModelThresholdsMatchStages() { /* for each printed sheet: parse assets/orangesunshine/items/<id>.json; for tabs 1..16 pick the entry with the highest threshold <= tabs; assert its model is orangesunshine:item/<id> + BlotterTabs.modelSuffix(tabs) */ }
```

```java
static void tearingTabLowersCount(GameTestHelper h) { /* sneaking mock player holds a new lsd_blotter_sheet; use; assert tabs(sheet) == 15 and the inventory holds 1 lsd_blotter */ }
static void sheetModelStageMatchesCount(GameTestHelper h) { /* tear 1, then 3 more, then 11 more tabs; assert CUSTOM_MODEL_DATA floats[0] == tabs (15, 12, 1) and the resolved model suffix is _tabs_15, _tabs_12, _tabs_1; tearing the last tab consumes the sheet */ }
static void lastTabRemovesSheet(GameTestHelper h) { /* setTabs(sheet, 1); tear; main hand empty; 1 tab given */ }
static void tabGivesCommonPotency(GameTestHelper h) { /* tear one tab from each printed sheet and eat it (finishUsingItem); assert lsd, ald52 and 25b_nbome tier COMMON */ }
static void sheetCannotBeEaten(GameTestHelper h) { /* printed sheet has no CONSUMABLE component; use without sneak leaves 16 tabs and doses nothing; SubstanceIndex.forItem(sheet, EMPTY) is empty */ }
static void fullInventoryDropsTab(GameTestHelper h) { /* fill the inventory; tear; assert an lsd_blotter item entity near the player and 15 tabs */ }
static void craftedSheetIsFull(GameTestHelper h) { /* result of recipe lsd_blotter_sheet has BLOTTER_TABS 16 */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement. Update `EXPECTED_RECIPE_COUNT` (+4).
- [ ] **Step 4:** Run the verification command. Expected: all pass.
- [ ] **Step 5:** Commit: `feat: perforated blotter sheets with tear-off tabs`.

### Task 13: Worldgen and loot

**Files:**
- Fix RC-3 (planted coffea drops nothing), RC-19 (coca drops no leaves when grown), RC-20 (grown hop drops no seeds), RC-21 (bone meal on morning glory), RC-4 (no `mineable/*` tag for `mortar_pestle` and `psych_ore`), RC-5 (`c:shears` tag for agave and nightshade), the village house template pool (`docs/parked-data/.../houses.json`) and the 12 parked advancements. (remove its KNOWN_GAPS keys per the Known gaps constraint).
- Worldgen data (FS 11): fill `tags/worldgen/biome/has_feature/juniper_tree.json`; add placed and configured features `psych_ore`, `ayahuasca_patch`, `red_shrooms_patch`, `brown_shrooms_patch`, `san_pedro_patch`, `mushroom_cubensis_patch`, `kava_patch` (jungle, sparse jungle and bamboo jungle, R24), with biome tags and `Services.worldgen().addFeature` calls in `PSWorldGen`, each behind its config toggle.
- Fix the tilled patches (FS 15.4): find the cause with a GameTest that places each `*_tilled_patch` configured feature on grass at a test origin and counts crops, then fix the crop block (`NATURAL` property or `canSurvive`).
- Loot (FS 7, 15.2, 15.9): tables for the 8 `BLOCKS_WITHOUT_LOOT_TABLE` blocks, `potted_morning_glory`, the 4 ores and the restored crops (restore the parked `ayahuasca`, `brown_shrooms` and `red_shrooms` tables. Keep the R29 ore tables and the Task 1 crop tables, and delete their parked copies); rewrite `san_pedro_plant`. Remove the 8 FS 15.9 entries from `BLOCKS_WITHOUT_LOOT_TABLE`. Keep `mash_tub_edge` and `placed_drink` (FS 7).
- Chest loot (FS 15.8): `GameplayRegistryHelper.injectLoot(ResourceKey<LootTable> target, ResourceKey<LootTable> nested, float weight)`. Fabric: `LootTableEvents.MODIFY` adds a pool with a `NestedLootTable` entry. NeoForge: `LootTableLoadEvent` adds the same pool. Inject the existing `orangesunshine:chests/*` tables and the new `orangesunshine:chests/pharmacy` (oxycodone, perc_30, valium, xanax, steroids) into the vanilla tables named in FS 11.
- Test: GameTests.

**Interfaces:**
- Produces: `GameplayRegistryHelper.injectLoot(...)` (used by Task 15 for books).

- [ ] **Step 1: Write the failing tests.**

```java
static void juniperTreeBiomeTagNotEmpty(GameTestHelper h) { /* biome tag has_feature/juniper_tree resolves to at least 1 biome */ }
static void tilledPatchPlacesCrops(GameTestHelper h) { /* for each of the 7 tilled patch features: place on a 16x16 grass test area with a fixed RandomSource; assert at least one crop block */ }
static void jungleHasKavaPatch(GameTestHelper h) { /* biome tag for kava_patch resolves to jungle, sparse jungle and bamboo jungle; placing the feature on grass gives at least one kava_plant; toggle balancing.worldGeneration.kava false skips it */ }
static void overworldHasPsychOre(GameTestHelper h) { /* like plainsHasSulfurOre, for psych_ore */ }
static void sanPedroLootHasNoDuplicatePools(GameTestHelper h) { /* loot table pools via LootTableAccessor: no two pools with equal conditions; age 15 drop includes seeds */ }
static void templeChestContainsModPool(GameTestHelper h) { /* vanilla chests/village/village_temple has a pool whose entry nests orangesunshine:chests/village/village_temple, and one nesting orangesunshine:chests/pharmacy */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the verification command. Expected: all pass, `allLootTablesLoad` with a 2-entry `BLOCKS_WITHOUT_LOOT_TABLE`.
- [ ] **Step 5:** Commit: `fix: juniper trees, tilled patches, psych ore and plant worldgen; block loot and chest loot injection`.

### Task 13b: Juniper boats (ruling P3-R33)

FS 6 gives `juniper_boat` and `juniper_chest_boat` the use "boat". No boat entity exists (RC-38).

**Files:**
- Modify: the mod's entity registration: entity types `orangesunshine:juniper_boat` (vanilla `Boat`) and `orangesunshine:juniper_chest_boat` (vanilla `ChestBoat`), each built like the vanilla wood boats of 1.21.11, dropping its own item.
- Modify: `item/PSItems.java`: `juniper_boat` and `juniper_chest_boat` become `BoatItem`s with these types.
- Client, both loaders: register the boat renderers and their model layers (`orangesunshine:boat/juniper`, `orangesunshine:chest_boat/juniper`) the way vanilla does for its wood boats. The textures `textures/entity/boat/juniper.png` and `textures/entity/chest_boat/juniper.png` exist. Use them.
- Remove RC-38 from `RestoredContentTests` KNOWN_GAPS and its `docs/playtest-findings.md` row.
- Test: GameTests.

**Interfaces:**
- Consumes: `PSItems.JUNIPER_BOAT`, `PSItems.JUNIPER_CHEST_BOAT` (existing items), `RestoredContentTests.EVERY_USE` (Task 10).
- Produces: the two entity types.

- [ ] **Step 1: Write the failing tests.**

```java
static void juniperBoatPlacesOnWater(GameTestHelper h) { /* mock player uses juniper_boat on a water block; one entity of type orangesunshine:juniper_boat exists; destroying it drops juniper_boat */ }
static void juniperChestBoatKeepsItsChest(GameTestHelper h) { /* place a juniper_chest_boat entity; put one item in slot 0 of its container; destroy it; juniper_chest_boat and the item drop */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the verification command. Expected: all pass, `every_item_has_use` with no RC-38 entry.
- [ ] **Step 5:** Commit: `feat: juniper boat and chest boat entities`.

### Task 13c: Restored advancements (rulings P3-R39, P3-R43)

The 12 advancements in `docs/parked-data/orangesunshine/advancement/` were parked because their triggers are not registered. `CustomEventCriterion`, `DrugEffectsChangedCriterion` and `MashingTubEventCriterion` in `advancement/` are empty stubs.

**Files:**
- Modify: the three criteria in `advancement/`: real `SimpleCriterionTrigger`s with codecs, registered as `orangesunshine:drug_effects_changed`, `orangesunshine:custom` and `orangesunshine:mashed_item` in `Registries.TRIGGER_TYPE` at registry time on both loaders (NeoForge: `EarlyRegistration`, not common setup). `advancement/PSCriteria.java` holds the instances.
- Fire the triggers: `drug_effects_changed` from the dose path every dose takes (`DoseEngine`); `custom` from the existing feed-a-villager and hangover call sites; `mashed_item` when a player's deposit makes the mash tub contents match a recipe (the stew starts), matching the output fluid only.
- Drink advancements match the drink type the item shows (`DrinkTypes`: wine, brandy, beer, mature beer, rum, basi), through a registered item sub-predicate or a custom trigger, not exact NBT.
- Restore the 12 advancements with current ids (FS 14). `all_drugs` keeps only the dose-able substances of its parked list (for example `coccaine` -> `cocaine`, `tobacco` -> `nicotine`) and drops the game-only states `warmth`, `zero`, `power` and `harmonium`. `wash_beer` names `orangesunshine:wheat_hop`. Remove the 12 files and their rows from `docs/parked-data`.
- Lang: rewrite every advancement title and description, the 12 restored ones and the live ones, to the content rule (no quantities, conditions or procedure text). Fix "distilery".
- Test: GameTests.

**Interfaces:**
- Consumes: `DoseEngine` (Task 3), `DrinkTypes`, `MashTubBlockEntity` (Task 8).
- Produces: the three registered triggers.

- [ ] **Step 1: Write the failing tests.**

```java
static void doseGrantsDrugEffectsAdvancement(GameTestHelper h) { /* joined mock player doses through DoseEngine; an advancement on drug_effects_changed is granted */ }
static void wineGrantsDrinkWine(GameTestHelper h) { /* drinking a matured wine (any maturation the item shows as wine) grants drink_wine; an unfermented grape juice does not */ }
static void mashDepositGrantsWashAdvancement(GameTestHelper h) { /* a player's deposit that starts a wheat_hop stew grants wash_beer */ }
static void feedingVillagerGrantsAdvancement(GameTestHelper h) { /* the feed-a-villager call site grants feed_a_villager */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the verification command. Expected: all pass, `allAdvancementsLoad` with the 12 restored advancements.
- [ ] **Step 5:** Commit: `feat: restore the parked advancements with working triggers`.

### Task 14: Villagers: ShmokeStackz, Dr. Fleur and the dealer

**Files:**
- Modify: `entity/PSTradeOffers.java`: professions `shmokestackz` (POI `drying_table`) and `dr_fleur` (POI `compound_extractor`, 1 ticket, range 1); move `drug_dealer` to POI `mixing_table`; add the trade lists of FS 10.1 through `addVillagerTrades` (both loaders); `maxUses` 10 and XP 20 for restored entries. Add the POIs to `minecraft:acquirable_job_site`.
- Alias: profession `shmoke_stackz` to `shmokestackz` (Task 1 table).
- Create: `client/render/entity/DrFleurModel.java` and `DrFleurLayer.java` (FS 10.2): sunflower head with seed disc and two petal rings past the head box, one eye that follows the nearest player through the head look and blinks every few seconds, lab coat, posed arms (thumbs up, blue clipboard). The layer hides the vanilla head, hat and arms when the profession is `dr_fleur`. Add `ClientHelper.addVillagerLayer(...)` (Fabric `LivingEntityFeatureRendererRegistrationCallback`, NeoForge `EntityRenderersEvent.AddLayers`). Texture from `entity/villager/profession/dr_fleur.png` reworked to the new UV layout; Plan 5 refines the art.
- Modify: `PSGameTests.drugDealerPoiMatchesDryingTables` becomes `drugDealerPoiIsMixingTable`.
- Test: GameTests; Plan 1b client suite screenshot.

**Interfaces:**
- Produces: `PSTradeOffers.SHMOKESTACKZ_PROFESSION`, `DR_FLEUR_PROFESSION`, their POI keys.

- [ ] **Step 1: Write the failing tests.**

```java
static void shmokestackzPoiIsDryingTable(GameTestHelper h) { /* PoiTypes.forState(DRYING_TABLE default state) is SHMOKESTACKZ_POI */ }
static void drFleurPoiIsCompoundExtractor(GameTestHelper h) { /* same for COMPOUND_EXTRACTOR */ }
static void drugDealerPoiIsMixingTable(GameTestHelper h) { /* same for MIXING_TABLE */ }
static void drFleurSellsPrescriptions(GameTestHelper h) { /* trade listings of levels 2 to 4 produce valium, xanax, oxycodone, perc_30 (no PILL_CONTENTS), steroids */ }
static void dealerSellsCounterfeitPerc30(GameTestHelper h) { /* dealer level 4 listing for perc_30 has PILL_CONTENTS UNKNOWN */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the verification command. Then add a Dr. Fleur villager screenshot `villager_dr_fleur` to `SingleplayerPlaytest` (Plan 1b Task 4) and the NeoForge client driver (Plan 1b Task 5), and run both client suites. Expected: GameTests pass; `build/playtest/fabric-client-sp/villager_dr_fleur.png` and the NeoForge copy show the sunflower head.
- [ ] **Step 5:** Commit: `feat: ShmokeStackz and Dr. Fleur villagers, dealer on the mixing table`.

### Task 15: How-to books and the content-rule check

**Files:**
- Fix RC-1 (the remaining `overrides` items), RC-26 (art batch 2 models), RC-27 (art batch 3 models), RC-30 (4 missing drug sound events) and RC-32 (untranslated item tag keys). (remove its KNOWN_GAPS keys per the Known gaps constraint).
- Create: `item/HowToBooks.java`: `static ItemStack create(String key)` returns a `minecraft:written_book` with `WrittenBookContent` (title `book.orangesunshine.how_to.<key>.title`, author `Orange Sunshine`, generation original, translatable pages `book.orangesunshine.how_to.<key>.page.<n>`). `static List<String> KEYS` = the 15 keys of FS 12.
- Create: loot tables `orangesunshine:books/how_to_<key>` (`set_book_cover`, `set_written_book_pages` with translatable components), injected into the chests named in FS 12 through `injectLoot`.
- Modify: dealer level 4 and 5 trades (FS 10.1) to sell `HowToBooks.create(key)` for emeralds plus a book.
- Modify: `en_us.json`: titles and pages. Pages are steps in the form "inputs + machine -> output" from FS 5, in item display names. No counts, temperatures, times or conditions.
- Create: `common/src/test/java/moriz/orangesunshine/data/ContentRuleTest.java`.
- Test: JUnit and GameTests.

**Interfaces:**
- Consumes: `GameplayRegistryHelper.injectLoot` (Task 13).

- [ ] **Step 1: Write the failing tests.**

```java
@Test void bookPagesContainNoAmounts() { /* every en_us value whose key starts with book.orangesunshine.how_to. must not match (?i)\d|°|\b(minutes?|hours?|seconds?|grams?|mg|ml|litres?|liters?|degrees|celsius|fahrenheit|heat to|boil|until)\b */ }
@Test void tooltipsContainNoAmounts() { /* same regex for keys starting with tooltip.orangesunshine. */ }
@Test void fifteenBooks() { assertEquals(15, HowToBooks.KEYS.size()); }
```

```java
static void howToBookHasTitleAndPages(GameTestHelper h) { /* create("lsd"): WRITTEN_BOOK_CONTENT present, title key matches, at least 2 pages */ }
static void dealerSellsHowToBooks(GameTestHelper h) { /* level 5 listings include a written book */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the verification command. Expected: all pass.
- [ ] **Step 5:** Commit: `feat: how-to books in loot and dealer trades, with a content-rule test`.

### Task 16: Commands and config

**Files:**
- Modify: `command/PSCommands.java` (or the drug command class): `/drug <targets> dose <substance> <tier>`, `get [substance]`, `clear [substance]`, `tolerance <substance> <value>` (FS 13). The substance argument suggests ids and accepts aliases. Keep `lock`, `set`, `add` for game-only states; `set` on a substance doses the nearest tier.
- Check: `config/PSConfig.java` matches FS 13. Task 1 removed `ironDryingTableTickDuration` and `disableMolotovs`, Task 3 added `balancing.substances` and Task 13 added the worldgen toggles of FS 11. This task proves that an old config file with the removed keys still loads.
- Modify: lang keys `commands.drug.*`.
- Port: the Plan 1b tests that read the legacy command API. They are `CommandTests` (`drug_set_add_lock_unlock` and `drug_commands_reject_bad_input` run `/drug set|add|lock|get` and read `SimpleDrug.getDesiredValue`) and `PlaytestDrugs` (`setCommand`, `setAllCommand` and the legacy `Tier` values 0 to 1). Both client drivers use `PlaytestDrugs`: the Fabric client playtests in `fabric/src/gametest` and the NeoForge `ClientTestDriver`. Port them in this task, with every check as strong as before. Keep what Task 5 already ported. Do not skip or weaken them.
- Test: JUnit and GameTests.

- [ ] **Step 0: RC-22 known gaps (Plan 1b final review, triage 3).** The Plan 1b final fix wave narrowed the NeoForge RC-22 known gaps in `CommandTests`: only the RC-22 exception text (`CommandTests.RC_22_EXCEPTION`, NeoForge refuses an `Identifier` as a translatable argument) gives `<case>/threw`, and any other exception is `<case>/threw_other`, which is never a known gap. When this task fixes RC-22, remove the `lock/threw`, `unlock/threw` and `unknown_drug/*/threw` keys from the NeoForge lists in the same commit (Global Constraints, known gaps). Without the throw, the NeoForge run reaches the RC-23 and RC-24 checks as the Fabric run does: fix those findings in this task too, or give the NeoForge lists the same RC-23 and RC-24 keys as Fabric. Update RC-22 to RC-24 in `docs/playtest-findings.md`.

- [ ] **Step 1: Write the failing tests.**

```java
@Test void oldConfigWithRemovedKeysLoads(@TempDir Path dir) { /* write a config holding disableMolotovs; load; assert defaults for substances and no exception */ }
```

```java
static void drugDoseCommandAppliesTier(GameTestHelper h) { /* run "drug @p dose lsd heavy" as op source on a mock player; assert lsd tier HEAVY */ }
static void drugCommandAcceptsAlias(GameTestHelper h) { /* "drug @p dose coccaine light" doses cocaine */ }
static void drugToleranceCommandSetsValue(GameTestHelper h) { /* tolerance lsd 0.5 then get: 0.5 */ }
```

- [ ] **Step 2:** Run the verification command. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the verification command. Expected: all pass, and `drugCommandRegistered` still passes.
- [ ] **Step 5:** Commit: `feat: substance commands and balancing config`.

### Task 17: Coverage close-out

**Files:**
- Modify: Plan 1b `everyItemObtainable`: empty every Plan 3 KNOWN_GAPS list. Keep the five entries of `RegistryCoverageTests.SOURCES_OUTSIDE_SIMULATION`: the two lattice states `morning_glory_lattice` and `wine_grape_lattice` (creative-only, reason from FS 6), and `vomit`, `bag_o_vomit` and `fruiting_juniper_leaves`, whose sources exist (vomiting, juniper leaves that fruit by random tick) but are not simulated. The list is exact, so remove an entry only in a change that adds a simulation of its source.
- Modify: Plan 1b `everyItemObtainable` to a fixed point (final review M4 and triage 8). An item counts as obtainable only when one of its sources has all inputs obtainable. Seed the mod fluids from their real sources (machines, fill recipes), and count a `filled_*` container only for a fluid that is obtainable. Today the test checks one hop: a recipe output counts even when an input has no source, and every filled container counts for every mod fluid.
- Modify: `PSGameTests.EXPECTED_RECIPE_COUNT` to 214.
- Create: `PSGameTests.everySubstanceSourceItemIsRegistered`: every `item` and `via` id in every substance file is a registered item (this ends the Task 5 skip).
- Create: `PSGameTests.featureSpecRecipeIdsLoaded`: the recipe ids of FS 9.2, kept as `static final List<String> FEATURE_SPEC_RECIPES` in `common/src/main/java/moriz/orangesunshine/test/FeatureSpecIds.java`, all load; none of the FS 9.3 ids load.
- Modify: `docs/playtest-findings.md`: close each Plan 3 finding with the commit that fixed it.

- [ ] **Step 1:** Write `featureSpecRecipeIdsLoaded` and run the verification command. Expected: FAIL until the list matches.
- [ ] **Step 2:** Fix any id that differs from FS 9.2 (in data or, if the feature spec is wrong, in the feature spec with a note to the owner).
- [ ] **Step 3:** Run `./gradlew build :fabric:runGametest :neoforge:runGameTestServer :fabric:prodServerSmoke :neoforge:prodServerSmoke` and the Plan 1b suites. Expected: all pass; `everyItemObtainable` passes as a fixed point, with empty `KNOWN_GAPS` and only the five `SOURCES_OUTSIDE_SIMULATION` items not simulated.
- [ ] **Step 4:** Commit: `test: close Plan 3 coverage against the feature spec`.

### Task 18: Breakthrough field, breakthrough switch and evaluator gate (owner decisions P4-R5, P4-R6)

**Depends on:** Plan 3 Tasks 1 to 17 (complete) and Plan 4 Tasks 1 to 3 (complete). Runs before Plan 4 Task 3b, which consumes its contract types.

**Files:**
- Create: `common/src/main/java/moriz/orangesunshine/effect/BreakthroughStyle.java`.
- Modify in `common/src/main/java/moriz/orangesunshine/effect/`: `Effects.java` (`BREAKTHROUGH` for `visual/breakthrough`, declared after `AUTONOMOUS_ENTITIES` in library order), `EffectSink.java`, `EffectIntensities.java`, `MutableEffectIntensities.java`.
- Modify: `docs/effect-library.md`: add the `visual/breakthrough` row of the A1 draft (`.superpowers/sdd/2026-12-03-plan-4-render-1.21.11/amendment-a1/effect-library.md`, section 4) after the `autonomous_entities` row, unchanged, so `EffectsMatchLibraryDocTest` passes with 66 keys.
- Modify: `common/src/main/java/moriz/orangesunshine/config/SubstanceConfig.java`: `public boolean breakthroughs = true;` with a Javadoc line: "FS 13 and owner decision P4-R6: the designed heavy-tier breakthrough of DMT, 5-MeO-DMT, ayahuasca, ketamine, salvia and PCP. False: those six behave like every other substance at heavy."
- Modify: `common/src/main/java/moriz/orangesunshine/network/MsgSubstanceDefinitions.java`: `record MsgSubstanceDefinitions(List<Substance> substances, float timeScale, int minActiveTicks, boolean breakthroughs)`, with `ByteBufCodecs.BOOL, MsgSubstanceDefinitions::breakthroughs` after `minActiveTicks` in `STREAM_CODEC`. Update the Javadoc.
- Modify: `common/src/main/java/moriz/orangesunshine/substance/SubstanceManager.java`: `definitionsPayload()` passes `config.breakthroughs`. `acceptFromServer(List<Substance> substances, float timeScale, int minActiveTicks, boolean breakthroughs)` stores it in `clientTiming` (the Javadoc of `clientTiming()` names `breakthroughs` beside the FS 3.2 timing). `resetClient()` keeps restoring a default `SubstanceConfig`, so the client default is `true`.
- Modify: `common/src/main/java/moriz/orangesunshine/client/network/ClientPayloadHandlers.java`: `onSubstanceDefinitions` passes `message.breakthroughs()`.
- Modify: `common/src/main/java/moriz/orangesunshine/substance/Substance.java`: add `Optional<BreakthroughStyle> breakthrough` as the last record component (codec key `breakthrough`, `BreakthroughStyle.CODEC.optionalFieldOf("breakthrough")`). Update `withId`, every constructor call (`rg -n 'new Substance\(' common`) and `common/src/test/java/moriz/orangesunshine/substance/TestSubstances.java`.
- Modify: `common/src/main/java/moriz/orangesunshine/substance/effect/EffectEvaluator.java`: the new signature below. Remove the old 4-argument `evaluate(SubstanceState, SubstanceIndex, float, EffectSink)`, so no caller can skip the switch. Update every caller: `SubstanceClientSource` (two calls), `SubstanceServerSource` (one call) and the test helper `evaluate(SubstanceState, float)` in `common/src/test/java/moriz/orangesunshine/substance/EffectEvaluatorTest.java` (today line 46), which gains a `boolean breakthroughs` parameter. The sketches' `evaluate(true)` and `evaluate(false)` are that helper on the test's current state (`rg -n 'EffectEvaluator.evaluate' common` must list only 5-argument calls).
- Modify: `common/src/main/java/moriz/orangesunshine/client/effect/SubstanceClientSource.java` (both `evaluate` calls, today lines 72 and 94: pass `SubstanceManager.clientTiming().breakthroughs`) and `common/src/main/java/moriz/orangesunshine/substance/effect/SubstanceServerSource.java` (today line 29: pass `OrangeSunshine.getConfig().balancing.substances.breakthroughs`).
- Modify: `common/src/main/resources/data/orangesunshine/substance/dmt.json`, `5_meo_dmt.json`, `ayahuasca.json`, `ketamine.json`, `salvia.json`, `pcp.json`: add `"breakthrough": "<style>"`, the style named as the file.
- Modify: `common/src/main/java/moriz/orangesunshine/test/SubstanceTests.java` (`definitionsPayloadRoundTrip`, `definitionsSentOnJoin`, new `serverEvaluatorHonoursSwitch`), `PSGameTests.ALL`, and the Fabric stub in `fabric/src/main/java/moriz/orangesunshine/fabric/FabricGameTests.java`. Update every other caller of the payload constructor and of `acceptFromServer` (`rg -n 'new MsgSubstanceDefinitions|acceptFromServer\(' common fabric neoforge`).
- Modify: `docs/feature-spec.md`:
  - Section 4.9: after the intro, a paragraph "**Breakthrough (owner decisions P4-R5, P4-R6).**" The optional substance-file field `breakthrough` names one of six styles (`dmt`, `5_meo_dmt`, `ayahuasca`, `ketamine`, `salvia`, `pcp`). Only the six substances of the same name carry it. At the heavy tier only, the substance writes `visual/breakthrough`. Stacking is the way to reach heavy for ayahuasca, salvia, ketamine and PCP. The look is in `docs/effect-library.md` section 4.3. Also add `breakthrough: <style>` to the heading line of each of the six substances.
  - Section 4.9: a subsection "A1 modules (checked <date>)" written in Step 4.
  - Section 13: add `breakthroughs` true to the `PSConfig.balancing.substances` row, and below the table: "`breakthroughs` false: the six breakthrough substances behave like every other substance at heavy, and the world stays visible (P4-R6). The server sends the value with the substance definitions, so a change reaches clients at the next join or `/reload`."
- Test: `common/src/test/java/moriz/orangesunshine/effect/EffectContractTest.java`, `common/src/test/java/moriz/orangesunshine/substance/EffectEvaluatorTest.java`, `SubstanceFilesTest.java`, `SubstanceManagerClientTest.java`, `common/src/test/java/moriz/orangesunshine/config/PSConfigTest.java`; GameTests in `SubstanceTests`.

**Interfaces:**
- Consumes: Plan 4 `Effects`, `EffectSink`, `EffectIntensities`, `MutableEffectIntensities`, `docs/effect-library.md`.
- Produces (Plan 4 Task 3b and Task 15b consume them):
  - `enum BreakthroughStyle implements StringRepresentable { DMT, FIVE_MEO_DMT, AYAHUASCA, KETAMINE, SALVIA, PCP; String getSerializedName(); static BreakthroughStyle byOrdinal(int); static final Codec<BreakthroughStyle> CODEC; }` in `moriz.orangesunshine.effect` (no client import). Serialized names `dmt`, `5_meo_dmt`, `ayahuasca`, `ketamine`, `salvia`, `pcp`. Ordinals are fixed (library section 4.3).
  - `Effects.BREAKTHROUGH`.
  - `EffectSink`: `default void setBreakthroughStyle(int style) {}` (a default no-op, so every existing sink compiles).
  - `EffectIntensities`: `int breakthroughStyle()` (-1 when none). `MutableEffectIntensities` stores it: `clear` sets -1, `copyFrom` copies it, `lerp` takes it from `b` at `t >= 0.5` (the geometry-style rule).
  - `EffectEvaluator.evaluate(SubstanceState state, SubstanceIndex index, float partialTick, boolean breakthroughs, EffectSink out)`. When `breakthroughs` is true, the substance has `breakthrough`, and its effective units give `PotencyTier.HEAVY`, it adds `Effects.BREAKTHROUGH` with the timeline curve. The substance with the highest breakthrough intensity calls `out.setBreakthroughStyle(style.ordinal())` (a tie keeps the first substance in index order, as for tint and geometry). When `breakthroughs` is false it writes neither, and every other effect is written as before.
  - `SubstanceConfig.breakthroughs` (default `true`), `MsgSubstanceDefinitions.breakthroughs()`, `SubstanceManager.clientTiming().breakthroughs`.

- [ ] **Step 1: Write the failing tests.**

```java
// EffectContractTest
@Test void breakthroughKeyRegistered() { assertTrue(Effects.resolve(OrangeSunshine.id("visual/breakthrough")).isPresent()); assertEquals(66, Effects.COUNT); }
@Test void styleDefaultsToNone() { var s = new MutableEffectIntensities(); assertEquals(-1, s.breakthroughStyle()); s.setBreakthroughStyle(3); s.clear(); assertEquals(-1, s.breakthroughStyle()); }
@Test void styleLerpFollowsGeometryRule() { a.setBreakthroughStyle(0); b.setBreakthroughStyle(5); out.lerp(a, b, 0.49f); assertEquals(0, out.breakthroughStyle()); out.lerp(a, b, 0.5f); assertEquals(5, out.breakthroughStyle()); }
@Test void styleNamesAndOrdinalsFixed() { assertEquals("5_meo_dmt", BreakthroughStyle.FIVE_MEO_DMT.getSerializedName()); assertEquals(5, BreakthroughStyle.PCP.ordinal()); assertEquals(BreakthroughStyle.KETAMINE, BreakthroughStyle.byOrdinal(3)); }
@Tag("alloc") @Test void styleSinkDoesNotAllocate() { AllocationProbe.assertNoAllocation("style", () -> { s.clear(); s.setBreakthroughStyle(2); s.breakthroughStyle(); }, 20_000, 100_000); }

// EffectEvaluatorTest. TestSubstances gains dmtLike (breakthrough DMT), ketamineLike (breakthrough KETAMINE) and plainLike (no field), each with one visual effect at weight 1.
@Test void breakthroughOnlyAtHeavy() { dose(dmtLike, STRONG); atPeak(); evaluate(true); assertEquals(0f, out.get(Effects.BREAKTHROUGH)); assertEquals(-1, out.breakthroughStyle());
  dose(dmtLike, STRONG); atPeak(); evaluate(true); assertEquals(1f, out.get(Effects.BREAKTHROUGH), 1e-6f); assertEquals(BreakthroughStyle.DMT.ordinal(), out.breakthroughStyle()); }   // 6 + 6 units: heavy by stacking
@Test void breakthroughFollowsTheCurve() { dose(ketamineLike, HEAVY); toComeUpFraction(0.5f); evaluate(true); assertEquals(Timeline.curve(Phase.COMEUP, elapsed(), ticks()), out.get(Effects.BREAKTHROUGH), 1e-6f); }
@Test void breakthroughStyleFromStrongest() { dose(dmtLike, HEAVY); atPeak(dmtLike); dose(ketamineLike, HEAVY); toComeUpFraction(ketamineLike, 0.3f); evaluate(true); assertEquals(BreakthroughStyle.DMT.ordinal(), out.breakthroughStyle()); }
@Test void nonBreakthroughSubstanceNeverWritesIt() { dose(plainLike, HEAVY); atPeak(); evaluate(true); assertEquals(0f, out.get(Effects.BREAKTHROUGH)); assertEquals(-1, out.breakthroughStyle()); }
@Test void breakthroughSwitchOffWritesNothing() { dose(dmtLike, HEAVY); atPeak(); evaluate(true); float[] on = valuesExcept(out, Effects.BREAKTHROUGH); out.clear(); evaluate(false);
  assertEquals(0f, out.get(Effects.BREAKTHROUGH)); assertEquals(-1, out.breakthroughStyle()); assertArrayEquals(on, valuesExcept(out, Effects.BREAKTHROUGH), 0f); }   // every other effect unchanged

// SubstanceFilesTest
@Test void exactlySixFilesCarryBreakthrough() { Map<String, String> found = new TreeMap<>(); decodedFiles().forEach((id, sub) -> sub.breakthrough().ifPresent(b -> found.put(id, b.getSerializedName())));
  assertEquals(Map.of("dmt", "dmt", "5_meo_dmt", "5_meo_dmt", "ayahuasca", "ayahuasca", "ketamine", "ketamine", "salvia", "salvia", "pcp", "pcp"), found); }
@Test void substanceCodecRoundTripsBreakthrough() { Substance dmt = decodedFiles().get("dmt"); JsonElement json = Substance.CODEC.encodeStart(JsonOps.INSTANCE, dmt).getOrThrow(); assertEquals(dmt, Substance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()); }

// PSConfigTest
@Test void breakthroughsDefaultTrue() { assertTrue(new PSConfig().balancing.substances.breakthroughs); }
@Test void configWithoutBreakthroughsKeyLoads(@TempDir Path dir) throws IOException { Path file = dir.resolve("orangesunshine.json");
  Files.writeString(file, "{ \"balancing\": { \"substances\": { \"timeScale\": 2.0 } } }");
  PSConfig config = new JsonConfig.Loader<>(file, PSConfig::new).getData();   // the loader of oldConfigWithRemovedKeysLoads
  assertEquals(2.0f, config.balancing.substances.timeScale); assertTrue(config.balancing.substances.breakthroughs); assertFalse(Files.exists(dir.resolve("orangesunshine.json.bak"))); }

// SubstanceManagerClientTest
@Test void clientKeepsBreakthroughSwitch() { SubstanceManager.acceptFromServer(List.of(), 1f, 1200, false); assertFalse(SubstanceManager.clientTiming().breakthroughs); SubstanceManager.resetClient(); assertTrue(SubstanceManager.clientTiming().breakthroughs); }
```

```java
static void definitionsPayloadRoundTrip(GameTestHelper h) { /* existing checks, plus: a payload built with breakthroughs false decodes with breakthroughs false, and acceptFromServer of the decoded payload leaves clientTiming().breakthroughs false */ }
static void definitionsSentOnJoin(GameTestHelper h) { /* existing checks, plus: sent.get(0).breakthroughs() equals config.breakthroughs */ }
static void serverEvaluatorHonoursSwitch(GameTestHelper h) { /* mock server player; dose dmt heavy; run TickSteps until the dmt phase is PEAK; write SubstanceServerSource into a MutableEffectIntensities: BREAKTHROUGH > 0 and style 0; set config breakthroughs false; write again: BREAKTHROUGH 0 and style -1; restore the config in a finally block; succeed */ }
```

`serverEvaluatorHonoursSwitch` gets its own `maxTicks`, long enough for the dmt onset and come-up at the test's `timeScale` (the pattern of `MACHINE_MAX_TICKS`), and a Fabric `@GameTest` stub of the same name and limit.

- [ ] **Step 2:** Run the verification command (Plan 3 Global Constraints): `GRADLE_USER_HOME=/Volumes/SillyM.2/.gradle-home ./gradlew :common:test :common:allocTest :fabric:runGametest :neoforge:runGameTestServer`. Expected: the new tests FAIL (compile errors on the new members count as FAIL).
- [ ] **Step 3:** Implement the files above. Add the six JSON fields and the library row. Update FS 4.9 (breakthrough paragraph and the six headings) and FS 13.
- [ ] **Step 4: FS 4.9 list for the four A1 modules.** Open the Effect Index or PsychonautWiki page of each of `chromatic_aberration`, `field_of_view_alteration`, `texture_liquidation` and `visual_twisting`, and read the substances it names. For each of the 36 substances that a page names, record the module with a start tier in a new FS 4.9 subsection "A1 modules (checked <date>)", with the page URLs. Do not add a substance that the page does not name. Use this starting list, from the A1 draft, and drop or add entries by the pages: `visual/chromatic_aberration` (lsd, ald52, psilocybin, mescaline, two_cb, 25b_nbome, dmt, lsa; start common), `visual/field_of_view_alteration` (ketamine, pcp, 5_meo_dmt, salvia, alcohol; start common), `visual/texture_liquidation` (lsd, psilocybin, mescaline, atropine, ketamine; start strong), `visual/visual_twisting` (ketamine, pcp, salvia, dmt, psilocybin; start strong). Do not edit the substance JSON files for these four modules in this task: their keys do not exist until Plan 4 Task 3b, which adds the entries from this list in the same commit as the keys (`everyEffectIdIsKnownToTheLibrary` would fail otherwise).
- [ ] **Step 5:** Run the verification command and `./gradlew :fabric:runClientGameTest` (the Plan 1b client playtests read the definitions payload). Expected: all pass on both loaders.
- [ ] **Step 6:** Commit: `feat: breakthrough field, breakthrough switch and evaluator gate`.

## Hand-off to Plan 4

- Plan 3 supplies `SubstanceServerSource` (a `ServerEffectSource`) and `SubstanceClientSource` (a `ClientEffectSource`) and installs them with `EffectSources.setServer` and `ClientEffectSources.set` (Task 4). Plan 4 owns `EffectFrame`, which reads the client source once per frame. `EffectFrame.isSober()` means no post chain and no uniform upload.
- Plan 4 resolves every module id through its own `Effects` registry. Plan 3 uses that registry too, through `SubstanceIndex.effectKeys`. No id mapping crosses the boundary.
- Plan 4 owns the physical modules (speed, dig speed, hunger, vomit trigger, strength), the cognitive modules and every visual and auditory module. Plan 3 only writes intensities and the tint and geometry style.
- Plan 4 Task 20 deletes `LegacyDrugBridge` and the old `Drug` subclasses, together with Plan 4's own legacy sources.

## Exit criteria (design phase 3 on 1.21.11)

- Every row of FS 4.2, 5, 6, 7, 8, 9.2, 10, 11, 12, 13, 14 and 15 is implemented, and each has a passing GameTest or JUnit test on both loaders.
- 36 substance files load, and every dose item applies its tier.
- 214 recipes load. Every item is obtainable through a chain of obtainable inputs and has a use (Plan 1b fixed-point check; the five `SOURCES_OUTSIDE_SIMULATION` items: two exempt lattice states and three items with sources that the test does not simulate).
- Both production servers reach `Done (`, and both clients pass the smoke with drugs applied.
- The owner has reviewed the Dr. Fleur screenshot and the first contact sheet of new item placeholders.
