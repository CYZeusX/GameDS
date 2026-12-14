package com.infinovus.gameds.data.repository

import com.infinovus.gameds.core.cartridge.DiagnosticCartridge
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.core.tetris.TetrisCartridge

interface CartridgeRepository {
    val tetrisCartridge: TetrisCartridge
    val diagnosticCartridge: DiagnosticCartridge
    val activeControllerSpec: ControllerSpec

    fun dispatchInput(event: ControllerInputEvent)

    fun resetActiveCartridge()
}

class DefaultCartridgeRepository(
    override val tetrisCartridge: TetrisCartridge = TetrisCartridge(),
    override val diagnosticCartridge: DiagnosticCartridge = DiagnosticCartridge(),
) : CartridgeRepository {

    override val activeControllerSpec: ControllerSpec
        get() = tetrisCartridge.controllerSpec

    override fun dispatchInput(event: ControllerInputEvent) {
        tetrisCartridge.onInput(event)
        diagnosticCartridge.onInput(event)
    }

    override fun resetActiveCartridge() {
        tetrisCartridge.reset()
        diagnosticCartridge.reset()
    }
}
