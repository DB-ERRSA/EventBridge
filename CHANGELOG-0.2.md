# EventBridge v0.2.0 — Automatic site sync and API v1

## Changes

- Adds outbound HTTPS direct website sync for server/world policies, runtime availability, published events and full newsletter content.
- Sends Paper loaded-world inventory through existing EventBridge channel (when players are online), with opt-in unconfigured-world discovery; private navigation entries hidden.
- Adds a binary-only public `eventbridge-api` module and independent game registration with unique ownership and collision checks.
- Adds staff-ready public docs/template as a separate package. Existing legacy built-in Spleef and Hunger Games are unchanged.
- Compatible website uses the new authenticated bridge endpoint and 20-second polling on Worlds and Events/Mailbox.

## What changes in production

- **Both** EventBridge Velocity and EventBridge Paper must be rebuilt/updated together to support world discovery.
- Add website-sync settings only to private Velocity `config.yml`; do not overwrite existing navigation/protections/policies.
- Configure the Render environment secret and deploy updated Handbook code.
- Build in IntelliJ/Gradle with JDK 21, and test on ERRSA Test before main.
