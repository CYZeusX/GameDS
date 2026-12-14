package com.infinovus.gameds.core.tetris

/**
 * Standard Guideline Super Rotation System (SRS) piece orientations and 5-point wall kick tables.
 * Note: Grid rows increase downward (+dRow = down, -dRow = up), whereas standard SRS tables
 * express vertical kick offsets with +y = up, so dRow = -srsY.
 */
object SrsTables {

    fun shapeCells(type: TetrominoType, rotation: Int): List<GridOffset> {
        val rot = ((rotation % 4) + 4) % 4
        return when (type) {
            TetrominoType.I -> I_SHAPES[rot]
            TetrominoType.O -> O_SHAPES[rot]
            TetrominoType.T -> T_SHAPES[rot]
            TetrominoType.S -> S_SHAPES[rot]
            TetrominoType.Z -> Z_SHAPES[rot]
            TetrominoType.J -> J_SHAPES[rot]
            TetrominoType.L -> L_SHAPES[rot]
        }
    }

    fun wallKickOffsets(
        type: TetrominoType,
        fromRotation: Int,
        toRotation: Int,
    ): List<GridOffset> {
        val from = ((fromRotation % 4) + 4) % 4
        val to = ((toRotation % 4) + 4) % 4
        if (type == TetrominoType.O || from == to) {
            return listOf(GridOffset(0, 0))
        }
        val key = (from shl 2) or to
        val table = if (type == TetrominoType.I) I_WALL_KICKS else JLSTZ_WALL_KICKS
        return table[key] ?: listOf(GridOffset(0, 0))
    }

    private fun srsKick(dx: Int, dyUp: Int): GridOffset = GridOffset(dRow = -dyUp, dCol = dx)

    private fun transKey(from: Int, to: Int): Int = (from shl 2) or to

    private val I_SHAPES: List<List<GridOffset>> = listOf(
        listOf(GridOffset(1, 0), GridOffset(1, 1), GridOffset(1, 2), GridOffset(1, 3)),
        listOf(GridOffset(0, 2), GridOffset(1, 2), GridOffset(2, 2), GridOffset(3, 2)),
        listOf(GridOffset(2, 0), GridOffset(2, 1), GridOffset(2, 2), GridOffset(2, 3)),
        listOf(GridOffset(0, 1), GridOffset(1, 1), GridOffset(2, 1), GridOffset(3, 1)),
    )

    private val O_SHAPES: List<List<GridOffset>> = List(4) {
        listOf(GridOffset(0, 1), GridOffset(0, 2), GridOffset(1, 1), GridOffset(1, 2))
    }

    private val T_SHAPES: List<List<GridOffset>> = listOf(
        listOf(GridOffset(0, 1), GridOffset(1, 0), GridOffset(1, 1), GridOffset(1, 2)),
        listOf(GridOffset(0, 1), GridOffset(1, 1), GridOffset(1, 2), GridOffset(2, 1)),
        listOf(GridOffset(1, 0), GridOffset(1, 1), GridOffset(1, 2), GridOffset(2, 1)),
        listOf(GridOffset(0, 1), GridOffset(1, 0), GridOffset(1, 1), GridOffset(2, 1)),
    )

    private val S_SHAPES: List<List<GridOffset>> = listOf(
        listOf(GridOffset(0, 1), GridOffset(0, 2), GridOffset(1, 0), GridOffset(1, 1)),
        listOf(GridOffset(0, 1), GridOffset(1, 1), GridOffset(1, 2), GridOffset(2, 2)),
        listOf(GridOffset(1, 1), GridOffset(1, 2), GridOffset(2, 0), GridOffset(2, 1)),
        listOf(GridOffset(0, 0), GridOffset(1, 0), GridOffset(1, 1), GridOffset(2, 1)),
    )

    private val Z_SHAPES: List<List<GridOffset>> = listOf(
        listOf(GridOffset(0, 0), GridOffset(0, 1), GridOffset(1, 1), GridOffset(1, 2)),
        listOf(GridOffset(0, 2), GridOffset(1, 1), GridOffset(1, 2), GridOffset(2, 1)),
        listOf(GridOffset(1, 0), GridOffset(1, 1), GridOffset(2, 1), GridOffset(2, 2)),
        listOf(GridOffset(0, 1), GridOffset(1, 0), GridOffset(1, 1), GridOffset(2, 0)),
    )

    private val J_SHAPES: List<List<GridOffset>> = listOf(
        listOf(GridOffset(0, 0), GridOffset(1, 0), GridOffset(1, 1), GridOffset(1, 2)),
        listOf(GridOffset(0, 1), GridOffset(0, 2), GridOffset(1, 1), GridOffset(2, 1)),
        listOf(GridOffset(1, 0), GridOffset(1, 1), GridOffset(1, 2), GridOffset(2, 2)),
        listOf(GridOffset(0, 1), GridOffset(1, 1), GridOffset(2, 0), GridOffset(2, 1)),
    )

    private val L_SHAPES: List<List<GridOffset>> = listOf(
        listOf(GridOffset(0, 2), GridOffset(1, 0), GridOffset(1, 1), GridOffset(1, 2)),
        listOf(GridOffset(0, 1), GridOffset(1, 1), GridOffset(2, 1), GridOffset(2, 2)),
        listOf(GridOffset(1, 0), GridOffset(1, 1), GridOffset(1, 2), GridOffset(2, 0)),
        listOf(GridOffset(0, 0), GridOffset(0, 1), GridOffset(1, 1), GridOffset(2, 1)),
    )

    private val JLSTZ_WALL_KICKS: Map<Int, List<GridOffset>> = mapOf(
        transKey(0, 1) to listOf(srsKick(0, 0), srsKick(-1, 0), srsKick(-1, +1), srsKick(0, -2), srsKick(-1, -2)),
        transKey(1, 0) to listOf(srsKick(0, 0), srsKick(+1, 0), srsKick(+1, -1), srsKick(0, +2), srsKick(+1, +2)),
        transKey(1, 2) to listOf(srsKick(0, 0), srsKick(+1, 0), srsKick(+1, -1), srsKick(0, +2), srsKick(+1, +2)),
        transKey(2, 1) to listOf(srsKick(0, 0), srsKick(-1, 0), srsKick(-1, +1), srsKick(0, -2), srsKick(-1, -2)),
        transKey(2, 3) to listOf(srsKick(0, 0), srsKick(+1, 0), srsKick(+1, +1), srsKick(0, -2), srsKick(+1, -2)),
        transKey(3, 2) to listOf(srsKick(0, 0), srsKick(-1, 0), srsKick(-1, -1), srsKick(0, +2), srsKick(-1, +2)),
        transKey(3, 0) to listOf(srsKick(0, 0), srsKick(-1, 0), srsKick(-1, -1), srsKick(0, +2), srsKick(-1, +2)),
        transKey(0, 3) to listOf(srsKick(0, 0), srsKick(+1, 0), srsKick(+1, +1), srsKick(0, -2), srsKick(+1, -2)),
    )

    private val I_WALL_KICKS: Map<Int, List<GridOffset>> = mapOf(
        transKey(0, 1) to listOf(srsKick(0, 0), srsKick(-2, 0), srsKick(+1, 0), srsKick(-2, -1), srsKick(+1, +2)),
        transKey(1, 0) to listOf(srsKick(0, 0), srsKick(+2, 0), srsKick(-1, 0), srsKick(+2, +1), srsKick(-1, -2)),
        transKey(1, 2) to listOf(srsKick(0, 0), srsKick(-1, 0), srsKick(+2, 0), srsKick(-1, +2), srsKick(+2, -1)),
        transKey(2, 1) to listOf(srsKick(0, 0), srsKick(+1, 0), srsKick(-2, 0), srsKick(+1, -2), srsKick(-2, +1)),
        transKey(2, 3) to listOf(srsKick(0, 0), srsKick(+2, 0), srsKick(-1, 0), srsKick(+2, +1), srsKick(-1, -2)),
        transKey(3, 2) to listOf(srsKick(0, 0), srsKick(-2, 0), srsKick(+1, 0), srsKick(-2, -1), srsKick(+1, +2)),
        transKey(3, 0) to listOf(srsKick(0, 0), srsKick(+1, 0), srsKick(-2, 0), srsKick(+1, -2), srsKick(-2, +1)),
        transKey(0, 3) to listOf(srsKick(0, 0), srsKick(-1, 0), srsKick(+2, 0), srsKick(-1, +2), srsKick(+2, -1)),
    )
}
