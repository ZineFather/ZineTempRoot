package com.zinefather.temproot.core.model

enum class CheckState {
    PASS,
    FAIL,
}

enum class CompatibilityVerdict {
    EXACT_MATCH,
    INCOMPATIBLE,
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
    val verdict: CompatibilityVerdict,
    val targetId: String,
    val targetDisplayName: String,
    val targetFingerprint: String,
    val checks: List<CompatibilityCheck>,
    val passedCount: Int,
    val totalCount: Int,
    val summary: String,
) {
    val isExactMatch: Boolean
        get() = verdict == CompatibilityVerdict.EXACT_MATCH

    val failedChecks: List<CompatibilityCheck>
        get() = checks.filter { it.state == CheckState.FAIL }
}
