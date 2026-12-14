package com.infinovus.gameds.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinovus.gameds.data.model.ClientConnectPhase
import com.infinovus.gameds.data.model.ConnectionFailureReason
import com.infinovus.gameds.data.model.SessionConnectionState
import com.infinovus.gameds.platform.PlatformQrCameraScanner
import com.infinovus.gameds.platform.isCameraQrScannerSupported
import com.infinovus.gameds.ui.theme.GameDsPalette
import gameds.app.shared.generated.resources.Res
import gameds.app.shared.generated.resources.common_retry
import gameds.app.shared.generated.resources.error_permission_required
import gameds.app.shared.generated.resources.error_title
import gameds.app.shared.generated.resources.pairing_hub_back_to_pause
import gameds.app.shared.generated.resources.scanner_connecting_wifi
import gameds.app.shared.generated.resources.scanner_handshaking
import gameds.app.shared.generated.resources.scanner_manual_connect
import gameds.app.shared.generated.resources.scanner_manual_hide
import gameds.app.shared.generated.resources.scanner_manual_placeholder
import gameds.app.shared.generated.resources.scanner_manual_toggle
import gameds.app.shared.generated.resources.scanner_opening_socket
import gameds.app.shared.generated.resources.scanner_subtitle
import gameds.app.shared.generated.resources.scanner_title
import org.jetbrains.compose.resources.stringResource

/**
 * Pause-gated QR Code Scanner Overlay for joining a Host Local-Only Wi-Fi Hotspot.
 * Note: No RGB strip here — the RGB strip appears exclusively on VirtualControllerScreen.
 */
@Composable
fun ControllerScannerScreen(
    connectionState: SessionConnectionState,
    isPermissionGranted: Boolean,
    isManualEntryVisible: Boolean,
    manualQrText: String,
    onQrDetected: (String) -> Unit,
    onToggleManualEntry: () -> Unit,
    onManualTextChanged: (String) -> Unit,
    onSubmitManualQr: () -> Unit,
    onRequestPermissionsAgain: () -> Unit,
    onRetryScan: () -> Unit,
    onBackToPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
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

        val mainContent: @Composable (Modifier) -> Unit = { boxMod ->
            Box(
                modifier = boxMod
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.Black)
                    .border(2.dp, GameDsPalette.CardBorder, RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    !isPermissionGranted -> {
                        ScannerFailureContent(
                            message = stringResource(Res.string.error_permission_required),
                            onRetry = onRequestPermissionsAgain,
                        )
                    }

                    connectionState is SessionConnectionState.ConnectingToHost -> {
                        val phaseText = when (connectionState.phase) {
                            ClientConnectPhase.ASSOCIATING_WIFI ->
                                stringResource(Res.string.scanner_connecting_wifi, connectionState.hostSsid)
                            ClientConnectPhase.OPENING_SOCKET ->
                                stringResource(Res.string.scanner_opening_socket)
                            ClientConnectPhase.HANDSHAKING ->
                                stringResource(Res.string.scanner_handshaking)
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            CircularProgressIndicator(color = GameDsPalette.AccentGreen)
                            Text(
                                text = phaseText,
                                color = GameDsPalette.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            )
                        }
                    }

                    connectionState is SessionConnectionState.Failed -> {
                        ScannerFailureContent(
                            message = connectionState.reason.toLocalizedMessage(),
                            onRetry = if (connectionState.reason == ConnectionFailureReason.PERMISSION_REQUIRED) {
                                onRequestPermissionsAgain
                            } else {
                                onRetryScan
                            },
                        )
                    }

                    isCameraQrScannerSupported -> {
                        PlatformQrCameraScanner(
                            modifier = Modifier.fillMaxSize(),
                            onQrCodeDetected = onQrDetected,
                        )
                        ViewfinderCornerBrackets(
                            modifier = Modifier.size(180.dp),
                        )
                    }

                    else -> {
                        Text(
                            text = stringResource(Res.string.scanner_manual_toggle),
                            color = GameDsPalette.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            }
        }

        val controlsPanel: @Composable (Modifier) -> Unit = { colMod ->
            Column(
                modifier = colMod
                    .clip(RoundedCornerShape(26.dp))
                    .background(GameDsPalette.CardSurface)
                    .border(1.5.dp, GameDsPalette.CardBorder, RoundedCornerShape(26.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(Res.string.scanner_title),
                    color = GameDsPalette.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
                Text(
                    text = stringResource(Res.string.scanner_subtitle),
                    color = GameDsPalette.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )

                if (isManualEntryVisible || !isCameraQrScannerSupported) {
                    OutlinedTextField(
                        value = manualQrText,
                        onValueChange = onManualTextChanged,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(Res.string.scanner_manual_placeholder),
                                fontSize = 12.sp,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = onSubmitManualQr,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GameDsPalette.AccentGreen,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(Res.string.scanner_manual_connect),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (isCameraQrScannerSupported) {
                    OutlinedButton(
                        onClick = onToggleManualEntry,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isManualEntryVisible) {
                                stringResource(Res.string.scanner_manual_hide)
                            } else {
                                stringResource(Res.string.scanner_manual_toggle)
                            },
                            color = GameDsPalette.TextPrimary,
                            fontSize = 12.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                OutlinedButton(
                    onClick = onBackToPause,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(Res.string.pairing_hub_back_to_pause),
                        color = GameDsPalette.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                mainContent(Modifier.weight(1.1f).fillMaxHeight())
                controlsPanel(Modifier.weight(0.9f))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                mainContent(Modifier.weight(1f).fillMaxWidth())
                controlsPanel(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ScannerFailureContent(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.error_title),
            color = GameDsPalette.WarningRed,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
        )
        Text(
            text = message,
            color = GameDsPalette.TextPrimary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = GameDsPalette.AccentGreen,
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

@Composable
private fun ViewfinderCornerBrackets(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val len = size.minDimension * 0.18f
        val stroke = 3.5.dp.toPx()
        val color = GameDsPalette.AccentGreen
        val w = size.width
        val h = size.height

        // Top-left
        drawLine(color, Offset(0f, 0f), Offset(len, 0f), stroke, StrokeCap.Round)
        drawLine(color, Offset(0f, 0f), Offset(0f, len), stroke, StrokeCap.Round)
        // Top-right
        drawLine(color, Offset(w, 0f), Offset(w - len, 0f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w, 0f), Offset(w, len), stroke, StrokeCap.Round)
        // Bottom-left
        drawLine(color, Offset(0f, h), Offset(len, h), stroke, StrokeCap.Round)
        drawLine(color, Offset(0f, h), Offset(0f, h - len), stroke, StrokeCap.Round)
        // Bottom-right
        drawLine(color, Offset(w, h), Offset(w - len, h), stroke, StrokeCap.Round)
        drawLine(color, Offset(w, h), Offset(w, h - len), stroke, StrokeCap.Round)
    }
}
