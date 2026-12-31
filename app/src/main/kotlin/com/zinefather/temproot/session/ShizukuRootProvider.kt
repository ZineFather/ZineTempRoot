package com.zinefather.temproot.session

import android.content.pm.PackageManager
import com.zinefather.temproot.core.session.ProviderAvailability
import com.zinefather.temproot.core.session.ProviderResult
import com.zinefather.temproot.core.session.RootProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess

class ShizukuRootProvider(
    private val configStore: SharedPrefsPayloadConfigStore,
) : RootProvider {

    override val displayName: String = "Shizuku shell"

    override suspend fun availability(): ProviderAvailability = withContext(Dispatchers.IO) {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            return@withContext ProviderAvailability(
                attached = false,
                providerId = "shizuku",
                displayName = displayName,
                reason = "Shizuku is not running. Start it first (wireless debugging or root).",
            )
        }
        val permissionGranted = runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        if (!permissionGranted) {
            return@withContext ProviderAvailability(
                attached = false,
                providerId = "shizuku",
                displayName = displayName,
                reason = "Shizuku permission not granted. Grant it in the Shizuku app.",
            )
        }
        val config = configStore.load()
        if (config.payloadPath.isBlank() || config.expectedHash.isBlank()) {
            return@withContext ProviderAvailability(
                attached = false,
                providerId = "shizuku",
                displayName = displayName,
                reason = "Shizuku is ready. Configure payload path and expected SHA-256 before running.",
            )
        }
        if (!isSafePath(config.payloadPath)) {
            return@withContext ProviderAvailability(
                attached = false,
                providerId = "shizuku",
                displayName = displayName,
                reason = "Payload path contains unsafe characters.",
            )
        }
        ProviderAvailability(
            attached = true,
            providerId = "shizuku",
            displayName = displayName,
            reason = "Shizuku is running and permitted. Payload configured. App-process root still needs independent verification.",
        )
    }

    override suspend fun requestRoot(bootId: String): ProviderResult = withContext(Dispatchers.IO) {
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            return@withContext ProviderResult.Failure("SHIZUKU_DOWN", "Shizuku is not running.")
        }
        val permissionGranted = runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        if (!permissionGranted) {
            return@withContext ProviderResult.Failure("NO_PERMISSION", "Shizuku permission not granted.")
        }
        val config = configStore.load()
        if (config.payloadPath.isBlank() || config.expectedHash.isBlank()) {
            return@withContext ProviderResult.Failure("NO_CONFIG", "Payload path and expected SHA-256 are required.")
        }
        if (!isSafePath(config.payloadPath)) {
            return@withContext ProviderResult.Failure("BAD_PATH", "Payload path contains unsafe characters.")
        }

        val actualHash = runShell("sha256sum ${config.payloadPath}")
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
            ?.lowercase()
        if (actualHash == null) {
            return@withContext ProviderResult.Failure("HASH_CHECK_FAILED", "Could not read payload hash. Check the path and Shizuku access.")
        }
        if (actualHash != config.expectedHash.trim().lowercase()) {
            return@withContext ProviderResult.Failure(
                "HASH_MISMATCH",
                "Payload hash $actualHash does not match expected ${config.expectedHash}.",
            )
        }

        val process = try {
            newProcess(arrayOf("sh", "-c", "chmod +x ${config.payloadPath} && ${config.payloadPath}"), null, null)
                ?: return@withContext ProviderResult.Failure("EXEC_FAILED", "Could not start payload: newProcess unavailable.")
        } catch (t: Throwable) {
            return@withContext ProviderResult.Failure("EXEC_FAILED", "Could not start payload: ${t.message?.take(120)}")
        }

        val stdout = StringBuilder()
        val stderr = StringBuilder()
        val outThread = Thread {
            runCatching { process.inputStream.bufferedReader().forEachLine { if (stdout.length < 500) stdout.append(it).append(' ') } }
        }
        val errThread = Thread {
            runCatching { process.errorStream.bufferedReader().forEachLine { if (stderr.length < 500) stderr.append(it).append(' ') } }
        }
        outThread.start()
        errThread.start()
        val exit = process.waitFor()
        outThread.join(1000)
        errThread.join(1000)

        if (exit != 0) {
            return@withContext ProviderResult.Failure(
                "PAYLOAD_EXIT_$exit",
                "Payload exited $exit. ${stderr.toString().trim().take(180)}",
            )
        }
        ProviderResult.Success(
            "Payload exited 0. ${stdout.toString().trim().take(180)} App-process verification pending.",
        )
    }

    override suspend fun endRoot() = Unit

    private fun newProcess(cmd: Array<String>, env: Array<String>?, dir: String?): ShizukuRemoteProcess? {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
            method.isAccessible = true
            method.invoke(null, cmd, env, dir) as? ShizukuRemoteProcess
        } catch (_: Throwable) {
            null
        }
    }

    private fun isSafePath(path: String): Boolean {
        if (path.isBlank()) return false
        if (path.contains("..") || path.contains(";") || path.contains("|") ||
            path.contains("&") || path.contains("`") || path.contains("$") ||
            path.contains("\n") || path.contains(" ")) return false
        return path.matches(Regex("^/[A-Za-z0-9_./-]+$"))
    }

    private suspend fun runShell(cmd: String): String? = withContext(Dispatchers.IO) {
        try {
            val process = newProcess(arrayOf("sh", "-c", cmd), null, null) ?: return@withContext null
            val out = process.inputStream.bufferedReader().readText()
            process.waitFor()
            if (process.exitValue() != 0) null else out
        } catch (_: Throwable) {
            null
        }
    }
}
