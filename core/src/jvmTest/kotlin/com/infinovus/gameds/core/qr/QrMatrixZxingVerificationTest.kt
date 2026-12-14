package com.infinovus.gameds.core.qr

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.infinovus.gameds.core.protocol.HotspotSecurityMode
import com.infinovus.gameds.core.protocol.QrPairingPayload
import com.infinovus.gameds.core.protocol.QrPairingPayloadCodec
import kotlin.test.Test
import kotlin.test.assertEquals

class QrMatrixZxingVerificationTest {

    @Test
    fun generatedQrMatricesDecodeAccuratelyWithZxingReader() {
        val payloads = listOf(
            "HELLO_GAMEDS",
            QrPairingPayloadCodec.encode(
                QrPairingPayload(
                    ssid = "AndroidShare_9384",
                    passphrase = "k9X#mP2q!Lz8",
                    securityMode = HotspotSecurityMode.WPA2_PSK,
                    hostIps = listOf("192.168.43.1"),
                    port = 39812,
                    sessionToken = "F48A1C9E",
                    hostDeviceName = "ROG Strix Phone",
                )
            ),
            QrPairingPayloadCodec.encode(
                QrPairingPayload(
                    ssid = "DIRECT-XY-GameDS_Hotspot_Long_Name_Test",
                    passphrase = "VeryLongPassphrase1234567890!@#$%",
                    securityMode = HotspotSecurityMode.WPA3_SAE,
                    hostIps = listOf("10.103.206.119", "192.168.49.1", "172.16.0.1"),
                    port = 55123,
                    sessionToken = "99AA88BB77CC",
                    hostDeviceName = "Samsung Galaxy S26 Ultra",
                )
            ),
        )

        val reader = QRCodeReader()
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        for (expectedText in payloads) {
            val matrix = QrMatrixGenerator.encode(expectedText)
            val bitmap = matrixToBinaryBitmap(matrix)
            val decoded = reader.decode(bitmap, hints)
            assertEquals(expectedText, decoded.text)
        }
    }

    private fun matrixToBinaryBitmap(matrix: QrMatrix): BinaryBitmap {
        val scale = 6
        val quietZoneModules = 4
        val totalModules = matrix.size + quietZoneModules * 2
        val pixelSize = totalModules * scale
        val luminances = ByteArray(pixelSize * pixelSize) { 0xFF.toByte() }

        for (py in 0 until pixelSize) {
            val my = py / scale - quietZoneModules
            for (px in 0 until pixelSize) {
                val mx = px / scale - quietZoneModules
                val isDark = matrix.isDark(mx, my)
                luminances[py * pixelSize + px] = if (isDark) 0x00.toByte() else 0xFF.toByte()
            }
        }

        val source = object : LuminanceSource(pixelSize, pixelSize) {
            override fun getRow(y: Int, row: ByteArray?): ByteArray {
                val out = if (row == null || row.size < width) ByteArray(width) else row
                luminances.copyInto(out, 0, y * width, (y + 1) * width)
                return out
            }

            override fun getMatrix(): ByteArray = luminances
        }
        return BinaryBitmap(HybridBinarizer(source))
    }
}
