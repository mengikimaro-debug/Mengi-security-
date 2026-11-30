package com.example.vpn

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.example.data.local.NgaoDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.system.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

enum class VpnShieldMode(val labelSw: String) {
    OFF("Imezimwa"),
    DNS_AD_BLOCKER("Kizuia Matangazo (DNS Shield)"),
    APP_DATA_FIREWALL("Kizuia Data kwa Programu"),
}

data class BlockedEvent(
    val domain: String,
    val timestamp: Long = System.currentTimeMillis(),
)

data class VpnRuntimeState(
    val isRunning: Boolean = false,
    val mode: VpnShieldMode = VpnShieldMode.OFF,
    val sessionBlockedAds: Int = 0,
    val sessionBlockedPackets: Int = 0,
    val blockedPackagesCount: Int = 0,
    val recentBlockedEvents: List<BlockedEvent> = emptyList(),
)

class NgaoVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var tunnelJob: Job? = null

    private lateinit var database: NgaoDatabase
    private lateinit var settingsStore: SettingsDataStore

    override fun onCreate() {
        super.onCreate()
        database = NgaoDatabase.getInstance(applicationContext)
        settingsStore = SettingsDataStore(applicationContext)
        NotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_AD_BLOCK -> {
                startVpnForeground("Kizuia Matangazo (DNS Shield) kinafanya kazi")
                startDnsAdBlockerTunnel()
            }
            ACTION_START_APP_FIREWALL -> {
                val blockedPkgs = intent.getStringArrayListExtra(EXTRA_BLOCKED_PACKAGES) ?: arrayListOf()
                startVpnForeground("Kizuia Data kinazuia programu ${blockedPkgs.size}")
                startAppFirewallTunnel(blockedPkgs)
            }
        }
        return START_STICKY
    }

    private fun startVpnForeground(subtitle: String) {
        val notif = NotificationHelper.buildVpnForegroundNotification(this, subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIF_ID_VPN,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_VPN, notif)
        }
    }

    private fun startDnsAdBlockerTunnel() {
        stopTunnel()
        tunnelJob = serviceScope.launch {
            try {
                val customBlocked = database.blockedDomainDao().getEnabledDomains()
                    .map { it.lowercase().trim() }
                    .toSet()

                val builder = Builder()
                    .setSession("Meng Security Ad Shield")
                    .setMtu(1500)
                    .addAddress("10.88.0.2", 32)
                    .addDnsServer("10.88.0.1")
                    .addRoute("10.88.0.1", 32)

                try {
                    builder.addDisallowedApplication(packageName)
                } catch (_: Exception) {
                }

                val pfd = builder.establish() ?: run {
                    updateStoppedState()
                    stopSelf()
                    return@launch
                }
                vpnInterface = pfd

                _runtimeState.value = _runtimeState.value.copy(
                    isRunning = true,
                    mode = VpnShieldMode.DNS_AD_BLOCKER,
                    blockedPackagesCount = 0,
                )
                settingsStore.setVpnFlags(adBlocker = true, appFirewall = false)

                val input = FileInputStream(pfd.fileDescriptor)
                val output = FileOutputStream(pfd.fileDescriptor)
                val buffer = ByteArray(32767)

                while (isActive && vpnInterface != null) {
                    val length = try {
                        input.read(buffer)
                    } catch (_: Exception) {
                        break
                    }
                    if (length <= 0) continue

                    val packet = buffer.copyOf(length)
                    handleDnsPacket(packet, customBlocked, output)
                }
            } catch (_: Exception) {
                // Gracefully shut down if TUN interface closed
            } finally {
                if (_runtimeState.value.mode == VpnShieldMode.DNS_AD_BLOCKER) {
                    updateStoppedState()
                }
            }
        }
    }

    private fun startAppFirewallTunnel(blockedPackages: List<String>) {
        stopTunnel()
        tunnelJob = serviceScope.launch {
            try {
                val filteredPackages = blockedPackages.filter { it != packageName }.distinct()
                if (filteredPackages.isEmpty()) {
                    updateStoppedState()
                    stopSelf()
                    return@launch
                }

                val builder = Builder()
                    .setSession("Meng Security Data Firewall")
                    .setMtu(1500)
                    .addAddress("10.88.0.2", 32)
                    .addRoute("0.0.0.0", 0)

                var addedCount = 0
                for (pkg in filteredPackages) {
                    try {
                        builder.addAllowedApplication(pkg)
                        addedCount++
                    } catch (_: Exception) {
                        // Skip uninstalled packages
                    }
                }

                if (addedCount == 0) {
                    updateStoppedState()
                    stopSelf()
                    return@launch
                }

                val pfd = builder.establish() ?: run {
                    updateStoppedState()
                    stopSelf()
                    return@launch
                }
                vpnInterface = pfd

                _runtimeState.value = _runtimeState.value.copy(
                    isRunning = true,
                    mode = VpnShieldMode.APP_DATA_FIREWALL,
                    blockedPackagesCount = addedCount,
                )
                settingsStore.setVpnFlags(adBlocker = false, appFirewall = true)

                val input = FileInputStream(pfd.fileDescriptor)
                val buffer = ByteArray(32767)
                var dropped = _runtimeState.value.sessionBlockedPackets

                while (isActive && vpnInterface != null) {
                    val length = try {
                        input.read(buffer)
                    } catch (_: Exception) {
                        break
                    }
                    if (length > 0) {
                        dropped++
                        if (dropped % 5 == 0 || dropped == 1) {
                            _runtimeState.value = _runtimeState.value.copy(
                                sessionBlockedPackets = dropped
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                if (_runtimeState.value.mode == VpnShieldMode.APP_DATA_FIREWALL) {
                    updateStoppedState()
                }
            }
        }
    }

    private suspend fun handleDnsPacket(
        packet: ByteArray,
        customBlocked: Set<String>,
        output: FileOutputStream,
    ) {
        if (packet.size < 28) return
        val version = (packet[0].toInt() shr 4) and 0x0F
        if (version != 4) return
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || packet.size < ihl + 8) return
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return // UDP only

        val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        if (dstPort != 53) return

        val udpLength = ((packet[ihl + 4].toInt() and 0xFF) shl 8) or (packet[ihl + 5].toInt() and 0xFF)
        val dnsOffset = ihl + 8
        val dnsLength = (udpLength - 8).coerceAtMost(packet.size - dnsOffset)
        if (dnsLength < 12) return

        val dnsPayload = packet.copyOfRange(dnsOffset, dnsOffset + dnsLength)
        val domain = parseDnsQuestionDomain(dnsPayload)

        val responseDns: ByteArray? = if (domain != null && AdBlockList.isDomainBlocked(domain, customBlocked)) {
            recordBlockedDomain(domain)
            buildNxDomainResponse(dnsPayload)
        } else {
            forwardDnsUpstream(dnsPayload)
        }

        if (responseDns != null) {
            val responsePacket = wrapUdpIpv4Response(packet, ihl, responseDns)
            try {
                synchronized(output) {
                    output.write(responsePacket)
                }
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun recordBlockedDomain(domain: String) {
        val current = _runtimeState.value
        val updatedEvents = (listOf(BlockedEvent(domain)) + current.recentBlockedEvents).take(25)
        _runtimeState.value = current.copy(
            sessionBlockedAds = current.sessionBlockedAds + 1,
            recentBlockedEvents = updatedEvents,
        )
        try {
            settingsStore.incrementAdsBlocked(1L)
            database.blockedDomainDao().incrementHit(domain.lowercase())
        } catch (_: Exception) {
        }
    }

    private fun parseDnsQuestionDomain(dns: ByteArray): String? {
        if (dns.size < 13) return null
        val labels = mutableListOf<String>()
        var idx = 12
        while (idx < dns.size) {
            val len = dns[idx].toInt() and 0xFF
            if (len == 0) break
            if ((len and 0xC0) != 0) break // compression pointer
            idx++
            if (idx + len > dns.size) return null
            labels += String(dns, idx, len, Charsets.US_ASCII)
            idx += len
        }
        return if (labels.isEmpty()) null else labels.joinToString(".")
    }

    private fun buildNxDomainResponse(query: ByteArray): ByteArray {
        val resp = query.copyOf()
        // Flags: QR=1, Opcode=0, AA=0, TC=0, RD=1, RA=1, Z=0, RCODE=3 (NXDOMAIN)
        resp[2] = (0x81).toByte()
        resp[3] = (0x83).toByte()
        // Zero out ANCOUNT, NSCOUNT, ARCOUNT (bytes 6..11)
        for (i in 6 until 12.coerceAtMost(resp.size)) {
            resp[i] = 0
        }
        return resp
    }

    private fun forwardDnsUpstream(query: ByteArray): ByteArray? {
        return try {
            DatagramSocket().use { socket ->
                protect(socket)
                socket.soTimeout = 2500
                val upstream = InetAddress.getByName("1.1.1.1")
                val outPacket = DatagramPacket(query, query.size, upstream, 53)
                socket.send(outPacket)
                val replyBuf = ByteArray(4096)
                val inPacket = DatagramPacket(replyBuf, replyBuf.size)
                socket.receive(inPacket)
                replyBuf.copyOf(inPacket.length)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun wrapUdpIpv4Response(origPacket: ByteArray, origIhl: Int, dnsResp: ByteArray): ByteArray {
        val ipHeaderLen = 20
        val udpLen = 8 + dnsResp.size
        val totalLen = ipHeaderLen + udpLen
        val out = ByteArray(totalLen)

        // IPv4 Header
        out[0] = 0x45.toByte()
        out[1] = 0x00
        out[2] = ((totalLen shr 8) and 0xFF).toByte()
        out[3] = (totalLen and 0xFF).toByte()
        out[4] = origPacket[4]
        out[5] = origPacket[5]
        out[6] = 0x40 // Don't fragment
        out[7] = 0x00
        out[8] = 64 // TTL
        out[9] = 17 // UDP
        out[10] = 0
        out[11] = 0
        // Swap src (12..15) and dst (16..19) IP addresses
        System.arraycopy(origPacket, 16, out, 12, 4)
        System.arraycopy(origPacket, 12, out, 16, 4)

        val checksum = computeIpv4Checksum(out, ipHeaderLen)
        out[10] = ((checksum shr 8) and 0xFF).toByte()
        out[11] = (checksum and 0xFF).toByte()

        // UDP Header (swap src & dst ports)
        out[20] = origPacket[origIhl + 2]
        out[21] = origPacket[origIhl + 3]
        out[22] = origPacket[origIhl]
        out[23] = origPacket[origIhl + 1]
        out[24] = ((udpLen shr 8) and 0xFF).toByte()
        out[25] = (udpLen and 0xFF).toByte()
        out[26] = 0 // Optional UDP checksum over IPv4
        out[27] = 0

        System.arraycopy(dnsResp, 0, out, 28, dnsResp.size)
        return out
    }

    private fun computeIpv4Checksum(buf: ByteArray, length: Int): Int {
        var sum = 0
        var i = 0
        while (i < length) {
            val word = ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            sum += word
            if ((sum and 0xFFFF0000.toInt()) != 0) {
                sum = (sum and 0xFFFF) + (sum ushr 16)
            }
            i += 2
        }
        return (sum.inv()) and 0xFFFF
    }

    private fun stopTunnel() {
        tunnelJob?.cancel()
        tunnelJob = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
        updateStoppedState()
    }

    private fun updateStoppedState() {
        _runtimeState.value = _runtimeState.value.copy(
            isRunning = false,
            mode = VpnShieldMode.OFF,
            blockedPackagesCount = 0,
        )
    }

    override fun onRevoke() {
        super.onRevoke()
        stopTunnel()
        stopSelf()
    }

    override fun onDestroy() {
        stopTunnel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_AD_BLOCK = "com.example.vpn.START_AD_BLOCK"
        const val ACTION_START_APP_FIREWALL = "com.example.vpn.START_APP_FIREWALL"
        const val ACTION_STOP = "com.example.vpn.STOP"
        const val EXTRA_BLOCKED_PACKAGES = "blocked_packages"

        private val _runtimeState = MutableStateFlow(VpnRuntimeState())
        val runtimeState: StateFlow<VpnRuntimeState> = _runtimeState.asStateFlow()

        fun startAdBlocker(context: Context) {
            val intent = Intent(context, NgaoVpnService::class.java).apply {
                action = ACTION_START_AD_BLOCK
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun startAppFirewall(context: Context, blockedPackages: List<String>) {
            val intent = Intent(context, NgaoVpnService::class.java).apply {
                action = ACTION_START_APP_FIREWALL
                putStringArrayListExtra(EXTRA_BLOCKED_PACKAGES, ArrayList(blockedPackages))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, NgaoVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
