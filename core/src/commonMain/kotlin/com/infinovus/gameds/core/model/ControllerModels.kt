package com.infinovus.gameds.core.model

enum class ControllerControlId {
    DPAD_UP,
    DPAD_DOWN,
    DPAD_LEFT,
    DPAD_RIGHT,
    BTN_A,
    BTN_B,
    BTN_X,
    BTN_Y,
    SHOULDER_L1,
    SHOULDER_L2,
    SHOULDER_R1,
    SHOULDER_R2,
    LEFT_STICK,
    RIGHT_STICK,
    SYSTEM_SEQUENCE,
    SYSTEM_IP_INFO,
    SYSTEM_SELECT,
    SYSTEM_MENU,
}

enum class InputActionType {
    PRESS,
    RELEASE,
    MOVE,
    SEQUENCE_STEP,
}

data class ControllerInputEvent(
    val sequenceNumber: Long,
    val controlId: ControllerControlId,
    val action: InputActionType,
    val axisX: Float = 0f,
    val axisY: Float = 0f,
    val payloadTag: String = "",
    val timestampMillis: Long = 0L,
) {
    fun toDisplayToken(): String {
        val base = when (action) {
            InputActionType.MOVE -> {
                val xFormatted = formatAxis(axisX)
                val yFormatted = formatAxis(axisY)
                "${controlId.name}:MOVE($xFormatted,$yFormatted)"
            }
            InputActionType.SEQUENCE_STEP -> {
                if (payloadTag.isNotBlank()) payloadTag else "${controlId.name}:SEQ"
            }
            else -> "${controlId.name}:${action.name}"
        }
        return if (payloadTag.isNotBlank() && action != InputActionType.SEQUENCE_STEP) {
            "$base [$payloadTag]"
        } else {
            base
        }
    }

    companion object {
        private fun formatAxis(value: Float): String {
            val clamped = value.coerceIn(-1f, 1f)
            val hundredths = kotlin.math.round(clamped * 100f).toInt()
            val sign = if (hundredths < 0) "-" else "+"
            val absVal = kotlin.math.abs(hundredths)
            val whole = absVal / 100
            val frac = (absVal % 100).toString().padStart(2, '0')
            return "$sign$whole.$frac"
        }
    }
}

data class ControllerSpec(
    val cartridgeId: String,
    val showDpad: Boolean = true,
    val showAbxy: Boolean = true,
    val showLeftStick: Boolean = true,
    val showRightStick: Boolean = true,
    val showShoulders: Boolean = true,
    val hapticOnPress: Boolean = true,
) {
    companion object {
        val DEFAULT_FULL_PAD = ControllerSpec(cartridgeId = "diagnostic_loop")
    }
}
