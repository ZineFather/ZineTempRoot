package com.zinefather.temproot.core.diagnostics

import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.LogEntry
import com.zinefather.temproot.core.model.ResearchStatus
import com.zinefather.temproot.core.model.RootVerification
import com.zinefather.temproot.core.model.SessionState
import com.zinefather.temproot.core.session.SessionSnapshot
import java.time.Instant

/**
 * Builds a plain-text diagnostic report. It contains only data already shown in
 * the app: firmware identity, compatibility checks, research status, root
 * session state and the local session log.
 *
 * It does not collect or include serial numbers, IMEI, phone number, accounts,
 * location, installed apps or usage data.
 */
class DiagnosticReportBuilder {

    fun build(
        generatedAtEpochMs: Long,
        appVersion: String,
        device: DeviceSnapshot?,
        report: CompatibilityReport?,
        research: ResearchStatus,
        session: SessionSnapshot,
        logs: List<LogEntry>,
    ): String = buildString {
        appendLine("ZineTempRoot diagnostic report")
        appendLine("Format: 1")
        appendLine("Generated (UTC): ${utc(generatedAtEpochMs)}")
        appendLine("App version: $appVersion")
        appendLine("Diagnostic-only mode: ${onOff(session.diagnosticOnly)}")
        appendLine("Root backend: ${if (session.availability.attached) "${session.availability.providerId} (attached)" else "not attached"}")
        appendLine()

        appendLine("[Device snapshot]")
        if (device == null) {
            appendLine("Status: not available (device scan did not complete)")
        } else {
            appendLine("Manufacturer: ${orUnknown(device.manufacturer)}")
            appendLine("Brand: ${orUnknown(device.brand)}")
            appendLine("Model: ${orUnknown(device.model)}")
            appendLine("Codename: ${orUnknown(device.device)}")
            appendLine("Product: ${orUnknown(device.product)}")
            appendLine("Fingerprint: ${orUnknown(device.fingerprint)}")
            appendLine("Android release: ${orUnknown(device.androidRelease)} (SDK ${device.sdkInt})")
            appendLine("One UI version: ${orUnknown(device.oneUiVersion)}")
            appendLine("Build number: ${orUnknown(device.buildNumber)}")
            appendLine("Kernel release: ${orUnknown(device.kernelVersion)}")
            appendLine("Security patch: ${orUnknown(device.securityPatch)}")
            appendLine("CSC sales code: ${orUnknown(device.cscSalesCode)}")
            appendLine("CSC country code: ${orUnknown(device.cscCountryCode)}")
            appendLine("Platform: ${device.platformLabel}")
            appendLine("Bootloader lock property: ${device.bootloaderLockLabel}")
            appendLine("Verified boot state property: ${device.verifiedBootLabel}")
            appendLine("SELinux: ${device.selinuxLabel}")
            appendLine("Boot ID readable: ${if (device.bootId != null) "yes" else "no"}")
            appendLine("Bootloader version: ${orUnknown(device.bootloader)}")
        }
        appendLine()

        appendLine("[Compatibility]")
        if (report == null) {
            appendLine("Verdict: not available (device scan did not complete)")
        } else {
            appendLine("Target: ${report.targetId} (${report.targetDisplayName})")
            appendLine("Device identity: ${report.identityVerdict}")
            appendLine("Regional variant: ${report.regionalVariant}")
            appendLine("Research target: ${report.targetVerdict}")
            appendLine("Kernel compatibility: ${report.kernelCompatibility}")
            appendLine("Backend: ${report.backendState}")
            appendLine("Root availability: ${report.rootState}")
            appendLine("Checks passed: ${report.passedCount}/${report.totalCount}")
            appendLine("Regional differences: ${report.differingChecks.joinToString(", ") { it.id }.ifBlank { "none" }}")
            appendLine("Summary: ${report.summary}")
            appendLine("Target fingerprint: ${report.targetFingerprint}")
            for (check in report.checks) {
                appendLine("- [${check.state}] ${check.title}: expected='${check.expected}' actual='${check.actual}'")
            }
        }
        appendLine()

        appendLine("[Research status]")
        appendLine("Title: ${research.title} (${research.cveId})")
        appendLine("Target: ${research.targetId}")
        appendLine("Stage: ${research.stageId}")
        appendLine("Backend bundled: ${if (research.backendBundled) "yes" else "no"}")
        appendLine("Status: ${research.statusLabel} - ${research.statusSummary}")
        appendLine("Evidence: ${research.evidenceLevel}")
        appendLine("Source: ${research.sourceUrl}")
        appendLine("Documents checked on: ${research.documentsCheckedOn}")
        appendLine()

        appendLine("[Root session]")
        val stored = session.session
        appendLine("Session manager initialized: ${if (session.initialized) "yes" else "no"}")
        appendLine("State: ${stored?.state ?: SessionState.IDLE}")
        appendLine("Session ID: ${stored?.id ?: "none"}")
        appendLine("Provider: ${stored?.providerId ?: session.availability.providerId}")
        appendLine("Started (UTC): ${stored?.startedAtEpochMs?.let(::utc) ?: "n/a"}")
        appendLine("Ended (UTC): ${stored?.endedAtEpochMs?.let(::utc) ?: "n/a"}")
        appendLine("End reason: ${stored?.endReason?.name ?: "none"}")
        appendLine("Detail: ${stored?.detail ?: "none"}")
        appendLine("Kernel boot ID readable: ${if (session.bootIdTracked) "yes" else "no"}")
        appendLine("Diagnostic-only mode: ${onOff(session.diagnosticOnly)}")
        appendLine("Backend reason: ${session.availability.reason}")
        appendLine()

        appendLine("[Root verification]")
        val verification = session.lastVerification ?: stored?.verification
        if (verification == null) {
            appendLine("No independent verification has run in this app session.")
        } else {
            appendVerification(verification)
        }
        appendLine()

        appendLine("[Session log]")
        if (logs.isEmpty()) {
            appendLine("No log entries.")
        } else {
            for (entry in logs) {
                appendLine("${utc(entry.timestampEpochMs)} [${entry.level}/${entry.category}] ${entry.message}")
            }
        }
        appendLine()
        appendLine("Privacy: This report is built on the phone and is shared only when the user chooses. It collects no serial number, IMEI, phone number, accounts, location, installed-app list or usage data.")
    }

    private fun StringBuilder.appendVerification(verification: RootVerification) {
        appendLine("Checked (UTC): ${utc(verification.checkedAtEpochMs)}")
        appendLine("Result: ${if (verification.verified) "VERIFIED" else "NOT VERIFIED"}")
        appendLine("UID: ${verification.uid ?: "unavailable"}")
        appendLine("Effective UID: ${verification.effectiveUid ?: "unavailable"}")
        appendLine("Effective capabilities: ${verification.capabilitiesHex ?: "unavailable"}")
        appendLine("CAP_DAC_OVERRIDE effective: ${if (verification.hasDacOverride) "yes" else "no"}")
        appendLine("SELinux context: ${verification.selinuxContext ?: "unavailable"}")
        appendLine("Source: ${verification.source}")
        appendLine("Reasons: ${verification.reasons.joinToString(" ").ifBlank { "none" }}")
    }

    private fun utc(epochMs: Long): String = runCatching { Instant.ofEpochMilli(epochMs).toString() }
        .getOrDefault("epoch:${epochMs}ms")

    private fun onOff(value: Boolean): String = if (value) "on" else "off"

    private fun orUnknown(value: String): String = value.ifBlank { "not available" }
}
