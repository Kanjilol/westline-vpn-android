package io.nekohasekai.sfa.update

import io.nekohasekai.sfa.BuildConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

private const val WESTLINE_UPDATE_PATH = "/v1/public/android/update"

class WestlineUpdateChecker(
    private val baseUrl: String = BuildConfig.PROVISIONING_BASE_URL,
) {
    fun check(): UpdateInfo? {
        require(baseUrl.isNotBlank()) {
            "PROVISIONING_BASE_URL is not configured"
        }

        val connection = (URL("${baseUrl.trimEnd('/')}$WESTLINE_UPDATE_PATH").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            doInput = true
            setRequestProperty("Accept", "application/json")
        }

        try {
            return when (val responseCode = connection.responseCode) {
                HttpURLConnection.HTTP_NO_CONTENT -> null
                HttpURLConnection.HTTP_OK -> {
                    val content = connection.inputStream.use {
                        BufferedReader(InputStreamReader(it, StandardCharsets.UTF_8)).readText()
                    }
                    decodeWestlineUpdateInfo(content)
                }
                else -> {
                    throw IllegalStateException("Update check failed ($responseCode)")
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}

@Serializable
internal data class WestlineUpdatePayload(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String? = null,
    val downloadUrl: String,
    val releaseUrl: String,
    val fileSize: Long = 0,
)

internal fun decodeWestlineUpdateInfo(
    content: String,
    currentVersionCode: Int = BuildConfig.VERSION_CODE,
): UpdateInfo? {
    val payload = Json { ignoreUnknownKeys = true }.decodeFromString<WestlineUpdatePayload>(content)
    if (payload.versionCode <= currentVersionCode) {
        return null
    }
    return UpdateInfo(
        versionCode = payload.versionCode,
        versionName = payload.versionName,
        downloadUrl = payload.downloadUrl,
        releaseUrl = payload.releaseUrl,
        releaseNotes = payload.releaseNotes,
        isPrerelease = payload.versionName.contains("-alpha", ignoreCase = true) ||
            payload.versionName.contains("-beta", ignoreCase = true) ||
            payload.versionName.contains("-rc", ignoreCase = true),
        fileSize = payload.fileSize,
    )
}
