package com.zinefather.temproot.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zinefather.temproot.AppContainer
import com.zinefather.temproot.backend.BackendDiscovery
import com.zinefather.temproot.backend.GhostLockPrerequisiteAudit
import com.zinefather.temproot.backend.StaticBackendDiscovery
import com.zinefather.temproot.BuildConfig
import com.zinefather.temproot.core.model.GhostLockResearch
import com.zinefather.temproot.core.model.LogCategory
import com.zinefather.temproot.core.model.LogLevel
import com.zinefather.temproot.core.session.SessionActionResult
import com.zinefather.temproot.ui.TempRootResult
import com.zinefather.temproot.ui.TempRootStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private data class DeviceUi(
        val loading: Boolean,
        val device: com.zinefather.temproot.core.model.DeviceSnapshot?,
        val report: com.zinefather.temproot.core.model.CompatibilityReport?,
        val scanning: Boolean,
        val scanError: String?,
    )

    private val loading = MutableStateFlow(true)
    private val device = MutableStateFlow<com.zinefather.temproot.core.model.DeviceSnapshot?>(null)
    private val report = MutableStateFlow<com.zinefather.temproot.core.model.CompatibilityReport?>(null)
    private val scanning = MutableStateFlow(false)
    private val scanError = MutableStateFlow<String?>(null)
    private val tempRoot = MutableStateFlow(TempRootResult())
    private val backendDiscovery: BackendDiscovery = StaticBackendDiscovery()

    private val eventChannel = Channel<AppEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private val deviceUi = combine(loading, device, report, scanning, scanError) { isLoading, snapshot, compat, isScanning, error ->
        DeviceUi(isLoading, snapshot, compat, isScanning, error)
    }

    val uiState: StateFlow<AppUiState> = combine(
        deviceUi,
        container.sessionLog.entries,
        container.sessionController.state,
        tempRoot,
    ) { deviceState, logs, session, tr ->
        AppUiState(
            loading = deviceState.loading,
            device = deviceState.device,
            report = deviceState.report,
            scanError = deviceState.scanError,
            scanning = deviceState.scanning,
            research = GhostLockResearch.A52S,
            session = session,
            logs = logs,
            appVersion = BuildConfig.VERSION_NAME,
            tempRoot = tr,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppUiState())

    init {
        viewModelScope.launch {
            container.sessionLog.load()
            container.sessionController.initialize()
            container.sessionLog.append(
                LogLevel.INFO,
                LogCategory.APP,
                "ZineTempRoot ${BuildConfig.VERSION_NAME} started. No exploit or root backend is bundled.",
            )
            refreshDevice()
        }
        viewModelScope.launch {
            while (true) {
                delay(SESSION_MONITOR_INTERVAL_MS)
                // The monitor reads procfs and the disk. Keep it off the main thread so scrolling stays smooth.
                withContext(Dispatchers.IO) {
                    runCatching { container.sessionController.monitorSession() }
                }
            }
        }
    }

    fun refreshDevice() {
        if (scanning.value) return
        viewModelScope.launch {
            scanDevice()
        }
    }

    suspend fun scanDevice(): Boolean {
        if (scanning.value) return false
        scanning.value = true
        return try {
            val snapshot = container.deviceInfoProvider.read()
            val compatibility = container.compatibilityEngine.evaluate(snapshot)
            device.value = snapshot
            report.value = compatibility
            scanError.value = null
            container.sessionLog.append(
                LogLevel.INFO,
                LogCategory.COMPATIBILITY,
                "Firmware check: ${compatibility.passedCount} of ${compatibility.totalCount} checks passed. " +
                    "Device identity: ${compatibility.identityVerdict}. Regional variant: ${compatibility.regionalVariant}. " +
                    "Research target: ${compatibility.targetVerdict}. Root availability: ${compatibility.rootState}.",
            )
            true
        } catch (_: Throwable) {
            device.value = null
            report.value = null
            scanError.value = "Device scan failed safely. No compatibility result was produced."
            container.sessionLog.append(
                LogLevel.ERROR,
                LogCategory.DEVICE,
                "Device scan failed. No compatibility result was produced.",
            )
            false
        } finally {
            scanning.value = false
            loading.value = false
        }
    }

    fun refreshBackend() {
        viewModelScope.launch {
            container.sessionController.refreshBackend()
            container.sessionLog.append(
                LogLevel.INFO,
                LogCategory.SESSION,
                "Backend status refreshed: ${container.sessionController.state.value.availability.displayName} — ${container.sessionController.state.value.availability.reason}",
            )
        }
    }

    fun getTempRoot() {
        viewModelScope.launch { runTempRootWorkflow() }
    }

    private suspend fun runTempRootWorkflow() {
        // Step 1: detect device and firmware.
        tempRoot.value = TempRootResult(
            step = TempRootStep.DETECTING_DEVICE,
            running = true,
            message = "Detecting device and firmware...",
        )
        val scanned = scanDevice()
        val currentDevice = device.value
        val currentReport = report.value
        if (!scanned || currentDevice == null || currentReport == null) {
            tempRoot.value = TempRootResult(
                step = TempRootStep.DONE,
                running = false,
                success = false,
                message = "Device detection failed. No temporary root can start without a verified device snapshot.",
            )
            eventChannel.send(AppEvent.Message("Device detection failed."))
            return
        }

        // Step 2: check available execution providers.
        tempRoot.value = TempRootResult(
            step = TempRootStep.CHECKING_PROVIDERS,
            running = true,
            message = "Checking available execution providers...",
        )
        container.sessionController.refreshBackend()
        val availability = container.sessionController.state.value.availability

        // Step 3: request required user permissions (Shizuku).
        tempRoot.value = TempRootResult(
            step = TempRootStep.REQUESTING_PERMISSIONS,
            running = true,
            message = "Requesting required permissions...",
        )
        requestShizukuPermissionIfNeeded()
        container.sessionController.refreshBackend()
        val availabilityAfter = container.sessionController.state.value.availability

        // Step 4: check whether a compatible temporary-root backend exists.
        tempRoot.value = TempRootResult(
            step = TempRootStep.CHECKING_BACKEND,
            running = true,
            message = "Checking for a compatible temporary-root backend...",
        )
        val compatible = backendDiscovery.compatible(currentDevice, currentReport)
        val verified = backendDiscovery.verifiedCompatible(currentDevice, currentReport)
        if (compatible.isEmpty()) {
            val prerequisites = GhostLockPrerequisiteAudit.evaluate(
                currentDevice, currentReport, backendDiscovery.all().firstOrNull(), availabilityAfter,
            )
            val reason = buildMissingBackendReason(currentReport, availabilityAfter, null, prerequisites)
            tempRoot.value = TempRootResult(
                step = TempRootStep.DONE,
                running = false,
                success = false,
                message = "No compatible temporary-root backend is available for this device.",
                detail = reason,
                prerequisites = prerequisites,
            )
            container.sessionLog.append(
                LogLevel.WARN,
                LogCategory.SESSION,
                "GET TEMP ROOT: no compatible backend. ${reason.replace('\n', ' ').take(200)}",
            )
            eventChannel.send(AppEvent.Message("No compatible backend available."))
            return
        }
        if (verified.isEmpty()) {
            val candidate = compatible.first()
            val prerequisites = GhostLockPrerequisiteAudit.evaluate(
                currentDevice, currentReport, candidate, availabilityAfter,
            )
            val reason = buildUnverifiedBackendReason(currentReport, availabilityAfter, candidate, prerequisites)
            tempRoot.value = TempRootResult(
                step = TempRootStep.DONE,
                running = false,
                success = false,
                message = "A documented candidate backend exists but is not independently verified.",
                detail = reason,
                prerequisites = prerequisites,
            )
            container.sessionLog.append(
                LogLevel.WARN,
                LogCategory.SESSION,
                "GET TEMP ROOT: candidate ${candidate.id} not verified. ${reason.replace('\n', ' ').take(200)}",
            )
            eventChannel.send(AppEvent.Message("Candidate backend not verified."))
            return
        }

        // Step 5/6/7: a backend exists; request + verify. (Not reached in this build.)
        tempRoot.value = TempRootResult(
            step = TempRootStep.STARTING_SESSION,
            running = true,
            message = "Starting temporary session...",
        )
        val result = container.sessionController.requestSession(true)
        val verification = container.sessionController.state.value.lastVerification
        val success = result is SessionActionResult.Completed
        tempRoot.value = TempRootResult(
            step = TempRootStep.DONE,
            running = false,
            success = success,
            message = if (success) "Temporary root session verified." else "Temporary root request failed.",
            detail = when (result) {
                is SessionActionResult.Completed -> result.message
                is SessionActionResult.Failed -> result.message
                is SessionActionResult.Blocked -> result.message
                else -> null
            },
            verification = verification,
        )
        eventChannel.send(AppEvent.Message(
            if (success) "Temporary root session verified." else "Temporary root request failed."
        ))
    }

    private suspend fun requestShizukuPermissionIfNeeded() {
        try {
            val binderAlive = rikka.shizuku.Shizuku.pingBinder()
            if (!binderAlive) return
            val granted = rikka.shizuku.Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (granted) return
            rikka.shizuku.Shizuku.requestPermission(1001)
            // Wait briefly for the user to respond to the system dialog.
            repeat(60) {
                kotlinx.coroutines.delay(500)
                if (rikka.shizuku.Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) return
            }
        } catch (_: Throwable) {
            // Ignore; availability check reports the real state.
        }
    }

    private fun buildMissingBackendReason(
        report: com.zinefather.temproot.core.model.CompatibilityReport,
        availability: com.zinefather.temproot.core.session.ProviderAvailability,
        candidate: com.zinefather.temproot.backend.TempRootBackend?,
        prerequisites: List<com.zinefather.temproot.backend.Prerequisite>,
    ): String {
        val lines = mutableListOf<String>()
        lines += "Device: ${report.targetDisplayName} (${report.targetId})."
        lines += "Research target: ${report.targetVerdict}."
        lines += "Kernel compatibility: ${report.kernelCompatibility}."
        lines += "Execution provider: ${availability.displayName} — ${availability.reason}"
        lines += "Shizuku is an execution provider, not root. It does not grant UID 0."
        if (candidate != null) {
            lines += "Documented candidate: ${candidate.displayName} (${candidate.sourceUrl})."
            lines += candidate.notes
        }
        lines += "No verified temporary-root backend is available for ${report.targetId}."
        lines += GhostLockPrerequisiteAudit.describeMissing(prerequisites)
        lines += "The bootloader stays locked. No partition is changed."
        return lines.joinToString("\n")
    }

    private fun buildUnverifiedBackendReason(
        report: com.zinefather.temproot.core.model.CompatibilityReport,
        availability: com.zinefather.temproot.core.session.ProviderAvailability,
        candidate: com.zinefather.temproot.backend.TempRootBackend,
        prerequisites: List<com.zinefather.temproot.backend.Prerequisite>,
    ): String {
        val lines = mutableListOf<String>()
        lines += "Device: ${report.targetDisplayName} (${report.targetId})."
        lines += "Research target: ${report.targetVerdict}."
        lines += "Kernel compatibility: ${report.kernelCompatibility}."
        lines += "Execution provider: ${availability.displayName} — ${availability.reason}"
        lines += "Documented candidate: ${candidate.displayName}."
        lines += "Source: ${candidate.sourceUrl}"
        lines += candidate.notes
        lines += "This candidate is NOT executed: no independent reproduction exists, and no payload is run without verification."
        lines += GhostLockPrerequisiteAudit.describeMissing(prerequisites)
        lines += "The bootloader stays locked. No partition is changed."
        return lines.joinToString("\n")
    }

    fun runRootCheck() {
        viewModelScope.launch {
            val verification = container.sessionController.checkRootAvailability()
            val message = if (verification.verified) {
                "Root signature found in the app process. No session was created by this check."
            } else {
                "Availability check complete: the app process is not root."
            }
            eventChannel.send(AppEvent.Message(message))
        }
    }

    fun requestRoot(confirmed: Boolean) {
        viewModelScope.launch {
            handleResult(container.sessionController.requestSession(confirmed))
        }
    }

    fun endSession(confirmed: Boolean) {
        viewModelScope.launch {
            handleResult(container.sessionController.endSession(confirmed))
        }
    }

    fun setDiagnosticOnly(enabled: Boolean, confirmed: Boolean = true) {
        viewModelScope.launch {
            handleResult(container.sessionController.setDiagnosticOnly(enabled, confirmed))
        }
    }

    fun clearLogs(confirmed: Boolean) {
        if (!confirmed) return
        viewModelScope.launch {
            container.sessionLog.clear()
            container.sessionLog.append(
                LogLevel.INFO,
                LogCategory.DIAGNOSTICS,
                "The local session log was cleared by the user. This single entry was kept.",
            )
            eventChannel.send(AppEvent.Message("Local session log cleared."))
        }
    }

    fun shareReport() {
        viewModelScope.launch {
            val text = buildReportText()
            container.sessionLog.append(
                LogLevel.INFO,
                LogCategory.DIAGNOSTICS,
                "A diagnostic report was prepared for user-initiated sharing.",
            )
            eventChannel.send(AppEvent.ShareReport(text))
        }
    }

    fun copyReport() {
        viewModelScope.launch {
            eventChannel.send(AppEvent.CopyReport(buildReportText()))
        }
    }

    private fun buildReportText(): String {
        val state = uiState.value
        return container.reportBuilder.build(
            generatedAtEpochMs = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            device = state.device,
            report = state.report,
            research = state.research,
            session = state.session,
            logs = state.logs,
        )
    }

    private suspend fun handleResult(result: SessionActionResult) {
        val message = when (result) {
            SessionActionResult.ConfirmationRequired -> "This action needs explicit confirmation."
            is SessionActionResult.Blocked -> result.message
            is SessionActionResult.Failed -> result.message
            is SessionActionResult.Completed -> result.message
        }
        eventChannel.send(AppEvent.Message(message))
    }

    override fun onCleared() {
        eventChannel.close()
        super.onCleared()
    }

    companion object {
        /** How often an open session is re-checked while the app is running. */
        const val SESSION_MONITOR_INTERVAL_MS = 5_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { AppViewModel(container) }
        }
    }
}
