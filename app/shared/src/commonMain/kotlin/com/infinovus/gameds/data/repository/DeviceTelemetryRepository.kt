package com.infinovus.gameds.data.repository

import com.infinovus.gameds.platform.PlatformTelemetryDriver
import kotlinx.coroutines.flow.Flow

data class DeviceTelemetry(
    val formattedTime24h: String = "00:00",
    val batteryPercent: Int = 100,
    val localIpAddress: String = "",
)

interface DeviceTelemetryRepository {
    val telemetry: Flow<DeviceTelemetry>

    fun triggerHapticTap()
}

class DefaultDeviceTelemetryRepository(
    private val telemetryDriver: PlatformTelemetryDriver,
) : DeviceTelemetryRepository {

    override val telemetry: Flow<DeviceTelemetry>
        get() = telemetryDriver.telemetry

    override fun triggerHapticTap() {
        telemetryDriver.triggerHapticTap()
    }
}
