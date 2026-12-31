# GhostLock candidate audit (a52sxq-A528BXXSBGYI3)

Audit date: 2026-12-31.

Source audited: https://github.com/JingMatrix/pixel-ksu-root at commit
`65762e7` ("GhostLock support for Samsung A52s").

This audit is a source review only. Nothing in ZineTempRoot builds, ships or
runs this candidate. The app reports it as a compatible but unverified
candidate.

## 1. What the candidate is

GhostLock is CVE-2026-43499, a use-after-free in the futex priority-inheritance
code (`remove_waiter()` / `rt_mutex_adjust_prio_chain()`). A kernel-stack
`rt_mutex_waiter` is left dangling, and `pselect(2)` re-occupies that stack
slot with attacker-controlled words. The forged waiter drives a red-black tree
unlink that installs a forged `file_operations` table for the ashmem misc
device. That yields kernel read/write, then root credentials and a `su` daemon
that hands `CAP_SU` to an installed KernelSU manager.

The target is one kernel image, not one phone model:
`5.4.254-qgki-28575149-abA528BXXSBGYI3`.
The payload file is `cve-2026-43499-ghostlock-qgki-5.4-A528BXXSBGYI3.so`.

## 2. Actual dependencies (source audit)

### Target facts (from `cves/targets/a52sxq-A528BXXSBGYI3/target.h`)

- Fingerprint: `samsung/a52sxqeea/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys`
- Kernel: `5.4.254-qgki-28575149-abA528BXXSBGYI3`
- KMI: `qgki-5.4`
- KASLR: tracefs slide leak (`cves/lib/kaslr/slide_tracefs.c`)
- Root method: `ROOT_METHOD_UMH_WORKQUEUE` (`ROOT_UMH_SCRATCH_OFF=0x6000`).
  `ROOT_METHOD_CRED_PATCH` panics this device.
- `TARGET_KPROBE_READ_UNSAFE = 1`: a kprobe on this build panics the device.
  The vehicle monitor must use its /proc-only path.
- Kernel config (from the image's embedded IKCONFIG): `CONFIG_UH=y`,
  `CONFIG_RKP=y`, `CONFIG_KDP=y`, `CONFIG_KDP_CRED=y`, `CONFIG_KDP_NS=y`.
- Offset header: `cves/targets/kernel/a52sxq-A528BXXSBGYI3.h` (committed, derived
  from the kernel Image and a live kallsyms capture; no BTF).
- Vulnerability status in `data/vulns.json`: `vulnerable`, checked 2026-09-20,
  method "source" (not a hardware check).

### Build and run dependencies

- Android NDK to build the payload shared object and the static helper.
- `pixel-ksu-root` host runner. It drives everything through `adb shell`.
- `entry.ghostlock@qgki-5.4` stage: preload `.so`, constructor entry.
- `handoff.suhelper` stage: one static-pie helper `cve-2026-43499-root`, built
  from `su_daemon.c`, `su_client.c` and `cves/lib/root/kernelsu.c`.
- `entry.ghostlock@qgki-5.4/stage.toml` declares:
  - `destructive = ["slide_logger_parent_slot", "ashmem_miscs[0].fops"]`,
    `restores = ["repair_logger_slot", "restore_fops_ptr_and_owner"]`.
  - `panic_risk = { pre_slide = "high", post_slide = "low" }`.
  - `disable_apps = ["com.microsoft.skydrive", "de.axelspringer.yana.zeropage"]`
    before the first reboot, because WebView renderers can race the ashmem
    misc-open window and panic the device.
  - `defex_shadow_path = "/system/bin/procrank"`: Samsung DEFEX denies execve
    of `/data` binaries after root, so `ksud` is staged over this system path.
- KernelSU custom module `tools/kernelsu/qgki-5.4/kernelsu.ko` (about 6.4 MiB).
  It is built out of tree from a KernelSU checkout and the matching qgki-5.4
  configured kernel build tree (`KSU_DIR`, `KDIR`, `CLANG_BIN`). No manager
  ships a prebuilt module for this kernel.
- A KernelSU manager app already installed on the device. The root helper
  authenticates callers by peer UID and hands them a root shell, file
  descriptors, or a module late-load.

### Known limits stated by the source

- Temporary only: a reboot ends root.
- A lost race can panic or reboot the phone, including late faults from
  ashmem files opened while the forged operations table was live.
- No `/proc/kcore`, no `/dev/mem`; kprobes panic.
- SELinux enforcing is cleared in the root path.
- Hardware evidence: the repository README says hardware experience is confined
  to a single (Pixel) device. The only statement for a52s is the stage
  `status` line ("roots on hardware end-to-end") and the target header comment
  authored by the maintainer.

## 3. Expected target properties vs SM-A528B

| Property | Candidate target | What the app reads on the phone |
|---|---|---|
| Manufacturer / brand | samsung / samsung | `Build.MANUFACTURER`, `Build.BRAND` |
| Model / codename | SM-A528B / a52sxq | `Build.MODEL`, `Build.DEVICE` |
| Android / One UI | 14 / 6.1 | `Build.VERSION.RELEASE`, `ro.build.version.oneui` |
| Build | A528BXXSBGYI3 | `Build.DISPLAY` (compared by firmware build code) |
| Kernel | 5.4.254-qgki-28575149-abA528BXXSBGYI3 | kernel release parsed from `/proc/version` |
| Security patch | 2025-09-01 | `Build.VERSION.SECURITY_PATCH` |
| Product | a52sxqeea (EEA) | `Build.PRODUCT` |
| Fingerprint | `samsung/a52sxqeea/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys` | `Build.FINGERPRINT` |
| CSC | any 3-character sales code | `ro.csc.sales_code` |

## 4. EEA versus XX product difference

- The candidate target fingerprint is the EEA product `a52sxqeea`.
- `A528BXXSBGYI3` is an OXM multi-region build. The same build and kernel can
  report product `a52sxqxx` with a regional CSC such as XSG (UAE) or EGY
  (Egypt).
- The candidate gates on the kernel release, not on the product or CSC:
  `runner/lib/select.sh` resolves by codename, build and kernel release. The
  payload offsets are for the kernel image. `BUILD_FINGERPRINT` in target.h is
  compiled in but is not a runtime gate in the runner's target resolution.
- ZineTempRoot therefore treats `a52sxqxx` with the same fingerprint build,
  kernel and a valid CSC as a supported regional variant
  (`RegionalVariantState.SUPPORTED_VARIANT`), not as a different firmware.
- The candidate source has no recorded hardware run on the XX product. The
  variant is accepted for compatibility only. It stays `UNVERIFIED`.
- Any other product segment (for example `a52sxqz3`) is `POTENTIAL_MATCH` only
  and fails the regional-product prerequisite.

## 5. Author-reported versus independently reproducible

| Claim | Class |
|---|---|
| a52s target offsets, payload and stage manifest exist and compose | Source fact (reproducible by reading the repository) |
| Kernel `5.4.254-qgki-28575149-abA528BXXSBGYI3` is vulnerable | Source review in `data/vulns.json`; no independent run |
| "roots on hardware end-to-end" (stage status) | Author-reported |
| `ROOT_METHOD_UMH_WORKQUEUE` reaches uid 0 with `u:r:kernel:s0` | Author-reported |
| `ROOT_METHOD_CRED_PATCH` panics | Author-reported |
| Kprobes panic; DEFEX shadow path needed; WebView collateral | Author-reported from the author's hardware runs |
| Independent third-party reproduction on SM-A528B | None found |
| Root verifiable through `ProcfsRootVerifier` | Not yet demonstrated for this candidate |

## 6. Missing components in ZineTempRoot

The audit engine (`GhostLockPrerequisiteAudit`) reports these on the device.
On a matching device the current blocking gaps are:

1. **Exploit payload artifact** - `cve-2026-43499-ghostlock-qgki-5.4-A528BXXSBGYI3.so`
   is not built or packaged.
2. **Root helper** - `cve-2026-43499-root` static-pie binary is not built or
   packaged.
3. **KernelSU module** - `kernelsu.ko` for qgki-5.4 is not built or packaged
   and is specific to this kernel.
4. **KernelSU manager app** - must be installed and detectable; the app cannot
   confirm it from the current snapshot.
5. **Independent hardware verification** - no run proves UID 0 +
   CAP_DAC_OVERRIDE through `ProcfsRootVerifier`.

Non-blocking checks it reports: execution provider (Shizuku), bootloader lock
property, SELinux mode. Shizuku is an execution provider only, not root.

## 7. Hardware verification procedure (authorized test environment only)

Only run this on a device you own, in an authorized test environment, with
backups and a known recovery path. The candidate can panic or reboot the
device.

1. Confirm the device identity: SM-A528B, build `A528BXXSBGYI3`, kernel release
   `5.4.254-qgki-28575149-abA528BXXSBGYI3`, fingerprint product `a52sxqeea` or
   `a52sxqxx` with a valid CSC. Do not continue on any other build or kernel.
2. Keep the bootloader locked. Do not unlock, flash, or change partitions.
3. Install a KernelSU manager app on the device (manager only; no module flash).
4. On a host with the Android NDK, check out the candidate at commit
   `65762e7`. Build the payload and helper:
   `ANDROID_NDK_HOME=/path/to/ndk runner/scripts/build-payloads.sh` (or
   `make -C cves TARGET=a52sxq-A528BXXSBGYI3 RECIPE=ghostlock`). Build the
   qgki-5.4 module with `tools/kernelsu/qgki-5.4` (`KSU_DIR`, `KDIR`,
   `CLANG_BIN` pointing at a KernelSU checkout and the matching configured
   kernel tree).
5. Review every built binary and its hash. Record them.
6. Disable the two apps the stage names before the first run
   (`com.microsoft.skydrive`, `de.axelspringer.yana.zeropage`) to reduce the
   WebView collateral panic risk.
7. Run the runner over `adb` for the exact target. Keep the boot logs
   (`console-ramoops-0.txt`) for any panic.
8. Independently verify root from the app process, not from a log or an exit
   code: `uid=0`, `euid=0`, `CapEff` has CAP_DAC_OVERRIDE (bit 1), and
   `/proc/self/attr/current` is readable. This is exactly what
   `ProcfsRootVerifier` checks.
9. Record the result: device identity, payload/module/helper hashes, command
   used, console logs, ProcfsRootVerifier output, and whether the bootloader
   stayed locked.
10. Only after a reproducible, independently witnessed run may the candidate
    `verified` flag in `TempRootBackend` change to `true` and the artifacts be
    packaged. Until then it stays `verified = false`, `bundled = false`.

## 8. Current status

- Compatible backend candidates: 1 (GhostLock, unverified).
- Verified backends: 0.
- Executed payloads: 0.
- The GET TEMP ROOT button runs detection, provider/permission checks, backend
  discovery and the prerequisite audit, then stops and lists the exact gaps.
