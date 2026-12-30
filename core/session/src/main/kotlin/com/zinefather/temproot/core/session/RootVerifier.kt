package com.zinefather.temproot.core.session

import com.zinefather.temproot.core.model.RootVerification
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun interface RootVerifier {
    suspend fun verify(): RootVerification
}

/**
 * Independent, read-only proof check.
 *
 * The app process counts as verified only when both real and effective UID are
 * 0, CAP_DAC_OVERRIDE is effective in the same process, and its SELinux context
 * is readable. UID and capability data come from `/proc/self/status`. The
 * SELinux context comes from `/proc/self/attr/current`. No command is executed.
 */
class ProcfsRootVerifier(
    private val statusPath: String = "/proc/self/status",
    private val contextPath: String = "/proc/self/attr/current",
    private val clock: EpochClock = SystemEpochClock,
) : RootVerifier {

    override suspend fun verify(): RootVerification = withContext(Dispatchers.IO) {
        val checkedAt = clock.now()
        val status = readLimited(statusPath)
        val reasons = mutableListOf<String>()

        val uidValues = UidPattern.find(status.orEmpty())
            ?.groupValues
            ?.drop(1)
            ?.mapNotNull { it.toIntOrNull() }
            .orEmpty()
        val uid = uidValues.getOrNull(0)
        val euid = uidValues.getOrNull(1)

        val capEffRaw = CapEffPattern.find(status.orEmpty())?.groupValues?.getOrNull(1)
        val caps = capEffRaw?.let { runCatching { java.lang.Long.parseUnsignedLong(it, 16) }.getOrNull() }
        val hasDacOverride = caps != null && (caps and CAP_DAC_OVERRIDE_MASK) != 0L

        val selinuxContext = readLimited(contextPath)?.trim()?.takeIf { it.isNotEmpty() }

        if (status == null) reasons += "Cannot read $statusPath."
        if (uid == null || euid == null) reasons += "UID fields are missing from $statusPath."
        if (status != null && uid != null && euid != null && (uid != 0 || euid != 0)) {
            reasons += "The app process is not running as uid 0."
        }
        if (status != null && capEffRaw == null) reasons += "CapEff is missing from $statusPath."
        if (status != null && capEffRaw != null && !hasDacOverride) {
            reasons += "CAP_DAC_OVERRIDE is not effective."
        }
        if (selinuxContext == null) reasons += "The SELinux context is not readable."

        val verified = reasons.isEmpty() && uid == 0 && euid == 0 && hasDacOverride && selinuxContext != null

        RootVerification(
            checkedAtEpochMs = checkedAt,
            uid = uid,
            effectiveUid = euid,
            hasDacOverride = hasDacOverride,
            capabilitiesHex = capEffRaw,
            selinuxContext = selinuxContext,
            verified = verified,
            reasons = if (verified) emptyList() else reasons.ifEmpty { listOf("Root was not verified.") },
            source = "procfs",
        )
    }

    private fun readLimited(path: String, maxChars: Int = 4_096): String? = runCatching {
        val file = File(path)
        if (!file.canRead()) return@runCatching null
        file.bufferedReader(Charsets.UTF_8).use { reader ->
            val buffer = CharArray(maxChars)
            val count = reader.read(buffer)
            if (count <= 0) null else String(buffer, 0, count)
        }
    }.getOrNull()

    private companion object {
        val UidPattern = Regex("""^Uid:\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)""", RegexOption.MULTILINE)
        val CapEffPattern = Regex("""^CapEff:\s+([0-9a-fA-F]+)""", RegexOption.MULTILINE)

        /** CAP_DAC_OVERRIDE is capability number 1. */
        const val CAP_DAC_OVERRIDE_MASK = 1L shl 1
    }
}
