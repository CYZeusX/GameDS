package com.infinovus.gameds.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import com.infinovus.gameds.data.repository.DeviceTelemetry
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

actual fun createPlatformNetworkDriver(): PlatformNetworkDriver = JvmLanNetworkDriver()

actual fun createPlatformTelemetryDriver(): PlatformTelemetryDriver = JvmTelemetryDriver()

actual val isCameraQrScannerSupported: Boolean = false

@Composable
actual fun rememberRolePermissionLauncher(
    role: ConsoleRole,
    onResult: (granted: Boolean) -> Unit,
): () -> Unit = { onResult(true) }

@Composable
actual fun PlatformQrCameraScanner(
    modifier: Modifier,
    onQrCodeDetected: (String) -> Unit,
) {
    // Desktop relies on manual QR URI entry shown by the scanner screen when isCameraQrScannerSupported is false.
}

@Composable
actual fun PlatformKeepScreenOn(enabled: Boolean) {
    // No-op on desktop JVM
}

@Composable
actual fun PlatformOrientationController(preference: ScreenOrientationPreference) = Unit

@Composable
actual fun PlatformSystemBarAppearance(isLightBackground: Boolean) = Unit

class JvmTelemetryDriver : PlatformTelemetryDriver {
    private val formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    override val telemetry: Flow<DeviceTelemetry> = flow {
        while (currentCoroutineContext().isActive) {
            emit(
                DeviceTelemetry(
                    formattedTime24h = LocalTime.now().format(formatter),
                    batteryPercent = 100,
                    localIpAddress = JvmLanNetworkDriver.discoverLocalIpv4s().firstOrNull()
                        ?: InetAddress.getLoopbackAddress().hostAddress.orEmpty(),
                )
            )
            delay(2_000L)
        }
    }.flowOn(Dispatchers.IO)

    override fun triggerHapticTap() {
        runCatching { Toolkit.getDefaultToolkit().beep() }
    }
}

class JvmLanNetworkDriver : PlatformNetworkDriver {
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

    private var serverSocket: ServerSocket? = null
    private var activeSocket: Socket? = null
    private var activeWriter: BufferedWriter? = null
    private var sessionJob: Job? = null

    override suspend fun startHostSession(activeSpec: ControllerSpec) {
        disconnect()
        _connectionState.value = SessionConnectionState.StartingHotspot

        val opened = withContext(Dispatchers.IO) {
            runCatching { ServerSocket(0).apply { reuseAddress = true } }.getOrNull()
        }
        if (opened == null) {
            _connectionState.value = SessionConnectionState.Failed(
                role = ConsoleRole.HOST_MONITOR,
                reason = ConnectionFailureReason.HOTSPOT_FAILED,
            )
            return
        }
        serverSocket = opened
        val loopbackIp = InetAddress.getLoopbackAddress().hostAddress.orEmpty()
        val hostIps = (discoverLocalIpv4s() + loopbackIp).filter { it.isNotBlank() }.distinct()
        val hostName = runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("Desktop Host")
        val token = buildString(10) {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            repeat(10) { append(chars[Random.nextInt(chars.length)]) }
        }
        val payload = QrPairingPayload(
            ssid = "",
            passphrase = "",
            securityMode = HotspotSecurityMode.LOCAL_LAN,
            hostIps = hostIps,
            port = opened.localPort,
            sessionToken = token,
            hostDeviceName = hostName,
        )
        val encodedQr = QrPairingPayloadCodec.encode(payload)
        _connectionState.value = SessionConnectionState.AwaitingControllerQrScan(payload, encodedQr)

        sessionJob = scope.launch {
            while (isActive && !opened.isClosed) {
                val client = runCatching { opened.accept() }.getOrNull() ?: break
                try {
                    client.tcpNoDelay = true
                    val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
                    val writer = BufferedWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8))
                    val hello = reader.readLine()?.let(WireProtocolCodec::decode) as? WireMessage.Hello
                    if (hello == null || hello.sessionToken != payload.sessionToken) {
                        writeLine(writer, WireProtocolCodec.encode(WireMessage.Reject(RejectReason.INVALID_TOKEN)))
                        client.close()
                        continue
                    }
                    activeSocket = client
                    activeWriter = writer
                    val resolvedHostIp = client.localAddress
                        ?.takeIf { !it.isAnyLocalAddress }
                        ?.hostAddress
                        ?: payload.primaryIp
                    val resolvedClientIp = client.inetAddress
                        ?.takeIf { !it.isAnyLocalAddress }
                        ?.hostAddress
                        .orEmpty()
                    writeLine(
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
                            if (!sendWire(WireMessage.Ping(System.currentTimeMillis()))) break
                        }
                    }
                    try {
                        while (isActive && !client.isClosed) {
                            val line = reader.readLine() ?: break
                            when (val msg = WireProtocolCodec.decode(line)) {
                                is WireMessage.InputCommand -> _incomingInputs.tryEmit(msg.event)
                                is WireMessage.Ping -> sendWire(WireMessage.Pong(msg.sentAtMillis))
                                is WireMessage.Pong -> {
                                    val rtt = (System.currentTimeMillis() - msg.originalSentAtMillis).coerceAtLeast(0L)
                                    _connectionState.update { cur ->
                                        if (cur is SessionConnectionState.Connected) cur.copy(latencyMillis = rtt) else cur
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
                    if (isActive && !opened.isClosed) {
                        _connectionState.value = SessionConnectionState.AwaitingControllerQrScan(payload, encodedQr)
                    }
                } catch (ce: CancellationException) {
                    runCatching { client.close() }
                    throw ce
                } catch (_: Exception) {
                    runCatching { client.close() }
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
        sessionJob = scope.launch {
            _connectionState.value = SessionConnectionState.ConnectingToHost(
                hostSsid = payload.primaryIp,
                phase = ClientConnectPhase.OPENING_SOCKET,
            )
            var connected: Socket? = null
            for (ip in payload.hostIps) {
                connected = runCatching {
                    Socket().apply {
                        tcpNoDelay = true
                        connect(InetSocketAddress(ip, payload.port), 3_000)
                    }
                }.getOrNull()
                if (connected != null) break
            }
            if (connected == null) {
                _connectionState.value = SessionConnectionState.Failed(
                    role = ConsoleRole.CONTROLLER,
                    reason = ConnectionFailureReason.SOCKET_CONNECT_FAILED,
                )
                return@launch
            }
            _connectionState.value = SessionConnectionState.ConnectingToHost(
                hostSsid = payload.primaryIp,
                phase = ClientConnectPhase.HANDSHAKING,
            )
            val reader = BufferedReader(InputStreamReader(connected.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(connected.getOutputStream(), Charsets.UTF_8))
            writeLine(
                writer,
                WireProtocolCodec.encode(
                    WireMessage.Hello(
                        sessionToken = payload.sessionToken,
                        controllerName = "Desktop Controller",
                    )
                ),
            )
            when (val reply = runCatching { reader.readLine() }.getOrNull()?.let(WireProtocolCodec::decode)) {
                is WireMessage.Welcome -> {
                    activeSocket = connected
                    activeWriter = writer
                    _connectionState.value = SessionConnectionState.Connected(
                        role = ConsoleRole.CONTROLLER,
                        hostIp = reply.hostIp.ifBlank {
                            connected.inetAddress?.hostAddress ?: payload.primaryIp
                        },
                        clientIp = connected.localAddress?.hostAddress.orEmpty(),
                        port = payload.port,
                        peerName = payload.hostDeviceName,
                        activeSpec = reply.spec,
                    )
                    try {
                        while (isActive && !connected.isClosed) {
                            val line = reader.readLine() ?: break
                            when (val msg = WireProtocolCodec.decode(line)) {
                                is WireMessage.Ping -> sendWire(WireMessage.Pong(msg.sentAtMillis))
                                WireMessage.Disconnect -> break
                                else -> Unit
                            }
                        }
                    } finally {
                        if (isActive && _connectionState.value is SessionConnectionState.Connected) {
                            closeInternal()
                            _connectionState.value = SessionConnectionState.Failed(
                                role = ConsoleRole.CONTROLLER,
                                reason = ConnectionFailureReason.PEER_DISCONNECTED,
                            )
                        }
                    }
                }
                is WireMessage.Reject -> {
                    runCatching { connected.close() }
                    _connectionState.value = SessionConnectionState.Failed(
                        role = ConsoleRole.CONTROLLER,
                        reason = ConnectionFailureReason.HANDSHAKE_REJECTED,
                    )
                }
                else -> {
                    runCatching { connected.close() }
                    _connectionState.value = SessionConnectionState.Failed(
                        role = ConsoleRole.CONTROLLER,
                        reason = ConnectionFailureReason.SOCKET_CONNECT_FAILED,
                    )
                }
            }
        }
    }

    override suspend fun sendControllerInput(event: ControllerInputEvent): Boolean {
        if (_connectionState.value !is SessionConnectionState.Connected) return false
        return sendWire(WireMessage.InputCommand(event))
    }

    private suspend fun sendWire(message: WireMessage): Boolean = withContext(Dispatchers.IO) {
        val writer = activeWriter ?: return@withContext false
        runCatching {
            writeLine(writer, WireProtocolCodec.encode(message))
            true
        }.getOrDefault(false)
    }

    private suspend fun writeLine(writer: BufferedWriter, line: String) {
        writeMutex.withLock {
            writer.write(line)
            writer.newLine()
            writer.flush()
        }
    }

    override suspend fun disconnect() {
        withContext(Dispatchers.IO) {
            runCatching {
                activeWriter?.let { writeLine(it, WireProtocolCodec.encode(WireMessage.Disconnect)) }
            }
            closeInternal()
            _connectionState.value = SessionConnectionState.Idle
        }
    }

    private fun closeInternal() {
        sessionJob?.cancel()
        sessionJob = null
        activeWriter = null
        runCatching { activeSocket?.close() }
        activeSocket = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    companion object {
        fun discoverLocalIpv4s(): List<String> {
            val result = mutableListOf<String>()
            runCatching {
                val nifs = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
                for (nif in nifs) {
                    if (!nif.isUp || nif.isLoopback) continue
                    for (addr in nif.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            addr.hostAddress?.takeIf { it.isNotBlank() }?.let(result::add)
                        }
                    }
                }
            }
            return result.distinct()
        }
    }
}
