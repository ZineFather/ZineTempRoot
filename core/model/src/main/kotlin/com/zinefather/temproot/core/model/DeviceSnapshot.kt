package com.zinefather.temproot.core.model

import kotlinx.serialization.Serializable

/**
 * A point-in-time, read-only view of the device identity.
 *
 * Empty strings and null values mean "not available". They are never filled
 * with guessed values.
 */
@Serializable
data class DeviceSnapshot(
    val manufacturer: String = "",
    val brand: String = "",
    val model: String = "",
    val device: String = "",
    val product: String = "",
    val fingerprint: String = "",
    val androidRelease: String = "",
    val sdkInt: Int = 0,
    val buildNumber: String = "",
    val oneUiVersion: String = "",
    val securityPatch: String = "",
    val kernelVersion: String = "",
    val cscSalesCode: String = "",
    val cscCountryCode: String = "",
    val verifiedBootState: String = "",
    val flashLocked: String = "",
    val selinuxEnforcing: Boolean? = null,
    val bootId: String? = null,
    val bootloader: String = "",
    val socManufacturer: String = "",
    val socModel: String = "",
) {
    val hasIdentity: Boolean
        get() = model.isNotBlank() || device.isNotBlank() || fingerprint.isNotBlank()

    /** "Locked", "Unlocked", or "Not reported". Derived only from boot props. */
    val bootloaderLockLabel: String
        get() = when (flashLocked) {
            "1" -> "Locked"
            "0" -> "Unlocked"
            else -> "Not reported"
        }

    /** "Green", "Orange", "Yellow", "Red", or "Not reported". */
    val verifiedBootLabel: String
        get() = verifiedBootState.trim().lowercase().takeIf { it.isNotBlank() }
            ?.replaceFirstChar { it.uppercase() }
            ?: "Not reported"

    val selinuxLabel: String
        get() = when (selinuxEnforcing) {
            true -> "Enforcing"
            false -> "Permissive"
            null -> "Not available"
        }

    val platformLabel: String
        get() = listOf(socManufacturer, socModel)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Not reported" }
}
