# Pyrion Combat

[Download Beta 1](https://github.com/Kansamu216/Pyrion-Combat/releases/tag/v0.1.0-beta.1) · [Changelog](CHANGELOG.md) · [简体中文](README.zh-CN.md)

Roll past a swing, dodge underwater or catch a hit on your shield and counter. Swords, axes and spears each have their own techniques. Dodging and using a technique draw from the same stamina bar.

## Install

Minecraft Java 1.21.1 · Java 21 · NeoForge 21.1.268 or later in the 21.1.x series.

Put **pyrion-combat-0.1.0-beta.1.jar** in `mods`. For multiplayer, install the same version on the server and every client.

Combat runs on its own. Pair it with [Wandering Woods: Pyrion Beta 1](https://github.com/Kansamu216/Wandering-Woods-Pyrion/releases/tag/v0.1.0-beta.1) to use dodges, precise guards and counters in its boss fights.

## Default controls

| Key | Action |
| --- | --- |
| **V** | Roll on land or dodge underwater |
| **G** | Use the equipped weapon’s technique |

## Development

Build with Java 21 using `./gradlew clean build`. The default build uses API stubs. To check the integration against a local Pyrion JAR, add `-PpyrionJar=../Wandering-Woods-Pyrion/build/libs/pyrion-0.1.0-beta.1.jar`. The standalone JAR goes to `build/libs`.

Server mods can listen for combat events through `CombatImpactAdapter`.

[Contributing](CONTRIBUTING.md) · [Build and test](RELEASING.md) · [Code · MIT](LICENSE)
