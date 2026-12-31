package com.zinefather.temproot

import android.app.Application
import com.zinefather.temproot.core.compatibility.CompatibilityEngine
import com.zinefather.temproot.core.device.AndroidDeviceInfoProvider
import com.zinefather.temproot.core.device.DeviceInfoProvider
import com.zinefather.temproot.core.diagnostics.DiagnosticReportBuilder
import com.zinefather.temproot.core.model.GhostLockTargets
import com.zinefather.temproot.core.session.FileLogStore
import com.zinefather.temproot.core.session.FileSessionStore
import com.zinefather.temproot.core.session.ProcfsBootIdProvider
import com.zinefather.temproot.core.session.ProcfsRootVerifier
import com.zinefather.temproot.core.session.SessionController
import com.zinefather.temproot.core.session.SessionLog
import com.zinefather.temproot.core.session.SystemEpochClock
import com.zinefather.temproot.session.SharedPrefsPayloadConfigStore
import com.zinefather.temproot.session.ShizukuRootProvider
import java.io.File

/**
 * Manual dependency graph. Root backend is a Shizuku-backed payload runner.
 * It reports unavailable unless Shizuku is running, permitted and configured.
 */
class AppContainer(application: Application) {
    val appContext = application.applicationContext
    private val clock = SystemEpochClock

    val deviceInfoProvider: DeviceInfoProvider = AndroidDeviceInfoProvider()
    val compatibilityEngine = CompatibilityEngine(GhostLockTargets.ALL)
    val reportBuilder = DiagnosticReportBuilder()

    val sessionLog = SessionLog(
        store = FileLogStore(File(appContext.filesDir, "logs/session-log.json")),
        clock = clock,
    )

    val payloadConfigStore = SharedPrefsPayloadConfigStore(appContext)
    val sessionController = SessionController(
        provider = ShizukuRootProvider(payloadConfigStore),
        verifier = ProcfsRootVerifier(clock = clock),
        bootIds = ProcfsBootIdProvider(),
        store = FileSessionStore(File(appContext.filesDir, "session/session-state.json")),
        log = sessionLog,
        clock = clock,
    )
}
