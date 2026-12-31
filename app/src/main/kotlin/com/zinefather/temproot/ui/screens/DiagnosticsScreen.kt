package com.zinefather.temproot.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zinefather.temproot.core.designsystem.Eyebrow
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
import com.zinefather.temproot.core.model.LogEntry
import com.zinefather.temproot.core.model.LogLevel
import com.zinefather.temproot.ui.AppUiState
import com.zinefather.temproot.ui.components.BulletRow
import com.zinefather.temproot.ui.components.ScreenFooter
import com.zinefather.temproot.ui.components.ScreenHeader
import com.zinefather.temproot.ui.components.ScreenList
import com.zinefather.temproot.ui.components.StatusIconCircle
import com.zinefather.temproot.ui.formatUtcTime
import com.zinefather.temproot.ui.logLevelLabel

private enum class LogFilter(val label: String) {
    ALL("All"),
    INFO("Info"),
    WARN("Warnings"),
    ERROR("Errors"),
    SECURITY("Security");

    fun matches(level: LogLevel): Boolean = when (this) {
        ALL -> true
        INFO -> level == LogLevel.INFO
        WARN -> level == LogLevel.WARN
        ERROR -> level == LogLevel.ERROR
        SECURITY -> level == LogLevel.SECURITY
    }
}

@Composable
fun DiagnosticsScreen(
    state: AppUiState,
    initialListIndex: Int,
    onCheckRoot: () -> Unit,
    onShareReport: () -> Unit,
    onCopyReport: () -> Unit,
    onAskClearLogs: () -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(LogFilter.ALL) }

    ScreenList(initialFirstVisibleItemIndex = initialListIndex.coerceAtLeast(0)) {
        // Index 0
        item(key = "header") {
            ScreenHeader(
                title = "Diagnostics",
                subtitle = "Local checks and logs. Nothing leaves the phone unless you share it.",
            )
        }
        // Index 1
        item(key = "checks") {
            SafeChecksCard(
                state = state,
                onCheckRoot = onCheckRoot,
            )
        }
        // Index 2
        item(key = "report") {
            ReportCard(
                onShareReport = onShareReport,
                onCopyReport = onCopyReport,
            )
        }
        // Index 3
        item(key = "log-header") {
            LogHeader(
                logCount = state.logs.size,
                filter = filter,
                onFilterChange = { filter = it },
                onAskClearLogs = onAskClearLogs,
            )
        }
        // Index 4
        item(key = "logs") {
            LogCard(
                logs = state.logs.filter { filter.matches(it.level) }.asReversed(),
            )
        }
        // Index 5
        item(key = "about") {
            AboutCard(state)
        }
        // Index 6
        item(key = "footer") {
            ScreenFooter("No telemetry · No analytics · No network permission · AGPL-3.0")
        }
    }
}

@Composable
private fun SafeChecksCard(
    state: AppUiState,
    onCheckRoot: () -> Unit,
) {
    val session = state.session
    val verification = session.lastVerification
    val busy = session.busy

    ZineCard {
        Eyebrow("SAFE DIAGNOSTIC CHECKS")
        VSpace(5.dp)
        Text(
            text = "Root availability",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(5.dp)
        Text(
            text = "Reads kernel-exported process state. It never calls su and never starts a backend.",
            style = MaterialTheme.typography.bodySmall,
            color = ZineColors.TextMuted,
        )
        VSpace(12.dp)

        if (verification == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusIconCircle(
                    icon = Icons.Rounded.Info,
                    tint = ZineColors.Info,
                    modifier = Modifier.size(38.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "No check has run yet. Run the check to read UID, capabilities and the SELinux context.",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextMuted,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pill(
                    text = if (verification.verified) "ROOT VERIFIED" else "NOT ROOTED",
                    tone = if (verification.verified) PillTone.POSITIVE else PillTone.NEUTRAL,
                    icon = if (verification.verified) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                )
                Text(
                    text = "${formatUtcTime(verification.checkedAtEpochMs)} UTC",
                    style = ZineMono.Tiny,
                    color = ZineColors.TextFaint,
                )
            }
            VSpace(10.dp)
            KeyValueRow(
                label = "App process UID",
                value = verification.uid?.toString() ?: "Unavailable",
                labelWidth = 132.dp,
            )
            ZineDivider()
            KeyValueRow(
                label = "Effective UID",
                value = verification.effectiveUid?.toString() ?: "Unavailable",
                labelWidth = 132.dp,
            )
            ZineDivider()
            KeyValueRow(
                label = "DAC override",
                value = if (verification.hasDacOverride) "CAP_DAC_OVERRIDE effective" else "CAP_DAC_OVERRIDE not effective",
                labelWidth = 132.dp,
            )
            ZineDivider()
            KeyValueRow(
                label = "SELinux context",
                value = verification.selinuxContext ?: "Unavailable",
                labelWidth = 132.dp,
            )
            if (!verification.verified && verification.reasons.isNotEmpty()) {
                VSpace(8.dp)
                verification.reasons.forEach { reason ->
                    BulletRow(text = reason, bulletColor = ZineColors.TextFaint)
                }
            }
        }

        VSpace(14.dp)
        ZinePrimaryButton(
            text = if (verification == null) "Run availability check" else "Run check again",
            onClick = onCheckRoot,
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
            icon = Icons.Rounded.Search,
        )
    }
}

@Composable
private fun ReportCard(
    onShareReport: () -> Unit,
    onCopyReport: () -> Unit,
) {
    ZineCard(containerColor = ZineColors.SurfaceRaised) {
        Eyebrow("SAFE DIAGNOSTIC REPORT")
        VSpace(5.dp)
        Text(
            text = "Share only when you choose",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(5.dp)
        Text(
            text = "The report contains device identity, compatibility checks, session state and this log. It has no serial number, IMEI, accounts, location, installed-app list or usage data. The app has no network permission.",
            style = MaterialTheme.typography.bodySmall,
            color = ZineColors.TextMuted,
        )
        VSpace(12.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ZinePrimaryButton(
                text = "Share report",
                onClick = onShareReport,
                modifier = Modifier.weight(1.3f),
                icon = Icons.Rounded.Share,
            )
            ZineSecondaryButton(
                text = "Copy",
                onClick = onCopyReport,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LogHeader(
    logCount: Int,
    filter: LogFilter,
    onFilterChange: (LogFilter) -> Unit,
    onAskClearLogs: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Eyebrow("SESSION LOG")
                VSpace(3.dp)
                Text(
                    text = "$logCount of 250 entries",
                    style = MaterialTheme.typography.titleLarge,
                    color = ZineColors.Text,
                )
            }
            TextButton(
                onClick = onAskClearLogs,
                enabled = logCount > 0,
            ) {
                Text(
                    text = "Clear log",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (logCount > 0) ZineColors.Danger else ZineColors.TextFaint,
                )
            }
        }
        VSpace(6.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LogFilter.entries.forEach { item ->
                FilterChip(
                    label = item.label,
                    selected = item == filter,
                    onClick = { onFilterChange(item) },
                )
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) ZineColors.Primary else ZineColors.Surface,
        border = BorderStroke(
            1.dp,
            if (selected) ZineColors.Primary else ZineColors.OutlineStrong,
        ),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) ZineColors.OnPrimary else ZineColors.TextMuted,
        )
    }
}

@Composable
private fun LogCard(logs: List<LogEntry>) {
    if (logs.isEmpty()) {
        ZineCard(containerColor = ZineColors.Terminal) {
            Text(
                text = "No log entries for this filter.",
                style = MaterialTheme.typography.bodySmall,
                color = ZineColors.TextMuted,
            )
        }
        return
    }

    // Compose only the newest rows. The full list stays in the log and in the shared report.
    val hidden = logs.size - MAX_VISIBLE_LOG_ROWS
    val visible = if (hidden > 0) logs.take(MAX_VISIBLE_LOG_ROWS) else logs
    ZineCard(
        containerColor = ZineColors.Terminal,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            if (hidden > 0) {
                Text(
                    text = "Showing the newest ${MAX_VISIBLE_LOG_ROWS} of ${logs.size} entries. The shared report includes all entries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextFaint,
                )
                ZineDivider()
            }
            visible.forEachIndexed { index, entry ->
                if (index > 0) {
                    ZineDivider()
                }
                LogRow(entry)
            }
        }
    }
}

private const val MAX_VISIBLE_LOG_ROWS = 40

@Composable
private fun LogRow(entry: LogEntry) {
    val levelColor = when (entry.level) {
        LogLevel.INFO -> ZineColors.Secondary
        LogLevel.WARN -> ZineColors.Warning
        LogLevel.ERROR -> ZineColors.Danger
        LogLevel.SECURITY -> ZineColors.Primary
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = logLevelLabel(entry.level),
                style = ZineMono.Tiny.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                ),
                color = levelColor,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = entry.category.name,
                modifier = Modifier.weight(1f),
                style = ZineMono.Tiny.copy(letterSpacing = 0.6.sp),
                color = ZineColors.TextFaint,
            )
            Text(
                text = formatUtcTime(entry.timestampEpochMs),
                style = ZineMono.Tiny,
                color = ZineColors.TextFaint,
            )
        }
        VSpace(4.dp)
        Text(
            text = entry.message,
            style = MaterialTheme.typography.bodySmall,
            color = if (entry.level == LogLevel.ERROR) ZineColors.Danger else ZineColors.Text,
        )
    }
}

@Composable
private fun AboutCard(state: AppUiState) {
    ZineCard(containerColor = ZineColors.Terminal) {
        Eyebrow("ABOUT")
        VSpace(5.dp)
        Text(
            text = "ZineTempRoot ${state.appVersion}",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(5.dp)
        Text(
            text = "Open source under AGPL-3.0. Milestone 1 provides the interface, device checks, diagnostics and session controls. No exploit or root backend is bundled.",
            style = MaterialTheme.typography.bodySmall,
            color = ZineColors.TextMuted,
        )
        VSpace(10.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusIconCircle(
                icon = Icons.Rounded.Warning,
                tint = ZineColors.Warning,
                modifier = Modifier.size(34.dp),
                iconSize = 18.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "This build cannot root a phone. It can verify compatibility, check for an existing root process, and record sessions for a future reviewed backend.",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = ZineColors.TextMuted,
            )
        }
    }
}
