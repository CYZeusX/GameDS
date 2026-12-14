package com.infinovus.gameds.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.infinovus.gameds.core.qr.QrMatrixGenerator
import kotlin.math.ceil

@Composable
fun QrCodeCanvas(
    content: String,
    accessibilityDescription: String,
    modifier: Modifier = Modifier,
    quietZoneModules: Int = 3,
) {
    val qrMatrix = remember(content) {
        runCatching { QrMatrixGenerator.encode(content) }.getOrNull()
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(10.dp)
            .semantics { contentDescription = accessibilityDescription },
    ) {
        if (qrMatrix != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val totalModules = qrMatrix.size + quietZoneModules * 2
                val cellSize = minOf(size.width, size.height) / totalModules.toFloat()
                // Slightly overlap by 0.5px to prevent anti-aliasing hairline gaps between modules
                val drawCell = ceil(cellSize).coerceAtLeast(cellSize + 0.4f)

                for (y in 0 until qrMatrix.size) {
                    for (x in 0 until qrMatrix.size) {
                        if (qrMatrix.isDark(x, y)) {
                            val left = (x + quietZoneModules) * cellSize
                            val top = (y + quietZoneModules) * cellSize
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(left, top),
                                size = Size(drawCell, drawCell),
                            )
                        }
                    }
                }
            }
        }
    }
}
