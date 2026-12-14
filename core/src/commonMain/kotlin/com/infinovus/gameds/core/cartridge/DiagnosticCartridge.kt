package com.infinovus.gameds.core.cartridge

import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.core.model.InputActionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DiagnosticLogEntry(
    val sequenceNumber: Long,
    val formattedToken: String,
    val controlId: ControllerControlId,
    val action: InputActionType,
)

data class DiagnosticCartridgeState(
    val pressedControls: Set<ControllerControlId> = emptySet(),
    val leftStickX: Float = 0f,
    val leftStickY: Float = 0f,
    val rightStickX: Float = 0f,
    val rightStickY: Float = 0f,
    val latestToken: String = "",
    val totalPacketsReceived: Long = 0L,
    val sequenceStepsReceived: Long = 0L,
    val recentEntries: List<DiagnosticLogEntry> = emptyList(),
)

data class SequenceCommandTemplate(
    val controlId: ControllerControlId,
    val action: InputActionType,
    val axisX: Float = 0f,
    val axisY: Float = 0f,
    val label: String,
)

object DiagnosticSequenceCatalog {
    const val CARTRIDGE_ID: String = "diagnostic_loop"

    val DEFAULT_LOOP_SEQUENCE: List<SequenceCommandTemplate> = listOf(
        SequenceCommandTemplate(
            controlId = ControllerControlId.DPAD_UP,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_01::DPAD_UP",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.DPAD_RIGHT,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_02::DPAD_RIGHT",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.DPAD_DOWN,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_03::DPAD_DOWN",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.DPAD_LEFT,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_04::DPAD_LEFT",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.BTN_Y,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_05::BTN_Y_YELLOW",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.BTN_B,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_06::BTN_B_RED",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.BTN_A,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_07::BTN_A_GREEN",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.BTN_X,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_08::BTN_X_BLUE",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.LEFT_STICK,
            action = InputActionType.MOVE,
            axisX = 0.75f,
            axisY = -0.50f,
            label = "SEQ_09::LEFT_STICK(+0.75,-0.50)",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.RIGHT_STICK,
            action = InputActionType.MOVE,
            axisX = -0.65f,
            axisY = 0.80f,
            label = "SEQ_10::RIGHT_STICK(-0.65,+0.80)",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.SHOULDER_L1,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_11::SHOULDER_L1_PULSE",
        ),
        SequenceCommandTemplate(
            controlId = ControllerControlId.SHOULDER_R1,
            action = InputActionType.SEQUENCE_STEP,
            label = "SEQ_12::CYCLE_VERIFIED",
        ),
    )
}

class DiagnosticCartridge(
    private val maxRecentEntries: Int = 24,
) : GameCartridge<DiagnosticCartridgeState> {

    override val id: String = DiagnosticSequenceCatalog.CARTRIDGE_ID

    override val controllerSpec: ControllerSpec = ControllerSpec.DEFAULT_FULL_PAD

    private val _state = MutableStateFlow(DiagnosticCartridgeState())
    override val state: StateFlow<DiagnosticCartridgeState> = _state.asStateFlow()

    override fun onInput(event: ControllerInputEvent) {
        val token = event.toDisplayToken()
        _state.update { current ->
            val updatedPressed = when (event.action) {
                InputActionType.PRESS -> current.pressedControls + event.controlId
                InputActionType.RELEASE -> current.pressedControls - event.controlId
                InputActionType.SEQUENCE_STEP -> setOf(event.controlId)
                InputActionType.MOVE -> current.pressedControls
            }

            val newLeftX = if (event.controlId == ControllerControlId.LEFT_STICK) {
                if (event.action == InputActionType.RELEASE) 0f else event.axisX
            } else {
                current.leftStickX
            }
            val newLeftY = if (event.controlId == ControllerControlId.LEFT_STICK) {
                if (event.action == InputActionType.RELEASE) 0f else event.axisY
            } else {
                current.leftStickY
            }

            val newRightX = if (event.controlId == ControllerControlId.RIGHT_STICK) {
                if (event.action == InputActionType.RELEASE) 0f else event.axisX
            } else {
                current.rightStickX
            }
            val newRightY = if (event.controlId == ControllerControlId.RIGHT_STICK) {
                if (event.action == InputActionType.RELEASE) 0f else event.axisY
            } else {
                current.rightStickY
            }

            val entry = DiagnosticLogEntry(
                sequenceNumber = event.sequenceNumber,
                formattedToken = token,
                controlId = event.controlId,
                action = event.action,
            )
            val updatedEntries = (listOf(entry) + current.recentEntries).take(maxRecentEntries)
            val isSeq = event.action == InputActionType.SEQUENCE_STEP || event.payloadTag.startsWith("SEQ_")

            current.copy(
                pressedControls = updatedPressed,
                leftStickX = newLeftX,
                leftStickY = newLeftY,
                rightStickX = newRightX,
                rightStickY = newRightY,
                latestToken = token,
                totalPacketsReceived = current.totalPacketsReceived + 1,
                sequenceStepsReceived = current.sequenceStepsReceived + if (isSeq) 1 else 0,
                recentEntries = updatedEntries,
            )
        }
    }

    override fun reset() {
        _state.value = DiagnosticCartridgeState()
    }
}
