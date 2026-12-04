# Playtest findings

## Common-mods dev profile (`-PcommonMods=true`)

- No common mod was dropped. Every mod in the planned set has a 1.21.11 build on its loader.
- EMI has no 1.21.11 build on any loader. It is not in the set. REI stays off by default.
- Mod Menu has no NeoForge build, so the NeoForge set has no Mod Menu.
- JEI, mezzconfig and AppleSkin use Modrinth version ids in `gradle.properties`. Their
  `version_number` is the same on both loaders, and Gradle resolved the NeoForge jar for the Fabric run.
- Iris 1.10.8 on NeoForge crashes the dev client (`ClassCastException`, `ValidationGpuDevice` to
  `GlDevice`). The NeoForge dev run wraps the GPU device in a validation layer. A flag run sets
  `enableB3DValidationLayer = false` in `neoforge/run/config/neoforge-client.toml` and restores the file after the run.
- `:neoforge:runGameTestServer` writes no JUnit XML. `dev-tools/playtest/report.py` reads
  `neoforge/build/gametest/junit.xml` when it exists. Task 2 must add the writer.
