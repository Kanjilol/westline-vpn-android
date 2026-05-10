package io.nekohasekai.sfa.compose

object BillingCallbackStatus {
    fun isSuccessful(status: String?): Boolean =
        status.equals("paid", ignoreCase = true) || status.equals("succeeded", ignoreCase = true)
}
