# Release review

- [ ] Build workflow succeeds on GitHub Actions (clean Linux runner, Java 21).
- [ ] Run deployment tests with both Paper and Velocity components.
- [ ] Confirm whether SnakeYAML is available or must be bundled in the Velocity JAR.
- [ ] Check version consistency: root modules are `0.2.0-SNAPSHOT`, game modules are `1.0.0`.
- [ ] Confirm correct list of distributable JARs and meaningful release filenames.
- [ ] Inspect all configuration for network-specific IDs and secret credentials.
- [ ] Do not upload `.ai/`, `.idea/`, `.gradle/`, `**/build/`, or nested `eventbridge/.git/`.
- [ ] Confirm permissions and admin-policy checks on test network.
- [ ] Decide whether initial release is a prerelease (recommended while versions are SNAPSHOT).
