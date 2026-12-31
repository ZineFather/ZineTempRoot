package com.zinefather.temproot.session

import android.content.pm.PackageManager
import com.zinefather.temproot.core.session.ProviderAvailability
import com.zinefather.temproot.core.session.ProviderResult
import com.zinefather.temproot.core.session.RootProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

/**
 * Shizuku is a user-authorized execution provider. It offers shell-level access
 * through the Shizuku service. It is NOT root: it does not grant UID 0 to the
 * app process, and it must never be confused with a verified root backend.
 *
 * This build bundles no temporary-root backend, so [requestRoot] always reports
 * that no backend is available. Shizuku status is still reported honestly.
 */
class ShizukuRootProvider : RootProvider {

    override val displayName: String = "Shizuku shell"

    override suspend fun availability(): ProviderAvailability = withContext(Dispatchers.IO) {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            return@withContext ProviderAvailability(
                attached = false,
                providerId = "shizuku",
                displayName = displayName,
                reason = "Shizuku is not running. Start it first (wireless debugging).",
            )
        }
        val permissionGranted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!permissionGranted) {
            return@withContext ProviderAvailability(
                attached = false,
                providerId = "shizuku",
                displayName = displayName,
                reason = "Shizuku is running. Permission not granted yet.",
            )
        }
        ProviderAvailability(
            attached = false,
            providerId = "shizuku",
            displayName = displayName,
            reason = "Shizuku is running and permitted. It provides shell-level access only, not root. " +
                "No temporary-root backend is bundled in this build.",
        )
    }

    override suspend fun requestRoot(bootId: String): ProviderResult =
        ProviderResult.Failure(
            "NO_TEMP_ROOT_BACKEND",
            "Shizuku provides shell-level access, not root. No temporary-root backend is bundled for this device.",
        )

    override suspend fun endRoot() = Unit
}
