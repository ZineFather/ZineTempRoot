package com.zinefather.temproot.screenshot

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.zinefather.temproot.core.compatibility.CompatibilityEngine
import com.zinefather.temproot.core.designsystem.ZineTempRootTheme
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.GhostLockResearch
import com.zinefather.temproot.core.model.GhostLockTargets
import com.zinefather.temproot.core.model.LogCategory
import com.zinefather.temproot.core.model.LogEntry
import com.zinefather.temproot.core.model.LogLevel
import com.zinefather.temproot.core.model.RootVerification
import com.zinefather.temproot.core.session.ProviderAvailability
import com.zinefather.temproot.core.session.SessionSnapshot
import com.zinefather.temproot.ui.AppTab
import com.zinefather.temproot.ui.AppUiState
import com.zinefather.temproot.ui.ZineTempRootApp
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * Renders the real Compose UI to PNG files with Paparazzi's layoutlib.
 *
 * These are rendered screenshots, not photos of a physical Galaxy A52s. The
 * state uses the exact documented SM-A528B fixture. No screenshot test runs on
 * a phone and no root code is involved.
 */
class AppScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false),
        theme = "android:Theme.Material.NoActionBar",
    )

    private fun snapshot(
        name: String,
        tab: AppTab,
        listIndex: Int = 0,
        state: AppUiState = ScreenshotFixture.state,
    ) {
        paparazzi.snapshot(name = name) {
            ZineTempRootTheme {
                ZineTempRootApp(
                    state = state,
                    startTab = tab,
                    initialListIndex = listIndex,
                )
            }
        }
    }

    @Test
    fun dashboard() = snapshot("01-dashboard", AppTab.DASHBOARD)

    @Test
    fun compatibility() = snapshot("02-compatibility", AppTab.COMPATIBILITY)

    @Test
    fun compatibilityResearch() = snapshot("03-compatibility-research", AppTab.COMPATIBILITY, listIndex = 6)

    @Test
    fun compatibilityRegionalVariant() = snapshot(
        name = "08-compatibility-xx",
        tab = AppTab.COMPATIBILITY,
        state = ScreenshotFixture.xxState,
    )

    @Test
    fun dashboardRegionalVariant() = snapshot(
        name = "09-dashboard-xx",
        tab = AppTab.DASHBOARD,
        state = ScreenshotFixture.xxState,
    )

    @Test
    fun session() = snapshot("04-session", AppTab.SESSION)

    @Test
    fun sessionRebootAndVerification() = snapshot("05-session-reboot", AppTab.SESSION, listIndex = 5)

    @Test
    fun diagnostics() = snapshot("06-diagnostics", AppTab.DIAGNOSTICS)

    @Test
    fun diagnosticsLogs() = snapshot("07-logs", AppTab.DIAGNOSTICS, listIndex = 3)
}

private object ScreenshotFixture {
    private val now: Long = Instant.parse("2026-12-30T18:42:00Z").toEpochMilli()

    private val device = DeviceSnapshot(
        manufacturer = "samsung",
        brand = "samsung",
        model = "SM-A528B",
        device = "a52sxq",
        product = "a52sxqeea",
        fingerprint = GhostLockTargets.A52S.fingerprint,
        androidRelease = "14",
        sdkInt = 34,
        buildNumber = "A528BXXSBGYI3",
        oneUiVersion = "6.1",
        securityPatch = "2025-09-01",
        kernelVersion = "5.4.254-qgki-28575149-abA528BXXSBGYI3",
        cscSalesCode = "EUX",
        cscCountryCode = "EU",
        verifiedBootState = "green",
        flashLocked = "1",
        selinuxEnforcing = true,
        bootId = "6a4e0b0f-1a2b-4c3d-9e8f-001122334455",
        bootloader = "A528BXXSBGYI3",
        socManufacturer = "Qualcomm",
        socModel = "SM7325",
    )

    private val verification = RootVerification(
        checkedAtEpochMs = now - 2_000L,
        uid = 10123,
        effectiveUid = 10123,
        hasDacOverride = false,
        capabilitiesHex = "0000000000000000",
        selinuxContext = "u:r:untrusted_app:s0:c123,c256,c512,c768",
        verified = false,
        reasons = listOf(
            "The app process is not running as uid 0.",
            "CAP_DAC_OVERRIDE is not effective.",
        ),
    )

    private val session = SessionSnapshot(
        initialized = true,
        session = null,
        diagnosticOnly = true,
        bootId = device.bootId,
        bootIdTracked = true,
        availability = ProviderAvailability(
            attached = false,
            providerId = "none",
            displayName = "No backend attached",
            reason = "No exploit code or root backend is bundled in ZineTempRoot 0.1.0.",
        ),
        lastVerification = verification,
        busy = false,
    )

    private val logs = listOf(
        LogEntry(
            id = "log-1",
            timestampEpochMs = now - 8_000L,
            level = LogLevel.INFO,
            category = LogCategory.APP,
            message = "ZineTempRoot 0.1.0 started. No exploit or root backend is bundled.",
        ),
        LogEntry(
            id = "log-2",
            timestampEpochMs = now - 7_000L,
            level = LogLevel.INFO,
            category = LogCategory.SESSION,
            message = "Session manager initialized. Diagnostic-only mode: on. Root backend: not attached.",
        ),
        LogEntry(
            id = "log-3",
            timestampEpochMs = now - 5_500L,
            level = LogLevel.INFO,
            category = LogCategory.COMPATIBILITY,
            message = "Firmware check: 12 of 12 checks passed. Device identity: MATCHED. Regional variant: SAME. " +
                "Research target: MATCHED. Root availability: NOT_ESTABLISHED.",
        ),
        LogEntry(
            id = "log-4",
            timestampEpochMs = now - 2_000L,
            level = LogLevel.INFO,
            category = LogCategory.VERIFICATION,
            message = "Root availability check: the app process is not root (uid=10123). No session was created.",
        ),
    )

    private val engine = CompatibilityEngine()

    val state: AppUiState = AppUiState(
        loading = false,
        device = device,
        report = engine.evaluate(device),
        scanError = null,
        scanning = false,
        research = GhostLockResearch.A52S,
        session = session,
        logs = logs,
        appVersion = "0.1.0",
    )

    /** Same SM-A528B firmware and kernel with the multi-region product and Egyptian CSC. */
    private val xxDevice = device.copy(
        product = "a52sxqxx",
        fingerprint = "samsung/a52sxqxx/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys",
        cscSalesCode = "EGY",
        cscCountryCode = "EG",
    )

    val xxState: AppUiState = state.copy(
        device = xxDevice,
        report = engine.evaluate(xxDevice),
    )
}
