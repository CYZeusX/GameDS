package com.infinovus.gameds.ui.screens

import androidx.compose.runtime.Composable
import com.infinovus.gameds.data.model.ConnectionFailureReason
import gameds.app.shared.generated.resources.Res
import gameds.app.shared.generated.resources.error_handshake_rejected
import gameds.app.shared.generated.resources.error_hotspot_failed
import gameds.app.shared.generated.resources.error_hotspot_incompatible
import gameds.app.shared.generated.resources.error_invalid_qr
import gameds.app.shared.generated.resources.error_location_disabled
import gameds.app.shared.generated.resources.error_peer_disconnected
import gameds.app.shared.generated.resources.error_permission_required
import gameds.app.shared.generated.resources.error_socket_failed
import gameds.app.shared.generated.resources.error_unsupported_platform
import gameds.app.shared.generated.resources.error_wifi_association
import org.jetbrains.compose.resources.stringResource

@Composable
fun ConnectionFailureReason.toLocalizedMessage(): String = when (this) {
    ConnectionFailureReason.PERMISSION_REQUIRED -> stringResource(Res.string.error_permission_required)
    ConnectionFailureReason.LOCATION_SERVICES_DISABLED -> stringResource(Res.string.error_location_disabled)
    ConnectionFailureReason.HOTSPOT_INCOMPATIBLE_MODE -> stringResource(Res.string.error_hotspot_incompatible)
    ConnectionFailureReason.HOTSPOT_FAILED -> stringResource(Res.string.error_hotspot_failed)
    ConnectionFailureReason.WIFI_ASSOCIATION_FAILED -> stringResource(Res.string.error_wifi_association)
    ConnectionFailureReason.INVALID_QR_CODE -> stringResource(Res.string.error_invalid_qr)
    ConnectionFailureReason.SOCKET_CONNECT_FAILED -> stringResource(Res.string.error_socket_failed)
    ConnectionFailureReason.HANDSHAKE_REJECTED -> stringResource(Res.string.error_handshake_rejected)
    ConnectionFailureReason.PEER_DISCONNECTED -> stringResource(Res.string.error_peer_disconnected)
    ConnectionFailureReason.UNSUPPORTED_PLATFORM -> stringResource(Res.string.error_unsupported_platform)
}
