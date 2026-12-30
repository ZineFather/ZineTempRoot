package com.zinefather.temproot.core.compatibility

import com.zinefather.temproot.core.model.CheckState
import com.zinefather.temproot.core.model.CompatibilityVerdict
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.GhostLockTargets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityEngineTest {

    private val engine = CompatibilityEngine()

    private fun targetDevice() = DeviceSnapshot(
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
        bootId = "boot-id-1",
    )

    @Test
    fun exactFirmwarePassesAllTwelveChecks() {
        val report = engine.evaluate(targetDevice())

        assertEquals(CompatibilityVerdict.EXACT_MATCH, report.verdict)
        assertEquals(12, report.totalCount)
        assertEquals(12, report.passedCount)
        assertTrue(report.isExactMatch)
        assertTrue(report.failedChecks.isEmpty())
    }

    @Test
    fun sameModelNameWithDifferentFirmwareIsIncompatible() {
        val other = targetDevice().copy(
            fingerprint = "google/husky/husky:14/AP2A.240905.003/12231197:user/release-keys",
            buildNumber = "AP2A.240905.003",
            kernelVersion = "5.15.153-android14-11-g12345678",
            product = "husky",
            device = "husky",
            model = "Pixel 8 Pro",
            manufacturer = "Google",
            brand = "google",
            androidRelease = "14",
            oneUiVersion = "6.1",
            securityPatch = "2025-09-05",
        )

        val report = engine.evaluate(other)

        assertEquals(CompatibilityVerdict.INCOMPATIBLE, report.verdict)
        val failedIds = report.failedChecks.map { it.id }.toSet()
        assertTrue(failedIds.containsAll(setOf("manufacturer", "brand", "model", "device", "product", "fingerprint", "build", "kernel", "security_patch")))
        assertEquals(CheckState.FAIL, report.checks.first { it.id == "fingerprint" }.state)
    }

    @Test
    fun newerSecurityPatchDoesNotPass() {
        val report = engine.evaluate(targetDevice().copy(securityPatch = "2026-12-01"))

        assertEquals(CompatibilityVerdict.INCOMPATIBLE, report.verdict)
        assertEquals(11, report.passedCount)
        assertEquals(listOf("security_patch"), report.failedChecks.map { it.id })
    }

    @Test
    fun missingCscSalesCodeFailsClosed() {
        val report = engine.evaluate(targetDevice().copy(cscSalesCode = ""))

        assertEquals(CompatibilityVerdict.INCOMPATIBLE, report.verdict)
        assertEquals(listOf("csc"), report.failedChecks.map { it.id })
    }

    @Test
    fun malformedCscSalesCodeFailsClosed() {
        val report = engine.evaluate(targetDevice().copy(cscSalesCode = "UNKNOWN"))

        assertEquals(CompatibilityVerdict.INCOMPATIBLE, report.verdict)
        assertFalse(report.checks.first { it.id == "csc" }.state == CheckState.PASS)
    }

    @Test
    fun explicitCscAllowListIsEnforcedWhenPresent() {
        val restricted = GhostLockTargets.A52S.copy(acceptedCscSalesCodes = setOf("EUX", "DBT"))
        val restrictedEngine = CompatibilityEngine(listOf(restricted))

        assertTrue(restrictedEngine.evaluate(targetDevice().copy(cscSalesCode = "EUX")).isExactMatch)

        val rejected = restrictedEngine.evaluate(targetDevice().copy(cscSalesCode = "XEF"))
        assertEquals(CompatibilityVerdict.INCOMPATIBLE, rejected.verdict)
        assertEquals(listOf("csc"), rejected.failedChecks.map { it.id })
    }

    @Test
    fun missingKernelFailsClosed() {
        val report = engine.evaluate(targetDevice().copy(kernelVersion = ""))

        assertEquals(CompatibilityVerdict.INCOMPATIBLE, report.verdict)
        assertEquals(listOf("kernel"), report.failedChecks.map { it.id })
    }
}
