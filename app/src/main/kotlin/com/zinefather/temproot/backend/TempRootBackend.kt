package com.zinefather.temproot.backend

import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.DeviceSnapshot

/**
 * A temporary-root backend that this build knows about.
 *
 * A backend is never considered active just because it is listed here. It must
 * also match the device and kernel, and its result must pass independent
 * verification before any session is shown as active.
 *
 * [verified] is false until an independent on-hardware run proves UID 0 and
 * CAP_DAC_OVERRIDE through ProcfsRootVerifier. [bundled] is false when the
 * backend is only a documented, externally hosted implementation.
 */
data class TempRootBackend(
    val id: String,
    val displayName: String,
    val sourceUrl: String,
    val verified: Boolean,
    val bundled: Boolean,
    val supportedTargetIds: Set<String> = emptySet(),
    val supportedKernelVersions: Set<String> = emptySet(),
    val notes: String = "",
)

/**
 * Discovers temporary-root backends that are compatible with the current device.
 *
 * This build ships with one documented candidate backend (GhostLock / CVE-2026-43499
 * port for a52sxq-A528BXXSBGYI3). It is listed as compatible but NOT verified:
 * the author reports end-to-end root on hardware, but no independent reproduction
 * exists yet. It is therefore never executed and never reported as root.
 */
interface BackendDiscovery {
    fun all(): List<TempRootBackend>
    fun compatible(device: DeviceSnapshot?, report: CompatibilityReport?): List<TempRootBackend>
    fun verifiedCompatible(device: DeviceSnapshot?, report: CompatibilityReport?): List<TempRootBackend>
}

class StaticBackendDiscovery(
    private val backends: List<TempRootBackend> = listOf(
        TempRootBackend(
            id = "ghostlock-a52s-a528bxxsbg",
            displayName = "GhostLock (CVE-2026-43499) — A52s candidate",
            sourceUrl = "https://github.com/JingMatrix/pixel-ksu-root",
            verified = false,
            bundled = false,
            supportedTargetIds = setOf("a52sxq-A528BXXSBGYI3"),
            supportedKernelVersions = setOf("5.4.254-qgki"),
            notes = "Documented candidate only. Author reports end-to-end root on " +
                "a52sxq-A528BXXSBGYI3 with kernel 5.4.254-qgki. No independent " +
                "reproduction exists. Uses ROOT_METHOD_UMH_WORKQUEUE; " +
                "ROOT_METHOD_CRED_PATCH panics. Not executed by this build.",
        ),
    ),
) : BackendDiscovery {
    override fun all(): List<TempRootBackend> = backends

    override fun compatible(device: DeviceSnapshot?, report: CompatibilityReport?): List<TempRootBackend> {
        if (device == null || report == null) return emptyList()
        if (report.targetVerdict != com.zinefather.temproot.core.model.ResearchTargetVerdict.MATCHED &&
            report.targetVerdict != com.zinefather.temproot.core.model.ResearchTargetVerdict.POTENTIAL_MATCH
        ) {
            return emptyList()
        }
        return backends.filter { backend ->
            (backend.supportedTargetIds.isEmpty() || report.targetId in backend.supportedTargetIds) &&
                (backend.supportedKernelVersions.isEmpty() || device.kernelVersion.startsWith(backend.supportedKernelVersions.firstOrNull() ?: ""))
        }
    }

    override fun verifiedCompatible(device: DeviceSnapshot?, report: CompatibilityReport?): List<TempRootBackend> =
        compatible(device, report).filter { it.verified }
}
