package com.infinovus.gameds.core.qr

import kotlin.math.abs

class QrMatrix(
    val size: Int,
    private val modules: BooleanArray,
) {
    fun isDark(x: Int, y: Int): Boolean {
        if (x !in 0 until size || y !in 0 until size) return false
        return modules[y * size + x]
    }
}

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code Matrix Generator (Byte Mode, ECC Level M, Versions 1..20).
 * Works across all Kotlin Multiplatform targets without platform dependencies.
 */
object QrMatrixGenerator {

    // ECC Level M (format bits = 00 in ISO/IEC 18004 Table 25 -> 0b00)
    private const val ECC_FORMAT_BITS = 0

    // Total data codewords capacity for ECC Level M, Versions 1..20
    private val DATA_CODEWORDS_M = intArrayOf(
        0,
        16, 28, 44, 64, 86, 108, 124, 154, 182, 216,
        254, 290, 334, 365, 415, 453, 507, 563, 627, 669,
    )

    // ECC codewords per block for ECC Level M, Versions 1..20
    private val ECC_CODEWORDS_PER_BLOCK_M = intArrayOf(
        0,
        10, 16, 26, 18, 24, 16, 18, 22, 22, 26,
        30, 22, 22, 24, 24, 28, 28, 26, 26, 26,
    )

    // Total number of error-correction blocks for ECC Level M, Versions 1..20
    private val NUM_ERROR_CORRECTION_BLOCKS_M = intArrayOf(
        0,
        1, 1, 1, 2, 2, 4, 4, 4, 5, 5,
        5, 8, 9, 9, 10, 10, 11, 13, 14, 16,
    )

    fun encode(text: String): QrMatrix {
        val dataBytes = text.encodeToByteArray()
        val version = selectVersion(dataBytes.size)
        val dataCapacityBytes = DATA_CODEWORDS_M[version]
        val dataCapacityBits = dataCapacityBytes * 8

        val bitBuffer = BitBuffer()
        // Byte mode indicator = 0100
        bitBuffer.appendBits(0b0100, 4)
        // Character count indicator: 8 bits for versions 1..9, 16 bits for versions 10..20
        val countBits = if (version <= 9) 8 else 16
        bitBuffer.appendBits(dataBytes.size, countBits)
        for (b in dataBytes) {
            bitBuffer.appendBits(b.toInt() and 0xFF, 8)
        }

        // Terminator up to 4 zero bits
        val terminatorLen = minOf(4, dataCapacityBits - bitBuffer.bitLength)
        bitBuffer.appendBits(0, terminatorLen)

        // Pad to byte boundary
        val remBits = (8 - (bitBuffer.bitLength % 8)) % 8
        bitBuffer.appendBits(0, remBits)

        // Pad bytes 0xEC, 0x11 alternating
        var padToggle = true
        while (bitBuffer.bitLength < dataCapacityBits) {
            bitBuffer.appendBits(if (padToggle) 0xEC else 0x11, 8)
            padToggle = !padToggle
        }

        val dataCodewords = bitBuffer.toByteArray()
        val allCodewords = addEccAndInterleave(version, dataCodewords)

        val size = version * 4 + 17
        val modules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        drawFunctionPatterns(version, size, modules, isFunction)
        drawCodewords(size, modules, isFunction, allCodewords)

        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        for (mask in 0..7) {
            val candidate = modules.copyOf()
            applyMask(size, candidate, isFunction, mask)
            drawFormatBits(size, candidate, isFunction = null, mask = mask)
            val penalty = calculatePenalty(size, candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
            }
        }

        applyMask(size, modules, isFunction, bestMask)
        drawFormatBits(size, modules, isFunction = null, mask = bestMask)
        return QrMatrix(size = size, modules = modules)
    }

    private fun selectVersion(byteCount: Int): Int {
        for (v in 1..20) {
            val headerBits = 4 + if (v <= 9) 8 else 16
            val availableBytes = (DATA_CODEWORDS_M[v] * 8 - headerBits) / 8
            if (byteCount <= availableBytes) return v
        }
        throw IllegalArgumentException("Payload too large for QR version 1..20: $byteCount bytes")
    }

    private fun addEccAndInterleave(version: Int, data: ByteArray): ByteArray {
        val numBlocks = NUM_ERROR_CORRECTION_BLOCKS_M[version]
        val blockEccLen = ECC_CODEWORDS_PER_BLOCK_M[version]
        val rawCodewords = getNumRawDataModules(version) / 8

        val numShortBlocks = numBlocks - (rawCodewords % numBlocks)
        val shortBlockLen = rawCodewords / numBlocks
        val shortDataLen = shortBlockLen - blockEccLen

        val rsDiv = reedSolomonComputeDivisor(blockEccLen)
        val blocks = Array(numBlocks) { ByteArray(0) }

        var offset = 0
        for (i in 0 until numBlocks) {
            val datLen = shortDataLen + if (i < numShortBlocks) 0 else 1
            val dat = data.copyOfRange(offset, offset + datLen)
            offset += datLen
            val ecc = reedSolomonComputeRemainder(dat, rsDiv)
            val combined = ByteArray(datLen + blockEccLen)
            dat.copyInto(combined, 0)
            ecc.copyInto(combined, datLen)
            blocks[i] = combined
        }

        val result = ByteArray(rawCodewords)
        var outIdx = 0
        val maxDataLen = shortDataLen + 1
        for (i in 0 until maxDataLen) {
            for (j in 0 until numBlocks) {
                val blockDataLen = shortDataLen + if (j < numShortBlocks) 0 else 1
                if (i < blockDataLen) {
                    result[outIdx++] = blocks[j][i]
                }
            }
        }
        for (i in 0 until blockEccLen) {
            for (j in 0 until numBlocks) {
                val blockDataLen = shortDataLen + if (j < numShortBlocks) 0 else 1
                result[outIdx++] = blocks[j][blockDataLen + i]
            }
        }
        return result
    }

    private fun getNumRawDataModules(version: Int): Int {
        var exact = (16 * version + 128) * version + 64
        if (version >= 2) {
            val numAlign = version / 7 + 2
            exact -= (25 * numAlign - 10) * numAlign - 55
            if (version >= 7) {
                exact -= 36
            }
        }
        return exact
    }

    private fun drawFunctionPatterns(
        version: Int,
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
    ) {
        // Timing patterns
        for (i in 0 until size) {
            setFunctionModule(size, modules, isFunction, 6, i, i % 2 == 0)
            setFunctionModule(size, modules, isFunction, i, 6, i % 2 == 0)
        }

        // 3 Finder patterns with white separators
        drawFinderPattern(size, modules, isFunction, 3, 3)
        drawFinderPattern(size, modules, isFunction, size - 4, 3)
        drawFinderPattern(size, modules, isFunction, 3, size - 4)

        // Alignment patterns
        val alignPos = getAlignmentPatternPositions(version, size)
        val numAlign = alignPos.size
        for (i in 0 until numAlign) {
            for (j in 0 until numAlign) {
                val overlapsFinder = (i == 0 && j == 0) ||
                    (i == 0 && j == numAlign - 1) ||
                    (i == numAlign - 1 && j == 0)
                if (!overlapsFinder) {
                    drawAlignmentPattern(size, modules, isFunction, alignPos[i], alignPos[j])
                }
            }
        }

        // Dummy format bits to reserve isFunction flags + dark module
        drawFormatBits(size, modules, isFunction, mask = 0)
        // Version info for version >= 7
        if (version >= 7) {
            drawVersionBits(version, size, modules, isFunction)
        }
    }

    private fun drawFinderPattern(
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
        cx: Int,
        cy: Int,
    ) {
        for (dy in -4..4) {
            for (dx in -4..4) {
                val xx = cx + dx
                val yy = cy + dy
                if (xx in 0 until size && yy in 0 until size) {
                    val dist = maxOf(abs(dx), abs(dy))
                    val dark = dist != 2 && dist != 4
                    setFunctionModule(size, modules, isFunction, xx, yy, dark)
                }
            }
        }
    }

    private fun drawAlignmentPattern(
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
        cx: Int,
        cy: Int,
    ) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val dist = maxOf(abs(dx), abs(dy))
                setFunctionModule(size, modules, isFunction, cx + dx, cy + dy, dist != 1)
            }
        }
    }

    private fun getAlignmentPatternPositions(version: Int, size: Int): IntArray {
        if (version == 1) return IntArray(0)
        val numAlign = version / 7 + 2
        val step = if (version == 32) {
            26
        } else {
            ((version * 4 + numAlign * 2 + 1) / (numAlign * 2 - 2)) * 2
        }
        val result = IntArray(numAlign)
        result[0] = 6
        var pos = size - 7
        for (i in numAlign - 1 downTo 1) {
            result[i] = pos
            pos -= step
        }
        return result
    }

    private fun drawFormatBits(
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray?,
        mask: Int,
    ) {
        val data = (ECC_FORMAT_BITS shl 3) or mask
        var rem = data
        for (i in 0 until 10) {
            rem = (rem shl 1) xor (((rem ushr 9) and 1) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        // First copy around top-left finder
        for (i in 0..5) setFormatBit(size, modules, isFunction, 8, i, getBit(bits, i))
        setFormatBit(size, modules, isFunction, 8, 7, getBit(bits, 6))
        setFormatBit(size, modules, isFunction, 8, 8, getBit(bits, 7))
        setFormatBit(size, modules, isFunction, 7, 8, getBit(bits, 8))
        for (i in 9..14) setFormatBit(size, modules, isFunction, 14 - i, 8, getBit(bits, i))

        // Second copy along bottom-left & top-right
        for (i in 0..7) setFormatBit(size, modules, isFunction, size - 1 - i, 8, getBit(bits, i))
        for (i in 8..14) setFormatBit(size, modules, isFunction, 8, size - 15 + i, getBit(bits, i))
        // Always-dark module
        setFormatBit(size, modules, isFunction, 8, size - 8, true)
    }

    private fun setFormatBit(
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray?,
        x: Int,
        y: Int,
        dark: Boolean,
    ) {
        val idx = y * size + x
        modules[idx] = dark
        if (isFunction != null) {
            isFunction[idx] = true
        }
    }

    private fun drawVersionBits(
        version: Int,
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
    ) {
        var rem = version
        for (i in 0 until 12) {
            rem = (rem shl 1) xor (((rem ushr 11) and 1) * 0x1F25)
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val dark = getBit(bits, i)
            val a = size - 11 + (i % 3)
            val b = i / 3
            setFunctionModule(size, modules, isFunction, a, b, dark)
            setFunctionModule(size, modules, isFunction, b, a, dark)
        }
    }

    private fun drawCodewords(
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
        codewords: ByteArray,
    ) {
        var bitIdx = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                for (j in 0..1) {
                    val x = right - j
                    val upward = ((right + 1) and 2) == 0
                    val y = if (upward) size - 1 - vert else vert
                    val idx = y * size + x
                    if (!isFunction[idx] && bitIdx < totalBits) {
                        val byteVal = codewords[bitIdx ushr 3].toInt() and 0xFF
                        modules[idx] = getBit(byteVal, 7 - (bitIdx and 7))
                        bitIdx++
                    }
                }
            }
            right -= 2
        }
    }

    private fun applyMask(
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
        mask: Int,
    ) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                if (!isFunction[idx]) {
                    val invert = when (mask) {
                        0 -> (x + y) % 2 == 0
                        1 -> y % 2 == 0
                        2 -> x % 3 == 0
                        3 -> (x + y) % 3 == 0
                        4 -> (y / 2 + x / 3) % 2 == 0
                        5 -> (x * y) % 2 + (x * y) % 3 == 0
                        6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
                        7 -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
                        else -> false
                    }
                    if (invert) {
                        modules[idx] = !modules[idx]
                    }
                }
            }
        }
    }

    private fun calculatePenalty(size: Int, modules: BooleanArray): Int {
        var penalty = 0

        // Rule 1: Adjacent runs of >= 5 same-color modules
        for (y in 0 until size) {
            var runColor = false
            var runX = 0
            for (x in 0 until size) {
                val c = modules[y * size + x]
                if (x == 0 || c != runColor) {
                    runColor = c
                    runX = 1
                } else {
                    runX++
                    if (runX == 5) penalty += 3 else if (runX > 5) penalty += 1
                }
            }
        }
        for (x in 0 until size) {
            var runColor = false
            var runY = 0
            for (y in 0 until size) {
                val c = modules[y * size + x]
                if (y == 0 || c != runColor) {
                    runColor = c
                    runY = 1
                } else {
                    runY++
                    if (runY == 5) penalty += 3 else if (runY > 5) penalty += 1
                }
            }
        }

        // Rule 2: 2x2 blocks
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = modules[y * size + x]
                if (c == modules[y * size + x + 1] &&
                    c == modules[(y + 1) * size + x] &&
                    c == modules[(y + 1) * size + x + 1]
                ) {
                    penalty += 3
                }
            }
        }

        // Rule 3: Finder-like patterns (1:1:3:1:1 with 4 light modules on either side)
        for (y in 0 until size) {
            var bits = 0
            for (x in 0 until size) {
                bits = ((bits shl 1) and 0x7FF) or (if (modules[y * size + x]) 1 else 0)
                if (x >= 10 && (bits == 0x5D0 || bits == 0x05D)) {
                    penalty += 40
                }
            }
        }
        for (x in 0 until size) {
            var bits = 0
            for (y in 0 until size) {
                bits = ((bits shl 1) and 0x7FF) or (if (modules[y * size + x]) 1 else 0)
                if (y >= 10 && (bits == 0x5D0 || bits == 0x05D)) {
                    penalty += 40
                }
            }
        }

        // Rule 4: Balance of dark modules
        var darkCount = 0
        for (b in modules) if (b) darkCount++
        val total = size * size
        val k = (abs(darkCount * 20 - total * 10) + total - 1) / total - 1
        if (k > 0) penalty += k * 10

        return penalty
    }

    private fun setFunctionModule(
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
        x: Int,
        y: Int,
        dark: Boolean,
    ) {
        val idx = y * size + x
        modules[idx] = dark
        isFunction[idx] = true
    }

    private fun getBit(value: Int, bitIndex: Int): Boolean = ((value ushr bitIndex) and 1) != 0

    private fun reedSolomonComputeDivisor(degree: Int): ByteArray {
        val result = ByteArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = reedSolomonMultiply(result[j].toInt() and 0xFF, root).toByte()
                if (j + 1 < degree) {
                    result[j] = (result[j].toInt() xor result[j + 1].toInt()).toByte()
                }
            }
            root = reedSolomonMultiply(root, 0x02)
        }
        return result
    }

    private fun reedSolomonComputeRemainder(data: ByteArray, divisor: ByteArray): ByteArray {
        val result = ByteArray(divisor.size)
        for (b in data) {
            val factor = (b.toInt() xor result[0].toInt()) and 0xFF
            result.copyInto(result, destinationOffset = 0, startIndex = 1, endIndex = result.size)
            result[result.lastIndex] = 0
            for (i in divisor.indices) {
                result[i] = (result[i].toInt() xor reedSolomonMultiply(divisor[i].toInt() and 0xFF, factor)).toByte()
            }
        }
        return result
    }

    private fun reedSolomonMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private class BitBuffer {
        private val bytes = ArrayList<Int>(128)
        var bitLength: Int = 0
            private set

        fun appendBits(value: Int, numBits: Int) {
            for (i in numBits - 1 downTo 0) {
                val bit = (value ushr i) and 1
                val byteIndex = bitLength ushr 3
                if (byteIndex >= bytes.size) {
                    bytes.add(0)
                }
                if (bit != 0) {
                    val shift = 7 - (bitLength and 7)
                    bytes[byteIndex] = bytes[byteIndex] or (1 shl shift)
                }
                bitLength++
            }
        }

        fun toByteArray(): ByteArray {
            val out = ByteArray(bytes.size)
            for (i in bytes.indices) {
                out[i] = bytes[i].toByte()
            }
            return out
        }
    }
}
