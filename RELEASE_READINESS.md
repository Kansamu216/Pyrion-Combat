# Release readiness · Pyrion Combat 0.1.0-alpha.8

## Passed

- Java 21 clean Gradle build
- Standalone link audit
- Existing alpha.8 release artifact checksum matches the local build
- Optional integration remains isolated behind the Pyrion compatibility API

## Before a final stable release

- Launch a clean standalone client and exercise roll, underwater dodge, guard, counter, and weapon techniques
- Launch a clean client with Wandering Woods: Pyrion 0.1.0-alpha.5 and check the boss hooks
- Check a dedicated server with the same two JARs
- Verify save loading after removing the combat JAR
- Check latency and third-party weapon tags
