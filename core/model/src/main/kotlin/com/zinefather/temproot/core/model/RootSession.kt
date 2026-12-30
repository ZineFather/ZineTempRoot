package com.zinefather.temproot.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SessionState {
    /** No session has been requested in this stored record. */
    IDLE,

    /** A request was sent to an attached backend and no result is stored yet. */
    REQUESTED,

    /** The app process passed independent kernel-exported checks. */
    ACTIVE_VERIFIED,

    /** The user ended the session. */
    ENDED,

    /** The request failed, or independent verification failed. */
    FAILED,

    /** A saved active session is no longer valid, for example after a reboot. */
    EXPIRED,
}

@Serializable
enum class SessionEndReason {
    USER_ENDED,
    REBOOT_DETECTED,
    VERIFICATION_FAILED,
    PROVIDER_ERROR,
    BOOT_ID_UNAVAILABLE,
}

/**
 * Result of reading kernel-exported process state. It is never built from a
 * backend's success message.
 */
@Serializable
data class RootVerification(
    val checkedAtEpochMs: Long,
    val uid: Int?,
    val effectiveUid: Int?,
    val hasDacOverride: Boolean,
    val capabilitiesHex: String?,
    val selinuxContext: String?,
    val verified: Boolean,
    val reasons: List<String>,
    val source: String = "procfs",
)

@Serializable
data class RootSession(
    val id: String,
    val providerId: String,
    val state: SessionState,
    val startedAtEpochMs: Long,
    val bootId: String,
    val endedAtEpochMs: Long? = null,
    val endReason: SessionEndReason? = null,
    val verification: RootVerification? = null,
    val detail: String? = null,
) {
    val isOpen: Boolean
        get() = state == SessionState.REQUESTED || state == SessionState.ACTIVE_VERIFIED

    val isActiveVerified: Boolean
        get() = state == SessionState.ACTIVE_VERIFIED
}
