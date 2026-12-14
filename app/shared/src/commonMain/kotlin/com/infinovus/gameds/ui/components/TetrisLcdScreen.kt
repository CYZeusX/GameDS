package com.infinovus.gameds.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinovus.gameds.core.tetris.GridOffset
import com.infinovus.gameds.core.tetris.SrsTables
import com.infinovus.gameds.core.tetris.TetrisGamePhase
import com.infinovus.gameds.core.tetris.TetrisSpeedPreset
import com.infinovus.gameds.core.tetris.TetrisState
import com.infinovus.gameds.core.tetris.TetrominoType
import com.infinovus.gameds.presentation.TetrisBlockRenderStyle
import com.infinovus.gameds.ui.theme.GameDsPalette
import gameds.app.shared.generated.resources.Res
import gameds.app.shared.generated.resources.tetris_game_over_retry
import gameds.app.shared.generated.resources.tetris_game_over_title
import gameds.app.shared.generated.resources.tetris_hud_hold_label
import gameds.app.shared.generated.resources.tetris_hud_lines_label
import gameds.app.shared.generated.resources.tetris_hud_next_label
import gameds.app.shared.generated.resources.tetris_hud_score_label
import gameds.app.shared.generated.resources.tetris_speed_fast
import gameds.app.shared.generated.resources.tetris_speed_format
import gameds.app.shared.generated.resources.tetris_speed_normal
import gameds.app.shared.generated.resources.tetris_speed_slow
import gameds.app.shared.generated.resources.tetris_speed_turbo
import gameds.app.shared.generated.resources.tetris_start_button
import gameds.app.shared.generated.resources.tetris_wireless_linked_badge
import org.jetbrains.compose.resources.stringResource

private val LcdScreenShape = RoundedCornerShape(
    topStart = 20.dp,
    topEnd = 20.dp,
    bottomStart = 20.dp,
    bottomEnd = 46.dp,
)

@Composable
fun TetrisLcdScreen(
    tetrisState: TetrisState,
    isLightBackground: Boolean,
    blockRenderStyle: TetrisBlockRenderStyle,
    connectedControllerName: String,
    onStartGame: () -> Unit,
    onCycleSpeed: () -> Unit,
    onRestartGame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bezelBorderColor = if (isLightBackground) {
        GameDsPalette.LightLcdBezelBorder
    } else {
        GameDsPalette.DarkLcdBezelBorder
    }

    Box(
        modifier = modifier
            .clip(LcdScreenShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(GameDsPalette.LcdOliveEnd, GameDsPalette.LcdOliveStart),
                )
            )
            .border(width = 5.dp, color = bezelBorderColor, shape = LcdScreenShape),
    ) {
        if (tetrisState.phase == TetrisGamePhase.START_MENU) {
            TetrisStartMenuLcdContent(
                speedPreset = tetrisState.speedPreset,
                onCycleSpeed = onCycleSpeed,
                onStartGame = onStartGame,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            TetrisGameplayLcdContent(
                tetrisState = tetrisState,
                blockRenderStyle = blockRenderStyle,
                connectedControllerName = connectedControllerName,
                onRestartGame = onRestartGame,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun TetrisStartMenuLcdContent(
    speedPreset: TetrisSpeedPreset,
    onCycleSpeed: () -> Unit,
    onStartGame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speedName = when (speedPreset) {
        TetrisSpeedPreset.SLOW -> stringResource(Res.string.tetris_speed_slow)
        TetrisSpeedPreset.NORMAL -> stringResource(Res.string.tetris_speed_normal)
        TetrisSpeedPreset.FAST -> stringResource(Res.string.tetris_speed_fast)
        TetrisSpeedPreset.TURBO -> stringResource(Res.string.tetris_speed_turbo)
    }
    val speedLabel = stringResource(Res.string.tetris_speed_format, speedName)
    val startLabel = stringResource(Res.string.tetris_start_button)

    Column(
        modifier = modifier
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Iconic T-Shaped Tetris Grid Artwork + 6 Flanking Tetrominoes
        TetrisTitleHeroCanvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 4.dp),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(bottom = 6.dp),
        ) {
            // Predefined Falling Speed Selector Pill (tap to cycle Slow / Normal / Fast / Turbo before starting)
            val speedShape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .clip(speedShape)
                    .background(GameDsPalette.LcdPanelWell)
                    .border(1.5.dp, GameDsPalette.LcdInkDark.copy(alpha = 0.72f), speedShape)
                    .clickable(role = Role.Button, onClick = onCycleSpeed)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = speedLabel,
                    color = GameDsPalette.LcdInkDark,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }

            // Rounded Dark-Bordered "Tetris!" Start Button matching sample Images 5-8
            val btnShape = RoundedCornerShape(15.dp)
            Box(
                modifier = Modifier
                    .clip(btnShape)
                    .background(GameDsPalette.LcdOliveEnd.copy(alpha = 0.55f))
                    .border(width = 3.dp, color = GameDsPalette.LcdInkDark, shape = btnShape)
                    .clickable(role = Role.Button, onClick = onStartGame)
                    .padding(horizontal = 28.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = startLabel,
                    color = GameDsPalette.LcdInkDark,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    letterSpacing = 1.sp,
                )
            }
        }
    }
}

/**
 * Renders the T-shaped royal-blue-bordered Tetris grid filled with colorful emoji blocks
 * and flanked by the 6 classic tetrominoes on the olive background, matching Images 5-8.
 */
@Composable
private fun TetrisTitleHeroCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        // Bounding layout: 18 virtual columns wide (4 left flank + 10 T-grid + 4 right flank), 10 rows tall
        val cell = minOf(size.width / 19.5f, size.height / 10.2f)
        val tWidth = cell * 10f
        val tHeight = cell * 9f
        val tLeft = (size.width - tWidth) / 2f
        val tTop = (size.height - tHeight) / 2f

        val stemLeft = tLeft + cell * 3f
        val stemRight = tLeft + cell * 7f
        val barBottom = tTop + cell * 3f
        val tBottom = tTop + tHeight
        val tRight = tLeft + tWidth

        val tOutlinePath = Path().apply {
            moveTo(tLeft, tTop)
            lineTo(tRight, tTop)
            lineTo(tRight, barBottom)
            lineTo(stemRight, barBottom)
            lineTo(stemRight, tBottom)
            lineTo(stemLeft, tBottom)
            lineTo(stemLeft, barBottom)
            lineTo(tLeft, barBottom)
            close()
        }

        // Fill T interior pure black
        drawPath(path = tOutlinePath, color = GameDsPalette.LcdGridBlack)

        // Subtle grid lines inside T top bar (rows 0..2, cols 0..9) & stem (rows 3..8, cols 3..6)
        val lineStroke = 1.dp.toPx()
        for (r in 1..2) {
            val y = tTop + r * cell
            drawLine(GameDsPalette.LcdGridLine, Offset(tLeft, y), Offset(tRight, y), lineStroke)
        }
        for (r in 3..8) {
            val y = tTop + r * cell
            drawLine(GameDsPalette.LcdGridLine, Offset(stemLeft, y), Offset(stemRight, y), lineStroke)
        }
        for (c in 1..9) {
            val x = tLeft + c * cell
            val bottomY = if (c in 3..6) tBottom else barBottom
            drawLine(GameDsPalette.LcdGridLine, Offset(x, tTop), Offset(x, bottomY), lineStroke)
        }

        // Stacked colorful emoji blocks inside the T-logo matching the sample artwork
        val tLogoBlocks: List<Triple<Int, Int, TetrominoType>> = listOf(
            // Top bar left/right blocks
            Triple(1, 0, TetrominoType.Z),
            Triple(2, 0, TetrominoType.Z),
            Triple(2, 1, TetrominoType.Z),
            Triple(0, 8, TetrominoType.O),
            Triple(0, 9, TetrominoType.O),
            Triple(1, 8, TetrominoType.O),
            Triple(1, 9, TetrominoType.O),
            Triple(2, 7, TetrominoType.S),
            Triple(2, 8, TetrominoType.S),
            // Falling yellow piece in upper T stem
            Triple(1, 4, TetrominoType.O),
            Triple(1, 5, TetrominoType.O),
            Triple(2, 4, TetrominoType.O),
            Triple(2, 5, TetrominoType.O),
            // Lower stem stack
            Triple(5, 3, TetrominoType.J),
            Triple(6, 3, TetrominoType.J),
            Triple(6, 4, TetrominoType.J),
            Triple(6, 5, TetrominoType.J),
            Triple(5, 6, TetrominoType.I),
            Triple(6, 6, TetrominoType.I),
            Triple(7, 6, TetrominoType.I),
            Triple(8, 6, TetrominoType.I),
            Triple(7, 3, TetrominoType.L),
            Triple(7, 4, TetrominoType.S),
            Triple(7, 5, TetrominoType.O),
            Triple(8, 3, TetrominoType.L),
            Triple(8, 4, TetrominoType.T),
            Triple(8, 5, TetrominoType.T),
        )
        for (entry in tLogoBlocks) {
            val r = entry.first
            val c = entry.second
            val type = entry.third
            drawEmojiBevelBlock(
                type = type,
                topLeft = Offset(tLeft + c * cell, tTop + r * cell),
                cellSize = cell,
                alpha = 1f,
            )
        }

        // Royal-blue T-logo border
        drawPath(
            path = tOutlinePath,
            color = GameDsPalette.TitleLogoBorderBlue,
            style = Stroke(width = (cell * 0.22f).coerceAtLeast(2.5.dp.toPx()), join = StrokeJoin.Round),
        )

        // Flanking mini tetrominoes outside the T-grid (Left: J, S, vertical I; Right: O, Z, L)
        val miniCell = cell * 0.76f
        val leftX = (tLeft - miniCell * 3.5f).coerceAtLeast(miniCell * 0.4f)
        val rightX = (tRight + miniCell * 1.0f).coerceAtMost(size.width - miniCell * 3.2f)

        // Left Top: Blue J
        drawMiniShape(
            type = TetrominoType.J,
            cells = listOf(GridOffset(0, 1), GridOffset(1, 1), GridOffset(2, 0), GridOffset(2, 1)),
            origin = Offset(leftX + miniCell * 0.4f, tTop + cell * 2.8f),
            cellSize = miniCell,
        )
        // Left Middle: Green S
        drawMiniShape(
            type = TetrominoType.S,
            cells = listOf(GridOffset(0, 1), GridOffset(0, 2), GridOffset(1, 0), GridOffset(1, 1)),
            origin = Offset(leftX, tTop + cell * 5.2f),
            cellSize = miniCell,
        )
        // Left Bottom: White vertical I
        drawMiniShape(
            type = TetrominoType.I,
            cells = listOf(GridOffset(0, 0), GridOffset(1, 0), GridOffset(2, 0), GridOffset(3, 0)),
            origin = Offset(leftX + miniCell * 1.1f, tTop + cell * 6.8f),
            cellSize = miniCell * 0.85f,
        )

        // Right Top: Yellow O
        drawMiniShape(
            type = TetrominoType.O,
            cells = listOf(GridOffset(0, 0), GridOffset(0, 1), GridOffset(1, 0), GridOffset(1, 1)),
            origin = Offset(rightX + miniCell * 0.3f, tTop + cell * 3.1f),
            cellSize = miniCell,
        )
        // Right Middle: Red Z
        drawMiniShape(
            type = TetrominoType.Z,
            cells = listOf(GridOffset(0, 0), GridOffset(0, 1), GridOffset(1, 1), GridOffset(1, 2)),
            origin = Offset(rightX, tTop + cell * 5.2f),
            cellSize = miniCell,
        )
        // Right Bottom: Orange L
        drawMiniShape(
            type = TetrominoType.L,
            cells = listOf(GridOffset(0, 0), GridOffset(1, 0), GridOffset(2, 0), GridOffset(2, 1)),
            origin = Offset(rightX + miniCell * 0.4f, tTop + cell * 6.9f),
            cellSize = miniCell * 0.9f,
        )
    }
}

private fun DrawScope.drawMiniShape(
    type: TetrominoType,
    cells: List<GridOffset>,
    origin: Offset,
    cellSize: Float,
) {
    for (offset in cells) {
        drawEmojiBevelBlock(
            type = type,
            topLeft = Offset(origin.x + offset.dCol * cellSize, origin.y + offset.dRow * cellSize),
            cellSize = cellSize,
            alpha = 1f,
        )
    }
}

@Composable
private fun TetrisGameplayLcdContent(
    tetrisState: TetrisState,
    blockRenderStyle: TetrisBlockRenderStyle,
    connectedControllerName: String,
    onRestartGame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        // Fit the strict 18x10 playfield cleanly while guaranteeing side panels for Hold/Score & Next/Lines
        val maxGridWidthByAspect = maxHeight * (TetrisState.BOARD_COLS.toFloat() / TetrisState.BOARD_ROWS.toFloat())
        val maxGridWidthByPanels = maxWidth * 0.56f
        val gridWidth: Dp = minOf(maxGridWidthByAspect, maxGridWidthByPanels)
        val gridHeight: Dp = gridWidth * (TetrisState.BOARD_ROWS.toFloat() / TetrisState.BOARD_COLS.toFloat())

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // LEFT OLIVE PANEL: Hold Cache + Score
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Hold Piece Box
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(Res.string.tetris_hud_hold_label),
                        color = GameDsPalette.LcdInkDark,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    MiniTetrominoWell(
                        pieces = listOfNotNull(tetrisState.holdPiece),
                        dimmed = !tetrisState.canHold,
                        blockRenderStyle = blockRenderStyle,
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .height(42.dp),
                    )
                }

                // Score Readout (centered vertically like Images 1 & 2)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(Res.string.tetris_hud_score_label),
                        color = GameDsPalette.LcdInkDark,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = tetrisState.score.toString(),
                        color = GameDsPalette.LcdInkDark,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                    )
                }

                // Optional Wireless Controller Connected Indicator
                if (connectedControllerName.isNotBlank()) {
                    Text(
                        text = stringResource(Res.string.tetris_wireless_linked_badge, connectedControllerName),
                        color = GameDsPalette.LcdInkDark.copy(alpha = 0.85f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                } else {
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // CENTER 18x10 PLAYFIELD
            Box(
                modifier = Modifier
                    .size(width = gridWidth, height = gridHeight)
                    .background(GameDsPalette.LcdGridBlack)
                    .border(width = 1.dp, color = GameDsPalette.LcdGridLine),
            ) {
                TetrisBoard18x10Canvas(
                    tetrisState = tetrisState,
                    blockRenderStyle = blockRenderStyle,
                    gridWidth = gridWidth,
                    gridHeight = gridHeight,
                    modifier = Modifier.fillMaxSize(),
                )

                if (tetrisState.phase == TetrisGamePhase.GAME_OVER) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xCC080808)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(10.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.tetris_game_over_title),
                                color = GameDsPalette.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                textAlign = TextAlign.Center,
                            )
                            val retryShape = RoundedCornerShape(50)
                            Box(
                                modifier = Modifier
                                    .clip(retryShape)
                                    .background(GameDsPalette.ModalPillFill)
                                    .border(1.5.dp, GameDsPalette.FaceButtonY, retryShape)
                                    .clickable(role = Role.Button, onClick = onRestartGame)
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = stringResource(Res.string.tetris_game_over_retry),
                                    color = GameDsPalette.FaceButtonY,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }

            // RIGHT OLIVE PANEL: Next Queue + Lines
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Next 3 Queue Box
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(Res.string.tetris_hud_next_label),
                        color = GameDsPalette.LcdInkDark,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    MiniTetrominoWell(
                        pieces = tetrisState.nextQueue.take(3),
                        dimmed = false,
                        blockRenderStyle = blockRenderStyle,
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .height(94.dp),
                    )
                }

                // Lines Readout
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(Res.string.tetris_hud_lines_label),
                        color = GameDsPalette.LcdInkDark,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = tetrisState.linesCleared.toString(),
                        color = GameDsPalette.LcdInkDark,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))
            }
        }
    }
}

@Composable
private fun MiniTetrominoWell(
    pieces: List<TetrominoType>,
    dimmed: Boolean,
    blockRenderStyle: TetrisBlockRenderStyle,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(GameDsPalette.LcdGridBlack.copy(alpha = 0.78f))
            .border(1.5.dp, GameDsPalette.LcdInkDark.copy(alpha = 0.75f), shape)
            .padding(4.dp),
    ) {
        if (pieces.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val slotCount = pieces.size.coerceAtLeast(1)
                val slotHeight = size.height / slotCount.toFloat()
                val alpha = if (dimmed) 0.42f else 1f

                pieces.forEachIndexed { index, type ->
                    val cells = SrsTables.shapeCells(type, rotation = 0)
                    val minR = cells.minOf { it.dRow }
                    val maxR = cells.maxOf { it.dRow }
                    val minC = cells.minOf { it.dCol }
                    val maxC = cells.maxOf { it.dCol }
                    val rowsSpan = (maxR - minR + 1).coerceAtLeast(1)
                    val colsSpan = (maxC - minC + 1).coerceAtLeast(1)

                    val cell = minOf(
                        (size.width * 0.84f) / 4f,
                        (slotHeight * 0.80f) / rowsSpan.toFloat().coerceAtLeast(2f),
                    )
                    val pieceW = colsSpan * cell
                    val pieceH = rowsSpan * cell
                    val startX = (size.width - pieceW) / 2f
                    val startY = index * slotHeight + (slotHeight - pieceH) / 2f

                    for (offset in cells) {
                        val x = startX + (offset.dCol - minC) * cell
                        val y = startY + (offset.dRow - minR) * cell
                        drawEmojiBevelBlock(
                            type = type,
                            topLeft = Offset(x, y),
                            cellSize = cell,
                            alpha = alpha,
                            flatEmojiTint = blockRenderStyle == TetrisBlockRenderStyle.EMOJI_GLYPH,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TetrisBoard18x10Canvas(
    tetrisState: TetrisState,
    blockRenderStyle: TetrisBlockRenderStyle,
    gridWidth: Dp,
    gridHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val rows = TetrisState.BOARD_ROWS // 18
    val cols = TetrisState.BOARD_COLS // 10

    Box(modifier = modifier) {
        // 1. Always render crisp 18x10 grid lines (and beveled emoji blocks or ghost blocks)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / cols.toFloat()
            val cellH = size.height / rows.toFloat()
            val stroke = 1.dp.toPx()

            // Horizontal grid lines (1..17)
            for (r in 1 until rows) {
                val y = r * cellH
                drawLine(
                    color = GameDsPalette.LcdGridLine,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = stroke,
                )
            }
            // Vertical grid lines (1..9)
            for (c in 1 until cols) {
                val x = c * cellW
                drawLine(
                    color = GameDsPalette.LcdGridLine,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = stroke,
                )
            }

            // Ghost piece (~34% alpha translucent landing preview matching Images 1 & 2)
            val active = tetrisState.activePiece
            if (active != null) {
                for (ghostCell in tetrisState.ghostCells()) {
                    if (ghostCell.dRow in 0 until rows && ghostCell.dCol in 0 until cols) {
                        drawEmojiBevelBlock(
                            type = active.type,
                            topLeft = Offset(ghostCell.dCol * cellW, ghostCell.dRow * cellH),
                            cellSize = minOf(cellW, cellH),
                            cellWidth = cellW,
                            cellHeight = cellH,
                            alpha = 0.33f,
                        )
                    }
                }
            }

            if (blockRenderStyle == TetrisBlockRenderStyle.EMOJI_BEVEL) {
                // Locked board cells
                for (r in 0 until rows) {
                    val rowList = tetrisState.board.getOrNull(r) ?: continue
                    for (c in 0 until cols) {
                        val lockedType = rowList.getOrNull(c) ?: continue
                        drawEmojiBevelBlock(
                            type = lockedType,
                            topLeft = Offset(c * cellW, r * cellH),
                            cellSize = minOf(cellW, cellH),
                            cellWidth = cellW,
                            cellHeight = cellH,
                            alpha = 1f,
                        )
                    }
                }

                // Active falling tetromino
                if (active != null) {
                    for (cell in active.occupiedCells()) {
                        if (cell.dRow in 0 until rows && cell.dCol in 0 until cols) {
                            drawEmojiBevelBlock(
                                type = active.type,
                                topLeft = Offset(cell.dCol * cellW, cell.dRow * cellH),
                                cellSize = minOf(cellW, cellH),
                                cellWidth = cellW,
                                cellHeight = cellH,
                                alpha = 1f,
                            )
                        }
                    }
                }
            }
        }

        // 2. Unicode Colored Square Emoji glyph mode (⬜ 🟨 🟪 🟩 🟥 🟦 🟧)
        if (blockRenderStyle == TetrisBlockRenderStyle.EMOJI_GLYPH) {
            val cellWidthDp = gridWidth / cols
            val cellHeightDp = gridHeight / rows
            val fontSizeSp = with(LocalDensity.current) {
                (minOf(cellWidthDp, cellHeightDp).toPx() * 0.74f).toSp()
            }

            for (r in 0 until rows) {
                val rowList = tetrisState.board.getOrNull(r) ?: continue
                for (c in 0 until cols) {
                    val lockedType = rowList.getOrNull(c) ?: continue
                    EmojiGlyphCell(
                        emoji = lockedType.emojiSymbol,
                        x = cellWidthDp * c,
                        y = cellHeightDp * r,
                        cellW = cellWidthDp,
                        cellH = cellHeightDp,
                        fontSizeSp = fontSizeSp,
                    )
                }
            }

            val active = tetrisState.activePiece
            if (active != null) {
                for (cell in active.occupiedCells()) {
                    if (cell.dRow in 0 until rows && cell.dCol in 0 until cols) {
                        EmojiGlyphCell(
                            emoji = active.type.emojiSymbol,
                            x = cellWidthDp * cell.dCol,
                            y = cellHeightDp * cell.dRow,
                            cellW = cellWidthDp,
                            cellH = cellHeightDp,
                            fontSizeSp = fontSizeSp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmojiGlyphCell(
    emoji: String,
    x: Dp,
    y: Dp,
    cellW: Dp,
    cellH: Dp,
    fontSizeSp: androidx.compose.ui.unit.TextUnit,
) {
    Box(
        modifier = Modifier
            .offset(x = x, y = y)
            .size(width = cellW, height = cellH),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = emoji,
            fontSize = fontSizeSp,
            textAlign = TextAlign.Center,
            lineHeight = fontSizeSp,
        )
    }
}

/**
 * Draws a crisp colored-emoji rounded block (`⬜` `🟨` `🟪` `🟩` `🟥` `🟦` `🟧`) with subtle
 * glossy top-left highlight and bottom-right bevel matching the user's sample screenshots.
 */
private fun DrawScope.drawEmojiBevelBlock(
    type: TetrominoType,
    topLeft: Offset,
    cellSize: Float,
    cellWidth: Float = cellSize,
    cellHeight: Float = cellSize,
    alpha: Float = 1f,
    flatEmojiTint: Boolean = false,
) {
    val palette = GameDsPalette.emojiBlockPalette(type)
    val inset = (cellSize * 0.055f).coerceAtLeast(0.8f)
    val w = (cellWidth - inset * 2f).coerceAtLeast(2f)
    val h = (cellHeight - inset * 2f).coerceAtLeast(2f)
    val x = topLeft.x + inset
    val y = topLeft.y + inset
    val corner = CornerRadius(cellSize * 0.19f, cellSize * 0.19f)

    if (flatEmojiTint) {
        drawRoundRect(
            color = palette.fill.copy(alpha = alpha),
            topLeft = Offset(x, y),
            size = Size(w, h),
            cornerRadius = corner,
        )
        return
    }

    // Base shadow bevel layer
    drawRoundRect(
        color = palette.bottomShadow.copy(alpha = alpha),
        topLeft = Offset(x, y),
        size = Size(w, h),
        cornerRadius = corner,
    )

    // Top-left glossy highlight layer
    val bevel = (cellSize * 0.11f).coerceAtLeast(1f)
    drawRoundRect(
        color = palette.topHighlight.copy(alpha = alpha),
        topLeft = Offset(x, y),
        size = Size((w - bevel * 0.85f).coerceAtLeast(1f), (h - bevel * 0.85f).coerceAtLeast(1f)),
        cornerRadius = corner,
    )

    // Main emoji square fill
    drawRoundRect(
        color = palette.fill.copy(alpha = alpha),
        topLeft = Offset(x + bevel * 0.55f, y + bevel * 0.55f),
        size = Size((w - bevel * 1.45f).coerceAtLeast(1f), (h - bevel * 1.45f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(cellSize * 0.14f, cellSize * 0.14f),
    )
}
