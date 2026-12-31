package com.zinefather.temproot.core.model

/**
 * Status of external research for the target. This app reports what is known
 * and what is not verified. It does not ship or execute the research code.
 */
data class ResearchStatus(
    val title: String,
    val cveId: String,
    val cveSummary: String,
    val sourceLabel: String,
    val sourceUrl: String,
    val targetId: String,
    val targetFingerprint: String,
    val stageId: String,
    val backendBundled: Boolean,
    val statusLabel: String,
    val statusSummary: String,
    val evidenceLevel: String,
    val hardwareEvidenceNote: String,
    val mechanismSummary: String,
    val limitations: List<String>,
    val documentsCheckedOn: String,
)

object GhostLockResearch {
    val A52S: ResearchStatus = ResearchStatus(
        title = "GhostLock",
        cveId = "CVE-2026-43499",
        cveSummary = "A use-after-free in the futex/rtmutex code. The kernel versions in scope include 5.4.",
        sourceLabel = "JingMatrix/pixel-ksu-root",
        sourceUrl = "https://github.com/JingMatrix/pixel-ksu-root",
        targetId = "a52sxq-A528BXXSBGYI3",
        targetFingerprint = "samsung/a52sxqeea/a52sxq:14/UP1A.231005.007/A528BXXSBGYI3:user/release-keys",
        stageId = "entry.ghostlock@qgki-5.4",
        backendBundled = false,
        statusLabel = "RESEARCH ONLY",
        statusSummary = "No exploit code, native library, kernel module, or root backend is bundled in ZineTempRoot 0.1.0.",
        evidenceLevel = "Maintainer-reported hardware result. This project did not reproduce it.",
        hardwareEvidenceNote = "The external repository lists this fingerprint as a target and its stage file says it roots on hardware end to end. That statement comes from the project maintainer. No independent third-party reproduction was found, and the repository also limits hardware use to one device.",
        mechanismSummary = "The reported target uses a UMH/workqueue path after the GhostLock memory corruption. It avoids direct writes to credential structures. It also accounts for Samsung DEFEX by using a system binary path for the root helper.",
        limitations = listOf(
            "Temporary only. A full reboot ends the root session.",
            "A failed race or collateral side effect can crash or reboot the phone. The stage disables two apps before the first boot because WebView renderers could trigger a panic.",
            "The research target fingerprint is the EEA product a52sxqeea. The a52sxqxx product (multi-region, for example CSC XSG) is accepted as a supported regional variant of the same firmware build and kernel. Other region builds need a separate, verified target entry.",
            "The target needs a custom KernelSU module for this 5.4 kernel. No prebuilt APK or public module is included here.",
            "Samsung KDP, DEFEX, CFI, SELinux and kprobe limits make the chain device-specific and fragile. A kprobe on this build can panic the device.",
            "This app cannot verify the bootloader lock state with certainty. It only reads boot properties and never unlocks, flashes, or changes partitions.",
        ),
        documentsCheckedOn = "2026-12-30",
    )
}
