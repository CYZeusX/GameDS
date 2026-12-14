package com.infinovus.gameds.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.infinovus.gameds.core.cartridge.DiagnosticSequenceCatalog
import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.InputActionType
import com.infinovus.gameds.core.tetris.TetrisGamePhase
import com.infinovus.gameds.core.tetris.TetrisSpeedPreset
import com.infinovus.gameds.core.tetris.TetrisState
import com.infinovus.gameds.data.model.ConsoleRole
import com.infinovus.gameds.data.model.SessionConnectionState
import com.infinovus.gameds.data.repository.CartridgeRepository
import com.infinovus.gameds.data.repository.DeviceTelemetry
import com.infinovus.gameds.data.repository.DeviceTelemetryRepository
import com.infinovus.gameds.data.repository.SessionConnectionRepository
import com.infinovus.gameds.platform.ScreenOrientationPreference
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class ConsoleScreenRoute {
    HANDHELD_CONSOLE,
    CONTROLLER_ACTIVE_PAD,
}

enum class HandheldModalOverlay {
    NONE,
    PAUSE,
    SETTINGS,
    PAIRING_HUB,
    HOST_QR,
    CONTROLLER_SCANNER,
}

enum class TetrisBlockRenderStyle {
    EMOJI_BEVEL,
    EMOJI_GLYPH,
}

data class GameConsoleUiState(
    val tetrisState: TetrisState = TetrisState(),
    val activeOverlay: HandheldModalOverlay = HandheldModalOverlay.NONE,
    val isLightBackground: Boolean = false,
    val blockRenderStyle: TetrisBlockRenderStyle = TetrisBlockRenderStyle.EMOJI_BEVEL,
    val orientationPreference: ScreenOrientationPreference = ScreenOrientationPreference.AUTO_SENSOR,
    val connectionState: SessionConnectionState = SessionConnectionState.Idle,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val isSequenceLoopRunning: Boolean = false,
    val isControllerMenuVisible: Boolean = false,
    val isManualQrEntryVisible: Boolean = false,
    val manualQrText: String = "",
    val isControllerPermissionGranted: Boolean = true,
) {
    /**
     * Strict Pause-gated Virtual Controller visibility:
     * The dedicated Virtual Controller screen is ONLY displayed when a device has
     * established an active [SessionConnectionState.Connected] session in [ConsoleRole.CONTROLLER]
     * (which is only reachable through the Pause menu's Connect Controller button).
     */
    val currentRoute: ConsoleScreenRoute
        get() {
            val conn = connectionState
            return if (conn is SessionConnectionState.Connected && conn.role == ConsoleRole.CONTROLLER) {
                ConsoleScreenRoute.CONTROLLER_ACTIVE_PAD
            } else {
                ConsoleScreenRoute.HANDHELD_CONSOLE
            }
        }

    val isExternalControllerConnectedToHost: Boolean
        get() {
            val conn = connectionState
            return conn is SessionConnectionState.Connected && conn.role == ConsoleRole.HOST_MONITOR
        }

    val connectedControllerPeerName: String
        get() = (connectionState as? SessionConnectionState.Connected)
            ?.takeIf { it.role == ConsoleRole.HOST_MONITOR }
            ?.peerName
            .orEmpty()
}

private data class LocalViewFlags(
    val activeOverlay: HandheldModalOverlay = HandheldModalOverlay.NONE,
    val wasPlayingBeforeSettings: Boolean = false,
    val isLightBackground: Boolean = false,
    val blockRenderStyle: TetrisBlockRenderStyle = TetrisBlockRenderStyle.EMOJI_BEVEL,
    val orientationPreference: ScreenOrientationPreference = ScreenOrientationPreference.AUTO_SENSOR,
    val isSequenceLoopRunning: Boolean = false,
    val isControllerMenuVisible: Boolean = false,
    val isManualQrEntryVisible: Boolean = false,
    val manualQrText: String = "",
    val isControllerPermissionGranted: Boolean = true,
)

private enum class HorizontalRepeatDir {
    NONE,
    LEFT,
    RIGHT,
}

class GameConsoleViewModel(
    private val connectionRepository: SessionConnectionRepository,
    private val telemetryRepository: DeviceTelemetryRepository,
    private val cartridgeRepository: CartridgeRepository,
) : ViewModel() {

    private val localFlags = MutableStateFlow(LocalViewFlags())
    private var nextSequenceNumber: Long = 1L

    private var gravityJob: Job? = null
    private var horizontalRepeatJob: Job? = null
    private var softDropRepeatJob: Job? = null
    private var sequenceLoopJob: Job? = null

    private var activeHorizontalDir: HorizontalRepeatDir = HorizontalRepeatDir.NONE
    private var isSoftDropHeld: Boolean = false

    private var lastLeftStickSentX: Float = 0f
    private var lastLeftStickSentY: Float = 0f
    private var lastRightStickSentX: Float = 0f
    private var lastRightStickSentY: Float = 0f

    val uiState: StateFlow<GameConsoleUiState> = combine(
        localFlags,
        cartridgeRepository.tetrisCartridge.state,
        connectionRepository.connectionState,
        telemetryRepository.telemetry,
    ) { flags, tetris, connState, telemetry ->
        val stillConnectedAsController =
            connState is SessionConnectionState.Connected && connState.role == ConsoleRole.CONTROLLER

        GameConsoleUiState(
            tetrisState = tetris,
            activeOverlay = if (stillConnectedAsController) HandheldModalOverlay.PAUSE else flags.activeOverlay,
            isLightBackground = flags.isLightBackground,
            blockRenderStyle = flags.blockRenderStyle,
            orientationPreference = flags.orientationPreference,
            connectionState = connState,
            telemetry = telemetry,
            isSequenceLoopRunning = flags.isSequenceLoopRunning && stillConnectedAsController,
            isControllerMenuVisible = flags.isControllerMenuVisible && stillConnectedAsController,
            isManualQrEntryVisible = flags.isManualQrEntryVisible,
            manualQrText = flags.manualQrText,
            isControllerPermissionGranted = flags.isControllerPermissionGranted,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = GameConsoleUiState(
            tetrisState = cartridgeRepository.tetrisCartridge.state.value,
        ),
    )

    init {
        // 1. Route incoming wireless controller packets directly into Tetris & repeat loops
        viewModelScope.launch {
            connectionRepository.incomingInputs.collect { event ->
                handleIncomingWirelessEvent(event)
            }
        }

        // 2. React to connection state transitions (auto-close Host QR sheet once paired; lock controller on disconnect)
        viewModelScope.launch {
            connectionRepository.connectionState.collect { state ->
                if (state is SessionConnectionState.Connected && state.role == ConsoleRole.HOST_MONITOR) {
                    localFlags.update { current ->
                        if (current.activeOverlay == HandheldModalOverlay.HOST_QR) {
                            current.copy(activeOverlay = HandheldModalOverlay.PAUSE)
                        } else {
                            current
                        }
                    }
                }
                if (state !is SessionConnectionState.Connected) {
                    stopSequenceLoopInternal()
                    stopDirectionalRepeats()
                    localFlags.update { it.copy(isControllerMenuVisible = false) }
                }
            }
        }

        // 3. Fixed-interval Tetris gravity loop (runs only while PLAYING with no modal overlay open)
        viewModelScope.launch {
            combine(
                cartridgeRepository.tetrisCartridge.state,
                localFlags,
                connectionRepository.connectionState,
            ) { tetris, flags, conn ->
                val isDedicatedController =
                    conn is SessionConnectionState.Connected && conn.role == ConsoleRole.CONTROLLER
                val shouldRunGravity = tetris.phase == TetrisGamePhase.PLAYING &&
                    flags.activeOverlay == HandheldModalOverlay.NONE &&
                    !isDedicatedController
                Pair(shouldRunGravity, tetris.speedPreset.dropIntervalMillis)
            }.collect { pair ->
                val shouldRun = pair.first
                val intervalMs = pair.second
                if (shouldRun) {
                    startGravityLoopIfNeeded(intervalMs)
                } else {
                    stopGravityLoop()
                }
            }
        }
    }

    // region --- Start Menu & Game Lifecycle Actions ---

    fun onStartTetrisGame() {
        stopDirectionalRepeats()
        localFlags.update { it.copy(activeOverlay = HandheldModalOverlay.NONE, wasPlayingBeforeSettings = false) }
        cartridgeRepository.tetrisCartridge.startNewGame()
    }

    fun onCycleFallingSpeed() {
        cartridgeRepository.tetrisCartridge.cycleSpeedPreset()
    }

    fun onSelectFallingSpeed(preset: TetrisSpeedPreset) {
        cartridgeRepository.tetrisCartridge.setSpeedPreset(preset)
    }

    fun onOpenPauseMenu() {
        stopDirectionalRepeats()
        val phase = cartridgeRepository.tetrisCartridge.state.value.phase
        if (phase == TetrisGamePhase.PLAYING) {
            cartridgeRepository.tetrisCartridge.pauseGame()
        }
        localFlags.update {
            it.copy(
                activeOverlay = HandheldModalOverlay.PAUSE,
                wasPlayingBeforeSettings = false,
            )
        }
    }

    fun onResumeFromPause() {
        localFlags.update { it.copy(activeOverlay = HandheldModalOverlay.NONE) }
        if (cartridgeRepository.tetrisCartridge.state.value.phase == TetrisGamePhase.PAUSED) {
            cartridgeRepository.tetrisCartridge.resumeGame()
        }
    }

    fun onRestartTetrisGame() {
        stopDirectionalRepeats()
        localFlags.update { it.copy(activeOverlay = HandheldModalOverlay.NONE, wasPlayingBeforeSettings = false) }
        cartridgeRepository.tetrisCartridge.startNewGame()
    }

    fun onQuitGameToStartMenu() {
        stopDirectionalRepeats()
        localFlags.update { it.copy(activeOverlay = HandheldModalOverlay.NONE, wasPlayingBeforeSettings = false) }
        cartridgeRepository.tetrisCartridge.quitToStartMenu()
    }

    // endregion

    // region --- Settings, Light/Dark Theme & Orientation ---

    fun onOpenSettingsMenu() {
        stopDirectionalRepeats()
        val currentPhase = cartridgeRepository.tetrisCartridge.state.value.phase
        val wasPlaying = currentPhase == TetrisGamePhase.PLAYING
        if (wasPlaying) {
            cartridgeRepository.tetrisCartridge.pauseGame()
        }
        localFlags.update {
            it.copy(
                activeOverlay = HandheldModalOverlay.SETTINGS,
                wasPlayingBeforeSettings = wasPlaying,
            )
        }
    }

    fun onCloseSettingsMenu() {
        val shouldResume = localFlags.value.wasPlayingBeforeSettings
        localFlags.update {
            it.copy(
                activeOverlay = HandheldModalOverlay.NONE,
                wasPlayingBeforeSettings = false,
            )
        }
        if (shouldResume && cartridgeRepository.tetrisCartridge.state.value.phase == TetrisGamePhase.PAUSED) {
            cartridgeRepository.tetrisCartridge.resumeGame()
        }
    }

    fun onToggleLightDarkMode() {
        localFlags.update { it.copy(isLightBackground = !it.isLightBackground) }
    }

    fun onToggleBlockRenderStyle() {
        localFlags.update { current ->
            val next = when (current.blockRenderStyle) {
                TetrisBlockRenderStyle.EMOJI_BEVEL -> TetrisBlockRenderStyle.EMOJI_GLYPH
                TetrisBlockRenderStyle.EMOJI_GLYPH -> TetrisBlockRenderStyle.EMOJI_BEVEL
            }
            current.copy(blockRenderStyle = next)
        }
    }

    fun onToggleOrientation(currentlyLandscape: Boolean) {
        val target = if (currentlyLandscape) {
            ScreenOrientationPreference.PORTRAIT
        } else {
            ScreenOrientationPreference.LANDSCAPE
        }
        localFlags.update { it.copy(orientationPreference = target) }
    }

    // endregion

    // region --- Local On-Screen Handheld Controls (When Wireless Controller Not Connected) ---

    fun onLocalButtonPressed(controlId: ControllerControlId) {
        if (localFlags.value.activeOverlay != HandheldModalOverlay.NONE) return
        telemetryRepository.triggerHapticTap()
        val event = ControllerInputEvent(
            sequenceNumber = nextSequenceNumber++,
            controlId = controlId,
            action = InputActionType.PRESS,
        )
        cartridgeRepository.dispatchInput(event)
    }

    fun onLocalButtonReleased(controlId: ControllerControlId) {
        // Discrete buttons act on press; release is a no-op for local buttons unless directional
        if (controlId == ControllerControlId.DPAD_LEFT || controlId == ControllerControlId.DPAD_RIGHT) {
            updateHorizontalRepeat(HorizontalRepeatDir.NONE)
        } else if (controlId == ControllerControlId.DPAD_DOWN) {
            updateSoftDropRepeat(false)
        }
    }

    fun onLocalStickMoved(controlId: ControllerControlId, axisX: Float, axisY: Float) {
        if (controlId != ControllerControlId.LEFT_STICK) return
        if (localFlags.value.activeOverlay != HandheldModalOverlay.NONE) {
            stopDirectionalRepeats()
            return
        }
        applyStickAxesToTetris(axisX, axisY)
    }

    fun onLocalStickReleased(controlId: ControllerControlId) {
        if (controlId == ControllerControlId.LEFT_STICK) {
            stopDirectionalRepeats()
        }
    }

    // endregion

    // region --- Pause-Only Virtual Controller Pairing Flow ---

    /**
     * Invoked EXCLUSIVELY from the Connect Virtual Controller button inside the Pause overlay.
     */
    fun onOpenControllerPairingFromPause() {
        if (localFlags.value.activeOverlay != HandheldModalOverlay.PAUSE) return
        stopDirectionalRepeats()
        localFlags.update { it.copy(activeOverlay = HandheldModalOverlay.PAIRING_HUB) }
    }

    fun onBackFromPairingToPause() {
        val conn = connectionRepository.connectionState.value
        val shouldDisconnectPending = conn is SessionConnectionState.StartingHotspot ||
            conn is SessionConnectionState.AwaitingControllerQrScan ||
            conn is SessionConnectionState.ConnectingToHost ||
            conn is SessionConnectionState.Failed
        if (shouldDisconnectPending) {
            viewModelScope.launch {
                connectionRepository.disconnect()
            }
        }
        localFlags.update {
            it.copy(
                activeOverlay = HandheldModalOverlay.PAUSE,
                isManualQrEntryVisible = false,
                manualQrText = "",
            )
        }
    }

    fun onHostRoleRequestedFromPause(permissionsGranted: Boolean) {
        val currentOverlay = localFlags.value.activeOverlay
        if (currentOverlay != HandheldModalOverlay.PAIRING_HUB &&
            currentOverlay != HandheldModalOverlay.HOST_QR &&
            currentOverlay != HandheldModalOverlay.PAUSE
        ) {
            return
        }
        localFlags.update { it.copy(activeOverlay = HandheldModalOverlay.HOST_QR) }
        viewModelScope.launch {
            connectionRepository.startHostSession(cartridgeRepository.activeControllerSpec)
        }
    }

    fun onControllerRoleRequestedFromPause(permissionsGranted: Boolean) {
        val currentOverlay = localFlags.value.activeOverlay
        if (currentOverlay != HandheldModalOverlay.PAIRING_HUB &&
            currentOverlay != HandheldModalOverlay.CONTROLLER_SCANNER &&
            currentOverlay != HandheldModalOverlay.PAUSE
        ) {
            return
        }
        localFlags.update {
            it.copy(
                activeOverlay = HandheldModalOverlay.CONTROLLER_SCANNER,
                isManualQrEntryVisible = false,
                manualQrText = "",
                isControllerPermissionGranted = permissionsGranted,
            )
        }
        if (!permissionsGranted) {
            viewModelScope.launch {
                connectionRepository.disconnect()
            }
        }
    }

    fun onQrCodeScanned(rawQrContent: String) {
        if (localFlags.value.activeOverlay != HandheldModalOverlay.CONTROLLER_SCANNER) return
        val currentConn = connectionRepository.connectionState.value
        if (currentConn is SessionConnectionState.ConnectingToHost ||
            currentConn is SessionConnectionState.Connected
        ) {
            return
        }
        viewModelScope.launch {
            connectionRepository.connectAsController(rawQrContent)
        }
    }

    fun onToggleManualQrEntry() {
        localFlags.update { it.copy(isManualQrEntryVisible = !it.isManualQrEntryVisible) }
    }

    fun onManualQrTextChanged(newValue: String) {
        localFlags.update { it.copy(manualQrText = newValue) }
    }

    fun onSubmitManualQr() {
        val raw = localFlags.value.manualQrText.trim()
        if (raw.isNotEmpty()) {
            onQrCodeScanned(raw)
        }
    }

    fun onRetryPairingAction() {
        val overlay = localFlags.value.activeOverlay
        viewModelScope.launch {
            connectionRepository.disconnect()
            if (overlay == HandheldModalOverlay.HOST_QR) {
                connectionRepository.startHostSession(cartridgeRepository.activeControllerSpec)
            }
        }
    }

    fun onDisconnectWirelessSession() {
        stopSequenceLoopInternal()
        stopDirectionalRepeats()
        localFlags.update {
            it.copy(
                activeOverlay = HandheldModalOverlay.PAUSE,
                isControllerMenuVisible = false,
            )
        }
        viewModelScope.launch {
            connectionRepository.disconnect()
        }
    }

    // endregion

    // region --- Dedicated Wireless Virtual Controller Pad Outgoing Events ---

    fun onWirelessPadControlPressed(controlId: ControllerControlId) {
        val conn = connectionRepository.connectionState.value as? SessionConnectionState.Connected ?: return
        if (conn.role != ConsoleRole.CONTROLLER) return

        if (conn.activeSpec.hapticOnPress) {
            telemetryRepository.triggerHapticTap()
        }

        when (controlId) {
            ControllerControlId.SYSTEM_SEQUENCE -> {
                toggleSequenceLoop()
                return
            }
            ControllerControlId.SYSTEM_IP_INFO -> {
                localFlags.update { it.copy(isControllerMenuVisible = true) }
                return
            }
            ControllerControlId.SYSTEM_SELECT -> {
                localFlags.update { it.copy(isControllerMenuVisible = true) }
                return
            }
            else -> Unit
        }

        sendWirelessEventAsync(
            controlId = controlId,
            action = InputActionType.PRESS,
        )
    }

    fun onWirelessPadControlReleased(controlId: ControllerControlId) {
        val conn = connectionRepository.connectionState.value as? SessionConnectionState.Connected ?: return
        if (conn.role != ConsoleRole.CONTROLLER) return
        if (controlId == ControllerControlId.SYSTEM_SEQUENCE ||
            controlId == ControllerControlId.SYSTEM_IP_INFO ||
            controlId == ControllerControlId.SYSTEM_SELECT
        ) {
            return
        }

        sendWirelessEventAsync(
            controlId = controlId,
            action = InputActionType.RELEASE,
        )
    }

    fun onWirelessPadStickMoved(controlId: ControllerControlId, axisX: Float, axisY: Float) {
        val conn = connectionRepository.connectionState.value as? SessionConnectionState.Connected ?: return
        if (conn.role != ConsoleRole.CONTROLLER) return

        val clampedX = axisX.coerceIn(-1f, 1f)
        val clampedY = axisY.coerceIn(-1f, 1f)

        val isLeft = controlId == ControllerControlId.LEFT_STICK
        val prevX = if (isLeft) lastLeftStickSentX else lastRightStickSentX
        val prevY = if (isLeft) lastLeftStickSentY else lastRightStickSentY

        if (abs(clampedX - prevX) < 0.04f && abs(clampedY - prevY) < 0.04f) {
            return
        }
        if (isLeft) {
            lastLeftStickSentX = clampedX
            lastLeftStickSentY = clampedY
        } else {
            lastRightStickSentX = clampedX
            lastRightStickSentY = clampedY
        }

        sendWirelessEventAsync(
            controlId = controlId,
            action = InputActionType.MOVE,
            axisX = clampedX,
            axisY = clampedY,
        )
    }

    fun onWirelessPadStickReleased(controlId: ControllerControlId) {
        val isLeft = controlId == ControllerControlId.LEFT_STICK
        if (isLeft) {
            lastLeftStickSentX = 0f
            lastLeftStickSentY = 0f
        } else {
            lastRightStickSentX = 0f
            lastRightStickSentY = 0f
        }

        val conn = connectionRepository.connectionState.value as? SessionConnectionState.Connected ?: return
        if (conn.role != ConsoleRole.CONTROLLER) return

        sendWirelessEventAsync(
            controlId = controlId,
            action = InputActionType.RELEASE,
            axisX = 0f,
            axisY = 0f,
        )
    }

    fun toggleSequenceLoop() {
        if (sequenceLoopJob?.isActive == true) {
            stopSequenceLoopInternal()
        } else {
            startSequenceLoopInternal()
        }
    }

    fun onDismissControllerMenu() {
        localFlags.update { it.copy(isControllerMenuVisible = false) }
    }

    // endregion

    // region --- Internal Gravity, Wireless Receiver & DAS/ARR Repeaters ---

    private fun handleIncomingWirelessEvent(event: ControllerInputEvent) {
        // Remote Menu button toggles Pause / Resume on the Host Monitor
        if (event.controlId == ControllerControlId.SYSTEM_MENU && event.action == InputActionType.PRESS) {
            val overlay = localFlags.value.activeOverlay
            if (overlay == HandheldModalOverlay.PAUSE) {
                onResumeFromPause()
            } else if (overlay == HandheldModalOverlay.NONE) {
                onOpenPauseMenu()
            }
            return
        }

        if (localFlags.value.activeOverlay != HandheldModalOverlay.NONE) {
            stopDirectionalRepeats()
            return
        }

        when (event.controlId) {
            ControllerControlId.LEFT_STICK -> {
                if (event.action == InputActionType.RELEASE) {
                    stopDirectionalRepeats()
                } else if (event.action == InputActionType.MOVE) {
                    applyStickAxesToTetris(event.axisX, event.axisY)
                }
            }

            ControllerControlId.DPAD_LEFT -> {
                if (event.action == InputActionType.PRESS || event.action == InputActionType.SEQUENCE_STEP) {
                    if (event.action == InputActionType.SEQUENCE_STEP) {
                        cartridgeRepository.tetrisCartridge.moveLeft()
                    } else {
                        updateHorizontalRepeat(HorizontalRepeatDir.LEFT)
                    }
                } else if (event.action == InputActionType.RELEASE && activeHorizontalDir == HorizontalRepeatDir.LEFT) {
                    updateHorizontalRepeat(HorizontalRepeatDir.NONE)
                }
            }

            ControllerControlId.DPAD_RIGHT -> {
                if (event.action == InputActionType.PRESS || event.action == InputActionType.SEQUENCE_STEP) {
                    if (event.action == InputActionType.SEQUENCE_STEP) {
                        cartridgeRepository.tetrisCartridge.moveRight()
                    } else {
                        updateHorizontalRepeat(HorizontalRepeatDir.RIGHT)
                    }
                } else if (event.action == InputActionType.RELEASE && activeHorizontalDir == HorizontalRepeatDir.RIGHT) {
                    updateHorizontalRepeat(HorizontalRepeatDir.NONE)
                }
            }

            ControllerControlId.DPAD_DOWN -> {
                if (event.action == InputActionType.PRESS || event.action == InputActionType.SEQUENCE_STEP) {
                    if (event.action == InputActionType.SEQUENCE_STEP) {
                        cartridgeRepository.tetrisCartridge.softDrop()
                    } else {
                        updateSoftDropRepeat(true)
                    }
                } else if (event.action == InputActionType.RELEASE) {
                    updateSoftDropRepeat(false)
                }
            }

            ControllerControlId.DPAD_UP -> {
                // Explicitly mapped to NONE
            }

            else -> {
                val normalized = if (event.action == InputActionType.SEQUENCE_STEP) {
                    event.copy(action = InputActionType.PRESS)
                } else {
                    event
                }
                cartridgeRepository.dispatchInput(normalized)
            }
        }
    }

    private fun applyStickAxesToTetris(axisX: Float, axisY: Float) {
        // Up on joystick is explicitly mapped to NONE.
        // Horizontal threshold
        val targetHoriz = when {
            axisX <= -STICK_HORIZONTAL_THRESHOLD -> HorizontalRepeatDir.LEFT
            axisX >= STICK_HORIZONTAL_THRESHOLD -> HorizontalRepeatDir.RIGHT
            else -> HorizontalRepeatDir.NONE
        }
        updateHorizontalRepeat(targetHoriz)

        // Downward soft drop threshold (only when clearly pushing downward)
        val wantSoftDrop = axisY >= STICK_DOWN_THRESHOLD && abs(axisY) >= abs(axisX) * 0.72f
        updateSoftDropRepeat(wantSoftDrop)
    }

    private fun updateHorizontalRepeat(target: HorizontalRepeatDir) {
        if (target == activeHorizontalDir) return
        activeHorizontalDir = target
        horizontalRepeatJob?.cancel()
        horizontalRepeatJob = null

        if (target == HorizontalRepeatDir.NONE) return

        // Immediate initial step
        stepHorizontal(target)

        horizontalRepeatJob = viewModelScope.launch {
            delay(DAS_INITIAL_DELAY_MS)
            while (isActive && activeHorizontalDir == target) {
                stepHorizontal(target)
                delay(ARR_REPEAT_INTERVAL_MS)
            }
        }
    }

    private fun stepHorizontal(dir: HorizontalRepeatDir) {
        when (dir) {
            HorizontalRepeatDir.LEFT -> cartridgeRepository.tetrisCartridge.moveLeft()
            HorizontalRepeatDir.RIGHT -> cartridgeRepository.tetrisCartridge.moveRight()
            HorizontalRepeatDir.NONE -> Unit
        }
    }

    private fun updateSoftDropRepeat(engaged: Boolean) {
        if (engaged == isSoftDropHeld) return
        isSoftDropHeld = engaged
        softDropRepeatJob?.cancel()
        softDropRepeatJob = null

        if (!engaged) return

        cartridgeRepository.tetrisCartridge.softDrop()
        softDropRepeatJob = viewModelScope.launch {
            delay(SOFT_DROP_REPEAT_INTERVAL_MS)
            while (isActive && isSoftDropHeld) {
                cartridgeRepository.tetrisCartridge.softDrop()
                delay(SOFT_DROP_REPEAT_INTERVAL_MS)
            }
        }
    }

    private fun stopDirectionalRepeats() {
        activeHorizontalDir = HorizontalRepeatDir.NONE
        isSoftDropHeld = false
        horizontalRepeatJob?.cancel()
        horizontalRepeatJob = null
        softDropRepeatJob?.cancel()
        softDropRepeatJob = null
    }

    private var activeGravityIntervalMs: Long = -1L

    private fun startGravityLoopIfNeeded(intervalMillis: Long) {
        if (gravityJob?.isActive == true && activeGravityIntervalMs == intervalMillis) {
            return
        }
        gravityJob?.cancel()
        activeGravityIntervalMs = intervalMillis
        gravityJob = viewModelScope.launch {
            while (isActive) {
                delay(intervalMillis)
                cartridgeRepository.tetrisCartridge.stepGravityTick()
            }
        }
    }

    private fun stopGravityLoop() {
        gravityJob?.cancel()
        gravityJob = null
        activeGravityIntervalMs = -1L
    }

    private fun startSequenceLoopInternal() {
        val conn = connectionRepository.connectionState.value as? SessionConnectionState.Connected ?: return
        if (conn.role != ConsoleRole.CONTROLLER) return

        sequenceLoopJob?.cancel()
        localFlags.update { it.copy(isSequenceLoopRunning = true) }

        sequenceLoopJob = viewModelScope.launch {
            val templates = DiagnosticSequenceCatalog.DEFAULT_LOOP_SEQUENCE
            var index = 0
            while (isActive) {
                val activeConn = connectionRepository.connectionState.value
                if (activeConn !is SessionConnectionState.Connected || activeConn.role != ConsoleRole.CONTROLLER) {
                    break
                }
                val step = templates[index % templates.size]
                val event = ControllerInputEvent(
                    sequenceNumber = nextSequenceNumber++,
                    controlId = step.controlId,
                    action = step.action,
                    axisX = step.axisX,
                    axisY = step.axisY,
                    payloadTag = step.label,
                )
                val delivered = connectionRepository.sendControllerInput(event)
                if (!delivered) break
                index++
                delay(320L)
            }
            localFlags.update { it.copy(isSequenceLoopRunning = false) }
        }
    }

    private fun stopSequenceLoopInternal() {
        sequenceLoopJob?.cancel()
        sequenceLoopJob = null
        localFlags.update { it.copy(isSequenceLoopRunning = false) }
    }

    private fun sendWirelessEventAsync(
        controlId: ControllerControlId,
        action: InputActionType,
        axisX: Float = 0f,
        axisY: Float = 0f,
        payloadTag: String = "",
    ) {
        val seq = nextSequenceNumber++
        val event = ControllerInputEvent(
            sequenceNumber = seq,
            controlId = controlId,
            action = action,
            axisX = axisX,
            axisY = axisY,
            payloadTag = payloadTag,
        )
        viewModelScope.launch {
            connectionRepository.sendControllerInput(event)
        }
    }

    override fun onCleared() {
        stopGravityLoop()
        stopDirectionalRepeats()
        stopSequenceLoopInternal()
        super.onCleared()
    }

    companion object {
        private const val STICK_HORIZONTAL_THRESHOLD = 0.36f
        private const val STICK_DOWN_THRESHOLD = 0.42f
        private const val DAS_INITIAL_DELAY_MS = 175L
        private const val ARR_REPEAT_INTERVAL_MS = 60L
        private const val SOFT_DROP_REPEAT_INTERVAL_MS = 55L
    }
}
