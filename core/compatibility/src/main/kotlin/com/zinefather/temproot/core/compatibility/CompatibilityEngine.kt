package com.zinefather.temproot.core.compatibility

import com.zinefather.temproot.core.model.BackendState
import com.zinefather.temproot.core.model.CheckState
import com.zinefather.temproot.core.model.CompatibilityCheck
import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.GhostLockTargets
import com.zinefather.temproot.core.model.IdentityVerdict
import com.zinefather.temproot.core.model.KernelCompatibilityState
import com.zinefather.temproot.core.model.RegionalVariantState
import com.zinefather.temproot.core.model.ResearchTargetVerdict
import com.zinefather.temproot.core.model.RootState
import com.zinefather.temproot.core.model.TargetSpec

/**
 * Compares a device snapshot with firmware-exact research targets.
 *
 * Identity checks (model, codename, Android, One UI, build, kernel, security
 * patch) decide whether this is the right device. Regional checks (product,
 * full fingerprint, CSC) decide whether the regional variant matches the
 * research target exactly or is a supported regional variant of the same
 * firmware build. An unknown regional difference is reported as DIFFERENT and
 * yields a POTENTIAL_MATCH only. No result ever yields root.
 *
 * A matching kernel string is not proof that a payload works on this build.
 * Kernel compatibility stays UNVERIFIED until a reviewed payload is tested on
 * hardware. No backend is bundled, so backend state is UNAVAILABLE and root
 * state is NOT_ESTABLISHED.
 */
class CompatibilityEngine(
    private val targets: List<TargetSpec> = GhostLockTargets.ALL,
) {
    init {
        require(targets.isNotEmpty()) { "At least one target is required." }
    }

    fun evaluate(device: DeviceSnapshot): CompatibilityReport {
        val target = targets.maxByOrNull { identityScore(it, device) } ?: targets.first()

        val identityChecks = listOf(
            textCheck("manufacturer", IDENTITY, "Manufacturer", target.manufacturer, device.manufacturer, ignoreCase = true),
            textCheck("brand", IDENTITY, "Brand", target.brand, device.brand, ignoreCase = true),
            textCheck("model", IDENTITY, "Model", target.model, device.model, ignoreCase = true),
            textCheck("device", IDENTITY, "Codename", target.device, device.device, ignoreCase = true),
            textCheck("android", IDENTITY, "Android release", target.androidRelease, device.androidRelease),
            textCheck("oneui", IDENTITY, "One UI version", target.oneUiVersion, device.oneUiVersion),
            buildCheck(target, device),
            textCheck("kernel", KERNEL, "Kernel release", target.kernelVersion, device.kernelVersion),
            textCheck("security_patch", KERNEL, "Security patch", target.securityPatch, device.securityPatch),
        )

        val identityMatched = identityChecks.all { it.state == CheckState.PASS }
        val kernelMatched = identityChecks.first { it.id == "kernel" }.state == CheckState.PASS

        val targetProductSegment = target.fingerprint.split('/').getOrNull(1).orEmpty()
        val actualProductSegment = device.fingerprint.split('/').getOrNull(1).orEmpty()
        val actualProduct = device.product.trim()
        val actualFingerprint = device.fingerprint.trim()
        val acceptedVariantFingerprints = target.acceptedRegionalFingerprints
        val acceptedVariantProducts = acceptedVariantFingerprints
            .mapNotNull { it.split('/').getOrNull(1)?.trim()?.lowercase()?.takeIf(String::isNotEmpty) }
            .toSet()
        val productIsAcceptedVariant = actualProduct.isNotEmpty() &&
            acceptedVariantProducts.contains(actualProduct.lowercase()) &&
            acceptedVariantFingerprints.any { it.equals(actualFingerprint, ignoreCase = true) }

        val productDiffers = !actualProduct.equals(target.product.trim(), ignoreCase = true)
        val productSegmentDiffers = actualProductSegment.isNotBlank() &&
            !actualProductSegment.equals(targetProductSegment, ignoreCase = true)
        val fingerprintSegmentDiffers = device.fingerprint.split('/').size > 1 && productSegmentDiffers
        val regionDiffers = (productDiffers || productSegmentDiffers) && !productIsAcceptedVariant

        val regionalChecks = listOf(
            regionalProductCheck(target, device, identityMatched, regionDiffers, productIsAcceptedVariant),
            fingerprintCheck(target, device, identityMatched, regionDiffers, fingerprintSegmentDiffers, productIsAcceptedVariant),
            cscCheck(target, device),
        )

        val cscPassed = regionalChecks.first { it.id == "csc" }.state == CheckState.PASS
        val regionalFailed = regionalChecks.any { it.state == CheckState.FAIL }
        val regionalVariant = when {
            !identityMatched -> RegionalVariantState.UNKNOWN
            regionDiffers -> RegionalVariantState.DIFFERENT
            productIsAcceptedVariant -> RegionalVariantState.SUPPORTED_VARIANT
            else -> RegionalVariantState.SAME
        }
        val targetVerdict = when {
            !identityMatched || !cscPassed || regionalFailed -> ResearchTargetVerdict.NOT_MATCHED
            regionDiffers -> ResearchTargetVerdict.POTENTIAL_MATCH
            else -> ResearchTargetVerdict.MATCHED
        }

        val checks = identityChecks + regionalChecks
        val passedCount = checks.count { it.state == CheckState.PASS }

        val summary = when (targetVerdict) {
            ResearchTargetVerdict.MATCHED -> if (productIsAcceptedVariant) {
                "Device identity matches ${target.model} (${target.device}). Regional variant " +
                    "${device.product.ifBlank { "unknown" }} is a supported variant of the same firmware build. " +
                    "Kernel compatibility is unverified, no backend is attached and root is not established."
            } else {
                "Device identity and regional variant match ${target.id}. Kernel compatibility is unverified, " +
                    "no backend is attached and root is not established."
            }

            ResearchTargetVerdict.POTENTIAL_MATCH ->
                "Device identity matches ${target.model} (${target.device}). Regional variant differs: " +
                    "product ${device.product.ifBlank { "unknown" }}, expected ${target.product}. " +
                    "Research target is a potential match only. Kernel compatibility is unverified, " +
                    "no backend is attached and root is not established."

            ResearchTargetVerdict.NOT_MATCHED -> {
                val failed = checks.filter { it.state == CheckState.FAIL }
                if (identityMatched) {
                    "Device identity matches ${target.model} (${target.device}), but the regional CSC check failed. " +
                        "Research target is not matched."
                } else {
                    "Device identity does not match ${target.id}. Failed checks: " +
                        failed.joinToString(", ") { it.title } + "."
                }
            }
        }

        return CompatibilityReport(
            identityVerdict = if (identityMatched) IdentityVerdict.MATCHED else IdentityVerdict.MISMATCHED,
            regionalVariant = regionalVariant,
            targetVerdict = targetVerdict,
            kernelCompatibility = if (kernelMatched) {
                KernelCompatibilityState.UNVERIFIED
            } else {
                KernelCompatibilityState.NOT_MATCHED
            },
            backendState = BackendState.UNAVAILABLE,
            rootState = RootState.NOT_ESTABLISHED,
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
        target.androidRelease == device.androidRelease.trim(),
        target.oneUiVersion == device.oneUiVersion.trim(),
        target.buildNumber == buildCodeOf(device.buildNumber),
        target.kernelVersion == device.kernelVersion.trim(),
        target.securityPatch == device.securityPatch.trim(),
        target.fingerprint == device.fingerprint.trim(),
    ).count { it }

    /**
     * Identity check. An empty or unknown value fails closed.
     */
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
        return check(id, group, title, expected, cleaned, if (passed) CheckState.PASS else CheckState.FAIL)
    }

    private fun buildCheck(target: TargetSpec, device: DeviceSnapshot): CompatibilityCheck {
        val actual = device.buildNumber.trim()
        // Samsung reports Build.DISPLAY as "<base id>.<build number>", for example
        // "UP1A.231005.007.A528BXXSBGYI3". Compare the firmware build code.
        val buildCode = buildCodeOf(actual)
        val passed = buildCode.isNotEmpty() && buildCode == target.buildNumber
        return check(
            id = "build",
            group = IDENTITY,
            title = "Build number",
            expected = target.buildNumber,
            actual = actual,
            state = if (passed) CheckState.PASS else CheckState.FAIL,
        )
    }

    private fun buildCodeOf(buildDisplay: String): String = buildDisplay.trim().substringAfterLast('.')

    private fun regionalProductCheck(
        target: TargetSpec,
        device: DeviceSnapshot,
        identityMatched: Boolean,
        regionDiffers: Boolean,
        acceptedVariant: Boolean,
    ): CompatibilityCheck {
        val actual = device.product.trim()
        val passed = actual.isNotEmpty() && (actual.equals(target.product, ignoreCase = true) || acceptedVariant)
        val state = when {
            passed -> CheckState.PASS
            identityMatched && regionDiffers && actual.isNotEmpty() -> CheckState.DIFFERENT
            else -> CheckState.FAIL
        }
        val note = when {
            passed && acceptedVariant ->
                "Supported regional variant of the same firmware build and kernel. No root run exists for this variant yet."
            state == CheckState.PASS -> null
            state == CheckState.DIFFERENT ->
                "Regional product differs from the EEA target. The research harness gates on the kernel release, " +
                    "not on this product, so this is a potential match. No run exists for this variant."
            else -> "Product is missing or the identity does not match. This cannot be treated as a regional variant."
        }
        return check(
            id = "product",
            group = REGIONAL,
            title = "Product",
            expected = target.product,
            actual = actual,
            state = state,
            note = note,
        )
    }

    private fun fingerprintCheck(
        target: TargetSpec,
        device: DeviceSnapshot,
        identityMatched: Boolean,
        regionDiffers: Boolean,
        fingerprintSegmentDiffers: Boolean,
        acceptedVariant: Boolean,
    ): CompatibilityCheck {
        val actual = device.fingerprint.trim()
        val passed = actual.isNotEmpty() && (actual == target.fingerprint || acceptedVariant)
        val state = when {
            passed -> CheckState.PASS
            identityMatched && regionDiffers && fingerprintSegmentDiffers -> CheckState.DIFFERENT
            else -> CheckState.FAIL
        }
        val note = when {
            acceptedVariant ->
                "Supported regional fingerprint for the same firmware build and kernel. " +
                    "It is not proof that a payload is safe on this variant."
            state == CheckState.PASS -> null
            state == CheckState.DIFFERENT ->
                "The fingerprint product segment differs from the EEA target. This is the regional variant, not a " +
                    "separate firmware identity. It is not proof that a payload is safe on this variant."
            else -> null
        }
        return check(
            id = "fingerprint",
            group = REGIONAL,
            title = "Full fingerprint",
            expected = target.fingerprint,
            actual = actual,
            state = state,
            note = note,
        )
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

        return check("csc", REGIONAL, "CSC sales code", expected, actual, if (passed) CheckState.PASS else CheckState.FAIL, note)
    }

    private fun check(
        id: String,
        group: String,
        title: String,
        expected: String,
        actual: String,
        state: CheckState,
        note: String? = null,
    ): CompatibilityCheck = CompatibilityCheck(
        id = id,
        group = group,
        title = title,
        expected = expected,
        actual = actual.ifBlank { "Not available (empty)" },
        state = state,
        note = note,
    )

    private companion object {
        const val IDENTITY = "Device identity"
        const val KERNEL = "Kernel and security"
        const val REGIONAL = "Regional variant"
        val CscPattern = Regex("[A-Z0-9]{3}")
    }
}
