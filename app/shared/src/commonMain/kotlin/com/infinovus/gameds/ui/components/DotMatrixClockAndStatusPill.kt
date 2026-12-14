package com.infinovus.gameds.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinovus.gameds.ui.theme.GameDsPalette
import gameds.app.shared.generated.resources.Res
import gameds.app.shared.generated.resources.controller_battery_format
import gameds.app.shared.generated.resources.controller_ip_prefix
import gameds.app.shared.generated.resources.controller_overlay_sequence_active
import gameds.app.shared.generated.resources.host_network_ip_auto
import org.jetbrains.compose.resources.stringResource

@Composable
fun ControllerStatusPill(
    hostIp: String,
    formattedTime24h: String,
    batteryPercent: Int,
    isSequenceLoopRunning: Boolean,
    modifier: Modifier = Modifier,
) {
    val resolvedIpText = hostIp.ifBlank { stringResource(Res.string.host_network_ip_auto) }
    val pillShape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(pillShape)
            .background(GameDsPalette.StatusPillFill)
            .border(width = 2.dp, color = GameDsPalette.StatusPillBorder, shape = pillShape)
            .padding(horizontal = 32.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(Res.string.controller_ip_prefix),
                    color = GameDsPalette.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = resolvedIpText,
                    color = GameDsPalette.IpBlue,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.6.sp,
                )
            }

            DotMatrixClockCanvas(
                timeText = formattedTime24h,
                dotPitch = 6.2.dp,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(
                        Res.string.controller_battery_format,
                        batteryPercent.coerceIn(0, 100),
                    ),
                    color = GameDsPalette.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                SegmentedBatteryBar(
                    percent = batteryPercent,
                    modifier = Modifier.size(width = 66.dp, height = 11.dp),
                )
                if (isSequenceLoopRunning) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(Res.string.controller_overlay_sequence_active),
                        color = GameDsPalette.AccentGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun SegmentedBatteryBar(
    percent: Int,
    modifier: Modifier = Modifier,
    totalSegments: Int = 20,
) {
    val clamped = percent.coerceIn(0, 100)
    val litSegments = ((clamped / 100f) * totalSegments).toInt().coerceIn(0, totalSegments)

    Canvas(modifier = modifier) {
        val gap = size.width * 0.025f
        val totalGaps = gap * (totalSegments - 1)
        val barWidth = ((size.width - totalGaps) / totalSegments).coerceAtLeast(1f)

        for (i in 0 until totalSegments) {
            val left = i * (barWidth + gap)
            val color = if (i < litSegments) {
                GameDsPalette.BatteryGreen
            } else {
                GameDsPalette.BatteryTrack
            }
            drawRect(
                color = color,
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height),
            )
        }
    }
}

@Composable
fun DotMatrixClockCanvas(
    timeText: String,
    dotPitch: Dp = 4.5.dp,
    modifier: Modifier = Modifier,
) {
    val glyphs = timeText.map { ch -> DOT_MATRIX_GLYPHS[ch] ?: GLYPH_ZERO }
    val totalCols = glyphs.sumOf { it.cols } + (glyphs.size - 1).coerceAtLeast(0)
    val rows = 7

    Canvas(
        modifier = modifier
            .width(dotPitch * totalCols)
            .height(dotPitch * rows),
    ) {
        val pitchPx = size.height / rows.toFloat()
        val dotRadius = pitchPx * 0.40f
        var colCursor = 0

        for (glyph in glyphs) {
            for (r in 0 until rows) {
                val rowBits = glyph.rows[r]
                for (c in 0 until glyph.cols) {
                    val isLit = ((rowBits ushr (glyph.cols - 1 - c)) and 1) != 0
                    if (isLit) {
                        val cx = (colCursor + c + 0.5f) * pitchPx
                        val cy = (r + 0.5f) * pitchPx
                        drawCircle(
                            color = Color.White.copy(alpha = 0.22f),
                            radius = dotRadius * 1.35f,
                            center = Offset(cx, cy),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = dotRadius,
                            center = Offset(cx, cy),
                        )
                    }
                }
            }
            colCursor += glyph.cols + 1
        }
    }
}

private class DotGlyph(
    val cols: Int,
    val rows: IntArray,
)

private val GLYPH_ZERO = DotGlyph(
    cols = 5,
    rows = intArrayOf(
        0b01110,
        0b10001,
        0b10001,
        0b10001,
        0b10001,
        0b10001,
        0b01110,
    ),
)

private val DOT_MATRIX_GLYPHS: Map<Char, DotGlyph> = mapOf(
    '0' to GLYPH_ZERO,
    '1' to DotGlyph(
        cols = 5,
        rows = intArrayOf(
            0b00100,
            0b01100,
            0b00100,
            0b00100,
            0b00100,
            0b00100,
            0b01110,
        ),
    ),
    '2' to DotGlyph(
        cols = 5,
        rows = intArrayOf(
            0b01110,
            0b10001,
            0b00001,
            0b00110,
            0b01000,
            0b10000,
            0b11111,
        ),
    ),
    '3' to DotGlyph(
        cols = 5,
        rows = intArrayOf(
            0b01110,
            0b10001,
            0b00001,
            0b00110,
            0b00001,
            0b10001,
            0b01110,
        ),
    ),
    '4' to DotGlyph(
        cols = 5,
        rows = intArrayOf(
            0b00010,
            0b00110,
            0b01010,
            0b10010,
            0b11111,
            0b00010,
            0b00010,
        ),
    ),
    '5' to DotGlyph(
        cols = 5,
        rows = intArrayOf(
            0b11111,
            0b10000,
            0b11110,
            0b00001,
            0b00001,
            0b10001,
            0b01110,
        ),
    ),
    '6' to DotGlyph(
        cols = 5,
        rows = intArrayOf(
            0b00110,
            0b01000,
            0b10000,
            0b11110,
            0b10001,
            0b10001,
            0b01110,
        ),
    ),
    '7' to DotGlyph(
        cols = 5,
        rows = intArrayOf(
            0b11111,
            0b00001,
            0b00010,
            0b00100,
            0b01000,
            0b01000,
            0b01000,
        ),
    ),
    '8' to DotGlyph(
        cols = 5,
        rows = intArrayOf(
            0b01110,
            0b10001,
            0b10001,
            0b01110,
            0b10001,
            0b10001,
            0b01110,
        ),
    ),
    '9' to DotGlyph(
        cols = 5,
        rows = intArrayOf(
            0b01110,
            0b10001,
            0b10001,
            0b01111,
            0b00001,
            0b00010,
            0b01100,
        ),
    ),
    ':' to DotGlyph(
        cols = 3,
        rows = intArrayOf(
            0b000,
            0b010,
            0b010,
            0b000,
            0b010,
            0b010,
            0b000,
        ),
    ),
)
