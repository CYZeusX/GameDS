package com.infinovus.gameds.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.data.repository.DeviceTelemetry
import com.infinovus.gameds.ui.components.AbxyDiamondPad
import com.infinovus.gameds.ui.components.AnalogThumbstick
import com.infinovus.gameds.ui.components.CenterFunctionPillGrid
import com.infinovus.gameds.ui.components.ControllerStatusPill
import com.infinovus.gameds.ui.components.RainbowLedBottomStrip
import com.infinovus.gameds.ui.components.RoundedCrossDpad
import com.infinovus.gameds.ui.components.ShoulderBumpersBar
import com.infinovus.gameds.ui.theme.GameDsPalette
import gameds.app.shared.generated.resources.Res
import gameds.app.shared.generated.resources.controller_cd_left_stick
import gameds.app.shared.generated.resources.controller_cd_right_stick
import gameds.app.shared.generated.resources.controller_menu_close
import gameds.app.shared.generated.resources.controller_menu_disconnect
import gameds.app.shared.generated.resources.controller_menu_host_label
import gameds.app.shared.generated.resources.controller_menu_sequence_start
import gameds.app.shared.generated.resources.controller_menu_sequence_stop
import gameds.app.shared.generated.resources.controller_menu_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun VirtualControllerScreen(
    hostIp: String,
    hostPort: Int,
    peerName: String,
    spec: ControllerSpec,
    telemetry: DeviceTelemetry,
    isSequenceLoopRunning: Boolean,
    isMenuVisible: Boolean,
    onControlPress: (ControllerControlId) -> Unit,
    onControlRelease: (ControllerControlId) -> Unit,
    onStickMove: (ControllerControlId, Float, Float) -> Unit,
    onStickRelease: (ControllerControlId) -> Unit,
    onToggleSequenceLoop: () -> Unit,
    onDismissMenu: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val leftStickCd = stringResource(Res.string.controller_cd_left_stick)
    val rightStickCd = stringResource(Res.string.controller_cd_right_stick)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(GameDsPalette.ChassisGray),
    ) {
        val screenH = maxHeight
        val screenW = maxWidth
        val shortest = min(screenW, screenH)

        val dpadSize = (shortest * 0.44f).coerceIn(136.dp, 192.dp)
        val abxySize = (shortest * 0.49f).coerceIn(152.dp, 212.dp)
        val stickSize = (shortest * 0.32f).coerceIn(98.dp, 134.dp)
        val bumperHeight = (shortest * 0.17f).coerceIn(48.dp, 68.dp)

        // Top shoulder bumpers flush with top edge (offset -4dp hides top stroke off-screen)
        if (spec.showShoulders) {
            ShoulderBumpersBar(
                onPress = onControlPress,
                onRelease = onControlRelease,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-4).dp)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(horizontal = 14.dp)
                    .height(bumperHeight),
            )
        }

        // Main padded interactive gamepad area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 24.dp),
        ) {
            // Top-center rounded black status pill (IP + 5x7 dot-matrix clock + battery bar)
            ControllerStatusPill(
                hostIp = hostIp,
                formattedTime24h = telemetry.formattedTime24h,
                batteryPercent = telemetry.batteryPercent,
                isSequenceLoopRunning = isSequenceLoopRunning,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
                    .widthIn(min = 284.dp, max = 350.dp),
            )

            // Left D-Pad positioned slightly above vertical center like reference XML layout
            if (spec.showDpad) {
                RoundedCrossDpad(
                    onPress = onControlPress,
                    onRelease = onControlRelease,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = 8.dp, y = (-6).dp)
                        .size(dpadSize),
                )
            }

            // Right ABXY Diamond Cluster
            if (spec.showAbxy) {
                AbxyDiamondPad(
                    onPress = onControlPress,
                    onRelease = onControlRelease,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = (-4).dp, y = (-6).dp)
                        .size(abxySize),
                )
            }

            // Bottom symmetrical cluster: Left Stick + 2x2 Function Pills + Right Stick
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (spec.showLeftStick) {
                    AnalogThumbstick(
                        controlId = ControllerControlId.LEFT_STICK,
                        accessibilityLabel = leftStickCd,
                        onMove = onStickMove,
                        onRelease = onStickRelease,
                        modifier = Modifier.size(stickSize),
                    )
                } else {
                    Spacer(modifier = Modifier.size(stickSize))
                }

                CenterFunctionPillGrid(
                    isSequenceLoopRunning = isSequenceLoopRunning,
                    onPress = onControlPress,
                    onRelease = onControlRelease,
                )

                if (spec.showRightStick) {
                    AnalogThumbstick(
                        controlId = ControllerControlId.RIGHT_STICK,
                        accessibilityLabel = rightStickCd,
                        onMove = onStickMove,
                        onRelease = onStickRelease,
                        modifier = Modifier.size(stickSize),
                    )
                } else {
                    Spacer(modifier = Modifier.size(stickSize))
                }
            }
        }

        // Vivid Rainbow RGB Bottom Strip
        RainbowLedBottomStrip(
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        if (isMenuVisible) {
            ControllerSessionMenuDialog(
                peerName = peerName,
                hostIp = hostIp,
                hostPort = hostPort,
                isSequenceLoopRunning = isSequenceLoopRunning,
                onToggleSequenceLoop = onToggleSequenceLoop,
                onDisconnect = onDisconnect,
                onDismiss = onDismissMenu,
            )
        }
    }
}

@Composable
private fun ControllerSessionMenuDialog(
    peerName: String,
    hostIp: String,
    hostPort: Int,
    isSequenceLoopRunning: Boolean,
    onToggleSequenceLoop: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        val cardShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .clip(cardShape)
                .background(GameDsPalette.CardSurface)
                .border(1.5.dp, GameDsPalette.CardBorder, cardShape)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(Res.string.controller_menu_title),
                color = GameDsPalette.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
            Text(
                text = stringResource(Res.string.controller_menu_host_label, peerName, hostIp, hostPort),
                color = GameDsPalette.TextSecondary,
                fontSize = 13.sp,
            )

            Button(
                onClick = onToggleSequenceLoop,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSequenceLoopRunning) {
                        GameDsPalette.FaceButtonY
                    } else {
                        GameDsPalette.AccentGreen
                    },
                    contentColor = Color.Black,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isSequenceLoopRunning) {
                        stringResource(Res.string.controller_menu_sequence_stop)
                    } else {
                        stringResource(Res.string.controller_menu_sequence_start)
                    },
                    fontWeight = FontWeight.Bold,
                )
            }

            Button(
                onClick = onDisconnect,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GameDsPalette.WarningRed,
                    contentColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(Res.string.controller_menu_disconnect),
                    fontWeight = FontWeight.Bold,
                )
            }

            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(Res.string.controller_menu_close),
                    color = GameDsPalette.TextPrimary,
                )
            }
        }
    }
}
