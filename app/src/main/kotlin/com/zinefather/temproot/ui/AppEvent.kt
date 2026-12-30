package com.zinefather.temproot.ui

sealed interface AppEvent {
    data class Message(val text: String) : AppEvent
    data class ShareReport(val text: String) : AppEvent
    data class CopyReport(val text: String) : AppEvent
}
