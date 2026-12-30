package com.zinefather.temproot.core.device

/** Normalizes Samsung's `ro.build.version.oneui` property into a display value. */
object OneUiVersion {
    private val compactPattern = Regex("""\d{5,6}""")
    private val dottedPattern = Regex("""\d+(?:\.\d+)+""")

    fun format(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return ""

        if (compactPattern.matches(value)) {
            val major = value.substring(0, 1).toInt()
            val minor = value.substring(1, 3).toInt()
            val patch = value.substring(3).toInt()
            return if (patch == 0) "$major.$minor" else "$major.$minor.$patch"
        }

        if (dottedPattern.matches(value)) {
            val parts = value.split(".").mapNotNull { it.toIntOrNull() }
            return when {
                parts.size >= 3 && parts[2] != 0 -> "${parts[0]}.${parts[1]}.${parts[2]}"
                parts.size >= 2 -> "${parts[0]}.${parts[1]}"
                else -> value
            }
        }

        return value
    }
}
