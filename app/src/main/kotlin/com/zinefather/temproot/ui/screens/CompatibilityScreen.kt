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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zinefather.temproot.core.designsystem.Eyebrow
import com.zinefather.temproot.core.designsystem.GridGlowBackdrop
import com.zinefather.temproot.core.designsystem.Pill
import com.zinefather.temproot.core.designsystem.PillTone
import com.zinefather.temproot.core.designsystem.VSpace
import com.zinefather.temproot.core.designsystem.ZineCard
import com.zinefather.temproot.core.designsystem.ZineColors
import com.zinefather.temproot.core.designsystem.ZineDivider
import com.zinefather.temproot.core.designsystem.ZineMono
import com.zinefather.temproot.core.designsystem.ZineSecondaryButton
import com.zinefather.temproot.core.model.CheckState
import com.zinefather.temproot.core.model.CompatibilityCheck
import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.ResearchStatus
import com.zinefather.temproot.ui.AppUiState
import com.zinefather.temproot.ui.components.BulletRow
import com.zinefather.temproot.ui.components.ScreenFooter
import com.zinefather.temproot.ui.components.ScreenHeader
import com.zinefather.temproot.ui.components.ScreenList
import com.zinefather.temproot.ui.components.StatusIconCircle

@Composable
fun CompatibilityScreen(
    state: AppUiState,
    initialListIndex: Int,
    onCopyText: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val report = state.report
    val startIndex = if (report != null) initialListIndex.coerceAtLeast(0) else 0

    ScreenList(initialFirstVisibleItemIndex = startIndex) {
        // Index 0
        item(key = "header") {
            ScreenHeader(
                title = "Compatibility",
                subtitle = "Exact firmware identity only. A matching model name is not enough.",
            )
        }

        if (report == null) {
            // Index 1
            item(key = "empty") {
                ZineCard {
                    Eyebrow("NO RESULT")
                    VSpace(6.dp)
                    Text(
                        text = "No verified firmware snapshot",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZineColors.Text,
                    )
                    VSpace(4.dp)
                    Text(
                        text = if (state.scanning) {
                            "The device scan is still running. Checks will appear when it completes."
                        } else {
                            "The compatibility check could not read the device. Return to Overview and run the scan again."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZineColors.TextMuted,
                    )
                }
            }
        } else {
            // Index 1
            item(key = "verdict") { VerdictCard(report, state.appVersion) }
            // Index 2
            item(key = "fingerprint") { TargetFingerprintCard(report, onCopyText) }
            // Index 3
            item(key = "checks-firmware") {
                CheckGroupCard(
                    group = "Firmware identity",
                    checks = report.checks.filter { it.group == "Firmware identity" },
                )
            }
            // Index 4
            item(key = "checks-kernel") {
                CheckGroupCard(
                    group = "Kernel and region",
                    checks = report.checks.filter { it.group == "Kernel and region" },
                )
            }
            // Index 5
            item(key = "research") { ResearchCard(state.research, onOpenUrl) }
            // Index 6
            item(key = "limits") { LimitsCard(state.research) }
            // Index 7
            item(key = "alternatives") { OtherRoutesCard() }
            // Index 8
            item(key = "footer") {
                ScreenFooter(
                    "Research documents checked ${state.research.documentsCheckedOn} · Match is not permission to run code",
                )
            }
        }
    }
}

@Composable
private fun VerdictCard(report: CompatibilityReport, appVersion: String) {
    val exact = report.isExactMatch
    val accent = if (exact) ZineColors.Primary else ZineColors.Danger
    val tone = if (exact) PillTone.POSITIVE else PillTone.DANGER
    val icon = if (exact) Icons.Rounded.CheckCircle else Icons.Rounded.Warning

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
                    Eyebrow("VERDICT", color = accent)
                    Pill(
                        text = if (exact) "EXACT MATCH" else "NOT COMPATIBLE",
                        tone = tone,
                        icon = icon,
                    )
                }
                VSpace(16.dp)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${report.passedCount} / ${report.totalCount}",
                        style = MaterialTheme.typography.displayLarge,
                        color = ZineColors.Text,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "checks passed",
                        modifier = Modifier.padding(bottom = 7.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZineColors.TextMuted,
                    )
                }
                VSpace(10.dp)
                Text(
                    text = report.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (exact) ZineColors.TextMuted else ZineColors.Danger,
                )
                VSpace(10.dp)
                Text(
                    text = "An exact match does not enable root. ZineTempRoot $appVersion bundles no backend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextFaint,
                )
            }
        }
    }
}

@Composable
private fun TargetFingerprintCard(
    report: CompatibilityReport,
    onCopyText: (String) -> Unit,
) {
    ZineCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow("TARGET FINGERPRINT")
            TextButton(
                onClick = { onCopyText(report.targetFingerprint) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.size(width = 64.dp, height = 36.dp),
            ) {
                Text(
                    text = "Copy",
                    style = ZineMono.Label,
                    color = ZineColors.Primary,
                )
            }
        }
        Text(
            text = report.targetFingerprint,
            style = ZineMono.Value.copy(fontSize = 11.sp, lineHeight = 17.sp),
            color = ZineColors.TextMuted,
        )
        VSpace(8.dp)
        Text(
            text = "Target ${report.targetId}",
            style = ZineMono.Tiny,
            color = ZineColors.TextFaint,
        )
    }
}

@Composable
private fun CheckGroupCard(
    group: String,
    checks: List<CompatibilityCheck>,
) {
    val passed = checks.count { it.state == CheckState.PASS }
    ZineCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
        Text(
            text = group,
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(2.dp)
        Text(
            text = "$passed of ${checks.size} passed",
            style = MaterialTheme.typography.bodySmall,
            color = ZineColors.TextMuted,
        )
        VSpace(4.dp)
        checks.forEachIndexed { index, check ->
            if (index > 0) ZineDivider()
            CheckRow(check)
        }
    }
}

@Composable
private fun CheckRow(check: CompatibilityCheck) {
    val passed = check.state == CheckState.PASS
    val accent = if (passed) ZineColors.Primary else ZineColors.Danger

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        StatusIconCircle(
            icon = if (passed) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            tint = accent,
            modifier = Modifier.size(34.dp),
            iconSize = 18.dp,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = check.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = ZineColors.Text,
                )
                Text(
                    text = if (passed) "PASS" else "FAIL",
                    style = ZineMono.Tiny.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                    color = accent,
                )
            }
            VSpace(4.dp)
            Text(
                text = "Expected · ${check.expected}",
                style = ZineMono.Value.copy(fontSize = 11.sp, lineHeight = 16.sp),
                color = ZineColors.TextFaint,
            )
            Text(
                text = "Actual · ${check.actual}",
                style = ZineMono.Value.copy(fontSize = 11.sp, lineHeight = 16.sp),
                color = if (passed) ZineColors.TextMuted else ZineColors.Danger,
            )
            val note = check.note
            if (!note.isNullOrBlank()) {
                VSpace(4.dp)
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextFaint,
                )
            }
        }
    }
}

@Composable
private fun ResearchCard(
    research: ResearchStatus,
    onOpenUrl: (String) -> Unit,
) {
    ZineCard(
        containerColor = ZineColors.SurfaceRaised,
        borderColor = ZineColors.Warning.copy(alpha = 0.30f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow("${research.title.uppercase()} / ${research.cveId}", color = ZineColors.Warning)
            Pill(research.statusLabel, PillTone.WARNING)
        }
        VSpace(10.dp)
        Text(
            text = "External research, not bundled",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(5.dp)
        Text(
            text = research.statusSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = ZineColors.TextMuted,
        )

        VSpace(10.dp)
        ZineDivider()
        EvidenceBlock("CVE", "${research.cveId}: ${research.cveSummary}")
        ZineDivider()
        EvidenceBlock("REPORTED MECHANISM", research.mechanismSummary)
        ZineDivider()
        EvidenceBlock("EVIDENCE LEVEL", "${research.evidenceLevel} ${research.hardwareEvidenceNote}")
        ZineDivider()
        EvidenceBlock("TARGET AND STAGE", "${research.targetId}\nStage ${research.stageId}\n${research.sourceLabel}")

        VSpace(12.dp)
        ZineSecondaryButton(
            text = "Open research source",
            onClick = { onOpenUrl(research.sourceUrl) },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
        )
    }
}

@Composable
private fun EvidenceBlock(label: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Eyebrow(label, color = ZineColors.TextFaint)
        VSpace(4.dp)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = ZineColors.TextMuted,
        )
    }
}

@Composable
private fun LimitsCard(research: ResearchStatus) {
    ZineCard {
        Eyebrow("LIMITS YOU MUST KNOW", color = ZineColors.Warning)
        VSpace(5.dp)
        Text(
            text = "What temporary root means here",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(6.dp)
        research.limitations.forEach { limit ->
            BulletRow(text = limit, bulletColor = ZineColors.Warning)
        }
    }
}

@Composable
private fun OtherRoutesCard() {
    ZineCard {
        Eyebrow("OTHER ROOT ROUTES")
        VSpace(5.dp)
        Text(
            text = "Why not Magisk, KernelSU or APatch?",
            style = MaterialTheme.typography.titleLarge,
            color = ZineColors.Text,
        )
        VSpace(6.dp)
        BulletRow("Magisk needs an unlocked bootloader. Unlocking wipes data and trips the Knox warranty bit permanently.")
        BulletRow("KernelSU needs an unlocked bootloader. Official support is for GKI 5.10 and newer, not this 5.4 QGKI kernel.")
        BulletRow("APatch needs an unlocked bootloader. Samsung devices with security protections are not a supported route in this build.")
        BulletRow("KnoxPatch needs root and LSPosed. It cannot reset the Knox fuse or restore Samsung Wallet or Pass.")
        BulletRow("ZineTempRoot therefore keeps the bootloader locked and does not install or recommend these tools for this goal.")
    }
}
