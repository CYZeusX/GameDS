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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinovus.gameds.core.tetris.TetrominoType
import com.infinovus.gameds.data.model.ConsoleRole
import com.infinovus.gameds.data.model.SessionConnectionState
import com.infinovus.gameds.presentation.TetrisBlockRenderStyle
import com.infinovus.gameds.ui.components.SunMoonThemeIcon
import com.infinovus.gameds.ui.theme.GameDsPalette
import gameds.app.shared.generated.resources.Res
import gameds.app.shared.generated.resources.pairing_hub_back_to_pause
import gameds.app.shared.generated.resources.pairing_hub_connected_host
import gameds.app.shared.generated.resources.pairing_hub_controller_action
import gameds.app.shared.generated.resources.pairing_hub_controller_desc
import gameds.app.shared.generated.resources.pairing_hub_controller_title
import gameds.app.shared.generated.resources.pairing_hub_disconnect_host
import gameds.app.shared.generated.resources.pairing_hub_host_action
import gameds.app.shared.generated.resources.pairing_hub_host_desc
import gameds.app.shared.generated.resources.pairing_hub_host_title
import gameds.app.shared.generated.resources.pairing_hub_subtitle
import gameds.app.shared.generated.resources.pairing_hub_title
import gameds.app.shared.generated.resources.pause_connect_controller
import gameds.app.shared.generated.resources.pause_controller_connected
import gameds.app.shared.generated.resources.pause_quit_game
import gameds.app.shared.generated.resources.pause_restart
import gameds.app.shared.generated.resources.pause_resume
import gameds.app.shared.generated.resources.pause_title
import gameds.app.shared.generated.resources.setting_block_bevel
import gameds.app.shared.generated.resources.setting_block_emoji
import gameds.app.shared.generated.resources.setting_close
import gameds.app.shared.generated.resources.setting_theme_dark
import gameds.app.shared.generated.resources.setting_theme_light
import gameds.app.shared.generated.resources.setting_title
import org.jetbrains.compose.resources.stringResource

/**
 * Pause Page Overlay matching Image 3:
 * Contains Resume, Restart, Connect Virtual Controller (with gamepad icon — the SOLE place
 * to connect/display the Virtual Controller), and Quit Game (red-bordered pill).
 */
@Composable
fun PauseModalOverlay(
    connectedControllerPeerName: String,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onOpenVirtualControllerPairing: () -> Unit,
    onQuitGame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val consumeScrimTouches = remember { MutableInteractionSource() }
    val isControllerLinked = connectedControllerPeerName.isNotBlank()
    val controllerBtnText = if (isControllerLinked) {
        stringResource(Res.string.pause_controller_connected, connectedControllerPeerName)
    } else {
        stringResource(Res.string.pause_connect_controller)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GameDsPalette.OverlayScrim)
            .clickable(
                interactionSource = consumeScrimTouches,
                indication = null,
                onClick = {},
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(Res.string.pause_title),
                color = GameDsPalette.TextPrimary,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 36.sp,
            )

            Spacer(modifier = Modifier.height(2.dp))

            ModalActionPillButton(
                label = stringResource(Res.string.pause_resume),
                onClick = onResume,
            )

            ModalActionPillButton(
                label = stringResource(Res.string.pause_restart),
                onClick = onRestart,
            )

            // Sole gateway to connect or display the Virtual Controller
            ModalActionPillButton(
                label = controllerBtnText,
                borderColor = if (isControllerLinked) GameDsPalette.AccentGreen else GameDsPalette.ModalPillBorder,
                textColor = if (isControllerLinked) GameDsPalette.AccentGreen else GameDsPalette.ModalPillText,
                leadingIcon = {
                    WirelessControllerGlyphIcon(
                        tint = if (isControllerLinked) GameDsPalette.AccentGreen else GameDsPalette.AccentCyan,
                        modifier = Modifier.size(26.dp),
                    )
                },
                onClick = onOpenVirtualControllerPairing,
            )

            // Red-outlined Quit Game pill matching Image 3
            ModalActionPillButton(
                label = stringResource(Res.string.pause_quit_game),
                fillColor = GameDsPalette.ModalQuitFill,
                borderColor = GameDsPalette.ModalQuitBorder,
                textColor = GameDsPalette.ModalQuitText,
                onClick = onQuitGame,
            )
        }
    }
}

/**
 * Setting Page Overlay matching Image 4:
 * Contains Light/Dark theme switch pill and Block style pill.
 */
@Composable
fun SettingModalOverlay(
    isLightBackground: Boolean,
    blockRenderStyle: TetrisBlockRenderStyle,
    onToggleLightDark: () -> Unit,
    onToggleBlockStyle: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    val themeLabel = if (isLightBackground) {
        stringResource(Res.string.setting_theme_light)
    } else {
        stringResource(Res.string.setting_theme_dark)
    }
    val blockLabel = when (blockRenderStyle) {
        TetrisBlockRenderStyle.EMOJI_BEVEL -> stringResource(Res.string.setting_block_bevel)
        TetrisBlockRenderStyle.EMOJI_GLYPH -> stringResource(Res.string.setting_block_emoji)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GameDsPalette.OverlayScrim)
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onClose,
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {},
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(Res.string.setting_title),
                color = GameDsPalette.TextPrimary,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 36.sp,
            )

            Spacer(modifier = Modifier.height(2.dp))

            ModalActionPillButton(
                label = themeLabel,
                trailingIcon = {
                    SunMoonThemeIcon(
                        isLightBackground = isLightBackground,
                        tint = GameDsPalette.ModalPillText,
                        modifier = Modifier.size(28.dp),
                    )
                },
                onClick = onToggleLightDark,
            )

            ModalActionPillButton(
                label = blockLabel,
                trailingIcon = {
                    YellowEmojiBlockSampleIcon(
                        isUnicodeGlyph = blockRenderStyle == TetrisBlockRenderStyle.EMOJI_GLYPH,
                        modifier = Modifier.size(28.dp),
                    )
                },
                onClick = onToggleBlockStyle,
            )

            ModalActionPillButton(
                label = stringResource(Res.string.setting_close),
                onClick = onClose,
            )
        }
    }
}

/**
 * Pause-gated Virtual Controller Pairing Hub:
 * Reachable EXCLUSIVELY by tapping the Connect Virtual Controller button on the Pause page.
 */
@Composable
fun PairingHubOverlay(
    connectionState: SessionConnectionState,
    onSelectHostQr: () -> Unit,
    onSelectScanQr: () -> Unit,
    onDisconnectHostSession: () -> Unit,
    onBackToPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val consumeTouches = remember { MutableInteractionSource() }
    val activeHostConn = (connectionState as? SessionConnectionState.Connected)
        ?.takeIf { it.role == ConsoleRole.HOST_MONITOR }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(GameDsPalette.OverlayScrim)
            .clickable(
                interactionSource = consumeTouches,
                indication = null,
                onClick = {},
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        val isWide = maxWidth >= 580.dp

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(GameDsPalette.CardSurface)
                .border(1.5.dp, GameDsPalette.CardBorder, RoundedCornerShape(28.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WirelessControllerGlyphIcon(
                    tint = GameDsPalette.AccentCyan,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = stringResource(Res.string.pairing_hub_title),
                    color = GameDsPalette.TextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                )
            }

            Text(
                text = stringResource(Res.string.pairing_hub_subtitle),
                color = GameDsPalette.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )

            if (activeHostConn != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                        .border(1.5.dp, GameDsPalette.AccentGreen, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(
                            Res.string.pairing_hub_connected_host,
                            activeHostConn.peerName,
                            activeHostConn.hostIp,
                        ),
                        color = GameDsPalette.AccentGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onDisconnectHostSession,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GameDsPalette.WarningRed,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            text = stringResource(Res.string.pairing_hub_disconnect_host),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    PairingRoleOptionCard(
                        title = stringResource(Res.string.pairing_hub_host_title),
                        description = stringResource(Res.string.pairing_hub_host_desc),
                        actionText = stringResource(Res.string.pairing_hub_host_action),
                        accentColor = GameDsPalette.AccentCyan,
                        onClick = onSelectHostQr,
                        modifier = Modifier.weight(1f),
                    )
                    PairingRoleOptionCard(
                        title = stringResource(Res.string.pairing_hub_controller_title),
                        description = stringResource(Res.string.pairing_hub_controller_desc),
                        actionText = stringResource(Res.string.pairing_hub_controller_action),
                        accentColor = GameDsPalette.AccentGreen,
                        onClick = onSelectScanQr,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PairingRoleOptionCard(
                        title = stringResource(Res.string.pairing_hub_host_title),
                        description = stringResource(Res.string.pairing_hub_host_desc),
                        actionText = stringResource(Res.string.pairing_hub_host_action),
                        accentColor = GameDsPalette.AccentCyan,
                        onClick = onSelectHostQr,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PairingRoleOptionCard(
                        title = stringResource(Res.string.pairing_hub_controller_title),
                        description = stringResource(Res.string.pairing_hub_controller_desc),
                        actionText = stringResource(Res.string.pairing_hub_controller_action),
                        accentColor = GameDsPalette.AccentGreen,
                        onClick = onSelectScanQr,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            OutlinedButton(
                onClick = onBackToPause,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(Res.string.pairing_hub_back_to_pause),
                    color = GameDsPalette.TextPrimary,
                )
            }
        }
    }
}

@Composable
private fun PairingRoleOptionCard(
    title: String,
    description: String,
    actionText: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(GameDsPalette.ChassisGray)
            .border(1.5.dp, GameDsPalette.CardBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            color = GameDsPalette.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
        )
        Text(
            text = description,
            color = GameDsPalette.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color.Black,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = actionText,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun ModalActionPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillColor: Color = GameDsPalette.ModalPillFill,
    borderColor: Color = GameDsPalette.ModalPillBorder,
    textColor: Color = GameDsPalette.ModalPillText,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val pillShape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .width(244.dp)
            .height(58.dp)
            .clip(pillShape)
            .background(fillColor)
            .border(width = 3.dp, color = borderColor, shape = pillShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = label,
            color = textColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailingIcon()
        }
    }
}

/**
 * Custom Canvas Wireless Gamepad Icon displayed on the Pause page's "Controller" button.
 */
@Composable
fun WirelessControllerGlyphIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()

        // Wireless signal arcs above top-center
        val waveRect1 = Rect(w * 0.36f, h * 0.04f, w * 0.64f, h * 0.30f)
        drawArc(
            color = tint,
            startAngle = -145f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = waveRect1.topLeft,
            size = waveRect1.size,
            style = Stroke(width = stroke * 0.85f, cap = StrokeCap.Round),
        )

        // Gamepad shell body
        val bodyTop = h * 0.32f
        val bodyH = h * 0.56f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.08f, bodyTop),
            size = Size(w * 0.84f, bodyH),
            cornerRadius = CornerRadius(bodyH * 0.48f, bodyH * 0.48f),
            style = Stroke(width = stroke),
        )

        // Mini D-pad cross on left
        val dpadCx = w * 0.32f
        val dpadCy = bodyTop + bodyH * 0.50f
        val arm = w * 0.09f
        drawLine(tint, Offset(dpadCx - arm, dpadCy), Offset(dpadCx + arm, dpadCy), stroke, StrokeCap.Round)
        drawLine(tint, Offset(dpadCx, dpadCy - arm), Offset(dpadCx, dpadCy + arm), stroke, StrokeCap.Round)

        // Mini ABXY dots on right
        val dotR = w * 0.048f
        drawCircle(tint, dotR, Offset(w * 0.66f, dpadCy - arm * 0.6f))
        drawCircle(tint, dotR, Offset(w * 0.75f, dpadCy + arm * 0.5f))
    }
}

@Composable
private fun YellowEmojiBlockSampleIcon(
    isUnicodeGlyph: Boolean,
    modifier: Modifier = Modifier,
) {
    if (isUnicodeGlyph) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = TetrominoType.O.emojiSymbol,
                fontSize = 20.sp,
            )
        }
    } else {
        val palette = GameDsPalette.emojiBlockPalette(TetrominoType.O)
        Canvas(modifier = modifier) {
            val s = size.minDimension
            val corner = CornerRadius(s * 0.22f, s * 0.22f)
            drawRoundRect(
                color = palette.bottomShadow,
                topLeft = Offset.Zero,
                size = Size(s, s),
                cornerRadius = corner,
            )
            val bevel = s * 0.12f
            drawRoundRect(
                color = palette.topHighlight,
                topLeft = Offset.Zero,
                size = Size(s - bevel, s - bevel),
                cornerRadius = corner,
            )
            drawRoundRect(
                color = palette.fill,
                topLeft = Offset(bevel * 0.6f, bevel * 0.6f),
                size = Size(s - bevel * 1.6f, s - bevel * 1.6f),
                cornerRadius = CornerRadius(s * 0.16f, s * 0.16f),
            )
        }
    }
}
