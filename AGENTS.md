# Mot à Mot

- GitHub `main` is the source of truth. Reconcile local changes before editing.
- Ordinary work builds and publishes **development only**: `assembleDebug`, `testDebugUnitTest`, `lintDebug` and the `dev-latest` prerelease.
- Development is **Mot à Mot Dev** (`com.aarsht7.motamot.dev`). The user app is **Mot à Mot** (`com.aarsht7.motamot`). Their local progress is separate; export/restore a backup to transfer it.
- Build or publish the user app only when the user explicitly requests a **user release**. Do not run `assembleRelease`, `bundleRelease`, the user release workflow, or create `v*` tags during routine work.
- The user release workflow is manual, requires `PREPARE USER RELEASE`, and uses the distribution signing secrets. It prepares an unpublished draft for review. Publish that draft only after an explicit publication request. Development uses debug signing, never the distribution key.
- Cumulative APK download data belongs in `docs/downloads.json` and `docs/downloads.md`, never the main README. Retain old APK assets and their IDs/counters; never clobber or delete an APK during publishing.
- Preserve the offline, account-free app. Do not add analytics, a backend or paid services. Leave repository visibility unchanged.
