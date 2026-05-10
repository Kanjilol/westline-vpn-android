package io.nekohasekai.sfa.bg

import android.net.DnsResolver
import android.net.Network
import android.os.Build
import android.os.CancellationSignal
import android.system.ErrnoException
import androidx.annotation.RequiresApi
import io.nekohasekai.libbox.ExchangeContext
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.sfa.ktx.tryResumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.runBlocking
import java.net.InetAddress
import java.net.UnknownHostException
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

object LocalResolver : LocalDNSTransport {
    private const val RCODE_NXDOMAIN = 3

    private sealed class ResolverResult {
        data class RawAnswer(val value: ByteArray) : ResolverResult()

        data class TextAnswer(val value: String) : ResolverResult()

        data class ErrorCode(val value: Int) : ResolverResult()
    }

    override fun raw(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    @RequiresApi(Build.VERSION_CODES.Q)
    override fun exchange(ctx: ExchangeContext, message: ByteArray) {
        return runBlocking {
            val operation = "raw query (${message.size} bytes)"
            try {
                when (val result = runWithRetry { network -> rawExchangeOnce(ctx, network, message) }) {
                    is ResolverResult.RawAnswer -> {
                        VpnRuntimeTelemetry.recordResolverSuccess()
                        ctx.rawSuccess(result.value)
                    }

                    is ResolverResult.ErrorCode -> ctx.errorCode(result.value)
                    else -> error("Unexpected resolver result")
                }
            } catch (error: ErrnoException) {
                VpnRuntimeTelemetry.recordResolverFailure(operation, error)
                ctx.errnoCode(error.errno)
            } catch (error: Throwable) {
                VpnRuntimeTelemetry.recordResolverFailure(operation, error)
                throw error
            }
        }
    }

    override fun lookup(ctx: ExchangeContext, network: String, domain: String) {
        return runBlocking {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val operation = "lookup $network $domain"
                try {
                    when (val result = runWithRetry { activeNetwork ->
                        lookupOnce(ctx, activeNetwork, network, domain)
                    }) {
                        is ResolverResult.TextAnswer -> {
                            VpnRuntimeTelemetry.recordResolverSuccess()
                            ctx.success(result.value)
                        }

                        is ResolverResult.ErrorCode -> ctx.errorCode(result.value)
                        else -> error("Unexpected resolver result")
                    }
                } catch (error: ErrnoException) {
                    VpnRuntimeTelemetry.recordResolverFailure(operation, error)
                    ctx.errnoCode(error.errno)
                } catch (error: Throwable) {
                    VpnRuntimeTelemetry.recordResolverFailure(operation, error)
                    throw error
                }
            } else {
                val answer =
                    try {
                        DefaultNetworkMonitor.require().getAllByName(domain)
                    } catch (e: UnknownHostException) {
                        ctx.errorCode(RCODE_NXDOMAIN)
                        return@runBlocking
                    }
                VpnRuntimeTelemetry.recordResolverSuccess()
                ctx.success(answer.mapNotNull { it.hostAddress }.joinToString("\n"))
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun rawExchangeOnce(
        ctx: ExchangeContext,
        network: Network,
        message: ByteArray,
    ): ResolverResult = suspendCoroutine { continuation ->
        val signal = CancellationSignal()
        ctx.onCancel(signal::cancel)
        val callback =
            object : DnsResolver.Callback<ByteArray> {
                override fun onAnswer(answer: ByteArray, rcode: Int) {
                    continuation.resume(
                        if (rcode == 0) {
                            ResolverResult.RawAnswer(answer)
                        } else {
                            ResolverResult.ErrorCode(rcode)
                        },
                    )
                }

                override fun onError(error: DnsResolver.DnsException) {
                    when (val cause = error.cause) {
                        is ErrnoException -> continuation.resumeWithException(cause)
                        else -> continuation.tryResumeWithException(error)
                    }
                }
            }
        DnsResolver.getInstance().rawQuery(
            network,
            message,
            DnsResolver.FLAG_NO_RETRY,
            Dispatchers.IO.asExecutor(),
            signal,
            callback,
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun lookupOnce(
        ctx: ExchangeContext,
        defaultNetwork: Network,
        network: String,
        domain: String,
    ): ResolverResult = suspendCoroutine { continuation ->
        val signal = CancellationSignal()
        ctx.onCancel(signal::cancel)
        val callback =
            object : DnsResolver.Callback<Collection<InetAddress>> {
                override fun onAnswer(answer: Collection<InetAddress>, rcode: Int) {
                    continuation.resume(
                        if (rcode == 0) {
                            ResolverResult.TextAnswer(
                                (answer as Collection<InetAddress?>).mapNotNull { it?.hostAddress }.joinToString("\n"),
                            )
                        } else {
                            ResolverResult.ErrorCode(rcode)
                        },
                    )
                }

                override fun onError(error: DnsResolver.DnsException) {
                    when (val cause = error.cause) {
                        is ErrnoException -> continuation.resumeWithException(cause)
                        else -> continuation.tryResumeWithException(error)
                    }
                }
            }
        val type =
            when {
                network.endsWith("4") -> DnsResolver.TYPE_A
                network.endsWith("6") -> DnsResolver.TYPE_AAAA
                else -> null
            }
        if (type != null) {
            DnsResolver.getInstance().query(
                defaultNetwork,
                domain,
                type,
                DnsResolver.FLAG_NO_RETRY,
                Dispatchers.IO.asExecutor(),
                signal,
                callback,
            )
        } else {
            DnsResolver.getInstance().query(
                defaultNetwork,
                domain,
                DnsResolver.FLAG_NO_RETRY,
                Dispatchers.IO.asExecutor(),
                signal,
                callback,
            )
        }
    }

    private suspend fun <T> runWithRetry(block: suspend (Network) -> T): T {
        val initialNetwork = DefaultNetworkMonitor.require()
        return try {
            block(initialNetwork)
        } catch (error: Throwable) {
            val reseededNetwork = DefaultNetworkMonitor.reseedActiveNetwork()
            if (reseededNetwork == null || reseededNetwork == initialNetwork) {
                throw error
            }
            block(reseededNetwork)
        }
    }
}
