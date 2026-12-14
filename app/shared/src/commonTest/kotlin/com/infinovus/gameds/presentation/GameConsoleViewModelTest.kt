package com.infinovus.gameds.presentation

import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.core.model.InputActionType
import com.infinovus.gameds.core.tetris.TetrisGamePhase
import com.infinovus.gameds.core.tetris.TetrisSpeedPreset
import com.infinovus.gameds.core.tetris.TetrisState
import com.infinovus.gameds.data.model.ClientConnectPhase
import com.infinovus.gameds.data.model.ConnectionFailureReason
import com.infinovus.gameds.data.model.ConsoleRole
import com.infinovus.gameds.data.model.SessionConnectionState
import com.infinovus.gameds.data.repository.DefaultCartridgeRepository
import com.infinovus.gameds.data.repository.DeviceTelemetry
import com.infinovus.gameds.data.repository.DeviceTelemetryRepository
import com.infinovus.gameds.data.repository.SessionConnectionRepository
import com.infinovus.gameds.platform.ScreenOrientationPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GameConsoleViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun appLaunchesOnHandheldStartMenuAndGatesVirtualControllerBehindPausePage() = runTest {
        val fakeConnection = FakeSessionConnectionRepository()
        val fakeTelemetry = FakeDeviceTelemetryRepository()
        val cartridgeRepo = DefaultCartridgeRepository()

        val viewModel = GameConsoleViewModel(fakeConnection, fakeTelemetry, cartridgeRepo)
        val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }

        // 1. App opens directly on Handheld Console Start Menu with 18x10 Tetris grid dimensions
        runCurrent()
        assertEquals(ConsoleScreenRoute.HANDHELD_CONSOLE, viewModel.uiState.value.currentRoute)
        assertEquals(TetrisGamePhase.START_MENU, viewModel.uiState.value.tetrisState.phase)
        assertEquals(18, viewModel.uiState.value.tetrisState.rows)
        assertEquals(10, viewModel.uiState.value.tetrisState.cols)
        assertEquals(HandheldModalOverlay.NONE, viewModel.uiState.value.activeOverlay)

        // 2. Attempting to open Virtual Controller pairing outside Pause is strictly ignored
        viewModel.onOpenControllerPairingFromPause()
        viewModel.onControllerRoleRequestedFromPause(permissionsGranted = true)
        runCurrent()
        assertEquals(HandheldModalOverlay.NONE, viewModel.uiState.value.activeOverlay)
        assertEquals(ConsoleScreenRoute.HANDHELD_CONSOLE, viewModel.uiState.value.currentRoute)

        // 3. Start game -> Open Pause Menu -> Open Virtual Controller Pairing Hub -> Open QR Scanner
        viewModel.onStartTetrisGame()
        runCurrent()
        assertEquals(TetrisGamePhase.PLAYING, viewModel.uiState.value.tetrisState.phase)

        viewModel.onOpenPauseMenu()
        runCurrent()
        assertEquals(TetrisGamePhase.PAUSED, viewModel.uiState.value.tetrisState.phase)
        assertEquals(HandheldModalOverlay.PAUSE, viewModel.uiState.value.activeOverlay)

        viewModel.onOpenControllerPairingFromPause()
        runCurrent()
        assertEquals(HandheldModalOverlay.PAIRING_HUB, viewModel.uiState.value.activeOverlay)

        viewModel.onControllerRoleRequestedFromPause(permissionsGranted = true)
        runCurrent()
        assertEquals(HandheldModalOverlay.CONTROLLER_SCANNER, viewModel.uiState.value.activeOverlay)
        assertEquals(ConsoleScreenRoute.HANDHELD_CONSOLE, viewModel.uiState.value.currentRoute)

        // Pressing wireless controller buttons while unconnected sends nothing
        viewModel.onWirelessPadControlPressed(ControllerControlId.BTN_A)
        runCurrent()
        assertTrue(fakeConnection.sentEvents.isEmpty())

        // While associating Wi-Fi / handshaking, Virtual Controller screen stays locked
        fakeConnection.mutableState.value = SessionConnectionState.ConnectingToHost(
            hostSsid = "AndroidShare_1234",
            phase = ClientConnectPhase.ASSOCIATING_WIFI,
        )
        runCurrent()
        assertEquals(ConsoleScreenRoute.HANDHELD_CONSOLE, viewModel.uiState.value.currentRoute)

        // 4. Once Connected as CONTROLLER, dedicated Virtual Controller screen unlocks
        fakeConnection.mutableState.value = SessionConnectionState.Connected(
            role = ConsoleRole.CONTROLLER,
            hostIp = "10.103.206.119",
            port = 40123,
            peerName = "Host Phone",
            activeSpec = ControllerSpec.DEFAULT_FULL_PAD,
        )
        runCurrent()
        assertEquals(ConsoleScreenRoute.CONTROLLER_ACTIVE_PAD, viewModel.uiState.value.currentRoute)

        // Button press transmits packet and triggers haptic tap
        viewModel.onWirelessPadControlPressed(ControllerControlId.BTN_A)
        runCurrent()
        assertEquals(1, fakeConnection.sentEvents.size)
        assertEquals(ControllerControlId.BTN_A, fakeConnection.sentEvents.first().controlId)
        assertEquals(InputActionType.PRESS, fakeConnection.sentEvents.first().action)
        assertEquals(1, fakeTelemetry.hapticCount)

        // Predefined sequence loop transmits sequential string tags
        viewModel.toggleSequenceLoop()
        advanceTimeBy(700L)
        assertTrue(fakeConnection.sentEvents.any { it.payloadTag.startsWith("SEQ_01::") })
        assertTrue(fakeConnection.sentEvents.any { it.payloadTag.startsWith("SEQ_02::") })

        // 5. Disconnection immediately revokes Virtual Controller screen back to Handheld Console
        fakeConnection.mutableState.value = SessionConnectionState.Failed(
            role = ConsoleRole.CONTROLLER,
            reason = ConnectionFailureReason.PEER_DISCONNECTED,
        )
        runCurrent()
        assertEquals(ConsoleScreenRoute.HANDHELD_CONSOLE, viewModel.uiState.value.currentRoute)
        assertFalse(viewModel.uiState.value.isSequenceLoopRunning)

        viewModel.onQuitGameToStartMenu()
        runCurrent()
        collectorJob.cancel()
    }

    @Test
    fun orientationAndLightDarkTogglesPreserveTetrisGameStateAndHonorControlMappings() = runTest {
        val fakeConnection = FakeSessionConnectionRepository()
        val fakeTelemetry = FakeDeviceTelemetryRepository()
        val cartridgeRepo = DefaultCartridgeRepository()

        val viewModel = GameConsoleViewModel(fakeConnection, fakeTelemetry, cartridgeRepo)
        val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }

        // Select Fast predefined speed before starting game
        viewModel.onSelectFallingSpeed(TetrisSpeedPreset.FAST)
        viewModel.onStartTetrisGame()
        runCurrent()

        val initialPiece = viewModel.uiState.value.tetrisState.activePiece
        assertNotNull(initialPiece)

        // Joystick UP is explicitly mapped to NONE (must not move or rotate piece)
        viewModel.onLocalStickMoved(ControllerControlId.LEFT_STICK, axisX = 0f, axisY = -0.95f)
        runCurrent()
        assertEquals(initialPiece, viewModel.uiState.value.tetrisState.activePiece)
        viewModel.onLocalStickReleased(ControllerControlId.LEFT_STICK)

        // Joystick DOWN performs soft drop (+1 row, +1 score)
        viewModel.onLocalStickMoved(ControllerControlId.LEFT_STICK, axisX = 0f, axisY = 0.85f)
        runCurrent()
        viewModel.onLocalStickReleased(ControllerControlId.LEFT_STICK)
        assertEquals(initialPiece.originRow + 1, viewModel.uiState.value.tetrisState.activePiece?.originRow)
        assertEquals(1, viewModel.uiState.value.tetrisState.score)

        // Landscape L1 rotates anti-clockwise (rotation 3), R1 rotates clockwise (back to 0)
        viewModel.onLocalButtonPressed(ControllerControlId.SHOULDER_L1)
        runCurrent()
        if (initialPiece.type.name != "O") {
            assertEquals(3, viewModel.uiState.value.tetrisState.activePiece?.rotation)
        }
        viewModel.onLocalButtonPressed(ControllerControlId.SHOULDER_R1)
        runCurrent()
        assertEquals(0, viewModel.uiState.value.tetrisState.activePiece?.rotation)

        // B caches piece into Hold
        viewModel.onLocalButtonPressed(ControllerControlId.BTN_B)
        runCurrent()
        assertEquals(initialPiece.type, viewModel.uiState.value.tetrisState.holdPiece)

        val snapshotBeforeToggles: TetrisState = viewModel.uiState.value.tetrisState

        // Switch orientation Portrait -> Landscape -> Portrait and toggle Light/Dark mode
        viewModel.onToggleOrientation(currentlyLandscape = false)
        viewModel.onToggleLightDarkMode()
        runCurrent()
        assertEquals(ScreenOrientationPreference.LANDSCAPE, viewModel.uiState.value.orientationPreference)
        assertTrue(viewModel.uiState.value.isLightBackground)
        assertEquals(snapshotBeforeToggles, viewModel.uiState.value.tetrisState)

        viewModel.onToggleOrientation(currentlyLandscape = true)
        runCurrent()
        assertEquals(ScreenOrientationPreference.PORTRAIT, viewModel.uiState.value.orientationPreference)
        assertEquals(snapshotBeforeToggles, viewModel.uiState.value.tetrisState)

        viewModel.onQuitGameToStartMenu()
        runCurrent()
        collectorJob.cancel()
    }
}

private class FakeSessionConnectionRepository : SessionConnectionRepository {
    val mutableState = MutableStateFlow<SessionConnectionState>(SessionConnectionState.Idle)
    val incomingFlow = MutableSharedFlow<ControllerInputEvent>()
    val sentEvents = mutableListOf<ControllerInputEvent>()

    override val connectionState: StateFlow<SessionConnectionState> = mutableState
    override val incomingInputs: Flow<ControllerInputEvent> = incomingFlow

    override suspend fun startHostSession(activeSpec: ControllerSpec) {
        mutableState.value = SessionConnectionState.StartingHotspot
    }

    override suspend fun connectAsController(rawQrContent: String) {
        mutableState.value = SessionConnectionState.ConnectingToHost("TestSSID", ClientConnectPhase.HANDSHAKING)
    }

    override suspend fun sendControllerInput(event: ControllerInputEvent): Boolean {
        sentEvents.add(event)
        return true
    }

    override suspend fun disconnect() {
        mutableState.value = SessionConnectionState.Idle
    }
}

private class FakeDeviceTelemetryRepository : DeviceTelemetryRepository {
    var hapticCount: Int = 0
    override val telemetry: Flow<DeviceTelemetry> = flowOf(
        DeviceTelemetry(formattedTime24h = "05:15", batteryPercent = 58, localIpAddress = "10.103.206.119")
    )

    override fun triggerHapticTap() {
        hapticCount++
    }
}
