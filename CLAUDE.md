# OrangeSunshine Remaster (Minecraft 1.21.11)

## Docs
- Spec: docs/superpowers/specs/2026-12-03-orangesunshine-remaster-design.md
- Plan 1: docs/superpowers/plans/2026-12-03-plan-1-foundation-1.21.11.md

## Layout
Native MultiLoader build (no Architectury). Convention plugins in `buildSrc/`.
- `common/`: vanilla-only code and all assets/data, compiled against NeoForm (ModDevGradle vanilla mode), without the NeoForge or Fabric API. The build enforces it: `:common:checkCommonImports` (part of `check`) fails on `import net.neoforged|net.fabricmc|net.minecraftforge|com.sollace` under `common/src`.
- `fabric/` (Fabric Loom remap) and `neoforge/` (ModDevGradle) compile the common sources into their own jar and hold only loader wiring.
- Single mixin config: `common/src/main/resources/orangesunshine.mixin.json`.
Check the plan before changing build files.
Package: moriz.orangesunshine

## Storage rule
Nothing heavy on the internal disk. Run every Gradle command with:
`GRADLE_USER_HOME=/Volumes/SillyM.2/.gradle-home ./gradlew ...`
JDK 21: /Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home

## Commands (today)
- Compile: `./gradlew :fabric:compileJava :neoforge:compileJava`
- Build: `./gradlew build` (jars in `fabric/build/libs`, `neoforge/build/libs`)
- Unit tests: `./gradlew :common:test` (buildSrc: `./gradlew -p buildSrc test`, dev tools: `python3 -I -m unittest discover -s dev-tools/<dir> -p 'test_*.py'` for `playtest` and `prod-smoke`, also run in CI)
- GameTests (`common/.../test/PSGameTests.java`, add each test to `ALL`, and a `@GameTest` stub in `fabric/.../FabricGameTests.java`): `./gradlew :fabric:runGametest :neoforge:runGameTestServer`
- Release jar check: `./gradlew verifyReleaseJar` (part of `check`). Test code never ships: release jars leave out every `moriz.build.JarVerifier.TEST_CODE` prefix (`moriz/orangesunshine/test/` and the loader GameTest classes). Put new test-only classes there, or add their prefix to `TEST_CODE`. Shipped classes must not name them.
- Production server smoke: `./gradlew :fabric:prodServerSmoke :neoforge:prodServerSmoke` (official server, downloads cached in `build/prod-smoke/cache/`, logs in `build/prod-smoke/<loader>/smoke.log`)
- Production client smoke (opens a window, verified on macOS only, Linux/xvfb untested, not in CI): `./gradlew :fabric:prodClientSmoke :neoforge:prodClientSmoke` (runs the production server smoke for the world, then the real client from the release jar in a vanilla launcher layout under `build/prod-smoke/cache/launcher/`; log in `build/prod-smoke/client-<loader>/smoke.log`)
- Dev server: `./gradlew :fabric:runServer --args=nogui` (or `:neoforge:runServer`)
- Client smoke (needs a display, one client at a time): `./gradlew :fabric:smokeClient :neoforge:smokeClient` (log in `build/smoke/client_smoke_<loader>.log`)
- Smoke test: `bash dev-tools/smoke-test.sh`

## Registration notes
- Block props need `.setId(blockKey("name"))`, item props need `.setId(itemKey("name"))` (NPE without it).
- Register during the loader's registry event (NeoForge RegisterEvent).

## Conventions
- No per-file credit, author or copyright headers in source files; credits live in README.md, legal notices in LICENSE/NOTICE.
