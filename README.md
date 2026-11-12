# EventBridge

EventBridge coordinates event servers across a Velocity proxy and Paper backends. It provides a player-facing server menu, administrator server-access controls, event signup, and scheduling. Its separate HungerGames and Spleef Paper modules provide game-specific functionality.

## Modules

| Module | Install on | Purpose |
|---|---|---|
| `eventbridge-velocity` | Velocity proxy | Central event/server coordination and policy |
| `eventbridge-paper` | Paper backend | In-game menus, requests, commands and event interaction |
| `hungergames-paper` | Paper event backend | HungerGames integration |
| `spleef-paper` | Paper event backend | Spleef integration |
| `eventbridge-api` | Developer library | Java API; not a deployable server plugin |
| `common` | Internal library | Shared networking/models, bundled into runtime JARs |

## Compatibility

- Java 21
- Paper API 1.21.4
- Velocity API 3.3.0-SNAPSHOT
- This source currently reports `0.2.0-SNAPSHOT` for the core modules and `1.0.0` for game modules. These numbers have not yet been standardized.

## Downloads

- [GitHub Releases](../../releases)
- [Builds and release process](docs/BUILDS.md)

## Documentation

| Reference | Contents |
|---|---|
| [Features](docs/FEATURES.md) | Network features and module roles |
| [Commands and permissions](docs/COMMANDS.md) | Available player/admin commands |
| [Configuration](docs/CONFIG.md) | Network-specific policy and setup options |
| [Website sync](docs/WEBSITE-SYNC.md) | Existing website integration notes |

## Build

From the project root: `./gradlew :paper:jar :velocity:jar :hungergames-paper:jar :spleef-paper:jar` (on Windows: `gradlew.bat`). Outputs are under each module's `build/libs/`.

See [Release review](RELEASE-REVIEW.md) before calling a build production-ready.
