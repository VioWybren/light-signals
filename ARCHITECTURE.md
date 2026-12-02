# Architecture

Light Signals has two Android apps and one shared Kotlin library. Either app can work on its
own. A connected watch can also control the phone.

## Module boundaries

| Module | Owns | Depends on |
| --- | --- | --- |
| `core` | Color palette, SOS timing, signal snapshots and communication message formats | Kotlin/JVM and coroutines |
| `phone` | Phone UI, saved settings, companion receiver, LED service and audio/torch adapters | `core`, Android and Compose |
| `watch` | Watch UI, saved settings, phone requests, local audio and brightness | `core`, Wear OS and Compose |

```mermaid
flowchart LR
    phone[phone: Android app] --> core[core: Kotlin/JVM library]
    watch[watch: Wear OS app] --> core
```

[settings.gradle.kts](settings.gradle.kts) declares these three modules. `core` has no Android
context, UI, DataStore, Hilt or Google Play services dependency. Its callers supply coroutine
execution, cancellation and output cleanup.

The apps have separate version codes and can be built or uploaded independently. Their
shared library is included in each app. See [Versioning](VERSIONING.md).

## Source layout

- `core/src/main/kotlin`: palette, SOS engine, snapshots and message encoders/decoders.
- `phone/src/main` and `watch/src/main`: platform code, repositories, ViewModels and UI.
- Each module's `src/test`: local JVM tests.
- Each app's `src/androidTest`: Android integration tests.
- `test-support`: shared JVM fakes and reference fixtures, included only in app tests.
- `instrumentation-support`: shared Android test runner and device helpers.

The support directories are source inputs, not Gradle modules or production dependencies.

## State and responsibilities

- Activities host Compose UI and report lifecycle changes.
- ViewModels expose state flows and handle screen events.
- Repositories own selections, saved-setting restoration, signal jobs and companion sessions.
- Platform adapters own camera, audio and other Android calls. Hilt supplies shared instances.

A selected mode is separate from its current output phase. Blink can stay selected while the
screen or LED is dark. Connection and sound icons describe control/routing state; they do not
prove that a physical output is active.

Settings load asynchronously. Controls wait for readiness. Restoration bounds invalid values
and never restarts a saved torch session. Stored color positions can use current or historical
encodings; the shared palette maps both without confusing them with slider coordinates.

Saved selection ordinals, preference keys and DataStore filenames are compatibility contracts.
The phone repository still uses the main ViewModel's selection enum. Preserve its order when
refactoring.

## Adaptive phone controls

`PhoneMainScreen` reserves safe insets, the header and page dots. `PhoneControlsLayout` then
reserves the sliders and side actions before measuring the three color selectors.

- Torch/SOS stay on the left; Sound/Blink stay on the right.
- All three selectors use one square size, calculated in whole pixels.
- The pure geometry helper compares a row with a traffic-light column. It keeps the column
  when its diameter is at least 85% of the row's diameter.
- A remaining viewport with a shortest side of at least 600dp uses expanded proportions.
  Its side controls sit halfway between the window edges and the color column.
- Compact action pills are 80x40dp; expanded pills are 100x48dp. Their input slots remain
  at least 48dp high.
- The color slider normally stays at the top and the Blink interval slider at the bottom.
  Classic portrait sliders span the safe width independently of the action padding.
- If two slider rows would leave selectors smaller than 56dp, both sliders share one row.
- Wide windows at most 480dp high allow larger selectors. Side actions spread vertically
  when the selectors use a row.

These decisions use the available window, not a device model or fixed orientation. The
Controls page has no scrolling container. [Testing](TESTING.md#focused-adaptive-phone-controls-checks)
records the supported window/font matrix; arbitrarily small windows are not guaranteed to fit.

Color dragging previews a local saveable draft and commits on release. Blink interval changes
affect timing during dragging and persist on release. A new repository value replaces the
matching draft. Resizing changes geometry, not timing or companion communication.

## Pages and system bars

`PhoneScreenHost` aligns the pager with the repository's selected page after restoration.
Preloaded offscreen content cannot take focus. Visible content keeps normal focus behavior,
preventing an Android 7 slider from pulling Signal back to Controls after rotation.

Page arrows and system Back provide explicit navigation. Enter/Escape handling needs focus
inside the relevant Compose tree; touching a page alone may not establish it. White filled
and outlined dots show the selected page without owning another copy of signal state.

`PhoneMainActivity` owns system-bar visibility:

- Controls keeps the bars visible.
- Signal always hides them. An edge swipe reveals them temporarily; Android owns the hide timeout.
- Returning to Controls restores the bars. Resume and window-focus callbacks reapply the mode.
- Repeated reports of the same page do nothing, so they do not interrupt a transient reveal.

Versioned themes set edge-to-edge and cutout behavior. Safe insets protect Controls and the
Signal Back action while the signal background fills the window. From API 29,
`PhoneNavigationBarProtection` draws translucent white behind visible three-button navigation
on light-mode Controls. API 26–28 uses the equivalent theme color. Dark mode and gesture
navigation retain their existing treatment. Inset callbacks update appearance without hiding
the bars again or consuming navigation input.

## Lifecycle and resources

| Owner | Lifetime and cleanup |
| --- | --- |
| Phone Activity / main ViewModel | Initializes controls before the first Compose draw. Configuration changes retain the ViewModel. Clearing it detaches companion listeners and requests torch shutdown; Home/stop alone does not. |
| Phone repository | Owns restoration, screen timing and legacy-state collection. Cleanup cancels those jobs; queued preference writes have a separate lifetime. |
| Watch Activity | Acquires instance tokens in `onStart` and releases them in `onStop`. Shared foreground work ends after the last owner leaves. |
| Watch repository | Foreground ownership bounds screen timing, command delivery and connection monitoring. A separate writer saves preferences in order. |
| Flashlight service | Owns the foreground notification, LED timing and LED sounds. Shutdown cancels the signal and attempts to turn the LED off. |
| Torch driver / session controller | Serializes camera-service writes. Owner tokens stop old cleanup from switching off a newer session. |
| Sound players | Track sample IDs, pending requests and playback stream IDs separately. Stop clears pending playback. |
| Watch Signal screen | Only the selected, started page changes brightness. Stop or disposal restores the previous value. |

Blink/SOS holds a partial CPU wake lock through the final torch-off attempt. Cleanup ignores
coroutine cancellation long enough to attempt output-off and lock release. Steady LED output
does not hold this timing lock. The Activity's keep-screen-on flag is a separate resource.

The phone LED service can continue while the Activity is stopped. It is not sticky: after
destruction it needs a new start request. Watch foreground cleanup stops local screen/sound
work and pauses the remembered phone relationship. These rules do not guarantee recovery
after Android force-stop or every manufacturer's background restriction.

## Threading

- UI events, lifecycle callbacks and control-state changes run on Main.
- ViewModels use `viewModelScope`; watch foreground work uses a session-owned scope.
- Phone transport also locks listener registration and session transitions.
- Torch writes use IO under a mutex. The phone's flash-availability query also runs on IO.
- DataStore handles its storage work. Preference writers outlive signal jobs; the watch writer uses IO.
- SoundPool methods and load callbacks share a lock.
- Horologist's application scope uses `SupervisorJob` and `Dispatchers.Default`, separately
  from Main-owned control sessions and storage writers.

Wearable operations suspend while awaiting results. UI state changes remain on Main.

## Failure handling

| Failure | Result |
| --- | --- |
| Preference read IO error | Report the error and use empty preferences for defaults. Cancellation and non-IO errors propagate. |
| Corrupt DataStore file | Replace the whole file with empty preferences, including remembered-link records. |
| Preference write IO error | Report it without undoing the accepted in-memory selection. Acceptance does not prove disk persistence. |
| Flash discovery or LED write | Discovery is only an availability hint. The driver separately requires a rear flash. Failed service startup or LED enable clears torch selection; final off-writes are best effort. |
| Notification refresh | Log a refresh failure without undoing a running LED signal. |
| Sound sample load | Drop pending playback without automatic reload; the watch also logs the failure. Stop prevents a late callback from restarting playback. |
| Companion command | Decode layout/values, then separately check sender, session, sequence and freshness. Acceptance does not prove disk, audio or LED success. |
| Watch command delivery | Local edits apply before acknowledgement. Failure or expiry pauses delivery without rolling them back. Queue overflow ends active delivery or abandons the pending handoff. |

Cancellation, foreground stop, transport loss, explicit disconnect and process recreation are
different events. They do not all erase the remembered relationship or queued storage writes.
Member KDoc describes the detailed cleanup and callback contracts.

## Phone and watch communication

Google Play services provides discovery, companion launch, request/reply messages and legacy
DataItems. A discovered capability or cached node ID alone does not authorize a command.

### Connection and state transfer

| Event | State direction / result |
| --- | --- |
| Phone starts synchronization | Launch the watch, confirm the handoff and import the phone configuration on the watch. |
| Watch connects to a new phone | Confirm the handoff and send the watch configuration to the phone. |
| Watch reconnects to its last phone | Read current phone settings through `handoff_state`. |
| Remembered link resumes | Agree on a new command session and import the returned phone state before control resumes. |
| User acts on the linked watch | Send the complete configuration captured for that action: mode, output, color, interval, sound and page. |
| User acts on the phone | Apply locally. A later watch action can replace those settings. |
| User explicitly disconnects | Revoke the relationship and disable automatic resume. The request itself does not turn off the phone signal. |

The apps transfer state at handoff/reconnect; they do not continuously mirror every edit in
both directions. Connection/status checks carry no signal settings. Watch actions are sent
in order, including edits made while a handoff is pending.

The phone checks modern commands against sender, capability, registration, readiness, session,
increasing sequence, timestamp and action/snapshot consistency. Decoding and authorization
are separate steps. A ready phone can accept a verified handoff while its Activity is stopped
or locked; the app does not dismiss the keyguard.

### Interruptions and recovery

- Watch foreground stop and temporary connection loss pause delivery but retain the link.
- Phone ViewModel cleanup pauses the link. Availability notices and watch monitoring can resume
  it when phone controls are ready again.
- Remembered-link monitoring retries with bounded delays. A retry pauses control; a rejection
  disarms the relationship.
- Explicit disconnect disables automatic resume. The last-phone routing hint is not permission
  to reconnect automatically.
- Paused control keeps watch sound suppressed unless the user explicitly chooses local sound.
  Reconnection imports phone settings and routes linked sound back to the phone.

The watch backs up its standalone profile in memory before importing phone settings. Linked
edits use separate saved records. Explicit disconnect restores the standalone profile; after
process death, standalone preferences load before the remembered link is negotiated again.

### Protocol compatibility

- `ControlStateWire` retains legacy `/control_state` field names and types. Legacy listener/link
  gates do not add modern session, sequence or timestamp validation.
- Modern phone request paths remain under `/light_signals/phone/v3/`. The app version does
  not rename the protocol.
- The original 37-byte command remains supported. New `control_state` requests attach a
  correlated full snapshot.
- An empty reply from an unsupported action endpoint permits the older per-control path.
  Rejection or timeout does not. A malformed state-read reply is not permission to overwrite
  the phone with the watch profile.

Wire tests do not replace mixed-version paired-device checks. See [Testing](TESTING.md#remaining-coverage).

## Entry points, permissions and builds

The Quick Settings tile opens Controls; it does not toggle the LED. The Activity consumes its
navigation request once the pager is ready. Android 13+ offers the system add-tile flow;
older versions show manual guidance.

Torch control uses the camera service without camera permission. Notification permission is
optional on Android 13+. A grant refreshes the active notification; denial leaves LED selection
unchanged. The foreground service uses `specialUse` on Android 14+.

All four app build types share `src/main` Kotlin. `release` and `releasecheck` use R8 code/resource
optimization. Each app's `src/main/keepRules/horologist-protobuf.keep` preserves fields used
reflectively by companion requests. Private-handler instrumentation targets unoptimized
`uitest`; paired optimized checks remain separate.

Both apps use AGP's built-in Kotlin support and the Compose compiler plugin; `core` uses
Kotlin JVM. They compile against API 37.2 and target API 37. Build, package and signing
differences are in [Development](DEVELOPMENT.md#build-variants).

## Documentation maintenance

KDoc covers named declarations, private helpers, constants, enum entries and constructor
properties in production and tests. Class `@property` tags can document constructor fields;
accessors can share the property's contract. Local variables and generated members do not
need repeated descriptions.

- Explain responsibility, state changes, units, bounds, defaults and null meanings.
- Identify the owner, thread/scope, lifecycle and cleanup behavior.
- Describe suspension, callbacks, failures and cancellation where callers need them.
- Distinguish accepted state from storage, transport and physical output success.
- Keep test descriptions aligned with assertions, prerequisites, fakes and coverage limits.

For text-only changes, review the diff and links. If Kotlin comments change, parsing and a
comparison that excludes comments/whitespace can confirm that code is unchanged. Keep runtime
results tied to their tested checkpoint and artifact. See [Testing](TESTING.md) and [CI](CI.md).
