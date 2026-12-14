package com.infinovus.gameds.data.repository

import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.data.model.SessionConnectionState
import com.infinovus.gameds.platform.PlatformNetworkDriver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface SessionConnectionRepository {
    val connectionState: StateFlow<SessionConnectionState>
    val incomingInputs: Flow<ControllerInputEvent>

    suspend fun startHostSession(activeSpec: ControllerSpec)

    suspend fun connectAsController(rawQrContent: String)

    suspend fun sendControllerInput(event: ControllerInputEvent): Boolean

    suspend fun disconnect()
}

class DefaultSessionConnectionRepository(
    private val networkDriver: PlatformNetworkDriver,
) : SessionConnectionRepository {

    override val connectionState: StateFlow<SessionConnectionState>
        get() = networkDriver.connectionState

    override val incomingInputs: Flow<ControllerInputEvent>
        get() = networkDriver.incomingInputs

    override suspend fun startHostSession(activeSpec: ControllerSpec) {
        networkDriver.startHostSession(activeSpec)
    }

    override suspend fun connectAsController(rawQrContent: String) {
        networkDriver.connectAsController(rawQrContent)
    }

    override suspend fun sendControllerInput(event: ControllerInputEvent): Boolean {
        return networkDriver.sendControllerInput(event)
    }

    override suspend fun disconnect() {
        networkDriver.disconnect()
    }
}
