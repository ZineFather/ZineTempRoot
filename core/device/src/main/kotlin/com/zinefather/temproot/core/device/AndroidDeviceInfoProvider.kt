package com.zinefather.temproot.core.device

import android.os.Build
import com.zinefather.temproot.core.model.DeviceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun interface DeviceInfoProvider {
    suspend fun read(): DeviceSnapshot
}

/**
 * Collects device identity using public Android fields, read-only properties
 * and readable procfs files. It does not request permissions and does not run
 * privileged commands.
 */
class AndroidDeviceInfoProvider(
    private val properties: PropertyReader = AndroidPropertyReader(),
    private val readTextFile: (String) -> String? = ::readSmallTextFile,
) : DeviceInfoProvider {

    override suspend fun read(): DeviceSnapshot = withContext(Dispatchers.IO) {
        val props = runCatching { properties.read(READ_ONLY_PROPERTIES) }.getOrDefault(emptyMap())

        val rawKernel = runCatching { System.getProperty("os.version") }.getOrNull().orEmpty()
            .ifBlank { readTextFile("/proc/version").orEmpty() }

        val bootId = readTextFile("/proc/sys/kernel/random/boot_id")
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        val sdkInt = Build.VERSION.SDK_INT
        val socManufacturer = if (sdkInt >= Build.VERSION_CODES.S) Build.SOC_MANUFACTURER.orEmpty() else ""
        val socModel = if (sdkInt >= Build.VERSION_CODES.S) Build.SOC_MODEL.orEmpty() else ""

        DeviceSnapshot(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            model = Build.MODEL.orEmpty().ifBlank { props["ro.product.model"].orEmpty() },
            device = Build.DEVICE.orEmpty(),
            product = Build.PRODUCT.orEmpty(),
            fingerprint = Build.FINGERPRINT.orEmpty().ifBlank { props["ro.build.fingerprint"].orEmpty() },
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = sdkInt,
            buildNumber = Build.DISPLAY.orEmpty().ifBlank { props["ro.build.display.id"].orEmpty() },
            oneUiVersion = OneUiVersion.format(props["ro.build.version.oneui"]),
            securityPatch = Build.VERSION.SECURITY_PATCH.orEmpty(),
            kernelVersion = KernelIdentity.extractRelease(rawKernel).orEmpty(),
            cscSalesCode = props["ro.csc.sales_code"].orEmpty().trim().uppercase(),
            cscCountryCode = props["ro.csc.country_code"].orEmpty().trim().uppercase(),
            verifiedBootState = props["ro.boot.verifiedbootstate"].orEmpty().trim().lowercase(),
            flashLocked = props["ro.boot.flash.locked"].orEmpty().trim(),
            // android.os.SELinux is not part of the public SDK. Read the mode file instead.
            selinuxEnforcing = readTextFile("/sys/fs/selinux/enforce")?.trim()?.let { raw ->
                when (raw) {
                    "1" -> true
                    "0" -> false
                    else -> null
                }
            },
            bootId = bootId,
            bootloader = Build.BOOTLOADER.orEmpty(),
            socManufacturer = socManufacturer,
            socModel = socModel,
        )
    }

    private companion object {
        val READ_ONLY_PROPERTIES = setOf(
            "ro.build.version.oneui",
            "ro.csc.sales_code",
            "ro.csc.country_code",
            "ro.boot.verifiedbootstate",
            "ro.boot.flash.locked",
            "ro.build.display.id",
            "ro.build.fingerprint",
            "ro.product.model",
        )
    }
}

/** Reads a small procfs file with a hard size limit. Errors return null. */
internal fun readSmallTextFile(path: String, maxChars: Int = 8_192): String? = runCatching {
    val file = File(path)
    if (!file.canRead()) return@runCatching null
    file.bufferedReader(Charsets.UTF_8).use { reader ->
        val buffer = CharArray(maxChars)
        val count = reader.read(buffer)
        if (count <= 0) null else String(buffer, 0, count)
    }
}.getOrNull()
