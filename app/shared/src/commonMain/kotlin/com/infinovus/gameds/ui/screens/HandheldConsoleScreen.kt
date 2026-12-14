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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.core.tetris.TetrisGamePhase
import com.infinovus.gameds.presentation.GameConsoleUiState
import com.infinovus.gameds.presentation.HandheldModalOverlay
import com.infinovus.gameds.ui.components.AbxyDiamondPad
import com.infinovus.gameds.ui.components.AnalogThumbstick
import com.infinovus.gameds.ui.components.HandheldUtilityPillBar
import com.infinovus.gameds.ui.components.LandscapeHandheldTriggersBar
import com.infinovus.gameds.ui.components.TetrisLcdScreen
import com.infinovus.gameds.ui.theme.GameDsPalette
import gameds.app.shared.generated.resources.Res
import gameds.app.shared.generated.resources.brand_watermark
import gameds.app.shared.generated.resources.controller_cd_left_stick
import gameds.app.shared.generated.resources.tetris_wireless_linked_badge
import org.jetbrains.compose.resources.stringResource

/**
 * Primary Handheld Game Console Screen supporting seamless Vertical (Portrait) and Horizontal
 * (Landscape) layouts, Light/Dark outer background mode, on-screen dark-gray/neon controller
 * inputs (with Landscape-exclusive L1/R1 triggers), and Pause/Setting/Pairing modal overlays.
 *
 * Note: No RGB bottom strip is rendered here — the dynamic RGB strip belongs exclusively to
 * [VirtualControllerScreen].
 */
@Composable
fun HandheldConsoleScreen(
    uiState: GameConsoleUiState,
    onStartTetris: () -> Unit,
    onCycleFallingSpeed: () -> Unit,
    onToggleOrientation: (currentlyLandscape: Boolean) -> Unit,
    onToggleLightDarkMode: () -> Unit,
    onToggleBlockRenderStyle: () -> Unit,
    onOpenPauseMenu: () -> Unit,
    onResumeFromPause: () -> Unit,
    onRestartTetris: () -> Unit,
    onQuitToStartMenu: () -> Unit,
    onOpenSettingsMenu: () -> Unit,
    onCloseSettingsMenu: () -> Unit,
    onLocalButtonPress: (ControllerControlId) -> Unit,
    onLocalButtonRelease: (ControllerControlId) -> Unit,
    onLocalStickMove: (ControllerControlId, Float, Float) -> Unit,
    onLocalStickRelease: (ControllerControlId) -> Unit,
    onOpenControllerPairingFromPause: () -> Unit,
    onBackFromPairingToPause: () -> Unit,
    onRequestHostQrFromPause: () -> Unit,
    onRequestControllerScannerFromPause: () -> Unit,
    onQrCodeScanned: (String) -> Unit,
    onToggleManualQrEntry: () -> Unit,
    onManualQrTextChanged: (String) -> Unit,
    onSubmitManualQr: () -> Unit,
    onRetryPairingAction: () -> Unit,
    onDisconnectWirelessSession: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outerBackground = if (uiState.isLightBackground) {
        GameDsPalette.LightOuterBackground
    } else {
        GameDsPalette.DarkOuterBackground
    }
    val watermarkColor = if (uiState.isLightBackground) {
        GameDsPalette.LightToolbarPillBorder.copy(alpha = 0.42f)
    } else {
        GameDsPalette.TextSecondary.copy(alpha = 0.14f)
    }
    val isInGame = uiState.tetrisState.phase != TetrisGamePhase.START_MENU

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(outerBackground),
    ) {
        val isLandscape = maxWidth > maxHeight

        if (isLandscape) {
            LandscapeHandheldLayout(
                uiState = uiState,
                isInGame = isInGame,
                watermarkColor = watermarkColor,
                onStartTetris = onStartTetris,
                onCycleFallingSpeed = onCycleFallingSpeed,
                onRestartTetris = onRestartTetris,
                onToggleOrientation = { onToggleOrientation(true) },
                onToggleLightDarkMode = onToggleLightDarkMode,
                onOpenPauseMenu = onOpenPauseMenu,
                onOpenSettingsMenu = onOpenSettingsMenu,
                onLocalButtonPress = onLocalButtonPress,
                onLocalButtonRelease = onLocalButtonRelease,
                onLocalStickMove = onLocalStickMove,
                onLocalStickRelease = onLocalStickRelease,
            )
        } else {
            PortraitHandheldLayout(
                uiState = uiState,
                isInGame = isInGame,
                watermarkColor = watermarkColor,
                onStartTetris = onStartTetris,
                onCycleFallingSpeed = onCycleFallingSpeed,
                onRestartTetris = onRestartTetris,
                onToggleOrientation = { onToggleOrientation(false) },
                onToggleLightDarkMode = onToggleLightDarkMode,
                onOpenPauseMenu = onOpenPauseMenu,
                onOpenSettingsMenu = onOpenSettingsMenu,
                onLocalButtonPress = onLocalButtonPress,
                onLocalButtonRelease = onLocalButtonRelease,
                onLocalStickMove = onLocalStickMove,
                onLocalStickRelease = onLocalStickRelease,
            )
        }

        // Modal overlays (Pause, Setting, and Pause-gated Virtual Controller pairing sheets)
        when (uiState.activeOverlay) {
            HandheldModalOverlay.NONE -> Unit

            HandheldModalOverlay.PAUSE -> {
                PauseModalOverlay(
                    connectedControllerPeerName = uiState.connectedControllerPeerName,
                    onResume = onResumeFromPause,
                    onRestart = onRestartTetris,
                    onOpenVirtualControllerPairing = onOpenControllerPairingFromPause,
                    onQuitGame = onQuitToStartMenu,
                )
            }

            HandheldModalOverlay.SETTINGS -> {
                SettingModalOverlay(
                    isLightBackground = uiState.isLightBackground,
                    blockRenderStyle = uiState.blockRenderStyle,
                    onToggleLightDark = onToggleLightDarkMode,
                    onToggleBlockStyle = onToggleBlockRenderStyle,
                    onClose = onCloseSettingsMenu,
                )
            }

            HandheldModalOverlay.PAIRING_HUB -> {
                PairingHubOverlay(
                    connectionState = uiState.connectionState,
                    onSelectHostQr = onRequestHostQrFromPause,
                    onSelectScanQr = onRequestControllerScannerFromPause,
                    onDisconnectHostSession = onDisconnectWirelessSession,
                    onBackToPause = onBackFromPairingToPause,
                )
            }

            HandheldModalOverlay.HOST_QR -> {
                HostQrPairingScreen(
                    connectionState = uiState.connectionState,
                    onRequestPermissionsAgain = onRequestHostQrFromPause,
                    onRetryHotspot = onRetryPairingAction,
                    onCancel = onBackFromPairingToPause,
                )
            }

            HandheldModalOverlay.CONTROLLER_SCANNER -> {
                ControllerScannerScreen(
                    connectionState = uiState.connectionState,
                    isPermissionGranted = uiState.isControllerPermissionGranted,
                    isManualEntryVisible = uiState.isManualQrEntryVisible,
                    manualQrText = uiState.manualQrText,
                    onQrDetected = onQrCodeScanned,
                    onToggleManualEntry = onToggleManualQrEntry,
                    onManualTextChanged = onManualQrTextChanged,
                    onSubmitManualQr = onSubmitManualQr,
                    onRequestPermissionsAgain = onRequestControllerScannerFromPause,
                    onRetryScan = onRetryPairingAction,
                    onBackToPause = onBackFromPairingToPause,
                )
            }
        }
    }
}

@Composable
private fun PortraitHandheldLayout(
    uiState: GameConsoleUiState,
    isInGame: Boolean,
    watermarkColor: androidx.compose.ui.graphics.Color,
    onStartTetris: () -> Unit,
    onCycleFallingSpeed: () -> Unit,
    onRestartTetris: () -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleLightDarkMode: () -> Unit,
    onOpenPauseMenu: () -> Unit,
    onOpenSettingsMenu: () -> Unit,
    onLocalButtonPress: (ControllerControlId) -> Unit,
    onLocalButtonRelease: (ControllerControlId) -> Unit,
    onLocalStickMove: (ControllerControlId, Float, Float) -> Unit,
    onLocalStickRelease: (ControllerControlId) -> Unit,
) {
    val leftStickCd = stringResource(Res.string.controller_cd_left_stick)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        val stickSize = (maxWidth * 0.34f).coerceIn(112.dp, 146.dp)
        val abxySize = (maxWidth * 0.46f).coerceIn(154.dp, 196.dp)

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Upper Retro Olive LCD Screen
            TetrisLcdScreen(
                tetrisState = uiState.tetrisState,
                isLightBackground = uiState.isLightBackground,
                blockRenderStyle = uiState.blockRenderStyle,
                connectedControllerName = uiState.connectedControllerPeerName,
                onStartGame = onStartTetris,
                onCycleSpeed = onCycleFallingSpeed,
                onRestartGame = onRestartTetris,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Middle Gamepad Area (hidden cleanly when a wireless Virtual Controller is connected to this Monitor)
            if (uiState.isExternalControllerConnectedToHost) {
                ExternalControllerMonitorBanner(
                    peerName = uiState.connectedControllerPeerName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnalogThumbstick(
                        controlId = ControllerControlId.LEFT_STICK,
                        accessibilityLabel = leftStickCd,
                        onMove = onLocalStickMove,
                        onRelease = onLocalStickRelease,
                        modifier = Modifier.size(stickSize),
                    )

                    AbxyDiamondPad(
                        onPress = onLocalButtonPress,
                        onRelease = onLocalButtonRelease,
                        modifier = Modifier.size(abxySize),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Center Utility Pill Bar + Subtle Brand Watermark
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HandheldUtilityPillBar(
                    isLandscape = false,
                    isInGame = isInGame,
                    isLightBackground = uiState.isLightBackground,
                    onToggleOrientation = onToggleOrientation,
                    onToggleTheme = onToggleLightDarkMode,
                    onOpenPause = onOpenPauseMenu,
                    onOpenSettings = onOpenSettingsMenu,
                    modifier = Modifier.widthIn(min = 240.dp, max = 286.dp),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(Res.string.brand_watermark),
                    color = watermarkColor,
                    fontFamily = FontFamily.SansSerif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .padding(start = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun LandscapeHandheldLayout(
    uiState: GameConsoleUiState,
    isInGame: Boolean,
    watermarkColor: androidx.compose.ui.graphics.Color,
    onStartTetris: () -> Unit,
    onCycleFallingSpeed: () -> Unit,
    onRestartTetris: () -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleLightDarkMode: () -> Unit,
    onOpenPauseMenu: () -> Unit,
    onOpenSettingsMenu: () -> Unit,
    onLocalButtonPress: (ControllerControlId) -> Unit,
    onLocalButtonRelease: (ControllerControlId) -> Unit,
    onLocalStickMove: (ControllerControlId, Float, Float) -> Unit,
    onLocalStickRelease: (ControllerControlId) -> Unit,
) {
    val leftStickCd = stringResource(Res.string.controller_cd_left_stick)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
    ) {
        val shortest = min(maxWidth, maxHeight)
        val triggerHeight = (shortest * 0.145f).coerceIn(42.dp, 58.dp)
        val stickSize = (shortest * 0.34f).coerceIn(104.dp, 136.dp)
        val abxySize = (shortest * 0.47f).coerceIn(144.dp, 188.dp)

        // Landscape-exclusive top-left L1 (rotate CCW) & top-right R1 (rotate CW) triggers
        if (!uiState.isExternalControllerConnectedToHost) {
            LandscapeHandheldTriggersBar(
                onPress = onLocalButtonPress,
                onRelease = onLocalButtonRelease,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-3).dp)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(horizontal = 20.dp)
                    .height(triggerHeight),
            )
        }

        // Main 3-Column Handheld Body: [Left Stick + Watermark] | [Full-Height LCD] | [Utility Pill + ABXY]
        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left Wing
            Box(
                modifier = Modifier
                    .weight(0.26f)
                    .fillMaxHeight()
                    .padding(top = triggerHeight * 0.7f),
            ) {
                if (!uiState.isExternalControllerConnectedToHost) {
                    AnalogThumbstick(
                        controlId = ControllerControlId.LEFT_STICK,
                        accessibilityLabel = leftStickCd,
                        onMove = onLocalStickMove,
                        onRelease = onLocalStickRelease,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(stickSize),
                    )
                }

                Text(
                    text = stringResource(Res.string.brand_watermark),
                    color = watermarkColor,
                    fontFamily = FontFamily.SansSerif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 6.dp),
                )
            }

            // Center Full-Height Olive LCD Screen
            TetrisLcdScreen(
                tetrisState = uiState.tetrisState,
                isLightBackground = uiState.isLightBackground,
                blockRenderStyle = uiState.blockRenderStyle,
                connectedControllerName = uiState.connectedControllerPeerName,
                onStartGame = onStartTetris,
                onCycleSpeed = onCycleFallingSpeed,
                onRestartGame = onRestartTetris,
                modifier = Modifier
                    .weight(0.48f)
                    .fillMaxHeight(),
            )

            // Right Wing
            Column(
                modifier = Modifier
                    .weight(0.26f)
                    .fillMaxHeight()
                    .padding(top = if (uiState.isExternalControllerConnectedToHost) 8.dp else triggerHeight * 0.85f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                HandheldUtilityPillBar(
                    isLandscape = true,
                    isInGame = isInGame,
                    isLightBackground = uiState.isLightBackground,
                    onToggleOrientation = onToggleOrientation,
                    onToggleTheme = onToggleLightDarkMode,
                    onOpenPause = onOpenPauseMenu,
                    onOpenSettings = onOpenSettingsMenu,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (uiState.isExternalControllerConnectedToHost) {
                    ExternalControllerMonitorBanner(
                        peerName = uiState.connectedControllerPeerName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AbxyDiamondPad(
                            onPress = onLocalButtonPress,
                            onRelease = onLocalButtonRelease,
                            modifier = Modifier.size(abxySize),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExternalControllerMonitorBanner(
    peerName: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(GameDsPalette.CardSurface)
            .border(1.5.dp, GameDsPalette.AccentGreen.copy(alpha = 0.7f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WirelessControllerGlyphIcon(
            tint = GameDsPalette.AccentGreen,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = stringResource(Res.string.tetris_wireless_linked_badge, peerName),
            color = GameDsPalette.AccentGreen,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
