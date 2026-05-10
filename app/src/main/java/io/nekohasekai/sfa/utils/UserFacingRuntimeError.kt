package io.nekohasekai.sfa.utils

import io.nekohasekai.sfa.Application
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.database.Settings
import java.io.File

enum class RuntimeFailureKind {
    LocalEngineUnavailable,
    AccessSessionExpired,
    AccessServerUnavailable,
    StopVpnBeforeBilling,
}

object CommandServerRuntimeSupport {
    fun commandSocketFile(): File = File(Application.application.filesDir, "command.sock")

    fun isCommandServerReady(): Boolean = commandSocketFile().exists()
}

object UserFacingRuntimeErrorClassifier {
    fun classify(
        throwable: Throwable?,
        startedByUser: Boolean,
        commandSocketReady: Boolean,
    ): RuntimeFailureKind? {
        val rawMessage = collectMessages(throwable).lowercase()
        if (rawMessage.isBlank()) {
            return if (startedByUser && !commandSocketReady) RuntimeFailureKind.LocalEngineUnavailable else null
        }

        return when {
            rawMessage.contains("stop vpn before loading plans") -> RuntimeFailureKind.StopVpnBeforeBilling
            rawMessage.contains("invalid session") ||
                rawMessage.contains("session expired") ||
                rawMessage.contains("missing bearer token") ->
                RuntimeFailureKind.AccessSessionExpired

            looksLikeLocalEngineFailure(rawMessage) || (startedByUser && !commandSocketReady) ->
                RuntimeFailureKind.LocalEngineUnavailable

            looksLikeAccessServerFailure(rawMessage) -> RuntimeFailureKind.AccessServerUnavailable

            else -> null
        }
    }

    fun isTransientCommandFailure(
        throwable: Throwable?,
        startedByUser: Boolean,
        commandSocketReady: Boolean,
    ): Boolean = classify(throwable, startedByUser, commandSocketReady) == RuntimeFailureKind.LocalEngineUnavailable

    private fun collectMessages(throwable: Throwable?): String {
        if (throwable == null) {
            return ""
        }

        val parts = mutableListOf<String>()
        var current: Throwable? = throwable
        while (current != null) {
            parts += current::class.java.simpleName
            current.message?.takeIf { it.isNotBlank() }?.let(parts::add)
            current = current.cause
        }
        return parts.joinToString(" | ")
    }

    private fun looksLikeAccessServerFailure(rawMessage: String): Boolean =
        rawMessage.contains("unable to resolve host") ||
            rawMessage.contains("no address associated with hostname") ||
            rawMessage.contains("failed to connect") ||
            rawMessage.contains("unable to connect") ||
            rawMessage.contains("network is unreachable") ||
            rawMessage.contains("timeout") ||
            rawMessage.contains("timed out")

    private fun looksLikeLocalEngineFailure(rawMessage: String): Boolean =
        rawMessage.contains("command.sock") ||
            rawMessage.contains("latest balancer error") ||
            rawMessage.contains("transport: error while dialing") ||
            rawMessage.contains("grpc error") ||
            rawMessage.contains("rpc error") ||
            rawMessage.contains("deadlineexceeded") ||
            rawMessage.contains("connection refused") ||
            rawMessage.contains("no such file or directory")
}

object UserFacingRuntimeErrorMapper {
    fun toMessage(
        throwable: Throwable?,
        fallbackMessage: String? = null,
    ): String {
        val context = Application.application
        return when (
            UserFacingRuntimeErrorClassifier.classify(
                throwable = throwable,
                startedByUser = Settings.startedByUser,
                commandSocketReady = CommandServerRuntimeSupport.isCommandServerReady(),
            )
        ) {
            RuntimeFailureKind.LocalEngineUnavailable ->
                context.getString(R.string.simple_runtime_engine_unavailable)

            RuntimeFailureKind.AccessSessionExpired ->
                context.getString(R.string.simple_access_session_expired)

            RuntimeFailureKind.AccessServerUnavailable ->
                context.getString(R.string.simple_backend_error)

            RuntimeFailureKind.StopVpnBeforeBilling ->
                context.getString(R.string.simple_paywall_stop_vpn_required)

            null -> fallbackMessage
                ?.takeIf { it.isNotBlank() }
                ?: throwable?.message?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.simple_refresh_failed)
        }
    }

    fun isTransientCommandFailure(throwable: Throwable?): Boolean =
        UserFacingRuntimeErrorClassifier.isTransientCommandFailure(
            throwable = throwable,
            startedByUser = Settings.startedByUser,
            commandSocketReady = CommandServerRuntimeSupport.isCommandServerReady(),
        )
}
