package com.zinefather.temproot.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.RegionalVariantState
import com.zinefather.temproot.core.model.ResearchTargetVerdict
import com.zinefather.temproot.ui.AppUiState
import com.zinefather.temproot.ui.SessionHeadline
import com.zinefather.temproot.ui.components.MiniStat
import com.zinefather.temproot.ui.components.ScreenFooter
import com.zinefather.temproot.ui.components.ScreenHeader
import com.zinefather.temproot.ui.components.ScreenList
import com.zinefather.temproot.ui.components.StatusIconCircle
import com.zinefather.temproot.ui.sessionHeadline

@Composable
fun DashboardScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onGetTempRoot: () -> Unit = {},
    onOpenCompatibility: () -> Unit,
    onOpenSession: () -> Unit,
) {
    val device = state.device
    val report = state.report

    ScreenList {
        item(key = "header") {
            ScreenHeader(
                title = "Device overview",
                subtitle = "A locked-bootloader temporary-root frontend. No fake root; results require independent verification.",
                trailing = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !state.scanning,
                    ) {
                        if (state.scanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = ZineColors.Primary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Rescan device",
                                tint = ZineColors.Primary,
                            )
                        }
                    }
                },
            )
        }

        item(key = "gettemp") {
            ZineCard(
                containerColor = ZineColors.SurfaceRaised,
                borderColor = ZineColors.Primary.copy(alpha = 0.4f),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Eyebrow("ONE-CLICK TEMP ROOT")
                        VSpace(4.dp)
                        Text(
                            text = "GET TEMP ROOT",
                            style = MaterialTheme.typography.titleLarge,
                            color = ZineColors.Text,
                        )
                        VSpace(2.dp)
                        Text(
                            text = if (state.tempRoot.running) state.tempRoot.message else "Run the full temporary-root workflow.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZineColors.TextMuted,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    ZinePrimaryButton(
                        text = if (state.tempRoot.running) "..." else "GET",
                        onClick = onGetTempRoot,
                        enabled = !state.tempRoot.running && !state.session.busy,
                        icon = Icons.Rounded.Lock,
                    )
                }
            }
        }

        when {
            state.loading && device == null -> item(key = "loading") {
                LoadingCard()
            }

            state.scanError != null || device == null || report == null -> item(key = "error") {
                ScanErrorCard(
                    message = state.scanError ?: "No device snapshot is available.",
                    onRefresh = onRefresh,
                )
            }

            else -> {
                item(key = "hero") {
                    HeroCard(
                        device = device,
                        report = report,
                        onOpenCompatibility = onOpenCompatibility,
                    )
                }
                item(key = "firmware") { FirmwareCard(device) }
                item(key = "bootloader") { BootloaderCard(device) }
                item(key = "session") {
                    SessionMiniCard(
                        headline = sessionHeadline(state.session),
                        onOpenSession = onOpenSession,
                    )
                }
                item(key = "research") {
                    ZineCard(
                        containerColor = ZineColors.Terminal,
                        borderColor = ZineColors.Warning.copy(alpha = 0.24f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Eyebrow("GHOSTLOCK / ${state.research.cveId}", color = ZineColors.Warning)
                            Pill(state.research.statusLabel, PillTone.WARNING)
                        }
                        VSpace(8.dp)
                        Text(
                            text = "External research only",
                            style = MaterialTheme.typography.titleLarge,
                            color = ZineColors.Text,
                        )
                        VSpace(4.dp)
                        Text(
                            text = "No exploit or root backend is bundled. The public target is documented with its evidence and limits in Checks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZineColors.TextMuted,
                        )
                        VSpace(12.dp)
                        ZineSecondaryButton(
                            text = "Research status",
                            onClick = onOpenCompatibility,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                item(key = "footer") {
                    ScreenFooter(
                        "v${state.appVersion} · Milestone 1 · No network permission · AGPL-3.0",
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingCard() {
    ZineCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = ZineColors.Primary,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = "Reading firmware identity",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZineColors.Text,
                )
                VSpace(2.dp)
                Text(
                    text = "Build, kernel, fingerprint, CSC and read-only boot properties.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun ScanErrorCard(message: String, onRefresh: () -> Unit) {
    ZineCard(borderColor = ZineColors.Danger.copy(alpha = 0.4f)) {
        Eyebrow("SCAN FAILED", color = ZineColors.Danger)
        VSpace(6.dp)
        Text(
            text = "No compatibility result",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(4.dp)
        Text(
            text = "$message No root action is possible without a verified device snapshot.",
            style = MaterialTheme.typography.bodyMedium,
            color = ZineColors.TextMuted,
        )
        VSpace(12.dp)
        ZinePrimaryButton(
            text = "Try scan again",
            onClick = onRefresh,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Refresh,
        )
    }
}

@Composable
private fun HeroCard(
    device: DeviceSnapshot,
    report: CompatibilityReport,
    onOpenCompatibility: () -> Unit,
) {
    val target = report.targetVerdict
    val accent = when (target) {
        ResearchTargetVerdict.MATCHED -> ZineColors.Primary
        ResearchTargetVerdict.POTENTIAL_MATCH -> ZineColors.Warning
        ResearchTargetVerdict.NOT_MATCHED -> ZineColors.Danger
    }
    val pillText = when (target) {
        ResearchTargetVerdict.MATCHED -> "TARGET MATCHED"
        ResearchTargetVerdict.POTENTIAL_MATCH -> "POTENTIAL MATCH"
        ResearchTargetVerdict.NOT_MATCHED -> "NOT THIS DEVICE"
    }
    val tone = when (target) {
        ResearchTargetVerdict.MATCHED -> PillTone.POSITIVE
        ResearchTargetVerdict.POTENTIAL_MATCH -> PillTone.WARNING
        ResearchTargetVerdict.NOT_MATCHED -> PillTone.DANGER
    }
    val title = device.model.ifBlank { "Unknown device" }
    val subtitle = listOf(
        device.model.ifBlank { "model unknown" },
        device.device.ifBlank { "codename unknown" },
        device.product.ifBlank { "product unknown" },
    ).joinToString(" · ")
    val body = when (target) {
        ResearchTargetVerdict.MATCHED -> if (report.regionalVariant == RegionalVariantState.SUPPORTED_VARIANT) {
            "Device identity matches. The regional variant (${device.product}) is a supported variant of the same " +
                "firmware build. Kernel compatibility is unverified, no backend is attached and root is not established."
        } else {
            "Device identity and regional variant match the public GhostLock target. " +
                "Kernel compatibility is unverified, no backend is attached and root is not established."
        }

        ResearchTargetVerdict.POTENTIAL_MATCH ->
            "Device identity matches. The regional variant differs from the EEA research target. " +
                "This is a potential match only. Kernel compatibility is unverified, no backend is attached and root is not established."

        ResearchTargetVerdict.NOT_MATCHED ->
            "Device identity does not match the research target. No backend may run for this firmware in this build."
    }
    val metric = when (target) {
        ResearchTargetVerdict.POTENTIAL_MATCH ->
            "${report.passedCount} / ${report.totalCount} checks passed · root not established"

        else -> "${report.passedCount} / ${report.totalCount} checks passed"
    }

    ZineCard(
        containerColor = ZineColors.SurfaceRaised,
        borderColor = accent.copy(alpha = 0.38f),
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
                    Pill(
                        text = pillText,
                        tone = tone,
                        icon = if (target == ResearchTargetVerdict.MATCHED) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.Warning
                        },
                    )
                    Text(
                        text = "TARGET 01",
                        style = ZineMono.Tiny.copy(letterSpacing = 1.1.sp),
                        color = ZineColors.TextFaint,
                    )
                }
                VSpace(24.dp)
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ZineColors.Text,
                )
                VSpace(5.dp)
                Text(
                    text = subtitle,
                    style = ZineMono.Value,
                    color = ZineColors.TextMuted,
                )
                VSpace(14.dp)
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZineColors.TextMuted,
                )
                VSpace(16.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (target == ResearchTargetVerdict.MATCHED) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.Warning
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = metric,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                    )
                }
                VSpace(16.dp)
                ZineSecondaryButton(
                    text = "Open compatibility report",
                    onClick = onOpenCompatibility,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                )
            }
        }
    }
}

@Composable
private fun FirmwareCard(device: DeviceSnapshot) {
    val kernelShort = device.kernelVersion.substringBefore('-').ifBlank { "—" }
    val csc = listOf(device.cscSalesCode, device.cscCountryCode)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
        .ifBlank { "Not available" }

    ZineCard {
        Eyebrow("FIRMWARE")
        VSpace(7.dp)
        Text(
            text = "Identity snapshot",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(12.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MiniStat(
                label = "ANDROID",
                value = device.androidRelease.ifBlank { "—" },
                modifier = Modifier.weight(1f),
            )
            MiniStat(
                label = "ONE UI",
                value = device.oneUiVersion.ifBlank { "—" },
                modifier = Modifier.weight(1f),
            )
            MiniStat(
                label = "KERNEL",
                value = kernelShort,
                modifier = Modifier.weight(1.25f),
            )
        }
        VSpace(12.dp)
        KeyValueRow("Product", device.product.ifBlank { "Not available" })
        ZineDivider()
        KeyValueRow("Build", device.buildNumber.ifBlank { "Not available" })
        ZineDivider()
        KeyValueRow("Kernel", device.kernelVersion.ifBlank { "Not available" })
        ZineDivider()
        KeyValueRow("Security patch", device.securityPatch.ifBlank { "Not available" })
        ZineDivider()
        KeyValueRow("CSC / region", csc)
        ZineDivider()
        KeyValueRow("Platform", device.platformLabel)
    }
}

@Composable
private fun BootloaderCard(device: DeviceSnapshot) {
    val unlocked = device.flashLocked == "0"
    val locked = device.flashLocked == "1"
    val accent = when {
        locked -> ZineColors.Primary
        unlocked -> ZineColors.Warning
        else -> ZineColors.TextMuted
    }
    val icon = if (unlocked) Icons.Rounded.Warning else Icons.Rounded.Lock
    val body = when {
        locked -> "The read-only boot property reports a locked bootloader. ZineTempRoot never unlocks, flashes or changes boot, recovery, vbmeta or persistent partitions."
        unlocked -> "The read-only boot property reports an unlocked bootloader. ZineTempRoot is made for locked devices and gives no unlock or flashing steps."
        else -> "The device did not report its flash lock property. ZineTempRoot cannot confirm the bootloader state from an app. It still never unlocks or flashes anything."
    }

    ZineCard(borderColor = if (unlocked) ZineColors.Warning.copy(alpha = 0.32f) else ZineColors.Outline) {
        Eyebrow("BOOTLOADER")
        VSpace(8.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusIconCircle(icon = icon, tint = accent, modifier = Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Lock state: ${device.bootloaderLockLabel}",
                    style = MaterialTheme.typography.titleLarge,
                    color = ZineColors.Text,
                )
                VSpace(2.dp)
                Text(
                    text = "Verified boot property · ${device.verifiedBootLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextMuted,
                )
            }
        }
        VSpace(10.dp)
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = ZineColors.TextMuted,
        )
    }
}

@Composable
private fun SessionMiniCard(
    headline: SessionHeadline,
    onOpenSession: () -> Unit,
) {
    val accent = when (headline.tone) {
        "positive" -> ZineColors.Primary
        "warning" -> ZineColors.Warning
        "danger" -> ZineColors.Danger
        "info" -> ZineColors.Info
        else -> ZineColors.TextMuted
    }
    val icon = when (headline.tone) {
        "positive" -> Icons.Rounded.CheckCircle
        "warning", "danger" -> Icons.Rounded.Warning
        else -> Icons.Rounded.Lock
    }

    ZineCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusIconCircle(
                icon = icon,
                tint = accent,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Eyebrow("ROOT SESSION", color = accent)
                VSpace(3.dp)
                Text(
                    text = headline.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = ZineColors.Text,
                )
                VSpace(2.dp)
                Text(
                    text = headline.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextMuted,
                )
            }
        }
        VSpace(12.dp)
        ZineSecondaryButton(
            text = "Open session",
            onClick = onOpenSession,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
