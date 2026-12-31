package com.zinefather.temproot.core.diagnostics

import com.zinefather.temproot.core.compatibility.CompatibilityEngine
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.GhostLockResearch
import com.zinefather.temproot.core.model.GhostLockTargets
import com.zinefather.temproot.core.model.LogCategory
import com.zinefather.temproot.core.model.LogEntry
import com.zinefather.temproot.core.model.LogLevel
import com.zinefather.temproot.core.model.RootVerification
import com.zinefather.temproot.core.session.ProviderAvailability
import com.zinefather.temproot.core.session.SessionSnapshot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportBuilderTest {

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
        bootId = "boot-id",
        bootloader = "A528BXXSBGYI3",
    )

    @Test
    fun reportContainsSectionsAndNoRawBootId() {
        val report = CompatibilityEngine().evaluate(device)
        val verification = RootVerification(
            checkedAtEpochMs = 1_800_000_000_000L,
            uid = 10123,
            effectiveUid = 10123,
            hasDacOverride = false,
            capabilitiesHex = "0000000000000000",
            selinuxContext = "u:r:untrusted_app:s0",
            verified = false,
            reasons = listOf("The app process is not running as uid 0."),
        )
        val session = SessionSnapshot(
            initialized = true,
            session = null,
            diagnosticOnly = true,
            bootId = "boot-id",
            bootIdTracked = true,
            availability = ProviderAvailability(false, "none", "No backend attached", "No backend bundled."),
            lastVerification = verification,
        )
        val logs = listOf(
            LogEntry("1", 1_800_000_000_000L, LogLevel.INFO, LogCategory.APP, "ZineTempRoot started in diagnostic-only mode."),
        )

        val text = DiagnosticReportBuilder().build(
            generatedAtEpochMs = 1_800_000_100_000L,
            appVersion = "0.1.0",
            device = device,
            report = report,
            research = GhostLockResearch.A52S,
            session = session,
            logs = logs,
        )

        assertTrue(text.contains("ZineTempRoot diagnostic report"))
        assertTrue(text.contains("Device identity: MATCHED"))
        assertTrue(text.contains("Regional variant: SAME"))
        assertTrue(text.contains("Research target: MATCHED"))
        assertTrue(text.contains("Kernel compatibility: UNVERIFIED"))
        assertTrue(text.contains("Backend: UNAVAILABLE"))
        assertTrue(text.contains("Root availability: NOT_ESTABLISHED"))
        assertTrue(text.contains("Checks passed: 12/12"))
        assertTrue(text.contains("CVE-2026-43499"))
        assertTrue(text.contains("State: IDLE"))
        assertTrue(text.contains("NOT VERIFIED"))
        assertTrue(text.contains("ZineTempRoot started in diagnostic-only mode."))
        assertFalse(text.contains("boot-id"))
        assertFalse(text.contains("Serial"))
        assertFalse(text.contains("IMEI:"))
    }
}
