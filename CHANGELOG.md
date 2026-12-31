# Pyrion Combat changelog

## [Pyrion Combat 0.1.0 Beta 1](https://github.com/Kansamu216/Pyrion-Combat/releases/tag/v0.1.0-beta.1)

- Removed the extra amethyst chime that played when a counterattack landed.

All 26 standalone GameTests passed. We also checked client startup with Wandering Woods: Pyrion and Pyrion Kinetics.

## Combat 0.1.0 Alpha 9

- Added `AttackDescriptor` and server-side `CombatImpact` events. `CombatImpactAdapter` routes events to boss AI, skills and effects.
- Added hit and miss feedback through particles, sound and recoil in first and third person.
- Prevented hit feedback from overlapping rolls, underwater dodges and timed guards.
- Verified compilation and standalone links. All 26 standalone tests passed, covering impact results, feedback, event routing and error isolation. Checks covered 1,010 combinations of attack sequences and starting stamina.

Client footage, integration tests and multiplayer latency checks were still pending at this stage. The Forge 1.20.1 port had yet to begin.

## Combat 0.1.0 Alpha 8

- Added standalone builds with five languages, a Gradle wrapper and a standalone test entry point. Boss integration supported Wandering Woods: Pyrion Alpha 5.
- Added per-player feature negotiation. Basic dodges worked even when the weapon technique channel was unavailable. Controls, poses and techniques could be disabled separately.

This build used the Alpha 5 JAR at compile time. The release excluded the main mod, engine, Create and Flywheel. Multiplayer latency, third-party weapons and alternate key layouts still needed testing.

## Combat 0.1.0 Alpha 6

- First standalone source release.
- Added ground rolls, underwater dodges and midair dodges in selected boss arenas. A successful dodge granted five ticks of protection.
- Added six techniques for swords, axes and spears, shared stamina, follow-up combos and shield counters.

[Original Alpha notes and build records in Chinese](https://github.com/Kansamu216/Pyrion-Combat/blob/26a78d7/CHANGELOG.md)
