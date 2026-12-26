# Release readiness · Pyrion Combat 0.1.0-alpha.9

## Passed

- Java 21 clean Gradle build
- Standalone link audit
- Alpha.9 SHA-256 `AD049848B6C6DDB7EA4792B631527DAFC72C978115883FD083ED667FCCDFE343`
- 26 standalone GameTests passed
- Optional archive audit passed with no test classes or leaked base API
- Optional integration remains isolated behind the Pyrion compatibility API

## Before a final stable release

- Launch a clean standalone client and exercise roll, underwater dodge, guard, counter, and weapon techniques
- Launch a clean client with Wandering Woods: Pyrion 0.1.0-alpha.5 and check the boss hooks
- Check a dedicated server with the same two JARs
- Verify save loading after removing the combat JAR
- Check latency and third-party weapon tags
