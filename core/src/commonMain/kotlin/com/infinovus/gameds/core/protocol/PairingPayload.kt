package com.infinovus.gameds.core.protocol

enum class HotspotSecurityMode {
    WPA2_PSK,
    WPA3_SAE,
    OPEN,
    LOCAL_LAN,
}

data class QrPairingPayload(
    val protocolVersion: Int = CURRENT_PROTOCOL_VERSION,
    val ssid: String,
    val passphrase: String,
    val securityMode: HotspotSecurityMode,
    val hostIps: List<String>,
    val port: Int,
    val sessionToken: String,
    val hostDeviceName: String,
) {
    val primaryIp: String
        get() = hostIps.firstOrNull().orEmpty()

    companion object {
        const val CURRENT_PROTOCOL_VERSION: Int = 1
    }
}

object QrPairingPayloadCodec {
    private const val SCHEME_PREFIX = "gameds://pair?"
    private const val KEY_VERSION = "v"
    private const val KEY_SSID = "s"
    private const val KEY_PASSPHRASE = "p"
    private const val KEY_SECURITY = "sec"
    private const val KEY_IPS = "ips"
    private const val KEY_PORT = "port"
    private const val KEY_TOKEN = "tok"
    private const val KEY_HOST = "host"

    fun encode(payload: QrPairingPayload): String {
        val params = listOf(
            KEY_VERSION to payload.protocolVersion.toString(),
            KEY_SSID to payload.ssid,
            KEY_PASSPHRASE to payload.passphrase,
            KEY_SECURITY to payload.securityMode.name,
            KEY_IPS to payload.hostIps.joinToString(","),
            KEY_PORT to payload.port.toString(),
            KEY_TOKEN to payload.sessionToken,
            KEY_HOST to payload.hostDeviceName,
        )
        return SCHEME_PREFIX + params.joinToString("&") { entry ->
            "${entry.first}=${percentEncode(entry.second)}"
        }
    }

    fun decode(raw: String): Result<QrPairingPayload> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.startsWith(SCHEME_PREFIX, ignoreCase = true)) {
            "Unrecognized GameDS pairing QR scheme"
        }
        val query = trimmed.substring(SCHEME_PREFIX.length)
        val map = mutableMapOf<String, String>()
        for (pair in query.split('&')) {
            if (pair.isBlank()) continue
            val eqIndex = pair.indexOf('=')
            require(eqIndex > 0) { "Malformed query parameter in QR payload" }
            val key = pair.substring(0, eqIndex)
            val value = percentDecode(pair.substring(eqIndex + 1))
            map[key] = value
        }

        val version = map[KEY_VERSION]?.toIntOrNull()
            ?: throw IllegalArgumentException("Missing protocol version")
        val ssid = map[KEY_SSID].orEmpty()
        val passphrase = map[KEY_PASSPHRASE].orEmpty()
        val security = map[KEY_SECURITY]?.let { name ->
            HotspotSecurityMode.entries.firstOrNull { it.name == name }
        } ?: throw IllegalArgumentException("Unsupported security mode")

        val hostIps = map[KEY_IPS]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val port = map[KEY_PORT]?.toIntOrNull()
            ?: throw IllegalArgumentException("Missing TCP port")
        require(port in 1..65535) { "Port out of range: $port" }

        val token = map[KEY_TOKEN].orEmpty()
        require(token.isNotBlank()) { "Missing session token" }

        if (security != HotspotSecurityMode.LOCAL_LAN) {
            require(ssid.isNotBlank()) { "Missing hotspot SSID" }
        } else {
            require(hostIps.isNotEmpty()) { "Missing host IP address" }
        }

        val hostName = map[KEY_HOST].orEmpty().ifBlank { "GameDS Host" }

        QrPairingPayload(
            protocolVersion = version,
            ssid = ssid,
            passphrase = passphrase,
            securityMode = security,
            hostIps = hostIps,
            port = port,
            sessionToken = token,
            hostDeviceName = hostName,
        )
    }

    internal fun percentEncode(input: String): String {
        val bytes = input.encodeToByteArray()
        val sb = StringBuilder(bytes.size * 2)
        for (byte in bytes) {
            val code = byte.toInt() and 0xFF
            val isUnreserved = (code in 'A'.code..'Z'.code) ||
                (code in 'a'.code..'z'.code) ||
                (code in '0'.code..'9'.code) ||
                code == '-'.code || code == '_'.code || code == '.'.code || code == '~'.code
            if (isUnreserved) {
                sb.append(code.toChar())
            } else {
                sb.append('%')
                sb.append(HEX_CHARS[(code ushr 4) and 0x0F])
                sb.append(HEX_CHARS[code and 0x0F])
            }
        }
        return sb.toString()
    }

    internal fun percentDecode(input: String): String {
        val out = ByteArray(input.length)
        var outIdx = 0
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == '%' && i + 2 < input.length) {
                val hi = hexDigit(input[i + 1])
                val lo = hexDigit(input[i + 2])
                require(hi >= 0 && lo >= 0) { "Invalid percent-encoding in QR payload" }
                out[outIdx++] = ((hi shl 4) or lo).toByte()
                i += 3
            } else {
                out[outIdx++] = ch.code.toByte()
                i += 1
            }
        }
        return out.decodeToString(0, outIdx)
    }

    private fun hexDigit(ch: Char): Int = when (ch) {
        in '0'..'9' -> ch - '0'
        in 'A'..'F' -> ch - 'A' + 10
        in 'a'..'f' -> ch - 'a' + 10
        else -> -1
    }

    private const val HEX_CHARS = "0123456789ABCDEF"
}
