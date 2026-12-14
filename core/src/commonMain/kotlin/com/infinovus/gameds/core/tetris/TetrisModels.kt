package com.infinovus.gameds.core.tetris

data class GridOffset(
    val dRow: Int,
    val dCol: Int,
)

enum class TetrominoType(
    val emojiSymbol: String,
    val spawnColOffset: Int,
) {
    I(emojiSymbol = "\u2B1C", spawnColOffset = 3), // ⬜
    O(emojiSymbol = "\uD83D\uDFE8", spawnColOffset = 3), // 🟨
    T(emojiSymbol = "\uD83D\uDFEA", spawnColOffset = 3), // 🟪
    S(emojiSymbol = "\uD83D\uDFE9", spawnColOffset = 3), // 🟩
    Z(emojiSymbol = "\uD83D\uDFE5", spawnColOffset = 3), // 🟥
    J(emojiSymbol = "\uD83D\uDFE6", spawnColOffset = 3), // 🟦
    L(emojiSymbol = "\uD83D\uDFE7", spawnColOffset = 3), // 🟧
}

enum class TetrisSpeedPreset(
    val dropIntervalMillis: Long,
) {
    SLOW(dropIntervalMillis = 850L),
    NORMAL(dropIntervalMillis = 550L),
    FAST(dropIntervalMillis = 340L),
    TURBO(dropIntervalMillis = 180L);

    fun next(): TetrisSpeedPreset {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class TetrisGamePhase {
    START_MENU,
    PLAYING,
    PAUSED,
    GAME_OVER,
}

data class ActiveTetromino(
    val type: TetrominoType,
    val originRow: Int,
    val originCol: Int,
    val rotation: Int = 0,
) {
    fun occupiedCells(): List<GridOffset> {
        return SrsTables.shapeCells(type, rotation).map { cell ->
            GridOffset(
                dRow = originRow + cell.dRow,
                dCol = originCol + cell.dCol,
            )
        }
    }
}

data class TetrisState(
    val rows: Int = BOARD_ROWS,
    val cols: Int = BOARD_COLS,
    val board: List<List<TetrominoType?>> = emptyBoard(),
    val activePiece: ActiveTetromino? = null,
    val ghostOriginRow: Int? = null,
    val holdPiece: TetrominoType? = null,
    val canHold: Boolean = true,
    val nextQueue: List<TetrominoType> = emptyList(),
    val score: Int = 0,
    val linesCleared: Int = 0,
    val speedPreset: TetrisSpeedPreset = TetrisSpeedPreset.NORMAL,
    val phase: TetrisGamePhase = TetrisGamePhase.START_MENU,
) {
    fun ghostCells(): List<GridOffset> {
        val piece = activePiece ?: return emptyList()
        val gRow = ghostOriginRow ?: return emptyList()
        return piece.copy(originRow = gRow).occupiedCells()
    }

    companion object {
        const val BOARD_ROWS: Int = 18
        const val BOARD_COLS: Int = 10
        const val NEXT_QUEUE_VISIBLE_COUNT: Int = 3

        fun emptyBoard(
            rows: Int = BOARD_ROWS,
            cols: Int = BOARD_COLS,
        ): List<List<TetrominoType?>> = List(rows) { List(cols) { null } }
    }
}
