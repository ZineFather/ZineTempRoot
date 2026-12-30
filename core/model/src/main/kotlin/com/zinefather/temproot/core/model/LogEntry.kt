package com.zinefather.temproot.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class LogLevel {
    INFO,
    WARN,
    ERROR,
    SECURITY,
}

@Serializable
enum class LogCategory {
    APP,
    DEVICE,
    COMPATIBILITY,
    SESSION,
    VERIFICATION,
    DIAGNOSTICS,
    SECURITY,
}

@Serializable
data class LogEntry(
    val id: String,
    val timestampEpochMs: Long,
    val level: LogLevel,
    val category: LogCategory,
    val message: String,
)
