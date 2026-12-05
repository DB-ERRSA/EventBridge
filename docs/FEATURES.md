# Features

EventBridge separates centralized network and event coordination from game-specific implementations.

## Network Management

| Feature | Module | Purpose |
|---|---|---|
| Server navigation | Paper + Velocity | Player-facing network navigation through `/servers` |
| World destinations | Paper + Velocity | Navigation between configured servers and worlds |
| Access policies | Velocity + Paper | Administrative server and destination access controls |
| Scheduled access changes | Velocity + Paper | Automated server opening and closing |
| Whitelist management | Velocity + Paper | Control access to restricted destinations |
| Policy protections | Velocity | Protect designated servers and worlds from unintended administrative changes |

## Event Management

| Feature | Module | Purpose |
|---|---|---|
| Event creation wizard | Paper + Velocity | Configure events through an in-game interface |
| Event calendar | Paper + Velocity | View scheduled and active events |
| Event scheduling | Velocity | Coordinate scheduled event operations |
| Player signups | Paper + Velocity | Manage event registration |
| Event lifecycle | Velocity | Coordinate event start, stop, and cancellation |
| Game-specific settings | Paper + Velocity | Display configuration fields supplied by registered game providers |
| Newsletters and mailbox | Paper + Velocity | Distribute and access event-related announcements |

## Game Integrations

| Integration | Purpose |
|---|---|
| Hunger Games | Built-in game integration and Paper runtime |
| Spleef | Built-in game integration and Paper runtime |
| Independent add-ons | Additional games registered through the public EventBridge API |

Independent game development is supported through the [EventBridge Developer Kit](https://github.com/DB-ERRSA/EventBridge-Addons).

## Website Integration

EventBridge supports authenticated outbound synchronization of configured destinations, availability, published events, and newsletter content.

See [Website Synchronization](WEBSITE-SYNC.md) for configuration and integration details.

## Configuration

Server names, worlds, navigation destinations, and policies depend on the network's configuration.

EventBridge does not require a specific ERRSA world layout.

See [Configuration](CONFIG.md) for further information.
