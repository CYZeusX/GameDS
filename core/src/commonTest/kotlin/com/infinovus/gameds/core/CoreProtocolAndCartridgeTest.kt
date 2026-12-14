package com.infinovus.gameds.core

import com.infinovus.gameds.core.cartridge.DiagnosticCartridge
import com.infinovus.gameds.core.cartridge.DiagnosticSequenceCatalog
import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.core.model.InputActionType
import com.infinovus.gameds.core.protocol.HotspotSecurityMode
import com.infinovus.gameds.core.protocol.QrPairingPayload
import com.infinovus.gameds.core.protocol.QrPairingPayloadCodec
import com.infinovus.gameds.core.protocol.WireMessage
import com.infinovus.gameds.core.protocol.WireProtocolCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CoreProtocolAndCartridgeTest {

    @Test
    fun qrPairingPayloadRoundTripsSpecialCharacters() {
        val original = QrPairingPayload(
            ssid = "AndroidShare_4821 & Test?",
            passphrase = "p@ss=w0rd%#123!",
            securityMode = HotspotSecurityMode.WPA2_PSK,
            hostIps = listOf("192.168.43.1", "10.103.206.119"),
            port = 41820,
            sessionToken = "A9F3K2P7",
            hostDeviceName = "ROG Phone 8",
        )
        val encoded = QrPairingPayloadCodec.encode(original)
        val decoded = QrPairingPayloadCodec.decode(encoded).getOrThrow()
        assertEquals(original, decoded)
        assertEquals("192.168.43.1", decoded.primaryIp)
    }

    @Test
    fun wireProtocolRoundTripsMessages() {
        val messages = listOf(
            WireMessage.Hello(sessionToken = "TOK_123", controllerName = "Pixel 9"),
            WireMessage.Welcome(
                hostIp = "10.103.206.119",
                activeCartridgeId = DiagnosticSequenceCatalog.CARTRIDGE_ID,
                spec = ControllerSpec.DEFAULT_FULL_PAD,
            ),
            WireMessage.InputCommand(
                event = ControllerInputEvent(
                    sequenceNumber = 42L,
                    controlId = ControllerControlId.LEFT_STICK,
                    action = InputActionType.MOVE,
                    axisX = -0.5f,
                    axisY = 0.75f,
                    payloadTag = "SEQ_09::LEFT_STICK",
                    timestampMillis = 123456L,
                )
            ),
            WireMessage.Ping(sentAtMillis = 999L),
            WireMessage.Pong(originalSentAtMillis = 999L),
            WireMessage.Disconnect,
        )

        for (msg in messages) {
            val line = WireProtocolCodec.encode(msg)
            val decoded = WireProtocolCodec.decode(line)
            assertNotNull(decoded)
            assertEquals(msg, decoded)
        }
    }

    @Test
    fun diagnosticCartridgeTracksButtonsAndPredefinedSequence() {
        val cartridge = DiagnosticCartridge()

        cartridge.onInput(
            ControllerInputEvent(
                sequenceNumber = 1L,
                controlId = ControllerControlId.BTN_A,
                action = InputActionType.PRESS,
            )
        )
        assertTrue(ControllerControlId.BTN_A in cartridge.state.value.pressedControls)

        cartridge.onInput(
            ControllerInputEvent(
                sequenceNumber = 2L,
                controlId = ControllerControlId.BTN_A,
                action = InputActionType.RELEASE,
            )
        )
        assertTrue(ControllerControlId.BTN_A !in cartridge.state.value.pressedControls)

        DiagnosticSequenceCatalog.DEFAULT_LOOP_SEQUENCE.forEachIndexed { index, template ->
            cartridge.onInput(
                ControllerInputEvent(
                    sequenceNumber = (index + 3).toLong(),
                    controlId = template.controlId,
                    action = template.action,
                    axisX = template.axisX,
                    axisY = template.axisY,
                    payloadTag = template.label,
                )
            )
        }

        val finalState = cartridge.state.value
        assertEquals(14L, finalState.totalPacketsReceived)
        assertEquals(12L, finalState.sequenceStepsReceived)
        assertEquals("SEQ_12::CYCLE_VERIFIED", finalState.latestToken)
    }
}
