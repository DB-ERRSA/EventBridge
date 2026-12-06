# Builds and Releases

## Continuous Integration

Pushes to `main`, pull requests, and manual workflow runs build and validate all EventBridge modules using Java 21.

Automated verification checks:

- Plugin entrypoint classes.
- Public API classes.
- Packaged plugin descriptors.
- Consistent artifact and descriptor versions.
- Required runtime and developer artifacts.

Runtime plugins and the developer API are distributed separately.

## Local Builds

Run the included Gradle wrapper from the repository root.

Linux / macOS:

```bash
./gradlew clean build
```

Windows:

```powershell
.\gradlew.bat clean build
```

Compiled artifacts are located in each module's `build/libs/` directory.

To simulate a release build:

```powershell
.\gradlew.bat clean build "-PeventbridgeVersion=0.2.1"
python scripts/verify-jars.py 0.2.1
```

Use the intended release version when validating a build.

## Versioning

All EventBridge modules and the developer API share a common release version.

| Example | Purpose |
|---|---|
| `0.2.0-SNAPSHOT` | Development build |
| `0.2.1-rc.1` | Release candidate |
| `0.2.1` | Stable release |

The API contract generation, currently v1, is separate from the Maven artifact version.

Increment the API contract generation only when introducing incompatible interface changes. Document migration requirements and validate existing add-ons before releasing such changes.

Never overwrite an already distributed release or package version.

## Release Procedure

Only authorized maintainers may publish EventBridge releases.

1. Complete development and review the proposed changes.
2. Confirm automated builds pass.
3. Complete the [Release Review](../RELEASE-REVIEW.md).
4. Validate the intended release on the approved testing environment.
5. Merge approved changes into `main`.
6. Create and push the appropriate version tag.

For example:

```powershell
git switch main
git pull --ff-only origin main
git tag -a v0.2.1 -m "EventBridge 0.2.1"
git push origin v0.2.1
```

## API Distribution

The EventBridge API is distributed alongside the runtime plugins through GitHub Releases.

- Artifact: `eventbridge-api-<version>.jar`
- [EventBridge Releases](https://github.com/DB-ERRSA/EventBridge/releases)
- [Developer Kit](https://github.com/DB-ERRSA/EventBridge-Addons)

The developer kit automatically resolves the pinned API version directly from GitHub Releases during compilation.

No personal access tokens, external package registries, or manually downloaded API JARs are required.

GitHub Actions uses its automatically managed workflow authorization to publish releases.

Protect the main branch, release tags, and publishing workflows from unauthorized changes.

## API Publishing Infrastructure

The public API is distributed through the EventBridge-Addons repository using GitHub Packages.

- Package: `com.eventbridge:eventbridge-api`
- Registry: `https://maven.pkg.github.com/db-errsa/eventbridge-addons`
- Developer kit: [EventBridge-Addons](https://github.com/DB-ERRSA/EventBridge-Addons)

The core repository uses the following GitHub Actions configuration:

| Type | Name | Purpose |
|---|---|---|
| Repository variable | `EVENTBRIDGE_PUBLISH_USER` | Authorized publishing account |
| Repository secret | `EVENTBRIDGE_PUBLISH_TOKEN` | GitHub Packages publishing credential |

Use a dedicated authorized publishing account with the required repository access and classic personal access token permissions.

Monitor token expiration and renew credentials before they expire. Never expose publishing credentials to independent add-on projects.

Protect the main branch, release tags, and publishing workflows from unauthorized changes.

## Developer Kit Updates

Following a validated stable release:

1. Update `eventbridgeApiVersion` in the EventBridge-Addons `gradle.properties`.
2. Confirm its automated build succeeds.
3. Communicate compatibility changes to affected developers.

Existing independent add-ons should update their pinned API dependency only after compatibility testing.

## Release Failure Recovery

Review the failed GitHub Actions step before making changes.

- Workflow configuration failures may be resolved by correcting the configuration and rerunning the workflow where appropriate.
- Code or build failures require a corrected commit and a new release version or release candidate.
- If release publication fails, inspect the existing release and verify the generated artifacts before attempting recovery.

Do not overwrite distributed artifacts or move published release tags.

## Packaging Requirements

Only runtime plugins belong in server plugin directories.

The `eventbridge-api` artifact is a compile-time developer dependency. The `common` module is an internal library bundled into runtime artifacts.

Validate runtime dependencies, class loading, independent add-on registration, and cross-server compatibility before production deployment.
