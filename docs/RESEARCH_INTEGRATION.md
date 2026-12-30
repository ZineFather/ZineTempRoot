# Research backend integration rules

ZineTempRoot 0.1.0 has no root backend. Its only `RootProvider` implementation is `UnavailableRootProvider`. This file defines the rules for a future integration. It is a design contract, not an invitation to bypass review.

## Required properties of a backend

A backend is a separate, reviewed component that implements `RootProvider`. It must:

1. **Stay outside the UI.** No exploit code, native library or module in `:app`, `:core:designsystem` or any screen.
2. **Be reproducible.** Source, build flags, toolchain, dependencies and binary hashes must be available. Prebuilt binaries without source are not acceptable.
3. **Target exact firmware only.** It must use the same fingerprint, build, kernel and CSC rules as `CompatibilityEngine`. A model name is not enough.
4. **Run only after explicit confirmation.** The confirmation dialog is not sufficient on its own. The controller must receive `confirmed = true` in the same call. Diagnostic-only mode must be off.
5. **Never run silently.** No background trigger, no boot receiver, no automatic retry, no activation on app start.
6. **Keep the bootloader locked.** It must not unlock, flash, or modify `boot`, `recovery`, `vbmeta`, super, userdata or any persistent partition.
7. **Be temporary.** A full reboot must clear root. The backend must not restore root after a reboot.
8. **Prove root independently.** The backend's success result is a claim. The app process, or a documented verifier process with equivalent kernel-exported proof, must pass `RootVerifier`. The proof rule must not be weakened to accept a shell message such as `id` output or a flag written by the backend.
9. **Use the boot ID.** Root requests need a readable kernel boot ID so that reboot expiry can be enforced.
10. **Fail closed.** Missing identity, missing boot ID, missing verification or a partial verification must never produce `ACTIVE_VERIFIED`.
11. **Handle cleanup.** Ending a session must call `endRoot()`. If the backend cannot confirm cleanup, the UI must tell the user to reboot.
12. **Limit data and logs.** No raw provider output, stack traces, serial numbers or account data in the log or report.
13. **Document risk.** Crash, reboot, data loss, Knox state and side effects must be written down before release.

## Verification boundary

`ProcfsRootVerifier` in this milestone verifies the **app process**. It reads:

- `/proc/self/status` for real UID, effective UID and `CapEff`;
- `/proc/self/attr/current` for the SELinux context.

Requirements:

- real UID = 0;
- effective UID = 0;
- `CAP_DAC_OVERRIDE` effective;
- SELinux context readable and not empty.

If a backend grants root to a separate process instead, the project needs a new, reviewed `RootVerifier` for that process. It must still use kernel-exported state and must not trust a user-space helper's success text. Changing the verifier is a security-relevant change and needs tests for both pass and fail cases.

## State rules

- `REQUESTED` after an app restart is not proof of an active session. It becomes `FAILED`.
- `ACTIVE_VERIFIED` is re-checked on every app start in the same boot.
- A changed or unreadable boot ID makes an open saved session `EXPIRED`.
- Diagnostic-only mode on blocks requests in the controller.
- No backend calls happen when confirmation is missing, even if a caller bypasses the UI.

## App changes that need security review

- Any new `RootProvider` wired in `AppContainer`.
- Any change to `ProcfsRootVerifier` or its pass conditions.
- Any new Android permission.
- Any network use.
- Any code that writes a block device or partition.
- Any dynamic code loading (`DexClassLoader`, `System.load`, external APK, module loader).
- Any change that lets a backend start without a confirmation dialog and controller confirmation.
- Any weakening of the compatibility checks or the CSC requirement.

## What not to add

- A hidden test mode that reports verified root.
- A "demo root" state that uses the same visual style as `ACTIVE_VERIFIED`.
- A generic shell runner in the app process.
- Auto-download of a payload.
- A call to `su` from the UI process as a root check.
- Instructions or code that unlock the bootloader.
