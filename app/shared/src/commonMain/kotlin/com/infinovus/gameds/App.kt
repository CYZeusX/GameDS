package com.infinovus.gameds

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.core.tetris.ActiveTetromino
import com.infinovus.gameds.core.tetris.TetrisGamePhase
import com.infinovus.gameds.core.tetris.TetrisState
import com.infinovus.gameds.core.tetris.TetrominoType
import com.infinovus.gameds.data.model.ConsoleRole
import com.infinovus.gameds.data.model.SessionConnectionState
import com.infinovus.gameds.data.repository.DeviceTelemetry
import com.infinovus.gameds.di.AppContainer
import com.infinovus.gameds.di.SharedAppContainer
import com.infinovus.gameds.platform.PlatformKeepScreenOn
import com.infinovus.gameds.platform.PlatformOrientationController
import com.infinovus.gameds.platform.PlatformSystemBarAppearance
import com.infinovus.gameds.platform.ScreenOrientationPreference
import com.infinovus.gameds.platform.rememberRolePermissionLauncher
import com.infinovus.gameds.presentation.ConsoleScreenRoute
import com.infinovus.gameds.presentation.GameConsoleUiState
import com.infinovus.gameds.presentation.GameConsoleViewModel
import com.infinovus.gameds.presentation.HandheldModalOverlay
import com.infinovus.gameds.ui.screens.HandheldConsoleScreen
import com.infinovus.gameds.ui.screens.VirtualControllerScreen
import com.infinovus.gameds.ui.theme.GameDsTheme

@Composable
fun App(
    appContainer: AppContainer = SharedAppContainer.instance,
) {
    GameDsTheme {
        val viewModel: GameConsoleViewModel = viewModel {
            GameConsoleViewModel(
                connectionRepository = appContainer.sessionConnectionRepository,
                telemetryRepository = appContainer.deviceTelemetryRepository,
                cartridgeRepository = appContainer.cartridgeRepository,
            )
        }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        val launchHostWithPermissions = rememberRolePermissionLauncher(
            role = ConsoleRole.HOST_MONITOR,
            onResult = viewModel::onHostRoleRequestedFromPause,
        )
        val launchControllerWithPermissions = rememberRolePermissionLauncher(
            role = ConsoleRole.CONTROLLER,
            onResult = viewModel::onControllerRoleRequestedFromPause,
        )

        val isPlayingOrWireless = uiState.tetrisState.phase == TetrisGamePhase.PLAYING ||
            uiState.currentRoute == ConsoleScreenRoute.CONTROLLER_ACTIVE_PAD ||
            uiState.isExternalControllerConnectedToHost

        PlatformKeepScreenOn(enabled = isPlayingOrWireless)

        PlatformSystemBarAppearance(
            isLightBackground = uiState.isLightBackground &&
                uiState.currentRoute == ConsoleScreenRoute.HANDHELD_CONSOLE,
        )

        PlatformOrientationController(
            preference = if (uiState.currentRoute == ConsoleScreenRoute.CONTROLLER_ACTIVE_PAD) {
                ScreenOrientationPreference.LANDSCAPE
            } else {
                uiState.orientationPreference
            },
        )

        when (uiState.currentRoute) {
            ConsoleScreenRoute.HANDHELD_CONSOLE -> {
                HandheldConsoleScreen(
                    uiState = uiState,
                    onStartTetris = viewModel::onStartTetrisGame,
                    onCycleFallingSpeed = viewModel::onCycleFallingSpeed,
                    onToggleOrientation = viewModel::onToggleOrientation,
                    onToggleLightDarkMode = viewModel::onToggleLightDarkMode,
                    onToggleBlockRenderStyle = viewModel::onToggleBlockRenderStyle,
                    onOpenPauseMenu = viewModel::onOpenPauseMenu,
                    onResumeFromPause = viewModel::onResumeFromPause,
                    onRestartTetris = viewModel::onRestartTetrisGame,
                    onQuitToStartMenu = viewModel::onQuitGameToStartMenu,
                    onOpenSettingsMenu = viewModel::onOpenSettingsMenu,
                    onCloseSettingsMenu = viewModel::onCloseSettingsMenu,
                    onLocalButtonPress = viewModel::onLocalButtonPressed,
                    onLocalButtonRelease = viewModel::onLocalButtonReleased,
                    onLocalStickMove = viewModel::onLocalStickMoved,
                    onLocalStickRelease = viewModel::onLocalStickReleased,
                    onOpenControllerPairingFromPause = viewModel::onOpenControllerPairingFromPause,
                    onBackFromPairingToPause = viewModel::onBackFromPairingToPause,
                    onRequestHostQrFromPause = launchHostWithPermissions,
                    onRequestControllerScannerFromPause = launchControllerWithPermissions,
                    onQrCodeScanned = viewModel::onQrCodeScanned,
                    onToggleManualQrEntry = viewModel::onToggleManualQrEntry,
                    onManualQrTextChanged = viewModel::onManualQrTextChanged,
                    onSubmitManualQr = viewModel::onSubmitManualQr,
                    onRetryPairingAction = viewModel::onRetryPairingAction,
                    onDisconnectWirelessSession = viewModel::onDisconnectWirelessSession,
                )
            }

            ConsoleScreenRoute.CONTROLLER_ACTIVE_PAD -> {
                val connected = uiState.connectionState as? SessionConnectionState.Connected
                if (connected != null && connected.role == ConsoleRole.CONTROLLER) {
                    VirtualControllerScreen(
                        hostIp = connected.hostIp,
                        hostPort = connected.port,
                        peerName = connected.peerName,
                        spec = connected.activeSpec,
                        telemetry = uiState.telemetry,
                        isSequenceLoopRunning = uiState.isSequenceLoopRunning,
                        isMenuVisible = uiState.isControllerMenuVisible,
                        onControlPress = viewModel::onWirelessPadControlPressed,
                        onControlRelease = viewModel::onWirelessPadControlReleased,
                        onStickMove = viewModel::onWirelessPadStickMoved,
                        onStickRelease = viewModel::onWirelessPadStickReleased,
                        onToggleSequenceLoop = viewModel::toggleSequenceLoop,
                        onDismissMenu = viewModel::onDismissControllerMenu,
                        onDisconnect = viewModel::onDisconnectWirelessSession,
                    )
                }
            }
        }
    }
}

private fun sampleActiveTetrisState(): TetrisState {
    val grid = MutableList(TetrisState.BOARD_ROWS) {
        MutableList<TetrominoType?>(TetrisState.BOARD_COLS) { null }
    }
    // Bottom colorful emoji stack matching Images 1 & 2
    grid[17][0] = TetrominoType.L
    grid[17][1] = TetrominoType.L
    for (c in 2..8) grid[17][c] = TetrominoType.T
    grid[17][9] = TetrominoType.I

    grid[16][0] = TetrominoType.L
    grid[16][1] = TetrominoType.S
    grid[16][2] = TetrominoType.S
    grid[16][3] = TetrominoType.T
    grid[16][4] = TetrominoType.O
    grid[16][5] = TetrominoType.O
    grid[16][6] = TetrominoType.T
    grid[16][7] = TetrominoType.I
    grid[16][8] = TetrominoType.I
    grid[16][9] = TetrominoType.I

    grid[15][0] = TetrominoType.L
    grid[15][2] = TetrominoType.S
    grid[15][3] = TetrominoType.S
    grid[15][4] = TetrominoType.O
    grid[15][5] = TetrominoType.O
    grid[15][7] = TetrominoType.I
    grid[15][8] = TetrominoType.I

    grid[14][3] = TetrominoType.J
    grid[14][4] = TetrominoType.J
    grid[14][5] = TetrominoType.J
    grid[14][7] = TetrominoType.I

    grid[13][3] = TetrominoType.J
    grid[13][7] = TetrominoType.I

    return TetrisState(
        board = grid,
        activePiece = ActiveTetromino(
            type = TetrominoType.O,
            originRow = 6,
            originCol = 3,
            rotation = 0,
        ),
        ghostOriginRow = 12,
        holdPiece = TetrominoType.T,
        canHold = true,
        nextQueue = listOf(TetrominoType.S, TetrominoType.Z, TetrominoType.L),
        score = 288,
        linesCleared = 4,
        phase = TetrisGamePhase.PLAYING,
    )
}

@Preview(name = "Portrait Start Menu (Dark)", widthDp = 390, heightDp = 844)
@Composable
fun HandheldPortraitStartMenuPreview() {
    GameDsTheme {
        HandheldConsoleScreen(
            uiState = GameConsoleUiState(),
            onStartTetris = {},
            onCycleFallingSpeed = {},
            onToggleOrientation = {},
            onToggleLightDarkMode = {},
            onToggleBlockRenderStyle = {},
            onOpenPauseMenu = {},
            onResumeFromPause = {},
            onRestartTetris = {},
            onQuitToStartMenu = {},
            onOpenSettingsMenu = {},
            onCloseSettingsMenu = {},
            onLocalButtonPress = {},
            onLocalButtonRelease = {},
            onLocalStickMove = { _, _, _ -> },
            onLocalStickRelease = {},
            onOpenControllerPairingFromPause = {},
            onBackFromPairingToPause = {},
            onRequestHostQrFromPause = {},
            onRequestControllerScannerFromPause = {},
            onQrCodeScanned = {},
            onToggleManualQrEntry = {},
            onManualQrTextChanged = {},
            onSubmitManualQr = {},
            onRetryPairingAction = {},
            onDisconnectWirelessSession = {},
        )
    }
}

@Preview(name = "Landscape Gameplay (18x10 + L1/R1)", widthDp = 844, heightDp = 390)
@Composable
fun HandheldLandscapeGameplayPreview() {
    GameDsTheme {
        HandheldConsoleScreen(
            uiState = GameConsoleUiState(
                tetrisState = sampleActiveTetrisState(),
            ),
            onStartTetris = {},
            onCycleFallingSpeed = {},
            onToggleOrientation = {},
            onToggleLightDarkMode = {},
            onToggleBlockRenderStyle = {},
            onOpenPauseMenu = {},
            onResumeFromPause = {},
            onRestartTetris = {},
            onQuitToStartMenu = {},
            onOpenSettingsMenu = {},
            onCloseSettingsMenu = {},
            onLocalButtonPress = {},
            onLocalButtonRelease = {},
            onLocalStickMove = { _, _, _ -> },
            onLocalStickRelease = {},
            onOpenControllerPairingFromPause = {},
            onBackFromPairingToPause = {},
            onRequestHostQrFromPause = {},
            onRequestControllerScannerFromPause = {},
            onQrCodeScanned = {},
            onToggleManualQrEntry = {},
            onManualQrTextChanged = {},
            onSubmitManualQr = {},
            onRetryPairingAction = {},
            onDisconnectWirelessSession = {},
        )
    }
}

@Preview(name = "Portrait Pause Overlay", widthDp = 390, heightDp = 844)
@Composable
fun HandheldPauseOverlayPreview() {
    GameDsTheme {
        HandheldConsoleScreen(
            uiState = GameConsoleUiState(
                tetrisState = sampleActiveTetrisState().copy(phase = TetrisGamePhase.PAUSED),
                activeOverlay = HandheldModalOverlay.PAUSE,
            ),
            onStartTetris = {},
            onCycleFallingSpeed = {},
            onToggleOrientation = {},
            onToggleLightDarkMode = {},
            onToggleBlockRenderStyle = {},
            onOpenPauseMenu = {},
            onResumeFromPause = {},
            onRestartTetris = {},
            onQuitToStartMenu = {},
            onOpenSettingsMenu = {},
            onCloseSettingsMenu = {},
            onLocalButtonPress = {},
            onLocalButtonRelease = {},
            onLocalStickMove = { _, _, _ -> },
            onLocalStickRelease = {},
            onOpenControllerPairingFromPause = {},
            onBackFromPairingToPause = {},
            onRequestHostQrFromPause = {},
            onRequestControllerScannerFromPause = {},
            onQrCodeScanned = {},
            onToggleManualQrEntry = {},
            onManualQrTextChanged = {},
            onSubmitManualQr = {},
            onRetryPairingAction = {},
            onDisconnectWirelessSession = {},
        )
    }
}

@Preview(name = "Portrait Start Menu (Light)", widthDp = 390, heightDp = 844)
@Composable
fun HandheldLightModeStartMenuPreview() {
    GameDsTheme {
        HandheldConsoleScreen(
            uiState = GameConsoleUiState(
                isLightBackground = true,
            ),
            onStartTetris = {},
            onCycleFallingSpeed = {},
            onToggleOrientation = {},
            onToggleLightDarkMode = {},
            onToggleBlockRenderStyle = {},
            onOpenPauseMenu = {},
            onResumeFromPause = {},
            onRestartTetris = {},
            onQuitToStartMenu = {},
            onOpenSettingsMenu = {},
            onCloseSettingsMenu = {},
            onLocalButtonPress = {},
            onLocalButtonRelease = {},
            onLocalStickMove = { _, _, _ -> },
            onLocalStickRelease = {},
            onOpenControllerPairingFromPause = {},
            onBackFromPairingToPause = {},
            onRequestHostQrFromPause = {},
            onRequestControllerScannerFromPause = {},
            onQrCodeScanned = {},
            onToggleManualQrEntry = {},
            onManualQrTextChanged = {},
            onSubmitManualQr = {},
            onRetryPairingAction = {},
            onDisconnectWirelessSession = {},
        )
    }
}

@Preview(name = "Wireless Virtual Controller (RGB Strip)", widthDp = 840, heightDp = 380)
@Composable
fun VirtualControllerConnectedPreview() {
    GameDsTheme {
        VirtualControllerScreen(
            hostIp = "",
            hostPort = 0,
            peerName = "GameDS Host",
            spec = ControllerSpec.DEFAULT_FULL_PAD,
            telemetry = DeviceTelemetry(),
            isSequenceLoopRunning = false,
            isMenuVisible = false,
            onControlPress = {},
            onControlRelease = {},
            onStickMove = { _, _, _ -> },
            onStickRelease = {},
            onToggleSequenceLoop = {},
            onDismissMenu = {},
            onDisconnect = {},
        )
    }
}
