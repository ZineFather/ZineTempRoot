package com.zinefather.temproot.core.compatibility

import com.zinefather.temproot.core.model.CheckState
import com.zinefather.temproot.core.model.CompatibilityCheck
import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.CompatibilityVerdict
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.GhostLockTargets
import com.zinefather.temproot.core.model.TargetSpec

/**
 * Compares a device snapshot with firmware-exact research targets.
 *
 * Every mandatory field must match. A matching model name, a similar kernel or
 * a newer security patch does not make a device compatible.
 */
class CompatibilityEngine(
    private val targets: List<TargetSpec> = GhostLockTargets.ALL,
) {
    init {
        require(targets.isNotEmpty()) { "At least one target is required." }
    }

    fun evaluate(device: DeviceSnapshot): CompatibilityReport {
        val target = targets.maxByOrNull { identityScore(it, device) } ?: targets.first()

        val checks = buildList {
            add(textCheck("manufacturer", FIRMWARE, "Manufacturer", target.manufacturer, device.manufacturer, ignoreCase = true))
            add(textCheck("brand", FIRMWARE, "Brand", target.brand, device.brand, ignoreCase = true))
            add(textCheck("model", FIRMWARE, "Model", target.model, device.model, ignoreCase = true))
            add(textCheck("device", FIRMWARE, "Codename", target.device, device.device, ignoreCase = true))
            add(textCheck("product", FIRMWARE, "Product", target.product, device.product, ignoreCase = true))
            add(
                check(
                    id = "fingerprint",
                    group = FIRMWARE,
                    title = "Full fingerprint",
                    expected = target.fingerprint,
                    actual = device.fingerprint,
                    passed = device.fingerprint.isNotBlank() && device.fingerprint == target.fingerprint,
                )
            )
            add(textCheck("android", FIRMWARE, "Android release", target.androidRelease, device.androidRelease))
            add(textCheck("oneui", FIRMWARE, "One UI version", target.oneUiVersion, device.oneUiVersion))
            add(textCheck("build", FIRMWARE, "Build number", target.buildNumber, device.buildNumber))
            add(textCheck("kernel", KERNEL_AND_REGION, "Kernel release", target.kernelVersion, device.kernelVersion))
            add(
                textCheck(
                    id = "security_patch",
                    group = KERNEL_AND_REGION,
                    title = "Security patch",
                    expected = target.securityPatch,
                    actual = device.securityPatch,
                )
            )
            add(cscCheck(target, device))
        }

        val passedCount = checks.count { it.state == CheckState.PASS }
        val failed = checks.filter { it.state == CheckState.FAIL }
        val exact = failed.isEmpty()

        val summary = if (exact) {
            "All $passedCount firmware checks passed for ${target.id}."
        } else {
            "Firmware does not match ${target.id}. Failed checks: " +
                failed.joinToString(", ") { it.title } + "."
        }

        return CompatibilityReport(
            verdict = if (exact) CompatibilityVerdict.EXACT_MATCH else CompatibilityVerdict.INCOMPATIBLE,
            targetId = target.id,
            targetDisplayName = target.displayName,
            targetFingerprint = target.fingerprint,
            checks = checks,
            passedCount = passedCount,
            totalCount = checks.size,
            summary = summary,
        )
    }

    private fun identityScore(target: TargetSpec, device: DeviceSnapshot): Int = listOf(
        target.manufacturer.equals(device.manufacturer.trim(), ignoreCase = true),
        target.brand.equals(device.brand.trim(), ignoreCase = true),
        target.model.equals(device.model.trim(), ignoreCase = true),
        target.device.equals(device.device.trim(), ignoreCase = true),
        target.product.equals(device.product.trim(), ignoreCase = true),
        target.buildNumber == device.buildNumber.trim(),
        target.kernelVersion == device.kernelVersion.trim(),
        target.fingerprint == device.fingerprint.trim(),
    ).count { it }

    private fun textCheck(
        id: String,
        group: String,
        title: String,
        expected: String,
        actual: String,
        ignoreCase: Boolean = false,
    ): CompatibilityCheck {
        val cleaned = actual.trim()
        val passed = cleaned.isNotEmpty() && cleaned.equals(expected, ignoreCase = ignoreCase)
        return check(id, group, title, expected, cleaned, passed)
    }

    private fun cscCheck(target: TargetSpec, device: DeviceSnapshot): CompatibilityCheck {
        val actual = device.cscSalesCode.trim().uppercase()
        val allowed = target.acceptedCscSalesCodes?.map { it.trim().uppercase() }?.toSet()
        val expected = allowed?.joinToString(", ") ?: "3-character Samsung sales code; region is bound by the fingerprint product segment"
        val shapeIsValid = CscPattern.matches(actual)
        val allowedIsValid = allowed == null || allowed.contains(actual)
        val passed = shapeIsValid && allowedIsValid

        val note = when {
            actual.isEmpty() -> "CSC sales code is required. The target cannot be verified without it."
            !shapeIsValid -> "CSC sales code has an unexpected format."
            !allowedIsValid -> "CSC sales code is not in this target's allowed set."
            allowed == null -> "CSC is present. This target does not hardcode a sales-code list; the fingerprint binds the EEA product."
            else -> null
        }

        return check("csc", KERNEL_AND_REGION, "CSC sales code", expected, actual, passed, note)
    }

    private fun check(
        id: String,
        group: String,
        title: String,
        expected: String,
        actual: String,
        passed: Boolean,
        note: String? = null,
    ): CompatibilityCheck = CompatibilityCheck(
        id = id,
        group = group,
        title = title,
        expected = expected,
        actual = actual.ifBlank { "Not available (empty)" },
        state = if (passed) CheckState.PASS else CheckState.FAIL,
        note = note,
    )

    private companion object {
        const val FIRMWARE = "Firmware identity"
        const val KERNEL_AND_REGION = "Kernel and region"
        val CscPattern = Regex("[A-Z0-9]{3}")
    }
}
