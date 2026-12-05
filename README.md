# EventBridge

EventBridge provides centralized event management and server coordination across a Velocity proxy and Paper backends. It supports player-facing server navigation, administrative server-access controls, event registration, scheduling, and automated game operations.

EventBridge also exposes a public Java API that allows developers to create independent game add-ons without modifying the core implementation.

## Modules

| Module | Install On | Purpose |
|---|---|---|
| `eventbridge-velocity` | Velocity proxy | Central event coordination, scheduling, server policies, and add-on registration |
| `eventbridge-paper` | Paper backend | In-game menus, commands, requests, and event interaction |
| `hungergames-paper` | Paper event backend | Hunger Games integration and game runtime |
| `spleef-paper` | Paper event backend | Spleef integration and game runtime |
| `eventbridge-api` | Developer library | Public Java API for independent add-on development |
| `common` | Internal library | Shared networking and data models bundled into runtime JARs |

## Compatibility

- Java 21
- Paper API 1.21.4
- Velocity API 3.3.0-SNAPSHOT
- EventBridge API contract v1

All modules and the public API share a common release version. API contract versions are maintained separately from plugin release versions.

## Installation

1. Download the appropriate runtime JARs from [GitHub Releases](https://github.com/DB-ERRSA/EventBridge/releases/latest).
2. Install each runtime module on its designated server.
3. Configure the modules according to the [configuration documentation](docs/CONFIG.md).
4. Restart the affected servers and verify successful initialization.

When updating an existing installation, preserve configuration files and persisted event data. Remove superseded JARs before restarting.

The `eventbridge-api` and `common` modules are libraries and must not be installed as standalone server plugins.

## Documentation

| Reference | Contents |
|---|---|
| [Features](docs/FEATURES.md) | Network features and module responsibilities |
| [Commands and Permissions](docs/COMMANDS.md) | Available player and administrative commands |
| [Configuration](docs/CONFIG.md) | Network-specific policies and configuration |
| [Website Synchronization](docs/WEBSITE-SYNC.md) | Website integration |
| [Builds and Releases](docs/BUILDS.md) | Compilation, versioning, and automated publishing |
| [Release Review](RELEASE-REVIEW.md) | Production release verification |

## Building from Source

Build the project from its root directory using the included Gradle wrapper.

**Linux / macOS**

```bash
./gradlew clean build
```

**Windows**

```powershell
.\gradlew.bat clean build
```

Compiled artifacts are located in each module's `build/libs/` directory.

## Releases

GitHub Actions handles automated compilation, artifact verification, release creation, and public API publishing.

Approved version tags trigger the release workflow. All releases must satisfy ERRSA's testing and approval requirements before production deployment.

See [Builds and Releases](docs/BUILDS.md) for the complete release procedure.

## Add-on Development

Independent game add-ons should be developed using the dedicated [EventBridge-Addons](https://github.com/DB-ERRSA/EventBridge-Addons) repository.

The developer kit provides the public API dependency, example implementation, development documentation, and automated build configuration.

Access to the core implementation is not required for independent add-on development.

## Resources

- [Latest Stable Release](https://github.com/DB-ERRSA/EventBridge/releases/latest)
- [Release History](https://github.com/DB-ERRSA/EventBridge/releases)
- [EventBridge Developer Kit](https://github.com/DB-ERRSA/EventBridge-Addons)

---

Developed and maintained by ERRSA.
