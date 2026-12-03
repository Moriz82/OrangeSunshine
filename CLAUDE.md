# OrangeSunshine Remaster (Minecraft 1.21.11)

## Docs
- Spec: docs/superpowers/specs/2026-12-03-orangesunshine-remaster-design.md
- Plan 1: docs/superpowers/plans/2026-12-03-plan-1-foundation-1.21.11.md

## Layout
Native MultiLoader build (no Architectury). Convention plugins in `buildSrc/`.
- `common/`: vanilla-only code and all assets/data, compiled against NeoForm (ModDevGradle vanilla mode). No loader API on its classpath.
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
- Unit tests: `./gradlew :common:test`
- Dev server: `./gradlew :fabric:runServer --args=nogui` (or `:neoforge:runServer`)
- Smoke test: `bash dev-tools/smoke-test.sh`

## Registration notes
- Block props need `.setId(blockKey("name"))`, item props need `.setId(itemKey("name"))` (NPE without it).
- Register during the loader's registry event (NeoForge RegisterEvent).
