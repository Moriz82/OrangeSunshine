# Orange Sunshine Remaster: Design

Date: 2026-12-03
Status: approved 2026-12-03
Repo: `Moriz82/OrangeSunshine`, work branch `remaster` (from `1.21.11`)

## 1. Intent

Orange Sunshine is a Minecraft drug mod (crops, processing chains, substances, psychedelic screen effects). It started on Forge 1.12.2, was ported to Forge 1.16.5, and was later rebuilt for 1.21.11 on top of Sollace's Psychedelicraft Fabric port. The 1.21.11 rebuild lost most of the mod's own identity and is not in a working state.

The owner wants one remaster that:

- ships on every commonly played Minecraft version and loader,
- restores the original Orange Sunshine look and content,
- keeps the useful Psychedelicraft systems, restyled to match,
- carries every past bug fix and every recipe,
- refines the models and textures,
- renders faster and cleaner, and
- works alongside popular mods.

## 2. Current state (verified 2026-12-03)

| Branch | Loader / MC | Notes |
|---|---|---|
| `1.12.2` | Forge 1.12.2 | Original mod. About 88 own Java files plus a copied Ivorius toolkit (281) and ported Psychedelicraft code (80). Own GLSL shaders. Backport fixes from March 2026. |
| `1.16.5` | Forge 36.x | 130 own Java files. The whole `build/` folder is committed (about 23k files). Four working machines with recipe types and GUIs, JEI support, ShmokeStackz and Dr.Fleur villagers, its own shaders. |
| `1.20.2` | Forge | Abandoned ("giving up on porting renderer"). |
| `1.20.4` | Fabric | Psychedelicraft port renamed. |
| `1.21.11` | Architectury layout | Default branch. Derived from 1.20.4. About 350 Java files. |

Known defects in `1.21.11`:

1. **The CurseForge 1.21.11 Fabric file is a dev jar.** It has 139 files, no `assets/` or `data/`, and Mojang-named classes. It cannot load in production.
2. **Data files use the old layout.** They sit in pre-1.21 folders (`recipes/`, `loot_tables/`, `advancements/`, `structures/`, `tags/items|blocks|...`), and recipes use the pre-1.20.5 JSON format. Recipes, loot tables, tags and advancements most likely do not load.
3. **26 recipes reference recipe types that are no longer registered:** compressor, extractor, fridge and the old drying table.
4. **Forge and NeoForge are incomplete:**
   - Networking is a no-op stub, so the client never receives drug state.
   - The NeoForge post-shader loader is a TODO.
   - Forge registers into frozen registries.
   - Fabric API is referenced from 19 shared files. `JsonConfig` calls `FabricLoader` and will crash on NeoForge.
   - Reflection uses Mojang names, which break under intermediary in production Fabric.
5. **Identity loss:**
   - 238 textures come from Psychedelicraft, and 35 original Orange Sunshine textures are unreferenced.
   - The fridge, compound extractor and compound compressor are plain blocks.
   - ShmokeStackz, Dr.Fleur, `peyote_seeds`, the peyote plant, the shroom crops and ergot wheat are missing.
   - The BUMPY, HUE_AMPLITUDE and radial blur effects are missing.
   - Mechanics are missing: poppy shearing to opium bottles, shovel-on-wood root bark, and the compost registry.
   - Registry IDs were renamed without aliases: `weed_*` to `cannabis_*`, `lsd_bottle` to `lsd25`, `orangesunshine_bottle` to `ald52`, `coca_leaf` to `coca_leaves`, `*_shrooms` to `*_magic_mushrooms`. The drug ID `coccaine` is misspelled.
   - Psych tools and armor are plain items.
6. **Rendering:**
   - 10 separate full-screen post chains, processed with `GraphicsResourceAllocator.UNPOOLED` every frame.
   - Per-frame allocations in `LoadedShader`.
   - Frame delta is passed where partial tick is expected, which causes jitter.
   - Hallucination `render()` methods are empty.
   - "Motion blur" is a GUI fill.
   - `MixinLivingEntityRenderer` silently targets an old signature (`require = 0`).
   - Raw `GlStateManager` calls remain.
7. **Old fixes were never carried over:** none of the bug fixes from 1.16.5 or 1.12.2 reached 1.21.11. Issue #2 (ayahuasca should be drunk, not smoked) is open.
8. **Repo clutter:** `.class` files, an extracted fabric-networking jar, logs containing home paths, an 8 MB `mappings.tiny`, text dumps, test scratch files, a broken gitlink. No CI and no tests.
9. **License mismatch:** the repo `LICENSE` names only Lukas Tenbrink (MIT). CurseForge lists All Rights Reserved.

## 3. Goals

- Ship Orange Sunshine on these targets:

  | MC | Loaders | Java |
  |---|---|---|
  | 1.20.1 | Fabric, Forge, NeoForge (the Forge jar, tested on NeoForge 1.20.1) | 17 |
  | 1.21.1 | Fabric, Forge, NeoForge | 21 |
  | 1.21.11 | Fabric, Forge, NeoForge | 21 |
  | latest stable 26.x (26.3 today, 26.4 if final when that phase starts) | Fabric, Forge, NeoForge | 25 |
  | 1.16.5 | Forge, Fabric (legacy build, same branch) | 8 |
  | 1.12.2 | Forge (legacy build, same branch; no official Fabric or NeoForge exists) | 8 |

  Owner decision (2026-12-04): every loader that exists for a version: Fabric, Forge and NeoForge. A release is one jar per loader and version, holding only this mod and no bundled dependencies, with no sources jar. One project and one branch (`main-remastered`) hold every version.

- **Full feature parity on every target, including both legacy branches.** That covers all Orange Sunshine content, all retained Psychedelicraft systems, all recipes, the refined art, and every applicable compat integration.
- Restore the original Orange Sunshine identity. Its textures, items, machines, villagers, entities and effects are canonical. Retained Psychedelicraft systems (alcohol, brewing, barrels, distillery, effect engine, hallucinations, rift jar, and so on) stay but are restyled to the Orange Sunshine art style.
- Carry every known bug fix, close issue #2, and restore every recipe from all branches (deduplicated).
- **Realism.** Rebuild the drug engine, the effects and the shaders around real-world substance behaviour, using [PsychonautWiki](https://psychonautwiki.org/wiki/Main_Page) as the primary reference with a game spin (section 11A). Every in-game substance shows the effects its PsychonautWiki page lists.
- Make every heavy code path efficient, not just rendering: shaders, post effects, block-entity rendering, the drug tick, networking, fluids, worldgen and hallucinations. Targets:
  - zero extra GPU work while sober;
  - fewer full-screen passes;
  - no per-frame heap allocation in the render path;
  - no measurable server tick cost from idle machines or sober players.
- Coexist with shader mods, optimization mods, moving-block mods (Create contraptions and similar), recipe viewers and common content mods (section 15).
- Make it impossible to publish a broken jar again.

## 4. Non-goals

- No Minecraft versions other than those listed above. 1.21.2 to 1.21.4 and other intermediate versions are skipped.
- No Quilt-specific build. Quilt may load the Fabric jar, but it is not tested.
- No Forge build for 1.21.x or 26.x.
- No new substances beyond those in all branches plus the 1.16.5 `todo.txt` list (section 12), unless the owner asks later.
- **No armor, tools or weapons.** The psych armor, psych tools and the molotov cocktail are removed. Their old IDs are kept as aliases that turn into a harmless item, so old worlds load cleanly.
- No terrain or chunk shader replacement. All effects stay screen-space or entity-level.

## 5. Anti-goals (failure even if it "works")

- Psychedelicraft art visible in the shipped product.
- Any jar published without assets and data, or with dev mappings.
- Any GPU or CPU cost from effects while no drug is active.
- Hard runtime dependencies beyond Fabric API on Fabric. Compat must be optional.
- Mixins into Sodium-managed terrain rendering.
- Lost items in existing worlds because of ID changes.
- Each new version becoming a manual copy-paste port, which is what stalled 1.20.2.

## 6. Constraints

- Mojang removed obfuscation from 26.1. 26.x uses `net.fabricmc.fabric-loom` (no remap) and Java 25. 1.21.11 and older use `net.fabricmc.fabric-loom-remap`. Fabric API class names changed to Mojang names in 26.1.
- Rendering differs by era:
  - R1: 1.20.1 and 1.21.1 use `ShaderInstance`, program-based `PostChain` JSON, and GLSL 150.
  - R2: 1.21.11 uses `RenderPipeline` and `GpuDevice`, direct `RenderPipeline` passes with std140 uniform blocks, GLSL 330, persistent backend-owned render targets and render-state extraction (ruling R21: `post_effect` JSON and the vanilla target pool allocate every frame on 1.21.11).
  - R3: 26.x is like R2, plus ShaderC compilation (`#include`, `#version` first, explicit `in`/`out` locations), `GuiGraphicsExtractor`, `ChunkSectionLayer`, SDL input instead of GLFW, and an experimental Vulkan backend. No raw GL calls.
  - Legacy (R0): 1.12.2 and 1.16.5 use old GL and their own shader loaders.
- Libraries have dropped Forge after 1.20.x: Architectury API, JEI, REI, Jade and Curios.
- Psychedelicraft is MIT. Its copyright notices must be kept. The Ivorius toolkit copied into 1.12.2 is Apache 2.0 (Copyright 2016 Lukas Tenbrink), so its notice must also be kept.

## 7. Approaches considered (tooling)

1. **Stonecutter plus native loader toolchains (chosen).** One codebase, with a Stonecutter node per MC version. The layout is MultiLoader-style `common` / `fabric` / `neoforge` / `forge` (Forge on 1.20.1 only). It builds with Fabric Loom (remap or no-remap per node) and ModDevGradle (its `legacyforge` plugin for Forge 1.20.1), and publishes with Mod Publish Plugin.
   - Pros: no runtime API dependency, native toolchains, Forge 1.20.1 support, the most active community template.
   - Cons: more initial setup, and an own platform layer.
2. **Stonecutter plus Architectury Loom.** A smaller change from today. However, Architectury API has no Forge support after 1.20.4, and the current code does not use Architectury API anyway (it only uses the Gradle layout).
3. **One git branch per version (status quo).** Simple, but every fix must be ported by hand. This is the pattern that caused the 1.20.2 stall and the lost fixes.

The owner chose approach 1.

Legacy branches (1.12.2, 1.16.5) stay as separate branches, because their APIs and rendering cannot share the modern codebase. They implement the same feature specification as the modern code (see section 14).

## 8. Decisions (owner)

- Versions: everything in section 3.
- Identity: Orange Sunshine art and content are canonical. Psychedelicraft systems are kept and restyled.
- Art: Claude drafts all refined textures and models. The owner reviews them in batches.
- Tooling: Stonecutter plus native loaders.
- Legacy: fix bugs, refine art, restore all recipes, and reach full parity with modern.
- **Releases are per target, when done.** The owner archives the broken 1.21.11 CurseForge file now. Each target ships once it meets the release bar (section 17, phase 9). Modern targets ship long before legacy.
- **License:** GPL-3.0 for the remaster (details in section 9). The co-authors are high-school friends of the owner and must be credited.
- **Realism.** PsychonautWiki is the reference for recipes (with a game spin), effects and shaders. Every in-game substance shows its wiki effects. The engine is overhauled to be closer to realism. Graphics are overhauled to follow realism (art direction in section 13, still open).
- **Efficiency.** Heavy code, including shaders and rendering, is rebuilt to be highly efficient.
- **Compat.** Shader mods, optimization mods and moving-block mods (Create and similar) must work.
- **No armor or weapons.**
- **Canonical IDs** as proposed in section 9 are approved.
- **Potency.** Shown as plain tooltips per item, and doses stack (section 11A).
- **Substance scope.** The 1.16.5 `todo.txt` substances are in scope (section 12).
- **Art.** 16× true-to-life (section 13).
- **Design approved** by the owner on 2026-12-03.

## 9. Proposed calls (made by Claude, owner may correct)

- **Canonical registry IDs** are the original Orange Sunshine IDs from 1.16.5 (`weed_bud`, `lsd_bottle`, `orangesunshine_bottle`, `coca_leaf`, `brown_shrooms`, and so on).
  - The 1.21.11 names become aliases on modern targets.
  - The 1.12.2 names (`weed`, `weed_seed`, `lsd`, `orangesunshine`, `psych_legs`, ...) also become aliases on modern targets.
  - Each legacy branch keeps its own IDs, so existing worlds on that version keep working.
  - The misspelled `coccaine` drug ID is fixed and aliased.
  - No working 1.21.11 worlds exist, because the published jar is broken.
- **Drug engine.** Both old models are replaced by the realism engine in section 11A, on every target including legacy. Psychedelicraft used a decay-rate model, and 1.16.5 used a four-stage curve (attack, decay, sustain, release). The 1.16.5 curve maps naturally onto the new engine's onset, come-up, peak and offset phases.
- **World-warp effects** (`smallWaves`, `bigWaves`, `wiggleWaves`, `distantWorldDeformation`):
  - On modern targets they become screen-space displacement inside the distortion uber pass. This adds no pass and touches no terrain shader.
  - On legacy branches the true terrain warp stays, behind a config toggle, because OptiFine conflicts are possible there.
- **One block per machine role.** Where Orange Sunshine and Psychedelicraft both have a machine for the same role (for example, the drying table), keep one block. It gets Orange Sunshine art and the richer mechanic, the other ID becomes an alias, and its recipes convert. Machines with no counterpart (fridge, compound extractor, compound compressor) are restored as full block entities with menus, screens and recipe types.
- **Generated data.** All data (recipes, loot tables, tags, advancements, item model definitions, blockstates, worldgen JSON, biome modifiers, lang where practical) is generated by datagen per Stonecutter node and committed. Hand-written data JSON is not allowed in `src/main/resources/data`.
- **Common tags.** Tag namespaces are `c:` on Fabric and NeoForge, and `forge:` on Forge 1.20.1. Crops, seeds, foods and mineables are tagged so that Farmer's Delight, seasons mods and others pick them up without code.
- **License: GPL-3.0** (owner choice) for the remaster's code and assets, on all targets.
  - `LICENSE` holds the GPL-3.0 text. A `NOTICE` file keeps the MIT notices (Lukas Tenbrink for the original Psychedelicraft, Sollace for the Psychedelicraft Fabric port) and the Apache 2.0 notice (Ivorius toolkit, 1.12.2). Both licenses can be combined into a GPL-3.0 work.
  - The original Orange Sunshine code and art were All Rights Reserved (1.16.5 `mods.toml`). The owner confirmed on 2026-12-03 that the co-authors agree to GPL-3.0.
  - **Credits.** Moriz, `lolrow` and `TripleHeadedSheep` are credited as authors in `LICENSE`/`NOTICE`, `CREDITS.txt`, the README, `fabric.mod.json`, `neoforge.mods.toml`/`mods.toml` and `mcmod.info` on every target. The upstream authors (Lukas Tenbrink, Sollace) are credited in `NOTICE` and the README.
  - The owner changes the CurseForge license to GPL-3.0 at the first remaster release.
- **Publishing.** Mod Publish Plugin is configured for CurseForge and Modrinth. No upload happens without explicit owner approval for each release. Modrinth's content rules for drug-themed mods must be checked before listing (unverified).
- **Work location:** `/Users/moriz/Projects/OrangeSunshine`, branch `remaster`. Legacy work goes on `remaster-1.16.5` and `remaster-1.12.2`, branched from the existing legacy branches.

## 10. Architecture (modern codebase)

### 10.1 Layout

```
common/      shared code and assets (no loader imports)
fabric/      Fabric entrypoints and Services impls
neoforge/    NeoForge entrypoints and Services impls
forge/       Forge 1.20.1 only
versions/    Stonecutter nodes: 1.20.1, 1.21.1, 1.21.11, 26.x
art/         .bbmodel sources, palette, contact sheets (not shipped)
docs/        specs, plans, feature spec
```

The current package structure (`block`, `item`, `entity/drug`, `client/render`, `fluid`, `recipe`, `world/gen`, `compat`, and so on under `moriz.orangesunshine`) is preserved. Files move from root `src/` into `common/` without renaming packages.

### 10.2 Platform layer

A `Services` class loads loader implementations via `ServiceLoader`:

- `PlatformHelper`: loader name, dev environment, config directory, mod-loaded checks.
- `RegistryHelper`: deferred registration that works on all three loaders, plus registry aliases.
- `NetworkHelper`: vanilla `CustomPacketPayload` on 1.20.5+. Loader channels on 1.20.1.
- `EventHelper`: tick, player join/clone/respawn, server start, commands, villager trades, fuel, compost, flammability, stripping.
- `WorldgenHelper`: Fabric `BiomeModifications` on Fabric. Datagen'd biome modifiers on NeoForge and Forge.
- `ClientHelper`: renderers, screens, particles, color handlers, key mappings, reload listeners, HUD hooks, post-effect registration.

Common code must not import Fabric API, NeoForge or Forge classes. This is enforced by the build: `common` compiles against vanilla only.

### 10.3 Version differences

Small API differences use Stonecutter conditional comments. Large differences (the render backends) live in per-era source files selected by Stonecutter. There are no reflection lookups by Mojang name.

### 10.4 Config

Keep the existing JSON config with categories Visuals, Sounds, Gameplay and Balancing. The config directory comes from `PlatformHelper`. The config screen hooks in through ModMenu (optional) on Fabric and through the NeoForge/Forge config screen extension point. No hard config-library dependency.

## 11A. Realism engine and effect library

### Reference

[PsychonautWiki](https://psychonautwiki.org/wiki/Main_Page) is the primary reference for each substance. It provides:

- the subjective effects;
- the duration timeline per route (onset, come-up, peak, offset, after-effects);
- tolerance and cross-tolerance;
- dangerous interactions;
- the effect replications (images and GIFs), which define the target look of each visual effect.

The wiki's images and GIFs are used only as visual reference. They are not shipped in the mod.

### Substance data

- Each substance is a data file (`data/orangesunshine/substance/<id>.json`), generated by datagen from one source table and overridable by datapacks. A file holds:
  - routes of administration (smoked, drunk, eaten, insufflated, injected, blotter, and so on), each tied to the in-game items that use it;
  - the timeline per route, compressed into game time by a config factor (default chosen in balancing);
  - **Potency per item** (owner decision). Each consumable item has a fixed potency, and its tooltip describes it in plain words, for example "Potency: heavy" on a bottle or "Potency: light" on one bong rip. Doses taken close together add up: 1 bong rip is light, 3 rips are common, 1 tab is common, and a bottle is very intense. Internally potency maps to the tiers threshold, light, common, strong and heavy, which drive effect onset. No real-world milligram amounts appear in game.
  - tolerance build-up and decay, and cross-tolerance groups;
  - interactions with other substances, with gameplay consequences (nausea, slowness, blackout, damage) scaled by risk;
  - the effect list: effect ID, weight, and the dose tier at which it starts.
- Per-player state is a compact array indexed by substance. The server ticks only players with an active substance. It sends packets only when a dose, tier or phase changes, and the client evaluates the timeline curves locally, which keeps network traffic minimal.

### Effect library

Effects follow PsychonautWiki's subjective-effect taxonomy. Each effect is one module with a single intensity input (0 to 1):

- **Visual** (shader modules): colour enhancement, colour shifting and tinting, brightness alteration, tracers, after images, drifting (breathing, flowing, melting, morphing), symmetrical texture repetition, recursion, scenery slicing, environmental cubism and orbism, perspective and depth distortion, double vision, visual haze, frame-rate suppression, geometry (intensity follows the wiki's geometry levels), and internal and external hallucinations (hallucination entities).
- **Auditory:** enhancement, distortion and hallucinations, through the sound engine (filters, pitch, extra sounds).
- **Physical:** stimulation and sedation, motor control loss, nausea and vomiting, appetite changes, and temperature or pain effects as attribute or status changes.
- **Cognitive:** chat and message distortion, time distortion (HUD clock drift), thought loops, and memory suppression (HUD and inventory obscuring).

The feature spec lists, per in-game substance, every effect on its PsychonautWiki page and the module that implements it. If an effect cannot be shown in a game (for example, ego death), the spec names its closest gameplay equivalent, or records that it is omitted and why.

### Recipes and how-to notes

- Recipes follow each substance's real-world source category, with a game spin: plant, fungus, animal or mineral sources, processed through gamified machine steps (harvest, dry, grind, extract, purify, crystallise, dose form). The original chains in 1.16.5 `how-to-dmt.txt` and `how-to-lsd.txt` are the model for these.
- **Content rule** (owner decision 2026-12-03, replaces the earlier wording):
  - Original chains keep their real item names, including the existing reagent items: ergot to lysergic acid to LSD, opium and morphine, DMT, mescaline, cocaine, cannabis, and the existing ketamine chain.
  - No quantities, temperatures, conditions or procedure text appear anywhere: recipes, tooltips and how-to books. Potency words in tooltips are the only "amount" a player sees.
  - New synthetic substances follow the owner-approved chains in `.superpowers/research/synthetic-chains-approved.md` exactly: real product and natural-source names, with made-up intermediates that match no real chemical.
  - `docs/feature-spec.md` section 1 holds the full rule.
- **How-to notes** are vanilla written-book items titled "How to <substance>". They are found in loot chests and sold by the dealer villager, and they explain the in-game process. They need no extra dependency and work on every target, including legacy.

## 11. Rendering design

### 11.1 Structure

One interface, `DrugRenderBackend`, has three implementations: R1 for 1.20.1 and 1.21.1, R2 for 1.21.11, and R3 for 26.x. The drug state, effect intensities, interpolation and timing stay in shared code. A backend only turns a per-frame `EffectFrame` value (intensities plus uniforms) into GPU work.

### 11.2 Performance rules

- **Zero cost while sober.** If every effect intensity is 0, no post chain runs and no uniform upload happens.
- **Merge passes.** Single-pass effects are combined into a few uber passes with uniform toggles:
  - a colour pass: hue, saturation, contrast, colour shift, HUE_AMPLITUDE;
  - a distortion pass: heat, BUMPY, water distortion, double vision, kaleidoscope.

  Multi-pass effects (bloom, blur, depth of field, radial blur, recursion) remain separate. The target is at most 4 full-screen passes with all effects active, measured.
- **Pooled render targets.** No per-frame allocation, using persistent targets owned by the backend. Vanilla pool use is optional where it does not allocate per frame (ruling R21: on 1.21.11 the vanilla pool and `post_effect` JSON both allocate every frame).
- **No allocation in the render path.** No per-frame heap allocation (maps, arrays, lists, strings, `String.format`) and no per-entity streams. Uniform buffers are reused.
- **Correct timing.** Use partial tick for interpolation and a monotonic game-time value for shader time.
- **Photosensitivity.** The 3 Hz flash limit is on by default (ruling R23): no effect changes scene luminance faster than 3 Hz. The player can turn it off in the config.
- **Close eyes key.** The "Close eyes" key is unbound by default (ruling R23). While closed-eye visuals are active and the player has not closed their eyes, an in-game hint names the key.
- **No raw GL.** No raw GL state calls on R2/R3.
- **Hallucinations render.** Hallucinations draw through real entity render state on R2/R3, and through `EntityRenderer` on R1.
- **Hard-fail broken mixins.** Mixins whose target no longer exists must fail the build or the dev launch (`require = 1`), not fail silently.

### 11.3 Shaders

- All shaders are rewritten to the effect library in section 11A. Old shaders are kept only where they already meet the wiki reference and the performance rules.
- Each effect has one canonical GLSL body. Per-era wrappers (GLSL 150 program JSON for R1, 330 with uniform blocks for R2, ShaderC rules for R3) are either generated by a Gradle task or kept as thin hand-written wrappers. This is the builder's call.
- Shaders restored from the original mod: BUMPY, HUE_AMPLITUDE, radial blur, colour convolve, water distortion.
- Kept from Psychedelicraft: bloom, coloured bloom, blur, simple effects, digital, double vision, heat distortion, depth of field, underwater, zero matter, kaleidoscope recursion. Legacy unused assets (`shaders/program/*`, `shaders/core/*`, `shaders/geometry/*`) are removed or migrated.

### 11.4 Iris and Sodium

- Detect a shaderpack via the Iris API (`isShaderPackInUse`).
- Register custom pipelines with `assignPipeline` where the API exists.
- Offer a config option for effects under a shaderpack: full, reduced or off. Under a shaderpack the default is REDUCED until Iris testing decides otherwise (ruling R22).
- How the post passes composite over an Iris shaderpack is unverified and must be tested on each modern node.

## 12. Content specification

A single `docs/feature-spec.md` is the source of truth for all targets, including legacy. It lists every substance, item, block, machine, recipe, mechanic, entity, villager profession, worldgen feature, effect and command, with expected behaviour. It is built from:

- **Orange Sunshine content** (1.12.2 + 1.16.5):
  - Substances: cannabis/weed chain, tobacco, coca/cocaine, LSD and ALD-52 (`orangesunshine_bottle`), shrooms, peyote, ayahuasca, opium/poppy, nicotine, weed extract, codeine, cake bar, rig, bong.
  - Machines: fridge, compound extractor, compound compressor, OS drying table.
  - Entities and villagers: ShmokeStackz entity and villager, Dr.Fleur.
  - Mechanics: poppy shearing to cut poppy, then opium bottles 0 to 3; shovel on log for root bark; compost values.
  - Effects: BUMPY, HUE_AMPLITUDE, radial blur.
  - Worldgen: psych ore; wild ayahuasca, shrooms and San Pedro.
- **Retained Psychedelicraft systems:**
  - Alcohol and fluids: hop, wine grapes, agave, mash tub, barrels, distillery, flask, bottle rack, drinkware, fluids.
  - Plants and wood: juniper wood set, morning glory, belladonna, jimsonweed, coffea, tomatoes.
  - Minerals and ergot: sulfur, phosphorus, salt, pyrolusite, the ergot to LSD chain.
  - Machines: mortar and pestle, mixing table, bunsen burner, tray, iron drying table.
  - Misc: rift jar, reality rift, harmonium, drug dealer and addict trades, vomit, commands. The molotov is removed (section 4).
- **2026 additions:** Salvia, Kratom, Ketamine, 2C-B, opium pipe, mescaline tea, peyote joint.
- **1.12.2-only content:** `rye`, `mushroom_cubensis` and `psilocybin`. These are part of the union.
- **1.16.5 `todo.txt` substances** (owner: in scope, not yet implemented):
  - PCP, cake bar, PERC-30, meth, Valium, steroids, Xanax, oxycodone, 25B-NBOMe, fentanyl, flakka and heroin.
  - Ketamine, 2C-B, Salvia, alcohol and kratom already exist and are completed to the same standard.
  - Each one gets a PsychonautWiki-based substance file, its effects, potency tooltips and a fictionalised in-game production chain that follows the content rule in section 11A.
- **Fixes:** ayahuasca is drinkable (issue #2), and every item has a use (issue #1). Both `nic` and `weed_extract` become usable. The UX of pipe, bong and rig (bud held in the off hand) gets a tooltip and an in-game hint, because CurseForge users could not figure it out.
- **Recipes:** the union of all branches, deduplicated, with every recipe resolving to a registered type and registered items. Recipe count and validity are checked by automated tests.

## 13. Art

- **Direction (owner decision): 16× true-to-life.** Realism is defined by PsychonautWiki alone, and no other mod is the reference. Art uses real plant shapes and colours, real-looking containers and paraphernalia, and accurate product appearance, all at vanilla resolution so it blends with vanilla and other mods.
- Format: 16×16 pixel art for items and blocks, and 256² GUIs, matching the original resolution. The two oversized originals (`cake_bar` 448², `codeine` 320²) are redrawn at 16×16.
- The palette is extracted from the original Orange Sunshine textures and kept in `art/palette`.
- Claude drafts every texture and model:
  - Original Orange Sunshine assets are refined (clean outlines, consistent shading direction, palette-locked).
  - Psychedelicraft-only assets are redrawn in the Orange Sunshine style.
  - Missing assets are created.
- Block-entity and complex block models are authored as `.bbmodel` in `art/` and exported to JSON or Java models.
- Review happens in batches as contact sheets (each sprite at 1× and 8×, in-game screenshots where possible). The owner approves or touches up each batch before it ships.
- Textures are shared by every target. Model and item-definition JSON are generated per node by datagen.

## 14. Legacy branches (1.12.2, 1.16.5)

- Each branch implements the full `docs/feature-spec.md` on its own APIs. This includes Psychedelicraft systems, the restored Orange Sunshine content, all recipes, the refined art, and compat where the mod exists for that version: JEI on both, The One Probe or HWYLA on 1.12.2, and Jade or HWYLA on 1.16.5.
- Cleanup:
  - 1.16.5: remove the committed `build/`, `.gradle/` and `.idea/` folders.
  - 1.12.2: keep the Apache 2.0 notice of the copied Ivorius toolkit.
- Rendering uses the R0 era. The same effect list and the same performance rules apply where the API allows it (zero cost while sober, merged passes, no per-frame allocation).
- Toolchain is the builder's call (for example ForgeGradle or RetroFuturaGradle for 1.12.2, and ForgeGradle 5/6 or Unimined for 1.16.5). Builds must run on a current JDK targeting Java 8 bytecode.
- The legacy order is 1.16.5 first, because it is closer to the modern APIs, then 1.12.2.

## 15. Compatibility

| Mod | Integration |
|---|---|
| JEI, REI, EMI | Native recipe categories for every custom recipe type, on every target where each viewer exists. The existing EMI code is reused. |
| Jade / WTHIT | Machine progress and crop growth tooltips. |
| Farmer's Delight, Create, other content mods | Data-only optional recipes behind load conditions (`fabric:load_conditions`, `neoforge:conditions`, Forge conditions). |
| Serene Seasons and other seasons mods | Crop fertility through tags. |
| AppleSkin and diet mods | Replace the HEAD-cancellable `FoodData` getter mixin with a non-conflicting approach. |
| Sodium, Embeddium, Rubidium | No terrain mixins. Tested on every target where each exists. |
| Iris, Oculus | See 11.4. Oculus covers Forge 1.20.1. |
| Lithium, FerriteCore, ModernFix, Entity Culling | No conflicting mixins. Hallucination entities are culled correctly. Tested. |
| C2ME and other parallel worldgen mods | Worldgen features are thread-safe: no shared mutable state and no off-thread world access outside the generation region. |
| Create (contraptions) | Crops are harvestable by the mechanical harvester and plantable by the deployer. Every block survives being moved without losing data. Block-entity renderers draw correctly on moving contraptions. Machines pause safely while moving. Applies where Create exists (Forge/Fabric 1.20.1, NeoForge 1.21.1, later versions when released). |
| Flywheel | Optional instanced visuals for frequently placed block entities (barrels, drying tables, racks) where Flywheel exists. This is the builder's call, based on profiling. |
| Valkyrien Skies and other moving-ship mods | Best effort. Blocks and block entities do not assume static world positions. Tested where available. |
| ModMenu | Config screen entry. |
| Curios / Accessories | None planned. |

Every mixin is audited:

- Remove the empty ones (`MixinShaderProgram`, `MixinItemModels`, `MixinMouse`).
- Replace mixins with loader events where an event exists.
- Remove the `VoxelShape.clip` hot-path mixin if an alternative exists.

## 16. Verification

- **CI** (GitHub Actions) builds every node and loader on every push. It fails if regenerated data differs from the committed data.
- **Production jar check.** A Gradle task inspects each release jar. It fails unless the jar has `assets/` and `data/`, is remapped to the production namespace (or unobfuscated on 26.x), and includes mixin refmaps where needed. This prevents a repeat of the broken CurseForge upload.
- **GameTests** on Fabric and NeoForge (and Forge 1.20.1):
  - every recipe loads and resolves;
  - every item and block has a model, a texture, lang and loot;
  - drug state applies, ticks and decays;
  - client and server packet round trip;
  - each machine processes one recipe.
- **Client smoke.** The existing `dev-tools` smoke harness is extended per node. It launches the client, applies every drug and checks for errors and a non-black frame.
- **Performance check.**
  - A fixed test scene compares frame time sober against frame time with all effects.
  - The performance reference is the owner's Mac laptop (Apple Silicon, 18 GB) at 1080p (ruling R22).
  - A JFR allocation profile confirms no allocation in the render path.
  - A server profile (spark) of a test world with 100 idle machines and 20 sober players shows no measurable tick cost from this mod.
- **Compat smoke.** Each modern node is launched with Sodium + Iris (Fabric and NeoForge), JEI, and AppleSkin.

## 17. Phases and order

0. **Hygiene:** remove the repo clutter, switch to GPL-3.0 with credits (section 9), and add CI and the production jar check.
1. **Make 1.21.11 work** on Fabric and NeoForge in the current layout: platform layer, datagen, networking, NeoForge parity, reflection fixes. Exit criteria: both production jars load, all recipes appear in a recipe viewer, and effects are visible on both loaders. This build is not published on its own.
2. **Stonecutter conversion** with 1.21.11 as the main node. Then add the 26.x node (R3 backend).
3. **Content restoration** per `docs/feature-spec.md`, ID aliases and mechanics.
   - **Gate:** the owner reviews and approves `docs/feature-spec.md` before phase 3 and before any legacy work.
   - The spec lists every judgment call: recipe conflicts between branches, which mechanic wins when two machines merge, and new uses for items that do nothing today.
4. **Rendering rework** and the performance targets on R2 and R3.
5. **Art remaster.** Batches start after phase 0, run in parallel, and integrate as content lands.
6. **Compat.**
7. **Backport nodes:** 1.21.1 (R1 backend), then 1.20.1 with Forge and Fabric.
8. **Legacy parity:** 1.16.5, then 1.12.2.
9. **Release, per target.** A target ships when it meets the release bar:
   - the full `docs/feature-spec.md` is implemented on it;
   - all of its art batches are owner-approved;
   - all tests and the production jar check pass;
   - the owner approves the upload.

   The order is 1.21.11, 26.x, 1.21.1, 1.20.1, 1.16.5, then 1.12.2. Each release gets a changelog and goes out through Mod Publish Plugin.

## 18. Left to the builder

- Exact versions of Stonecutter, Loom, ModDevGradle, loaders and Fabric API at the time of each phase.
- The internal class design of the platform layer and render backends.
- Whether GLSL wrappers are generated or hand-written.
- The registry alias mechanism on each loader.
- Which effects merge into which uber pass, within the performance rules.
- GameTest structure and CI runner details.
- The legacy toolchain choice.

## 19. Risks

- **Scale.** Effectively six targets with four rendering eras, and two of them (the legacy branches) are separate full ports. The legacy work is the largest single cost.
- **26.x churn.** 26.4 is in pre-release, and the Vulkan backend is experimental. The R3 backend may need rework.
- **Iris compositing** with post chains is unverified.
- **Art quality.** Drafted pixel art may need owner touch-up. The batch reviews exist to catch this early.
- **Modrinth content rules** for drug themes are unverified.
- **Effect library size.** The PsychonautWiki effect lists are long. Each visual module must fit the pass budget through the uber-pass design. The feature spec may phase lower-priority effects.
