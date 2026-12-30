# Device compatibility report

Research and document check date: **2026-12-30**
Target: **Samsung Galaxy A52s 5G, SM-A528B, codename `a52sxq`**

## 1. Target identity

ZineTempRoot accepts one research target. Every field below is mandatory.

| Check | Required value |
| --- | --- |
| Manufacturer | `samsung` |
| Brand | `samsung` |
| Model | `SM-A528B` |
| Codename | `a52sxq` |
| Product | `a52sxqeea` |
| Android release | `14` |
| One UI version | `6.1` |
| Build number | `A528BXXSBGYI3` |
| Kernel release | `5.4.254-qgki-28575149-abA528BXXSBGYI3` |
| Security patch | `2025-09-01` |
| Full fingerprint | `samsung/a52sxqeea/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys` |
| CSC sales code | A valid 3-character Samsung sales code must be readable |

The public target header gives the product as `a52sxqeea`, the build as `A528BXXSBGYI3`, the kernel ID as `5.4.254-qgki-28575149-abA528BXXSBGYI3`, and the full fingerprint above. It also says the payload is valid for a kernel image, not for a phone, and that callers must compare the kernel ID.

### CSC handling

A device with the right model name and the wrong CSC must not pass. ZineTempRoot does the following:

1. It reads `ro.csc.sales_code` with `getprop` (read-only, no shell).
2. It requires a non-empty 3-character alphanumeric code. Missing or malformed values fail the check.
3. The full fingerprint check binds the device to the **EEA product `a52sxqeea`**.
4. The public target does not publish a verified list of accepted sales codes. This milestone therefore does not invent one. `TargetSpec.acceptedCscSalesCodes` is `null`; if a verified list is added later, the engine enforces it. Unit tests cover the list-enforced path.

Other region builds (for example a different product segment in the fingerprint) need a separate, verified target entry. They are not compatible by model name.

### Why there is no "probably compatible" state

The verdict is binary: `EXACT_MATCH` or `INCOMPATIBLE`.

- Empty, unavailable or unknown values fail. They are never filled with guesses.
- A newer security patch fails. The target is bound to the complete firmware identity, not "5.4 or newer".
- A different kernel build string fails even if the version prefix is the same.
- A matching model name alone passes at most one check and cannot produce a match.

The app never runs a backend even on an exact match in this milestone. An exact match is a necessary condition for future work, not permission to run code.

## 2. Feasibility summary

| Route | Bootloader | Confirmed for this exact build? | Status in ZineTempRoot 0.1.0 |
| --- | --- | --- | --- |
| GhostLock (CVE-2026-43499) research port, UMH/workqueue path | Stays locked | **Maintainer-reported hardware result only.** No independent reproduction found. | Documented. No code bundled. |
| DirtyFrag (CVE-2026-43284) public app | Stays locked | **No.** Public app fails on SM-A528B Android 14 with `Unsupported kernel 5.4 android 11`. | Not used. |
| RootMyA52S | Stays locked | **No.** Targets Android 13 build `A528BXXU1DVK5`, kernel `5.4.147`, CVE-2023-33107. | Not used. |
| Magisk | Must be unlocked | No, and unlock is outside the goal. | Not used. |
| KernelSU | Must be unlocked | No official support for this 5.4 QGKI kernel; external target needs a custom module. | Not used. |
| APatch | Must be unlocked | No; Samsung security-protected devices are not a supported route. | Not used. |
| KnoxPatch | Needs root + LSPosed | Only a post-root helper; cannot reset the fuse. | Not used. |
| Permanent root with locked bootloader | Locked | **Not possible with current public tools found in this research.** | Not offered. |

## 3. GhostLock research status

### What is verified

- **CVE-2026-43499 ("GhostLock")** is a use-after-free in the Linux kernel futex/rtmutex code. Kernel 5.4 is in scope. Public CVE records and the Android security bulletin were the references used for the CVE and fix dates.
- The vulnerability fix was authored on **2026-04-08** and announced on **2026-05-21**. The Android bulletin lists the fix at **2026-11-05**.
- This firmware was built on **2025-09-11** with security patch **2025-09-01**. It predates the fix. The external project's source check on **2026-09-20** lists this exact kernel as `vulnerable`.

### What the external project reports

The public repository [`JingMatrix/pixel-ksu-root`](https://github.com/JingMatrix/pixel-ksu-root) contains:

- Target directory `cves/targets/a52sxq-A528BXXSBGYI3/`.
- Stage `entry.ghostlock@qgki-5.4`, with `composed = true`.
- A stage status line that says it "roots on hardware end-to-end".
- A target header comment that says the UMH/workqueue method reaches root on this device end to end (`uid=0`, context `u:r:kernel:s0`), while the direct credential patch panics.

This is a **maintainer-reported hardware result**. It is the strongest public evidence found for a temporary locked-bootloader path on this firmware. It is not independent proof.

### What is not verified

- No independent third-party reproduction of the A52s GhostLock root was found.
- The repository README also limits hardware experience to a single device. That conflicts with reading the stage line as a general release claim. Treat it as maintainer-reported.
- No prebuilt APK, flashable package or public prebuilt KernelSU module for this target was found.
- A working build needs the Android NDK, ADB and the project's custom KernelSU module for the 5.4 QGKI kernel. ZineTempRoot does not include any of these.
- The app was not run on a physical SM-A528B in this environment. The screenshot states are fixtures. The compatibility engine and session controller are covered by JVM unit tests.

### Device-specific obstacles

The target header and stage manifest record these limits. They explain why a generic exploit does not work here.

| Protection or limit | Effect on this build |
| --- | --- |
| Samsung KDP | `CONFIG_KDP_CRED=y` marks credential slab pages read-only. A direct `struct cred` patch panics at `lib_patch_cred_identity()`. |
| DEFEX | Root `execve` of `/data` binaries is blocked. The external stage bind-mounts its helper over a whitelisted system path, `/system/bin/procrank`, and needs deferred-exec handling for KernelSU manager calls. |
| kprobes | Registering any kprobe on this build can panic immediately. The research target marks kprobe-based kernel reads unsafe. |
| No `/proc/kcore` or `/dev/mem` | Memory reads must use another route. |
| Samsung CFI | Control-flow integrity is enforcing. The payload needs target-specific offsets and function table handling. |
| SELinux | Enforcing. Root starts in the kernel domain; the manager must hand off access correctly. |
| Collateral side effects | The live ashmem misc window can panic when a WebView renderer races it. The stage disables two apps before the first reboot and restores them after. |

### What a real session would look like

This describes the external research path. ZineTempRoot 0.1.0 does not execute it.

1. The exact fingerprint and kernel are confirmed.
2. A backend uses the GhostLock bug and the target-specific chain.
3. Root is temporary. A **full reboot clears it**.
4. No boot, recovery or `vbmeta` partition is changed. The bootloader stays locked.
5. The session can crash or reboot the phone. The app records the boot ID so it can mark an old session expired.
6. Root may leave helper files in `/data`. This milestone does not use that path.

## 4. Why the other routes do not meet the goal

- **Magisk** patches the boot image. It needs an unlocked bootloader. Unlocking wipes user data and trips the Knox warranty fuse permanently.
- **KernelSU** official support starts at GKI 5.10. This kernel is 5.4 QGKI. The external target roots with a custom KernelSU module and still needs an unlocked bootloader in its normal flow.
- **APatch** needs an unlocked bootloader and describes Samsung devices with security protections as planned, not supported.
- **KnoxPatch** is a post-root helper that needs root and LSPosed. It helps hide Knox-related app checks. It cannot reset the hardware fuse, restore Knox attestation, or bring back Samsung Wallet or Pass.
- **DirtyFrag** (CVE-2026-43284) is in the theoretical kernel range, but the public app reports `Unsupported kernel 5.4 android 11` on SM-A528B Android 14 (issue #156). The maintainer closed it as a duplicate support request. It is not a confirmed route.
- **RootMyA52S** targets an Android 13 build (`A528BXXU1DVK5`, kernel `5.4.147`) and CVE-2023-33107. It does not match Android 14 build `A528BXXSBGYI3` or kernel `5.4.254`.

## 5. Practical answer

- **Temporary root with a locked bootloader:** technically feasible on this exact firmware only through the experimental external GhostLock port, as reported by its maintainer. It is not bundled, not independently reproduced, and not ready for general use. A reboot ends it.
- **Permanent root with a locked bootloader:** not possible with the current public tools reviewed here.
- **Permanent root through the normal route:** unlock the bootloader, accept the data wipe and the permanent Knox trip, then use a tool that supports the device. ZineTempRoot does not provide that route.

## 6. References

Checked on 2026-12-30. External pages can change.

- Target header: `https://github.com/JingMatrix/pixel-ksu-root/blob/main/cves/targets/a52sxq-A528BXXSBGYI3/target.h`
- Stage manifest: `https://github.com/JingMatrix/pixel-ksu-root/blob/main/runner/stages/entry.ghostlock%40qgki-5.4/stage.toml`
- Vulnerability status data: `https://github.com/JingMatrix/pixel-ksu-root/blob/main/data/vulns.json`
- Research repository: `https://github.com/JingMatrix/pixel-ksu-root`
- CVE record: `https://nvd.nist.gov/vuln/detail/CVE-2026-43499`
- Android security bulletin, November 2026: `https://source.android.com/docs/security/bulletin/2026/2026-11-01`
- DirtyFrag issue on SM-A528B: `https://github.com/mitschud/DirtyFrag/issues/156`
- Magisk installation requirements: `https://topjohnwu.github.io/Magisk/install.html`
- KernelSU FAQ: `https://kernelsu.org/guide/faq.html`
- APatch project and requirements: `https://github.com/bmax121/APatch`
- KnoxPatch project and limits: `https://github.com/salvogiangri/KnoxPatch`
- Samsung Knox documentation (RKP, KDP, DEFEX, warranty bit): `https://docs.samsungknox.com/`
- Samsung firmware build note for `A528BXXSBGYI3` (build date and security patch): Samsung firmware update documentation and the device's build properties.
