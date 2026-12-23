package com.zenith.detox.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.zenith.detox.R
import com.zenith.detox.data.db.ZenithDatabase
import com.zenith.detox.domain.RuleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

class LocalDnsVpnService : VpnService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    @Volatile private var running = false
    @Volatile private var blockedDomains: List<String> = emptyList()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopVpn()
            return START_NOT_STICKY
        }
        startForegroundNotification()
        startVpnTunnel()
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        val channelId = "zenith_dns_blocker"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Website & Adult Blocker", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notif = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_zenith_launcher)
            .setContentTitle("Zenith Website Shield Active")
            .setContentText("On-device DNS filter protecting against adult & distracting sites")
            .setOngoing(true)
            .build()
        startForeground(101, notif)
    }

    private fun startVpnTunnel() {
        if (running) return
        val builder = Builder()
            .setSession("Zenith On-Device DNS Shield")
            .addAddress("10.88.0.1", 32)
            .addDnsServer("10.88.0.2")
            .addRoute("10.88.0.2", 32)

        vpnInterface = builder.establish() ?: return
        running = true

        val db = ZenithDatabase.getInstance(applicationContext)
        scope.launch {
            db.blockedDomainDao().observeAll().collect { list ->
                blockedDomains = list.filter { it.isEnabled }.map { it.domain }
            }
        }

        scope.launch {
            val fd = vpnInterface?.fileDescriptor ?: return@launch
            val input = FileInputStream(fd)
            val output = FileOutputStream(fd)
            val packet = ByteArray(32767)

            while (running) {
                val length = runCatching { input.read(packet) }.getOrDefault(-1)
                if (length <= 0) continue

                val response = handleIpPacket(packet, length)
                if (response != null) {
                    runCatching { output.write(response) }
                }
            }
        }
    }

    private fun handleIpPacket(raw: ByteArray, length: Int): ByteArray? {
        if (length < 28) return null
        val version = (raw[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihl = (raw[0].toInt() and 0x0F) * 4
        val protocol = raw[9].toInt() and 0xFF
        if (protocol != 17 || length < ihl + 8) return null // UDP only

        val dstPort = ((raw[ihl + 2].toInt() and 0xFF) shl 8) or (raw[ihl + 3].toInt() and 0xFF)
        if (dstPort != 53) return null

        val dnsOffset = ihl + 8
        val dnsLen = length - dnsOffset
        if (dnsLen < 12) return null

        val dnsPayload = raw.copyOfRange(dnsOffset, length)
        val qName = parseDnsQuestionDomain(dnsPayload)

        val replyDnsPayload = if (qName != null && RuleEngine.isBlockedDomainMatch(qName, blockedDomains) != null) {
            buildNxDomainReply(dnsPayload)
        } else {
            forwardDnsUpstream(dnsPayload) ?: return null
        }

        return wrapUdpReply(raw, ihl, replyDnsPayload)
    }

    private fun parseDnsQuestionDomain(dns: ByteArray): String? {
        var idx = 12
        val sb = StringBuilder()
        while (idx < dns.size) {
            val len = dns[idx].toInt() and 0xFF
            if (len == 0) break
            idx++
            if (idx + len > dns.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(dns, idx, len, Charsets.US_ASCII))
            idx += len
        }
        return sb.toString().ifBlank { null }
    }

    private fun buildNxDomainReply(request: ByteArray): ByteArray {
        val reply = request.copyOf()
        // QR=1, Opcode=0, AA=1, RD=1, RA=1, RCODE=3 (NXDOMAIN)
        reply[2] = (0x81).toByte()
        reply[3] = (0x83).toByte()
        reply[6] = 0
        reply[7] = 0
        return reply
    }

    private fun forwardDnsUpstream(query: ByteArray): ByteArray? {
        return runCatching {
            val socket = DatagramSocket()
            protect(socket)
            socket.soTimeout = 2500
            val upstream = InetAddress.getByName("1.1.1.1")
            socket.send(DatagramPacket(query, query.size, upstream, 53))
            val buf = ByteArray(2048)
            val resp = DatagramPacket(buf, buf.size)
            socket.receive(resp)
            socket.close()
            buf.copyOfRange(0, resp.length)
        }.getOrNull()
    }

    private fun wrapUdpReply(origIp: ByteArray, ihl: Int, udpPayload: ByteArray): ByteArray {
        val totalLen = ihl + 8 + udpPayload.size
        val out = ByteArray(totalLen)
        System.arraycopy(origIp, 0, out, 0, ihl)

        // Swap src and dst IP
        System.arraycopy(origIp, 16, out, 12, 4)
        System.arraycopy(origIp, 12, out, 16, 4)

        // Total length
        out[2] = ((totalLen ushr 8) and 0xFF).toByte()
        out[3] = (totalLen and 0xFF).toByte()

        // IP header checksum
        out[10] = 0
        out[11] = 0
        val ipChecksum = computeChecksum(out, 0, ihl)
        out[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        out[11] = (ipChecksum and 0xFF).toByte()

        // Swap UDP ports
        out[ihl] = origIp[ihl + 2]
        out[ihl + 1] = origIp[ihl + 3]
        out[ihl + 2] = origIp[ihl]
        out[ihl + 3] = origIp[ihl + 1]

        val udpLen = 8 + udpPayload.size
        out[ihl + 4] = ((udpLen ushr 8) and 0xFF).toByte()
        out[ihl + 5] = (udpLen and 0xFF).toByte()
        out[ihl + 6] = 0
        out[ihl + 7] = 0

        System.arraycopy(udpPayload, 0, out, ihl + 8, udpPayload.size)
        return out
    }

    private fun computeChecksum(buf: ByteArray, offset: Int, len: Int): Int {
        val bb = ByteBuffer.wrap(buf, offset, len)
        var sum = 0
        var remaining = len
        while (remaining > 1) {
            sum += bb.short.toInt() and 0xFFFF
            remaining -= 2
        }
        if (remaining > 0) {
            sum += (bb.get().toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    private fun stopVpn() {
        running = false
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopVpn()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.zenith.detox.STOP_VPN"
    }
}
