package io.nekohasekai.sfa.bg

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.provisioning.BootAutoStartAction
import io.nekohasekai.sfa.provisioning.ProvisioningRepository
import io.nekohasekai.sfa.provisioning.resolveBootAutoStartAction
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BootReceiver : BroadcastReceiver() {
    @OptIn(DelicateCoroutinesApi::class)
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
            }

            else -> return
        }
        GlobalScope.launch(Dispatchers.IO) {
            val snapshot = runCatching { ProvisioningRepository.refreshSharedSubscriptionState(force = true) }.getOrNull()
            when (
                resolveBootAutoStartAction(
                    startedByUser = Settings.startedByUser,
                    snapshot = snapshot,
                    refreshFailed = snapshot == null,
                )
            ) {
                BootAutoStartAction.Start -> withContext(Dispatchers.Main) {
                    BoxService.start()
                }

                BootAutoStartAction.SkipClearFlag -> {
                    Settings.startedByUser = false
                }

                BootAutoStartAction.SkipKeepFlag -> Unit
            }
        }
    }
}
