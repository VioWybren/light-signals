# Testing

Run commands from the repository root in PowerShell. Use Android Studio's normal **Run**
and test actions when preferred. Choose the smallest check that covers a change; a full R8
build and both device suites are not needed after every edit.

## Everyday checks

| Change | Start with | Add when needed |
| --- | --- | --- |
| KDoc or Markdown only | Review the diff, links and examples | No APK or device rebuild for text-only changes |
| Shared signal or codec logic | `:core:test` | Both app JVM suites for integration changes |
| Phone state or repository | `:phone:testDebugUnitTest` | Phone lint and affected device tests |
| Watch state or repository | `:watch:testDebugUnitTest` | Watch lint and affected device tests |
| Compose UI | Affected app's `assembleUitest`, then Run | Relevant lifecycle/UI tests |
| Manifest, permissions, service or hardware | Affected app's lint and Android tests | Physical device check |
| Companion communication | Core/app contract tests | Matching phone/watch device check |
| R8, keep rules or release dependencies | Optimized builds | Paired optimized smoke check |

Run all local JVM suites:

```powershell
.\gradlew.bat :core:test :phone:testDebugUnitTest :watch:testDebugUnitTest
```

Or run one suite or a focused class:

```powershell
.\gradlew.bat :phone:testDebugUnitTest
.\gradlew.bat :phone:testDebugUnitTest --tests "*.TorchSignalSessionTest"
.\gradlew.bat :phone:lintDebug
```

Use `:watch:testDebugUnitTest` and `:watch:lintDebug` for watch-only work. Leave the local Gradle
daemon and incremental outputs available. Avoid routine `clean`, `--rerun-tasks` and repeated
release builds. Use `--stacktrace` after a failure or `--profile` when investigating build time.

JVM HTML reports are written to:

- `core/build/reports/tests/test/index.html`
- `phone/build/reports/tests/testDebugUnitTest/index.html`
- `watch/build/reports/tests/testDebugUnitTest/index.html`

## What local tests cover

- SOS dot/dash timing, gaps, repetition, cancellation and failed output writes.
- Shared palette anchors, slider conversion and compatibility with older saved colors.
- Preference defaults, invalid/non-finite values, safe torch restoration and queued writes.
- Repository initialization, foreground ownership, replacement jobs and recoverable failures.
- Torch ownership, serialized hardware access and CPU-lock cleanup through cancellation/failure.
- Legacy DataMap fields/types/defaults and modern connection, resume and command layouts.
- Ordered action snapshots, mode replacement, readiness, session validation and legacy fallback.

JUnit 4 and `kotlinx-coroutines-test` use virtual time for deterministic logic checks. Internal
constructors allow fake callbacks, scopes and stores; Hilt uses the production constructors.
Root `android.onlyEnableUnitTestForTheTestedBuildType=false` keeps debug JVM tasks available
while instrumented tests target `uitest`.

`test-support` supplies an in-memory Preferences fake and independent wire fixtures. The SOS
reference is `core/src/test/resources/contracts/sos-v1.csv`. Keep fixtures independent of the
production encoders. JVM fakes do not prove Android persistence, permissions, radio delivery
or hardware behavior.

## Android device tests

### Choose the correct apps

Select **uitest** for both app modules in Android Studio's **Build Variants** window. Both
install as **Light Signals Dev**, using `nodomain.greensnowapps.lightsignals.uitest` and
separate data from the regular app. Run the phone module on the phone and watch module on
the watch. Keep regular Light Signals apps closed during paired checks.

Instrumentation targets `uitest`. Build the apps and test APKs when needed:

```powershell
.\gradlew.bat :phone:assembleUitest :phone:assembleUitestAndroidTest :watch:assembleUitest :watch:assembleUitestAndroidTest
```

For a simple manual UI check, build/run only the affected `uitest` app; no instrumentation
APK is needed. In Android Studio, run JVM or Android test classes from their gutter actions
with the appropriate variant/device selected.

### Select devices from PowerShell

```powershell
adb devices -l
$phoneSerial = Read-Host 'Enter the phone serial shown by adb devices'
.\scripts\Test-Android.ps1 -Module phone -Serial $phoneSerial
$watchSerial = Read-Host 'Enter the watch serial shown by adb devices'
.\scripts\Test-Android.ps1 -Module watch -Serial $watchSerial
```

Here, a serial is the device identifier in the first output column, not its model name.
`adb` must be on PATH; Android Studio also supplies it in the SDK's `platform-tools` directory.

The script checks the device type, builds the APKs, verifies the isolated app ID, clears only
the existing test app's data and runs `connectedUitestAndroidTest` for the selected device.
It finds ADB through `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `local.properties` or `-AdbPath`.
For watch runs, a temporary job wakes the display every five seconds and stops on script exit.

Android Test Orchestrator clears test-app data between cases. It does not unlock a secure
keyguard. Keep devices unlocked for UI cases, run screen-off/locked cases last and unlock
between filtered runs when necessary. Preserve failures and rerun results separately; filtered
passes are not one unattended full-suite pass. Wireless ADB can disconnect independently of
the app's Wearable connection.

### Suite responsibilities

| Suite | Covers | Prerequisites / limits |
| --- | --- | --- |
| `PhoneAndroidBehaviorTest` | Permission absence, optional notifications, real foreground service, recorded LED phases, wake locks, recreation, keyboard/page navigation, sound-menu anchoring and cleanup | Uses a recording torch and matching availability binding; suitable for emulators |
| `PhoneControlsAdaptiveLayoutTest` | Non-scrolling controls, original left/right button columns, equal square selectors, 48dp targets, non-overlap, live composition resizing and 2x fonts | Phone emulator; overrides only the test composition, not global display/font settings |
| `PhoneSliderDraftStateTest` | Independent slider drafts survive saved-state restoration while new repository values still replace them | Composition restoration only; does not simulate service/process restart |
| `PhoneTorchHardwareTest` | Actual CameraManager torch callbacks, steady/blink/SOS, screen-off operation and cleanup | Physical rear LED required; unsupported devices skip |
| `PhoneWatchBackgroundBehaviorTest` | Real phone handoff handlers while stopped, state-read reconnect and cold initialization behind keyguard | Some cases require a matching watch app or secure keyguard; inspect skipped assumptions |
| `WearAndroidLifecycleTest` | Foreground ownership, Home/resume, keep-screen-on, cached pages, brightness restoration and recreation | Wear device/emulator; tests restore prior media volume |

The background-handler tests invoke real handlers in the unoptimized app; they do not replace
watch-to-phone radio and remote-launch checks. API 33+ notification cases skip on older Android.
Emulator runs do not prove physical LED compatibility.

Connected reports are under each app's `build/reports/androidTests/connected/` and
`build/outputs/androidTest-results/connected/` directories. These suites do not claim complete
process-death or OS service-restart coverage.

### Focused adaptive phone controls checks

Run the selector geometry tests and compile the phone UI/test sources without packaging or signing:

```powershell
.\gradlew.bat :phone:testDebugUnitTest --tests "*.PhoneControlsGeometryTest" :phone:compileUitestKotlin :phone:compileUitestAndroidTestKotlin
```

On an approved phone emulator, run the layout matrix and existing recreation regression:

```powershell
$env:ANDROID_SERIAL = 'emulator-5554'
.\gradlew.bat :phone:connectedUitestAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=nodomain.greensnowapps.lightsignals.PhoneControlsAdaptiveLayoutTest,nodomain.greensnowapps.lightsignals.PhoneAndroidBehaviorTest#recreationPreservesScreenSelectionAndBlinkMode,nodomain.greensnowapps.lightsignals.PhoneAndroidBehaviorTest#soundMenuStaysAnchoredToItsControl"
```

The layout test uses 320x480, 393x700, 852x760, 800x320, 800x240, 320x308, 320x280 and 320x240 dp controls viewports at
normal and 2x font scale. It verifies the Torch/SOS left column and Sound/Blink right column,
matching side rows when torch is absent, classic 80x40dp phone pills inside 48dp touch targets,
classic-width portrait sliders without moving the side controls,
unfolded controls halfway between the window edges and colour column, separate top/bottom landscape sliders with larger circles and wider control-row spacing,
measured selector geometry and target bounds, including
selected SOS text after resizing and real touches near both edges of each slider and phone-toggle target. These composition overrides do not establish actual Activity
fold/unfold, split-screen, system-inset or service continuity compliance; verify those separately
on the app and record device state/settings before changing them.

For slider draft restoration and explicit keyboard navigation, run these focused classes/methods
with the same isolated `uitest` runner and emulator selection:

- `PhoneSliderDraftStateTest`
- `PhoneAndroidBehaviorTest#keyboardPageNavigationAndSystemBackPreserveTheCurrentPage`
- `PhoneAndroidBehaviorTest#signalPageAndColourSurviveRotationInBothDirections`

The rotation regression turns the actual display to landscape and back while Signal is open,
checking the selected colour, page and immersive bars. It catches focus moving to a preloaded
Controls slider on Android 7 and restores the prior display rotation and lock mode afterward.
Before API 30, bar-visibility assertions use the requested legacy window flags because inset
visibility is approximate; emulator screenshots also verify that system bars are actually hidden.

The navigation check uses Tab, focus, Enter, Escape, Activity recreation on the signal page and
system Back. Enter/Escape require focus inside the relevant Compose tree; opening Signal by
touch alone does not guarantee that Escape will navigate. The in-app Back arrow and system
Back remain available. Each Hilt lifecycle case should run in a fresh test process/data state, as provided
by the configured Android Test Orchestrator. Direct `am instrument` reruns must isolate those
cases explicitly; retained Blink preferences change what a subsequent toggle does.

### Focused phone edge-to-edge checks

Select the isolated phone emulator and run the real-window check on API 24 (minimum),
API 34 (legacy window setup), and API 35 or later:

```powershell
$env:ANDROID_SERIAL = 'emulator-5570'
.\gradlew.bat :phone:connectedUitestAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=nodomain.greensnowapps.lightsignals.PhoneAndroidBehaviorTest#edgeToEdgeKeepsControlsSafeAndSignalPageFullWindow"
```

Repeat with gesture and three-button navigation, light/dark system themes and a display cutout;
include landscape and a large font setting. Restore the emulator's original settings afterward.
The check measures actual system-bar/cutout insets, primary controls, sliders and header actions,
checks platform-appropriate cutout mode and icon appearance, then opens the steady green signal and verifies its full-window bounds
and colour before returning to controls. It also checks automatic system-bar hiding on the
signal page, the requested transient-bar behavior and restoration on Controls. Actual edge-swipe
reveal, automatic re-hiding and Home/resume fullscreen need separate emulator/manual actions;
the instrumented method does not perform those gestures. The page dots must remain
visible on both pages, above the Controls colour slider without overlapping it. The keyboard navigation
case checks fullscreen again after Activity recreation and bar restoration after Escape/Back.
These cases do not operate the torch or play audio.

The phone window uses API-specific themes: legacy bar styling below Android 15, `always`
cutout mode from API 30, and enforced edge-to-edge on API 35+. Its transparent API-35 window
background avoids deriving an opaque navigation-bar colour from the platform theme.
Light-mode Controls uses dark navigation icons over a 40% white translucent backing;
dark mode retains the platform's dark contrast scrim and light icons. Status and gesture-bar
icons follow the system theme. The navigation
mode is identified from tappable insets, including side bars in landscape. App-owned controls consume
safe insets; the signal background fills the window. Signal-page fullscreen is automatic,
without a setting. Android owns edge-swipe reveal and its auto-hide timeout; returning to
Controls restores the bars. Stable system-bar/cutout insets keep Controls and the signal
Back action in place while bars hide or temporarily overlay the window. Light-mode Controls
draws the backing only beneath visible tappable navigation bars, including side bars,
replacing the platform's light contrast scrim. API 26-28 uses the equivalent legacy window
colour. Dark mode, gesture navigation and the full-window signal colour have no added backing.
The generic AndroidX edge-to-edge helpers
retain deprecated Window colour setters in the optimized baseline, so this migration uses the
versioned themes plus `WindowInsetsControllerCompat` instead. After changing this setup,
inspect the optimized `releasecheck` DEX and compiled API-35 theme as well as running the UI
check. Play Console must reassess a new uploaded release before its warnings can be confirmed cleared.

Recorded **26 November 2026** on the Pixel 8 `LightSignals_API35` AVD: all four real-window
cases passed (portrait/light with both navigation modes; landscape/dark with 2x fonts and a
cutout, also with both navigation modes). The optimized APK passed direct portrait and
large-font landscape controls/signal/back checks. Its dark three-button navigation scrim
matched the pre-migration APK exactly. Optimized DEX inspection found zero deprecated
status/navigation colour-setter calls and zero executable cutout-mode assignments.
These checks used isolated debug-signed apps; Play Console reassessment and fresh
pre-Android-15 runtime checks remain separate.

Fullscreen/contrast checkpoint, **1 December 2026**, before `adaptive.1`: on
`LightSignals_API35`, four real-window cases passed
(light/dark three-button portrait, light three-button landscape at 2x fonts, and light
gesture portrait). Keyboard/Enter/Escape/Back navigation and signal-page recreation passed;
the adaptive layout check passed all 16 window/font combinations without scrolling.
Direct emulator checks confirmed edge-swipe reveal, automatic re-hiding, bar restoration on
Controls and fullscreen after Home/resume. Light-mode control bounds matched the baseline;
the dark-mode navigation band matched its previous appearance. All 69 focused phone unit
tests passed; release lint reported zero errors and the same 29 warnings. Emulator settings
were restored. Samsung Android 16 appearance and older Android runtime checks remain manual.

Feature checkpoint **`adaptive.1`**, **1 December 2026**: the phone APK and test APK built;
the full development versions and retained production package/version/code were verified for
both modules. The phone APK label is **Light Signals Dev**, and its menu shows
`v5.0.0-adaptive.1-uitest`. Four real-window checks passed on `LightSignals_API35`: three-button
portrait at 1x and 2x fonts, three-button landscape at 2x, and gesture portrait at 1x. They
assert page-dot visibility on both pages and separation from the Controls colour slider.
Visual inspection confirmed the 14dp Controls indicator row avoids title overlap at 2x fonts.
Direct checks again passed edge reveal/auto-hide, Back restoration and Home/resume fullscreen.
The final gesture attempt was rerun alone after the harness prematurely restored settings;
it passed without a source change. Original emulator settings were restored afterward.
Watch runtime and optimized APK checks were not repeated for this checkpoint.

Feature checkpoint **`adaptive.2`**, **1 December 2026**: selected-page dots are filled white;
other dots are outlined white with transparent centres. Both use thin dark edging for
contrast over the photograph. Their 10dp footprints, spacing and positions are unchanged.
The phone APK/test APK built, and development/production metadata was checked for both modules.
Direct emulator checks passed Controls/Signal navigation, transient edge reveal/auto-hide
and Home/resume fullscreen. The real-window case passed portrait and landscape at 2x fonts;
described Controls bounds matched `adaptive.1`. Original emulator settings were restored.
No JVM suites, watch runtime or optimized APK checks were repeated for this drawing change.

## Optimized release validation

Before a release, run the combined check once from the approved source:

```powershell
.\gradlew.bat :core:test :phone:testDebugUnitTest :watch:testDebugUnitTest :phone:lintRelease :watch:lintRelease :phone:bundleRelease :watch:bundleRelease :phone:assembleReleasecheck :watch:assembleReleasecheck
```

If the JVM suites already passed and only keep rules changed, repeat the affected optimized
builds and device checks rather than every earlier test.

`releasecheck` uses R8, debug signing and the `.uitest` app ID. Select it in Android Studio
and use **Run** on both devices, or install the built APKs using the serials collected above:

```powershell
adb -s $phoneSerial install -r -t .\phone\build\outputs\apk\releasecheck\phone-releasecheck.apk
adb -s $watchSerial install -r -t .\watch\build\outputs\apk\releasecheck\watch-releasecheck.apk
```

These replace the corresponding test apps. Use matching IDs and certificates on the pair.
Reinstall the unoptimized `uitest` apps before running instrumentation.

For manual release checks:

1. Check screens, icons, version labels, sound selection, watch volume and brightness restoration.
2. Connect from the phone and verify that the watch imports its settings. With Blink selected
   on the watch, select SOS on the phone. Check that each watch color, flashlight and sound
   action restores the watch's complete configuration, selecting phone SOS again before each.
3. Close/reopen each app and interrupt/restore connectivity. A remembered relationship can resume;
   explicit disconnect must stay disconnected until the user reconnects.
4. Open the phone app once, dismiss it, then lock it. Connect from the watch, wait about 30 seconds
   and exercise LED/Blink/SOS/stop without unlocking. Android force-stop is a separate scenario.
5. While the locked phone is blinking, disconnect/reconnect from the watch, first keeping its
   app open and then dismissing/reopening it. The blink must continue and the watch must import
   current phone settings.
6. Unplug the phone and observe screen-off blinking for at least three minutes, then SOS for
   at least three minutes. Include fast/slow blinking and record Battery Saver, model and OS.
7. Stop LED and sound; check notification removal. Record the exact commit, variant, versions,
   devices, results and any skips.

USB and instrumentation activity can keep the CPU awake. Automated wake-lock checks do not
replace unplugged observation or establish forced-Doze behavior.

Release artifacts are under each app's `build/outputs/bundle/release/`. Retain the corresponding
`build/outputs/mapping/release/mapping.txt` for crash deobfuscation. Measure uncompressed DEX
separately from AAB/download size. A locally debug-signed `releasecheck` app does not verify
production signing or an in-place Play upgrade.

## Recorded results

Last documentation review: **9 December 2026**. The results below retain the checkpoint,
artifact identity and limits of each run. No device tests or builds were repeated for the
documentation-only finalization.

The maintainer confirmed v5.1.0 availability on Play from **9 December 2026**. Its source
configuration uses phone code `375101` and watch code `375100`; tag `v5.1.0` points to
verified master commit `2861ab6`. No new device test results were supplied with this
publication report. Earlier APKs and results below retain their original versions and hashes.

### Current phone checkpoint: adaptive.3

The phone rotation fix followed `35e7dda` and was merged into `develop` at `83d4a29`. The optimized
test app is **`v5.0.0-adaptive.3-releasecheck`**, with SHA-256:

```text
17ace3553c171a46ed60b1de5c570ce0369426517495d6ba9132ec3c6b7a5c94
```

It uses the isolated `.uitest` package and debug signing. Instrumented cases use the matching
unoptimized `v5.0.0-adaptive.3-uitest` app and its test APK. All rows in the following table
were recorded on **2 December 2026**; counts describe focused cases, not full suites.

| Device / runtime | Passed checks | Limits |
| --- | --- | --- |
| Android 7 / API 24 emulator | Rotation regression, keyboard navigation and edge-to-edge cases; four optimized portrait/landscape layout cases at 1x/2x fonts; transient bars, Home/resume and Back; 27 phone repository unit tests | The previous rotation behavior was reproduced before the fix. Software checks do not prove physical LED or audio behavior. |
| Android 7 tablet | User reported the tablet retest passed | Manual report; individual checklist items and the installed APK hash were not independently recorded. |
| Pixel 8 / API 34 emulator | Eight instrumented cases, eight optimized 2x-font layout cases and four optimized fullscreen cases | Light/dark themes and gesture/three-button navigation; actual portrait/landscape windows. |
| LightSignals_API35 emulator | Eight instrumented cases, eight optimized 2x-font layout cases and four optimized fullscreen cases | Same focused matrix as API 34; not a full app or paired-device suite. |
| Pixel 10 Pro Fold emulator, configured API 37.0 | Ten optimized layout cases across folded/open windows, orientation, normal/2x fonts and dark mode; selected page/color/Blink/SOS continuity; focused keyboard checks; two fullscreen cases | The runtime's major API 37 was recorded; minor 37.0 comes from the AVD configuration. Mode selection continuity does not measure exact pulse timing or audio. |
| Pixel 10 / API 37.2 emulator | Eight instrumented cases, eight optimized 2x-font layout cases and four optimized fullscreen cases | Runtime `ro.build.version.sdk_full=37.2` and 16,384-byte pages verified on x86_64. This does not cover every architecture or physical 16 KB device. |

Emulator settings were restored after the checks. The watch app was not rebuilt and paired
testing was not repeated for this phone-only fix. The preceding manual solo/paired check
passed with **`v5.0.0-adaptive.2-releasecheck`** visible on both devices; its checklist and
installed artifact hashes were not separately recorded.

On 3 December 2026, the maintainer confirmed that the Android 7/documentation PR was
merged with **quick**, **full** and **release** CI green. Local `develop` was verified at
`83d4a2947e15733300b48a5e1c12852c7ff34b9c`. Exact CI run commit IDs/URLs were not
independently fetched. The maintainer subsequently verified release commit `2861ab6`;
its final CI run details were not independently collected.
See [CI.md](CI.md) for workflow modes and [GIT_WORKFLOW.md](GIT_WORKFLOW.md) for the handoff.

### Earlier release and permission-free candidates

The following results were last reviewed on **17 November 2026**. Local Gradle 9.9.1
verification and short optimized paired checks passed for **v5.0.0** on 16 November.
Earlier automated Android and compatibility runs belong to the preceding permission-free
candidates. Their historical test counts are not the current suite inventory.

| Check | Recorded result | Scope |
| --- | --- | --- |
| JVM suites, v5.0.0 / Gradle 9.9.1 | 147 passed: core 21, phone 64, watch 62; no failures/errors/skips | Normal local Gradle run at that checkpoint |
| Debug and release lint | Zero errors; phone 29 warnings, watch 37 warnings | Candidate reports; not warning-free |
| Phone SM-A536E, API 36 | Platform, hardware and stopped/locked-phone regressions passed | Filtered runs with manual unlocking; not one unattended suite |
| Watch SM-L310, API 36 | Five lifecycle cases passed | Physical watch |
| API 24 emulator | 11 applicable phone cases passed; optimized startup/tile check passed | Minimum-API software behavior, no physical LED proof |
| API 33 / 34 emulators | 13 selected cases passed on each | Earlier permission-free checkpoint; not a fresh final-candidate run |
| SM-A520, Android 8.0.0 / API 26 | Manual steady/Blink/SOS/stop and unplugged screen-off checks passed with Battery Saver enabled | Earlier permission-free debug APK, confirmed by user; no ADB automation |
| Optimized paired apps, v5.0.0 | State transfer, mode replacement, locked-phone reconnect paths, SOS and stop passed | User report after the Gradle 9.9.1 build; matching `releasecheck` apps |
| Unplugged screen-off LED | Blink and SOS each passed at least three minutes | User report; usual Battery Saver setting, exact on/off value not separately recorded |
| Release packaging | Required Protobuf fields preserved; optimized APK ZIP and inspected 64-bit ELF alignment passed 16 KB checks | Static inspection at this older checkpoint; adaptive.3 has the separate x86_64 runtime result above |
| v5.0.0 test artifact metadata | Shared `v5.0.0`, phone 375001, watch 375000 checked in generated `releasecheck` metadata | Isolated, debug-signed artifacts; production signing acceptance and Play delivery remain separate |

Earlier permission checks are detailed in [PERMISSION_EXPERIMENT.md](PERMISSION_EXPERIMENT.md).
The validation session retained Gradle XML, lint reports, artifact hashes and manual results
outside the repository. Keep future release evidence with the tested commit and artifact hashes.
The GitHub migration is complete. PR verification, final release confirmation and
artifact-specific runtime evidence are distinguished above.

## Remaining coverage

- Recorded checks of the Play-delivered v5.1.0 update: saved settings, package/version,
  solo/paired behavior and association with the approved release source. Availability
  alone does not record those checks; earlier debug-signed test apps use separate data.
- Production-data-preserving upgrade coverage. No recorded test establishes the
  historical 3.03-to-v5.0.0 migration either; retain each actual upgrade path and result.
- Mixed released-version phone/watch pairs and broader manufacturer/OS coverage, including
  physical Android 7 LED operation.
- Real DataStore migration/corruption, process death, OS service recreation and force-stop behavior.
- Extended Doze/manufacturer restrictions and long-duration battery/audio/memory testing.
- Broader 16 KB runtime coverage, including other shipped architectures and the next
  production candidate; the focused API 37.2 x86_64 emulator result is already recorded.
- Independent retention of final v5.1.0 CI run details, uploaded artifact hashes and
  delivered-build evidence. The maintainer's release verification is recorded above.
- Remaining Google Play adaptive-quality evidence, including any untested window/device
  cases and Play Console reassessment of edge-to-edge warnings after an uploaded release.

Do not convert an assumed or planned check into a passed result. Publication and upgrade
approval remain separate from the local checks above.
