package com.zinefather.temproot.ui

import com.zinefather.temproot.core.model.LogLevel
import com.zinefather.temproot.core.session.SessionSnapshot
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC)
private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d, HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC)
private val fullDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC)

fun formatUtcTime(epochMs: Long): String = timeFormatter.format(Instant.ofEpochMilli(epochMs))

fun formatUtcShort(epochMs: Long): String = shortDateFormatter.format(Instant.ofEpochMilli(epochMs))

fun formatUtcFull(epochMs: Long): String = fullDateFormatter.format(Instant.ofEpochMilli(epochMs))

fun shortBootId(bootId: String?): String =
    bootId?.takeIf { it.isNotBlank() }?.let { "${it.take(8)}…" } ?: "Not readable"

fun logLevelLabel(level: LogLevel): String = when (level) {
    LogLevel.INFO -> "INFO"
    LogLevel.WARN -> "WARN"
    LogLevel.ERROR -> "ERROR"
    LogLevel.SECURITY -> "SECURITY"
}

/** One-line status used on the overview card and the session hero. */
data class SessionHeadline(
    val pill: String,
    val title: String,
    val body: String,
    val tone: String,
)

fun sessionHeadline(session: SessionSnapshot): SessionHeadline {
    val stored = session.session
    return when (stored?.state) {
        null, com.zinefather.temproot.core.model.SessionState.IDLE -> SessionHeadline(
            pill = "NO SESSION",
            title = "No active root",
            body = if (session.diagnosticOnly) {
                "Diagnostic-only mode is on. No exploit can run."
            } else {
                "No backend is attached in this build. Nothing can run."
            },
            tone = "neutral",
        )

        com.zinefather.temproot.core.model.SessionState.REQUESTED -> SessionHeadline(
            pill = "REQUESTING",
            title = "Request in progress",
            body = "Waiting for the attached backend and independent verification.",
            tone = "info",
        )

        com.zinefather.temproot.core.model.SessionState.ACTIVE_VERIFIED -> SessionHeadline(
            pill = "VERIFIED ROOT",
            title = "Temporary root is active",
            body = "Independent procfs checks passed. A full reboot ends the session.",
            tone = "positive",
        )

        com.zinefather.temproot.core.model.SessionState.ENDED -> SessionHeadline(
            pill = "ENDED",
            title = "Session ended",
            body = stored.endedAtEpochMs?.let { "Ended by the user at ${formatUtcShort(it)}." }
                ?: "The session is no longer active.",
            tone = "neutral",
        )

        com.zinefather.temproot.core.model.SessionState.EXPIRED -> SessionHeadline(
            pill = "EXPIRED",
            title = "Expired after reboot",
            body = "The kernel boot ID changed. Root from the previous boot is not valid and is not restored.",
            tone = "warning",
        )

        com.zinefather.temproot.core.model.SessionState.FAILED -> {
            if (stored.endReason == com.zinefather.temproot.core.model.SessionEndReason.VERIFICATION_FAILED) {
                SessionHeadline(
                    pill = "NOT ACTIVE",
                    title = "Verification failed",
                    body = "A backend claim is not proof. Independent verification did not pass, so no root is reported.",
                    tone = "danger",
                )
            } else {
                SessionHeadline(
                    pill = "FAILED",
                    title = "Request failed",
                    body = "The request did not complete. No root session is active.",
                    tone = "danger",
                )
            }
        }
    }
}
