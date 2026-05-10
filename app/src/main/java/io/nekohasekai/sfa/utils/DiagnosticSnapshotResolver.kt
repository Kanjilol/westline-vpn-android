package io.nekohasekai.sfa.utils

import io.nekohasekai.sfa.provisioning.ProvisioningRepository
import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot

data class DiagnosticSnapshotResolution(
    val snapshot: ProvisioningSnapshot,
    val provisioningError: String?,
)

object DiagnosticSnapshotResolver {
    suspend fun resolveForReport(
        initialSnapshot: ProvisioningSnapshot,
        initialProvisioningError: String?,
        refreshSnapshot: suspend () -> ProvisioningSnapshot = { ProvisioningRepository.refreshStatus() },
        loadSnapshot: suspend () -> ProvisioningSnapshot = { ProvisioningRepository.loadSnapshot() },
        mapRefreshError: (Throwable) -> String = {
            ProvisioningRepository.userFacingErrorMessage(
                it,
                ProvisioningRepository.ErrorContext.Refresh,
            )
        },
    ): DiagnosticSnapshotResolution {
        return runCatching {
            DiagnosticSnapshotResolution(
                snapshot = refreshSnapshot(),
                provisioningError = initialProvisioningError,
            )
        }.getOrElse { refreshError ->
            val fallbackSnapshot = runCatching { loadSnapshot() }.getOrDefault(initialSnapshot)
            DiagnosticSnapshotResolution(
                snapshot = fallbackSnapshot,
                provisioningError = mapRefreshError(refreshError),
            )
        }
    }
}
