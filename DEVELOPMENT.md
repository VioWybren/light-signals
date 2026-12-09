# Development

Run the commands below in PowerShell from the repository root. Android Studio's **Run**
and test actions are equally suitable. Git commands, commits, pushes and merges remain manual.

## Setup

The checked-in configuration uses:

| Item | Value | Source |
| --- | --- | --- |
| Gradle wrapper | 9.9.3 | [Wrapper properties](gradle/wrapper/gradle-wrapper.properties) |
| Android Gradle Plugin | 9.5.3 | [Version catalog](gradle/libs.versions.toml) |
| Kotlin | 2.4.21 | [Version catalog](gradle/libs.versions.toml) |
| Gradle daemon JDK | JetBrains JDK 21 | [Daemon criteria](gradle/gradle-daemon-jvm.properties) |
| Java/Kotlin bytecode | 17 | Module build files |
| Phone minimum / target API | 24 / 37 | [Phone build](phone/build.gradle.kts) |
| Watch minimum / target API | 30 / 37 | [Watch build](watch/build.gradle.kts) |
| Compile API, both apps | 37.2 | Module build files |

1. Open the repository root in Android Studio, using a version compatible with AGP 9.5.3.
2. Use JDK 21 for the build environment. Gradle's daemon criteria select the JetBrains JDK;
   Gradle can download it when it is not already available.
3. Install SDK Platform 37.2, Build Tools 37.0.0 and Platform-Tools in SDK Manager. CI installs
   `platforms;android-37.2`, `build-tools;37.0.0` and `platform-tools`.
4. Let Android Studio set the SDK location in the ignored `local.properties` file, then sync.
   The first sync needs network access for missing dependencies and toolchains.

Both Android modules use AGP's built-in Kotlin support and the Compose compiler plugin.
`core` uses the Kotlin JVM plugin. The Android compile SDK uses `release(37)` with
`minorApiLevel = 2`; it is not a decimal assigned to the older integer `compileSdk` property.

The local Gradle heap is 2 GiB in [gradle.properties](gradle.properties). CI supplies its own
memory settings. Keep normal incremental outputs and caches; avoid routine `clean` builds.

## Build variants

| Build type | Current version name | Package | R8 optimization |
| --- | --- | --- | --- |
| `debug` | `v5.1.0-adaptive.3-debug` | Regular | No |
| `uitest` | `v5.1.0-adaptive.3-uitest` | `.uitest` | No |
| `releasecheck` | `v5.1.0-adaptive.3-releasecheck` | `.uitest` | Yes |
| `release` | `v5.1.0` | Regular | Yes |

The regular application ID is `nodomain.greensnowapps.lightsignals`. The isolated ID is
`nodomain.greensnowapps.lightsignals.uitest`, shown as **Light Signals Dev**. `uitest` and
`releasecheck` share their installation and saved data on each device. `debug` uses the regular
ID, so it does not provide that isolation from a Play installation.

Use `uitest` for daily device work and instrumentation. Use `releasecheck` to check optimized
behavior. Both use standard debug signing. Plain `release` builds have no production signing
configuration; use the manual signed-bundle process for publishing.

Phone/watch checks need matching application IDs and signing certificates. Use both companion
apps from one local setup or one CI run. All build types share `src/main` Kotlin; the test
source directories are included only in test builds.

## Build one or both apps

Build the daily test apps:

```powershell
.\gradlew.bat :phone:assembleUitest :watch:assembleUitest
```

Omit the other module's task for a phone-only or watch-only change. Gradle builds `core` as needed.
APKs are written to each app's `build/outputs/apk/uitest/` directory.

For regular debug APKs:

```powershell
.\gradlew.bat :phone:assembleDebug :watch:assembleDebug
```

For optimized test APKs:

```powershell
.\gradlew.bat :phone:assembleReleasecheck :watch:assembleReleasecheck
```

In Android Studio, select the matching build type in **Build Variants**, choose the module
and device, then click **Run**. The phone menu and watch sound screen show the complete version.

## Choose a focused check

| Change | First check |
| --- | --- |
| Shared palette, SOS or wire format | `:core:test` |
| Phone state or service logic | `:phone:testDebugUnitTest` |
| Watch state or connection logic | `:watch:testDebugUnitTest` |
| Phone or watch Android code | The affected app's lint and relevant device cases |
| Phone layout | Geometry tests, then adaptive layout and real-window cases |
| R8 or dependency changes | Optimized builds and matching-device checks |
| KDoc or Markdown only | Review wording, links, commands and the diff |

Examples:

```powershell
.\gradlew.bat :core:test
.\gradlew.bat :phone:testDebugUnitTest --tests "*.PhoneControlsGeometryTest"
.\gradlew.bat :watch:testDebugUnitTest
.\gradlew.bat :phone:lintDebug :watch:lintDebug
```

Run all three JVM suites before a broader integration handoff:

```powershell
.\gradlew.bat :core:test :phone:testDebugUnitTest :watch:testDebugUnitTest
```

Text-only documentation changes do not need a new APK or device run when code, resources and
configuration are unchanged. Keep prior results tied to the APK and source actually tested.
The version table reflects the released v5.1.0 configuration, available on Play from
9 December 2026. Earlier test APKs retain their original v5.0.0 names, hashes and results.

## Run Android tests

Start the intended emulator or connect an unlocked test device. Instrumentation targets
`uitest`, not `debug` or `releasecheck`.

With `adb` on PATH, list devices and choose the identifier from its first column:

```powershell
adb devices -l
$phoneSerial = Read-Host 'Enter the phone serial'
.\scripts\Test-Android.ps1 -Module phone -Serial $phoneSerial
```

For the watch:

```powershell
$watchSerial = Read-Host 'Enter the watch serial'
.\scripts\Test-Android.ps1 -Module watch -Serial $watchSerial
```

The script locates ADB from the SDK environment, `local.properties` or `-AdbPath`. It verifies
the device type and test package, builds the APKs, clears an existing isolated test app's data
and runs the connected suite. Watch runs keep the display awake until the script exits.
Test Orchestrator clears data between cases. Real LED tests require suitable hardware;
other cases may have watch/keyguard prerequisites. See [Testing](TESTING.md#android-device-tests).

## Checkpoints and release preparation

`featureVersionSuffix=adaptive.3` identifies the current development checkpoint. Increase the
final number for a changed application checkpoint. Documentation-only edits can keep it when
code and resources are unchanged. See [Versioning](VERSIONING.md#feature-checkpoints).

Record the commit, full version, variant, artifact hash, device and actual results at each
handoff. Continue an existing task branch; start new work from `develop` when needed. Follow
[Git workflow](GIT_WORKFLOW.md) for manual review, commits and merges.

CI has quick, full and release modes; see [CI](CI.md). Signed artifacts, Play uploads and
production-data upgrade checks remain separate release steps.

## Keep documentation current

- Update [Changelog](CHANGELOG.md) under **Unreleased** when behavior changes.
- Update [Architecture](ARCHITECTURE.md) when ownership, lifecycle or communication changes.
- Update [Testing](TESTING.md) with the tested checkpoint, results, skips and remaining gaps.
- Keep examples aligned with the wrapper, build types, module names and version properties.
- Retain old results as dated history; do not present them as a test of newer source.
