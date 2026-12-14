package com.infinovus.gameds.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.data.model.ConnectionFailureReason
import com.infinovus.gameds.data.model.ConsoleRole
import com.infinovus.gameds.data.model.SessionConnectionState
import com.infinovus.gameds.data.repository.DeviceTelemetry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

actual fun createPlatformNetworkDriver(): PlatformNetworkDriver = UnsupportedHotspotNetworkDriver()

actual fun createPlatformTelemetryDriver(): PlatformTelemetryDriver = StaticTelemetryDriver()

actual val isCameraQrScannerSupported: Boolean = false

@Composable
actual fun rememberRolePermissionLauncher(
    role: ConsoleRole,
    onResult: (granted: Boolean) -> Unit,
): () -> Unit = { onResult(true) }

@Composable
actual fun PlatformQrCameraScanner(
    modifier: Modifier,
    onQrCodeDetected: (String) -> Unit,
) = Unit

@Composable
actual fun PlatformKeepScreenOn(enabled: Boolean) = Unit

@Composable
actual fun PlatformOrientationController(preference: ScreenOrientationPreference) = Unit

@Composable
actual fun PlatformSystemBarAppearance(isLightBackground: Boolean) = Unit

private class UnsupportedHotspotNetworkDriver : PlatformNetworkDriver {
    private val _state = MutableStateFlow<SessionConnectionState>(SessionConnectionState.Idle)
    override val connectionState: StateFlow<SessionConnectionState> = _state.asStateFlow()
    override val incomingInputs: Flow<ControllerInputEvent> = emptyFlow()

    override suspend fun startHostSession(activeSpec: ControllerSpec) {
        _state.value = SessionConnectionState.Failed(
            role = ConsoleRole.HOST_MONITOR,
            reason = ConnectionFailureReason.UNSUPPORTED_PLATFORM,
        )
    }

    override suspend fun connectAsController(rawQrContent: String) {
        _state.value = SessionConnectionState.Failed(
            role = ConsoleRole.CONTROLLER,
            reason = ConnectionFailureReason.UNSUPPORTED_PLATFORM,
        )
    }

    override suspend fun sendControllerInput(event: ControllerInputEvent): Boolean = false

    override suspend fun disconnect() {
        _state.value = SessionConnectionState.Idle
    }
}

private class StaticTelemetryDriver : PlatformTelemetryDriver {
    override val telemetry: Flow<DeviceTelemetry> = flowOf(DeviceTelemetry())
    override fun triggerHapticTap() = Unit
}
