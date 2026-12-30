# Screenshot notes

## How the screenshots were made

The PNG files in this folder are rendered from the real Jetpack Compose UI with [Paparazzi](https://github.com/cashapp/paparazzi) and Android layoutlib on the JVM. They are **not photos of a physical Galaxy A52s** and were not captured from an emulator.

- Test class: `app/src/test/kotlin/com/zinefather/temproot/screenshot/AppScreenshotTest.kt`
- Device profile: `DeviceConfig.PIXEL_5.copy(softButtons = false)`
- Output size: 461 × 1000 px per screenshot
- Theme: the app's own `ZineTempRootTheme`, with Space Grotesk and JetBrains Mono

The test renders the same `ZineTempRootApp` composable that the app uses. It passes a fixed state for the exact SM-A528B target. That state uses:

- the real `CompatibilityEngine` with the target fingerprint, build and kernel;
- a normal app process verification result (`uid=10123`, no `CAP_DAC_OVERRIDE`) from a fixture;
- no session and diagnostic-only mode on;
- the real `UnavailableRootProvider` state: no backend attached;
- four fixture log entries.

The fixture uses CSC `EUX` with country `EU` as a sample valid sales code. The app itself accepts any valid 3-character sales code on the EEA fingerprint; the fixture value is not a hardcoded restriction.

## Files

| File | Tab | Content |
| --- | --- | --- |
| `01-dashboard.png` | Overview | Exact-target hero, firmware snapshot tiles, bottom navigation |
| `02-compatibility.png` | Checks | Verdict, target fingerprint, start of firmware checks |
| `03-compatibility-research.png` | Checks, list item 5 | GhostLock research status, evidence level, stage and source |
| `04-session.png` | Session | No-session status, diagnostic-only switch, controls |
| `05-session-reboot.png` | Session, list item 5 | Reboot boundary and independent verification |
| `06-diagnostics.png` | Diagnostics | Safe root availability check, report card |
| `07-logs.png` | Diagnostics, list item 3 | Log filters, entries, about card |

## Reproduce

```bash
# Render and write PNG files to app/src/test/snapshots/images/
./gradlew recordPaparazziDebug

# Compare a fresh render with the committed baseline files
./gradlew verifyPaparazziDebug
```

Paparazzi names its files with the class, method and snapshot name, for example:

```text
com.zinefather.temproot.screenshot_AppScreenshotTest_dashboard_01-dashboard.png
```

Copy each file to `docs/screenshots/` with the short name from the table. After an intentional UI change, update both the baseline PNG files in `app/src/test/snapshots/images/` and the copies in `docs/screenshots/`.

The test does not render every scroll position. Interactive scrolling, the dialogs, the share sheet and clipboard behavior were not exercised by the screenshot run. They are covered by code review and, where possible, controller unit tests.
