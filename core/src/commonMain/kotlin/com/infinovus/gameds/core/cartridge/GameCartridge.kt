package com.infinovus.gameds.core.cartridge

import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import kotlinx.coroutines.flow.StateFlow

interface GameCartridge<State> {
    val id: String
    val controllerSpec: ControllerSpec
    val state: StateFlow<State>

    fun onInput(event: ControllerInputEvent)

    fun reset()
}
