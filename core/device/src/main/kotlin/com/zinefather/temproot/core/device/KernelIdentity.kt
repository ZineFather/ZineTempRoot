package com.zinefather.temproot.core.device

/** Extracts the kernel release token from `os.version` or `/proc/version`. */
object KernelIdentity {
    private val releasePattern = Regex("""(\d+\.\d+\.\d+(?:-[^\s]+)?)""")

    fun extractRelease(raw: String): String? =
        releasePattern.find(raw)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }

    fun matches(raw: String, expected: String): Boolean =
        extractRelease(raw) == expected
}
