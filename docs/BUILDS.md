# Builds and releases

## Continuous integration

Pushes to `main` and pull requests trigger **Build EventBridge**. It builds four deployable JARs, uploads them as workflow artifacts, and provides `SHA256SUMS.txt`.

## Tagged releases

Tags matching `v*` trigger **Release EventBridge**. A successful run creates a GitHub Release and attaches Paper, Velocity, HungerGames, Spleef JARs plus SHA-256 checksums. Tags containing a hyphen are marked prerelease.

Run the build successfully before creating a tag. The Gradle version and plugin descriptors should match the intended public release version.

## Required runner environment

CI uses Java 21 and the included Gradle wrapper. Local Windows `org.gradle.java.home` paths must not be committed. GitHub needs repository Actions enabled and permission to create releases.

## Important packaging check

The current Velocity Gradle module declares SnakeYAML as an implementation dependency but the `jar` task does not explicitly bundle that library. Validate a fresh proxy installation for runtime dependency availability before shipping as a general-purpose release. Also check common class duplication and module behavior on clean Paper/Velocity instances.
