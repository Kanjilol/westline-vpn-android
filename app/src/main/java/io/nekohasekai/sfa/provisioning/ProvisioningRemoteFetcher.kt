package io.nekohasekai.sfa.provisioning

import io.nekohasekai.sfa.utils.HTTPClient

object ProvisioningRemoteFetcher {
    suspend fun fetch(url: String): String {
        return if (ProvisioningRepository.isManagedRemoteUrl(url)) {
            ProvisioningRepository.fetchRemoteConfig(url)
        } else {
            HTTPClient().use { it.getString(url) }
        }
    }
}
