package com.zinefather.temproot.ui

import com.zinefather.temproot.core.model.CompatibilityReport
import com.zinefather.temproot.core.model.DeviceSnapshot
import com.zinefather.temproot.core.model.GhostLockResearch
import com.zinefather.temproot.core.model.LogEntry
import com.zinefather.temproot.core.model.ResearchStatus
import com.zinefather.temproot.core.session.SessionSnapshot
import com.zinefather.temproot.ui.TempRootResult

data class AppUiState(
    val loading: Boolean = true,
    val device: DeviceSnapshot? = null,
    val report: CompatibilityReport? = null,
    val scanError: String? = null,
    val scanning: Boolean = false,
    val research: ResearchStatus = GhostLockResearch.A52S,
    val session: SessionSnapshot = SessionSnapshot(),
    val logs: List<LogEntry> = emptyList(),
    val appVersion: String = "",
    val tempRoot: TempRootResult = TempRootResult(),
)
