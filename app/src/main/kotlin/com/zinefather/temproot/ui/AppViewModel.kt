package com.zinefather.temproot.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zinefather.temproot.AppContainer
import com.zinefather.temproot.session.PayloadConfig
import com.zinefather.temproot.session.SharedPrefsPayloadConfigStore
import com.zinefather.temproot.BuildConfig
import com.zinefather.temproot.core.model.GhostLockResearch
import com.zinefather.temproot.core.model.LogCategory
import com.zinefather.temproot.core.model.LogLevel
import com.zinefather.temproot.core.session.SessionActionResult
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

    private val payloadConfig = MutableStateFlow(container.payloadConfigStore.load())
    private val loading = MutableStateFlow(true)
    private val device = MutableStateFlow<com.zinefather.temproot.core.model.DeviceSnapshot?>(null)
    private val report = MutableStateFlow<com.zinefather.temproot.core.model.CompatibilityReport?>(null)
    private val scanning = MutableStateFlow(false)
    private val scanError = MutableStateFlow<String?>(null)

    private val eventChannel = Channel<AppEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private val deviceUi = combine(loading, device, report, scanning, scanError) { isLoading, snapshot, compat, isScanning, error ->
        DeviceUi(isLoading, snapshot, compat, isScanning, error)
    }

    val uiState: StateFlow<AppUiState> = combine(
        deviceUi,
        container.sessionLog.entries,
        container.sessionController.state,
        payloadConfig,
    ) { deviceState, logs, session, config ->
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
            payloadPath = config.payloadPath,
            expectedHash = config.expectedHash,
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
            scanning.value = true
            try {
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
            } catch (_: Throwable) {
                device.value = null
                report.value = null
                scanError.value = "Device scan failed safely. No compatibility result was produced."
                container.sessionLog.append(
                    LogLevel.ERROR,
                    LogCategory.DEVICE,
                    "Device scan failed. No compatibility result was produced.",
                )
            } finally {
                scanning.value = false
                loading.value = false
            }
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

    fun savePayloadConfig(path: String, hash: String) {
        viewModelScope.launch {
            val config = PayloadConfig(payloadPath = path.trim(), expectedHash = hash.trim())
            container.payloadConfigStore.save(config)
            payloadConfig.value = config
            container.sessionController.refreshBackend()
            container.sessionLog.append(
                LogLevel.INFO,
                LogCategory.SESSION,
                "Payload configuration saved. Path: ${config.payloadPath.ifBlank { "(empty)" }}.",
            )
            eventChannel.send(AppEvent.Message("Payload configuration saved."))
        }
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
