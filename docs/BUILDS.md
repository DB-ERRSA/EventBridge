# Builds and releases

## Continuous integration

Pushes to `main`, pull requests and manual runs build and test all modules with Java 21. CI checks actual plugin entrypoint classes, the API v1 class set, and packaged descriptor versions. Runtime JARs and the compile-only API are uploaded separately. A successful empty JAR build is not considered valid.

## Versioning

The development default is `0.2.0-SNAPSHOT` (root gradle.properties). A tag `v0.2.0` builds every module and API as `0.2.0`; `v0.2.0-rc.1` makes a prerelease. Use a new version for changes; never overwrite an already distributed version. API contract v1 is not the Maven artifact version. Increment the contract generation only for incompatible interface changes, document migration and test existing add-ons.

## Release setup (Server Leads)

1. Transfer the developer kit to `DB-ERRSA/EventBridge-Addons`. Keep both repositories private unless leadership explicitly approves public access. Give approved developers read access to Addons, not necessarily core.
2. Configure a dedicated authorized publisher account with write access to Addons, using a GitHub classic PAT with `write:packages` and any repository/SSO authorization required by organization policy. Do not use a developer's personal token for permanent automation. In core repository Settings > Secrets and variables > Actions, create variable `EVENTBRIDGE_PUBLISH_USER` and secret `EVENTBRIDGE_PUBLISH_TOKEN`.
3. Protect main and release tags, and restrict workflow changes to trusted reviewers. Ensure repository Actions can create releases.
4. Run CI and complete RELEASE-REVIEW.md on ERRSA Test using the matching core/API build. Create the intended version tag only after review. The workflow publishes `com.eventbridge:eventbridge-api:<version>` to the Addons repository package registry, then attaches runtime and API JARs with checksums to the core GitHub Release. No API implementation source is published.
5. In Addons, set `eventbridgeApiVersion` in gradle.properties to the validated release, and run its build. Existing add-on repositories should deliberately update their pinned dependency after compatibility testing.

If the release fails after package publication, do not overwrite the existing package; check the package and artifact checksums and complete the missing release manually using the verified workflow artifacts. Do not move a release tag or delete an already consumed package to make a rerun succeed.

## Important packaging checks

The current Velocity module declares SnakeYAML as an implementation dependency but the JAR does not explicitly bundle it. Validate its availability on a clean test proxy. Check runtime dependencies and whether the Java Velocity @Plugin annotation produces a second descriptor or hardcodes an old version; CI validates the final descriptor but source-level review is still required. Test common class duplication, add-on registration, and actual Paper/Velocity behavior on clean servers before production.

API JARs are compile-only dependencies, never server plugins. Install only runtime JARs on the appropriate proxy/backend. Releases do not deploy automatically.
