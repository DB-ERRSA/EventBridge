# EventBridge → ERRSA Handbook: direct automatic sync

This replaces manual edits to the website's Worlds and Events/Mailbox pages.
The old ERRSAEventWebBridge Paper snapshot is still a fallback; keep it during migration.

## Deployment (private admin instructions)

1. Back up the live Velocity `plugins/eventbridge/` directory and your Handbook Render environment.
2. Deploy the **rebuilt** `eventbridge-velocity` JAR to Velocity and the **rebuilt** `eventbridge-paper` JAR to each Paper backend. Stop the servers during deployment. Existing HungerGames/Spleef Paper add-ons do not need source access.
3. On Render, set `EVENTBRIDGE_SYNC_SECRET` to a strong, unique random string (24+ characters). Do not put a real secret in Git.
4. In Velocity `plugins/eventbridge/config.yml`, **preserve all existing navigation, protections, and kick settings**, and add:

```yaml
website-sync:
  url: "https://errsa-minecraft-handbook.onrender.com/api/bridge/eventbridge"
  secret: "REPLACE_WITH_THE_SAME_LONG_RANDOM_SECRET_AS_RENDER"
  include-unconfigured-worlds: false
```

5. Deploy the updated Handbook source to Render, then restart Velocity to load the settings.
6. Check `https://errsa-minecraft-handbook.onrender.com/api/bridge/eventbridge/status`. `configured` and `connected` should both be `true`; the `ageMs` value should refresh roughly every 20 seconds.
7. Check the webpage `worlds.html` and `events.html`. Publish a test event, send a test `/newsletter send`, change a destination's open status, and check that each page changes within about 40 seconds.

## Expected behavior

- Server online status is a live Velocity ping, and open/closed/whitelist flags come from EventBridge policy.
- Public navigation destinations are read from EventBridge Velocity `navigation.servers.<server>.destinations`; PRIVATE destinations are never exported.
- Paper EventBridge reports its loaded worlds when a player is online; `Unavailable` means a configured world was absent from the last recent inventory. When no report exists, only navigation config status is shown.
- By default, arbitrary Paper worlds not added to the navigator are NOT published, to avoid exposing hidden/admin/testing worlds. Setting `include-unconfigured-worlds: true` will publish their names with **Not in navigator** status; only use this if *all* loaded world names on every listed backend are safe to reveal.
- When you add a new public navigation world or a new registered server, it appears automatically with the next snapshot (restart the proxy if you edited Velocity's YAML on disk; EventBridge does not live-reload YAML).
- Events with `publishToPlayers: false` never appear in the website event feed. `CANCELLED` events are hidden. `RUNNING` events appear Live and `SCHEDULED/PAUSED` events appear Upcoming.
- Sent newsletters are published with their full book pages, so the website mailbox is readable. Private player read/unread state and recipient lists are not exported.
- The publisher is outbound-only HTTPS, requires a shared secret, and sends no whitelist membership, IP addresses, event creation secrets or provider source code.
- Website sync is disabled if URL/secret missing. The in-memory push is considered offline 120 seconds after the last POST; older Paper snapshots remain the fallback.

## Troubleshooting

- `HTTP 401`: secrets do not match (check leading/trailing whitespace).
- `HTTP 503`: Render's `EVENTBRIDGE_SYNC_SECRET` variable is missing.
- `HTTP 413`: snapshot exceeds bounds; check unusually large mail/event history.
- `Connected` false: verify Velocity can make outgoing HTTPS requests and see plugin logs.
- World not listed: it must be in `navigation.servers`, public (not PRIVATE), or you deliberately enable unconfigured world discovery.
- Events not listed: ensure `publishToPlayers` is true, and the event is not cancelled.
- Website still shows fallback: ensure new Handbook deployment includes `/api/bridge/eventbridge`.

## Rollback

Restore the backed-up Velocity and Paper JARs and configuration
files as required. Restore the previous website deployment or
integration configuration if necessary.

If disabling direct synchronization, remove or disable the
website-sync configuration. Verify that the configured fallback
snapshot integration continues to function.
