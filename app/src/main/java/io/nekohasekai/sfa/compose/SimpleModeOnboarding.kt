package io.nekohasekai.sfa.compose

object SimpleModeOnboarding {
    fun shouldShowQuickImportPrompt(
        quickImportPrompted: Boolean,
        hasProfiles: Boolean,
    ): Boolean = !quickImportPrompted && !hasProfiles
}
