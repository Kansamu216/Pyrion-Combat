# Releasing Pyrion Combat

1. Run `.\gradlew.bat clean build runGameTestServer` with Java 21 for standalone checks.
2. To check integration, rebuild with `-PpyrionJar=<path-to-main-jar>` and the matching main mod.
3. Inspect `META-INF/neoforge.mods.toml` and verify the JAR contains only the combat mod.
4. Keep the combat release prerelease until a clean standalone client and a main-mod integration client have both been checked.

The combat JAR is a separate optional download. It must not bundle the main mod, Pyrion Engine, Create, or Flywheel.
