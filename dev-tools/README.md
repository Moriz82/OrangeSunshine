# dev-tools

Automated development and QA tooling for Orange Sunshine.

## QA workflows

Use `dev-tools/run-qa.sh` for a practical runtime + visual validation pass.

```bash
# Runtime checks for all loaders
bash dev-tools/run-qa.sh

# Runtime checks only for fabric
bash dev-tools/run-qa.sh --loader fabric

# Runtime + singleplayer visual pass on fabric, with client auto-launch
bash dev-tools/run-qa.sh --loader fabric --visual singleplayer --launch-client

# Runtime + both visual checklists on fabric
bash dev-tools/run-qa.sh --loader fabric --visual both --launch-client

# Runtime checks only, skipping compile if you already built
bash dev-tools/run-qa.sh --loader neoforge --skip-build
```

Artifacts are written under:
- `dev-tools/qa/artifacts/<timestamp>/<loader>/runtime/...`
- `dev-tools/qa/artifacts/<timestamp>/<loader>/visual/<scenario>/...`

To skip runtime checks and only run visual verification:

```bash
bash dev-tools/qa/run-qa-visual.sh --loader fabric --scenario dev-tools/qa/scenarios/visual/singleplayer.json
```

## smoke-test.sh

Main runtime smoke-test pipeline. Builds the mod, starts a loader dev server/client, runs RCON checks, optional JSON scenario suites, and analyses logs.

```bash
# Full run (build + server + RCON + scenario + log check)
bash dev-tools/smoke-test.sh --loader fabric

# Optional scenario dir and report output
bash dev-tools/smoke-test.sh --loader forge --scenario-dir dev-tools/qa/scenarios/runtime --artifact-prefix /tmp/qa-report

# Client mode — launch dev client on DISPLAY=:0 and monitor its log
bash dev-tools/smoke-test.sh --loader fabric --client

# Skip compile step
bash dev-tools/smoke-test.sh --loader neoforge --skip-build
```

## prod-smoke/prod_server_smoke.py

Production server smoke test for a release jar. It installs a real dedicated server from official sources (Fabric server launcher from meta.fabricmc.net plus Fabric API from Modrinth, or the NeoForge installer from maven.neoforged.net), adds the jar, writes `eula=true`, and starts the server with `nogui` on 127.0.0.1 with `online-mode=false`. After `Done (` it runs a villager window on the server console: it force-loads the spawn chunk, summons a farmer with 0 xp and no job site and a plain villager (the game must report `Summoned new Farmer` and `Summoned new Villager`), waits until the game time has advanced 200 ticks, checks that the farmer lost its job (proof that the villager brain ran) and sends `stop`. Villager brains load the targets of the villager-task mixins only at this point. It exits 0 when all of this passes and the server stops with exit code 0. It exits 1 on any failure line at any time: an ERROR or FATAL line, an uncaught exception, a stack trace, a `[STDERR]` line with an exception or a stack frame, `Mixin apply ... failed`, `@Mixin target ... was not found`, or `NoClassDefFoundError`. Downloads are cached in `build/prod-smoke/cache/`, the servers live in `build/prod-smoke/<loader>/`. `--check-log <file>` applies the line rules to a saved log. The unit tests (`test_prod_server_smoke.py`, with the stand-in server `fake_server.py`) run with `python3 -I -m unittest discover -s dev-tools/prod-smoke -p 'test_*.py'`.

```bash
# Through Gradle (builds the release jar and passes the pinned versions)
./gradlew :fabric:prodServerSmoke :neoforge:prodServerSmoke

# Directly
python3 -I dev-tools/prod-smoke/prod_server_smoke.py --loader fabric --mc 1.21.11 --jar fabric/build/libs/orangesunshine-fabric-1.21.11-1.0.0-alpha.1.jar
```

## prod-smoke/prod_client_smoke.py

Production client smoke test for a release jar. It first runs the production server smoke with the same jar, and the server's world (with the villagers of the villager window) becomes the singleplayer world `os_smoke`. It then builds a vanilla launcher layout in `build/prod-smoke/cache/launcher/`: the client jar, libraries and assets from Mojang (SHA-1 checked), plus the loader. Fabric uses the Fabric Loader client profile from meta.fabricmc.net and Fabric API from Modrinth in the mods folder. NeoForge uses the installer's client profile (`--install-client`). Asset objects are hard-linked from `--asset-source` stores (the Gradle tasks pass the Loom and NeoForm runtime asset caches) after a SHA-1 check of each object. Missing objects are downloaded.

The client starts in `build/prod-smoke/client-<loader>/` as an offline player with `--quickPlaySingleplayer os_smoke` and `--offlineDeveloperMode`. The smoke waits for `RENDERERS_OK`, `PARTICLES_OK`, `SHADERS_OK`, `CLIENT_SMOKE_OK`, `ENTITY_RENDERER_CHECK_OK`, the shader line with every registered post shader loaded and `joined the game`, keeps the client running for `--settle` seconds (default 20) and stops it with SIGTERM. Every line, also during the stop, goes through the client rules and the server smoke rules. The client opens a window, so the smoke needs a display and is not run in CI. It is verified on macOS only. Linux, also under `xvfb-run`, is untested: without an audio device the client may log an error that the strict rules fail. The log is `build/prod-smoke/client-<loader>/smoke.log`. The unit tests (`test_prod_client_smoke.py`, with the stand-in client `fake_client.py`) run with the prod_server_smoke command above.

```bash
# Through Gradle (builds the release jar and passes the pinned versions and asset stores)
./gradlew :fabric:prodClientSmoke :neoforge:prodClientSmoke

# Apply the client rules to a saved log (--dev: the rules of dev-tools/run_client_smoke.sh)
python3 -I dev-tools/prod-smoke/prod_client_smoke.py --check-log build/prod-smoke/client-fabric/smoke.log
```

## rcon.py

Minimal RCON client (Python stdlib, no dependencies).

```bash
python3 dev-tools/rcon.py list
python3 dev-tools/rcon.py --host 127.0.0.1 --port 25575 --password devtest give @a orangesunshine:flask 1
```

## check-logs.py

Scans a Minecraft log file for hard errors.

```bash
python3 dev-tools/check-logs.py fabric/run/logs/latest.log
```

## run-qa-visual.sh

Interactive visual pass runner for checklist-style screenshots.

```bash
# Visual-only singleplayer checklist
bash dev-tools/qa/run-qa-visual.sh --loader fabric --scenario dev-tools/qa/scenarios/visual/singleplayer.json

# Visual-only local server checklist
# Start or keep a local server running first (forge/neoforge/fabric), then run:
bash dev-tools/qa/run-qa-visual.sh --loader fabric --scenario dev-tools/qa/scenarios/visual/local_server.json --launch-client

# Choose screenshot backend
bash dev-tools/qa/run-qa-visual.sh --snapshot-tool grim --snapshot-delay 1
```

## run_scenario.py

Python scenario executor for smoke-test runtime checks.

- Loads JSON steps from `dev-tools/qa/scenarios/runtime/*.json`
- Runs each command over RCON and validates output via regex checks
- Returns non-zero on first failing step
- Can write JSON report via `--report`

## QA scenarios

- `dev-tools/qa/scenarios/runtime/core.json`
- `dev-tools/qa/scenarios/visual/singleplayer.json`
- `dev-tools/qa/scenarios/visual/local_server.json`
