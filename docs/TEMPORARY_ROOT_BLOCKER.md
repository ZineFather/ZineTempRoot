# Temporary root status and blockers

Check date: **2026-12-31**
Target: Samsung Galaxy A52s 5G, `SM-A528B`, `a52sxq`, build `A528BXXSBGYI3`, kernel `5.4.254-qgki-28575149-abA528BXXSBGYI3`.

## Current status

**ZineTempRoot 0.2.0 ships an optional Shizuku-backed payload runner.** It can attempt root only when the user installs Shizuku, grants permission, supplies a reviewed payload and its SHA-256, and passes the independent app-process verification. No payload is bundled. No root result was demonstrated on the target device. This remains experimental.

The project does not include a kernel exploit, a native payload, a KernelSU module or a fake backend. A built-in backend is added only when all of these are true:

1. a public, reviewed exploit exists for this exact kernel build;
2. the payload builds from source and runs on the target;
3. root is verified by an independent privileged operation on the target device;
4. the run is reproducible by someone other than the maintainer.

None of these conditions is met today.

## Device facts

| Field | Value | Source |
| --- | --- | --- |
| Android | 14 (not 15) | Samsung firmware page for `A528BXXSBGYI3`; device screenshot |
| One UI | 6.1 (not 7) | Samsung firmware page; device screenshot |
| Security patch | 2025-09-01 | Samsung firmware page; device screenshot |
| Kernel | 5.4.254-qgki-28575149-abA528BXXSBGYI3 | Device compatibility check (PASS) |
| Product | Depends on CSC. EEA target: `a52sxqeea`. User device: `a52sxqxx` | Device screenshot |

The same build number is used for many CSC regions. The EEA product `a52sxqeea` and the multi-region product `a52sxqxx` share model, build and kernel; only the product segment differs. ZineTempRoot accepts `a52sxqxx` as a supported regional variant of the target, but no root run exists for it.

## Public temporary-root loaders checked

| Loader | A52s support | Notes |
| --- | --- | --- |
| Root My Galaxy (`BuSung-dev/Root-My-Galaxy`) | **No** | `targets-v3.json` lists S24, S25, Z Fold7, A56, A36, A53, S23 Ultra, S23, S24 FE and Tab S9 payloads. No `SM-A528B`. |
| DirtyFrag (`mitschud/DirtyFrag`) | **No** | Public issue #156 reports failure on SM-A528B Android 14: `Unsupported kernel 5.4 android 11`. |
| GhostLock-Galaxy (`wxxsfxyzm/GhostLock-Galaxy`) | **No** | Registered kernels are Galaxy Z Fold6 (`SM-F9560`) only. |
| GhostSam (`snothin/GhostSam`) | **No** | Targets Galaxy S22, S26 and Z Fold8. |
| DFRoot (`diabl0w/DFRoot`) | **Not confirmed** | No documented SM-A528B target or hardware report. |
| JingMatrix/pixel-ksu-root | **Research target only** | Commit `65762e7` adds target `a52sxq-A528BXXSBGYI3` for GhostLock. Maintainer-reported hardware result on one device. No independent reproduction. No APK. No prebuilt payload. |
| GhostLock SM-G990B (`k-o-n-t-o-r/ghostlock-sm-g990b`) | **No** | Galaxy S21 FE 5G only (`G990BXXSLIZH2`, kernel `5.4.289-qgki`). Maintainer claims two clean-boot runs. Porting reference for 5.4, not an A52s payload. |
| LSPrivilege / GhostLock App profiles | **No** | `SUPPORTED_DEVICES.md` starts at kernel `5.10.236`; no 5.4 profile and no `SM-A528B`. |
| iDroid (`tiann/iDroid`) | **Not a root tool** | Runs iOS inside an app sandbox. The maintainer says the A52s 5.4 kernel passes its device check, but it grants no root. |

### The A52s research target

`JingMatrix/pixel-ksu-root` is a host-side research harness:

- it runs from a computer over `adb shell` (UID 2000), not from an ordinary app process;
- the operator must build the payloads with the Android NDK and the target's own toolchain;
- it late-loads a KernelSU module that is built outside the tree for the 5.4 QGKI kernel;
- target identity is bound to the EEA fingerprint `samsung/a52sxqeea/a52sxq:14/...`, not `a52sxqxx`;
- the README states that hardware experience is confined to a single device and that the hardware result is maintainer-reported.

So it is not a downloadable APK, it is not a normal-app backend, and it is not verified on this user's product.

### Is the EEA product restriction a technical gate?

**No, not in the research harness.** Source inspection shows:

- `BUILD_FINGERPRINT` is a compile-time macro in `target.h`. No exploit source reads it at runtime.
- The runner (`runner/lib/select.sh`) picks the payload by codename and kernel prefix, not by fingerprint or product. `a52sxq` plus kernel `5.4.254-qgki...` resolves to the A52s row even when the product is `a52sxqxx`.
- `vehicle_monitor.c` compares the staged payload's kernel string with `TARGET_KERNEL_ID` and only logs a mismatch. It does not refuse to run.
- The real gate is the kernel release `5.4.254-qgki-28575149-abA528BXXSBGYI3`.

This does not prove `a52sxqxx` is safe. No hardware run exists for any product other than the reported EEA device, and CSC products can differ in vendor files and SELinux policy. It is a testable gap, not a proven block. See [RESEARCH_LOG.md](RESEARCH_LOG.md).

## Kernel and platform blockers

These constraints come from the public A52s target header and stage manifest in `pixel-ksu-root`:

| Protection or limit | Effect |
| --- | --- |
| Samsung KDP (`CONFIG_KDP_CRED=y`) | Credential slab pages are read-only. A direct `struct cred` overwrite panics the phone. |
| DEFEX | Root `execve` of binaries under `/data` is blocked. The external chain bind-mounts a helper over a whitelisted system path and needs deferred-exec handling for KernelSU manager calls. |
| kprobes | Registering a kprobe can panic immediately. The target marks kprobe-based reads unsafe. |
| No `/proc/kcore` or `/dev/mem` | Kernel memory reads need another route. |
| Samsung CFI | Control-flow integrity is enforcing. The payload needs target-specific offsets and function table handling. |
| SELinux | Enforcing. Root starts in the kernel domain. |
| Collateral side effects | The live ashmem misc window can panic when a WebView renderer races it. The external stage disables two apps before the first reboot. |
| App sandbox | A normal app (UID 10xxx, `untrusted_app`) has less kernel attack surface than `adb shell`. A backend that assumes shell access does not work from the app process without a shell transport such as Shizuku or ADB. |

The A52s GhostLock route is a race-based exploit. A lost race can panic or reboot the phone. Root lives in RAM only and ends at the next full reboot.

## Exact blockers for an in-app backend

1. **No verified payload exists for this build and product.** The only A52s-specific work is a maintainer-reported research target for EEA firmware, with no independent reproduction and no prebuilt binary.
2. **No shell transport.** The public harness needs `adb shell` or Shizuku. ZineTempRoot 0.1.0 requests no permissions, has no Shizuku dependency and cannot start the chain from its own sandbox.
3. **No prebuilt KernelSU module.** A module must be compiled for `5.4.254-qgki-28575149-abA528BXXSBGYI3`, matched with its `ksud` and manager UAPI version.
4. **No hardware to test.** This project was built in a cloud workspace with no SM-A528B and no KVM. Root cannot be demonstrated or verified here.
5. **Product mismatch.** The user device is `a52sxqxx`; the research target is `a52sxqeea`. Support for one product cannot be assumed for the other.
6. **Security review.** Bundling exploit code changes the app from a diagnostic tool into a privilege-escalation tool. It needs source review, binary hashes, reproducible builds and a documented risk statement before it is wired in.

## What a real backend would require

1. Build and test `pixel-ksu-root` target `a52sxq-A528BXXSBGYI3` on a physical SM-A528B with the exact build and kernel.
2. Publish the build steps, payload hashes and a run log that proves `uid=0` with a real privileged operation, for example reading a root-only file the app process cannot read.
3. Add a shell transport (Shizuku or ADB) or a documented verifier process. The app process cannot verify root it never received.
4. Wire a reviewed `RootProvider` implementation that runs only after explicit confirmation and diagnostic-only mode is off.
5. Re-run the full compatibility gate, tests and a physical-device test before claiming support.

Until then, ZineTempRoot stays diagnostic only. **A diagnostic PASS is not root.**

## Permanent alternative

KernelSU through an unlocked bootloader (TWRP plus an A52s kernel for One UI 6 / Android 14) gives permanent root. It needs a data wipe, trips the Knox warranty bit permanently, and is outside this project's locked-bootloader goal.

## References

- Samsung firmware page for `A528BXXSBGYI3`: https://doc.samsungmobile.com/SM-A528B/020470210910/eng.html
- Root My Galaxy payload list: https://github.com/BuSung-dev/Root-My-Galaxy-Payloads/blob/main/support/targets-v3.json
- A52s research target commit: https://github.com/JingMatrix/pixel-ksu-root/commit/65762e75248d99c07eaf4e518e2b928e279411bd
- pixel-ksu-root README: https://github.com/JingMatrix/pixel-ksu-root
- DirtyFrag issue #156: https://github.com/mitschud/DirtyFrag/issues/156
- GhostLock-Galaxy: https://github.com/wxxsfxyzm/GhostLock-Galaxy
- GhostSam: https://github.com/snothin/GhostSam
- Awesome Temporary Root Samsung table: https://github.com/fynks/awesome-temporary-root/blob/main/docs/devices/samsung.md
