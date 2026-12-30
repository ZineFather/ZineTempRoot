package com.zinefather.temproot.core.session

import com.zinefather.temproot.core.model.LogCategory
import com.zinefather.temproot.core.model.LogEntry
import com.zinefather.temproot.core.model.LogLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

interface LogStore {
    suspend fun load(): List<LogEntry>
    suspend fun save(entries: List<LogEntry>)
}

/** Stores log entries as JSON in the app's private files directory. */
class FileLogStore(
    private val file: File,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
) : LogStore {

    override suspend fun load(): List<LogEntry> = withContext(Dispatchers.IO) {
        if (!file.isFile) return@withContext emptyList()
        runCatching { json.decodeFromString<List<LogEntry>>(file.readText()) }.getOrDefault(emptyList())
    }

    override suspend fun save(entries: List<LogEntry>) = withContext(Dispatchers.IO) {
        writeTextAtomically(file, json.encodeToString(entries))
    }
}

/**
 * Local session log with a hard entry limit. Messages are written by app code.
 * Raw exception text, account data, serial numbers and identifiers are never
 * added here.
 */
class SessionLog(
    private val store: LogStore,
    private val clock: EpochClock = SystemEpochClock,
    private val maxEntries: Int = 250,
) {
    private val mutex = Mutex()
    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    suspend fun load() {
        mutex.withLock {
            val loaded = runCatching { store.load() }.getOrDefault(emptyList())
            _entries.value = loaded.takeLast(maxEntries)
        }
    }

    suspend fun append(level: LogLevel, category: LogCategory, message: String) {
        mutex.withLock {
            val entry = LogEntry(
                id = UUID.randomUUID().toString(),
                timestampEpochMs = clock.now(),
                level = level,
                category = category,
                message = message.replace('\n', ' ').take(MAX_MESSAGE_LENGTH),
            )
            val next = (_entries.value + entry).takeLast(maxEntries)
            _entries.value = next
            runCatching { store.save(next) }
        }
    }

    suspend fun clear() {
        mutex.withLock {
            _entries.value = emptyList()
            runCatching { store.save(emptyList()) }
        }
    }

    private companion object {
        const val MAX_MESSAGE_LENGTH = 500
    }
}
