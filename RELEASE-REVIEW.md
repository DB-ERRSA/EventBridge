# Release review

- [ ] Build workflow succeeds on GitHub Actions (clean Linux runner, Java 21).
- [ ] Run deployment tests with both Paper and Velocity components.
- [ ] Confirm whether SnakeYAML is available or must be bundled in the Velocity JAR.
- [ ] Check shared tag-derived version in all JAR names and packaged plugin descriptors.
- [ ] Confirm the API is binary-only, compatible with API v1 add-ons, and published to the developer repository registry.
- [ ] Build and run the starter against the exact release on the test proxy.
- [ ] Confirm correct list of distributable JARs and meaningful release filenames.
- [ ] Inspect all configuration for network-specific IDs and secret credentials.
- [ ] Do not upload `.ai/`, `.idea/`, `.gradle/`, `**/build/`, or nested `eventbridge/.git/`.
- [ ] Confirm permissions and admin-policy checks on test network.
- [ ] Decide whether initial release is a prerelease (recommended while versions are SNAPSHOT).
