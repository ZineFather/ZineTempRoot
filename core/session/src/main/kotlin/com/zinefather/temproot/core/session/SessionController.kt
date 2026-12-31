package com.zinefather.temproot.core.session

import com.zinefather.temproot.core.model.LogCategory
import com.zinefather.temproot.core.model.LogLevel
import com.zinefather.temproot.core.model.RootSession
import com.zinefather.temproot.core.model.RootVerification
import com.zinefather.temproot.core.model.SessionEndReason
import com.zinefather.temproot.core.model.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

data class SessionSnapshot(
    val initialized: Boolean = false,
    val session: RootSession? = null,
    val diagnosticOnly: Boolean = true,
    val bootId: String? = null,
    val bootIdTracked: Boolean = false,
    val availability: ProviderAvailability = ProviderAvailability(
        attached = false,
        providerId = "none",
        displayName = "No backend attached",
        reason = "No exploit code or root backend is bundled in ZineTempRoot 0.1.0.",
    ),
    val lastVerification: RootVerification? = null,
    val busy: Boolean = false,
) {
    val hasOpenSession: Boolean
        get() = session?.isOpen == true
}

sealed interface SessionActionResult {
    data object ConfirmationRequired : SessionActionResult
    data class Completed(val message: String) : SessionActionResult
    data class Blocked(val message: String) : SessionActionResult
    data class Failed(val message: String) : SessionActionResult
}

/**
 * Owns root session state, confirmation gates, reboot expiry and independent
 * verification. The controller never trusts a backend's success message.
 */
class SessionController(
    private val provider: RootProvider,
    private val verifier: RootVerifier,
    private val bootIds: BootIdProvider,
    private val store: SessionStore,
    private val log: SessionLog,
    private val clock: EpochClock = SystemEpochClock,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow(SessionSnapshot())
    val state: StateFlow<SessionSnapshot> = _state.asStateFlow()

    suspend fun initialize() {
        mutex.withLock {
            val loaded = runCatching { store.load() }.getOrNull()
            val currentBoot = runCatching { bootIds.currentBootId() }.getOrNull()
            val diagnosticOnly = loaded?.diagnosticOnly ?: true
            val storedBootId = loaded?.bootId
            var session = loaded?.session

            if (session != null && session.isOpen) {
                val bootChanged = storedBootId == null || currentBoot == null || storedBootId != currentBoot
                session = when {
                    bootChanged -> {
                        log.append(
                            LogLevel.WARN,
                            LogCategory.SESSION,
                            "Saved root session expired: the kernel boot ID changed or is unavailable.",
                        )
                        session.copy(
                            state = SessionState.EXPIRED,
                            endedAtEpochMs = clock.now(),
                            endReason = SessionEndReason.REBOOT_DETECTED,
                            detail = "The kernel boot ID changed or is unavailable. Root from a previous boot is not valid. Nothing was done to restore it.",
                        )
                    }

                    session.state == SessionState.REQUESTED -> {
                        log.append(
                            LogLevel.WARN,
                            LogCategory.SESSION,
                            "A pending request was found after app restart. The result is unknown; the session was marked failed.",
                        )
                        session.copy(
                            state = SessionState.FAILED,
                            endedAtEpochMs = clock.now(),
                            endReason = SessionEndReason.PROVIDER_ERROR,
                            detail = "The app restarted while a request was pending. The result is unknown and is not reported as active.",
                        )
                    }

                    else -> {
                        val verification = safeVerify()
                        if (verification.verified) {
                            log.append(
                                LogLevel.INFO,
                                LogCategory.VERIFICATION,
                                "Restored session still passes independent procfs verification.",
                            )
                            session.copy(
                                verification = verification,
                                detail = "Restored session still passes independent procfs verification.",
                            )
                        } else {
                            log.append(
                                LogLevel.ERROR,
                                LogCategory.VERIFICATION,
                                "Restored session failed independent verification and was marked failed.",
                            )
                            session.copy(
                                state = SessionState.FAILED,
                                endedAtEpochMs = clock.now(),
                                endReason = SessionEndReason.VERIFICATION_FAILED,
                                verification = verification,
                                detail = "The restored session no longer passes independent verification. It is not reported as active.",
                            )
                        }
                    }
                }
            }

            val persistedBootId = currentBoot ?: session?.bootId ?: storedBootId
            saveState(session, diagnosticOnly, persistedBootId)

            val availability = currentAvailability()
            val lastVerification = session?.verification?.takeIf {
                session.state == SessionState.ACTIVE_VERIFIED ||
                    session.endReason == SessionEndReason.VERIFICATION_FAILED
            }

            _state.value = SessionSnapshot(
                initialized = true,
                session = session,
                diagnosticOnly = diagnosticOnly,
                bootId = currentBoot,
                bootIdTracked = currentBoot != null,
                availability = availability,
                lastVerification = lastVerification,
                busy = false,
            )

            log.append(
                LogLevel.INFO,
                LogCategory.SESSION,
                "Session manager initialized. Diagnostic-only mode: ${if (diagnosticOnly) "on" else "off"}. " +
                    "Root backend: ${if (availability.attached) availability.providerId else "not attached"}.",
            )
        }
    }

    suspend fun refreshBackend() = mutex.withLock {
        val availability = currentAvailability()
        _state.value = _state.value.copy(availability = availability)
    }

    suspend fun checkRootAvailability(): RootVerification = mutex.withLock {
        _state.value = _state.value.copy(busy = true)
        val verification = safeVerify()
        val snapshot = _state.value
        var session = snapshot.session

        if (session != null && session.state == SessionState.ACTIVE_VERIFIED) {
            session = if (verification.verified) {
                session.copy(
                    verification = verification,
                    detail = "The active session still passes independent procfs verification.",
                )
            } else {
                log.append(
                    LogLevel.ERROR,
                    LogCategory.VERIFICATION,
                    "The active session lost independent verification and was marked failed.",
                )
                session.copy(
                    state = SessionState.FAILED,
                    endedAtEpochMs = clock.now(),
                    endReason = SessionEndReason.VERIFICATION_FAILED,
                    verification = verification,
                    detail = "Root is no longer verified in the app process. The session is not active.",
                )
            }
            saveState(session, snapshot.diagnosticOnly, snapshot.bootId)
        }

        _state.value = _state.value.copy(
            session = session,
            lastVerification = verification,
            busy = false,
        )

        if (verification.verified) {
            val suffix = if (session?.state == SessionState.ACTIVE_VERIFIED) {
                "The active session remains verified."
            } else {
                "No session was created by this check."
            }
            log.append(
                LogLevel.INFO,
                LogCategory.VERIFICATION,
                "Root availability check: uid=0 and CAP_DAC_OVERRIDE are effective in the app process. $suffix",
            )
        } else {
            log.append(
                LogLevel.INFO,
                LogCategory.VERIFICATION,
                "Root availability check: the app process is not root (uid=${verification.uid ?: "unknown"}). No session was created.",
            )
        }
        verification
    }

    /**
     * Periodic check while the app is running. It expires an open session when
     * the kernel boot ID changes or becomes unreadable, and marks an active
     * session failed when independent verification is lost. It never creates a
     * session and never calls the backend.
     */
    suspend fun monitorSession() {
        mutex.withLock {
            val snapshot = _state.value
            if (!snapshot.initialized || snapshot.busy) return@withLock
            val session = snapshot.session ?: return@withLock
            if (!session.isOpen) return@withLock

            val currentBoot = runCatching { bootIds.currentBootId() }.getOrNull()
            if (currentBoot == null || currentBoot != session.bootId) {
                log.append(
                    LogLevel.WARN,
                    LogCategory.SESSION,
                    "Open root session expired: the kernel boot ID changed or is unavailable.",
                )
                val expired = session.copy(
                    state = SessionState.EXPIRED,
                    endedAtEpochMs = clock.now(),
                    endReason = SessionEndReason.REBOOT_DETECTED,
                    detail = "The kernel boot ID changed or is unavailable. Root from the previous boot is not valid. Nothing was done to restore it.",
                )
                saveState(expired, snapshot.diagnosticOnly, currentBoot ?: session.bootId)
                _state.value = snapshot.copy(
                    session = expired,
                    bootId = currentBoot,
                    bootIdTracked = currentBoot != null,
                )
                return@withLock
            }

            if (session.state != SessionState.ACTIVE_VERIFIED) return@withLock

            val verification = safeVerify()
            if (verification.verified) return@withLock

            log.append(
                LogLevel.ERROR,
                LogCategory.VERIFICATION,
                "The active session lost independent verification during monitoring and was marked failed.",
            )
            val failed = session.copy(
                state = SessionState.FAILED,
                endedAtEpochMs = clock.now(),
                endReason = SessionEndReason.VERIFICATION_FAILED,
                verification = verification,
                detail = "Root is no longer verified in the app process. The session is not active.",
            )
            saveState(failed, snapshot.diagnosticOnly, currentBoot)
            _state.value = snapshot.copy(session = failed, lastVerification = verification)
        }
    }

    suspend fun requestSession(confirmed: Boolean): SessionActionResult {
        if (!confirmed) {
            log.append(
                LogLevel.SECURITY,
                LogCategory.SECURITY,
                "Root request rejected before any backend call: explicit confirmation was not given.",
            )
            return SessionActionResult.ConfirmationRequired
        }

        return mutex.withLock {
            val snapshot = _state.value
            if (!snapshot.initialized) return@withLock SessionActionResult.Failed("The session manager is not ready.")
            if (snapshot.busy) return@withLock SessionActionResult.Blocked("Another session action is running.")
            if (snapshot.diagnosticOnly) {
                log.append(
                    LogLevel.WARN,
                    LogCategory.SECURITY,
                    "Root request blocked: diagnostic-only mode is on.",
                )
                return@withLock SessionActionResult.Blocked("Diagnostic-only mode is on. Turn it off first.")
            }

            val availability = currentAvailability()
            _state.value = snapshot.copy(availability = availability)
            if (!availability.attached) {
                log.append(
                    LogLevel.WARN,
                    LogCategory.SESSION,
                    "Root request refused: no research backend is attached. No privileged action ran.",
                )
                return@withLock SessionActionResult.Blocked("No research backend is attached. No privileged action ran.")
            }

            val previous = snapshot.session
            if (previous != null && previous.isOpen) {
                return@withLock SessionActionResult.Blocked("A session is already open. End it first.")
            }

            val bootId = runCatching { bootIds.currentBootId() }.getOrNull()
            if (bootId == null) {
                log.append(
                    LogLevel.ERROR,
                    LogCategory.SECURITY,
                    "Root request blocked: the kernel boot ID is not readable.",
                )
                return@withLock SessionActionResult.Failed(
                    "The kernel boot ID is not readable. Without it, reboot expiry cannot be tracked.",
                )
            }

            _state.value = snapshot.copy(
                availability = availability,
                busy = true,
                bootId = bootId,
                bootIdTracked = true,
            )

            val requested = RootSession(
                id = idGenerator(),
                providerId = availability.providerId,
                state = SessionState.REQUESTED,
                startedAtEpochMs = clock.now(),
                bootId = bootId,
                detail = "Request sent to the attached backend.",
            )
            saveState(requested, snapshot.diagnosticOnly, bootId)
            log.append(
                LogLevel.INFO,
                LogCategory.SESSION,
                "Temporary root request sent to backend '${availability.providerId}' after explicit confirmation.",
            )

            val result = runCatching { provider.requestRoot(bootId) }.getOrElse {
                ProviderResult.Failure("PROVIDER_EXCEPTION", "The backend request failed safely.")
            }

            when (result) {
                is ProviderResult.Failure -> {
                    val failed = requested.copy(
                        state = SessionState.FAILED,
                        endedAtEpochMs = clock.now(),
                        endReason = SessionEndReason.PROVIDER_ERROR,
                        detail = result.message.replace('\n', ' ').take(180),
                    )
                    saveState(failed, snapshot.diagnosticOnly, bootId)
                    log.append(
                        LogLevel.ERROR,
                        LogCategory.SESSION,
                        "The backend reported failure (${result.code.replace('\n', ' ').take(40)}). The session is not active.",
                    )
                    _state.value = _state.value.copy(session = failed, busy = false)
                    SessionActionResult.Failed("The backend request failed. The session is not active.")
                }

                is ProviderResult.Success -> {
                    log.append(
                        LogLevel.INFO,
                        LogCategory.VERIFICATION,
                        "The backend returned success. Running independent verification.",
                    )
                    val verification = safeVerify()
                    if (!verification.verified) {
                        val failed = requested.copy(
                            state = SessionState.FAILED,
                            endedAtEpochMs = clock.now(),
                            endReason = SessionEndReason.VERIFICATION_FAILED,
                            verification = verification,
                            detail = "Independent verification failed. The backend success claim is not accepted.",
                        )
                        saveState(failed, snapshot.diagnosticOnly, bootId)
                        log.append(
                            LogLevel.ERROR,
                            LogCategory.VERIFICATION,
                            "Independent verification failed after a backend success claim. The session was marked failed.",
                        )
                        _state.value = _state.value.copy(
                            session = failed,
                            busy = false,
                            lastVerification = verification,
                        )
                        SessionActionResult.Failed(
                            "Independent verification failed. ZineTempRoot does not report root as active.",
                        )
                    } else {
                        val active = requested.copy(
                            state = SessionState.ACTIVE_VERIFIED,
                            verification = verification,
                            detail = "Root verified in the app process by procfs checks.",
                        )
                        saveState(active, snapshot.diagnosticOnly, bootId)
                        log.append(
                            LogLevel.INFO,
                            LogCategory.VERIFICATION,
                            "Independent verification passed: uid=0 and CAP_DAC_OVERRIDE are effective in the app process. The SELinux context was recorded.",
                        )
                        log.append(
                            LogLevel.INFO,
                            LogCategory.SESSION,
                            "Temporary root session is active and verified. A full reboot ends it.",
                        )
                        _state.value = _state.value.copy(
                            session = active,
                            busy = false,
                            lastVerification = verification,
                        )
                        SessionActionResult.Completed("Temporary root session verified.")
                    }
                }
            }
        }
    }

    suspend fun endSession(confirmed: Boolean): SessionActionResult {
        if (!confirmed) {
            log.append(
                LogLevel.SECURITY,
                LogCategory.SECURITY,
                "End-session request rejected: explicit confirmation was not given.",
            )
            return SessionActionResult.ConfirmationRequired
        }

        return mutex.withLock {
            val snapshot = _state.value
            if (snapshot.busy) return@withLock SessionActionResult.Blocked("Another session action is running.")
            val session = snapshot.session
            if (session == null || !session.isOpen) {
                return@withLock SessionActionResult.Blocked("There is no open session to end.")
            }

            _state.value = snapshot.copy(busy = true)
            val backendFailed = runCatching { provider.endRoot() }.isFailure
            val ended = session.copy(
                state = SessionState.ENDED,
                endedAtEpochMs = clock.now(),
                endReason = SessionEndReason.USER_ENDED,
                detail = if (backendFailed) {
                    "Session ended in the app. The backend did not confirm the stop request."
                } else {
                    "Session ended by the user. No persistent change was requested."
                },
            )
            saveState(ended, snapshot.diagnosticOnly, snapshot.bootId)

            if (backendFailed) {
                log.append(
                    LogLevel.WARN,
                    LogCategory.SESSION,
                    "The backend did not confirm the stop request. The session is marked ended in the app. Reboot to clear any remaining kernel state.",
                )
                _state.value = _state.value.copy(session = ended, busy = false)
                SessionActionResult.Completed(
                    "Session marked ended, but the backend did not confirm the stop. Reboot to clear any remaining state.",
                )
            } else {
                log.append(
                    LogLevel.INFO,
                    LogCategory.SESSION,
                    "The root session was ended by the user. No persistent partition change was requested.",
                )
                _state.value = _state.value.copy(session = ended, busy = false)
                SessionActionResult.Completed("Root session ended.")
            }
        }
    }

    suspend fun setDiagnosticOnly(
        enabled: Boolean,
        confirmed: Boolean = true,
    ): SessionActionResult = mutex.withLock {
        val snapshot = _state.value
        if (!snapshot.initialized) return@withLock SessionActionResult.Failed("The session manager is not ready.")
        if (snapshot.busy) return@withLock SessionActionResult.Blocked("Another session action is running.")
        if (snapshot.diagnosticOnly == enabled) {
            return@withLock SessionActionResult.Completed(
                if (enabled) "Diagnostic-only mode is already on." else "Diagnostic-only mode is already off.",
            )
        }
        if (!enabled && !confirmed) {
            log.append(
                LogLevel.INFO,
                LogCategory.SECURITY,
                "Turning off diagnostic-only mode requires explicit confirmation.",
            )
            return@withLock SessionActionResult.ConfirmationRequired
        }
        if (snapshot.session?.isOpen == true) {
            return@withLock SessionActionResult.Blocked(
                "End the open session before you change diagnostic-only mode.",
            )
        }

        saveState(snapshot.session, enabled, snapshot.bootId)
        _state.value = snapshot.copy(diagnosticOnly = enabled)

        if (enabled) {
            log.append(
                LogLevel.INFO,
                LogCategory.SECURITY,
                "Diagnostic-only mode is on. New root requests are blocked.",
            )
            SessionActionResult.Completed("Diagnostic-only mode is on.")
        } else {
            log.append(
                LogLevel.WARN,
                LogCategory.SECURITY,
                "Diagnostic-only mode is off after explicit confirmation. No backend is bundled; root still needs an attached backend and a separate confirmation.",
            )
            SessionActionResult.Completed(
                "Diagnostic-only mode is off. No backend is attached; nothing can run.",
            )
        }
    }

    private suspend fun safeVerify(): RootVerification =
        runCatching { verifier.verify() }.getOrElse {
            RootVerification(
                checkedAtEpochMs = clock.now(),
                uid = null,
                effectiveUid = null,
                hasDacOverride = false,
                capabilitiesHex = null,
                selinuxContext = null,
                verified = false,
                reasons = listOf("The independent verifier could not complete."),
                source = "procfs",
            )
        }

    private suspend fun currentAvailability(): ProviderAvailability =
        runCatching { provider.availability() }.getOrElse {
            ProviderAvailability(
                attached = false,
                providerId = "unavailable",
                displayName = provider.displayName,
                reason = "The backend availability check failed safely.",
            )
        }

    private suspend fun saveState(session: RootSession?, diagnosticOnly: Boolean, bootId: String?) {
        runCatching {
            store.save(
                PersistedSessionState(
                    bootId = bootId,
                    session = session,
                    diagnosticOnly = diagnosticOnly,
                ),
            )
        }.onFailure {
            log.append(LogLevel.WARN, LogCategory.SESSION, "Session state could not be saved.")
        }
    }
}
