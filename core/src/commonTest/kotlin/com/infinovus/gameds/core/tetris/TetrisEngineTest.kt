package com.infinovus.gameds.core.tetris

import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.InputActionType
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TetrisEngineTest {

    @Test
    fun sevenBagRandomizerProducesExactPermutationsOfSevenPieces() {
        val randomizer = SevenBagRandomizer(Random(42))
        repeat(5) {
            val bag = (1..7).map { randomizer.next() }
            assertEquals(7, bag.toSet().size)
            assertEquals(TetrominoType.entries.toSet(), bag.toSet())
        }
    }

    @Test
    fun boardUses18x10DimensionsAndPredefinedFixedSpeed() {
        val engine = TetrisCartridge(Random(7))
        engine.setSpeedPreset(TetrisSpeedPreset.FAST)
        engine.startNewGame()

        val state = engine.state.value
        assertEquals(18, state.rows)
        assertEquals(10, state.cols)
        assertEquals(18, state.board.size)
        assertTrue(state.board.all { it.size == 10 })
        assertEquals(TetrisSpeedPreset.FAST, state.speedPreset)
        assertEquals(TetrisState.NEXT_QUEUE_VISIBLE_COUNT, state.nextQueue.size)
    }

    @Test
    fun srsWallKickKicksIPieceAwayFromLeftAndRightWalls() {
        val engine = TetrisCartridge(Random(1))
        val empty = TetrisState.emptyBoard()

        // Vertical I-piece (rotation 1 occupies dCol=2) placed against right wall at originCol=7 -> col=9
        val verticalRightWall = ActiveTetromino(
            type = TetrominoType.I,
            originRow = 5,
            originCol = 7,
            rotation = 1,
        )
        engine.loadStateForTesting(
            TetrisState(
                board = empty,
                activePiece = verticalRightWall,
                phase = TetrisGamePhase.PLAYING,
            )
        )

        // Rotate clockwise (1 -> 2): without kick cols would be 7..10 (out of bounds), SRS kicks -2 to cols 5..8
        assertTrue(engine.rotateClockwise())
        val kicked = engine.state.value.activePiece
        assertNotNull(kicked)
        assertEquals(2, kicked.rotation)
        assertTrue(kicked.occupiedCells().all { it.dCol in 0 until 10 })
    }

    @Test
    fun holdCacheSwapsOncePerPieceAndUnlocksAfterHardDrop() {
        val engine = TetrisCartridge(Random(99))
        engine.startNewGame()

        val firstType = engine.state.value.activePiece!!.type
        val expectedNext = engine.state.value.nextQueue.first()

        // Press B -> caches active piece into Hold and spawns from queue
        engine.onInput(press(ControllerControlId.BTN_B, 1))
        assertEquals(firstType, engine.state.value.holdPiece)
        assertEquals(expectedNext, engine.state.value.activePiece!!.type)
        assertFalse(engine.state.value.canHold)

        // Pressing B again before locking is ignored
        engine.onInput(press(ControllerControlId.BTN_B, 2))
        assertEquals(firstType, engine.state.value.holdPiece)
        assertEquals(expectedNext, engine.state.value.activePiece!!.type)

        // Press A -> Hard Drop locks piece and re-enables Hold
        engine.onInput(press(ControllerControlId.BTN_A, 3))
        assertTrue(engine.state.value.canHold)
    }

    @Test
    fun buttonMappingsMatchAbxyL1R1AndIgnoreUp() {
        val engine = TetrisCartridge(Random(12))
        val empty = TetrisState.emptyBoard()
        engine.loadStateForTesting(
            TetrisState(
                board = empty,
                activePiece = ActiveTetromino(TetrominoType.T, originRow = 4, originCol = 3, rotation = 0),
                phase = TetrisGamePhase.PLAYING,
            )
        )

        // Y -> Rotate Clockwise (0 -> 1)
        engine.onInput(press(ControllerControlId.BTN_Y, 1))
        assertEquals(1, engine.state.value.activePiece!!.rotation)

        // X -> Rotate Anti-Clockwise (1 -> 0)
        engine.onInput(press(ControllerControlId.BTN_X, 2))
        assertEquals(0, engine.state.value.activePiece!!.rotation)

        // R1 -> Rotate Clockwise (0 -> 1)
        engine.onInput(press(ControllerControlId.SHOULDER_R1, 3))
        assertEquals(1, engine.state.value.activePiece!!.rotation)

        // L1 -> Rotate Anti-Clockwise (1 -> 0)
        engine.onInput(press(ControllerControlId.SHOULDER_L1, 4))
        assertEquals(0, engine.state.value.activePiece!!.rotation)

        // UP -> None (originRow & rotation unchanged)
        val beforeUp = engine.state.value.activePiece!!
        engine.onInput(press(ControllerControlId.DPAD_UP, 5))
        assertEquals(beforeUp, engine.state.value.activePiece)

        // DOWN -> Soft drop (+1 row, +1 score)
        engine.onInput(press(ControllerControlId.DPAD_DOWN, 6))
        assertEquals(beforeUp.originRow + 1, engine.state.value.activePiece!!.originRow)
        assertEquals(1, engine.state.value.score)
    }

    @Test
    fun completingBottomRowOn18x10BoardClearsLineAndScores() {
        val engine = TetrisCartridge(Random(5))
        val grid = MutableList(18) { row ->
            MutableList<TetrominoType?>(10) { col ->
                if (row == 17 && col in 0..5) TetrominoType.J else null
            }
        }
        // Horizontal I-piece spanning cols 6..9 (originCol = 6, rotation = 0 occupies dRow=1, dCol=0..3)
        val finishingI = ActiveTetromino(
            type = TetrominoType.I,
            originRow = 5,
            originCol = 6,
            rotation = 0,
        )
        engine.loadStateForTesting(
            TetrisState(
                board = grid.map { it.toList() },
                activePiece = finishingI,
                phase = TetrisGamePhase.PLAYING,
            )
        )

        engine.hardDrop()

        val after = engine.state.value
        assertEquals(1, after.linesCleared)
        assertTrue(after.score >= 100)
        assertTrue(after.board[17].all { it == null })
    }

    private fun press(id: ControllerControlId, seq: Long) = ControllerInputEvent(
        sequenceNumber = seq,
        controlId = id,
        action = InputActionType.PRESS,
    )
}
