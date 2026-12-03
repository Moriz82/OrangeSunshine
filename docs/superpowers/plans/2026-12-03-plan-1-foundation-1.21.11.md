# Plan 1: Foundation and Working 1.21.11 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Clean the repo, replace the Architectury build with a native MultiLoader layout, and make Orange Sunshine 1.21.11 load and work in production on Fabric and NeoForge (design phases 0 and 1).

**Architecture:** A vanilla-only `common` module compiled through NeoForm (ModDevGradle), with `fabric` (Fabric Loom remap) and `neoforge` (ModDevGradle) loader modules. Loader-specific behaviour sits behind small `Services` interfaces loaded with `ServiceLoader`. Data files are migrated once to the 1.21.11 format here. Datagen-driven data arrives in Plan 2, where multi-version needs it.

**Tech Stack:** Java 21, Minecraft 1.21.11 (Mojang mappings), Gradle wrapper, Fabric Loom (`net.fabricmc.fabric-loom-remap`), ModDevGradle (`net.neoforged.moddev`), Fabric API, NeoForge 21.11.x, Mixin, JUnit 5, vanilla GameTest.

**Spec:** `docs/superpowers/specs/2026-12-03-orangesunshine-remaster-design.md`

## Plan series (one plan per subsystem)

1. **This plan:** hygiene, license, native build, platform layer, data migration, networking, NeoForge parity, release-jar safety, CI.
2. Stonecutter multi-version setup, datagen for all data, and the 26.x node.
3. Feature spec, then realism engine plus content restoration (canonical IDs, machines, todo substances, how-to books).
4. Effect library and rendering rewrite (R2/R3), performance targets.
5. Art remaster (16× true-to-life), in batches.
6. Compat (recipe viewers, Jade, Create, shader and optimization mods).
7. Backport nodes 1.21.1 and 1.20.1 (R1 backend, Forge 1.20.1).
8. Legacy parity 1.16.5, then 1.12.2.
9. Release per target.

## Global Constraints

- Mod ID `orangesunshine`. Package root `moriz.orangesunshine`. Minecraft `1.21.11`. Java `21`. Mojang mappings.
- `common` must not import `net.fabricmc.*`, `net.neoforged.*`, `net.minecraftforge.*` or `com.sollace.*`. The build enforces this, because `common` has none of them on its classpath.
- No Architectury plugins or Architectury API. No Forge module in this plan (Forge returns for 1.20.1 in Plan 7).
- License `GPL-3.0-only`. Authors: `Moriz, lolrow, TripleHeadedSheep`. Keep the upstream notices: Lukas Tenbrink (MIT, 2014 to 2022), Sollace (MIT).
- **Storage rule:** run every Gradle command with `GRADLE_USER_HOME=/Volumes/SillyM.2/.gradle-home`. The repo lives at `/Volumes/SillyM.2/Projects/OrangeSunshine`. Nothing heavy goes on the internal disk.
- Commit locally on branch `remaster`. **Never push, publish or upload** without explicit owner approval.
- Resolve plugin and dependency versions at execution time: the latest stable Fabric Loom remap plugin, Fabric Loader, Fabric API for 1.21.11, ModDevGradle 2.x, NeoForge 21.11.x and NeoForm for 1.21.11. Record the chosen versions in `gradle.properties`.
- Keep the existing package layout. Moving files between modules keeps their package names.

## Review Focus

1. **Dedicated server classloading.** If common code reaches a client-only class, the server crashes. The production server smoke in Task 6 must reach `Done (` on both loaders.
2. **Joining while affected.** A player who joins, respawns or changes dimension while under a drug must see their effects at once. Task 7 adds `syncOnJoinSendsFullState`.
3. **Drug state persistence.** Drug state must survive a save and reload of the player. Task 7 adds `drugPropertiesSaveLoadRoundTrip`.
4. **Bad config file.** A corrupt or missing `orangesunshine.json` must fall back to defaults and rewrite the file, not crash. Task 4 adds `JsonConfigTest.corruptFileFallsBackToDefaults`.
5. **Optional mods absent.** The game must start with only Fabric API (Fabric) or plain NeoForge, with no EMI, ModMenu or JEI present. The Task 6 production smoke runs with no optional mods.

---

### Task 1: Repo hygiene

**Files:**
- Delete (tracked): `Test.java`, `TestGpuBuffer.java`, `TestGpuBuffer.class`, `TestPostChain.java`, `check_shader.log`, `client.log`, `mapping_test.log`, `warmth_compile.log`, `mappings.tiny`, `jar_content.txt`, `minecraft.txt`, `gamerenderer.txt`, `level_renderer_methods.txt`, `level_renderer_renderLevel.txt`, `render_system_methods.txt`, `renderer_classes.txt`, `renderer_files.txt`, `shaders.txt`, `replace.py`, `get_spider.sh`, `fabric.mod.json` (root), `fabric-networking-api-v1.accesswidener`, `fabric-networking-api-v1.mixins.json`, `fabric-networking-api-v1.client.mixins.json`, `LICENSE-fabric-networking-api-v1`, `net/` (157 files), `META-INF/` (root), `assets/` (root, fabric-networking only), the gitlink `OrangeSunshine`, `dev-tools/qa/__pycache__/`.
- Modify: `.gitignore` (add `*.log`, `*.class`, `__pycache__/`, `run/`, `build/`, `.gradle/`, `*.tiny`, `/out/`).
- Modify: `CLAUDE.md` (replace the `/home/moriz` port notes with the current layout, the commands, the storage rule, and links to the spec and plans).

- [ ] **Step 1:** Confirm each root path is clutter before deleting it. Run `git ls-files assets META-INF | head` and check that only `fabric-networking-api-v1` content is listed.
- [ ] **Step 2:** `git rm -r` the files above. Remove the gitlink with `git rm --cached OrangeSunshine`, then delete the empty folder.
- [ ] **Step 3:** Update `.gitignore` and `CLAUDE.md`.
- [ ] **Step 4:** Verify that the old build still compiles: `GRADLE_USER_HOME=/Volumes/SillyM.2/.gradle-home ./gradlew :fabric:compileJava`. Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 5:** Commit: `chore: remove committed clutter and extracted fabric-networking jar`.

### Task 2: GPL-3.0 and credits

**Files:**
- Replace: `LICENSE` with the GPL-3.0 text.
- Create: `NOTICE`. It contains the MIT notice "Copyright (c) 2014-2022 Lukas Tenbrink" for the original Psychedelicraft, the MIT notice for Sollace's Psychedelicraft Fabric port, and a statement that the combined work is GPL-3.0-only.
- Create: `CREDITS.txt`, listing Moriz, lolrow and TripleHeadedSheep (Orange Sunshine authors) and the upstream authors.
- Modify: `gradle.properties`: set `mod_authors=Moriz, lolrow, TripleHeadedSheep` and `mod_license=GPL-3.0-only`.
- Modify: `README.md`: change the License section to GPL-3.0, add a Credits section, and update the loader list to Fabric and NeoForge.
- Modify: `fabric/src/main/resources/fabric.mod.json` and `neoforge/src/main/resources/META-INF/neoforge.mods.toml`. Take the license and authors from properties, not hard-coded values.

- [ ] **Step 1:** Write the files. Keep every existing per-file copyright header (for example `OrangeSunshine.java`'s Lukas Tenbrink header) unchanged.
- [ ] **Step 2:** Verify: `./gradlew :fabric:processResources`, then `grep -o '"license": *"[^"]*"' fabric/build/resources/main/fabric.mod.json`. Expected: `"license": "GPL-3.0-only"`.
- [ ] **Step 3:** Commit: `chore: relicense to GPL-3.0-only and credit all authors`.

### Task 3: Replace the access widener with mixin accessors

The access widener has 4 entries. Converting them to Mixin accessors removes the need for a matching NeoForge access transformer.

**Files:**
- Create in `src/main/java/moriz/orangesunshine/mixin/` (common mixins):
  - `RenderTypeAccessor`: `@Invoker("create") static RenderType orangesunshine$create(String name, RenderSetup setup)`.
  - `GameRulesAccessor`: `@Invoker("register") static <T extends GameRules.Value<T>> GameRules.Key<T> orangesunshine$register(String name, GameRules.Category category, GameRules.Type<T> type)`. Match the exact 1.21.11 signature from the AW descriptor.
  - `LootTableAccessor`: `@Accessor("pools") List<LootPool> orangesunshine$getPools()`.
- `CropBlock.isMaxAge` (marked `extendable`): drop the AW entry. Subclasses override only if the method is not final in 1.21.11. Otherwise use a `@ModifyReturnValue`-free approach: move the custom logic to a helper the crop block calls itself.
- Modify: all call sites (find them with `grep -rn "RenderType.create\|GameRules.register\|\.pools\b\|isMaxAge" src/main/java`).
- Modify: register the new mixins in `orangesunshine.mixin.json` (`RenderTypeAccessor` in `client`, the others in `mixins`).
- Delete: `fabric/src/main/resources/orangesunshine.aw` and its `accessWidenerPath` reference.

- [ ] **Step 1:** Add the accessors and switch the call sites.
- [ ] **Step 2:** Verify: `./gradlew :fabric:compileJava :neoforge:compileJava`. Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 3:** Commit: `refactor: replace access widener with mixin accessors`.

### Task 4: Platform service layer, no Fabric API in shared code

**Files:**
- Create: `src/main/java/moriz/orangesunshine/platform/Services.java`. It has `static <T> T load(Class<T> type)` using `ServiceLoader.load(type).findFirst().orElseThrow(...)`, plus lazily loaded static getters `platform()`, `events()` and `worldgen()`. Later tasks add `network()`, `gameplay()`, `client()` and `overrideForTest`. The rest of this task's text writes `Services.PLATFORM.x()` as shorthand for `Services.platform().x()`.
- Create: `platform/PlatformHelper.java` with:
  - `String loaderName()`
  - `boolean isModLoaded(String modId)`
  - `boolean isDevelopmentEnvironment()`
  - `Path configDir()`
- Create: `platform/EventHelper.java` with:
  - `void onRegisterCommands(Consumer<CommandDispatcher<CommandSourceStack>> callback)`
  - `void onServerAboutToStart(Consumer<MinecraftServer> callback)`
  - `void onPlayerJoin(Consumer<ServerPlayer> callback)`
  - `void onPlayerRespawnOrChangeDimension(Consumer<ServerPlayer> callback)`
  - `void onServerTickEnd(Consumer<MinecraftServer> callback)`
- Create: `platform/WorldgenHelper.java` with:
  - `void addFeature(BiomeFilter filter, GenerationStep.Decoration step, ResourceKey<PlacedFeature> feature)`
  - `BiomeFilter` is a common record: `TagKey<Biome>` includes, `TagKey<Biome>` excludes, `Set<ResourceKey<Biome>>` explicit biomes, and a `boolean overworldOnly`. It replaces `BiomeSelector`'s Fabric `Predicate<BiomeSelectionContext>`.
- Modify: `config/JsonConfig.java` to use `Services.PLATFORM.configDir()`. Modify `config/PSConfig.java` and `config/BiomeSelector.java` to produce `BiomeFilter` values.
- Modify: `command/PSCommands.java` to use `Services.EVENTS.onRegisterCommands`.
- Modify: `world/gen/ModOreGeneration.java` and `world/gen/PSWorldGen.java` to use `Services.WORLDGEN.addFeature`.
- Move to data: damage types (`PSDamageTypes`) and configured or placed features (`FeatureRegistry`) become JSON under `src/main/resources/data/orangesunshine/damage_type/`, `worldgen/configured_feature/` and `worldgen/placed_feature/`. Do this instead of the `DynamicRegistrySetupCallback`. The `orangesunshinemc` worldgen namespace becomes `orangesunshine`.
- Modify: `world/gen/structure/MutableStructurePool.java` to use `Services.EVENTS.onServerAboutToStart` (template pools are modified through `server.registryAccess()`).
- Move: `fluid/container/VariantMarshal.java` to `fabric/src/main/java/moriz/orangesunshine/fabric/transfer/`. Common code that calls it goes through a new `platform/FluidContainerHelper.java` interface with only the methods those callers use. Find the callers with `grep -rn VariantMarshal src/main/java`. The NeoForge implementation wraps `Capabilities.FluidHandler.ITEM`.
- Create the implementations: `fabric/.../fabric/platform/Fabric{Platform,Event,Worldgen,FluidContainer}Helper.java` and `neoforge/.../neoforge/platform/NeoForge{Platform,Event,Worldgen,FluidContainer}Helper.java`.
  - NeoForge worldgen helper: it records each `addFeature` call. A NeoForge `BiomeModifier` codec type `orangesunshine:add_features_filtered` applies them, with one JSON instance in `neoforge/src/main/resources/data/orangesunshine/neoforge/biome_modifier/orangesunshine.json`.
- Create: the `META-INF/services/moriz.orangesunshine.platform.*` files in each loader's resources.
- Modify: `common/build.gradle`: remove `modCompileOnly fabric-api`.
- Test: `src/test/java/moriz/orangesunshine/config/JsonConfigTest.java` (plain JUnit 5, no Minecraft classes). Add a package-private `JsonConfig.Loader` constructor that takes a `Path`.

- [ ] **Step 1: Write the failing test.**

```java
@Test void corruptFileFallsBackToDefaults(@TempDir Path dir) throws IOException {
    Path file = dir.resolve("orangesunshine.json");
    Files.writeString(file, "{ not json");
    var loader = new JsonConfig.Loader<>(file, TestConfig::new);
    assertEquals(new TestConfig().value, loader.getData().value);
    assertDoesNotThrow(() -> JsonParser.parseString(Files.readString(file)));
}
@Test void missingFileIsCreatedWithDefaults(@TempDir Path dir) {
    Path file = dir.resolve("orangesunshine.json");
    new JsonConfig.Loader<>(file, TestConfig::new).getData();
    assertTrue(Files.exists(file));
}
```

- [ ] **Step 2:** Run `./gradlew :common:test --tests '*JsonConfigTest*'`. Expected: FAIL (no `Path` constructor, or corrupt-file handling throws).
- [ ] **Step 3:** Implement the services, the moves and the JSON data, and make the tests pass.
- [ ] **Step 4:** Verify:
  1. Run `./gradlew :common:compileJava :fabric:compileJava :neoforge:compileJava :common:test`. Expected: `BUILD SUCCESSFUL`.
  2. Run `grep -rln "net.fabricmc\|com.sollace" src/main/java | grep -v '/client/\|/compat/\|/datagen/\|mixin/client'`. Expected: no output.
- [ ] **Step 5:** Commit: `refactor: platform service layer, remove Fabric API from shared code`.

### Task 5: Native MultiLoader build (drop Architectury)

**Files:**
- Create: `buildSrc/` with Groovy convention plugins:
  - `multiloader-common.gradle`: Java 21 toolchain, UTF-8, `processResources` expansion of `gradle.properties` keys, sources jar, and `base.archivesName = "${mod_id}-${project.name}-${minecraft_version}"`.
  - `multiloader-loader.gradle`: consumes `project(':common')` sources and resources into each loader jar, using the MultiLoader-Template pattern (`commonJava` and `commonResources` configurations).
- Move: `git mv src common/src`. Loader-agnostic client code moves with it.
- Move: the files that still import Fabric or NeoForge API into their loader module, keeping their packages:
  - `client/OrangeSunshineClient.java`, `client/particle/PSParticleFactories.java`, `client/render/PSRenderers.java`, `client/render/shader/CoreShaderRegistrationCallback.java`, `client/render/shader/ShaderLoader.java`, `compat/**`, `datagen/**`.
  - Split them where needed: the list of registrations (which renderer goes with which block entity, which shaders load) stays in common as plain data. Each loader module only wires that data in.
- Rewrite: `settings.gradle` to include `common`, `fabric` and `neoforge` (remove the `active_platforms` logic and `forge`).
- Rewrite: `build.gradle` (root, minimal).
- Rewrite `common/build.gradle`: plugin `net.neoforged.moddev`, `neoForge { neoFormVersion = neo_form_version }`, compile-only `org.spongepowered:mixin` and `io.github.llamalad7:mixinextras-common`, and JUnit 5.
- Rewrite `fabric/build.gradle`: plugin `net.fabricmc.fabric-loom-remap`, `mappings loom.officialMojangMappings()`, Fabric Loader, Fabric API, and the existing `smokeClient` and visual tasks carried over.
- Rewrite `neoforge/build.gradle`: plugin `net.neoforged.moddev`, `neoForge { version = neoforge_version; mods { orangesunshine { sourceSet sourceSets.main } }; runs { client { client() }; server { server() }; gameTestServer { type = "gameTestServer" } } }`.
- Delete: `forge/`, the root `src/` (now moved) and the `common/src/main/java/moriz/orangesunshine/OrangeSunshinePlatform.java` stub. Also delete the Architectury properties from `gradle.properties` and the old `terraformer`/`fabwork` keys.
- Delete: `src/main/java/com/sollace/fabwork/**`. Networking is replaced in Task 7. Until then, give `Channel` a temporary no-op that does not depend on fabwork, so the build stays green.

- [ ] **Step 1:** Write the new build files and move the sources.
- [ ] **Step 2:** Verify: `./gradlew clean build`. Expected: `BUILD SUCCESSFUL`, with these jars present:
  - `fabric/build/libs/orangesunshine-fabric-1.21.11-1.0.0-alpha.1.jar` (the remapped one, with no `-dev` classifier on the release jar);
  - `neoforge/build/libs/orangesunshine-neoforge-1.21.11-1.0.0-alpha.1.jar`.
- [ ] **Step 3:** Verify that dev runs start: `./gradlew :fabric:runServer` and `./gradlew :neoforge:runServer` with `--args=nogui`. Each must reach the `Done (` log line, then be stopped.
- [ ] **Step 4:** Commit: `build: native MultiLoader layout with Fabric Loom and ModDevGradle`.

### Task 6: Release-jar safety (jar verifier, production server smoke, GameTest harness)

**Files:**
- Create: `buildSrc/src/main/java/moriz/build/JarVerifier.java`:
  - `static List<String> verify(Path jar, Loader loader)` returns the list of problems (empty means OK). `enum Loader { FABRIC, NEOFORGE }`.
  - Rules for both loaders:
    - the jar contains `assets/orangesunshine/`, `data/orangesunshine/recipe/` and `orangesunshine.mixin.json`;
    - the file name does not end in `-dev.jar` or `-dev-shadow.jar`.
  - Fabric only:
    - it contains `fabric.mod.json`;
    - no class file contains the UTF-8 constant `net/minecraft/world/level/Level` (Mojang names mean the jar is unmapped);
    - a refmap JSON named by the mixin config's `refmap` field exists.
  - NeoForge only: it contains `META-INF/neoforge.mods.toml`.
- Create: `buildSrc/src/test/java/moriz/build/JarVerifierTest.java`. It builds small zip fixtures in `@TempDir`.
- Create: the Gradle task `verifyReleaseJar` in each loader module. It runs after the release jar task, and `check` depends on it.
- Create: `dev-tools/prod-smoke/prod_server_smoke.py`. It takes `--loader fabric|neoforge --mc 1.21.11 --jar <path>` and does the following:
  1. Downloads the official Fabric server launcher (or runs the NeoForge installer `--install-server`) into `build/prod-smoke/<loader>/`.
  2. Adds Fabric API on Fabric only.
  3. Writes `eula=true`.
  4. Starts the server with `nogui`.
  5. Exits 0 when `Done (` appears within 300 s, and exits 1 when `Exception`, `Mixin apply failed` or `NoClassDefFoundError` appears.
- Create: the Gradle task `prodServerSmoke` in each loader module, which runs that script with the release jar.
- Create: the GameTest harness:
  - `common/src/main/java/moriz/orangesunshine/test/PSGameTests.java`: static test methods `(GameTestHelper) -> void`, plus a `static final List<Entry> ALL` naming each test.
  - Fabric wiring through the `fabric-gametest` entrypoint and Fabric's GameTest API for 1.21.11.
  - NeoForge wiring by registering each `ALL` entry as a `test_function`, plus `test_instance` JSON, for the `gameTestServer` run.
  - Gradle tasks `:fabric:runGametest` and `:neoforge:runGameTestServer`.
  - The first test is `smokeModLoaded`: it asserts that `BuiltInRegistries.ITEM.containsKey(OrangeSunshine.id("joint"))`, then succeeds.

- [ ] **Step 1: Write the failing verifier tests.**

```java
@Test void devJarIsRejected(@TempDir Path d) { var jar = zip(d, "orangesunshine-fabric-1.21.11-dev.jar", Map.of("fabric.mod.json","{}")); assertFalse(JarVerifier.verify(jar, FABRIC).isEmpty()); }
@Test void jarWithoutAssetsIsRejected(@TempDir Path d) { var jar = zip(d, "x.jar", Map.of("fabric.mod.json","{}","data/orangesunshine/recipe/a.json","{}")); assertTrue(JarVerifier.verify(jar, FABRIC).stream().anyMatch(p -> p.contains("assets/orangesunshine"))); }
@Test void mojangNamedClassIsRejectedForFabric(@TempDir Path d) { /* class bytes containing "net/minecraft/world/level/Level" */ }
@Test void completeNeoForgeJarPasses(@TempDir Path d) { /* mods.toml + assets + data + mixin json */ assertEquals(List.of(), JarVerifier.verify(jar, NEOFORGE)); }
```

- [ ] **Step 2:** Run `./gradlew -p buildSrc test`. Expected: FAIL.
- [ ] **Step 3:** Implement `JarVerifier`, the tasks, the script and the GameTest harness.
- [ ] **Step 4:** Verify:
  1. Run `./gradlew -p buildSrc test`. Expected: PASS.
  2. Run `./gradlew verifyReleaseJar`. It is expected to fail on missing `data/orangesunshine/recipe/` until Task 8. Record the failure messages.
  3. Run `./gradlew :fabric:runGametest :neoforge:runGameTestServer`. Expected: `smokeModLoaded` passes on both.
  4. Run `./gradlew :fabric:prodServerSmoke :neoforge:prodServerSmoke`. Record the result. Mojang-name reflection is expected to fail on Fabric until Task 9.
- [ ] **Step 5:** Commit: `test: jar verifier, production server smoke and GameTest harness`.

### Task 7: Networking with vanilla payloads

**Files:**
- Modify: `common/.../network/MsgDrugProperties.java` and `MsgHallucinate.java` to become `record ... implements CustomPacketPayload`, each with a `static final CustomPacketPayload.Type<...> TYPE` and a `static final StreamCodec<RegistryFriendlyByteBuf, ...> STREAM_CODEC`.
- Create: `common/.../platform/NetworkHelper.java` with:
  - `<T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type, StreamCodec<RegistryFriendlyByteBuf, T> codec, Consumer<T> clientHandler)`
  - `void sendToPlayer(ServerPlayer player, CustomPacketPayload payload)`
  - `void sendToTracking(Entity entity, CustomPacketPayload payload)` (tracking players plus the entity itself if it is a player)
- Modify: `common/.../platform/Services.java`:
  - add the getter `network()`;
  - add `static <T> void overrideForTest(Class<T> type, T impl)`, which only the GameTests use.
- Modify: `common/.../network/Channel.java` so `bootstrap()` registers both payloads and its static send helpers use `Services.network()`.
- Modify: `DrugProperties`:
  - Send the full state on `onPlayerJoin` and `onPlayerRespawnOrChangeDimension`.
  - Send only when the state changed after a server tick. Use a dirty flag, not every tick.
- Create: the Fabric implementation (`PayloadTypeRegistry.playS2C()` and `ClientPlayNetworking.registerGlobalReceiver`) and the NeoForge implementation (`RegisterPayloadHandlersEvent` with `registrar.playToClient`, and `PacketDistributor`).
- Delete: `fabric/.../network/FabricS2CNetworking.java`.
- Test: add to `PSGameTests`. For `syncOnJoinSendsFullState`, `NetworkHelper` gets a test-only recording decorator, `RecordingNetworkHelper`, which the test installs through `Services.overrideForTest(NetworkHelper.class, impl)`.

- [ ] **Step 1: Write the failing GameTests.**

```java
static void drugPayloadCodecRoundTrip(GameTestHelper h) {
    var msg = MsgDrugProperties.sample(); // fixed values for every field
    var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
    MsgDrugProperties.STREAM_CODEC.encode(buf, msg);
    h.assertValueEqual(MsgDrugProperties.STREAM_CODEC.decode(buf), msg, "round trip");
    h.succeed();
}
static void drugPropertiesSaveLoadRoundTrip(GameTestHelper h) { /* mock player, apply LSD tier common, save to player data, load into fresh DrugProperties, assert equal levels */ }
static void syncOnJoinSendsFullState(GameTestHelper h) { /* RecordingNetworkHelper; apply drug; fire onPlayerJoin for mock player; assert one MsgDrugProperties sent to that player */ }
```

- [ ] **Step 2:** Run `./gradlew :fabric:runGametest`. Expected: these 3 tests FAIL.
- [ ] **Step 3:** Implement the payloads, the helpers and the sync rules.
- [ ] **Step 4:** Run `./gradlew :fabric:runGametest :neoforge:runGameTestServer`. Expected: all pass on both loaders.
- [ ] **Step 5:** Commit: `feat: vanilla payload networking on Fabric and NeoForge`.

### Task 8: Migrate data files to the 1.21.11 format

**Files:**
- Create: `dev-tools/migrate_data_1_21_11.py`. It is a one-time converter run with `python3 -I`. It does the following:
  1. Renames folders under `common/src/main/resources/data/*/`: `recipes` to `recipe`, `loot_tables` to `loot_table`, `advancements` to `advancement`, `structures` to `structure`, `tags/items` to `tags/item`, `tags/blocks` to `tags/block`, `tags/fluids` to `tags/fluid`, and `tags/entity_types` to `tags/entity_type`.
  2. Rewrites recipe JSON:
     - an ingredient `{"item": X}` becomes `"X"`;
     - an ingredient `{"tag": T}` becomes `"#T"`;
     - a list of item objects becomes a list of strings;
     - `result.item` becomes `result.id`;
     - `result.nbt` becomes `result.components` (map the bong's NBT to the matching data component).
  3. Rewrites loot tables to the 1.21 field names.
  4. Moves the 26 recipes whose `type` has no registered serializer to `docs/parked-recipes/` for Plan 3. The current list is `compound_compressor_crafting`, `compound_extractor_crafting`, `drying_table_crafting` and `fridge_crafting`.
  5. Prints a summary of counts.
- Custom recipe types (`drying`, `mashing`, `mortar_pestle_recipe`, `mixing`, `fill_receptical`, `change_receptical`, `pour_drink`, `smelting_receptical`, `crafting_shaped_fluid`, `shapeless_fluid`): convert their JSON to whatever their own `MapCodec` expects. Read each serializer under `common/.../recipe/` and match it.
- Fix: `recipe/peyote_seeds.json` and the `peyote_seeds` loot entry reference an item that is not registered. Park them, because Plan 3 restores `peyote_seeds`.
- Test (JUnit, no Minecraft): `common/src/test/java/moriz/orangesunshine/data/DataLayoutTest.java`.
- Test (GameTest): `allRecipesLoad` and `allLootTablesLoad`.

- [ ] **Step 1: Write the failing tests.**

```java
@Test void noLegacyPluralFolders() { for (String d : List.of("recipes","loot_tables","advancements","structures","tags/items","tags/blocks")) assertFalse(Files.exists(DATA.resolve(d)), d); }
@Test void recipesUseItemIdStrings() { forEachRecipe(json -> assertFalse(json.toString().contains("\"item\":"), json.get("type").toString())); }
@Test void recipeResultsUseId() { forEachRecipe(json -> { if (json.has("result") && json.get("result").isJsonObject()) assertTrue(json.getAsJsonObject("result").has("id")); }); }
```

```java
static void allRecipesLoad(GameTestHelper h) {
    var recipes = h.getLevel().getServer().getRecipeManager().getRecipes().stream().filter(r -> r.id().location().getNamespace().equals("orangesunshine")).count();
    h.assertTrue(recipes == EXPECTED_RECIPE_COUNT, "loaded " + recipes); // EXPECTED_RECIPE_COUNT = files in data/orangesunshine/recipe after migration (printed by the script)
    h.succeed();
}
```

- [ ] **Step 2:** Run `./gradlew :common:test --tests '*DataLayoutTest*'`. Expected: FAIL.
- [ ] **Step 3:** Run the migration script, check the diff and fix the custom types.
- [ ] **Step 4:** Verify:
  1. Run `./gradlew :common:test :fabric:runGametest :neoforge:runGameTestServer verifyReleaseJar`. Expected: all pass.
  2. Check the server log for parse errors with `grep -c "Couldn't parse data file\|Parsing error loading recipe" <log>`. Expected: 0.
- [ ] **Step 5:** Commit: `fix: migrate data pack to 1.21.11 layout and recipe format`.

### Task 9: Remove reflection that uses Mojang names

**Files:**
- Modify `common/.../PSGameRules.java:16` to use `GameRulesAccessor` from Task 3.
- Modify `common/.../block/entity/PSBlockEntities.java:38-52`. Replace `Class.forName`, and any reflective mutation of `BlockEntityType`, with direct construction: `new BlockEntityType<>(factory, Set.of(blocks...))`. If the code adds valid blocks to a vanilla type, use a mixin accessor on `BlockEntityType.validBlocks`.
- Modify `common/.../block/PSWoodTypes.java:15,27` to use `WoodType.register` and `BlockSetType.register` directly, or an `@Invoker` if they are not public.
- Modify `common/.../entity/PSTradeOffers.java:135` to use an accessor or invoker instead of reflection.
- Check: `grep -rn "getDeclaredField\|getDeclaredMethod\|Class.forName\|setAccessible" common/src fabric/src neoforge/src` must return nothing, except comments.

- [ ] **Step 1:** Run `./gradlew :fabric:prodServerSmoke`. Expected: FAIL (the reflection error recorded in Task 6), or PASS if the reflection is never reached on the server. In the PASS case, the grep check above is the gate.
- [ ] **Step 2:** Replace each reflective use.
- [ ] **Step 3:** Run `./gradlew :fabric:prodServerSmoke :neoforge:prodServerSmoke` and the grep. Expected: both smokes reach `Done (`, and the grep has no output.
- [ ] **Step 4:** Commit: `fix: remove reflection by Mojang names that breaks production Fabric`.

### Task 10: NeoForge server parity

**Files:**
- Create: `common/.../platform/GameplayRegistryHelper.java` with:
  - `void registerFuel(ItemLike item, int burnTicks)`
  - `void registerCompostable(ItemLike item, float chance)`
  - `void registerFlammable(Block block, int igniteOdds, int burnOdds)`
  - `void registerStrippable(Block log, Block stripped)`
  - `void addVillagerTrades(ResourceKey<VillagerProfession> profession, int level, List<VillagerTrades.ItemListing> listings)`
  - It is exposed as `Services.gameplay()`.
- Modify: the current Fabric-only callers of these behaviours (`fabric/.../OrangeSunshineFabric.java` and `PSTradeOffers`) so the lists live in common and call the helper.
- Fabric implementation: `FuelRegistryEvents`, `CompostingChanceRegistry`, `FlammableBlockRegistry`, `StrippableBlockRegistry`, `TradeOfferHelper`.
- NeoForge implementation:
  - fuel and compost through data maps: generate `neoforge/src/main/resources/data/neoforge/data_maps/item/furnace_fuels.json` and `compostables.json` from the same lists, using a small Gradle task or a hand-written JSON checked by a test;
  - flammability through `FireBlock` `setFlammable` via a common mixin invoker;
  - stripping through `BlockEvent.BlockToolModificationEvent`;
  - trades through `VillagerTradesEvent`.
- Modify: `neoforge/.../OrangeSunshineNeoForge.java`. Remove the `OrangeSunshine.getConfig()` call in the creative tab path, unless the config is now loader-neutral (it is, after Task 4). Wire in commands, worldgen and `EventHelper`.
- Test: add GameTests that run on both loaders.

- [ ] **Step 1: Write the failing GameTests.**

```java
static void drugCommandRegistered(GameTestHelper h) { h.assertTrue(h.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("drug") != null, "drug command"); h.succeed(); }
static void fuelRegistered(GameTestHelper h) { h.assertTrue(h.getLevel().fuelValues().burnDuration(new ItemStack(PSItems.DRIED_CANNABIS_LEAVES)) > 0, "fuel"); h.succeed(); } // use whichever item the current fuel list registers first
static void compostRegistered(GameTestHelper h) { h.assertTrue(ComposterBlock.COMPOSTABLES.getFloat(PSItems.CANNABIS_SEEDS) > 0f, "compost"); h.succeed(); }
static void placedFeaturesExist(GameTestHelper h) { var reg = h.getLevel().registryAccess().lookupOrThrow(Registries.PLACED_FEATURE); for (var key : PSWorldGen.ALL_PLACED) h.assertTrue(reg.get(key).isPresent(), key.toString()); h.succeed(); }
static void dealerTradesPresent(GameTestHelper h) { /* VillagerTrades.TRADES (or NeoForge-merged equivalent) for PSTradeOffers dealer profession level 1 is non-empty */ }
```

- [ ] **Step 2:** Run `./gradlew :neoforge:runGameTestServer`. Expected: the new tests FAIL on NeoForge and PASS on Fabric.
- [ ] **Step 3:** Implement the helper and its implementations.
- [ ] **Step 4:** Run `./gradlew :fabric:runGametest :neoforge:runGameTestServer`. Expected: all pass on both loaders.
- [ ] **Step 5:** Commit: `feat: NeoForge parity for commands, worldgen, trades, fuel, compost, flammability, stripping`.

### Task 11: NeoForge client parity (shaders, renderers, particles, tints)

**Files:**
- Create: `common/.../platform/ClientHelper.java` with:
  - `<T extends BlockEntity> void registerBlockEntityRenderer(BlockEntityType<? extends T> type, BlockEntityRendererProvider<T> provider)`
  - `<T extends Entity> void registerEntityRenderer(EntityType<? extends T> type, EntityRendererProvider<T> provider)`
  - `<T extends ParticleOptions> void registerParticleProvider(ParticleType<T> type, Function<SpriteSet, ParticleProvider<T>> factory)`
  - `void registerReloadListener(Identifier id, PreparableReloadListener listener)`
  - `void registerBlockRenderLayer(Block block, ChunkSectionLayer layer)` (or the 1.21.11 equivalent type)
  - `void registerItemTintSource(...)`, using the 1.21.11 item tint registration type
  - `<M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void registerMenuScreen(MenuType<M> type, MenuScreens.ScreenConstructor<M, S> ctor)`
  - It is exposed as `Services.client()`. It is loaded lazily, and only from client entrypoints, so dedicated servers never load it.
- Modify: the registration lists from Task 5 (`PSRenderers`, `PSParticleFactories`, `PSScreens`, `ShaderLoader`) so they call `ClientHelper` from common.
- Fabric implementation: `BlockEntityRenderers`, `EntityRendererRegistry`, `ParticleFactoryRegistry`, `ResourceManagerHelper`, `BlockRenderLayerMap`, and `MenuScreens` through an invoker.
- NeoForge implementation: `EntityRenderersEvent.RegisterRenderers`, `RegisterParticleProvidersEvent`, `AddClientReloadListenersEvent` (closes the TODO at the old `OrangeSunshineNeoForgeClient.java:97`), `RegisterMenuScreensEvent`, and the 1.21.11 color and tint registration events.
- Implement the item tints marked TODO at the old `OrangeSunshineFabricClient.java:47` on both loaders.
- Modify: `dev-tools/run_client_smoke.sh` and the `smokeClient` task. Add `:neoforge:smokeClient`, which runs the NeoForge client and checks for the same `CLIENT_SMOKE_OK` marker and `Post-effect shader pipeline:` count (6).

- [ ] **Step 1:** Run `./gradlew :neoforge:smokeClient`. Expected: FAIL (shaders not loaded).
- [ ] **Step 2:** Implement the helper, both implementations and the tints.
- [ ] **Step 3:** Run `./gradlew :fabric:smokeClient :neoforge:smokeClient`. Expected: both pass with all post shaders loaded. Also open a world on each loader and apply `/drug set @s lsd 1` (adjust the drug ID to the registered LSD type). Confirm that visuals render and the screen is not black. Take a screenshot as evidence.
- [ ] **Step 4:** Commit: `feat: NeoForge client parity for renderers, particles, screens, shaders and tints`.

### Task 12: CI

**Files:**
- Create: `.github/workflows/build.yml`. It runs on push and pull request, on `ubuntu-latest`, with JDK 21 (temurin) and the Gradle cache action. Its steps:
  1. `./gradlew build` (includes `check`, `verifyReleaseJar`, `:common:test` and `buildSrc` tests);
  2. `./gradlew :fabric:runGametest :neoforge:runGameTestServer`;
  3. `./gradlew :fabric:prodServerSmoke :neoforge:prodServerSmoke`;
  4. upload the jars from both loader modules as artifacts.
- Do not add any publish step.

- [ ] **Step 1:** Write the workflow.
- [ ] **Step 2:** Validate it locally with `actionlint` if available. Otherwise run `python3 -c "import yaml,sys; yaml.safe_load(open('.github/workflows/build.yml'))"`. Expected: no errors.
- [ ] **Step 3:** Run the same commands locally in order. Expected: all succeed.
- [ ] **Step 4:** Commit: `ci: build, tests, GameTests and production smoke on every push`. Do not push. Pushing needs owner approval.

## Exit criteria (design phase 1)

- Both release jars pass `verifyReleaseJar`, and their production servers reach `Done (`.
- All migrated recipes and loot tables load on both loaders (GameTests).
- Drug effects render on both loaders (client smoke plus a manual screenshot).
- Recipe-viewer display moves to Plan 6. EMI has no 1.21.11 release, so Plan 6 targets JEI and REI there.
