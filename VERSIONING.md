# Versioning

## Current release configuration

The released baseline is **v5.0.0**. The adaptive UI, Android 7 fix and documentation are
merged into `develop` at `83d4a29`. The next release is prepared as **v5.1.0** and has not
been published. Root [gradle.properties](gradle.properties) now defines:

```properties
appVersionName=v5.1.0
phoneVersionCode=375101
watchVersionCode=375100
```

| Module | `versionName` property | `versionCode` property | Current code |
| --- | --- | --- | ---: |
| `phone` | `appVersionName` | `phoneVersionCode` | 375101 |
| `watch` | `appVersionName` | `watchVersionCode` | 375100 |

Both modules read these properties in `defaultConfig`. Development builds append the feature
checkpoint and build type to the display name; upload codes are unchanged. `release` keeps
the base version name. `core` is a library and has no Android upload code.

## Feature checkpoints

Use one task branch and one numbered feature checkpoint, rather than separate project copies
or new variants for each UI experiment. The current root property is:

```properties
featureVersionSuffix=adaptive.3
```

| Variant | Current version name | Installed app |
| --- | --- | --- |
| `uitest` | `v5.1.0-adaptive.3-uitest` | Light Signals Dev, `.uitest` package |
| `releasecheck` | `v5.1.0-adaptive.3-releasecheck` | Replaces the same Dev app, optimized |
| `debug` | `v5.1.0-adaptive.3-debug` | Regular package, as before |
| `release` | `v5.1.0` | Production package |

Use `uitest` for daily Studio runs and `releasecheck` for optimized verification. Both phone
and watch must use the matching variant for companion checks. Their existing version labels
and startup logs include the complete build name. The development launcher label is
**Light Signals Dev**. `uitest` and `releasecheck` intentionally share one installation/data
set on each device, so switching between them replaces that Dev app.

Increment the property to `adaptive.4`, `adaptive.5`, etc. before handing over a new tested
checkpoint. Keep one current handoff APK per module/variant, named with that full version.
Record its hash, actual test results and the source checkpoint the maintainer commits.
Older APKs and reports are historical evidence, not alternative current versions.
Use a new feature name with checkpoint `.1` when starting a different feature branch.
Documentation-only edits can retain the checkpoint when review confirms that executable code,
resources and configuration are unchanged. Keep the tested APK hash and original runtime
results, and record that text-only review separately rather than claiming a new device run.

The prefix `v5.1.0` now identifies the prepared release. Existing tested APKs retain their
original `v5.0.0-adaptive.3` names, codes and hashes; changing source metadata does not
rebuild or retest them. The `release` build has no feature suffix. Package IDs, stored
settings, signing configuration and communication are unchanged by this version update.

## Name and upload codes

- `versionName` is the user-facing product version. Use the same `vmajor.minor.patch` base
  in both modules, with the shared feature suffix for development builds. UI labels and startup
  logs read generated `BuildConfig` values.
- `versionCode` is Android's integer update identifier. It is independent of the display name,
  target SDK and communication protocol.
- Phone and watch are separate artifacts. Either can be built and uploaded independently;
  changing one does not require uploading the other.

Google Play requires unique codes across form factors in the shared listing. For every
artifact being uploaded, use an unused code greater than the previous code for that artifact.
Check every testing and production track, not only the current production release. The maximum
allowed code is 2,100,000,000. See [Android versioning](https://developer.android.com/studio/publish/versioning)
and [Wear OS packaging](https://developer.android.com/training/wearables/packaging).

The selected v5.1.0 codes are phone `375101` and watch `375100`, replacing the released
`375001` and `375000`. They are distinct and higher than this repository's previous values.
Play Console's complete upload history remains the authority on whether codes were used
on another track; the repository cannot establish that history.

## Preparing an upload

1. Set the shared product name once. Keep both module configurations on that name even if
   only one artifact is being uploaded.
2. Increase the code for each artifact that needs a new upload. An unchanged, unuploaded
   artifact does not need a new code.
3. Keep [CHANGELOG.md](CHANGELOG.md) under **Unreleased** until publication.
4. Build and verify the actual artifacts, rather than relying only on source properties:

   ```powershell
   .\gradlew.bat :phone:bundleRelease :watch:bundleRelease
   ```

   For a phone-only or watch-only upload, request only that module's task. Plain Gradle
   release builds have no production signing configuration; use the existing Android Studio
   signed-bundle process before uploading.
5. Check the final package ID, version name/code, non-debuggable manifest and signing identity.
   Test the signed candidate through the appropriate Play track or a compatible signed APK.
6. Record the approved commit, artifact hashes and mapping files with the release. Follow
   [GIT_WORKFLOW.md](GIT_WORKFLOW.md#release-workflow).

Version changes do not rename preference keys, migrate stored data or change RPC endpoints.
The production application ID remains `nodomain.greensnowapps.lightsignals`; `.uitest`
installations cannot prove a production-app upgrade. See [TESTING.md](TESTING.md#remaining-coverage).
