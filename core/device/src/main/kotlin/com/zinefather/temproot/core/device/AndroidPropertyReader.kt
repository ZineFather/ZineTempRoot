package com.zinefather.temproot.core.device

import java.util.concurrent.TimeUnit

/** Reads read-only Android properties without a shell. */
interface PropertyReader {
    fun read(keys: Set<String>): Map<String, String>
}

/**
 * Calls `/system/bin/getprop <key>` for each requested key. A missing property
 * returns an empty string and an error or timeout returns no entry. Privileged
 * commands such as `su` are never used.
 */
class AndroidPropertyReader(
    private val getpropPath: String = "/system/bin/getprop",
    private val timeoutMs: Long = 1_000,
) : PropertyReader {

    override fun read(keys: Set<String>): Map<String, String> {
        val result = linkedMapOf<String, String>()
        for (key in keys) {
            readOne(key)?.let { result[key] = it }
        }
        return result
    }

    private fun readOne(key: String): String? = runCatching {
        val process = ProcessBuilder(getpropPath, key)
            .redirectErrorStream(true)
            .start()
        try {
            if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly()
                return@runCatching null
            }
            process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                reader.readText().trim().takeIf { it.isNotEmpty() }
            }
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }.getOrNull()
}
