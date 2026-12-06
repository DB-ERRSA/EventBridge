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

## Stable Release Finalization

- Restored all core Java source files to the ERRSA repository.
- Standardized release versioning across runtime modules and the public API.
- Added automated plugin and API artifact verification.
- Automated versioned API publishing through GitHub Packages.
- Established a separate EventBridge-Addons developer repository and GitHub template.
- Verified independent add-on compilation and runtime registration through API v1.
- Updated GitHub Actions dependencies and Gradle wrapper permissions.
- Corrected Velocity plugin descriptor versioning during release builds.
- Fixed relative start-time displays in the event creation wizard and confirmation menu.
- Published the stable v0.2.0 release and matching developer API.

## Distribution Simplification — v0.2.1

- Consolidated runtime plugin and API distribution through GitHub Releases.
- Removed the dependency on GitHub Packages.
- Eliminated manually managed publishing and developer access tokens.
- Enabled automatic, unauthenticated API dependency resolution.
- Simplified developer build workflows.
- Removed obsolete migration documentation.
- No changes to Minecraft gameplay or runtime functionality.
