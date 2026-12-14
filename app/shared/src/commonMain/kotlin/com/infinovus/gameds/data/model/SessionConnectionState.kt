package com.infinovus.gameds.data.model

import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.core.protocol.QrPairingPayload

enum class ConsoleRole {
    NONE,
    HOST_MONITOR,
    CONTROLLER,
}

enum class ClientConnectPhase {
    ASSOCIATING_WIFI,
    OPENING_SOCKET,
    HANDSHAKING,
}

enum class ConnectionFailureReason {
    PERMISSION_REQUIRED,
    LOCATION_SERVICES_DISABLED,
    HOTSPOT_INCOMPATIBLE_MODE,
    HOTSPOT_FAILED,
    WIFI_ASSOCIATION_FAILED,
    INVALID_QR_CODE,
    SOCKET_CONNECT_FAILED,
    HANDSHAKE_REJECTED,
    PEER_DISCONNECTED,
    UNSUPPORTED_PLATFORM,
}

sealed interface SessionConnectionState {
    data object Idle : SessionConnectionState

    data object StartingHotspot : SessionConnectionState

    data class AwaitingControllerQrScan(
        val pairingPayload: QrPairingPayload,
        val encodedQrContent: String,
    ) : SessionConnectionState

    data class ConnectingToHost(
        val hostSsid: String,
        val phase: ClientConnectPhase,
    ) : SessionConnectionState

    data class Connected(
        val role: ConsoleRole,
        val hostIp: String,
        val clientIp: String = "",
        val port: Int,
        val peerName: String,
        val activeSpec: ControllerSpec,
        val latencyMillis: Long? = null,
    ) : SessionConnectionState

    data class Failed(
        val role: ConsoleRole,
        val reason: ConnectionFailureReason,
    ) : SessionConnectionState
}
