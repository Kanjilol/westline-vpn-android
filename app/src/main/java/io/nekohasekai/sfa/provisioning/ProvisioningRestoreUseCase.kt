package io.nekohasekai.sfa.provisioning

data class ProvisioningRestoreResult(
    val snapshot: ProvisioningSnapshot,
    val errorMessage: String? = null,
) {
    val isSuccess: Boolean
        get() = errorMessage == null
}

object ProvisioningRestoreUseCase {
    suspend fun restore(recoveryCode: String): ProvisioningRestoreResult =
        runCatching {
            ProvisioningRepository.recoverAccess(recoveryCode)
        }.fold(
            onSuccess = { snapshot ->
                ProvisioningRestoreResult(snapshot = snapshot)
            },
            onFailure = { error ->
                val snapshot = ProvisioningRepository.loadSnapshot()
                ProvisioningRestoreResult(
                    snapshot = snapshot,
                    errorMessage = ProvisioningRepository.userFacingErrorMessage(
                        error,
                        ProvisioningRepository.ErrorContext.Restore,
                    ),
                )
            },
        )
}
