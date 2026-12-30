package com.zinefather.temproot.core.session

/** Current backend attachment state. This is not proof that root works. */
data class ProviderAvailability(
    val attached: Boolean,
    val providerId: String,
    val displayName: String,
    val reason: String,
)

sealed interface ProviderResult {
    /** A backend claim. It is never accepted without independent verification. */
    data class Success(val detail: String) : ProviderResult

    data class Failure(val code: String, val message: String) : ProviderResult
}

/**
 * Contract for a future, separately reviewed research backend.
 *
 * ZineTempRoot 0.1.0 has one implementation: [UnavailableRootProvider]. It is
 * not attached and never runs anything. A future backend must stay outside the
 * UI, must run only after explicit confirmation, and must pass
 * [RootVerifier] before a session is shown as active.
 */
interface RootProvider {
    val displayName: String
    suspend fun availability(): ProviderAvailability
    suspend fun requestRoot(bootId: String): ProviderResult
    suspend fun endRoot()
}

/** The only backend in this milestone. It never runs a privileged action. */
class UnavailableRootProvider : RootProvider {
    override val displayName: String = "No backend attached"

    override suspend fun availability(): ProviderAvailability = ProviderAvailability(
        attached = false,
        providerId = "none",
        displayName = displayName,
        reason = "No exploit code or root backend is bundled in ZineTempRoot 0.1.0.",
    )

    override suspend fun requestRoot(bootId: String): ProviderResult =
        ProviderResult.Failure("NO_BACKEND", "No research backend is attached.")

    override suspend fun endRoot() = Unit
}
