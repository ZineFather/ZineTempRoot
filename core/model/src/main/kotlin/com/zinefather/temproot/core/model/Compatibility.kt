package com.zinefather.temproot.core.model

enum class CheckState {
    PASS,
    FAIL,

    /** Expected for the target, but a documented regional difference, not a failed identity check. */
    DIFFERENT,
}

/** Result of the device-identity checks only (model, build, kernel and platform). */
enum class IdentityVerdict {
    MATCHED,
    MISMATCHED,
}

/** Whether the device's regional product matches the research target's regional product. */
enum class RegionalVariantState {
    SAME,

    /** Same firmware build and kernel, but a different accepted regional product (for example XX/XSG). */
    SUPPORTED_VARIANT,
    DIFFERENT,
    UNKNOWN,
}

/** Result of comparing the device with the research target. */
enum class ResearchTargetVerdict {
    MATCHED,
    POTENTIAL_MATCH,
    NOT_MATCHED,
}

/**
 * Kernel compatibility is never "verified" from a string match alone. A matching
 * kernel release is only a starting point; a reviewed payload run on hardware is
 * required to verify it.
 */
enum class KernelCompatibilityState {
    UNVERIFIED,
    NOT_MATCHED,
}

enum class BackendState {
    UNAVAILABLE,
}

enum class RootState {
    NOT_ESTABLISHED,
}

data class CompatibilityCheck(
    val id: String,
    val group: String,
    val title: String,
    val expected: String,
    val actual: String,
    val state: CheckState,
    val note: String? = null,
)

data class CompatibilityReport(
    val identityVerdict: IdentityVerdict,
    val regionalVariant: RegionalVariantState,
    val targetVerdict: ResearchTargetVerdict,
    val kernelCompatibility: KernelCompatibilityState,
    val backendState: BackendState,
    val rootState: RootState,
    val targetId: String,
    val targetDisplayName: String,
    val targetFingerprint: String,
    val checks: List<CompatibilityCheck>,
    val passedCount: Int,
    val totalCount: Int,
    val summary: String,
) {
    /** True when identity, CSC and regional variant (exact or supported variant) all match the target. */
    val isExactMatch: Boolean
        get() = targetVerdict == ResearchTargetVerdict.MATCHED

    val failedChecks: List<CompatibilityCheck>
        get() = checks.filter { it.state == CheckState.FAIL }

    val differingChecks: List<CompatibilityCheck>
        get() = checks.filter { it.state == CheckState.DIFFERENT }
}
