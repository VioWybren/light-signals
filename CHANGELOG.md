# Changelog

Released changes keep their original versions and dates. Current development changes remain
under **Unreleased** until publication.

## Unreleased

No changes recorded.

## v5.1.0 — 9 December 2026

Available on Google Play from **9 December 2026**, as confirmed by the maintainer.
Release configuration: phone code **375101**, watch code **375100**.
Tag `v5.1.0` points to verified release source `2861ab6`.

### Added

- Explicit phone arrows for moving between Controls and Signal.
- Feature checkpoint names in development versions and a **Light Signals Dev** launcher label.
- A development guide for setup, build variants and focused checks.

### Changed

- Fit phone controls to changing window sizes and font settings without scrolling. Keep the
  classic side buttons, full-width portrait sliders and equally sized round color selectors.
- Increase selector size and vertical action spacing in classic landscape. Position expanded
  side controls halfway between the window edges and color column.
- Handle system-bar and cutout insets on Controls while Signal fills the window. Signal always
  hides the system bars, supports temporary edge-swipe reveal and restores them on Controls.
- Improve light-mode three-button navigation contrast while retaining the photograph and
  existing dark-mode appearance.
- Show the two-dot page indicator on both pages, using filled/outlined white dots with dark
  edging. Reserve its Controls row so large title text cannot cover it.
- Compile both apps against API 37.2 while keeping target API 37. Use AGP's built-in Kotlin in
  the Android modules and the Kotlin JVM plugin in `core`.
- Update the build configuration to Gradle 9.9.3, AGP 9.5.3 and Kotlin 2.4.21.
- Finalize KDoc and project guides for state, lifecycle, cancellation, failure handling and
  adaptive UI behavior. Separate current checks from historical results.

### Fixed

- Keep Signal visible during rotation by preventing preloaded offscreen phone controls from
  taking focus, including on Android 7 tablets.

### Repository maintenance

- GitHub Actions provides quick pull-request checks and manual full/release modes.
- GitHub migration is complete. The Android 7/documentation PR was merged into `develop`
  at `83d4a29`, with quick/full/release CI green as confirmed by the maintainer. The maintainer
  then verified release commit `2861ab6`. Bitbucket remains a backup. See [CI](CI.md).

## v5.0.0 — 25 November 2026

This release consolidates the application changes since production version 3.03.

### Added

- A phone Quick Settings tile that opens Controls, with setup guidance in the menu.
- Version labels in the phone menu and watch sound screen, plus version details in Activity logs.
- A shared color slider with orange, violet and white at the end.
- Phone-started watch connection with configuration transfer.
- Remembered companion relationships, availability checks and automatic resume after temporary
  interruptions. Explicit disconnect disables automatic resume.
- Repository, palette, SOS and communication-contract tests, shared test helpers, isolated test
  apps, physical LED tests and optimized test builds.
- A manual Bitbucket verification pipeline and guides for testing, versioning and architecture.
- Production/test KDoc covering lifecycle and resource ownership.

### Changed

- Use shared display version `v5.0.0`, phone code `375001` and watch code `375000` from
  [gradle.properties](gradle.properties).
- Remove camera permission, its prompts and obsolete permission UI. Keep flashlight control
  through CameraManager and make notification permission optional on Android 13+.
- Keep phone controls usable during watch control. Each watch action transfers its captured
  full configuration; phone edits are not continuously mirrored to the watch.
- Import current phone settings on resume or reconnection to the last phone, preserving a
  running phone signal.
- Route linked sound to the phone. Allow an explicit offline choice to restore watch sound.
- Use the watch's media-volume range and lifecycle-owned brightness.
- Share palette, SOS timing, snapshots and communication codecs through `core`.
- Restore preferences asynchronously and wait for readiness before applying controls.
- Use lifecycle-aware UI collection and explicit watch foreground ownership.
- Refresh launcher/splash assets, localized accessibility labels and Wear Material 3 styling.
- Replace Material Icons dependencies with the required XML vectors and retain their attribution.
- Use Gradle 9.9.1 for this release and enable R8 code/resource optimization. Keep reflected
  Horologist Protobuf fields through targeted rules.

### Fixed

- LED Blink/SOS pausing or becoming steady when the display turns off. Keep a partial CPU
  wake lock through cancellation-safe cleanup.
- Old torch jobs affecting newer signals; serialize writes and check owner tokens.
- Missing foreground notification after its first permission grant, and incomplete cleanup.
- Companion discovery, stale connection indicators and recovery after either app reopens.
- Watch actions leaving the phone in a locally selected mode; apply captured settings in order.
- Locked-phone handoff rejection based only on Activity visibility.
- Explicit reconnect stopping a running phone blink.
- Unhandled hardware/discovery failures, unsafe torch restoration and invalid saved settings.
- Cancellation, queued preference writes, SoundPool stream tracking and duplicate/late playback.
- Watch cleanup using uninitialized audio resources or cached pages changing brightness.
- Palette discontinuities and compatibility with older saved color positions.
- Splash clipping, monochrome proportions and the extra startup loading indicator.
- Minimum-API tile/test compatibility, Bitbucket SDK installation and build-memory settings.
- Generated build files and local device selections entering source control.

### Compatibility

- Validate modern companion messages against sender, capability, session, timestamp, sequence
  and action/snapshot consistency.
- Keep remembered relationship identity separate from the last-phone routing hint.
- Retain legacy DataItem fields, preference keys and the earlier command endpoint.

### Release record

- Phone (`375001`) and watch (`375000`) were published on Google Play on 25 November 2026.
  Play Console records 16 November 2026 as the rollout start date.
- Both published bundles record source commit `2e3cb30a365493397d02e35bc0dd66482af5950a`.
- Local Gradle 9.9.1 and optimized paired checks passed for this release. Other results retain
  their original candidate attribution in [Testing](TESTING.md#recorded-results).
- No recorded result establishes the historical 3.03-to-v5.0.0 upgrade or all mixed-version
  pairs. See [Remaining coverage](TESTING.md#remaining-coverage).
- Signing and publishing are manual; there is no automated Play deployment.
