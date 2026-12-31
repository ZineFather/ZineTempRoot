package com.zinefather.temproot.core.model

/**
 * A firmware-exact research target.
 *
 * A target is bound to the complete identity tuple (model, codename, product,
 * fingerprint, build, kernel, platform versions and region product). A model
 * name alone never selects a target.
 */
data class TargetSpec(
    val id: String,
    val displayName: String,
    val manufacturer: String,
    val brand: String,
    val model: String,
    val device: String,
    val product: String,
    val androidRelease: String,
    val oneUiVersion: String,
    val buildNumber: String,
    val kernelVersion: String,
    val fingerprint: String,
    val securityPatch: String,
    /** If null, the region is bound by the product segment in [fingerprint]. */
    val acceptedCscSalesCodes: Set<String>? = null,
    /**
     * Other regional fingerprints that belong to the same firmware build and
     * kernel. A device with one of these fingerprints is a supported regional
     * variant of the target, not a different firmware.
     */
    val acceptedRegionalFingerprints: Set<String> = emptySet(),
    val researchSourceUrl: String,
    val researchSourceLabel: String,
)

object GhostLockTargets {
    val A52S: TargetSpec = TargetSpec(
        id = "a52sxq-A528BXXSBGYI3",
        displayName = "Galaxy A52s 5G",
        manufacturer = "samsung",
        brand = "samsung",
        model = "SM-A528B",
        device = "a52sxq",
        product = "a52sxqeea",
        androidRelease = "14",
        oneUiVersion = "6.1",
        buildNumber = "A528BXXSBGYI3",
        kernelVersion = "5.4.254-qgki-28575149-abA528BXXSBGYI3",
        fingerprint = "samsung/a52sxqeea/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys",
        securityPatch = "2025-09-01",
        acceptedCscSalesCodes = null,
        acceptedRegionalFingerprints = setOf(
            // Multi-region product (XX). Same SM-A528B build and kernel; for example CSC XSG (UAE).
            "samsung/a52sxqxx/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys",
        ),
        researchSourceUrl = "https://github.com/JingMatrix/pixel-ksu-root",
        researchSourceLabel = "JingMatrix/pixel-ksu-root",
    )

    val ALL: List<TargetSpec> = listOf(A52S)
}
