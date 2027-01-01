package com.ranjit.geminicustom.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.TimeUnit

data class DiscoveryResult(
    val gatewayUrl: String,
    val authToken: String,
    val version: String = "",
    val hostname: String = "",
)

/**
 * Zero-Touch Automatic Gateway Discovery & Pairing:
 * 1) Probes saved/default URL quickly (1.2s)
 * 2) Sends UDP broadcast "GEMINI_CUSTOM_DISCOVER" on :8401 (handles DHCP IP changes instantaneously!)
 * 3) Sweeps local Wi-Fi /24 subnet on :8400 if router isolates UDP broadcasts
 * 4) Automatically claims Bearer token via POST /v1/pairing/auto on trusted private LAN / Tailscale
 */
object AutoDiscoveryManager {
    private const val DISCOVERY_PORT = 8401
    private const val HTTP_PORT = 8400
    private val MAGIC = "GEMINI_CUSTOM_DISCOVER".toByteArray(Charsets.UTF_8)
    private val json = Json { ignoreUnknownKeys = true }
    private val emptyJson = "{}".toRequestBody("application/json; charset=utf-8".toMediaType())

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(900, TimeUnit.MILLISECONDS)
        .readTimeout(1200, TimeUnit.MILLISECONDS)
        .build()

    suspend fun discoverAndPair(currentUrl: String, currentToken: String): DiscoveryResult? = withContext(Dispatchers.IO) {
        val candidates = buildList {
            if (currentUrl.isNotBlank()) add(currentUrl.trim().trimEnd('/'))
            add("http://192.168.1.176:$HTTP_PORT")
            add("http://10.0.2.2:$HTTP_PORT") // Android emulator host
        }.distinct()

        // Step 1: Quick probe of known URLs
        for (url in candidates) {
            val h = probeHealth(url)
            if (h != null) {
                val tok = ensurePairedToken(url, currentToken)
                if (!tok.isNullOrBlank()) {
                    return@withContext DiscoveryResult(url, tok, h.first, h.second)
                }
            }
        }

        // Step 2: UDP Broadcast Discovery (:8401)
        val udpHit = udpBroadcastDiscover()
        if (udpHit != null) {
            val h = probeHealth(udpHit)
            if (h != null) {
                val tok = ensurePairedToken(udpHit, currentToken)
                if (!tok.isNullOrBlank()) {
                    return@withContext DiscoveryResult(udpHit, tok, h.first, h.second)
                }
            }
        }

        // Step 3: Fast parallel /24 Wi-Fi subnet sweep on :8400
        val prefix = findLocalLanPrefix()
        if (prefix != null) {
            val foundUrl = sweepSubnet(prefix)
            if (foundUrl != null) {
                val h = probeHealth(foundUrl)
                if (h != null) {
                    val tok = ensurePairedToken(foundUrl, currentToken)
                    if (!tok.isNullOrBlank()) {
                        return@withContext DiscoveryResult(foundUrl, tok, h.first, h.second)
                    }
                }
            }
        }
        null
    }

    private fun probeHealth(baseUrl: String): Pair<String, String>? = runCatching {
        val req = Request.Builder().url("$baseUrl/v1/health").get().build()
        probeClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val obj = json.parseToJsonElement(resp.body?.string() ?: return null).jsonObject
            if (obj["status"]?.jsonPrimitive?.content != "ok") return null
            val ver = obj["version"]?.jsonPrimitive?.content ?: ""
            val host = obj["hostname"]?.jsonPrimitive?.content ?: ""
            ver to host
        }
    }.getOrNull()

    private fun ensurePairedToken(baseUrl: String, existingToken: String): String? {
        if (existingToken.isNotBlank()) {
            val ok = runCatching {
                val req = Request.Builder()
                    .url("$baseUrl/v1/auth/status")
                    .header("Authorization", "Bearer $existingToken")
                    .get()
                    .build()
                probeClient.newCall(req).execute().use { it.isSuccessful }
            }.getOrDefault(false)
            if (ok) return existingToken
        }
        return runCatching {
            val req = Request.Builder()
                .url("$baseUrl/v1/pairing/auto")
                .post(emptyJson)
                .build()
            probeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val obj = json.parseToJsonElement(resp.body?.string() ?: return null).jsonObject
                obj["auth_token"]?.jsonPrimitive?.content
            }
        }.getOrNull()
    }

    private fun udpBroadcastDiscover(): String? = runCatching {
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.soTimeout = 900
            val sendPacket = DatagramPacket(
                MAGIC,
                MAGIC.size,
                InetAddress.getByName("255.255.255.255"),
                DISCOVERY_PORT,
            )
            socket.send(sendPacket)
            val buf = ByteArray(1024)
            val recv = DatagramPacket(buf, buf.size)
            socket.receive(recv)
            val body = String(recv.data, 0, recv.length, Charsets.UTF_8)
            val obj = json.parseToJsonElement(body).jsonObject
            if (obj["service"]?.jsonPrimitive?.content == "gemini-custom-gateway") {
                val port = obj["port"]?.jsonPrimitive?.intOrNull ?: HTTP_PORT
                val ip = recv.address.hostAddress ?: return null
                return "http://$ip:$port"
            }
            null
        }
    }.getOrNull()

    private fun findLocalLanPrefix(): String? = runCatching {
        val ifaces = NetworkInterface.getNetworkInterfaces()?.toList() ?: return null
        for (iface in ifaces) {
            if (!iface.isUp || iface.isLoopback) continue
            for (addr in iface.inetAddresses.toList()) {
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val ip = addr.hostAddress ?: continue
                    if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                        return ip.substringBeforeLast('.')
                    }
                }
            }
        }
        null
    }.getOrNull()

    private suspend fun sweepSubnet(prefix: String): String? = coroutineScope {
        val sem = Semaphore(32)
        val jobs = (1..254).map { host ->
            async(Dispatchers.IO) {
                sem.withPermit {
                    val url = "http://$prefix.$host:$HTTP_PORT"
                    if (probeHealth(url) != null) url else null
                }
            }
        }
        jobs.awaitAll().firstOrNull { it != null }
    }
}
