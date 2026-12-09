# Light Signals

Light Signals shows steady light, Blink and SOS signals on an Android phone or Wear OS watch.
The watch can work on its own or control the phone's screen, flashlight and sound.

## Features

- Red, green and custom-color screen signals, with white at the end of the color slider.
- Adjustable Blink timing and a repeating SOS pattern.
- Phone flashlight control without a camera-permission request.
- Optional sounds, watch volume controls and adjustable watch Signal brightness.
- Phone/watch connection and automatic recovery after temporary interruptions.
- A phone Quick Settings tile that opens Controls.
- Adaptive phone controls without scrolling, page arrows and automatic fullscreen Signal mode.

The phone stays usable while a watch is connected. Phone edits stay local. Each watch action
can apply the watch's full configuration to the phone; reconnecting reads the phone's current
settings. See [Architecture](ARCHITECTURE.md#phone-and-watch-communication).

## Current versions

The current release is **v5.1.0**, available on Google Play from **9 December 2026**,
as confirmed by the maintainer. It includes the adaptive UI and Android 7 rotation fix.
The development suffix remains **adaptive.3**; production builds have no feature suffix.

| Module | Base version | Version code |
| --- | --- | ---: |
| `phone` | `v5.1.0` | 375101 |
| `watch` | `v5.1.0` | 375100 |

These values come from [gradle.properties](gradle.properties). Development builds append
the checkpoint and build type, for example `v5.1.0-adaptive.3-uitest`. The table describes
the released configuration. See [Versioning](VERSIONING.md) and [Changelog](CHANGELOG.md).

## Project structure

| Module | Purpose | Minimum API | Compile API | Target API |
| --- | --- | ---: | ---: | ---: |
| `core` | Shared Kotlin/JVM palette, SOS timing and message formats | — | — | — |
| `phone` | Android phone app | 24 | 37.2 | 37 |
| `watch` | Wear OS app | 30 | 37.2 | 37 |

Both apps depend on `core`. They build and upload separately. `test-support` and
`instrumentation-support` provide shared test sources; they are not Gradle modules.

## Build and run

Use JDK 21 and Android Studio compatible with the configured Android Gradle Plugin.
The project uses Gradle 9.9.3, AGP 9.5.3 and Kotlin 2.4.21. Setup details and SDK packages
are in [Development](DEVELOPMENT.md#setup).

1. Open the repository root in Android Studio and sync Gradle.
2. Select `uitest` for the app modules in **Build Variants**.
3. Select `phone` or `watch`, choose its device, and click **Run**.

To build both isolated test apps from PowerShell at the repository root:

```powershell
.\gradlew.bat :phone:assembleUitest :watch:assembleUitest
```

Both apps appear as **Light Signals Dev**. Their `.uitest` package keeps data separate from
the regular app. Companion checks need matching phone/watch app IDs and signing certificates;
use both apps from the same local setup or CI run. Pairing also needs Google Play services
and an available Wearable connection.

Use `uitest` for daily work and `releasecheck` for optimized checks. Switching between them
replaces the same Dev app. All four build types share the production Kotlin sources. See
[Build variants](DEVELOPMENT.md#build-variants).

## Checks

Run all local JVM tests:

```powershell
.\gradlew.bat :core:test :phone:testDebugUnitTest :watch:testDebugUnitTest
```

During development, run the affected module or test class first. [Testing](TESTING.md)
contains device commands, recorded results and remaining coverage. Focused v5.0.0-adaptive.3 phone
checks passed on Android 7, API 34/35, an API 37 foldable and an API 37.2 emulator. The guide
records their exact scope; these results do not establish complete device compatibility.

[GitHub Actions](.github/workflows/verify.yml) runs JVM tests and lint on pull requests.
Full APK builds and optimized release checks are manual workflow modes. CI does not run
device tests or publish to Google Play. See [CI](CI.md).

## Permissions and background behavior

- The flashlight uses the camera service without opening a camera or requesting camera permission.
- Notification permission is optional on Android 13 and later. Denial does not block LED controls.
- A foreground service owns phone LED output. Blink/SOS holds a partial CPU wake lock through
  cleanup so timing can continue with the display off, subject to device restrictions.
- Watch screen and sound work stop when the app leaves the foreground. Leaving Signal restores
  the previous watch brightness.

Production signing and Play uploads remain manual. A plain release bundle has no production
signing configuration. See [Release workflow](GIT_WORKFLOW.md#release-workflow).

## Documentation

- [Development](DEVELOPMENT.md): setup, build variants and daily checks.
- [Architecture](ARCHITECTURE.md): state, lifecycle, adaptive layout and communication.
- [Testing](TESTING.md): automated/manual checks, results and coverage gaps.
- [Versioning](VERSIONING.md): feature checkpoints and upload codes.
- [CI](CI.md): triggers, workflow modes and artifacts.
- [Git workflow](GIT_WORKFLOW.md): manual branches, commits and release preparation.
- [Changelog](CHANGELOG.md): released and unreleased changes.
- [Third-party notices](THIRD_PARTY_NOTICES.md): bundled icon attribution.
