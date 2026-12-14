package com.infinovus.gameds.core.protocol

import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.core.model.InputActionType

enum class RejectReason {
    INVALID_TOKEN,
    VERSION_MISMATCH,
    ALREADY_CONNECTED,
}

sealed interface WireMessage {
    data class Hello(
        val sessionToken: String,
        val controllerName: String,
        val protocolVersion: Int = QrPairingPayload.CURRENT_PROTOCOL_VERSION,
    ) : WireMessage

    data class Welcome(
        val hostIp: String,
        val activeCartridgeId: String,
        val spec: ControllerSpec,
    ) : WireMessage

    data class Reject(
        val reason: RejectReason,
    ) : WireMessage

    data class InputCommand(
        val event: ControllerInputEvent,
    ) : WireMessage

    data class Ping(
        val sentAtMillis: Long,
    ) : WireMessage

    data class Pong(
        val originalSentAtMillis: Long,
    ) : WireMessage

    data class HapticFeedback(
        val durationMillis: Int,
    ) : WireMessage

    data object Disconnect : WireMessage
}

object WireProtocolCodec {
    private const val SEP = "|"

    fun encode(message: WireMessage): String = when (message) {
        is WireMessage.Hello -> listOf(
            "HELLO",
            QrPairingPayloadCodec.percentEncode(message.sessionToken),
            QrPairingPayloadCodec.percentEncode(message.controllerName),
            message.protocolVersion.toString(),
        ).joinToString(SEP)

        is WireMessage.Welcome -> listOf(
            "WELCOME",
            QrPairingPayloadCodec.percentEncode(message.hostIp),
            QrPairingPayloadCodec.percentEncode(message.activeCartridgeId),
            encodeSpec(message.spec),
        ).joinToString(SEP)

        is WireMessage.Reject -> listOf(
            "REJECT",
            message.reason.name,
        ).joinToString(SEP)

        is WireMessage.InputCommand -> {
            val ev = message.event
            listOf(
                "INPUT",
                ev.sequenceNumber.toString(),
                ev.controlId.name,
                ev.action.name,
                ev.axisX.toString(),
                ev.axisY.toString(),
                QrPairingPayloadCodec.percentEncode(ev.payloadTag),
                ev.timestampMillis.toString(),
            ).joinToString(SEP)
        }

        is WireMessage.Ping -> "PING$SEP${message.sentAtMillis}"
        is WireMessage.Pong -> "PONG$SEP${message.originalSentAtMillis}"
        is WireMessage.HapticFeedback -> "HAPTIC$SEP${message.durationMillis}"
        WireMessage.Disconnect -> "BYE"
    }

    fun decode(rawLine: String): WireMessage? {
        val line = rawLine.trim()
        if (line.isEmpty()) return null
        val parts = line.split(SEP)
        return runCatching {
            when (parts[0]) {
                "HELLO" -> WireMessage.Hello(
                    sessionToken = QrPairingPayloadCodec.percentDecode(parts[1]),
                    controllerName = QrPairingPayloadCodec.percentDecode(parts[2]),
                    protocolVersion = parts.getOrNull(3)?.toIntOrNull()
                        ?: QrPairingPayload.CURRENT_PROTOCOL_VERSION,
                )

                "WELCOME" -> WireMessage.Welcome(
                    hostIp = QrPairingPayloadCodec.percentDecode(parts[1]),
                    activeCartridgeId = QrPairingPayloadCodec.percentDecode(parts[2]),
                    spec = decodeSpec(parts[3], QrPairingPayloadCodec.percentDecode(parts[2])),
                )

                "REJECT" -> WireMessage.Reject(
                    reason = RejectReason.valueOf(parts[1]),
                )

                "INPUT" -> WireMessage.InputCommand(
                    event = ControllerInputEvent(
                        sequenceNumber = parts[1].toLong(),
                        controlId = ControllerControlId.valueOf(parts[2]),
                        action = InputActionType.valueOf(parts[3]),
                        axisX = parts[4].toFloat(),
                        axisY = parts[5].toFloat(),
                        payloadTag = QrPairingPayloadCodec.percentDecode(parts[6]),
                        timestampMillis = parts.getOrNull(7)?.toLongOrNull() ?: 0L,
                    )
                )

                "PING" -> WireMessage.Ping(sentAtMillis = parts[1].toLong())
                "PONG" -> WireMessage.Pong(originalSentAtMillis = parts[1].toLong())
                "HAPTIC" -> WireMessage.HapticFeedback(durationMillis = parts[1].toInt())
                "BYE" -> WireMessage.Disconnect
                else -> null
            }
        }.getOrNull()
    }

    private fun encodeSpec(spec: ControllerSpec): String = listOf(
        flag(spec.showDpad),
        flag(spec.showAbxy),
        flag(spec.showLeftStick),
        flag(spec.showRightStick),
        flag(spec.showShoulders),
        flag(spec.hapticOnPress),
    ).joinToString(",")

    private fun decodeSpec(encoded: String, cartridgeId: String): ControllerSpec {
        val flags = encoded.split(',')
        return ControllerSpec(
            cartridgeId = cartridgeId,
            showDpad = flags.getOrNull(0) != "0",
            showAbxy = flags.getOrNull(1) != "0",
            showLeftStick = flags.getOrNull(2) != "0",
            showRightStick = flags.getOrNull(3) != "0",
            showShoulders = flags.getOrNull(4) != "0",
            hapticOnPress = flags.getOrNull(5) != "0",
        )
    }

    private fun flag(value: Boolean): String = if (value) "1" else "0"
}
