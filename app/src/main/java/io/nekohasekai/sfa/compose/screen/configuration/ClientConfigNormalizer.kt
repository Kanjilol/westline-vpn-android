package io.nekohasekai.sfa.compose.screen.configuration

import org.json.JSONArray
import org.json.JSONObject

object ClientConfigNormalizer {
    private const val TunTag = "tun-in"
    private const val DefaultProxyTag = "proxy"
    private const val DirectTag = "direct"
    private const val BlockTag = "block"
    private const val LocalDnsTag = "local"

    enum class DnsMode {
        Missing,
        LocalOnly,
        Custom,
    }

    data class Inspection(
        val hasTunInbound: Boolean,
        val dnsMode: DnsMode,
        val defaultDomainResolver: String?,
        val hasDnsHijackRule: Boolean,
        val hasPrivateDirectRule: Boolean,
        val hasDirectOutbound: Boolean,
        val hasBlockOutbound: Boolean,
    ) {
        val isLikelyNormalized: Boolean
            get() = hasTunInbound && hasDnsHijackRule && hasPrivateDirectRule && hasDirectOutbound && hasBlockOutbound
    }

    fun normalize(content: String): String {
        val trimmed = content.trim()
        if (!trimmed.startsWith("{")) {
            return content
        }

        val root = JSONObject(trimmed)
        val outbounds = root.optJSONArray("outbounds") ?: return content
        val proxyTag = ensureProxyTag(outbounds) ?: return content
        val hadDns = root.has("dns")
        val hadRoute = root.has("route")

        ensureTunInbound(root)
        ensureDnsFallback(root)
        ensureRoute(root, proxyTag, setDefaultDomainResolver = !hadDns && !hadRoute)
        ensureDirectAndBlockOutbounds(outbounds)

        return root.toString()
    }

    fun normalizeManaged(content: String): String {
        val normalized = normalize(content)
        val trimmed = normalized.trim()
        if (!trimmed.startsWith("{")) {
            return normalized
        }

        val root = JSONObject(trimmed)
        ensureManagedDnsFallback(root)
        ensureManagedRouteDefaults(root)
        return root.toString()
    }

    fun inspect(content: String): Inspection? {
        val trimmed = content.trim()
        if (!trimmed.startsWith("{")) {
            return null
        }
        return runCatching {
            val root = JSONObject(trimmed)
            val outbounds = root.optJSONArray("outbounds")
            val route = root.optJSONObject("route")
            val rules = route?.optJSONArray("rules") ?: JSONArray()
            Inspection(
                hasTunInbound = hasTunInbound(root),
                dnsMode = detectDnsMode(root.optJSONObject("dns")),
                defaultDomainResolver = route?.optString("default_domain_resolver")?.takeIf { it.isNotBlank() },
                hasDnsHijackRule = hasDnsHijackRule(rules),
                hasPrivateDirectRule = hasPrivateDirectRule(rules),
                hasDirectOutbound = hasOutboundTag(outbounds, DirectTag),
                hasBlockOutbound = hasOutboundTag(outbounds, BlockTag),
            )
        }.getOrNull()
    }

    fun willUseVpn(content: String): Boolean {
        val trimmed = content.trim()
        if (!trimmed.startsWith("{")) {
            return false
        }
        return try {
            hasTunInbound(JSONObject(trimmed)) || hasTunInbound(JSONObject(normalize(trimmed)))
        } catch (_: Exception) {
            false
        }
    }

    private fun ensureTunInbound(root: JSONObject) {
        val inbounds = root.optJSONArray("inbounds") ?: JSONArray().also { root.put("inbounds", it) }
        for (index in 0 until inbounds.length()) {
            val inbound = inbounds.optJSONObject(index) ?: continue
            if (inbound.optString("type") != "tun") {
                continue
            }
            if (inbound.optString("tag").isBlank()) {
                inbound.put("tag", TunTag)
            }
            val addresses = inbound.optJSONArray("address")
            if (addresses == null || addresses.length() == 0) {
                inbound.put("address", JSONArray().put("172.19.0.1/30"))
            }
            if (!inbound.has("auto_route")) {
                inbound.put("auto_route", true)
            }
            if (!inbound.has("strict_route")) {
                inbound.put("strict_route", true)
            }
            return
        }

        inbounds.put(
            JSONObject()
                .put("type", "tun")
                .put("tag", TunTag)
                .put("address", JSONArray().put("172.19.0.1/30"))
                .put("auto_route", true)
                .put("strict_route", true),
        )
    }

    private fun ensureDnsFallback(root: JSONObject) {
        if (root.has("dns")) {
            return
        }
        root.put(
            "dns",
            JSONObject()
                .put("strategy", "ipv4_only")
                .put(
                    "servers",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("type", "local")
                                .put("tag", LocalDnsTag),
                        ),
                )
                .put("final", LocalDnsTag),
        )
    }

    private fun ensureManagedDnsFallback(root: JSONObject) {
        val dns = root.optJSONObject("dns") ?: JSONObject().also { root.put("dns", it) }
        val servers = dns.optJSONArray("servers") ?: JSONArray().also { dns.put("servers", it) }
        for (index in 0 until servers.length()) {
            val server = servers.optJSONObject(index) ?: continue
            if (server.optString("type") == "local" || server.optString("tag") == LocalDnsTag) {
                if (server.optString("tag").isBlank()) {
                    server.put("tag", LocalDnsTag)
                }
                return
            }
        }
        servers.put(
            JSONObject()
                .put("type", "local")
                .put("tag", LocalDnsTag),
        )
    }

    private fun ensureManagedRouteDefaults(root: JSONObject) {
        val route = root.optJSONObject("route") ?: JSONObject().also { root.put("route", it) }
        if (route.optString("default_domain_resolver").isNullOrBlank()) {
            route.put("default_domain_resolver", LocalDnsTag)
        }
    }

    private fun ensureRoute(root: JSONObject, proxyTag: String, setDefaultDomainResolver: Boolean) {
        val route = root.optJSONObject("route") ?: JSONObject().also { root.put("route", it) }
        if (!route.has("auto_detect_interface")) {
            route.put("auto_detect_interface", true)
        }
        if (setDefaultDomainResolver && route.optString("default_domain_resolver").isNullOrBlank()) {
            route.put("default_domain_resolver", LocalDnsTag)
        }
        if (route.optString("final").isNullOrBlank()) {
            route.put("final", proxyTag)
        }

        val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }
        removeLegacyTestRules(rules)
        if (!hasDnsHijackRule(rules)) {
            rules.put(
                JSONObject()
                    .put("port", 53)
                    .put("action", "hijack-dns"),
            )
        }
        if (!hasPrivateDirectRule(rules)) {
            rules.put(
                JSONObject()
                    .put("ip_is_private", true)
                    .put("outbound", DirectTag),
            )
        }
    }

    private fun removeLegacyTestRules(rules: JSONArray) {
        for (index in rules.length() - 1 downTo 0) {
            val rule = rules.optJSONObject(index) ?: continue
            if (isLegacyUdp443RejectRule(rule) || isLegacyPort853RejectRule(rule)) {
                rules.remove(index)
            }
        }
    }

    private fun ensureDirectAndBlockOutbounds(outbounds: JSONArray) {
        if (!hasOutboundTag(outbounds, DirectTag)) {
            outbounds.put(JSONObject().put("type", DirectTag).put("tag", DirectTag))
        }
        if (!hasOutboundTag(outbounds, BlockTag)) {
            outbounds.put(JSONObject().put("type", BlockTag).put("tag", BlockTag))
        }
    }

    private fun ensureProxyTag(outbounds: JSONArray): String? {
        var firstClientOutbound: JSONObject? = null
        for (index in 0 until outbounds.length()) {
            val outbound = outbounds.optJSONObject(index) ?: continue
            val type = outbound.optString("type")
            if (type == DirectTag || type == BlockTag || type == "dns") {
                continue
            }
            if (firstClientOutbound == null) {
                firstClientOutbound = outbound
            }
            val tag = outbound.optString("tag")
            if (tag.isNotBlank()) {
                return tag
            }
        }

        if (firstClientOutbound != null) {
            firstClientOutbound.put("tag", DefaultProxyTag)
            return DefaultProxyTag
        }
        return null
    }

    private fun hasTunInbound(root: JSONObject): Boolean {
        val inbounds = root.optJSONArray("inbounds") ?: return false
        for (index in 0 until inbounds.length()) {
            if (inbounds.optJSONObject(index)?.optString("type") == "tun") {
                return true
            }
        }
        return false
    }

    private fun hasDnsHijackRule(rules: JSONArray): Boolean {
        for (index in 0 until rules.length()) {
            val rule = rules.optJSONObject(index) ?: continue
            if (rule.optString("action") != "hijack-dns") {
                continue
            }
            if (rule.optInt("port") == 53 || rule.optString("protocol") == "dns") {
                return true
            }
        }
        return false
    }

    private fun hasPrivateDirectRule(rules: JSONArray): Boolean {
        for (index in 0 until rules.length()) {
            val rule = rules.optJSONObject(index) ?: continue
            if (rule.optBoolean("ip_is_private") && rule.optString("outbound") == DirectTag) {
                return true
            }
        }
        return false
    }

    private fun hasOutboundTag(outbounds: JSONArray?, tag: String): Boolean {
        if (outbounds == null) {
            return false
        }
        for (index in 0 until outbounds.length()) {
            if (outbounds.optJSONObject(index)?.optString("tag") == tag) {
                return true
            }
        }
        return false
    }

    private fun detectDnsMode(dns: JSONObject?): DnsMode {
        if (dns == null) {
            return DnsMode.Missing
        }
        val servers = dns.optJSONArray("servers") ?: return DnsMode.Missing
        if (servers.length() == 0) {
            return DnsMode.Missing
        }
        for (index in 0 until servers.length()) {
            val server = servers.optJSONObject(index) ?: return DnsMode.Custom
            if (server.optString("type") != "local") {
                return DnsMode.Custom
            }
        }
        return if (dns.optString("final").ifBlank { LocalDnsTag } == LocalDnsTag) {
            DnsMode.LocalOnly
        } else {
            DnsMode.Custom
        }
    }

    private fun isLegacyUdp443RejectRule(rule: JSONObject): Boolean =
        rule.optString("action") == "reject" &&
            rule.optString("network") == "udp" &&
            rule.optInt("port") == 443

    private fun isLegacyPort853RejectRule(rule: JSONObject): Boolean =
        rule.optString("action") == "reject" &&
            rule.optInt("port") == 853

    private fun String?.isNullOrBlank(): Boolean = this == null || this.isBlank()
}
