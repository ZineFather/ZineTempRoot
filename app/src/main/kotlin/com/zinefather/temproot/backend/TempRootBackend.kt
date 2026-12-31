package com.zinefather.temproot.backend

import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.DeviceSnapshot

/**
 * A temporary-root backend that this build knows about.
 *
 * A backend is never considered active just because it is listed here. It must
 * also match the device and kernel, and its result must pass independent
 * verification before any session is shown as active.
 */
data class TempRootBackend(
    val id: String,
    val displayName: String,
    val sourceUrl: String,
    val verified: Boolean,
    val bundled: Boolean,
    val supportedTargetIds: Set<String> = emptySet(),
    val supportedKernelVersions: Set<String> = emptySet(),
)

/**
 * Discovers temporary-root backends that are compatible with the current device.
 *
 * This build ships with no bundled backend. The registry is intentionally
 * empty, so discovery honestly reports that no verified backend is available.
 * A future build may populate it with a reviewed, device-specific backend.
 */
interface BackendDiscovery {
    fun all(): List<TempRootBackend>
    fun compatible(device: DeviceSnapshot?, report: CompatibilityReport?): List<TempRootBackend>
}

class StaticBackendDiscovery(
    private val backends: List<TempRootBackend> = emptyList(),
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
                (backend.supportedKernelVersions.isEmpty() || device.kernelVersion in backend.supportedKernelVersions)
        }
    }
}
