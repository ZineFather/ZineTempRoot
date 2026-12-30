package com.zinefather.temproot.core.session

import com.zinefather.temproot.core.model.RootSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

@Serializable
data class PersistedSessionState(
    val bootId: String? = null,
    val session: RootSession? = null,
    val diagnosticOnly: Boolean = true,
)

interface SessionStore {
    suspend fun load(): PersistedSessionState?
    suspend fun save(state: PersistedSessionState)
}

/** Stores the small session record in the app's private files directory. */
class FileSessionStore(
    private val file: File,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    },
) : SessionStore {

    override suspend fun load(): PersistedSessionState? = withContext(Dispatchers.IO) {
        if (!file.isFile) return@withContext null
        runCatching { json.decodeFromString<PersistedSessionState>(file.readText()) }.getOrNull()
    }

    override suspend fun save(state: PersistedSessionState) = withContext(Dispatchers.IO) {
        writeTextAtomically(file, json.encodeToString(state))
    }
}

internal fun writeTextAtomically(file: File, text: String) {
    file.parentFile?.mkdirs()
    val temp = File(file.parentFile, "${file.name}.tmp")
    temp.writeText(text)
    runCatching {
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }.onFailure {
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

interface BootIdProvider {
    suspend fun currentBootId(): String?
}

/**
 * Reads the Linux boot ID. A changed boot ID means the phone rebooted. The app
 * fails closed when this value is unavailable for a root request.
 */
class ProcfsBootIdProvider(
    private val path: String = "/proc/sys/kernel/random/boot_id",
) : BootIdProvider {
    override suspend fun currentBootId(): String? = withContext(Dispatchers.IO) {
        runCatching { File(path).readText().trim().takeIf { it.isNotEmpty() } }.getOrNull()
    }
}
