package com.zinefather.temproot.core.session

import com.zinefather.temproot.core.model.LogCategory
import com.zinefather.temproot.core.model.LogEntry
import com.zinefather.temproot.core.model.LogLevel
import com.zinefather.temproot.core.model.RootVerification
import com.zinefather.temproot.core.model.SessionEndReason
import com.zinefather.temproot.core.model.SessionState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun rootProof(
    verified: Boolean,
    uid: Int? = if (verified) 0 else 10123,
    reasons: List<String> = if (verified) emptyList() else listOf("The app process is not running as uid 0."),
) = RootVerification(
    checkedAtEpochMs = 900L,
    uid = uid,
    effectiveUid = uid,
    hasDacOverride = verified,
    capabilitiesHex = if (verified) "000001ffffffffff" else "0000000000000000",
    selinuxContext = if (verified) "u:r:kernel:s0" else "u:r:untrusted_app:s0",
    verified = verified,
    reasons = reasons,
)

class SessionControllerTest {

    private class MutableClock(var now: Long = 1_000L) : EpochClock {
        override fun now(): Long = now++
    }

    private class InMemorySessionStore(var saved: PersistedSessionState? = null) : SessionStore {
        var saveCount: Int = 0
        override suspend fun load(): PersistedSessionState? = saved
        override suspend fun save(state: PersistedSessionState) {
            saved = state
            saveCount++
        }
    }

    private class InMemoryLogStore : LogStore {
        var entries: List<LogEntry> = emptyList()
        override suspend fun load(): List<LogEntry> = entries
        override suspend fun save(entries: List<LogEntry>) {
            this.entries = entries
        }
    }

    private class FakeBootId(var value: String?) : BootIdProvider {
        override suspend fun currentBootId(): String? = value
    }

    private class FakeVerifier(var result: RootVerification) : RootVerifier {
        var calls: Int = 0
        override suspend fun verify(): RootVerification {
            calls++
            return result
        }
    }

    private class FakeProvider(
        var attached: Boolean = false,
        var result: ProviderResult = ProviderResult.Success("claimed"),
        var endFails: Boolean = false,
    ) : RootProvider {
        var requestCount: Int = 0
        var endCount: Int = 0
        override val displayName: String = "Fake research backend"

        override suspend fun availability(): ProviderAvailability = ProviderAvailability(
            attached = attached,
            providerId = if (attached) "fake" else "none",
            displayName = if (attached) displayName else "No backend attached",
            reason = if (attached) "Fake backend attached for tests." else "No backend attached for tests.",
        )

        override suspend fun requestRoot(bootId: String): ProviderResult {
            requestCount++
            return result
        }

        override suspend fun endRoot() {
            endCount++
            if (endFails) error("fake stop failure")
        }
    }

    private class Fixture(
        attached: Boolean = false,
        bootId: String? = "boot-1",
        providerResult: ProviderResult = ProviderResult.Success("claimed"),
        verification: RootVerification = rootProof(verified = false),
        val clock: MutableClock = MutableClock(),
        val store: InMemorySessionStore = InMemorySessionStore(),
        logStore: InMemoryLogStore = InMemoryLogStore(),
    ) {
        val provider = FakeProvider(attached, providerResult)
        val verifier = FakeVerifier(verification)
        val bootIds = FakeBootId(bootId)
        val log = SessionLog(logStore, clock)
        val controller = SessionController(
            provider = provider,
            verifier = verifier,
            bootIds = bootIds,
            store = store,
            log = log,
            clock = clock,
            idGenerator = { "session-test-id" },
        )

        suspend fun start(): Fixture {
            log.load()
            controller.initialize()
            return this
        }
    }

    @Test
    fun defaultProviderIsUnavailable() = runBlocking {
        val provider = UnavailableRootProvider()
        val availability = provider.availability()
        assertFalse(availability.attached)
        assertEquals("none", availability.providerId)
        assertTrue(provider.requestRoot("boot-1") is ProviderResult.Failure)
    }

    @Test
    fun requestIsBlockedInDiagnosticModeBeforeBackendCall() = runBlocking {
        val fixture = Fixture(attached = true).start()

        val result = fixture.controller.requestSession(confirmed = true)

        assertTrue(result is SessionActionResult.Blocked)
        assertEquals(0, fixture.provider.requestCount)
        assertEquals(SessionState.IDLE, fixture.controller.state.value.session?.state ?: SessionState.IDLE)
    }

    @Test
    fun missingConfirmationIsRejectedInControllerEvenWhenBackendIsAttached() = runBlocking {
        val fixture = Fixture(attached = true).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)

        val result = fixture.controller.requestSession(confirmed = false)

        assertEquals(SessionActionResult.ConfirmationRequired, result)
        assertEquals(0, fixture.provider.requestCount)
        assertNull(fixture.controller.state.value.session)
        assertTrue(fixture.log.entries.value.any { it.level == LogLevel.SECURITY && it.category == LogCategory.SECURITY })
    }

    @Test
    fun noBackendRefusesRequestWithoutCreatingSession() = runBlocking {
        val fixture = Fixture(attached = false).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)

        val result = fixture.controller.requestSession(confirmed = true)

        assertTrue(result is SessionActionResult.Blocked)
        assertEquals(0, fixture.provider.requestCount)
        assertNull(fixture.controller.state.value.session)
        assertTrue(fixture.log.entries.value.any { it.message.contains("no research backend is attached") })
    }

    @Test
    fun backendSuccessWithoutIndependentVerificationIsMarkedFailed() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = false)).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)

        val result = fixture.controller.requestSession(confirmed = true)

        assertTrue(result is SessionActionResult.Failed)
        val session = fixture.controller.state.value.session
        assertNotNull(session)
        assertEquals(SessionState.FAILED, session!!.state)
        assertFalse(session.state == SessionState.ACTIVE_VERIFIED)
        assertEquals(SessionEndReason.VERIFICATION_FAILED, session.endReason)
        assertFalse(fixture.controller.state.value.lastVerification!!.verified)
        assertTrue(fixture.log.entries.value.any { it.message.contains("does not accept") || it.message.contains("does not report root") || it.message.contains("Independent verification failed") })
    }

    @Test
    fun verifiedSessionRequiresBothBackendSuccessAndIndependentProof() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)

        val result = fixture.controller.requestSession(confirmed = true)

        assertTrue(result is SessionActionResult.Completed)
        val session = fixture.controller.state.value.session!!
        assertEquals(SessionState.ACTIVE_VERIFIED, session.state)
        assertTrue(session.isOpen)
        assertTrue(session.verification!!.verified)
        assertEquals("boot-1", session.bootId)
        assertEquals("fake", session.providerId)
        assertEquals(1, fixture.provider.requestCount)
        assertEquals(SessionState.ACTIVE_VERIFIED, fixture.store.saved?.session?.state)
    }

    @Test
    fun rebootDetectedFromChangedBootIdMarksSavedSessionExpired() = runBlocking {
        val first = Fixture(attached = true, verification = rootProof(verified = true)).start()
        first.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        first.controller.requestSession(confirmed = true)
        assertEquals(SessionState.ACTIVE_VERIFIED, first.controller.state.value.session?.state)

        val second = Fixture(
            attached = true,
            bootId = "boot-2",
            verification = rootProof(verified = true),
            store = first.store,
            logStore = InMemoryLogStore(),
        ).start()

        val session = second.controller.state.value.session!!
        assertEquals(SessionState.EXPIRED, session.state)
        assertEquals(SessionEndReason.REBOOT_DETECTED, session.endReason)
        assertFalse(session.isOpen)
        assertEquals(0, second.provider.requestCount)
        assertTrue(second.log.entries.value.any { it.message.contains("expired") && it.message.contains("boot ID") })
    }

    @Test
    fun unavailableBootIdMarksSavedSessionExpired() = runBlocking {
        val first = Fixture(attached = true, verification = rootProof(verified = true)).start()
        first.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        first.controller.requestSession(confirmed = true)

        val second = Fixture(
            attached = true,
            bootId = null,
            verification = rootProof(verified = true),
            store = first.store,
        ).start()

        val session = second.controller.state.value.session!!
        assertEquals(SessionState.EXPIRED, session.state)
        assertEquals(SessionEndReason.REBOOT_DETECTED, session.endReason)
        assertFalse(second.controller.state.value.bootIdTracked)
    }

    @Test
    fun restoredSessionNeedsIndependentProofInSameBoot() = runBlocking {
        val first = Fixture(attached = true, verification = rootProof(verified = true)).start()
        first.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        first.controller.requestSession(confirmed = true)

        val second = Fixture(
            attached = true,
            bootId = "boot-1",
            verification = rootProof(verified = false),
            store = first.store,
        ).start()

        val session = second.controller.state.value.session!!
        assertEquals(SessionState.FAILED, session.state)
        assertEquals(SessionEndReason.VERIFICATION_FAILED, session.endReason)
        assertEquals(1, second.verifier.calls)
        assertFalse(session.isOpen)
    }

    @Test
    fun activeSessionThatLosesVerificationIsMarkedFailed() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        fixture.controller.requestSession(confirmed = true)
        fixture.verifier.result = rootProof(verified = false)

        val check = fixture.controller.checkRootAvailability()

        assertFalse(check.verified)
        assertEquals(SessionState.FAILED, fixture.controller.state.value.session?.state)
        assertEquals(SessionEndReason.VERIFICATION_FAILED, fixture.controller.state.value.session?.endReason)
        assertFalse(fixture.controller.state.value.session!!.isOpen)
    }

    @Test
    fun availabilityCheckAloneNeverCreatesSession() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()

        val check = fixture.controller.checkRootAvailability()

        assertTrue(check.verified)
        assertNull(fixture.controller.state.value.session)
        assertTrue(fixture.controller.state.value.lastVerification!!.verified)
        assertFalse(fixture.controller.state.value.hasOpenSession)
    }

    @Test
    fun endSessionRequiresConfirmationAndCallsBackendOnlyAfterIt() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        fixture.controller.requestSession(confirmed = true)

        val rejected = fixture.controller.endSession(confirmed = false)
        assertEquals(SessionActionResult.ConfirmationRequired, rejected)
        assertEquals(0, fixture.provider.endCount)
        assertEquals(SessionState.ACTIVE_VERIFIED, fixture.controller.state.value.session?.state)

        val ended = fixture.controller.endSession(confirmed = true)
        assertTrue(ended is SessionActionResult.Completed)
        assertEquals(1, fixture.provider.endCount)
        assertEquals(SessionState.ENDED, fixture.controller.state.value.session?.state)
        assertEquals(SessionEndReason.USER_ENDED, fixture.controller.state.value.session?.endReason)
        assertFalse(fixture.controller.state.value.session!!.isOpen)
    }

    @Test
    fun bootIdUnavailableBlocksNewRequestEvenWithBackendAttached() = runBlocking {
        val fixture = Fixture(attached = true, bootId = null).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)

        val result = fixture.controller.requestSession(confirmed = true)

        assertTrue(result is SessionActionResult.Failed)
        assertEquals(0, fixture.provider.requestCount)
        assertNull(fixture.controller.state.value.session)
    }

    @Test
    fun disablingDiagnosticModeNeedsConfirmationAndIsPersisted() = runBlocking {
        val fixture = Fixture(attached = false).start()

        val rejected = fixture.controller.setDiagnosticOnly(enabled = false, confirmed = false)
        assertEquals(SessionActionResult.ConfirmationRequired, rejected)
        assertTrue(fixture.controller.state.value.diagnosticOnly)

        val accepted = fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        assertTrue(accepted is SessionActionResult.Completed)
        assertFalse(fixture.controller.state.value.diagnosticOnly)
        assertEquals(false, fixture.store.saved?.diagnosticOnly)

        val restarted = Fixture(
            attached = false,
            store = fixture.store,
        ).start()
        assertFalse(restarted.controller.state.value.diagnosticOnly)
    }

    @Test
    fun monitoringKeepsVerifiedSessionActiveWhenRootPersists() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        fixture.controller.requestSession(confirmed = true)
        val callsAfterRequest = fixture.verifier.calls

        fixture.controller.monitorSession()

        val session = fixture.controller.state.value.session!!
        assertEquals(SessionState.ACTIVE_VERIFIED, session.state)
        assertTrue(session.isOpen)
        assertEquals(callsAfterRequest + 1, fixture.verifier.calls)
    }

    @Test
    fun monitoringExpiresOpenSessionWhenBootIdChanges() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        fixture.controller.requestSession(confirmed = true)
        fixture.bootIds.value = "boot-2"

        fixture.controller.monitorSession()

        val session = fixture.controller.state.value.session!!
        assertEquals(SessionState.EXPIRED, session.state)
        assertEquals(SessionEndReason.REBOOT_DETECTED, session.endReason)
        assertFalse(session.isOpen)
        assertEquals("boot-2", fixture.controller.state.value.bootId)
        assertTrue(fixture.log.entries.value.any { it.message.contains("expired") && it.message.contains("boot ID") })
    }

    @Test
    fun monitoringExpiresOpenSessionWhenBootIdBecomesUnavailable() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        fixture.controller.requestSession(confirmed = true)
        fixture.bootIds.value = null

        fixture.controller.monitorSession()

        val session = fixture.controller.state.value.session!!
        assertEquals(SessionState.EXPIRED, session.state)
        assertFalse(fixture.controller.state.value.bootIdTracked)
    }

    @Test
    fun monitoringMarksActiveSessionFailedWhenVerificationIsLost() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        fixture.controller.requestSession(confirmed = true)
        fixture.verifier.result = rootProof(verified = false)

        fixture.controller.monitorSession()

        val session = fixture.controller.state.value.session!!
        assertEquals(SessionState.FAILED, session.state)
        assertEquals(SessionEndReason.VERIFICATION_FAILED, session.endReason)
        assertFalse(session.isOpen)
        assertFalse(fixture.controller.state.value.lastVerification!!.verified)
        assertEquals(SessionState.FAILED, fixture.store.saved?.session?.state)
    }

    @Test
    fun monitoringDoesNothingWithoutAnOpenSession() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()
        val callsBefore = fixture.verifier.calls

        fixture.controller.monitorSession()

        assertNull(fixture.controller.state.value.session)
        assertEquals(callsBefore, fixture.verifier.calls)
    }

    @Test
    fun sessionStateCannotChangeDiagnosticModeWhileOpen() = runBlocking {
        val fixture = Fixture(attached = true, verification = rootProof(verified = true)).start()
        fixture.controller.setDiagnosticOnly(enabled = false, confirmed = true)
        fixture.controller.requestSession(confirmed = true)

        val result = fixture.controller.setDiagnosticOnly(enabled = true, confirmed = true)

        assertTrue(result is SessionActionResult.Blocked)
        assertFalse(fixture.controller.state.value.diagnosticOnly)
    }
}
