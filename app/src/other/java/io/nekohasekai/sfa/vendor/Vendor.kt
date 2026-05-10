package io.nekohasekai.sfa.vendor

import android.app.Activity
import android.util.Log
import androidx.camera.core.ImageAnalysis
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sfa.Application
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.bg.RootClient
import io.nekohasekai.sfa.compose.screen.qrscan.QRCodeCropArea
import io.nekohasekai.sfa.update.UpdateInfo
import io.nekohasekai.sfa.update.UpdateSource
import io.nekohasekai.sfa.update.UpdateState
import io.nekohasekai.sfa.update.WestlineUpdateChecker

object Vendor : VendorInterface {
    private const val TAG = "Vendor"

    override fun checkUpdate(activity: Activity, byUser: Boolean) {
        try {
            val updateInfo = checkUpdateAsync()
            if (updateInfo != null) {
                UpdateState.setUpdate(updateInfo)
                UpdateState.requestShowDialog()
            } else if (byUser) {
                activity.runOnUiThread {
                    showNoUpdatesDialog(activity)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "checkUpdate: ", e)
            if (byUser) {
                activity.runOnUiThread {
                    showNoUpdatesDialog(activity)
                }
            }
        }
    }

    private fun showNoUpdatesDialog(activity: Activity) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.check_update)
            .setMessage(R.string.no_updates_available)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    override fun createQRCodeAnalyzer(
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit,
        onCropArea: ((QRCodeCropArea?) -> Unit)?,
    ): ImageAnalysis.Analyzer? = null

    override val hasCustomUpdate = false

    override val updateSources = emptyList<UpdateSource>()

    override fun checkUpdateAsync(): UpdateInfo? = WestlineUpdateChecker().check()

    override fun scheduleAutoUpdate() {
        UpdateWorker.schedule(Application.application)
    }

    override suspend fun verifySilentInstallMethod(method: String): Boolean {
        return when (method) {
            "PACKAGE_INSTALLER" -> {
                ApkInstaller.canSystemSilentInstall()
            }
            "SHIZUKU" -> {
                if (!ShizukuInstaller.isAvailable()) {
                    return false
                }
                if (!ShizukuInstaller.checkPermission()) {
                    ShizukuInstaller.requestPermission()
                    return false
                }
                true
            }
            "ROOT" -> RootClient.checkRootAvailable()
            else -> false
        }
    }

    override suspend fun downloadAndInstall(context: android.content.Context, updateInfo: UpdateInfo) {
        val cachedApk = UpdateState.cachedApkFile.value
        val apkFile = if (
            cachedApk != null &&
            cachedApk.exists() &&
            cachedApk.length() > 0 &&
            cachedApk.name.contains(updateInfo.versionCode.toString())
        ) {
            UpdateState.setInstallStatus(UpdateState.InstallStatus.LaunchingInstaller)
            cachedApk
        } else {
            ApkDownloader().use { it.download(updateInfo) }
        }
        UpdateState.setInstallStatus(UpdateState.InstallStatus.LaunchingInstaller)
        ApkInstaller.installWithUserPrompt(context, apkFile)
    }
}
