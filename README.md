# ZineTempRoot

**Temporary root manager and research dashboard for the Samsung Galaxy A52s 5G (SM-A528B / `a52sxq`).**

[![Android CI](https://github.com/ZineFather/ZineTempRoot/actions/workflows/android.yml/badge.svg)](https://github.com/ZineFather/ZineTempRoot/actions/workflows/android.yml)
[![License: AGPL-3.0](https://img.shields.io/badge/license-AGPL--3.0-B8F26B.svg)](LICENSE)
![Android 14](https://img.shields.io/badge/Android-14-62D8C4.svg)
![Milestone 1](https://img.shields.io/badge/milestone-1%20%C2%B7%20no%20backend-FFB866.svg)

> **Milestone 1 does not root a phone.** No exploit code, native library, kernel module or root backend is bundled. The app verifies the firmware, reports the status of external GhostLock research, runs safe diagnostics and provides gated session interfaces for a future, separately reviewed backend.

ZineTempRoot is built for one exact firmware and a locked bootloader. It never unlocks the bootloader, never installs Magisk, never modifies `boot`, `recovery`, `vbmeta` or persistent partitions, and never requests Android permissions.

---

## Screenshots

All screenshots are rendered from the real Compose UI with Paparazzi, using a fixed SM-A528B fixture. They are not photos of a physical phone. See [docs/SCREENSHOTS.md](docs/SCREENSHOTS.md).

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-dashboard.png" width="270" alt="Device overview screen"><br><sub>Device overview</sub></td>
    <td align="center"><img src="docs/screenshots/02-compatibility.png" width="270" alt="Compatibility screen"><br><sub>Compatibility checks</sub></td>
    <td align="center"><img src="docs/screenshots/03-compatibility-research.png" width="270" alt="GhostLock research status"><br><sub>Research status</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/04-session.png" width="270" alt="Root session screen"><br><sub>Root session</sub></td>
    <td align="center"><img src="docs/screenshots/05-session-reboot.png" width="270" alt="Reboot boundary and verification"><br><sub>Reboot boundary</sub></td>
    <td align="center"><img src="docs/screenshots/06-diagnostics.png" width="270" alt="Diagnostics screen"><br><sub>Diagnostics</sub></td>
  </tr>
</table>

<img src="docs/screenshots/07-logs.png" width="270" alt="Session log view">

---

## What this milestone includes

- **Device dashboard.** Model, codename, product, Android, One UI, build, kernel, security patch, CSC, platform, bootloader lock property and verified boot property.
- **Firmware-exact compatibility engine.** Twelve mandatory checks. A matching model name is not enough.
- **GhostLock research status.** Separates the external maintainer claim from independent proof, and states what the project found and did not find.
- **Root session controls.** Explicit confirmation dialogs, a controller-level confirmation gate, a diagnostic-only mode, backend availability state and end-session flow.
- **Independent root verification.** Reads `/proc/self/status` and `/proc/self/attr/current`. A backend success message is never accepted as proof.
- **Reboot expiry.** Stores the kernel boot ID with a session and marks an open session expired when the boot ID changes or cannot be read.
- **Safe diagnostics and logs.** Filterable local session log, bounded to 250 entries, plus a shareable text report with no serial number, IMEI, accounts, location, installed-app list or usage data.
- **Modern dark Compose UI.** Material 3, Space Grotesk and JetBrains Mono, responsive phone and tablet layouts.
- **No dangerous Android permissions.** No `INTERNET`, no storage, no package visibility, no root request. The merged APK contains only the internal AndroidX signature-level `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; it grants no data access.
- **Automated APK workflow.** GitHub Actions runs core tests, verifies rendered screenshots and uploads `app-debug.apk`.

## What this milestone does not include

- No exploit payload, exploit native library, kernel module, `su` binary or custom KernelSU module. The APK contains only the standard AndroidX `libandroidx.graphics.path.so` helper.
- No root backend. The only wired implementation is `UnavailableRootProvider`.
- No bootloader unlock, flashing, custom recovery, `vbmeta` patch or persistent system change.
- No Magisk, KernelSU, APatch or KnoxPatch integration.
- No recovery of Samsung Wallet, Pass or Knox attestation.
- No claim that this app can root a phone today.

---

## Target

| Field | Required value |
| --- | --- |
| Device | Samsung Galaxy A52s 5G |
| Model | `SM-A528B` |
| Codename | `a52sxq` |
| Product | `a52sxqeea` |
| Chipset | Snapdragon 778G |
| Android | 14 (API 34) |
| One UI | 6.1 |
| Build | `A528BXXSBGYI3` |
| Kernel release | `5.4.254-qgki-28575149-abA528BXXSBGYI3` |
| Security patch | `2025-09-01` |
| Full fingerprint | `samsung/a52sxqeea/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys` |
| Region | EEA product `a52sxqeea`; CSC sales code must be present |

The compatibility report has 12 checks: manufacturer, brand, model, codename, product, full fingerprint, Android release, One UI version, build number, kernel release, security patch and CSC sales code. One failed check makes the device incompatible.

The CSC sales code must be a 3-character Samsung code. This build does not hardcode a sales-code list because the public research target does not publish one. The complete fingerprint binds the EEA product segment, and the target entry has an optional `acceptedCscSalesCodes` field for a future verified list. See [docs/DEVICE_COMPATIBILITY.md](docs/DEVICE_COMPATIBILITY.md).

---

## Research status in one minute

- The external repository [`JingMatrix/pixel-ksu-root`](https://github.com/JingMatrix/pixel-ksu-root) contains a target for this exact fingerprint and kernel: `a52sxq-A528BXXSBGYI3`.
- Its target header and stage manifest say the GhostLock path reaches root on this device with the UMH/workqueue method. That is a **maintainer-reported hardware result**. No independent third-party reproduction was found, and the repository also limits hardware use to one device.
- **GhostLock** is CVE-2026-43499, a futex/rtmutex use-after-free that affects kernel 5.4. This firmware predates the fix.
- No prebuilt APK, public module or release for this target is included. A custom KernelSU module for the 5.4 QGKI kernel is part of the external research path.
- Temporary root would be session-only. A full reboot ends it. A failed race or collateral side effect can crash or reboot the phone. The bootloader stays locked.
- **Permanent root with a locked bootloader is not possible with current public tools.** Magisk, KernelSU and APatch require an unlocked bootloader. Unlocking wipes data and trips the Knox warranty bit permanently.

Full report and references: [docs/DEVICE_COMPATIBILITY.md](docs/DEVICE_COMPATIBILITY.md).

---

## Security model

| Rule | How ZineTempRoot enforces it |
| --- | --- |
| No unverified exploit | No exploit code or backend is bundled. The UI has no loader. |
| Exact target only | All 12 firmware checks must pass. Empty or unknown values fail. |
| Full fingerprint and CSC | Exact fingerprint compare, plus a required 3-character CSC sales code. |
| No silent privileged action | The request button is disabled with no backend. The controller rejects missing confirmation even if a caller bypasses the UI. |
| Diagnostic-only mode | On by default. It blocks root requests in software. Turning it off needs a confirmation dialog. |
| Never fake success | A session becomes `ACTIVE_VERIFIED` only after `ProcfsRootVerifier` passes. A backend success claim that fails verification becomes `FAILED`. |
| Reboot expiry | A session is saved with the kernel boot ID. A changed or unreadable boot ID marks it `EXPIRED` on the next launch. |
| No persistent changes | No partition write path exists. No boot, recovery, `vbmeta` or system modification code exists. |
| Safe reporting | The report is plain text built from data shown in the app. It contains no serial number, IMEI, accounts, location, installed-app list or usage data. |
| No network access | The app has no network client and requests no user-granted permission. The only merged permission is AndroidX's internal signature-level `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` for local broadcasts. |

Details: [SECURITY.md](SECURITY.md) and [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## Build and run

### Requirements

- JDK 17
- Android SDK Platform 35 and Build-tools 35.0.0
- `ANDROID_HOME` or `ANDROID_SDK_ROOT` set to the SDK path

### Commands

```bash
# Core logic tests (pure JVM and Android library)
./gradlew :core:device:test :core:compatibility:test :core:session:test :core:diagnostics:test

# Verify rendered screenshots against the committed PNG files
./gradlew verifyPaparazziDebug

# Build the debug APK
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

To regenerate screenshots after an intentional UI change:

```bash
./gradlew recordPaparazziDebug
```

Then copy the new PNG files from `app/src/test/snapshots/images/` to `docs/screenshots/` using the names in [docs/SCREENSHOTS.md](docs/SCREENSHOTS.md).

### GitHub Actions

The workflow at [.github/workflows/android.yml](.github/workflows/android.yml) runs on pushes, pull requests and manual starts. It runs the core tests, verifies screenshots, builds the debug APK and uploads it as the `zinetemproot-debug-apk` artifact.

Tag pushes named `v*` run the same build. The workflow does not publish a signed release APK and does not upload to Google Play.

### Install on a phone

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is debug-signed. It is for testing and review, not for production distribution.

---

## Project layout

```text
app/                    Compose UI, ViewModel, navigation, confirmation dialogs, screenshot tests
core/model/             Firmware target, device snapshot, compatibility, research, session and log models
core/device/            Read-only Android device and property readers
core/compatibility/     Firmware-exact compatibility engine
core/session/           Root provider contract, procfs verifier, boot ID, persistence, logs, session controller
core/diagnostics/       Privacy-bounded diagnostic report builder
core/designsystem/      Theme, fonts, colors and shared Compose components
docs/                   Compatibility report, architecture, screenshot notes, backend integration rules
licenses/               OFL texts for the bundled fonts
```

Design notes: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Future backend contract: [docs/RESEARCH_INTEGRATION.md](docs/RESEARCH_INTEGRATION.md).

---

## License

ZineTempRoot is licensed under the **GNU Affero General Public License v3.0**. See [LICENSE](LICENSE).

Bundled fonts are under the SIL Open Font License 1.1:

- Space Grotesk: [licenses/OFL-SpaceGrotesk.txt](licenses/OFL-SpaceGrotesk.txt)
- JetBrains Mono: [licenses/OFL-JetBrainsMono.txt](licenses/OFL-JetBrainsMono.txt)

The external research repository is not part of this project and keeps its own license.
