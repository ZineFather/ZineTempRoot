package com.zinefather.temproot.backend

import com.zinefather.temproot.core.compatibility.CompatibilityEngine
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.GhostLockTargets
import com.zinefather.temproot.core.session.ProviderAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Compatibility and prerequisite audit tests for the documented GhostLock
 * candidate (a52sxq-A528BXXSBGYI3). These tests run on the JVM only. They
 * execute no payload and need no device.
 */
class GhostLockCandidateTest {

    private val engine = CompatibilityEngine()
    private val discovery = StaticBackendDiscovery()

    private fun eeaDevice() = DeviceSnapshot(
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
        bootId = "boot-1",
    )

    /** Same firmware build and kernel, multi-region XX product (for example CSC XSG or EGY). */
    private fun xxDevice() = eeaDevice().copy(
        product = "a52sxqxx",
        fingerprint = "samsung/a52sxqxx/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys",
        cscSalesCode = "EGY",
        cscCountryCode = "EG",
    )

    private val shizukuReady = ProviderAvailability(
        attached = false,
        providerId = "shizuku",
        displayName = "Shizuku shell",
        reason = "Shizuku is running and permitted. It provides shell-level access only, not root. " +
            "No temporary-root backend is bundled in this build.",
    )

    // --- Backend discovery -------------------------------------------------

    @Test
    fun discoveryMatchesEeaTargetButIsNotVerified() {
        val device = eeaDevice()
        val report = engine.evaluate(device)

        val compatible = discovery.compatible(device, report)
        assertEquals(listOf("ghostlock-a52s-a528bxxsbg"), compatible.map { it.id })
        assertFalse(compatible.first().verified)
        assertFalse(compatible.first().bundled)
        assertTrue(discovery.verifiedCompatible(device, report).isEmpty())
    }

    @Test
    fun discoveryMatchesXxRegionalVariant() {
        val device = xxDevice()
        val report = engine.evaluate(device)

        assertEquals(listOf("ghostlock-a52s-a528bxxsbg"), discovery.compatible(device, report).map { it.id })
        assertTrue(discovery.verifiedCompatible(device, report).isEmpty())
    }

    @Test
    fun discoveryRejectsDifferentKernelImage() {
        val device = eeaDevice().copy(kernelVersion = "5.4.254-qgki-00000000-abA528BXXSBGYH1")
        val report = engine.evaluate(device)

        assertTrue(discovery.compatible(device, report).isEmpty())
    }

    @Test
    fun discoveryRejectsDifferentBuild() {
        val device = eeaDevice().copy(buildNumber = "UP1A.231005.007.A528BXXS9GYI3")
        val report = engine.evaluate(device)

        assertTrue(discovery.compatible(device, report).isEmpty())
    }

    @Test
    fun discoveryRejectsOtherDevice() {
        val device = eeaDevice().copy(
            manufacturer = "Google",
            brand = "google",
            model = "Pixel 8 Pro",
            device = "husky",
            product = "husky",
        )
        val report = engine.evaluate(device)

        assertTrue(discovery.compatible(device, report).isEmpty())
    }

    @Test
    fun discoveryReturnsNothingWithoutSnapshot() {
        assertTrue(discovery.compatible(null, null).isEmpty())
        assertTrue(discovery.verifiedCompatible(null, null).isEmpty())
    }

    // --- Prerequisite audit ------------------------------------------------

    @Test
    fun auditOnEeaDeviceSatisfiesDeviceAndKernelButListsMissingComponents() {
        val device = eeaDevice()
        val report = engine.evaluate(device)
        val candidate = discovery.all().first()

        val audit = GhostLockPrerequisiteAudit.evaluate(device, report, candidate, shizukuReady)
        val byId = audit.associateBy { it.id }

        assertEquals(PrerequisiteState.SATISFIED, byId.getValue(GhostLockPrerequisiteAudit.ID_DEVICE_IDENTITY).state)
        assertEquals(PrerequisiteState.SATISFIED, byId.getValue(GhostLockPrerequisiteAudit.ID_REGIONAL_PRODUCT).state)
        assertEquals(PrerequisiteState.SATISFIED, byId.getValue(GhostLockPrerequisiteAudit.ID_KERNEL_RELEASE).state)
        assertEquals(PrerequisiteState.SATISFIED, byId.getValue(GhostLockPrerequisiteAudit.ID_EXECUTION_PROVIDER).state)
        assertEquals(PrerequisiteState.SATISFIED, byId.getValue(GhostLockPrerequisiteAudit.ID_BOOTLOADER_LOCKED).state)
        assertEquals(PrerequisiteState.SATISFIED, byId.getValue(GhostLockPrerequisiteAudit.ID_SELINUX_MODE).state)

        // The candidate is not packaged and not independently verified.
        assertEquals(PrerequisiteState.MISSING, byId.getValue(GhostLockPrerequisiteAudit.ID_PAYLOAD_ARTIFACT).state)
        assertEquals(PrerequisiteState.MISSING, byId.getValue(GhostLockPrerequisiteAudit.ID_SU_HELPER).state)
        assertEquals(PrerequisiteState.MISSING, byId.getValue(GhostLockPrerequisiteAudit.ID_KERNELSU_MODULE).state)
        assertEquals(PrerequisiteState.MISSING, byId.getValue(GhostLockPrerequisiteAudit.ID_INDEPENDENT_VERIFICATION).state)
        assertEquals(PrerequisiteState.UNKNOWN, byId.getValue(GhostLockPrerequisiteAudit.ID_KERNELSU_MANAGER).state)

        val missingIds = GhostLockPrerequisiteAudit.blockingMissing(audit).map { it.id }.toSet()
        assertEquals(
            setOf(
                GhostLockPrerequisiteAudit.ID_PAYLOAD_ARTIFACT,
                GhostLockPrerequisiteAudit.ID_SU_HELPER,
                GhostLockPrerequisiteAudit.ID_KERNELSU_MODULE,
                GhostLockPrerequisiteAudit.ID_KERNELSU_MANAGER,
                GhostLockPrerequisiteAudit.ID_INDEPENDENT_VERIFICATION,
            ),
            missingIds,
        )
    }

    @Test
    fun auditOnXxVariantSatisfiesRegionalPrerequisiteAndExplainsDifference() {
        val device = xxDevice()
        val report = engine.evaluate(device)
        val candidate = discovery.all().first()

        val audit = GhostLockPrerequisiteAudit.evaluate(device, report, candidate, shizukuReady)
        val regional = audit.first { it.id == GhostLockPrerequisiteAudit.ID_REGIONAL_PRODUCT }

        assertEquals(PrerequisiteState.SATISFIED, regional.state)
        assertTrue(regional.detail.contains("a52sxqxx"))
        assertTrue(regional.detail.contains("XX"))
        assertTrue(regional.detail.contains("same firmware build"))
    }

    @Test
    fun auditOnUnknownRegionalProductMarksRegionalPrerequisiteMissing() {
        val device = xxDevice().copy(
            product = "a52sxqz3",
            fingerprint = "samsung/a52sxqz3/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys",
        )
        val report = engine.evaluate(device)

        val audit = GhostLockPrerequisiteAudit.evaluate(device, report, discovery.all().first(), shizukuReady)
        val regional = audit.first { it.id == GhostLockPrerequisiteAudit.ID_REGIONAL_PRODUCT }

        assertEquals(PrerequisiteState.MISSING, regional.state)
        assertTrue(GhostLockPrerequisiteAudit.blockingMissing(audit).any { it.id == GhostLockPrerequisiteAudit.ID_REGIONAL_PRODUCT })
    }

    @Test
    fun auditOnWrongKernelMarksKernelAndIdentityMissing() {
        val device = eeaDevice().copy(kernelVersion = "5.4.254-qgki-00000000-abA528BXXSBGYH1")
        val report = engine.evaluate(device)

        val audit = GhostLockPrerequisiteAudit.evaluate(device, report, discovery.all().first(), shizukuReady)
        val kernel = audit.first { it.id == GhostLockPrerequisiteAudit.ID_KERNEL_RELEASE }
        val identity = audit.first { it.id == GhostLockPrerequisiteAudit.ID_DEVICE_IDENTITY }

        assertEquals(PrerequisiteState.MISSING, kernel.state)
        assertEquals(PrerequisiteState.MISSING, identity.state)
        assertTrue(kernel.detail.contains("does not match"))
    }

    @Test
    fun auditReportsMissingDeviceSnapshotWhenNoScanRan() {
        val audit = GhostLockPrerequisiteAudit.evaluate(null, null, null)

        assertEquals(1, audit.size)
        assertEquals(GhostLockPrerequisiteAudit.ID_DEVICE_IDENTITY, audit.first().id)
        assertEquals(PrerequisiteState.MISSING, audit.first().state)
    }

    @Test
    fun describeMissingNamesEveryBlockingGap() {
        val device = eeaDevice()
        val report = engine.evaluate(device)

        val text = GhostLockPrerequisiteAudit.describeMissing(
            GhostLockPrerequisiteAudit.evaluate(device, report, discovery.all().first(), shizukuReady),
        )

        assertTrue(text.contains("Missing prerequisites (5)"))
        assertTrue(text.contains("Exploit payload artifact"))
        assertTrue(text.contains("Root helper (su daemon)"))
        assertTrue(text.contains("KernelSU module for qgki-5.4"))
        assertTrue(text.contains("KernelSU manager app"))
        assertTrue(text.contains("Independent hardware verification"))
        assertFalse(text.contains("Device identity:"))
        assertFalse(text.contains("Kernel release:"))
    }

    @Test
    fun onlyIndependentVerificationClearsWhenBackendIsMarkedVerified() {
        val device = eeaDevice()
        val report = engine.evaluate(device)
        val verified = discovery.all().first().copy(verified = true)

        val audit = GhostLockPrerequisiteAudit.evaluate(device, report, verified, shizukuReady)
        val verification = audit.first { it.id == GhostLockPrerequisiteAudit.ID_INDEPENDENT_VERIFICATION }

        assertEquals(PrerequisiteState.SATISFIED, verification.state)
        // Packaging gaps remain: verification alone does not package the artifacts.
        assertTrue(GhostLockPrerequisiteAudit.blockingMissing(audit).any { it.id == GhostLockPrerequisiteAudit.ID_PAYLOAD_ARTIFACT })
    }

    @Test
    fun shizukuIsNotTreatedAsRootOrAsVerifiedBackend() {
        val device = eeaDevice()
        val report = engine.evaluate(device)
        val audit = GhostLockPrerequisiteAudit.evaluate(device, report, discovery.all().first(), shizukuReady)
        val provider = audit.first { it.id == GhostLockPrerequisiteAudit.ID_EXECUTION_PROVIDER }

        assertTrue(provider.detail.contains("not root"))
        assertEquals(PrerequisiteState.MISSING, audit.first { it.id == GhostLockPrerequisiteAudit.ID_INDEPENDENT_VERIFICATION }.state)
        assertFalse(provider.blocking)
    }
}
