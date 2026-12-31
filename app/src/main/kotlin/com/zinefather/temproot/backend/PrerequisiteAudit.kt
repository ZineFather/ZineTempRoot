package com.zinefather.temproot.backend

import com.zinefather.temproot.core.model.CheckState
import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.RegionalVariantState
import com.zinefather.temproot.core.model.ResearchTargetVerdict
import com.zinefather.temproot.core.session.ProviderAvailability

enum class PrerequisiteState {
    SATISFIED,
    MISSING,
    UNKNOWN,
}

data class Prerequisite(
    val id: String,
    val title: String,
    val state: PrerequisiteState,
    val detail: String,
    val blocking: Boolean = true,
)

/**
 * Audits every prerequisite of the documented GhostLock candidate for
 * a52sxq-A528BXXSBGYI3 against the current device snapshot.
 *
 * The list comes from a source audit of JingMatrix/pixel-ksu-root at commit
 * 65762e7. A satisfied prerequisite is only a fact about this device or this
 * build. It is never proof that the exploit works on hardware.
 *
 * This class is pure: it runs no command, touches no file and executes no
 * payload. The one-click workflow uses it to report exactly what is missing.
 */
object GhostLockPrerequisiteAudit {
    const val ID_DEVICE_IDENTITY = "device_identity"
    const val ID_REGIONAL_PRODUCT = "regional_product"
    const val ID_KERNEL_RELEASE = "kernel_release"
    const val ID_PAYLOAD_ARTIFACT = "exploit_payload_artifact"
    const val ID_SU_HELPER = "su_helper_binary"
    const val ID_KERNELSU_MODULE = "kernelsu_module"
    const val ID_KERNELSU_MANAGER = "kernelsu_manager"
    const val ID_INDEPENDENT_VERIFICATION = "independent_verification"
    const val ID_EXECUTION_PROVIDER = "execution_provider"
    const val ID_BOOTLOADER_LOCKED = "bootloader_locked"
    const val ID_SELINUX_MODE = "selinux_enforcing"

    fun evaluate(
        device: DeviceSnapshot?,
        report: CompatibilityReport?,
        backend: TempRootBackend?,
        availability: ProviderAvailability? = null,
    ): List<Prerequisite> {
        if (device == null || report == null) {
            return listOf(
                Prerequisite(
                    id = ID_DEVICE_IDENTITY,
                    title = "Device snapshot",
                    state = PrerequisiteState.MISSING,
                    detail = "No device snapshot is available. Every other prerequisite stays unchecked.",
                ),
            )
        }

        val byId = report.checks.associateBy { it.id }

        return listOf(
            deviceIdentity(report),
            regionalProduct(device, report, byId),
            kernelRelease(device, report, byId),
            payloadArtifact(backend),
            suHelper(),
            kernelsuModule(),
            kernelsuManager(),
            independentVerification(backend),
            executionProvider(availability),
            bootloaderLocked(device),
            selinuxMode(device),
        )
    }

    /** Blocking prerequisites that are not satisfied (MISSING or UNKNOWN). */
    fun blockingMissing(prerequisites: List<Prerequisite>): List<Prerequisite> =
        prerequisites.filter { it.blocking && it.state != PrerequisiteState.SATISFIED }

    /** Plain-text list of the exact missing prerequisites, one per line. */
    fun describeMissing(prerequisites: List<Prerequisite>): String {
        val missing = blockingMissing(prerequisites)
        if (missing.isEmpty()) return "Missing prerequisites: none."
        return buildString {
            appendLine("Missing prerequisites (${missing.size}):")
            missing.forEach { appendLine("- ${it.title}: ${it.detail}") }
        }.trimEnd()
    }

    private fun deviceIdentity(report: CompatibilityReport): Prerequisite {
        val matched = report.identityVerdict == com.zinefather.temproot.core.model.IdentityVerdict.MATCHED &&
            report.targetVerdict != ResearchTargetVerdict.NOT_MATCHED
        val failed = report.failedChecks.filter { it.group == "Device identity" }.joinToString(", ") { it.title }
        return Prerequisite(
            id = ID_DEVICE_IDENTITY,
            title = "Device identity",
            state = if (matched) PrerequisiteState.SATISFIED else PrerequisiteState.MISSING,
            detail = if (matched) {
                "Model, codename, Android, One UI, build, kernel and security patch match ${report.targetId}."
            } else {
                "Identity does not match ${report.targetId}. Failed checks: ${failed.ifBlank { "unknown" }}."
            },
        )
    }

    private fun regionalProduct(
        device: DeviceSnapshot,
        report: CompatibilityReport,
        byId: Map<String, com.zinefather.temproot.core.model.CompatibilityCheck>,
    ): Prerequisite {
        val product = device.product.ifBlank { "unknown" }
        val fingerprint = byId["fingerprint"]
        val fingerprintPassed = fingerprint?.state == CheckState.PASS
        return when (report.regionalVariant) {
            RegionalVariantState.SAME -> Prerequisite(
                id = ID_REGIONAL_PRODUCT,
                title = "Regional product (EEA)",
                state = if (fingerprintPassed) PrerequisiteState.SATISFIED else PrerequisiteState.MISSING,
                detail = "Product $product matches the target EEA product a52sxqeea. " +
                    "The candidate gates on the kernel release, not on the product.",
            )

            RegionalVariantState.SUPPORTED_VARIANT -> Prerequisite(
                id = ID_REGIONAL_PRODUCT,
                title = "Regional product (XX variant)",
                state = if (fingerprintPassed) PrerequisiteState.SATISFIED else PrerequisiteState.MISSING,
                detail = "Product $product (multi-region XX) is accepted as a supported regional variant: " +
                    "same firmware build A528BXXSBGYI3 and same kernel release. The candidate payload is built " +
                    "for this kernel image, not for a CSC. No hardware run on the XX product exists yet.",
            )

            RegionalVariantState.DIFFERENT -> Prerequisite(
                id = ID_REGIONAL_PRODUCT,
                title = "Regional product",
                state = PrerequisiteState.MISSING,
                detail = "Product $product is not the target EEA product and not a known XX variant of " +
                    "A528BXXSBGYI3. A separate verified target entry is needed.",
            )

            RegionalVariantState.UNKNOWN -> Prerequisite(
                id = ID_REGIONAL_PRODUCT,
                title = "Regional product",
                state = PrerequisiteState.MISSING,
                detail = "Regional variant is unknown because identity checks failed. Product $product cannot be accepted.",
            )
        }
    }

    private fun kernelRelease(
        device: DeviceSnapshot,
        report: CompatibilityReport,
        byId: Map<String, com.zinefather.temproot.core.model.CompatibilityCheck>,
    ): Prerequisite {
        val kernelCheck = byId["kernel"]
        val matched = kernelCheck?.state == CheckState.PASS
        val running = device.kernelVersion.ifBlank { "not available" }
        return Prerequisite(
            id = ID_KERNEL_RELEASE,
            title = "Kernel release",
            state = if (matched) PrerequisiteState.SATISFIED else PrerequisiteState.MISSING,
            detail = if (matched) {
                "Kernel $running matches the kernel image this candidate is built for. " +
                    "Offsets are valid for one kernel image, not for a phone model."
            } else {
                "Kernel $running does not match 5.4.254-qgki-28575149-abA528BXXSBGYI3. " +
                    "The candidate payload refuses to run on a different kernel image."
            },
        )
    }

    private fun payloadArtifact(backend: TempRootBackend?): Prerequisite = Prerequisite(
        id = ID_PAYLOAD_ARTIFACT,
        title = "Exploit payload artifact",
        state = PrerequisiteState.MISSING,
        detail = "The candidate shared object cve-2026-43499-ghostlock-qgki-5.4-A528BXXSBGYI3.so is not in this app. " +
            "It must be built from the candidate source with the Android NDK and reviewed before use.",
    )

    private fun suHelper(): Prerequisite = Prerequisite(
        id = ID_SU_HELPER,
        title = "Root helper (su daemon)",
        state = PrerequisiteState.MISSING,
        detail = "The candidate helper cve-2026-43499-root is not in this app. It is a static-pie binary built " +
            "from su_daemon.c, su_client.c and lib/root/kernelsu.c. It is target-independent but still not bundled.",
    )

    private fun kernelsuModule(): Prerequisite = Prerequisite(
        id = ID_KERNELSU_MODULE,
        title = "KernelSU module for qgki-5.4",
        state = PrerequisiteState.MISSING,
        detail = "No manager ships a prebuilt kernelsu.ko for this 5.4 kernel. The candidate repository carries a " +
            "custom module under tools/kernelsu/qgki-5.4/. It is not in this app and must match this exact kernel.",
    )

    private fun kernelsuManager(): Prerequisite = Prerequisite(
        id = ID_KERNELSU_MANAGER,
        title = "KernelSU manager app",
        state = PrerequisiteState.UNKNOWN,
        detail = "The root chain hands CAP_SU to an already-installed KernelSU manager. The app cannot confirm " +
            "from this snapshot that manager and ksud are installed. Shizuku is not a KernelSU manager.",
    )

    private fun independentVerification(backend: TempRootBackend?): Prerequisite {
        val verified = backend?.verified == true
        return Prerequisite(
            id = ID_INDEPENDENT_VERIFICATION,
            title = "Independent hardware verification",
            state = if (verified) PrerequisiteState.SATISFIED else PrerequisiteState.MISSING,
            detail = if (verified) {
                "An independent on-hardware run proved UID 0 and CAP_DAC_OVERRIDE through ProcfsRootVerifier."
            } else {
                "The candidate result is author-reported only. No independent on-hardware run proves UID 0, " +
                    "CAP_DAC_OVERRIDE and the SELinux context through ProcfsRootVerifier."
            },
        )
    }

    private fun executionProvider(availability: ProviderAvailability?): Prerequisite {
        val ready = availability?.providerId?.isNotBlank() == true &&
            availability.reason.contains("running and permitted")
        return Prerequisite(
            id = ID_EXECUTION_PROVIDER,
            title = "Execution provider (Shizuku)",
            state = if (ready) PrerequisiteState.SATISFIED else PrerequisiteState.UNKNOWN,
            detail = when {
                availability == null -> "Shizuku provider state was not read."
                ready -> "Shizuku is running and permitted. It gives shell-level execution only. It is not root " +
                    "and does not grant UID 0."
                else -> "Shizuku is not ready: ${availability.reason} Shizuku is an execution provider, not root."
            },
            blocking = false,
        )
    }

    private fun bootloaderLocked(device: DeviceSnapshot): Prerequisite {
        val locked = device.flashLocked.trim() == "1"
        return Prerequisite(
            id = ID_BOOTLOADER_LOCKED,
            title = "Bootloader lock",
            state = when (device.flashLocked.trim()) {
                "1" -> PrerequisiteState.SATISFIED
                "0" -> PrerequisiteState.MISSING
                else -> PrerequisiteState.UNKNOWN
            },
            detail = if (locked) {
                "Boot property reports the bootloader is locked. This app never unlocks, flashes or changes partitions."
            } else {
                "Boot property reports: ${device.bootloaderLockLabel}. This app never unlocks, flashes or changes partitions."
            },
            blocking = false,
        )
    }

    private fun selinuxMode(device: DeviceSnapshot): Prerequisite = Prerequisite(
        id = ID_SELINUX_MODE,
        title = "SELinux mode",
        state = when (device.selinuxEnforcing) {
            true -> PrerequisiteState.SATISFIED
            false -> PrerequisiteState.UNKNOWN
            null -> PrerequisiteState.UNKNOWN
        },
        detail = when (device.selinuxEnforcing) {
            true -> "SELinux is enforcing, which the candidate expects. The chain clears enforcing inside the root path."
            false -> "SELinux is permissive. This differs from the target state."
            null -> "SELinux mode is not readable from the snapshot."
        },
        blocking = false,
    )
}
