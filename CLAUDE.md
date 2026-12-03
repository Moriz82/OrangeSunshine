# OrangeSunshine Remaster (Minecraft 1.21.11)

## Docs
- Spec: docs/superpowers/specs/2026-12-03-orangesunshine-remaster-design.md
- Plan 1: docs/superpowers/plans/2026-12-03-plan-1-foundation-1.21.11.md

## Layout
Currently an Architectury multi-loader layout: real code in root `src/`, modules `common/ fabric/ forge/ neoforge/`.
Plan 1 converts this to a native MultiLoader build. Check the plan before changing build files.
Package: moriz.orangesunshine

## Storage rule
Nothing heavy on the internal disk. Run every Gradle command with:
`GRADLE_USER_HOME=/Volumes/SillyM.2/.gradle-home ./gradlew ...`
JDK 21: /Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home

## Commands (today)
- Compile: `./gradlew :fabric:compileJava`
- Build: `./gradlew build`
- Smoke test: `bash dev-tools/smoke-test.sh`

## Registration notes
- Block props need `.setId(blockKey("name"))`, item props need `.setId(itemKey("name"))` (NPE without it).
- Register during the loader's registry event (NeoForge RegisterEvent).
