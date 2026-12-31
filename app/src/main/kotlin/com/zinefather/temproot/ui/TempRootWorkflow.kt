package com.zinefather.temproot.ui

import com.zinefather.temproot.backend.Prerequisite
import com.zinefather.temproot.core.model.RootVerification

enum class TempRootStep {
    IDLE,
    DETECTING_DEVICE,
    CHECKING_PROVIDERS,
    REQUESTING_PERMISSIONS,
    CHECKING_BACKEND,
    STARTING_SESSION,
    VERIFYING,
    DONE,
}

data class TempRootResult(
    val step: TempRootStep = TempRootStep.IDLE,
    val running: Boolean = false,
    val success: Boolean = false,
    val message: String = "",
    val detail: String? = null,
    val verification: RootVerification? = null,
    val prerequisites: List<Prerequisite> = emptyList(),
)
