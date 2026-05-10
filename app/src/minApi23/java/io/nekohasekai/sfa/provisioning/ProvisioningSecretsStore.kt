package io.nekohasekai.sfa.provisioning

import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import io.nekohasekai.sfa.Application

object ProvisioningSecretsStore {
    private const val PREF_NAME = "simplebox_provisioning_secrets"
    private const val KEY_SESSION_TOKEN = "session_token"
    private const val KEY_RECOVERY_CODE = "recovery_code"

    private val prefs by lazy {
        val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            PREF_NAME,
            masterKeyAlias,
            Application.application,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun getSessionToken(): String? = prefs.getString(KEY_SESSION_TOKEN, null)

    fun setSessionToken(value: String?) {
        prefs.edit().putString(KEY_SESSION_TOKEN, value).apply()
    }

    fun clearSessionToken() {
        prefs.edit().remove(KEY_SESSION_TOKEN).apply()
    }

    fun getRecoveryCode(): String? = prefs.getString(KEY_RECOVERY_CODE, null)

    fun setRecoveryCode(value: String?) {
        prefs.edit().putString(KEY_RECOVERY_CODE, value).apply()
    }
}
