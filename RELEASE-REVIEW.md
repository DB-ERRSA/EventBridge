# Release Review

Complete this checklist before approving an EventBridge release for production deployment.

## Build and Packaging

- [ ] GitHub Actions build succeeds using Java 21.
- [ ] All required runtime JARs and the developer API are generated.
- [ ] Automated artifact verification succeeds.
- [ ] Artifact filenames and packaged plugin descriptors use the intended release version.
- [ ] Required runtime dependencies are available or correctly bundled.
- [ ] Internal libraries are not distributed as standalone server plugins.

## Functional Testing

- [ ] Velocity and Paper modules initialize successfully.
- [ ] Cross-server communication and navigation work correctly.
- [ ] Existing configuration and persisted event data remain compatible.
- [ ] Event creation, scheduling, signup, start, stop, and cancellation function correctly.
- [ ] Administrative permissions and server-access policies are enforced.
- [ ] Hunger Games and Spleef integrations remain functional.
- [ ] Website synchronization functions correctly where configured.
- [ ] Changed functionality has been specifically tested.

## Developer API

- [ ] API compatibility has been reviewed.
- [ ] Independent add-ons compile against the intended API release.
- [ ] Add-ons register and operate correctly at runtime.
- [ ] API contract changes and migration requirements are documented where applicable.

## Security and Repository Review

- [ ] No production credentials, tokens, or private configuration have been committed.
- [ ] Build caches, IDE files, and temporary development files are excluded.
- [ ] Changes have received the required approval.
- [ ] Release documentation is current.

## Publication and Deployment

- [ ] The release version and stable/prerelease designation are appropriate.
- [ ] The GitHub release workflow succeeds.
- [ ] Published artifacts and checksums are available.
- [ ] The matching API JAR is available through GitHub Releases.
- [ ] The API can be downloaded without authentication.
- [ ] The developer kit compiles against the published API.
- [ ] Existing production files and data are backed up before deployment.
- [ ] Post-deployment verification is completed.

Only authorized staff may approve releases and deploy plugins to production.
