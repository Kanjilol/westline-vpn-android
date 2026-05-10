package io.nekohasekai.sfa.compose.screen.configuration

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Base64

data class ParsedShareLink(
    val name: String,
    val configContent: String,
)

object ShareLinkParser {
    private const val ProxyTag = "proxy"

    fun supports(link: String): Boolean {
        val scheme = link.trim().substringBefore("://", "").lowercase()
        return scheme == "vless" || scheme == "vmess"
    }

    fun parse(link: String): ParsedShareLink {
        val trimmed = link.trim()
        return when (trimmed.substringBefore("://", "").lowercase()) {
            "vless" -> parseVless(trimmed)
            "vmess" -> parseVmess(trimmed)
            else -> throw IllegalArgumentException("Unsupported configuration link")
        }
    }

    private fun parseVless(link: String): ParsedShareLink {
        val uri = try {
            URI(link)
        } catch (error: Exception) {
            throw IllegalArgumentException("Invalid VLESS link")
        }

        val uuid = uri.userInfo?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("VLESS link is missing UUID")
        val host = uri.host?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("VLESS link is missing server")
        val port = uri.port.takeIf { it > 0 }
            ?: throw IllegalArgumentException("VLESS link is missing port")
        val params = QueryParams.parse(uri.rawQuery)
        val security = params.string("security")?.lowercase() ?: "none"
        val transportType = params.string("type")?.lowercase() ?: "tcp"
        val headerType = params.string("headerType", "header_type")?.lowercase()

        if (params.string("encryption")?.lowercase() !in listOf(null, "", "none")) {
            throw IllegalArgumentException("Unsupported VLESS encryption")
        }

        if (transportType == "tcp" && !headerType.isNullOrBlank() && headerType != "none") {
            throw IllegalArgumentException("Unsupported VLESS TCP header: $headerType")
        }

        val outbound = JSONObject()
            .put("type", "vless")
            .put("tag", ProxyTag)
            .put("server", host)
            .put("server_port", port)
            .put("uuid", uuid)

        params.string("flow")?.let { outbound.put("flow", it) }
        params.string("packetEncoding", "packet_encoding")?.let { outbound.put("packet_encoding", it) }

        buildTransport(transportType, params)?.let { outbound.put("transport", it) }
        buildTls(
            security = security,
            host = host,
            serverName = params.string("sni", "serverName", "servername"),
            insecure = params.boolean("allowInsecure", "allow_insecure"),
            alpn = params.csv("alpn"),
            fingerprint = params.string("fp", "fingerprint"),
            realityPublicKey = params.string("pbk", "publicKey", "public_key"),
            realityShortId = params.string("sid", "shortId", "short_id"),
        )?.let { outbound.put("tls", it) }

        return ParsedShareLink(
            name = buildProfileName("VLESS", host, decode(uri.rawFragment)),
            configContent = buildConfig(outbound),
        )
    }

    private fun parseVmess(link: String): ParsedShareLink {
        val payload = link.substringAfter("://", missingDelimiterValue = "")
            .substringBefore("#")
            .trim()
        if (payload.isBlank()) {
            throw IllegalArgumentException("Invalid VMess link")
        }

        val json = try {
            JSONObject(String(decodeBase64(payload), StandardCharsets.UTF_8))
        } catch (error: Exception) {
            throw IllegalArgumentException("Invalid VMess link")
        }

        val host = json.string("add", "host")
            ?: throw IllegalArgumentException("VMess link is missing server")
        val port = json.string("port")?.toIntOrNull()
            ?: throw IllegalArgumentException("VMess link is missing port")
        val uuid = json.string("id")
            ?: throw IllegalArgumentException("VMess link is missing UUID")
        val network = json.string("net")?.lowercase() ?: "tcp"
        val headerType = json.string("headerType", "type")?.lowercase()
        val security = json.string("scy") ?: json.string("encryption") ?: "auto"

        if (network == "tcp" && !headerType.isNullOrBlank() && headerType != "none") {
            throw IllegalArgumentException("Unsupported VMess TCP header: $headerType")
        }

        val outbound = JSONObject()
            .put("type", "vmess")
            .put("tag", ProxyTag)
            .put("server", host)
            .put("server_port", port)
            .put("uuid", uuid)
            .put("security", security)

        json.string("aid")?.toIntOrNull()?.takeIf { it > 0 }?.let { outbound.put("alter_id", it) }
        json.string("packetEncoding", "packet_encoding")?.let { outbound.put("packet_encoding", it) }

        buildTransport(
            transportType = network,
            path = json.string("path"),
            hostHeader = json.string("host"),
            grpcServiceName = json.string("serviceName") ?: json.string("path"),
            earlyData = json.string("ed")?.toIntOrNull(),
            earlyDataHeaderName = json.string("eh"),
        )?.let { outbound.put("transport", it) }

        val tlsMode = json.string("tls")?.lowercase()
        buildTls(
            security = if (tlsMode == "tls") "tls" else "none",
            host = host,
            serverName = json.string("sni", "serverName", "servername"),
            insecure = parseBoolean(json.string("allowInsecure")),
            alpn = json.string("alpn")?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty(),
            fingerprint = json.string("fp", "fingerprint"),
            realityPublicKey = null,
            realityShortId = null,
        )?.let { outbound.put("tls", it) }

        val explicitName = decode(link.substringAfter('#', missingDelimiterValue = ""))
            ?: json.string("ps")
        return ParsedShareLink(
            name = buildProfileName("VMess", host, explicitName),
            configContent = buildConfig(outbound),
        )
    }

    private fun buildTransport(transportType: String, params: QueryParams): JSONObject? = buildTransport(
        transportType = transportType,
        path = params.string("path"),
        hostHeader = params.string("host"),
        grpcServiceName = params.string("serviceName", "service_name"),
        earlyData = params.string("ed")?.toIntOrNull(),
        earlyDataHeaderName = params.string("eh", "earlyDataHeaderName", "early_data_header_name"),
    )

    private fun buildTransport(
        transportType: String,
        path: String?,
        hostHeader: String?,
        grpcServiceName: String?,
        earlyData: Int?,
        earlyDataHeaderName: String?,
    ): JSONObject? {
        return when (transportType) {
            "", "tcp" -> null
            "ws" -> {
                JSONObject().put("type", "ws").apply {
                    path?.takeIf { it.isNotBlank() }?.let { put("path", it) }
                    if (!hostHeader.isNullOrBlank()) {
                        put("headers", JSONObject().put("Host", hostHeader))
                    }
                    if (earlyData != null && earlyData > 0) {
                        put("max_early_data", earlyData)
                        put("early_data_header_name", earlyDataHeaderName?.ifBlank { null } ?: "Sec-WebSocket-Protocol")
                    }
                }
            }

            "grpc" -> {
                JSONObject().put("type", "grpc").apply {
                    grpcServiceName?.takeIf { it.isNotBlank() }?.let { put("service_name", it) }
                }
            }

            "http", "h2" -> {
                JSONObject().put("type", "http").apply {
                    path?.takeIf { it.isNotBlank() }?.let { put("path", it) }
                    hostHeader
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotBlank() }
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { hosts ->
                            put("host", JSONArray().apply { hosts.forEach(::put) })
                        }
                }
            }

            "httpupgrade" -> {
                JSONObject().put("type", "httpupgrade").apply {
                    path?.takeIf { it.isNotBlank() }?.let { put("path", it) }
                    hostHeader?.takeIf { it.isNotBlank() }?.let { put("host", it) }
                }
            }

            else -> throw IllegalArgumentException("Unsupported transport type: $transportType")
        }
    }

    private fun buildTls(
        security: String,
        host: String,
        serverName: String?,
        insecure: Boolean,
        alpn: List<String>,
        fingerprint: String?,
        realityPublicKey: String?,
        realityShortId: String?,
    ): JSONObject? {
        if (security == "none" || security.isBlank()) {
            return null
        }
        if (security != "tls" && security != "reality") {
            throw IllegalArgumentException("Unsupported security type: $security")
        }

        val resolvedServerName = serverName?.takeIf { it.isNotBlank() }
            ?: host.takeUnless(::isIpAddress)

        val tls = JSONObject().put("enabled", true)
        resolvedServerName?.let { tls.put("server_name", it) }
        if (insecure) {
            tls.put("insecure", true)
        }
        if (alpn.isNotEmpty()) {
            tls.put("alpn", JSONArray().apply { alpn.forEach(::put) })
        }

        if (security == "reality") {
            if (resolvedServerName.isNullOrBlank()) {
                throw IllegalArgumentException("REALITY link is missing SNI")
            }
            val publicKey = realityPublicKey?.takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("REALITY link is missing public key")
            tls.put(
                "utls",
                JSONObject()
                    .put("enabled", true)
                    .put("fingerprint", fingerprint?.ifBlank { "chrome" } ?: "chrome"),
            )
            tls.put(
                "reality",
                JSONObject()
                    .put("enabled", true)
                    .put("public_key", publicKey)
                    .apply {
                        realityShortId?.takeIf { it.isNotBlank() }?.let { put("short_id", it) }
                    },
            )
        } else if (!fingerprint.isNullOrBlank()) {
            tls.put(
                "utls",
                JSONObject()
                    .put("enabled", true)
                    .put("fingerprint", fingerprint),
            )
        }

        return tls
    }

    private fun buildConfig(outbound: JSONObject): String {
        val outbounds = JSONArray()
            .put(outbound)
            .put(JSONObject().put("type", "direct").put("tag", "direct"))
            .put(JSONObject().put("type", "block").put("tag", "block"))

        return ClientConfigNormalizer.normalize(
            JSONObject()
            .put("log", JSONObject().put("level", "warn"))
            .put("route", JSONObject().put("auto_detect_interface", true).put("final", ProxyTag))
            .put("outbounds", outbounds)
            .toString()
        )
    }

    private fun buildProfileName(protocol: String, host: String, explicitName: String?): String {
        val cleanName = explicitName?.trim()?.takeIf { it.isNotBlank() }
        return cleanName ?: "$protocol $host"
    }

    private fun decodeBase64(value: String): ByteArray {
        val normalized = value.trim().replace('-', '+').replace('_', '/')
        val padded = normalized.padEnd(((normalized.length + 3) / 4) * 4, '=')
        return try {
            Base64.getDecoder().decode(padded)
        } catch (_: IllegalArgumentException) {
            Base64.getUrlDecoder().decode(value.trim())
        }
    }

    private fun decode(value: String?): String? {
        if (value.isNullOrBlank()) {
            return null
        }
        return URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }

    private fun isIpAddress(host: String): Boolean =
        host.matches(Regex("""\d{1,3}(\.\d{1,3}){3}""")) || host.contains(":")

    private fun parseBoolean(value: String?): Boolean =
        value.equals("1") || value.equals("true", ignoreCase = true)

    private class QueryParams(private val values: Map<String, String>) {
        fun string(vararg keys: String): String? =
            keys.firstNotNullOfOrNull { key ->
                values[key]?.takeIf { it.isNotBlank() }
            }

        fun boolean(vararg keys: String): Boolean = parseBoolean(string(*keys))

        fun csv(vararg keys: String): List<String> =
            string(*keys)
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                .orEmpty()

        companion object {
            fun parse(rawQuery: String?): QueryParams {
                if (rawQuery.isNullOrBlank()) {
                    return QueryParams(emptyMap())
                }
                val values = mutableMapOf<String, String>()
                rawQuery.split("&").forEach { part ->
                    if (part.isBlank()) {
                        return@forEach
                    }
                    val key = decode(part.substringBefore("=")) ?: return@forEach
                    val value = decode(part.substringAfter("=", ""))
                    values[key] = value.orEmpty()
                }
                return QueryParams(values)
            }
        }
    }

    private fun JSONObject.string(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key ->
            optString(key).takeIf { it.isNotBlank() && it != "null" }
        }
}
