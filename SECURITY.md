# Security policy and security model

## Scope

ZineTempRoot is a research manager for the Samsung Galaxy A52s 5G (`SM-A528B`, `a52sxq`) on build `A528BXXSBGYI3`. Milestone 1 (version `0.1.0`) is **diagnostic only**. It does not ship, load or execute an exploit.

This document describes what the app does, what it refuses to do, and how to report a problem.

## Supported versions

| Version | Supported |
| --- | --- |
| `0.1.x` | Yes, current milestone |
| Older or unreleased builds | No |

## Security guarantees in this milestone

1. **No bundled exploit or root backend.** The app contains no exploit source, native payload, kernel module, `su` binary or external APK loader. `AppContainer` wires `UnavailableRootProvider` as the only `RootProvider`.
2. **No dangerous Android permissions.** The source `AndroidManifest.xml` declares no `<uses-permission>` entries. The merged debug APK contains only AndroidX's internal signature-level `com.zinefather.temproot.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, added by `androidx.core` for local broadcasts. It grants no data access. The app has no `INTERNET`, storage, package-visibility, accessibility, device-admin or root permission. The APK contains only the standard AndroidX `libandroidx.graphics.path.so`, not an exploit library.
3. **No partition writes.** There is no code for bootloader unlock, fastboot, Odin, `dd`, block-device access, `boot`, `recovery`, `vbmeta`, super or userdata modification. SELinux and normal app sandboxing also block such access.
4. **No silent privileged action.** A request needs a confirmation dialog in the UI, and `SessionController.requestSession(confirmed = false)` rejects it before any backend call. The same rule applies to ending a session.
5. **Diagnostic-only mode.** It is on by default and stored with the session record. When it is on, root requests are blocked in the controller. Turning it off needs a confirmation dialog. Turning it off does not attach a backend.
6. **Exact firmware match.** Compatibility needs all 12 checks to pass: manufacturer, brand, model, codename, product, full fingerprint, Android release, One UI version, build number, kernel release, security patch and CSC sales code. Empty values fail. A matching model name does not select a target.
7. **Independent verification.** `ProcfsRootVerifier` reads `/proc/self/status` and `/proc/self/attr/current` directly from the kernel. It reports verified only when all of these are true:
   - the real UID and effective UID of the app process are `0`;
   - `CAP_DAC_OVERRIDE` is effective in the same process;
   - the SELinux context is readable and not empty.
   The backend's success message is never used as proof.
8. **Fail closed on a missing reboot boundary.** The controller stores the kernel boot ID from `/proc/sys/kernel/random/boot_id` when a session starts. If the boot ID cannot be read, a new request fails. On the next launch, a saved open session becomes `EXPIRED` when the boot ID changed or is unreadable. A pending `REQUESTED` session found after an app restart becomes `FAILED` because the result is unknown.
9. **Bounded local data.** Session state and log files live in the app's private `filesDir`. The log has at most 250 entries and 500 characters per message. Backup and device transfer rules exclude all app data. The diagnostic report is plain text and is shared only after a user action.
10. **No telemetry.** The app has no analytics, crash uploader or remote logging.

## What a future backend must satisfy

A future backend is a separate, reviewed component. It must not be merged into the UI or loaded silently. Requirements are listed in [docs/RESEARCH_INTEGRATION.md](docs/RESEARCH_INTEGRATION.md). In short:

- Run only on an exact-match device.
- Run only after explicit user confirmation, with diagnostic-only mode off.
- Never change `boot`, `recovery`, `vbmeta`, super or persistent partitions.
- Keep the bootloader locked.
- Pass independent verification before the UI shows an active session.
- Stay temporary and expire at reboot.
- Fail closed when target identity, boot ID or verification is missing.

## Data handling

| Data | Stored or shown | Notes |
| --- | --- | --- |
| Build identity fields, kernel, fingerprint, CSC | Stored in the device snapshot in memory; included in a report when shared | Needed to verify the target |
| Read-only boot properties | Shown in the dashboard and report | `getprop` reads only; no shell |
| UID, effective UID, `CapEff`, SELinux context | Shown and saved with the last verification | From procfs |
| Kernel boot ID | Saved with the session record | Used only for reboot expiry; not included in the report |
| Session state and logs | Saved in app-private storage | Excluded from backup and device transfer |
| Serial number, IMEI, phone number, accounts, location, installed apps | Not collected | Not read, not stored, not shared |

The diagnostic report contains only data already visible in the app. It does not collect usage analytics.

## Safe error reporting

- The app never shows raw stack traces, raw exception messages, file paths or provider output to the user.
- A failed device scan produces one short message and a log entry with no device identifiers.
- A failed verification produces fixed reasons such as "The app process is not running as uid 0."
- Backend failure codes and messages are cleaned of line breaks and limited in length before they are saved.
- Sharing a report is always an explicit user action. Nothing is sent automatically.

## Known limits

- An Android app cannot prove the bootloader is locked. The dashboard shows read-only boot properties and says "Not reported" when they are absent. It never claims to have changed the lock state.
- The compatibility engine reads `ro.csc.sales_code`. If the property is missing, the check fails. The public research target does not publish a sales-code allowlist, so the app requires a valid 3-character code and binds the EEA product through the full fingerprint.
- The procfs verifier proves that **the app process** has root. It does not prove that an external `su` daemon or KernelSU manager is present. A future backend must arrange verification for whichever process it elevates.
- Screenshot tests render the UI on the JVM with Paparazzi. They do not prove behavior on a physical SM-A528B. Unit tests use fixtures and fakes for the same reason.
- The external GhostLock hardware claim comes from the research project maintainer. This project did not reproduce it.

## Reporting a security problem

Open a private security advisory through the GitHub repository's **Security → Report a vulnerability** page. Do not put exploit details, personal data or another person's device identifiers in a public issue.

Please include:

- the app version and commit;
- the device model, build and kernel, if the issue is device-specific;
- the steps to reproduce;
- the expected and actual result;
- any log lines you are willing to share, after removing personal data.

For problems in the external research code, report them to that repository. ZineTempRoot does not maintain it.

## No warranty

The software is provided "as is", without warranty of any kind. See the AGPL-3.0 license in [LICENSE](LICENSE). Root research can crash, reboot or destabilize a phone. You are responsible for your device and your data.
