package io.nekohasekai.sfa.update

import android.content.Context
import io.nekohasekai.sfa.vendor.Vendor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

object UpdateInstaller {
    private var currentJob: Job? = null

    fun start(scope: CoroutineScope, context: Context, updateInfo: UpdateInfo) {
        if (currentJob?.isActive == true) {
            return
        }

        UpdateState.beginInstall(updateInfo)
        currentJob = scope.launch {
            try {
                Vendor.downloadAndInstall(context.applicationContext, updateInfo)
            } catch (e: Exception) {
                UpdateState.setInstallStatus(
                    UpdateState.InstallStatus.Failed(
                        e.message ?: "Не удалось подготовить обновление.",
                    ),
                )
            }
        }
    }
}
