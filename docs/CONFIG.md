# Configuration

EventBridge depends on the proxy/backend configuration matching the servers and worlds in your network.

The existing `velocity/navigation-example.yml` shows `navigation.servers.<server>.destinations` entries with display name, world, icon, open state, visibility, and lore.

It also provides examples under `protections.servers` and `protections.worlds`. For example, `always-open` and `always-public` can protect designated destinations from accidental administrative closure.

The example names (`events`, `lobby`, `hunger_games`, `spleef`, `survival`) are illustrative, not required server names.

Keep any authentication tokens, credentials, and private proxy endpoint details out of public Git repositories.

Review [website sync](WEBSITE-SYNC.md) for the integration-specific settings and security expectations.
