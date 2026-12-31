package com.zinefather.temproot.core.compatibility

import com.zinefather.temproot.core.model.BackendState
import com.zinefather.temproot.core.model.CheckState
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.GhostLockTargets
import com.zinefather.temproot.core.model.IdentityVerdict
import com.zinefather.temproot.core.model.KernelCompatibilityState
import com.zinefather.temproot.core.model.RegionalVariantState
import com.zinefather.temproot.core.model.ResearchTargetVerdict
import com.zinefather.temproot.core.model.RootState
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

    /** Same SM-A528B firmware and kernel, multi-region product and Egyptian CSC. */
    private fun xxVariantDevice() = targetDevice().copy(
        product = "a52sxqxx",
        fingerprint = "samsung/a52sxqxx/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys",
        cscSalesCode = "EGY",
        cscCountryCode = "EG",
    )

    @Test
    fun exactEeaFirmwareMatchesTargetButRootIsNotEstablished() {
        val report = engine.evaluate(targetDevice())

        assertEquals(IdentityVerdict.MATCHED, report.identityVerdict)
        assertEquals(RegionalVariantState.SAME, report.regionalVariant)
        assertEquals(ResearchTargetVerdict.MATCHED, report.targetVerdict)
        assertEquals(KernelCompatibilityState.UNVERIFIED, report.kernelCompatibility)
        assertEquals(BackendState.UNAVAILABLE, report.backendState)
        assertEquals(RootState.NOT_ESTABLISHED, report.rootState)
        assertEquals(12, report.totalCount)
        assertEquals(12, report.passedCount)
        assertTrue(report.isExactMatch)
        assertTrue(report.failedChecks.isEmpty())
        assertTrue(report.differingChecks.isEmpty())
    }

    @Test
    fun xxRegionalVariantIsSupportedMatchButRootIsNotEstablished() {
        val report = engine.evaluate(xxVariantDevice())

        assertEquals(IdentityVerdict.MATCHED, report.identityVerdict)
        assertEquals(RegionalVariantState.SUPPORTED_VARIANT, report.regionalVariant)
        assertEquals(ResearchTargetVerdict.MATCHED, report.targetVerdict)
        assertEquals(KernelCompatibilityState.UNVERIFIED, report.kernelCompatibility)
        assertEquals(BackendState.UNAVAILABLE, report.backendState)
        assertEquals(RootState.NOT_ESTABLISHED, report.rootState)
        assertTrue(report.isExactMatch)
        assertEquals(12, report.passedCount)
        assertEquals(12, report.totalCount)
        assertTrue(report.failedChecks.isEmpty())
        assertTrue(report.differingChecks.isEmpty())
        assertEquals(CheckState.PASS, report.checks.first { it.id == "kernel" }.state)
        assertEquals(CheckState.PASS, report.checks.first { it.id == "csc" }.state)
    }

    @Test
    fun xsgVariantOfSameFirmwareMatches() {
        val report = engine.evaluate(
            xxVariantDevice().copy(cscSalesCode = "XSG", cscCountryCode = "AE"),
        )

        assertEquals(IdentityVerdict.MATCHED, report.identityVerdict)
        assertEquals(RegionalVariantState.SUPPORTED_VARIANT, report.regionalVariant)
        assertEquals(ResearchTargetVerdict.MATCHED, report.targetVerdict)
        assertEquals(RootState.NOT_ESTABLISHED, report.rootState)
        assertEquals(12, report.passedCount)
    }

    @Test
    fun unknownRegionalProductStaysPotentialMatch() {
        val report = engine.evaluate(
            xxVariantDevice().copy(
                product = "a52sxqz3",
                fingerprint = "samsung/a52sxqz3/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys",
            ),
        )

        assertEquals(IdentityVerdict.MATCHED, report.identityVerdict)
        assertEquals(RegionalVariantState.DIFFERENT, report.regionalVariant)
        assertEquals(ResearchTargetVerdict.POTENTIAL_MATCH, report.targetVerdict)
        assertEquals(10, report.passedCount)
        assertEquals(setOf("product", "fingerprint"), report.differingChecks.map { it.id }.toSet())
    }

    @Test
    fun identityFieldsStayVisibleForXxVariant() {
        val report = engine.evaluate(xxVariantDevice())
        val byId = report.checks.associateBy { it.id }

        assertEquals("SM-A528B", byId.getValue("model").actual)
        assertEquals("a52sxq", byId.getValue("device").actual)
        assertEquals("14", byId.getValue("android").actual)
        assertEquals("6.1", byId.getValue("oneui").actual)
        assertEquals("A528BXXSBGYI3", byId.getValue("build").actual)
        assertEquals("5.4.254-qgki-28575149-abA528BXXSBGYI3", byId.getValue("kernel").actual)
        assertEquals("a52sxqxx", byId.getValue("product").actual)
        assertEquals("a52sxqeea", byId.getValue("product").expected)
        assertTrue(byId.getValue("fingerprint").actual.contains("/a52sxqxx/"))
    }

    @Test
    fun xxRegionalVariantWithDifferentKernelIsNotMatched() {
        val report = engine.evaluate(
            xxVariantDevice().copy(kernelVersion = "5.4.254-qgki-00000000-abA528BXXSBGYH1"),
        )

        assertEquals(IdentityVerdict.MISMATCHED, report.identityVerdict)
        assertEquals(RegionalVariantState.UNKNOWN, report.regionalVariant)
        assertEquals(ResearchTargetVerdict.NOT_MATCHED, report.targetVerdict)
        assertEquals(KernelCompatibilityState.NOT_MATCHED, report.kernelCompatibility)
        assertEquals(setOf("kernel"), report.failedChecks.map { it.id }.toSet())
    }

    @Test
    fun xxRegionalVariantWithoutCscIsNotMatched() {
        val report = engine.evaluate(xxVariantDevice().copy(cscSalesCode = ""))

        assertEquals(IdentityVerdict.MATCHED, report.identityVerdict)
        assertEquals(RegionalVariantState.SUPPORTED_VARIANT, report.regionalVariant)
        assertEquals(ResearchTargetVerdict.NOT_MATCHED, report.targetVerdict)
        assertEquals(RootState.NOT_ESTABLISHED, report.rootState)
        assertTrue(report.failedChecks.any { it.id == "csc" })
    }

    @Test
    fun sameModelNameWithDifferentFirmwareIsNotIdentified() {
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

        assertEquals(IdentityVerdict.MISMATCHED, report.identityVerdict)
        assertEquals(RegionalVariantState.UNKNOWN, report.regionalVariant)
        assertEquals(ResearchTargetVerdict.NOT_MATCHED, report.targetVerdict)
        assertEquals(KernelCompatibilityState.NOT_MATCHED, report.kernelCompatibility)
        val failedIds = report.failedChecks.map { it.id }.toSet()
        assertTrue(
            failedIds.containsAll(
                setOf("manufacturer", "brand", "model", "device", "product", "fingerprint", "build", "kernel", "security_patch"),
            ),
        )
        assertTrue(report.differingChecks.isEmpty())
    }

    @Test
    fun newerSecurityPatchDoesNotMatch() {
        val report = engine.evaluate(targetDevice().copy(securityPatch = "2026-12-01"))

        assertEquals(IdentityVerdict.MISMATCHED, report.identityVerdict)
        assertEquals(ResearchTargetVerdict.NOT_MATCHED, report.targetVerdict)
        assertEquals(11, report.passedCount)
        assertEquals(listOf("security_patch"), report.failedChecks.map { it.id })
    }

    @Test
    fun missingCscSalesCodeFailsClosed() {
        val eea = engine.evaluate(targetDevice().copy(cscSalesCode = ""))
        assertEquals(IdentityVerdict.MATCHED, eea.identityVerdict)
        assertEquals(RegionalVariantState.SAME, eea.regionalVariant)
        assertEquals(ResearchTargetVerdict.NOT_MATCHED, eea.targetVerdict)
        assertEquals(listOf("csc"), eea.failedChecks.map { it.id })
    }

    @Test
    fun malformedCscSalesCodeFailsClosed() {
        val report = engine.evaluate(targetDevice().copy(cscSalesCode = "UNKNOWN"))

        assertEquals(ResearchTargetVerdict.NOT_MATCHED, report.targetVerdict)
        assertFalse(report.checks.first { it.id == "csc" }.state == CheckState.PASS)
    }

    @Test
    fun explicitCscAllowListIsEnforcedWhenPresent() {
        val restricted = GhostLockTargets.A52S.copy(acceptedCscSalesCodes = setOf("EUX", "DBT"))
        val restrictedEngine = CompatibilityEngine(listOf(restricted))

        assertTrue(restrictedEngine.evaluate(targetDevice().copy(cscSalesCode = "EUX")).isExactMatch)

        val rejected = restrictedEngine.evaluate(targetDevice().copy(cscSalesCode = "EGY"))
        assertEquals(IdentityVerdict.MATCHED, rejected.identityVerdict)
        assertEquals(RegionalVariantState.SAME, rejected.regionalVariant)
        assertEquals(ResearchTargetVerdict.NOT_MATCHED, rejected.targetVerdict)
        assertEquals(listOf("csc"), rejected.failedChecks.map { it.id })
    }

    @Test
    fun fingerprintDifferenceOutsideRegionalSegmentStillFails() {
        val report = engine.evaluate(
            targetDevice().copy(
                fingerprint = "samsung/a52sxqeea/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/test-keys",
            ),
        )

        assertEquals(IdentityVerdict.MATCHED, report.identityVerdict)
        assertEquals(RegionalVariantState.SAME, report.regionalVariant)
        assertEquals(ResearchTargetVerdict.NOT_MATCHED, report.targetVerdict)
        assertEquals(listOf("fingerprint"), report.failedChecks.map { it.id })
    }

    @Test
    fun samsungDisplayIdWithBuildSuffixPassesBuildCheck() {
        val report = engine.evaluate(
            targetDevice().copy(buildNumber = "UP1A.231005.007.A528BXXSBGYI3"),
        )

        assertEquals(ResearchTargetVerdict.MATCHED, report.targetVerdict)
        assertEquals(CheckState.PASS, report.checks.first { it.id == "build" }.state)
    }

    @Test
    fun differentBuildSuffixStillFails() {
        val report = engine.evaluate(
            targetDevice().copy(buildNumber = "UP1A.231005.007.A528BXXS9GYI3"),
        )

        assertEquals(ResearchTargetVerdict.NOT_MATCHED, report.targetVerdict)
        assertEquals(listOf("build"), report.failedChecks.map { it.id })
    }

    @Test
    fun missingKernelFailsClosed() {
        val report = engine.evaluate(targetDevice().copy(kernelVersion = ""))

        assertEquals(ResearchTargetVerdict.NOT_MATCHED, report.targetVerdict)
        assertEquals(KernelCompatibilityState.NOT_MATCHED, report.kernelCompatibility)
        assertEquals(listOf("kernel"), report.failedChecks.map { it.id })
    }
}
