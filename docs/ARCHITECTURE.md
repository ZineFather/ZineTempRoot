# Architecture

ZineTempRoot is a multi-module Android project. The UI knows nothing about exploits. Device data, compatibility rules, session rules and report building are separate modules with small interfaces.

## Modules

```text
:app
  Compose UI, MainActivity, AppViewModel, AppContainer, confirmation dialogs, screenshot tests
    |
    +-- :core:designsystem   Theme, colors, fonts, shared Compose components
    +-- :core:device         Read-only Android device and property readers
    |     +-- :core:model
    +-- :core:compatibility  Firmware-exact check engine
    |     +-- :core:model
    +-- :core:session        RootProvider, RootVerifier, logs, persistence, SessionController
    |     +-- :core:model
    +-- :core:diagnostics    Plain-text report builder
          +-- :core:model
          +-- :core:compatibility
          +-- :core:session
```

`core:model`, `core:compatibility`, `core:session` and `core:diagnostics` are pure Kotlin/JVM modules with no Android dependency. `core:device` and `core:designsystem` are Android libraries. `app` is the only Android application module.

## Data flow

```text
Android build fields / getprop / procfs
        |
        v
AndroidDeviceInfoProvider  --->  DeviceSnapshot
                                      |
                                      v
                            CompatibilityEngine  --->  CompatibilityReport
                                      |
AppViewModel <---- SessionController <+---- Device scan + report
   |                   |       |
   |                   |       +--> UnavailableRootProvider (no backend)
   |                   |       +--> ProcfsRootVerifier
   |                   |       +--> ProcfsBootIdProvider
   |                   |       +--> FileSessionStore
   |                   +----------> SessionLog ---> FileLogStore
   |
   v
AppUiState ---> Compose screens
```

The ViewModel combines the device scan, the session flow and the log flow into one `AppUiState`. Screens receive state and callbacks only. They do not read files or start backends.

## Key interfaces

### DeviceInfoProvider

```kotlin
fun interface DeviceInfoProvider {
    suspend fun read(): DeviceSnapshot
}
```

The Android implementation reads public `Build` fields, selected read-only properties with `getprop <key>`, the kernel release, `/proc/sys/kernel/random/boot_id`, and `/sys/fs/selinux/enforce`. It uses no shell. It catches errors and leaves fields empty, which makes compatibility fail closed.

### RootProvider

```kotlin
interface RootProvider {
    val displayName: String
    suspend fun availability(): ProviderAvailability
    suspend fun requestRoot(bootId: String): ProviderResult
    suspend fun endRoot()
}
```

The only implementation in this milestone is `UnavailableRootProvider`. Its `availability()` always returns `attached = false`. `requestRoot()` returns a failure. It cannot execute anything.

A future backend can implement this interface, but the rules in [RESEARCH_INTEGRATION.md](RESEARCH_INTEGRATION.md) apply. Wiring a backend requires a code change and review. The app does not load external code.

### RootVerifier

```kotlin
fun interface RootVerifier {
    suspend fun verify(): RootVerification
}
```

`ProcfsRootVerifier` checks the app process directly:

- UID and effective UID from the `Uid:` line in `/proc/self/status`;
- effective capability mask from `CapEff:` in the same file;
- `CAP_DAC_OVERRIDE` (bit 1) must be set;
- SELinux context from `/proc/self/attr/current` must be readable and non-empty.

`verified` is true only when all conditions pass. A backend message is not an input to this check.

### SessionStore and LogStore

`SessionStore` saves `PersistedSessionState(bootId, session, diagnosticOnly)`. `LogStore` saves the log list. The file implementations write JSON under the app's private `filesDir` using an atomic move when possible.

The session record is small. The log is capped at 250 entries and 500 characters per message.

## Session state machine

```text
IDLE
  |
  | requestSession(confirmed = true)
  |   requires: diagnostic-only off, backend attached, boot ID readable, no open session
  v
REQUESTED
  |-- backend failure ------------------------------> FAILED (PROVIDER_ERROR)
  |-- backend success, verifier fails ---------------> FAILED (VERIFICATION_FAILED)
  |-- backend success, verifier passes --------------> ACTIVE_VERIFIED
  |
ACTIVE_VERIFIED
  |-- user ends with confirmation -------------------> ENDED (USER_ENDED)
  |-- availability check or restore fails proof ----> FAILED (VERIFICATION_FAILED)
  |-- next launch, boot ID changed or unreadable ----> EXPIRED (REBOOT_DETECTED)
```

Additional rules:

- `REQUESTED` found after an app restart becomes `FAILED (PROVIDER_ERROR)`. The result is unknown, so it is not treated as active.
- `ACTIVE_VERIFIED` found in the same boot is verified again. A failed check becomes `FAILED (VERIFICATION_FAILED)`.
- A saved open session becomes `EXPIRED (REBOOT_DETECTED)` when the saved boot ID is missing, the current boot ID is unreadable, or the two values differ.
- `requestSession(false)` and `endSession(false)` return `ConfirmationRequired` before any backend call.
- Turning diagnostic-only mode off needs `confirmed = true`. Turning it on does not.
- Diagnostic-only mode cannot change while a session is open.

## Diagnostic-only mode

- Default: on.
- Stored in the session state file.
- Blocks `requestSession` in the controller, not only in the UI.
- Turning it off removes one software gate. It does not attach a backend or allow any privileged action by itself.
- The UI button for root is disabled unless a backend is attached, the mode is off, no session is open and the controller is not busy.

## UI layer

- `MainActivity` enables edge-to-edge drawing and hosts `ZineRoot`.
- `ZineRoot` collects `AppUiState` with lifecycle awareness and forwards events.
- `ZineTempRootApp` is a stateless shell. It takes `state`, an event flow and callbacks. This makes it testable with Paparazzi without an Android device.
- Compact screens use a bottom navigation bar. Widths of 840 dp and above use a navigation rail.
- Four tabs: Overview, Checks, Session, Diagnostics.
- Dialogs: request root, end session, turn off diagnostic-only mode, clear log. Dialog display is separate from enforcement. The controller enforces confirmation again.
- Events from the ViewModel: snackbar message, share report, copy report. The share sheet is opened only from a user tap on Share report.

## Safe error handling

- Device scan failures become one fixed message. The raw exception is not logged.
- Verification failures become fixed reason strings.
- Backend errors use a code and a cleaned message. Raw provider output is not trusted.
- Logs never include stack traces, filesystem paths or device serial numbers.
- The report excludes the raw boot ID and contains only data shown in the app.

## Screenshot tests

`app/src/test/.../AppScreenshotTest.kt` renders the real `ZineTempRootApp` with Paparazzi. It uses a fixed SM-A528B fixture and the real compatibility engine. The seven PNG files live in `app/src/test/snapshots/images/` and are copied to `docs/screenshots/`. See [SCREENSHOTS.md](SCREENSHOTS.md).

## Build choices

- Kotlin 2.0.21, Jetpack Compose with the Compose compiler plugin, Material 3.
- AGP 8.5.2, Gradle 8.7, JDK 17, compile and target SDK 35, minimum SDK 29.
- Paparazzi 1.3.5 for JVM-rendered screenshots.
- Manual dependency injection in `AppContainer`. No service locator library and no annotation processor.
- Single activity, Compose state navigation. A navigation library is not needed for four tabs.
- No Hilt, Room, Retrofit or network stack. They are not needed for this milestone.

## Manifest and data boundaries

- No `INTERNET`, storage, package-visibility, accessibility or root permission.
- `allowBackup=false`; backup and device-transfer rules exclude all data domains.
- The app has one exported component: the launcher activity. There is no exported service, receiver or provider.
- Cleartext traffic is disabled even though the app has no network permission.
