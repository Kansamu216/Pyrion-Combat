# Pyrion Combat

Ground rolls, underwater dodges, precise shield counters, and weapon techniques for swords, axes, and spears.

**Version** `0.1.0-alpha.8` · Minecraft Java `1.21.1` · NeoForge `21.1.268+` · Java `21`

## Installation

Pyrion Combat is an optional standalone mod. Put the JAR in `mods` and install the same version on both sides of a multiplayer connection.

When Wandering Woods: Pyrion `0.1.0-alpha.5` is installed, the combat mod enables the boss-fight hooks for evasion, shield counters, and shared combat timing. Create, Flywheel, Kinetics, Curios, and JEI are not required by this mod.

Download the current prerelease from the [GitHub release page](https://github.com/Kansamu216/Pyrion-Combat/releases/tag/v0.1.0-alpha.8).

## Features

- Ground rolls, underwater dodges, air dodges, stamina, and emergency stops
- Sword, axe, and spear combo techniques
- Precise shield blocks and counterattacks
- Server-authoritative timing with client-side feedback
- Optional integration with Wandering Woods: Pyrion

## Build

Use Java 21 and provide the main mod JAR for the compatibility API.

```powershell
.\gradlew.bat clean build -PpyrionJar=D:/Minecraft-1.21.1-Mod/build/libs/pyrion-0.1.0-alpha.5.jar
```

The output is written to `build/libs`. The JAR is standalone and does not bundle the main mod.

## License

The combat mod source is licensed under the [MIT License](LICENSE).
