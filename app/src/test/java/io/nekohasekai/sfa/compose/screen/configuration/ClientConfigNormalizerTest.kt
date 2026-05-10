package io.nekohasekai.sfa.compose.screen.configuration

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientConfigNormalizerTest {
    @Test
    fun `preserves existing dns block`() {
        val input = JSONObject()
            .put(
                "dns",
                JSONObject()
                    .put(
                        "servers",
                        JSONArray().put(
                            JSONObject()
                                .put("type", "https")
                                .put("tag", "remote")
                                .put("server", "1.1.1.1"),
                        ),
                    )
                    .put("final", "remote"),
            )
            .put(
                "outbounds",
                JSONArray().put(
                    JSONObject()
                        .put("type", "vless")
                        .put("tag", "proxy"),
                ),
            )
            .toString()

        val normalized = JSONObject(ClientConfigNormalizer.normalize(input))
        val dns = normalized.getJSONObject("dns")

        assertEquals("https", dns.getJSONArray("servers").getJSONObject(0).getString("type"))
        assertEquals("remote", dns.getString("final"))
        assertEquals(ClientConfigNormalizer.DnsMode.Custom, ClientConfigNormalizer.inspect(normalized.toString())?.dnsMode)
    }

    @Test
    fun `does not inject default domain resolver into existing route`() {
        val input = JSONObject()
            .put("route", JSONObject().put("final", "proxy"))
            .put(
                "outbounds",
                JSONArray().put(
                    JSONObject()
                        .put("type", "vless")
                        .put("tag", "proxy"),
                ),
            )
            .toString()

        val normalized = JSONObject(ClientConfigNormalizer.normalize(input))

        assertFalse(normalized.getJSONObject("route").has("default_domain_resolver"))
    }

    @Test
    fun `creates local dns fallback only when dns is missing`() {
        val input = JSONObject()
            .put(
                "outbounds",
                JSONArray().put(
                    JSONObject()
                        .put("type", "vless")
                        .put("tag", "proxy"),
                ),
            )
            .toString()

        val normalized = JSONObject(ClientConfigNormalizer.normalize(input))
        val inspection = ClientConfigNormalizer.inspect(normalized.toString())

        assertEquals("local", normalized.getJSONObject("dns").getString("final"))
        assertEquals(ClientConfigNormalizer.DnsMode.LocalOnly, inspection?.dnsMode)
        assertEquals("local", inspection?.defaultDomainResolver)
    }

    @Test
    fun `managed config keeps custom dns flow after normalization`() {
        val input = """
            {
              "dns": {
                "strategy": "ipv4_only",
                "servers": [
                  {
                    "type": "tcp",
                    "tag": "remote",
                    "server": "1.1.1.1",
                    "server_port": 53,
                    "detour": "proxy"
                  }
                ],
                "final": "remote"
              },
              "route": {
                "auto_detect_interface": true,
                "final": "proxy"
              },
              "outbounds": [
                {
                  "type": "vless",
                  "tag": "proxy"
                }
              ]
            }
        """.trimIndent()

        val normalized = JSONObject(ClientConfigNormalizer.normalize(input))
        val inspection = ClientConfigNormalizer.inspect(normalized.toString())

        assertEquals("tcp", normalized.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).getString("type"))
        assertEquals("remote", normalized.getJSONObject("dns").getString("final"))
        assertEquals(ClientConfigNormalizer.DnsMode.Custom, inspection?.dnsMode)
        assertNull(inspection?.defaultDomainResolver)
    }

    @Test
    fun `managed normalization adds local dns fallback without changing remote final`() {
        val input = """
            {
              "dns": {
                "strategy": "ipv4_only",
                "servers": [
                  {
                    "type": "tcp",
                    "tag": "remote",
                    "server": "1.1.1.1",
                    "server_port": 53,
                    "detour": "proxy"
                  }
                ],
                "final": "remote"
              },
              "route": {
                "auto_detect_interface": true,
                "final": "proxy"
              },
              "outbounds": [
                {
                  "type": "vless",
                  "tag": "proxy"
                }
              ]
            }
        """.trimIndent()

        val normalized = JSONObject(ClientConfigNormalizer.normalizeManaged(input))
        val inspection = ClientConfigNormalizer.inspect(normalized.toString())
        val servers = normalized.getJSONObject("dns").getJSONArray("servers")

        assertEquals("remote", normalized.getJSONObject("dns").getString("final"))
        assertTrue((0 until servers.length()).any { index ->
            val server = servers.getJSONObject(index)
            server.getString("type") == "local" && server.getString("tag") == "local"
        })
        assertEquals(ClientConfigNormalizer.DnsMode.Custom, inspection?.dnsMode)
        assertEquals("local", inspection?.defaultDomainResolver)
    }

    @Test
    fun `existing tun settings are only backfilled`() {
        val input = JSONObject()
            .put(
                "inbounds",
                JSONArray().put(
                    JSONObject()
                        .put("type", "tun")
                        .put("tag", "custom-tun")
                        .put("address", JSONArray().put("10.0.0.1/30"))
                        .put("auto_route", false),
                ),
            )
            .put(
                "outbounds",
                JSONArray().put(
                    JSONObject()
                        .put("type", "vless")
                        .put("tag", "proxy"),
                ),
            )
            .toString()

        val normalized = JSONObject(ClientConfigNormalizer.normalize(input))
        val tunInbound = normalized.getJSONArray("inbounds").getJSONObject(0)

        assertEquals("custom-tun", tunInbound.getString("tag"))
        assertEquals("10.0.0.1/30", tunInbound.getJSONArray("address").getString(0))
        assertFalse(tunInbound.getBoolean("auto_route"))
        assertTrue(tunInbound.getBoolean("strict_route"))
    }
}
