# Orange Sunshine

A Minecraft mod that adds drugs, their production chains, and associated effects. Available for **Fabric** and **NeoForge**.

> **Current version:** 1.21.11 · alpha
> **Java:** 21

---

## Features

### Substances

| Substance | Source | Consumption |
|---|---|---|
| Cannabis | Grow → dry → roll | Joint, pipe, bong |
| Tobacco | Grow → dry → process | Cigarette, cigar, pipe |
| Coca / Cocaine | Grow → dry → extract | Snort (cocaine powder) |
| LSD / Psychedelics | Chemical synthesis | Vial |
| Peyote | Grow (cactus-like) | Peyote joint |
| Alcohol | Ferment → distill | Flask, bottle, mug |
| Caffeine | Coffee beans | Brewed coffee |
| Kava | Brew | Drink |
| Atropine | Belladonna / Jimsonweed | Extract |
| Bath Salts | Chemical synthesis | Inject |
| Harmonium | Rare / crafted | Special |

### Drug Effects

Each substance has its own influence system with escalating levels:
- **Visual:** motion blur, depth of field, color shifts, lens flare, heat distortion
- **Gameplay:** message distortion, altered movement, hunger/fatigue changes
- **Hallucinations:** entity hallucinations, drifting camera, reality rifts
- **Social:** drug dealers, addicts, and drug-aware villager trades

### Plants & World Generation

New plants spawn naturally in appropriate biomes:
- **Cannabis** — forests, plains, hills
- **Tobacco** — same as cannabis
- **Coca** — jungle (requires water)
- **Coffea** — forest biomes
- **Hops** — forests, hills
- **Morning Glory** — flower forest, meadow, lush caves
- **Belladonna** — dark forest
- **Jimsonweed** — jungle / sparse jungle
- **Peyote** — savanna, badlands, deserts
- **Agave** — badlands, deserts
- **Juniper tree** — dry hills and forests

New ores:
- **Sulfur Ore, Salt Deposit, Pyrolusite, Phosphorus Ore** — overworld underground

### Production Blocks

| Block | Purpose |
|---|---|
| Mortar & Pestle | Grinding raw materials |
| Drying Table | Drying plants |
| Mixing Table | Combining substances |
| Distillery | Distilling alcohol |
| Barrel (6 wood types) | Fermenting / aging |
| Flask | Storing fluids |
| Wooden Vat (Mash Tub) | Mashing |
| Tray, Bunsen Burner, Lattice | Processing / growing support |
| Bottle Rack | Storage display |

### Items (100+)

Raw materials, dried plants, chemical compounds, smoked/consumed items, containers, and more. Includes:
- **Smokeable:** joint, peyote joint, cigarette, cigar, pipe, bong
- **Drinkable:** flask, obsidian bottle, filled glass bottle, filled bowl, wooden mug
- **Injectable:** syringe items
- **Chemical compounds:** LSD-25, ALD-52, mescaline, and many others (as vials/powders)
- **Miscellaneous:** rift jar, paper bag, harmonium crystal

### Commands

```
/drug set <player> <type> <level>
/drug add <player> <type> <amount>
/drug lock <player> [type]
/drug unlock <player> [type]
/hallucinate <player> <type>
/vomit <player>
```

---

## Installation

### Fabric
1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1+
2. Install [Fabric API](https://modrinth.com/mod/fabric-api) for 1.21.11
3. Drop the `-fabric` jar into your `mods/` folder

### NeoForge
1. Install NeoForge 21.11.48+
2. Drop the `-neoforge` jar into your `mods/` folder

---

## Building from Source

**Requirements:** Java 21 (`JAVA_HOME` pointing to a JDK 21)

```bash
# All loaders
./gradlew build

# Fabric only
./gradlew :fabric:build

# Run dev server (Fabric)
./gradlew :fabric:runServer

# Run dev client (Fabric)
./gradlew :fabric:runClient
```

### Automated smoke tests (“full stack” quick path)

Run these before pushing anything that touches rendering or shaders:

```bash
# 1) Fast — Java only
./gradlew :fabric:compileJava

# 2) Client bootstrap + post-shader pipeline, per loader (DISPLAY or xvfb-run on Linux)
./gradlew :fabric:smokeClient :neoforge:smokeClient
# same as: bash dev-tools/run_client_smoke.sh fabric (or neoforge)
# without JAVA_HOME the script uses /usr/libexec/java_home -v 21 on macOS

# 2b) Release jars on the real loaders: production server, then production client in a world
./gradlew :fabric:prodServerSmoke :neoforge:prodServerSmoke
./gradlew :fabric:prodClientSmoke :neoforge:prodClientSmoke   # opens a window, verified on macOS only (Linux/xvfb untested), not in CI

# 3) Orchestrator: compile + client smoke + optional server RCON scenarios
python3 dev-tools/visual_test/run_visual_tests.py --tier smoke   # compile + client
python3 dev-tools/visual_test/run_visual_tests.py --tier full    # + server + capture hooks

# Legacy: full build + server + RCON
bash dev-tools/smoke-test.sh
bash dev-tools/smoke-test.sh --skip-build
```

`smokeClient` runs the dev client until it logs `CLIENT_SMOKE_OK`, `Orange Sunshine render pipelines:` and the entity renderer check, then stops it. It checks that **every render pipeline** is valid (`R2Pipelines.warmUp` logs `N of 7 valid` at the end of every resource reload, also while sober, so the smoke keeps no copy of the count), that the loader client registrations reached the game (on NeoForge, `CLIENT_SMOKE_OK` appears only after every queued registration was replayed and the first `AddLayers` event added every villager layer) and that every `orangesunshine` entity type has a renderer (`ENTITY_RENDERER_CHECK_OK`; a type without one crashes any client that sees it), and fails on known regressions (e.g. `USAGE_COPY_DST` UBO crashes). It does **not** prove pixels are correct—after changes, still open a world and confirm the screen is not black.

**Rendering note:** the screen passes (the R2 backend in `client/render/backend/r2`) must run in `GameRenderer` **before** the GUI depth clear (same phase as vanilla’s `postEffectId`). Running them from the HUD mixin or at `render` tail caused double processing and black screens.

---

## Configuration

In-game settings screen (accessible via ModMenu on Fabric or the mod config button):
- **Visuals** — shaders, overlays, depth of field, motion blur, sun flare
- **Sounds** — drug theme music
- **Gameplay** — message distortion, harmonium, rift jars
- **Balancing** — world generation rates for each plant/ore

---

## Links

- [CurseForge](https://www.curseforge.com/minecraft/mc-mods/orange-sunshine)
- [Issues](https://github.com/Moriz82/OrangeSunshine/issues)
- [Source](https://github.com/Moriz82/OrangeSunshine)

## License

GPL-3.0-only. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

## Credits

Orange Sunshine is made by Moriz, lolrow and TripleHeadedSheep.

Some systems began from [Psychedelicraft](https://github.com/Ivorforce/Psychedelicraft) (Lukas Tenbrink, Sollace), used under the MIT License. The full notice is in [NOTICE](NOTICE).
