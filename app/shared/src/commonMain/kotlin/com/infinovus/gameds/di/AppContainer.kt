package com.infinovus.gameds.di

import com.infinovus.gameds.data.repository.CartridgeRepository
import com.infinovus.gameds.data.repository.DefaultCartridgeRepository
import com.infinovus.gameds.data.repository.DefaultDeviceTelemetryRepository
import com.infinovus.gameds.data.repository.DefaultSessionConnectionRepository
import com.infinovus.gameds.data.repository.DeviceTelemetryRepository
import com.infinovus.gameds.data.repository.SessionConnectionRepository
import com.infinovus.gameds.platform.createPlatformNetworkDriver
import com.infinovus.gameds.platform.createPlatformTelemetryDriver

interface AppContainer {
    val sessionConnectionRepository: SessionConnectionRepository
    val deviceTelemetryRepository: DeviceTelemetryRepository
    val cartridgeRepository: CartridgeRepository
}

class DefaultAppContainer : AppContainer {
    override val sessionConnectionRepository: SessionConnectionRepository by lazy {
        DefaultSessionConnectionRepository(createPlatformNetworkDriver())
    }

    override val deviceTelemetryRepository: DeviceTelemetryRepository by lazy {
        DefaultDeviceTelemetryRepository(createPlatformTelemetryDriver())
    }

    override val cartridgeRepository: CartridgeRepository by lazy {
        DefaultCartridgeRepository()
    }
}

/**
 * Process-scoped default container ensuring active Tetris state and wireless hotspot sessions
 * survive configuration changes and Activity recreations seamlessly.
 */
object SharedAppContainer {
    val instance: AppContainer by lazy { DefaultAppContainer() }
}
