package com.infinovus.gameds.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.data.model.ConsoleRole
import com.infinovus.gameds.data.model.SessionConnectionState
import com.infinovus.gameds.data.repository.DeviceTelemetry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class ScreenOrientationPreference {
    AUTO_SENSOR,
    PORTRAIT,
    LANDSCAPE,
}

interface PlatformNetworkDriver {
    val connectionState: StateFlow<SessionConnectionState>
    val incomingInputs: Flow<ControllerInputEvent>

    suspend fun startHostSession(activeSpec: ControllerSpec)

    suspend fun connectAsController(rawQrContent: String)

    suspend fun sendControllerInput(event: ControllerInputEvent): Boolean

    suspend fun disconnect()
}

interface PlatformTelemetryDriver {
    val telemetry: Flow<DeviceTelemetry>

    fun triggerHapticTap()
}

expect fun createPlatformNetworkDriver(): PlatformNetworkDriver

expect fun createPlatformTelemetryDriver(): PlatformTelemetryDriver

expect val isCameraQrScannerSupported: Boolean

@Composable
expect fun rememberRolePermissionLauncher(
    role: ConsoleRole,
    onResult: (granted: Boolean) -> Unit,
): () -> Unit

@Composable
expect fun PlatformQrCameraScanner(
    modifier: Modifier = Modifier,
    onQrCodeDetected: (String) -> Unit,
)

@Composable
expect fun PlatformKeepScreenOn(enabled: Boolean)

@Composable
expect fun PlatformOrientationController(preference: ScreenOrientationPreference)

@Composable
expect fun PlatformSystemBarAppearance(isLightBackground: Boolean)
