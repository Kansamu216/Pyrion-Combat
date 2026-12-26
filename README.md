# Pyrion Combat

An optional combat mod for Minecraft 1.21.1.

It adds ground rolls, underwater and air dodges, stamina, precise guards,
counters, and weapon techniques for swords, axes, and spears.

Server-side integrations can consume the immutable `CombatImpact` contract
through `CombatImpactAdapter` channels for boss AI, skill rules, and effects.

## Download

- Version: **0.1.0-alpha.9**
- [GitHub Release](https://github.com/Kansamu216/Pyrion-Combat/releases/tag/v0.1.0-alpha.9)

## Installation

Put the JAR in `mods`. Install the same version on both sides of a multiplayer
connection.

Pyrion Combat runs independently. It does not require Wandering Woods: Pyrion,
Create, Flywheel, Pyrion Kinetics, Curios, or JEI.

When Wandering Woods: Pyrion `0.1.0-alpha.5` is installed, Combat enables the
boss hooks for dodges, precise guards, counters, and shared combat timing.

## Build

Use Java 21 and provide the main mod JAR for the optional compatibility API.

```powershell
.\gradlew.bat clean build `
  -PpyrionJar=D:/Minecraft-1.21.1-Mod/build/libs/pyrion-0.1.0-alpha.5.jar
```

The standalone JAR is written to `build/libs` and does not bundle the main mod.

## License

Source code: [MIT](LICENSE)

中文说明请参阅 [README.zh-CN.md](README.zh-CN.md)。
