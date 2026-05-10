package io.nekohasekai.sfa.update

import androidx.compose.runtime.mutableStateOf
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.database.Settings
import java.io.File

object UpdateState {
    val hasUpdate = mutableStateOf(false)
    val updateInfo = mutableStateOf<UpdateInfo?>(null)
    val isChecking = mutableStateOf(false)
    val showUpdateDialog = mutableStateOf(false)
    val showInstallDialog = mutableStateOf(false)

    val cachedApkFile = mutableStateOf<File?>(null)
    val downloadedBytes = mutableStateOf(0L)
    val totalBytes = mutableStateOf(0L)

    sealed class InstallStatus {
        data object Idle : InstallStatus()
        data object Downloading : InstallStatus()
        data object LaunchingInstaller : InstallStatus()
        data object WaitingUserAction : InstallStatus()
        data object Success : InstallStatus()
        data class Failed(val error: String) : InstallStatus()
    }

    val installStatus = mutableStateOf<InstallStatus>(InstallStatus.Idle)

    fun setUpdate(info: UpdateInfo?) {
        updateInfo.value = info
        hasUpdate.value = info != null
        saveToCache(info)
        if (info == null) {
            showUpdateDialog.value = false
            clearCachedApk(keepPathSetting = false)
            return
        }
        if (Settings.cachedApkVersionCode != info.versionCode) {
            clearCachedApk(keepPathSetting = false)
        }
    }

    fun setInstallStatus(status: InstallStatus) {
        installStatus.value = status
        when (status) {
            InstallStatus.Idle -> {
                showInstallDialog.value = false
            }
            InstallStatus.Downloading,
            InstallStatus.LaunchingInstaller -> {
                showInstallDialog.value = true
            }
            InstallStatus.WaitingUserAction,
            InstallStatus.Success -> {
                showInstallDialog.value = false
            }
            is InstallStatus.Failed -> {
                showInstallDialog.value = true
            }
        }
    }

    fun clear() {
        hasUpdate.value = false
        updateInfo.value = null
        showUpdateDialog.value = false
        showInstallDialog.value = false
        downloadedBytes.value = 0L
        totalBytes.value = 0L
        installStatus.value = InstallStatus.Idle
        cachedApkFile.value = null
        clearCache()
    }

    fun requestShowDialog() {
        if (updateInfo.value != null) {
            showUpdateDialog.value = true
        }
    }

    fun dismissUpdateDialog(markAsShown: Boolean = false) {
        if (markAsShown) {
            updateInfo.value?.let {
                Settings.lastShownUpdateVersion = it.versionCode
            }
        }
        showUpdateDialog.value = false
    }

    fun beginInstall(info: UpdateInfo) {
        dismissUpdateDialog(markAsShown = false)
        downloadedBytes.value = 0L
        totalBytes.value = info.fileSize.coerceAtLeast(0L)
        setInstallStatus(InstallStatus.Downloading)
    }

    fun updateDownloadProgress(downloaded: Long, total: Long) {
        downloadedBytes.value = downloaded.coerceAtLeast(0L)
        totalBytes.value = total.coerceAtLeast(0L)
        installStatus.value = InstallStatus.Downloading
        showInstallDialog.value = true
    }

    fun resetInstallFlow() {
        downloadedBytes.value = 0L
        totalBytes.value = 0L
        installStatus.value = InstallStatus.Idle
        showInstallDialog.value = false
    }

    fun loadFromCache() {
        val json = Settings.cachedUpdateInfo
        if (json.isBlank()) return

        val info = UpdateInfo.fromJson(json) ?: return
        if (info.versionCode <= BuildConfig.VERSION_CODE) {
            clearCache()
            return
        }

        updateInfo.value = info
        hasUpdate.value = true

        val apkPath = Settings.cachedApkPath
        if (apkPath.isNotBlank()) {
            val apkFile = File(apkPath)
            if (
                Settings.cachedApkVersionCode == info.versionCode &&
                apkFile.exists() &&
                apkFile.length() > 0
            ) {
                cachedApkFile.value = apkFile
            } else {
                clearCachedApk(keepPathSetting = false)
            }
        }
    }

    private fun saveToCache(info: UpdateInfo?) {
        Settings.cachedUpdateInfo = info?.toJson() ?: ""
    }

    fun saveApkPath(file: File, versionCode: Int) {
        Settings.cachedApkPath = file.absolutePath
        Settings.cachedApkVersionCode = versionCode
        cachedApkFile.value = file
    }

    fun clearCachedApk(keepPathSetting: Boolean = true) {
        val cachedFile = cachedApkFile.value ?: Settings.cachedApkPath
            .takeIf { it.isNotBlank() }
            ?.let { File(it) }
        cachedFile?.takeIf { it.exists() }?.delete()
        cachedApkFile.value = null
        if (!keepPathSetting) {
            Settings.cachedApkPath = ""
            Settings.cachedApkVersionCode = 0
        }
    }

    private fun clearCache() {
        clearCachedApk(keepPathSetting = false)
        Settings.cachedUpdateInfo = ""
        Settings.lastShownUpdateVersion = 0
    }
}
