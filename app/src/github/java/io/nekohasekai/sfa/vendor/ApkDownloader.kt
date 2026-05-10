package io.nekohasekai.sfa.vendor

import io.nekohasekai.sfa.Application
import io.nekohasekai.sfa.update.UpdateInfo
import io.nekohasekai.sfa.update.UpdateState
import io.nekohasekai.sfa.utils.HTTPClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class ApkDownloader : Closeable {
    suspend fun download(updateInfo: UpdateInfo): File = withContext(Dispatchers.IO) {
        val cacheDir = File(Application.application.cacheDir, "updates")
        cacheDir.mkdirs()
        val apkFile = File(cacheDir, "update-${updateInfo.versionCode}.apk")

        if (apkFile.exists()) {
            apkFile.delete()
        }

        val connection = (URL(updateInfo.downloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 30000
            readTimeout = 30000
            doInput = true
            setRequestProperty("User-Agent", HTTPClient.userAgent)
        }

        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IllegalStateException("Сервер не отдал файл обновления ($responseCode).")
            }

            val headerSize = connection.getHeaderField("Content-Length")
                ?.trim()
                ?.toLongOrNull()
            val legacyContentLength = connection.contentLength
                .takeIf { it > 0 }
                ?.toLong()
            val expectedSize = headerSize
                ?.takeIf { it > 0L }
                ?: legacyContentLength
                ?: updateInfo.fileSize.coerceAtLeast(0L)

            connection.inputStream.use { input ->
                apkFile.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        UpdateState.updateDownloadProgress(downloaded, expectedSize)
                    }
                    output.flush()
                }
            }

            if (!apkFile.exists() || apkFile.length() == 0L) {
                throw IllegalStateException("Файл обновления скачался пустым.")
            }

            UpdateState.saveApkPath(apkFile, updateInfo.versionCode)
            apkFile
        } finally {
            connection.disconnect()
        }
    }

    override fun close() = Unit
}
