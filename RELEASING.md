# Releasing Pyrion Combat

1. Build the main mod first.
2. Build the combat JAR with `-PpyrionJar` pointing to the exact main JAR used for the release.
3. Run `gradlew.bat clean build` and verify that the output contains only the combat mod.
4. Run `tools/` checks and inspect `META-INF/neoforge.mods.toml`.
5. Keep the combat release prerelease until a clean standalone client and a main-mod integration client have both been checked.

The combat JAR is a separate optional download. It must not bundle the main mod, Pyrion Engine, Create, or Flywheel.
