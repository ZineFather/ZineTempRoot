package com.zinefather.temproot.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppTab(val label: String) {
    DASHBOARD("Overview"),
    COMPATIBILITY("Checks"),
    SESSION("Session"),
    DIAGNOSTICS("Diagnostics"),
}

val AppTab.icon: ImageVector
    get() = when (this) {
        AppTab.DASHBOARD -> Icons.Rounded.Home
        AppTab.COMPATIBILITY -> Icons.Rounded.CheckCircle
        AppTab.SESSION -> Icons.Rounded.Lock
        AppTab.DIAGNOSTICS -> Icons.AutoMirrored.Rounded.List
    }
