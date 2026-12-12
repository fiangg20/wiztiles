package com.bases.wiztiles

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException

data class SysInfo(val mac: String, val module: String)

data class Found(val ip: String, val mac: String)

/** Talks to WiZ lights over their local UDP protocol (port 38899). */
object WizClient {
    private const val PORT = 38899

    private class Lan(val ip: Int, val prefix: Int)

    @Suppress("DEPRECATION")
    private fun wifiNetwork(ctx: Context): Network? {
        return try {
            val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return null
            cm.allNetworks.firstOrNull { n ->
                cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun openSocket(ctx: Context, timeoutMs: Int): DatagramSocket {
        val s = DatagramSocket()
        s.soTimeout = timeoutMs
        s.broadcast = true
        try {
            wifiNetwork(ctx)?.bindSocket(s)
        } catch (e: Exception) {
            // Fall back to the default route.
        }
        return s
    }

    private fun bytesToInt(b: ByteArray): Int =
        ((b[0].toInt() and 0xFF) shl 24) or
            ((b[1].toInt() and 0xFF) shl 16) or
            ((b[2].toInt() and 0xFF) shl 8) or
            (b[3].toInt() and 0xFF)

    private fun intToIp(i: Int): String =
        "${(i ushr 24) and 255}.${(i ushr 16) and 255}.${(i ushr 8) and 255}.${i and 255}"

    private fun localLan(ctx: Context): Lan? {
        try {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val net = wifiNetwork(ctx) ?: cm?.activeNetwork
            val props = if (net != null) cm?.getLinkProperties(net) else null
            val addrs = props?.linkAddresses
            if (addrs != null) {
                for (la in addrs) {
                    val a = la.address
                    if (a is Inet4Address && !a.isLoopbackAddress) {
                        return Lan(bytesToInt(a.address), la.prefixLength)
                    }
                }
            }
        } catch (e: Exception) {
            // Try the fallback below.
        }
        try {
            val all = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (ni in all) {
                for (ia in ni.interfaceAddresses) {
                    val a = ia.address
                    if (a is Inet4Address && !a.isLoopbackAddress && a.isSiteLocalAddress) {
                        return Lan(bytesToInt(a.address), ia.networkPrefixLength.toInt())
                    }
                }
            }
        } catch (e: Exception) {
            // No LAN found.
        }
        return null
    }

    /** Sends one JSON message and waits for the JSON reply. Retries a few times (UDP). */
    suspend fun request(
        ctx: Context,
        ip: String,
        json: String,
        timeoutMs: Int = 450,
        attempts: Int = 3,
    ): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val socket = openSocket(ctx, timeoutMs)
            try {
                val data = json.toByteArray(Charsets.UTF_8)
                val addr = InetAddress.getByName(ip)
                val buf = ByteArray(2048)
                var result: JSONObject? = null
                var i = 0
                while (result == null && i < attempts) {
                    i++
                    socket.send(DatagramPacket(data, data.size, addr, PORT))
                    try {
                        val p = DatagramPacket(buf, buf.size)
                        socket.receive(p)
                        result = JSONObject(String(p.data, 0, p.length, Charsets.UTF_8))
                    } catch (e: SocketTimeoutException) {
                        // Try again.
                    }
                }
                result
            } finally {
                socket.close()
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getPilot(ctx: Context, ip: String, attempts: Int = 2): DeviceState? {
        val reply = request(ctx, ip, """{"method":"getPilot","params":{}}""", 500, attempts)
            ?: return null
        val res = reply.optJSONObject("result") ?: return null
        fun optInt(key: String): Int? = if (res.has(key)) res.optInt(key) else null
        return DeviceState(
            on = res.optBoolean("state", false),
            dimming = optInt("dimming"),
            temp = optInt("temp"),
            sceneId = optInt("sceneId"),
            r = optInt("r"),
            g = optInt("g"),
            b = optInt("b"),
        )
    }

    /** Returns true if the light answered (even with an error). */
    suspend fun setPilot(ctx: Context, ip: String, params: JSONObject): Boolean {
        val msg = JSONObject()
            .put("id", 1)
            .put("method", "setPilot")
            .put("params", params)
        return request(ctx, ip, msg.toString(), 450, 3) != null
    }

    suspend fun systemInfo(ctx: Context, ip: String): SysInfo? {
        val reply = request(ctx, ip, """{"method":"getSystemConfig","params":{}}""", 500, 2)
            ?: return null
        val res = reply.optJSONObject("result") ?: return null
        val mac = res.optString("mac", "")
        if (mac.isEmpty()) return null
        return SysInfo(mac.lowercase(), res.optString("moduleName", ""))
    }

    /** Broadcasts and sweeps the local subnet, collecting every WiZ light that answers. */
    suspend fun discover(ctx: Context, listenMs: Int = 3000): List<Found> =
        withContext(Dispatchers.IO) {
            val found = LinkedHashMap<String, Found>()
            val socket = try {
                openSocket(ctx, 250)
            } catch (e: Exception) {
                return@withContext emptyList<Found>()
            }
            try {
                val lan = localLan(ctx)
                val phoneIp = if (lan != null) intToIp(lan.ip) else "1.2.3.4"
                val reg =
                    """{"method":"registration","params":{"phoneMac":"AAAAAAAAAAAA","register":false,"phoneIp":"$phoneIp","id":"1"}}"""
                val pilot = """{"method":"getPilot","params":{}}"""

                fun sendTo(ip: String, payload: String) {
                    try {
                        val b = payload.toByteArray(Charsets.UTF_8)
                        socket.send(DatagramPacket(b, b.size, InetAddress.getByName(ip), PORT))
                    } catch (e: Exception) {
                        // Ignore unreachable addresses.
                    }
                }

                if (lan != null) {
                    val prefix = if (lan.prefix < 24) 24 else lan.prefix
                    val mask = if (prefix >= 32) -1 else (-1 shl (32 - prefix))
                    val net = lan.ip and mask
                    val broadcast = net or mask.inv()
                    sendTo(intToIp(broadcast), reg)
                    sendTo(intToIp(broadcast), pilot)
                    val hosts = (1 shl (32 - prefix)) - 2
                    for (h in 1..hosts) {
                        val a = net + h
                        if (a != lan.ip) sendTo(intToIp(a), pilot)
                    }
                }
                sendTo("255.255.255.255", reg)
                sendTo("255.255.255.255", pilot)

                val deadline = System.currentTimeMillis() + listenMs
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val p = DatagramPacket(buf, buf.size)
                        socket.receive(p)
                        val text = String(p.data, 0, p.length, Charsets.UTF_8)
                        val res = JSONObject(text).optJSONObject("result")
                        val mac = res?.optString("mac", "") ?: ""
                        val ip = p.address?.hostAddress
                        if (mac.isNotEmpty() && ip != null) {
                            found[mac.lowercase()] = Found(ip, mac.lowercase())
                        }
                    } catch (e: SocketTimeoutException) {
                        // Keep listening until the deadline.
                    } catch (e: Exception) {
                        // Ignore anything that is not a WiZ reply.
                    }
                }
            } finally {
                socket.close()
            }
            found.values.toList()
        }

    /** Full scan: discover, then ask each light what model it is. */
    suspend fun scan(ctx: Context): List<Scanned> {
        val list = discover(ctx, 3000)
        return coroutineScope {
            list.map { f ->
                async {
                    val info = systemInfo(ctx, f.ip)
                    Scanned(f.ip, f.mac, info?.module?.takeIf { it.isNotBlank() })
                }
            }.awaitAll()
        }
    }

    /** Looks for saved devices at new IPs (DHCP can change them) and saves the fix. */
    suspend fun refreshIps(ctx: Context): List<WizDevice> {
        val found = discover(ctx, 2000)
        val saved = Store.devices(ctx)
        val updated = saved.map { d ->
            val f = found.firstOrNull { it.mac == d.mac }
            if (f != null && f.ip != d.ip) d.copy(ip = f.ip) else d
        }
        if (updated != saved) Store.saveDevices(ctx, updated)
        return updated
    }
}
