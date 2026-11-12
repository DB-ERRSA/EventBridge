# EventBridge Velocity configuration migration

## Installation

1. Stop the proxy and backends. Back up EventBridge's Velocity `config.yml` and `state.json` along with the existing Paper `config.yml` files.
2. Merge the `navigation:` section of `velocity/navigation-example.yml` into `plugins/eventbridge/config.yml` **on Velocity**. Change the sample `events` backend/world names to your actual Velocity registered-server names and Bukkit world names. Merge the `protections:` section as required. Do not replace other existing Velocity config settings.
3. Deploy the new `common`, Velocity, and Paper plugin builds together. Paper no longer uses `navigation.servers` from its local YAML; it obtains it from Velocity snapshots. Remove the old Paper navigation section after verifying the new source is working.
4. Restart Velocity and all Paper backends, and open `/servers` to receive the configuration snapshot before testing destinations.

## Configuration rules

```yaml
protections:
  servers:
    survival:
      always-open: true     # Reject manual attempts to close the server
      always-public: true   # Reject manual attempts to activate server whitelist
  worlds:
    events:
      lobby:
        always-open: true   # Reject manual attempts to close this destination
        always-public: true # Reject manual attempts to activate world whitelist
```

The protection values are **policy guards**; they do not force an already persisted policy to a new value at startup. Correct existing policy first. The special event-policy override/restore flow may still change effective policy, so protect event targets separately before production rollout.

## Admin controls

The server-level Admin tab now has red trim; RMB cycles five options and LMB applies the highlighted option. Choices are open/close, public/private, manage worlds, manage whitelist, and kick players. The worlds submenu retains its previous controls and must be redesigned separately for identical UX.

## Cross-server whitelist testing

Whitelist mutations are performed in the Velocity policy registry and are independent of the Paper server hosting the GUI. Test from Survival: enable whitelist for Events, add a test UUID, leave Events, and connect as authorized/unauthorized players. Inspect the proxy's persisted policy and permissions if the server appears private but still accepts unapproved players. This patch does not claim to correct every network path, plugin-specific whitelist, or previously saved state inconsistency.

## Build

Run `./gradlew clean :paper:build :velocity:build` in a development environment with the Gradle 9.0 distribution/dependencies available. This environment could not fetch Gradle, so these changes are source-level and not verified binary releases.
