package io.nekohasekai.sfa.utils

import io.nekohasekai.sfa.compose.screen.configuration.ClientConfigNormalizer
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.database.TypedProfile
import java.io.File

data class SelectedProfileDiagnostics(
    val profileName: String?,
    val dnsMode: ClientConfigNormalizer.DnsMode?,
    val isManagedProfile: Boolean,
    val isLikelyNormalized: Boolean,
    val defaultDomainResolver: String?,
)

object SelectedProfileDiagnosticsLoader {
    suspend fun load(): SelectedProfileDiagnostics {
        val profile = ProfileManager.get(Settings.selectedProfile)
        val remoteUrl = profile?.typed?.remoteURL?.trim().orEmpty()
        val managedRemoteUrl = Settings.provisioningManagedProfileUrl.trim()
        val isManagedProfile = profile != null && (
            profile.id == Settings.provisioningManagedProfileId ||
                (profile.typed.type == TypedProfile.Type.Remote &&
                    remoteUrl.isNotBlank() &&
                    remoteUrl == managedRemoteUrl)
            )

        val inspection = profile?.typed?.path
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.takeIf(File::isFile)
            ?.runCatching { readText() }
            ?.getOrNull()
            ?.let(ClientConfigNormalizer::inspect)

        return SelectedProfileDiagnostics(
            profileName = profile?.name,
            dnsMode = inspection?.dnsMode,
            isManagedProfile = isManagedProfile,
            isLikelyNormalized = inspection?.isLikelyNormalized == true,
            defaultDomainResolver = inspection?.defaultDomainResolver,
        )
    }
}
