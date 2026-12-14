package com.infinovus.gameds.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinovus.gameds.data.model.ConnectionFailureReason
import com.infinovus.gameds.data.model.SessionConnectionState
import com.infinovus.gameds.ui.components.QrCodeCanvas
import com.infinovus.gameds.ui.theme.GameDsPalette
import gameds.app.shared.generated.resources.Res
import gameds.app.shared.generated.resources.common_cancel
import gameds.app.shared.generated.resources.common_retry
import gameds.app.shared.generated.resources.error_title
import gameds.app.shared.generated.resources.host_copied_pairing_uri
import gameds.app.shared.generated.resources.host_copy_pairing_uri
import gameds.app.shared.generated.resources.host_network_ip_auto
import gameds.app.shared.generated.resources.host_network_ip_label
import gameds.app.shared.generated.resources.host_network_lan_mode
import gameds.app.shared.generated.resources.host_network_port_label
import gameds.app.shared.generated.resources.host_network_ssid_label
import gameds.app.shared.generated.resources.host_qr_content_desc
import gameds.app.shared.generated.resources.host_qr_subtitle
import gameds.app.shared.generated.resources.host_qr_title
import gameds.app.shared.generated.resources.host_starting_hotspot
import gameds.app.shared.generated.resources.host_waiting_badge
import org.jetbrains.compose.resources.stringResource

/**
 * Pause-gated Host Hotspot QR Pairing Overlay.
 * Note: No RGB strip here — the RGB strip appears exclusively on VirtualControllerScreen.
 */
@Composable
fun HostQrPairingScreen(
    connectionState: SessionConnectionState,
    onRequestPermissionsAgain: () -> Unit,
    onRetryHotspot: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var copiedLink by remember { mutableStateOf(false) }
    val consumeTouches = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(GameDsPalette.OverlayScrim)
            .clickable(
                interactionSource = consumeTouches,
                indication = null,
                onClick = {},
            ),
    ) {
        val isWide = maxWidth >= 560.dp

        when (connectionState) {
            is SessionConnectionState.AwaitingControllerQrScan -> {
                val payload = connectionState.pairingPayload
                val qrDesc = stringResource(Res.string.host_qr_content_desc)
                val ssidDisplay = payload.ssid.ifBlank { stringResource(Res.string.host_network_lan_mode) }
                val hostIpDisplay = payload.primaryIp.ifBlank { stringResource(Res.string.host_network_ip_auto) }

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(horizontal = 28.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.weight(0.9f).fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            QrCodeCanvas(
                                content = connectionState.encodedQrContent,
                                accessibilityDescription = qrDesc,
                                modifier = Modifier.size(224.dp),
                            )
                        }

                        HostPairingDetailsCard(
                            ssidDisplay = ssidDisplay,
                            hostIp = hostIpDisplay,
                            port = payload.port,
                            copiedLink = copiedLink,
                            onCopyLink = {
                                clipboardManager.setText(AnnotatedString(connectionState.encodedQrContent))
                                copiedLink = true
                            },
                            onCancel = onCancel,
                            modifier = Modifier.weight(1.1f),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    ) {
                        QrCodeCanvas(
                            content = connectionState.encodedQrContent,
                            accessibilityDescription = qrDesc,
                            modifier = Modifier.size(196.dp),
                        )
                        HostPairingDetailsCard(
                            ssidDisplay = ssidDisplay,
                            hostIp = hostIpDisplay,
                            port = payload.port,
                            copiedLink = copiedLink,
                            onCopyLink = {
                                clipboardManager.setText(AnnotatedString(connectionState.encodedQrContent))
                                copiedLink = true
                            },
                            onCancel = onCancel,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            is SessionConnectionState.Failed -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(28.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(GameDsPalette.CardSurface)
                        .border(1.5.dp, GameDsPalette.CardBorder, RoundedCornerShape(26.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.error_title),
                        color = GameDsPalette.WarningRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                    Text(
                        text = connectionState.reason.toLocalizedMessage(),
                        color = GameDsPalette.TextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = stringResource(Res.string.common_cancel),
                                color = GameDsPalette.TextSecondary,
                            )
                        }
                        Button(
                            onClick = if (connectionState.reason == ConnectionFailureReason.PERMISSION_REQUIRED) {
                                onRequestPermissionsAgain
                            } else {
                                onRetryHotspot
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GameDsPalette.AccentCyan,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text(
                                text = stringResource(Res.string.common_retry),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(26.dp))
                        .background(GameDsPalette.CardSurface)
                        .border(1.5.dp, GameDsPalette.CardBorder, RoundedCornerShape(26.dp))
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(color = GameDsPalette.AccentCyan)
                    Text(
                        text = stringResource(Res.string.host_starting_hotspot),
                        color = GameDsPalette.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                    )
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = stringResource(Res.string.common_cancel),
                            color = GameDsPalette.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HostPairingDetailsCard(
    ssidDisplay: String,
    hostIp: String,
    port: Int,
    copiedLink: Boolean,
    onCopyLink: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(GameDsPalette.CardSurface)
            .border(1.5.dp, GameDsPalette.CardBorder, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(Res.string.host_qr_title),
                color = GameDsPalette.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
            Text(
                text = stringResource(Res.string.host_waiting_badge),
                color = GameDsPalette.AccentGreen,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
            )
        }

        Text(
            text = stringResource(Res.string.host_qr_subtitle),
            color = GameDsPalette.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .border(1.dp, GameDsPalette.CardBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NetworkFactRow(label = stringResource(Res.string.host_network_ssid_label), value = ssidDisplay)
            NetworkFactRow(label = stringResource(Res.string.host_network_ip_label), value = hostIp, valueColor = GameDsPalette.IpBlue)
            NetworkFactRow(label = stringResource(Res.string.host_network_port_label), value = port.toString())
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onCopyLink,
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = if (copiedLink) {
                        stringResource(Res.string.host_copied_pairing_uri)
                    } else {
                        stringResource(Res.string.host_copy_pairing_uri)
                    },
                    color = GameDsPalette.TextPrimary,
                    fontSize = 12.sp,
                )
            }
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = stringResource(Res.string.common_cancel),
                    color = GameDsPalette.TextSecondary,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun NetworkFactRow(
    label: String,
    value: String,
    valueColor: Color = GameDsPalette.TextPrimary,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = GameDsPalette.TextSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
        )
        Text(
            text = value,
            color = valueColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
        )
    }
}
