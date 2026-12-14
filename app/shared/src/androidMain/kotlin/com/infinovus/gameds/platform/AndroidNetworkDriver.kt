package com.infinovus.gameds.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.SoftApConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.core.protocol.HotspotSecurityMode
import com.infinovus.gameds.core.protocol.QrPairingPayload
import com.infinovus.gameds.core.protocol.QrPairingPayloadCodec
import com.infinovus.gameds.core.protocol.RejectReason
import com.infinovus.gameds.core.protocol.WireMessage
import com.infinovus.gameds.core.protocol.WireProtocolCodec
import com.infinovus.gameds.data.model.ClientConnectPhase
import com.infinovus.gameds.data.model.ConnectionFailureReason
import com.infinovus.gameds.data.model.ConsoleRole
import com.infinovus.gameds.data.model.SessionConnectionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.coroutines.resume
import kotlin.random.Random

class AndroidNetworkDriver(
    private val context: Context,
) : PlatformNetworkDriver {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    private val _connectionState = MutableStateFlow<SessionConnectionState>(SessionConnectionState.Idle)
    override val connectionState: StateFlow<SessionConnectionState> = _connectionState.asStateFlow()

    private val _incomingInputs = MutableSharedFlow<ControllerInputEvent>(
        replay = 0,
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val incomingInputs: Flow<ControllerInputEvent> = _incomingInputs.asSharedFlow()

    private var hotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var serverSocket: ServerSocket? = null
    private var activeSocket: Socket? = null
    private var activeWriter: BufferedWriter? = null
    private var sessionJob: Job? = null
    private var activeNetworkCallback: ConnectivityManager.NetworkCallback? = null

    @SuppressLint("MissingPermission")
    override suspend fun startHostSession(activeSpec: ControllerSpec) {
        disconnect()

        if (!hasNearbyWifiPermission(context)) {
            _connectionState.value = SessionConnectionState.Failed(
                role = ConsoleRole.HOST_MONITOR,
                reason = ConnectionFailureReason.PERMISSION_REQUIRED,
            )
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && !isLocationEnabled(context)) {
            _connectionState.value = SessionConnectionState.Failed(
                role = ConsoleRole.HOST_MONITOR,
                reason = ConnectionFailureReason.LOCATION_SERVICES_DISABLED,
            )
            return
        }

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifiManager == null) {
            _connectionState.value = SessionConnectionState.Failed(
                role = ConsoleRole.HOST_MONITOR,
                reason = ConnectionFailureReason.HOTSPOT_FAILED,
            )
            return
        }

        _connectionState.value = SessionConnectionState.StartingHotspot

        val openedServer = withContext(Dispatchers.IO) {
            runCatching {
                ServerSocket(0).apply { reuseAddress = true }
            }.getOrNull()
        }
        if (openedServer == null) {
            _connectionState.value = SessionConnectionState.Failed(
                role = ConsoleRole.HOST_MONITOR,
                reason = ConnectionFailureReason.HOTSPOT_FAILED,
            )
            return
        }
        serverSocket = openedServer
        val listeningPort = openedServer.localPort
        val sessionToken = generateSessionToken()

        try {
            wifiManager.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                        hotspotReservation = reservation
                        val softApConfig = reservation.softApConfiguration
                        val ssid = extractSsid(softApConfig)
                        val passphrase = softApConfig.passphrase.orEmpty()
                        val securityMode = mapSecurityType(softApConfig.securityType)

                        sessionJob = scope.launch {
                            val hostIps = pollForHotspotIps()
                            val payload = QrPairingPayload(
                                ssid = ssid,
                                passphrase = passphrase,
                                securityMode = securityMode,
                                hostIps = hostIps,
                                port = listeningPort,
                                sessionToken = sessionToken,
                                hostDeviceName = Build.MODEL ?: "Android Host",
                            )
                            val encodedQr = QrPairingPayloadCodec.encode(payload)
                            _connectionState.value = SessionConnectionState.AwaitingControllerQrScan(
                                pairingPayload = payload,
                                encodedQrContent = encodedQr,
                            )
                            runHostAcceptLoop(openedServer, payload, encodedQr, activeSpec)
                        }
                    }

                    override fun onStopped() {
                        scope.launch {
                            disconnect()
                        }
                    }

                    override fun onFailed(reason: Int) {
                        val mappedReason = if (reason == ERROR_INCOMPATIBLE_MODE) {
                            ConnectionFailureReason.HOTSPOT_INCOMPATIBLE_MODE
                        } else {
                            ConnectionFailureReason.HOTSPOT_FAILED
                        }
                        closeResourcesInternal()
                        _connectionState.value = SessionConnectionState.Failed(
                            role = ConsoleRole.HOST_MONITOR,
                            reason = mappedReason,
                        )
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        } catch (_: SecurityException) {
            closeResourcesInternal()
            _connectionState.value = SessionConnectionState.Failed(
                role = ConsoleRole.HOST_MONITOR,
                reason = ConnectionFailureReason.PERMISSION_REQUIRED,
            )
        } catch (_: IllegalStateException) {
            closeResourcesInternal()
            _connectionState.value = SessionConnectionState.Failed(
                role = ConsoleRole.HOST_MONITOR,
                reason = ConnectionFailureReason.HOTSPOT_INCOMPATIBLE_MODE,
            )
        }
    }

    private suspend fun pollForHotspotIps(): List<String> {
        repeat(10) {
            val candidates = AndroidTelemetryDriver.discoverLocalIpv4Candidates(context)
            if (candidates.isNotEmpty()) {
                return candidates
            }
            delay(180L)
        }
        return emptyList()
    }

    private suspend fun runHostAcceptLoop(
        server: ServerSocket,
        payload: QrPairingPayload,
        encodedQr: String,
        activeSpec: ControllerSpec,
    ) = withContext(Dispatchers.IO) {
        while (currentCoroutineContext().isActive && !server.isClosed) {
            val client = runCatching { server.accept() }.getOrNull() ?: break
            try {
                client.tcpNoDelay = true
                client.keepAlive = true
                client.soTimeout = 8_000

                val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8))

                val firstLine = reader.readLine()
                val hello = firstLine?.let(WireProtocolCodec::decode) as? WireMessage.Hello
                if (hello == null || hello.sessionToken != payload.sessionToken) {
                    writeLineLocked(writer, WireProtocolCodec.encode(WireMessage.Reject(RejectReason.INVALID_TOKEN)))
                    runCatching { client.close() }
                    continue
                }

                client.soTimeout = 0
                activeSocket = client
                activeWriter = writer

                val resolvedHostIp = client.localAddress
                    ?.takeIf { !it.isAnyLocalAddress && !it.isLoopbackAddress }
                    ?.hostAddress
                    .orEmpty()
                    .ifBlank { payload.primaryIp }

                val resolvedClientIp = client.inetAddress
                    ?.takeIf { !it.isAnyLocalAddress && !it.isLoopbackAddress }
                    ?.hostAddress
                    .orEmpty()

                writeLineLocked(
                    writer,
                    WireProtocolCodec.encode(
                        WireMessage.Welcome(
                            hostIp = resolvedHostIp,
                            activeCartridgeId = activeSpec.cartridgeId,
                            spec = activeSpec,
                        )
                    ),
                )

                _connectionState.value = SessionConnectionState.Connected(
                    role = ConsoleRole.HOST_MONITOR,
                    hostIp = resolvedHostIp,
                    clientIp = resolvedClientIp,
                    port = payload.port,
                    peerName = hello.controllerName,
                    activeSpec = activeSpec,
                )

                val pingJob = scope.launch {
                    while (isActive && !client.isClosed) {
                        delay(2_000L)
                        val sent = sendWireMessage(WireMessage.Ping(System.currentTimeMillis()))
                        if (!sent) break
                    }
                }

                try {
                    while (currentCoroutineContext().isActive && !client.isClosed) {
                        val line = reader.readLine() ?: break
                        when (val msg = WireProtocolCodec.decode(line)) {
                            is WireMessage.InputCommand -> {
                                _incomingInputs.tryEmit(msg.event)
                            }
                            is WireMessage.Ping -> {
                                sendWireMessage(WireMessage.Pong(msg.sentAtMillis))
                            }
                            is WireMessage.Pong -> {
                                val rtt = (System.currentTimeMillis() - msg.originalSentAtMillis).coerceAtLeast(0L)
                                _connectionState.update { current ->
                                    if (current is SessionConnectionState.Connected) {
                                        current.copy(latencyMillis = rtt)
                                    } else {
                                        current
                                    }
                                }
                            }
                            WireMessage.Disconnect -> break
                            else -> Unit
                        }
                    }
                } finally {
                    pingJob.cancel()
                    activeWriter = null
                    activeSocket = null
                    runCatching { client.close() }
                }

                if (currentCoroutineContext().isActive && !server.isClosed) {
                    _connectionState.value = SessionConnectionState.AwaitingControllerQrScan(
                        pairingPayload = payload,
                        encodedQrContent = encodedQr,
                    )
                }
            } catch (ce: CancellationException) {
                runCatching { client.close() }
                throw ce
            } catch (_: Exception) {
                runCatching { client.close() }
                if (currentCoroutineContext().isActive && !server.isClosed) {
                    _connectionState.value = SessionConnectionState.AwaitingControllerQrScan(
                        pairingPayload = payload,
                        encodedQrContent = encodedQr,
                    )
                }
            }
        }
    }

    override suspend fun connectAsController(rawQrContent: String) {
        disconnect()

        val payload = QrPairingPayloadCodec.decode(rawQrContent).getOrElse {
            _connectionState.value = SessionConnectionState.Failed(
                role = ConsoleRole.CONTROLLER,
                reason = ConnectionFailureReason.INVALID_QR_CODE,
            )
            return
        }

        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (connectivityManager == null) {
            _connectionState.value = SessionConnectionState.Failed(
                role = ConsoleRole.CONTROLLER,
                reason = ConnectionFailureReason.WIFI_ASSOCIATION_FAILED,
            )
            return
        }

        sessionJob = scope.launch {
            try {
                val targetLabel = payload.ssid.ifBlank { payload.primaryIp }
                _connectionState.value = SessionConnectionState.ConnectingToHost(
                    hostSsid = targetLabel,
                    phase = ClientConnectPhase.ASSOCIATING_WIFI,
                )

                val boundNetwork: Network? = if (payload.securityMode != HotspotSecurityMode.LOCAL_LAN) {
                    associateToHotspotWifi(connectivityManager, payload)
                } else {
                    null
                }

                if (payload.securityMode != HotspotSecurityMode.LOCAL_LAN && boundNetwork == null) {
                    closeResourcesInternal()
                    _connectionState.value = SessionConnectionState.Failed(
                        role = ConsoleRole.CONTROLLER,
                        reason = ConnectionFailureReason.WIFI_ASSOCIATION_FAILED,
                    )
                    return@launch
                }

                _connectionState.value = SessionConnectionState.ConnectingToHost(
                    hostSsid = targetLabel,
                    phase = ClientConnectPhase.OPENING_SOCKET,
                )

                val discoveredHostIps = boundNetwork?.let {
                    discoverHostIpsFromBoundNetwork(connectivityManager, it)
                }.orEmpty()
                val candidateIps = (discoveredHostIps + payload.hostIps)
                    .filter { it.isNotBlank() }
                    .distinct()

                val socket = openClientSocketWithRetry(boundNetwork, candidateIps, payload.port)
                if (socket == null) {
                    closeResourcesInternal()
                    _connectionState.value = SessionConnectionState.Failed(
                        role = ConsoleRole.CONTROLLER,
                        reason = ConnectionFailureReason.SOCKET_CONNECT_FAILED,
                    )
                    return@launch
                }

                _connectionState.value = SessionConnectionState.ConnectingToHost(
                    hostSsid = targetLabel,
                    phase = ClientConnectPhase.HANDSHAKING,
                )

                socket.tcpNoDelay = true
                socket.keepAlive = true
                socket.soTimeout = 8_000

                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

                writeLineLocked(
                    writer,
                    WireProtocolCodec.encode(
                        WireMessage.Hello(
                            sessionToken = payload.sessionToken,
                            controllerName = Build.MODEL ?: "Android Controller",
                        )
                    ),
                )

                val responseLine = reader.readLine()
                when (val reply = responseLine?.let(WireProtocolCodec::decode)) {
                    is WireMessage.Welcome -> {
                        socket.soTimeout = 0
                        activeSocket = socket
                        activeWriter = writer

                        val resolvedHostIp = reply.hostIp.ifBlank {
                            socket.inetAddress
                                ?.takeIf { !it.isAnyLocalAddress }
                                ?.hostAddress
                                ?: payload.primaryIp
                        }
                        val resolvedClientIp = socket.localAddress
                            ?.takeIf { !it.isAnyLocalAddress && !it.isLoopbackAddress }
                            ?.hostAddress
                            .orEmpty()

                        _connectionState.value = SessionConnectionState.Connected(
                            role = ConsoleRole.CONTROLLER,
                            hostIp = resolvedHostIp,
                            clientIp = resolvedClientIp,
                            port = payload.port,
                            peerName = payload.hostDeviceName,
                            activeSpec = reply.spec,
                        )

                        runControllerReadLoop(socket, reader)
                    }

                    is WireMessage.Reject -> {
                        runCatching { socket.close() }
                        closeResourcesInternal()
                        _connectionState.value = SessionConnectionState.Failed(
                            role = ConsoleRole.CONTROLLER,
                            reason = ConnectionFailureReason.HANDSHAKE_REJECTED,
                        )
                    }

                    else -> {
                        runCatching { socket.close() }
                        closeResourcesInternal()
                        _connectionState.value = SessionConnectionState.Failed(
                            role = ConsoleRole.CONTROLLER,
                            reason = ConnectionFailureReason.SOCKET_CONNECT_FAILED,
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                closeResourcesInternal()
                _connectionState.value = SessionConnectionState.Failed(
                    role = ConsoleRole.CONTROLLER,
                    reason = ConnectionFailureReason.SOCKET_CONNECT_FAILED,
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun associateToHotspotWifi(
        connectivityManager: ConnectivityManager,
        payload: QrPairingPayload,
    ): Network? = suspendCancellableCoroutine { continuation ->
        val specifierBuilder = WifiNetworkSpecifier.Builder()
            .setSsid(payload.ssid)

        when (payload.securityMode) {
            HotspotSecurityMode.WPA2_PSK -> {
                if (payload.passphrase.isNotEmpty()) {
                    specifierBuilder.setWpa2Passphrase(payload.passphrase)
                }
            }
            HotspotSecurityMode.WPA3_SAE -> {
                if (payload.passphrase.isNotEmpty()) {
                    specifierBuilder.setWpa3Passphrase(payload.passphrase)
                }
            }
            HotspotSecurityMode.OPEN, HotspotSecurityMode.LOCAL_LAN -> Unit
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(specifierBuilder.build())
            .build()

        var resumed = false
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (!resumed && continuation.isActive) {
                    resumed = true
                    continuation.resume(network)
                }
            }

            override fun onUnavailable() {
                if (!resumed && continuation.isActive) {
                    resumed = true
                    continuation.resume(null)
                }
            }

            override fun onLost(network: Network) {
                scope.launch {
                    val current = _connectionState.value
                    if (current is SessionConnectionState.Connected && current.role == ConsoleRole.CONTROLLER) {
                        closeResourcesInternal()
                        _connectionState.value = SessionConnectionState.Failed(
                            role = ConsoleRole.CONTROLLER,
                            reason = ConnectionFailureReason.PEER_DISCONNECTED,
                        )
                    }
                }
            }
        }

        activeNetworkCallback = callback
        try {
            connectivityManager.requestNetwork(request, callback, 25_000)
        } catch (_: Exception) {
            if (!resumed && continuation.isActive) {
                resumed = true
                continuation.resume(null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun discoverHostIpsFromBoundNetwork(
        connectivityManager: ConnectivityManager,
        network: Network,
    ): List<String> {
        repeat(10) {
            val linkProps = connectivityManager.getLinkProperties(network)
            if (linkProps != null) {
                val results = mutableListOf<String>()

                // 1. Direct DHCP server IPv4 (on LocalOnlyHotspot, the Host device IS the DHCP server)
                val dhcpServer = linkProps.dhcpServerAddress
                if (dhcpServer != null && !dhcpServer.isAnyLocalAddress && !dhcpServer.isLoopbackAddress) {
                    dhcpServer.hostAddress?.takeIf { it.isNotBlank() }?.let(results::add)
                }

                // 2. Active route gateways on the bound hotspot network
                for (route in linkProps.routes) {
                    val gw = route.gateway
                    if (gw is Inet4Address && !gw.isAnyLocalAddress && !gw.isLoopbackAddress) {
                        gw.hostAddress?.takeIf { it.isNotBlank() }?.let(results::add)
                    }
                }

                // 3. Derived first usable host address in the assigned CIDR prefix (computed from subnet mask)
                for (linkAddr in linkProps.linkAddresses) {
                    val addr = linkAddr.address
                    val prefixLen = linkAddr.prefixLength
                    if (addr is Inet4Address && !addr.isLoopbackAddress && prefixLen in 8..30) {
                        deriveSubnetFirstAddress(addr, prefixLen)?.let(results::add)
                    }
                }

                val distinct = results.distinct()
                if (distinct.isNotEmpty()) return distinct
            }
            delay(180L)
        }
        return emptyList()
    }

    private fun deriveSubnetFirstAddress(clientAddress: Inet4Address, prefixLength: Int): String? {
        return runCatching {
            val raw = clientAddress.address
            val ipInt = ((raw[0].toInt() and 0xFF) shl 24) or
                ((raw[1].toInt() and 0xFF) shl 16) or
                ((raw[2].toInt() and 0xFF) shl 8) or
                (raw[3].toInt() and 0xFF)
            val mask = -1 shl (32 - prefixLength)
            val candidateInt = (ipInt and mask) or 1
            if (candidateInt == ipInt) return null
            val candidateBytes = byteArrayOf(
                ((candidateInt ushr 24) and 0xFF).toByte(),
                ((candidateInt ushr 16) and 0xFF).toByte(),
                ((candidateInt ushr 8) and 0xFF).toByte(),
                (candidateInt and 0xFF).toByte(),
            )
            InetAddress.getByAddress(candidateBytes).hostAddress
        }.getOrNull()
    }

    private suspend fun openClientSocketWithRetry(
        boundNetwork: Network?,
        candidateIps: List<String>,
        port: Int,
    ): Socket? = withContext(Dispatchers.IO) {
        repeat(4) { attempt ->
            for (ip in candidateIps) {
                val connected = runCatching {
                    val sock = boundNetwork?.socketFactory?.createSocket() ?: Socket()
                    sock.tcpNoDelay = true
                    sock.connect(InetSocketAddress(ip, port), 3_000)
                    sock
                }.getOrNull()
                if (connected != null) return@withContext connected
            }
            if (attempt < 3) {
                delay(400L)
            }
        }
        null
    }

    private suspend fun runControllerReadLoop(socket: Socket, reader: BufferedReader) = withContext(Dispatchers.IO) {
        try {
            while (currentCoroutineContext().isActive && !socket.isClosed) {
                val line = reader.readLine() ?: break
                when (val msg = WireProtocolCodec.decode(line)) {
                    is WireMessage.Ping -> {
                        sendWireMessage(WireMessage.Pong(msg.sentAtMillis))
                    }
                    is WireMessage.Pong -> {
                        val rtt = (System.currentTimeMillis() - msg.originalSentAtMillis).coerceAtLeast(0L)
                        _connectionState.update { current ->
                            if (current is SessionConnectionState.Connected) {
                                current.copy(latencyMillis = rtt)
                            } else {
                                current
                            }
                        }
                    }
                    WireMessage.Disconnect -> break
                    else -> Unit
                }
            }
        } catch (_: Exception) {
            // Fall through to disconnect state
        } finally {
            if (currentCoroutineContext().isActive && _connectionState.value is SessionConnectionState.Connected) {
                closeResourcesInternal()
                _connectionState.value = SessionConnectionState.Failed(
                    role = ConsoleRole.CONTROLLER,
                    reason = ConnectionFailureReason.PEER_DISCONNECTED,
                )
            }
        }
    }

    override suspend fun sendControllerInput(event: ControllerInputEvent): Boolean {
        if (_connectionState.value !is SessionConnectionState.Connected) return false
        return sendWireMessage(WireMessage.InputCommand(event))
    }

    private suspend fun sendWireMessage(message: WireMessage): Boolean = withContext(Dispatchers.IO) {
        val writer = activeWriter ?: return@withContext false
        val encoded = WireProtocolCodec.encode(message)
        runCatching {
            writeLineLocked(writer, encoded)
            true
        }.getOrDefault(false)
    }

    private suspend fun writeLineLocked(writer: BufferedWriter, line: String) {
        writeMutex.withLock {
            writer.write(line)
            writer.newLine()
            writer.flush()
        }
    }

    override suspend fun disconnect() {
        withContext(Dispatchers.IO) {
            runCatching {
                activeWriter?.let { writer ->
                    writeLineLocked(writer, WireProtocolCodec.encode(WireMessage.Disconnect))
                }
            }
            closeResourcesInternal()
            _connectionState.value = SessionConnectionState.Idle
        }
    }

    private fun closeResourcesInternal() {
        sessionJob?.cancel()
        sessionJob = null

        activeWriter = null
        runCatching { activeSocket?.close() }
        activeSocket = null

        runCatching { serverSocket?.close() }
        serverSocket = null

        runCatching { hotspotReservation?.close() }
        hotspotReservation = null

        activeNetworkCallback?.let { cb ->
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            runCatching { cm?.unregisterNetworkCallback(cb) }
        }
        activeNetworkCallback = null
    }

    private fun extractSsid(config: SoftApConfiguration): String {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            config.wifiSsid?.toString()
        } else {
            @Suppress("DEPRECATION")
            config.ssid
        }
        return raw.orEmpty().trim().removeSurrounding("\"")
    }

    private fun mapSecurityType(securityType: Int): HotspotSecurityMode = when (securityType) {
        SoftApConfiguration.SECURITY_TYPE_OPEN -> HotspotSecurityMode.OPEN
        SoftApConfiguration.SECURITY_TYPE_WPA3_SAE,
        SoftApConfiguration.SECURITY_TYPE_WPA3_SAE_TRANSITION -> HotspotSecurityMode.WPA3_SAE
        else -> HotspotSecurityMode.WPA2_PSK
    }

    private fun generateSessionToken(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(10) {
            repeat(10) {
                append(alphabet[Random.nextInt(alphabet.length)])
            }
        }
    }

    companion object {
        fun requiredPermissionsForRole(role: ConsoleRole): List<String> {
            val wifiPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.NEARBY_WIFI_DEVICES
            } else {
                Manifest.permission.ACCESS_FINE_LOCATION
            }
            return when (role) {
                ConsoleRole.HOST_MONITOR -> listOf(wifiPermission)
                ConsoleRole.CONTROLLER -> listOf(wifiPermission, Manifest.permission.CAMERA)
                ConsoleRole.NONE -> emptyList()
            }
        }

        fun hasNearbyWifiPermission(context: Context): Boolean {
            val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.NEARBY_WIFI_DEVICES
            } else {
                Manifest.permission.ACCESS_FINE_LOCATION
            }
            return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }

        private fun isLocationEnabled(context: Context): Boolean {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            return lm?.isLocationEnabled ?: true
        }
    }
}
