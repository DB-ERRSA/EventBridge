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
- All modules and the binary API share a single version; release tags override the development default `0.2.0-SNAPSHOT`. API contract generation (currently v1) is separate from the release version.

## Downloads

- [GitHub Releases](../../releases)
- [Developer kit](https://github.com/DB-ERRSA/EventBridge-Addons) (separate repository; approved developers only)
- [Builds and release process](docs/BUILDS.md)

## Documentation

| Reference | Contents |
|---|---|
| [Features](docs/FEATURES.md) | Network features and module roles |
| [Commands and permissions](docs/COMMANDS.md) | Available player/admin commands |
| [Configuration](docs/CONFIG.md) | Network-specific policy and setup options |
| [Website sync](docs/WEBSITE-SYNC.md) | Existing website integration notes |

## Build

From the project root: `./gradlew clean build` (on Windows: `gradlew.bat`). Outputs are under each module's `build/libs/`.

See [Release review](RELEASE-REVIEW.md) before calling a build production-ready.
