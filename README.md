# Pyrion Combat

Roll past attacks, dodge underwater and turn a well-timed block into a counterattack. Swords, axes and spears each have their own techniques. Dodges and weapon techniques draw from the same stamina bar.

Play standalone or install Wandering Woods: Pyrion for boss encounters.

[Download Beta 1](https://github.com/Kansamu216/Pyrion-Combat/releases/tag/v0.1.0-beta.1) · [Changelog](CHANGELOG.md) · [简体中文](README.zh-CN.md)

## Installation

Use Minecraft 1.21.1, Java 21 and NeoForge 21.1.268 or later in the 21.1.x series.

Put the JAR in `mods`. Install the same version on both sides of a multiplayer
connection.

Pyrion Combat runs independently. It does not require Wandering Woods: Pyrion,
Create, Flywheel, Pyrion Kinetics, Curios, or JEI.

When Wandering Woods: Pyrion `0.1.0-beta.1` is installed, Combat enables the
boss hooks for dodges, precise guards, counters, and shared combat timing.

## Integration

Server mods can use `CombatImpactAdapter` to receive combat events for boss AI, skills and effects.

## Build

Use Java 21. The default build uses API stubs. To check against the game mod, pass its JAR as shown below.

```powershell
.\gradlew.bat clean build `
  -PpyrionJar=../Wandering-Woods-Pyrion/build/libs/pyrion-0.1.0-beta.1.jar
```

The standalone JAR is written to `build/libs` and does not bundle the main mod.

## License

Source code: [MIT](LICENSE)
