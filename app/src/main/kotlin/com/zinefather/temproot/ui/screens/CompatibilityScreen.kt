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
import androidx.compose.ui.graphics.Color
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
import com.zinefather.temproot.core.model.BackendState
import com.zinefather.temproot.core.model.CheckState
import com.zinefather.temproot.core.model.CompatibilityCheck
import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.IdentityVerdict
import com.zinefather.temproot.core.model.KernelCompatibilityState
import com.zinefather.temproot.core.model.RegionalVariantState
import com.zinefather.temproot.core.model.ResearchStatus
import com.zinefather.temproot.core.model.ResearchTargetVerdict
import com.zinefather.temproot.core.model.RootState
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
                subtitle = "Device identity, regional variant and research target are separate results.",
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
            item(key = "checks-identity") {
                CheckGroupCard(
                    group = "Device identity",
                    checks = report.checks.filter { it.group == "Device identity" },
                )
            }
            // Index 4
            item(key = "checks-kernel") {
                CheckGroupCard(
                    group = "Kernel and security",
                    checks = report.checks.filter { it.group == "Kernel and security" },
                )
            }
            // Index 5
            item(key = "checks-regional") {
                CheckGroupCard(
                    group = "Regional variant",
                    checks = report.checks.filter { it.group == "Regional variant" },
                )
            }
            // Index 6
            item(key = "research") { ResearchCard(state.research, onOpenUrl) }
            // Index 7
            item(key = "limits") { LimitsCard(state.research) }
            // Index 8
            item(key = "alternatives") { OtherRoutesCard() }
            // Index 9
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
    val accent = when (report.targetVerdict) {
        ResearchTargetVerdict.MATCHED -> ZineColors.Primary
        ResearchTargetVerdict.POTENTIAL_MATCH -> ZineColors.Warning
        ResearchTargetVerdict.NOT_MATCHED -> ZineColors.Danger
    }
    val pillText = when (report.targetVerdict) {
        ResearchTargetVerdict.MATCHED -> "TARGET MATCHED"
        ResearchTargetVerdict.POTENTIAL_MATCH -> "POTENTIAL MATCH"
        ResearchTargetVerdict.NOT_MATCHED -> "NOT MATCHED"
    }
    val tone = when (report.targetVerdict) {
        ResearchTargetVerdict.MATCHED -> PillTone.POSITIVE
        ResearchTargetVerdict.POTENTIAL_MATCH -> PillTone.WARNING
        ResearchTargetVerdict.NOT_MATCHED -> PillTone.DANGER
    }
    val icon = if (report.targetVerdict == ResearchTargetVerdict.MATCHED) {
        Icons.Rounded.CheckCircle
    } else {
        Icons.Rounded.Warning
    }

    val identityLabel = when (report.identityVerdict) {
        IdentityVerdict.MATCHED -> "MATCHED"
        IdentityVerdict.MISMATCHED -> "NOT MATCHED"
    }
    val identityColor = if (report.identityVerdict == IdentityVerdict.MATCHED) ZineColors.Primary else ZineColors.Danger
    val regionalLabel = when (report.regionalVariant) {
        RegionalVariantState.SAME -> "SAME AS TARGET"
        RegionalVariantState.SUPPORTED_VARIANT -> "SUPPORTED VARIANT"
        RegionalVariantState.DIFFERENT -> "DIFFERENT"
        RegionalVariantState.UNKNOWN -> "UNKNOWN"
    }
    val regionalColor = when (report.regionalVariant) {
        RegionalVariantState.SAME -> ZineColors.Primary
        RegionalVariantState.SUPPORTED_VARIANT -> ZineColors.Primary
        RegionalVariantState.DIFFERENT -> ZineColors.Warning
        RegionalVariantState.UNKNOWN -> ZineColors.TextMuted
    }
    val targetLabel = when (report.targetVerdict) {
        ResearchTargetVerdict.MATCHED -> "MATCHED"
        ResearchTargetVerdict.POTENTIAL_MATCH -> "POTENTIAL MATCH"
        ResearchTargetVerdict.NOT_MATCHED -> "NOT MATCHED"
    }
    val kernelLabel = when (report.kernelCompatibility) {
        KernelCompatibilityState.UNVERIFIED -> "UNVERIFIED"
        KernelCompatibilityState.NOT_MATCHED -> "NOT MATCHED"
    }
    val kernelColor = if (report.kernelCompatibility == KernelCompatibilityState.UNVERIFIED) ZineColors.Warning else ZineColors.Danger
    val backendLabel = when (report.backendState) {
        BackendState.UNAVAILABLE -> "UNAVAILABLE"
    }
    val rootLabel = when (report.rootState) {
        RootState.NOT_ESTABLISHED -> "NOT VERIFIED"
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
                    Eyebrow("COMPATIBILITY STATUS", color = accent)
                    Pill(text = pillText, tone = tone, icon = icon)
                }
                VSpace(12.dp)
                StatusRow("Device identity", identityLabel, identityColor)
                StatusRow("Regional variant", regionalLabel, regionalColor)
                StatusRow("Research target", targetLabel, accent)
                StatusRow("Kernel compatibility", kernelLabel, kernelColor)
                StatusRow("Backend", backendLabel, ZineColors.Danger)
                StatusRow("Root availability", rootLabel, ZineColors.Danger)
                VSpace(10.dp)
                Text(
                    text = report.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZineColors.TextMuted,
                )
                VSpace(8.dp)
                val diff = report.differingChecks.size
                Text(
                    text = "${report.passedCount} / ${report.totalCount} checks passed" +
                        if (diff > 0) " · $diff regional difference${if (diff == 1) "" else "s"}" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZineColors.TextMuted,
                )
                VSpace(8.dp)
                Text(
                    text = "A target match does not enable root. ZineTempRoot $appVersion bundles no backend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZineColors.TextFaint,
                )
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = ZineColors.TextMuted,
        )
        Text(
            text = value,
            style = ZineMono.Tiny.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
            color = valueColor,
        )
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
        val different = checks.count { it.state == CheckState.DIFFERENT }
        Text(
            text = "$passed of ${checks.size} passed" +
                if (different > 0) " · $different difference${if (different == 1) "" else "s"}" else "",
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
    val accent = when (check.state) {
        CheckState.PASS -> ZineColors.Primary
        CheckState.FAIL -> ZineColors.Danger
        CheckState.DIFFERENT -> ZineColors.Warning
    }
    val label = when (check.state) {
        CheckState.PASS -> "PASS"
        CheckState.FAIL -> "FAIL"
        CheckState.DIFFERENT -> "DIFFERENT"
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        StatusIconCircle(
            icon = if (check.state == CheckState.PASS) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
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
                    text = label,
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
                color = if (check.state == CheckState.FAIL) ZineColors.Danger else ZineColors.TextMuted,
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
