package com.example.core.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

data class RemoteHostProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String = "root",
    val tag: String = "VPS",
    val keyPathHint: String = "",
    val localForward: String = "",
    val notes: String = "",
    val lastLatencyMs: Long? = null,
    val lastOnline: Boolean? = null,
) {
    fun buildSshCommand(): String = buildString {
        append("ssh")
        if (port != 22) append(" -p ").append(port)
        if (keyPathHint.isNotBlank()) append(" -i \"").append(keyPathHint.trim()).append('"')
        if (localForward.isNotBlank()) append(" -L ").append(localForward.trim())
        append(' ').append(username.ifBlank { "root" }).append('@').append(host.trim())
    }

    fun buildSftpCommand(): String = buildString {
        append("sftp")
        if (port != 22) append(" -P ").append(port)
        if (keyPathHint.isNotBlank()) append(" -i \"").append(keyPathHint.trim()).append('"')
        append(' ').append(username.ifBlank { "root" }).append('@').append(host.trim())
    }

    fun buildTunnelCommand(localPort: Int = 8080, remotePort: Int = 8080): String = buildString {
        append("ssh -N -L ").append(localPort).append(":127.0.0.1:").append(remotePort)
        if (port != 22) append(" -p ").append(port)
        if (keyPathHint.isNotBlank()) append(" -i \"").append(keyPathHint.trim()).append('"')
        append(' ').append(username.ifBlank { "root" }).append('@').append(host.trim())
    }
}

data class ProbeResult(
    val hostId: String,
    val reachable: Boolean,
    val latencyMs: Long?,
    val message: String,
)

/**
 * Local JSON persistence + real TCP socket reachability probes for SSH / Remote PC profiles.
 * Never stores plaintext passwords — only connection metadata and optional key path hints.
 */
class RemoteHostManager(homeDir: File) {
    private val storeFile = File(homeDir, ".config/lincore/ssh_hosts.json")

    suspend fun loadHosts(): List<RemoteHostProfile> = withContext(Dispatchers.IO) {
        if (!storeFile.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(storeFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val host = obj.optString("host").trim()
                    if (host.isEmpty()) continue
                    add(
                        RemoteHostProfile(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            name = obj.optString("name").ifBlank { host },
                            host = host,
                            port = obj.optInt("port", 22).coerceIn(1, 65535),
                            username = obj.optString("username").ifBlank { "root" },
                            tag = obj.optString("tag").ifBlank { "VPS" },
                            keyPathHint = obj.optString("keyPathHint"),
                            localForward = obj.optString("localForward"),
                            notes = obj.optString("notes"),
                            lastLatencyMs = if (obj.has("lastLatencyMs") && !obj.isNull("lastLatencyMs")) obj.optLong("lastLatencyMs") else null,
                            lastOnline = if (obj.has("lastOnline") && !obj.isNull("lastOnline")) obj.optBoolean("lastOnline") else null,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveHosts(hosts: List<RemoteHostProfile>) = withContext(Dispatchers.IO) {
        runCatching {
            storeFile.parentFile?.mkdirs()
            val arr = JSONArray()
            hosts.forEach { h ->
                arr.put(
                    JSONObject().apply {
                        put("id", h.id)
                        put("name", h.name)
                        put("host", h.host)
                        put("port", h.port)
                        put("username", h.username)
                        put("tag", h.tag)
                        put("keyPathHint", h.keyPathHint)
                        put("localForward", h.localForward)
                        put("notes", h.notes)
                        if (h.lastLatencyMs != null) put("lastLatencyMs", h.lastLatencyMs)
                        if (h.lastOnline != null) put("lastOnline", h.lastOnline)
                    },
                )
            }
            storeFile.writeText(arr.toString(2), Charsets.UTF_8)
        }
    }

    /** Real TCP handshake probe — measures actual round-trip latency to host:port. */
    suspend fun probeHost(profile: RemoteHostProfile, timeoutMs: Int = 3500): ProbeResult =
        withContext(Dispatchers.IO) {
            val startNs = System.nanoTime()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(profile.host.trim(), profile.port), timeoutMs)
                }
                val ms = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                ProbeResult(
                    hostId = profile.id,
                    reachable = true,
                    latencyMs = ms,
                    message = "Port ${profile.port} reachable · ${ms} ms",
                )
            } catch (e: Exception) {
                ProbeResult(
                    hostId = profile.id,
                    reachable = false,
                    latencyMs = null,
                    message = e.message?.take(80) ?: "Connection refused / timed out",
                )
            }
        }
}
