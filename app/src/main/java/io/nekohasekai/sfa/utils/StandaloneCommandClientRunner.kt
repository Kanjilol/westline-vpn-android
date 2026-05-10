package io.nekohasekai.sfa.utils

import android.util.Log
import io.nekohasekai.libbox.CommandClient as LibboxStandaloneCommandClient
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.database.Settings
import kotlinx.coroutines.delay

object StandaloneCommandClientRunner {
    private const val TAG = "StandaloneCommandRunner"
    private const val QUERY_ATTEMPTS = 3
    private const val COMMAND_ATTEMPTS = 2
    private const val RETRY_DELAY_MS = 150L

    suspend fun <T> runQuery(
        actionLabel: String,
        block: (LibboxStandaloneCommandClient) -> T,
    ): T = execute(actionLabel, QUERY_ATTEMPTS, block)

    suspend fun <T> runCommand(
        actionLabel: String,
        block: (LibboxStandaloneCommandClient) -> T,
    ): T = execute(actionLabel, COMMAND_ATTEMPTS, block)

    suspend fun reloadService(actionLabel: String): Boolean = runCatching {
        runCommand(actionLabel) { client ->
            client.serviceReload()
        }
        true
    }.onFailure {
        Log.w(TAG, "$actionLabel failed", it)
    }.getOrDefault(false)

    private suspend fun <T> execute(
        actionLabel: String,
        maxAttempts: Int,
        block: (LibboxStandaloneCommandClient) -> T,
    ): T {
        var lastFailure: Exception? = null
        repeat(maxAttempts) { attempt ->
            val commandSocketReady = CommandServerRuntimeSupport.isCommandServerReady()
            if (!commandSocketReady) {
                lastFailure = IllegalStateException("command.sock unavailable while $actionLabel")
                if (!Settings.startedByUser || attempt == maxAttempts - 1) {
                    throw lastFailure
                }
                Log.d(TAG, "$actionLabel waiting for local engine, attempt ${attempt + 1}/$maxAttempts")
                delay(RETRY_DELAY_MS * (attempt + 1))
                return@repeat
            }

            try {
                return block(Libbox.newStandaloneCommandClient())
            } catch (e: Exception) {
                lastFailure = e
                if (!UserFacingRuntimeErrorMapper.isTransientCommandFailure(e) || attempt == maxAttempts - 1) {
                    throw e
                }
                Log.w(TAG, "$actionLabel retry ${attempt + 1}/$maxAttempts", e)
                delay(RETRY_DELAY_MS * (attempt + 1))
            }
        }

        throw lastFailure ?: IllegalStateException("command.sock unavailable while $actionLabel")
    }
}
