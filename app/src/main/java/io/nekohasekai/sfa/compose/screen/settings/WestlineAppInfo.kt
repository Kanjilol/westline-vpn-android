package io.nekohasekai.sfa.compose.screen.settings

import io.nekohasekai.sfa.BuildConfig

internal object WestlineAppInfo {
    const val brandName = "Westline VPN"
    const val developerName = "Westline"
    const val supportEmail = "support@westlinevpn.ru"
    const val websiteUrl = "https://westlinevpn.ru"
    const val channelUrl = "https://t.me/westlinevpn"
    const val botUrl = "https://t.me/westline_vpn_bot"
    const val supportBotUrl = "https://t.me/WestlineVPNSupportBot"

    fun legalUrl(fileName: String): String = "${BuildConfig.PROVISIONING_BASE_URL.trimEnd('/')}/$fileName"
}
