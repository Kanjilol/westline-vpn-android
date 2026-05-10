package io.nekohasekai.sfa.update

import io.nekohasekai.sfa.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WestlineUpdateCheckerTest {
    @Test
    fun `decodeWestlineUpdateInfo returns update info for newer version`() {
        val updateInfo = decodeWestlineUpdateInfo(
            """
            {
              "versionCode": ${BuildConfig.VERSION_CODE + 1},
              "versionName": "1.15.3-alpha",
              "releaseNotes": "Новая тестовая сборка.",
              "downloadUrl": "https://api.westlinevpn.test/download/android",
              "releaseUrl": "https://api.westlinevpn.test/install",
              "fileSize": 12345
            }
            """.trimIndent(),
        )

        assertNotNull(updateInfo)
        val nonNullUpdateInfo = updateInfo!!
        assertEquals(BuildConfig.VERSION_CODE + 1, nonNullUpdateInfo.versionCode)
        assertEquals("1.15.3-alpha", nonNullUpdateInfo.versionName)
        assertEquals("https://api.westlinevpn.test/download/android", nonNullUpdateInfo.downloadUrl)
        assertEquals("https://api.westlinevpn.test/install", nonNullUpdateInfo.releaseUrl)
        assertEquals(12345, nonNullUpdateInfo.fileSize)
    }

    @Test
    fun `decodeWestlineUpdateInfo ignores current version`() {
        val updateInfo = decodeWestlineUpdateInfo(
            """
            {
              "versionCode": ${BuildConfig.VERSION_CODE},
              "versionName": "${BuildConfig.VERSION_NAME}",
              "releaseNotes": "Текущая версия.",
              "downloadUrl": "https://api.westlinevpn.test/download/android",
              "releaseUrl": "https://api.westlinevpn.test/install",
              "fileSize": 12345
            }
            """.trimIndent(),
        )

        assertNull(updateInfo)
    }
}
