package io.nekohasekai.sfa.provisioning

import android.content.Context
import android.security.KeyPairGeneratorSpec
import android.util.Base64
import io.nekohasekai.sfa.Application
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.util.Calendar
import javax.crypto.Cipher
import javax.security.auth.x500.X500Principal

object ProvisioningSecretsStore {
    private const val LEGACY_PREF_NAME = "simplebox_provisioning_secrets_legacy"
    private const val SECURE_PREF_NAME = "simplebox_provisioning_secrets"
    private const val KEY_SESSION_TOKEN = "session_token"
    private const val KEY_RECOVERY_CODE = "recovery_code"
    private const val KEY_ALIAS = "simplebox_provisioning_secrets_rsa"

    private val securePrefs by lazy {
        Application.application.getSharedPreferences(SECURE_PREF_NAME, Context.MODE_PRIVATE)
    }

    private val legacyPrefs by lazy {
        Application.application.getSharedPreferences(LEGACY_PREF_NAME, Context.MODE_PRIVATE)
    }

    private val keyStore by lazy {
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    }

    fun getSessionToken(): String? = getDecrypted(KEY_SESSION_TOKEN)

    fun setSessionToken(value: String?) {
        putEncrypted(KEY_SESSION_TOKEN, value)
    }

    fun clearSessionToken() {
        securePrefs.edit().remove(KEY_SESSION_TOKEN).apply()
        legacyPrefs.edit().remove(KEY_SESSION_TOKEN).apply()
    }

    fun getRecoveryCode(): String? = getDecrypted(KEY_RECOVERY_CODE)

    fun setRecoveryCode(value: String?) {
        putEncrypted(KEY_RECOVERY_CODE, value)
    }

    private fun getDecrypted(key: String): String? {
        migrateLegacyIfNeeded()
        val encrypted = securePrefs.getString(key, null) ?: return null
        return runCatching { decrypt(encrypted) }
            .getOrElse {
                securePrefs.edit().remove(key).apply()
                null
            }
    }

    private fun putEncrypted(key: String, value: String?) {
        if (value.isNullOrEmpty()) {
            securePrefs.edit().remove(key).apply()
            legacyPrefs.edit().remove(key).apply()
            return
        }
        securePrefs.edit()
            .putString(key, encrypt(value))
            .apply()
        legacyPrefs.edit().remove(key).apply()
    }

    private fun migrateLegacyIfNeeded() {
        val legacyEntries = mapOf(
            KEY_SESSION_TOKEN to legacyPrefs.getString(KEY_SESSION_TOKEN, null),
            KEY_RECOVERY_CODE to legacyPrefs.getString(KEY_RECOVERY_CODE, null),
        )
        if (legacyEntries.values.none { !it.isNullOrBlank() }) {
            return
        }
        val secureEditor = securePrefs.edit()
        var secureChanged = false
        legacyEntries.forEach { (key, legacyValue) ->
            if (legacyValue.isNullOrBlank()) {
                return@forEach
            }
            if (securePrefs.getString(key, null).isNullOrBlank()) {
                secureEditor.putString(key, encrypt(legacyValue))
                secureChanged = true
            }
        }
        if (secureChanged) {
            secureEditor.apply()
        }
        legacyPrefs.edit()
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_RECOVERY_CODE)
            .apply()
    }

    private fun encrypt(value: String): String {
        val publicKey = ensureKeyPair().getCertificate(KEY_ALIAS).publicKey
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, publicKey)
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val privateKey = ensureKeyPair().getKey(KEY_ALIAS, null)
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.DECRYPT_MODE, privateKey)
        val decoded = Base64.decode(value, Base64.NO_WRAP)
        return cipher.doFinal(decoded).toString(Charsets.UTF_8)
    }

    private fun ensureKeyPair(): KeyStore {
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val start = Calendar.getInstance()
            val end = Calendar.getInstance().apply { add(Calendar.YEAR, 25) }
            val spec = KeyPairGeneratorSpec.Builder(Application.application)
                .setAlias(KEY_ALIAS)
                .setSubject(X500Principal("CN=${Application.application.packageName}, O=Westline VPN"))
                .setSerialNumber(BigInteger.ONE)
                .setStartDate(start.time)
                .setEndDate(end.time)
                .build()
            KeyPairGenerator.getInstance("RSA", "AndroidKeyStore").apply {
                initialize(spec)
                generateKeyPair()
            }
            keyStore.load(null)
        }
        return keyStore
    }
}
