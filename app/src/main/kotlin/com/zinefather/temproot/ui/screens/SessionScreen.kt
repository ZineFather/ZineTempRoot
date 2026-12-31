package com.zinefather.temproot.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.zinefather.temproot.core.designsystem.Eyebrow
import com.zinefather.temproot.core.designsystem.GridGlowBackdrop
import com.zinefather.temproot.core.designsystem.KeyValueRow
import com.zinefather.temproot.core.designsystem.Pill
import com.zinefather.temproot.core.designsystem.PillTone
import com.zinefather.temproot.core.designsystem.VSpace
import com.zinefather.temproot.core.designsystem.ZineCard
import com.zinefather.temproot.core.designsystem.ZineColors
import com.zinefather.temproot.core.designsystem.ZineDivider
import com.zinefather.temproot.core.designsystem.ZineMono
import com.zinefather.temproot.core.designsystem.ZinePrimaryButton
import com.zinefather.temproot.core.designsystem.ZineSecondaryButton
import com.zinefather.temproot.core.model.SessionEndReason
import com.zinefather.temproot.core.model.SessionState
import com.zinefather.temproot.ui.AppUiState
import com.zinefather.temproot.ui.components.BulletRow
import com.zinefather.temproot.ui.components.NumberedRule
import com.zinefather.temproot.ui.components.ScreenFooter
import com.zinefather.temproot.ui.components.ScreenHeader
import com.zinefather.temproot.ui.components.ScreenList
import com.zinefather.temproot.ui.components.StatusIconCircle
import com.zinefather.temproot.ui.formatUtcShort
import com.zinefather.temproot.ui.formatUtcTime
import com.zinefather.temproot.ui.sessionHeadline
import com.zinefather.temproot.ui.shortBootId

@Composable
fun SessionScreen(
    state: AppUiState,
    initialListIndex: Int,
    onCheckRoot: () -> Unit,
    onAskRequestRoot: () -> Unit,
    onAskEndSession: () -> Unit,
    onAskDisableDiagnostic: () -> Unit,
    onEnableDiagnostic: () -> Unit,
    onRefreshBackend: () -> Unit,
    onGetTempRoot: () -> Unit,
) {
    ScreenList(initialFirstVisibleItemIndex = initialListIndex.coerceAtLeast(0)) {
        // Index 0
        item(key = "header") {
            ScreenHeader(
                title = "Root session",
                subtitle = "Temporary by design. A full reboot ends the session.",
            )
        }
        // Index 1
        item(key = "status") { SessionStatusCard(state) }
        // Index 2
        item(key = "mode") {
            DiagnosticModeCard(
                state = state,
                onAskDisableDiagnostic = onAskDisableDiagnostic,
                onEnableDiagnostic = onEnableDiagnostic,
            )
        }
        // Index 3
        item(key = "controls") {
            SessionControlsCard(
                state = state,
                onCheckRoot = onCheckRoot,
                onAskRequestRoot = onAskRequestRoot,
                onAskEndSession = onAskEndSession,
            )
        }
        // Index 4
        item(key = "gettemp") {
            GetTempRootCard(
                state = state,
                onGetTempRoot = onGetTempRoot,
            )
        }
        // Index 5
        item(key = "backend") {
            BackendDiscoveryCard(
                state = state,
                onRefreshBackend = onRefreshBackend,
            )
        }
        // Index 5
        item(key = "rules") { SessionRulesCard() }
        // Index 5
        item(key = "reboot") { RebootBoundaryCard(state) }
        // Index 6
        item(key = "verification") { VerificationCard(state) }
        // Index 7
        item(key = "footer") {
            ScreenFooter(
                "Session state is stored only in this app's private storage · No persistent partition changes",
            )
        }
    }
}

private fun accentFor(tone: String): Color = when (tone) {
    "positive" -> ZineColors.Primary
    "warning" -> ZineColors.Warning
    "danger" -> ZineColors.Danger
    "info" -> ZineColors.Info
    else -> ZineColors.TextMuted
}

private fun pillToneFor(tone: String): PillTone = when (tone) {
    "positive" -> PillTone.POSITIVE
    "warning" -> PillTone.WARNING
    "danger" -> PillTone.DANGER
    "info" -> PillTone.INFO
    else -> PillTone.NEUTRAL
}

private fun iconFor(tone: String): ImageVector = when (tone) {
    "positive" -> Icons.Rounded.CheckCircle
    "warning", "danger" -> Icons.Rounded.Warning
    "info" -> Icons.Rounded.Lock
    else -> Icons.Rounded.Lock
}

@Composable
private fun SessionStatusCard(state: AppUiState) {
    val session = state.session
    val stored = session.session
    val headline = sessionHeadline(session)
    val accent = accentFor(headline.tone)
    val tone = pillToneFor(headline.tone)
    val icon = iconFor(headline.tone)

    ZineCard(
        containerColor = ZineColors.SurfaceRaised,
        borderColor = accent.copy(alpha = 0.36f),
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(Modifier.fillMaxWidth()) {
            GridGlowBackdrop(
                modifier = Modifier.matchParentSize(),
                glowColor = accent,
            )
            Column(Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Eyebrow("TEMPORARY ROOT")
                    Pill(
                        text = headline.pill,
                        tone = tone,
                        icon = icon,
                    )
                }
                VSpace(16.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusIconCircle(
                        icon = icon,
                        tint = accent,
                        modifier = Modifier.size(56.dp),
                        iconSize = 28.dp,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = headline.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = ZineColors.Text,
                        )
                        VSpace(3.dp)
                        Text(
                            text = headline.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = ZineColors.TextMuted,
                        )
                    }
                }

                if (stored != null) {
                    VSpace(14.dp)
                    ZineDivider()
                    KeyValueRow(
                        label = "Session ID",
                        value = "${stored.id.take(8)}…",
                        labelWidth = 94.dp,
                    )
                    KeyValueRow(
                        label = "Started",
                        value = formatUtcShort(stored.startedAtEpochMs),
                        labelWidth = 94.dp,
                    )
                    stored.endedAtEpochMs?.let { endedAt ->
                        KeyValueRow(
                            label = "Ended",
                            value = formatUtcShort(endedAt),
                            labelWidth = 94.dp,
                        )
                    }
                    KeyValueRow(
                        label = "Backend",
                        value = stored.providerId,
                        labelWidth = 94.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagnosticModeCard(
    state: AppUiState,
    onAskDisableDiagnostic: () -> Unit,
    onEnableDiagnostic: () -> Unit,
) {
    val session = state.session
    val enabled = session.diagnosticOnly
    val switchEnabled = !session.busy && !session.hasOpenSession

    ZineCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow("DIAGNOSTIC-ONLY MODE")
                VSpace(4.dp)
                Text(
                    text = if (enabled) "On — root requests are blocked" else "Off — gate removed, backend absent",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZineColors.Text,
                )
                VSpace(4.dp)
                Text(
                    text = if (enabled) {
                        "This is the default and recommended mode. Diagnostic checks still run. No root request can start."
                    } else {
                        "Root requests are no longer blocked by this gate. They still need an attached backend and a separate confirmation."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextMuted,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = { checked ->
                    if (checked) onEnableDiagnostic() else onAskDisableDiagnostic()
                },
                enabled = switchEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ZineColors.OnPrimary,
                    checkedTrackColor = ZineColors.Primary,
                    uncheckedThumbColor = ZineColors.TextMuted,
                    uncheckedTrackColor = ZineColors.Surface,
                    uncheckedBorderColor = ZineColors.OutlineStrong,
                    disabledCheckedThumbColor = ZineColors.OnPrimary.copy(alpha = 0.5f),
                    disabledCheckedTrackColor = ZineColors.Primary.copy(alpha = 0.4f),
                    disabledUncheckedThumbColor = ZineColors.TextFaint,
                    disabledUncheckedTrackColor = ZineColors.Surface,
                    disabledUncheckedBorderColor = ZineColors.Outline,
                ),
            )
        }
        if (session.hasOpenSession) {
            VSpace(8.dp)
            Text(
                text = "End the open session before you change this mode.",
                style = MaterialTheme.typography.bodySmall,
                color = ZineColors.Warning,
            )
        }
    }
}

@Composable
private fun SessionControlsCard(
    state: AppUiState,
    onCheckRoot: () -> Unit,
    onAskRequestRoot: () -> Unit,
    onAskEndSession: () -> Unit,
) {
    val session = state.session
    val availability = session.availability
    val canRequest = availability.attached && !session.diagnosticOnly && !session.busy && !session.hasOpenSession
    val helper = when {
        session.diagnosticOnly -> "Unavailable: diagnostic-only mode is on."
        !availability.attached -> "Unavailable: no research backend is attached. Nothing can run in this milestone."
        session.hasOpenSession -> "An open session already exists. End it before a new request."
        else -> "A confirmation dialog is always required. Nothing runs without it."
    }

    ZineCard {
        Eyebrow("SESSION CONTROLS")
        VSpace(5.dp)
        Text(
            text = "Backend · ${availability.displayName}",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(4.dp)
        Text(
            text = availability.reason,
            style = MaterialTheme.typography.bodySmall,
            color = ZineColors.TextMuted,
        )
        VSpace(14.dp)

        if (session.hasOpenSession) {
            ZinePrimaryButton(
                text = "End temporary root",
                onClick = onAskEndSession,
                modifier = Modifier.fillMaxWidth(),
                enabled = !session.busy,
                icon = Icons.Rounded.Close,
                containerColor = ZineColors.Danger,
                contentColor = Color(0xFF2B0606),
            )
            VSpace(8.dp)
            Text(
                text = "This asks the backend to stop root. A confirmation dialog is required. Reboot also ends the session.",
                style = MaterialTheme.typography.bodySmall,
                color = ZineColors.TextMuted,
            )
        } else {
            ZinePrimaryButton(
                text = "Request temporary root",
                onClick = onAskRequestRoot,
                modifier = Modifier.fillMaxWidth(),
                enabled = canRequest,
                icon = Icons.Rounded.Lock,
            )
            VSpace(8.dp)
            Text(
                text = helper,
                style = MaterialTheme.typography.bodySmall,
                color = ZineColors.TextMuted,
            )
        }

        VSpace(10.dp)
        ZineSecondaryButton(
            text = "Run root availability check",
            onClick = onCheckRoot,
            modifier = Modifier.fillMaxWidth(),
            enabled = !session.busy,
            icon = Icons.Rounded.Search,
        )
        VSpace(6.dp)
        Text(
            text = "The check is read-only. It reads procfs process state and never calls su or starts a backend.",
            style = MaterialTheme.typography.bodySmall,
            color = ZineColors.TextFaint,
        )

        if (session.busy) {
            VSpace(10.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = ZineColors.Primary,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Session action in progress",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun GetTempRootCard(
    state: AppUiState,
    onGetTempRoot: () -> Unit,
) {
    val tempRoot = state.tempRoot
    val busy = state.session.busy || tempRoot.running

    ZineCard(
        containerColor = ZineColors.SurfaceRaised,
        borderColor = ZineColors.Primary.copy(alpha = 0.36f),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
    ) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) {
            com.zinefather.temproot.core.designsystem.GridGlowBackdrop(
                modifier = Modifier.matchParentSize(),
                glowColor = ZineColors.Primary,
            )
            androidx.compose.foundation.layout.Column(Modifier.padding(20.dp)) {
                com.zinefather.temproot.core.designsystem.Eyebrow("ONE-CLICK TEMP ROOT")
                com.zinefather.temproot.core.designsystem.VSpace(8.dp)
                androidx.compose.material3.Text(
                    text = "GET TEMP ROOT",
                    style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                    color = ZineColors.Text,
                )
                com.zinefather.temproot.core.designsystem.VSpace(4.dp)
                androidx.compose.material3.Text(
                    text = "Detects the device, checks providers and permissions, verifies a compatible backend, starts a session and proves the result independently.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextMuted,
                )
                com.zinefather.temproot.core.designsystem.VSpace(14.dp)
                com.zinefather.temproot.core.designsystem.ZinePrimaryButton(
                    text = if (tempRoot.running) "Working..." else "GET TEMP ROOT",
                    onClick = onGetTempRoot,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    icon = androidx.compose.material.icons.Icons.Rounded.Lock,
                )
                if (tempRoot.running) {
                    com.zinefather.temproot.core.designsystem.VSpace(10.dp)
                    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = ZineColors.Primary,
                            strokeWidth = 2.dp,
                        )
                        androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.Text(
                            text = tempRoot.message,
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                            color = ZineColors.TextMuted,
                        )
                    }
                }
                if (tempRoot.step != com.zinefather.temproot.ui.TempRootStep.IDLE && !tempRoot.running) {
                    com.zinefather.temproot.core.designsystem.VSpace(10.dp)
                    androidx.compose.material3.Text(
                        text = tempRoot.message,
                        style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                        color = if (tempRoot.success) ZineColors.Primary else ZineColors.Warning,
                    )
                    tempRoot.detail?.let { detail ->
                        com.zinefather.temproot.core.designsystem.VSpace(6.dp)
                        androidx.compose.material3.Text(
                            text = detail,
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                            color = ZineColors.TextMuted,
                        )
                    }
                    tempRoot.verification?.let { v ->
                        com.zinefather.temproot.core.designsystem.VSpace(6.dp)
                        com.zinefather.temproot.core.designsystem.KeyValueRow(
                            label = "UID / EUID",
                            value = "${v.uid ?: "—"} / ${v.effectiveUid ?: "—"}",
                            labelWidth = 128.dp,
                        )
                    }
                }
                com.zinefather.temproot.core.designsystem.VSpace(8.dp)
                androidx.compose.material3.Text(
                    text = "The bootloader stays locked. No fake or simulated root is reported. The result must pass independent procfs verification.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextFaint,
                )
            }
        }
    }
}

@Composable
private fun BackendDiscoveryCard(
    state: AppUiState,
    onRefreshBackend: () -> Unit,
) {
    val availability = state.session.availability
    ZineCard {
        com.zinefather.temproot.core.designsystem.Eyebrow("BACKEND DISCOVERY (SHIZUKU)")
        com.zinefather.temproot.core.designsystem.VSpace(5.dp)
        androidx.compose.material3.Text(
            text = "Execution provider",
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        com.zinefather.temproot.core.designsystem.VSpace(4.dp)
        androidx.compose.material3.Text(
            text = availability.reason,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = ZineColors.TextMuted,
        )
        com.zinefather.temproot.core.designsystem.VSpace(10.dp)
        com.zinefather.temproot.core.designsystem.ZineSecondaryButton(
            text = "Refresh backend status",
            onClick = onRefreshBackend,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.session.busy,
        )
        com.zinefather.temproot.core.designsystem.VSpace(6.dp)
        androidx.compose.material3.Text(
            text = "Shizuku is a user-authorized execution provider. It is not root and does not grant UID 0. " +
                "No temporary-root backend is bundled in this build; the button above reports honestly what is missing.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = ZineColors.TextFaint,
        )
    }
}

@Composable
private fun SessionRulesCard() {
    ZineCard {
        Eyebrow("SESSION RULES")
        VSpace(5.dp)
        Text(
            text = "Four gates before root",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(4.dp)
        NumberedRule(
            number = "01",
            title = "Exact firmware",
            body = "Model, build, kernel, full fingerprint and CSC must all match. A model name alone is not enough.",
        )
        NumberedRule(
            number = "02",
            title = "Explicit confirmation",
            body = "Every request needs a confirmation dialog. The session controller also rejects calls that do not carry confirmation.",
        )
        NumberedRule(
            number = "03",
            title = "Independent proof",
            body = "A backend success message is not proof. The app process must pass kernel-exported procfs checks first.",
        )
        NumberedRule(
            number = "04",
            title = "Reboot ends it",
            body = "A full reboot clears the session. The app never tries to restore root after a reboot.",
        )
    }
}

@Composable
private fun RebootBoundaryCard(state: AppUiState) {
    val session = state.session
    val stored = session.session
    val bootState = if (session.bootIdTracked) {
        "Tracked · ${shortBootId(session.bootId)}"
    } else {
        "Not readable"
    }
    val comparison = when {
        stored == null -> "No session record"
        session.bootId == null -> "Cannot compare"
        stored.bootId == session.bootId -> "Matches current boot"
        else -> "Mismatch detected"
    }
    val expiredAfterReboot = stored?.state == SessionState.EXPIRED &&
        stored.endReason == SessionEndReason.REBOOT_DETECTED
    val afterReboot = when {
        expiredAfterReboot -> "Expired after reboot"
        stored?.state == SessionState.ACTIVE_VERIFIED -> "Would expire on reboot"
        else -> "No session restored automatically"
    }

    ZineCard {
        Eyebrow("REBOOT BOUNDARY")
        VSpace(5.dp)
        Text(
            text = "Why a reboot is the limit",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(8.dp)
        KeyValueRow("Kernel boot ID", bootState, labelWidth = 130.dp)
        ZineDivider()
        KeyValueRow("Saved session boot", comparison, labelWidth = 130.dp)
        ZineDivider()
        KeyValueRow("After reboot", afterReboot, labelWidth = 130.dp)
        VSpace(6.dp)
        BulletRow("At session start, the app stores the kernel boot ID that belongs to the active boot.")
        BulletRow("On launch, the app compares that saved ID with the current kernel boot ID. A mismatch marks an open session expired.")
        BulletRow("A full reboot ends root. A failed race or collateral side effect can also reboot the phone unexpectedly.")
        BulletRow("The app never re-applies root after a reboot. It only reports that the old session is no longer valid.")
    }
}

@Composable
private fun VerificationCard(state: AppUiState) {
    val verification = state.session.lastVerification

    ZineCard {
        Eyebrow("INDEPENDENT VERIFICATION")
        VSpace(5.dp)
        Text(
            text = "Proof comes from the kernel",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(8.dp)

        if (verification == null) {
            Text(
                text = "No check has run in this app session. Run the availability check. It only reads /proc/self/status and /proc/self/attr/current.",
                style = MaterialTheme.typography.bodySmall,
                color = ZineColors.TextMuted,
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pill(
                    text = if (verification.verified) "VERIFIED" else "NOT VERIFIED",
                    tone = if (verification.verified) PillTone.POSITIVE else PillTone.NEUTRAL,
                    icon = if (verification.verified) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                )
                Text(
                    text = "${formatUtcTime(verification.checkedAtEpochMs)} UTC",
                    style = ZineMono.Tiny,
                    color = ZineColors.TextFaint,
                )
            }
            VSpace(10.dp)
            KeyValueRow(
                label = "UID / EUID",
                value = "${verification.uid ?: "—"} / ${verification.effectiveUid ?: "—"}",
                labelWidth = 128.dp,
            )
            ZineDivider()
            KeyValueRow(
                label = "CAP_DAC_OVERRIDE",
                value = if (verification.hasDacOverride) "Effective" else "Not effective",
                labelWidth = 128.dp,
                valueColor = if (verification.hasDacOverride) ZineColors.Primary else ZineColors.Text,
            )
            ZineDivider()
            KeyValueRow(
                label = "SELinux context",
                value = verification.selinuxContext ?: "Unavailable",
                labelWidth = 128.dp,
            )
            if (!verification.verified && verification.reasons.isNotEmpty()) {
                VSpace(8.dp)
                verification.reasons.forEach { reason ->
                    BulletRow(text = reason, bulletColor = ZineColors.TextFaint)
                }
            }
        }

        VSpace(10.dp)
        Text(
            text = "Verified only when uid=0 and CAP_DAC_OVERRIDE are effective in the app process, read from /proc/self/status, and the SELinux context is readable from /proc/self/attr/current. A backend message never counts as proof.",
            style = MaterialTheme.typography.bodySmall,
            color = ZineColors.TextFaint,
        )
    }
}
