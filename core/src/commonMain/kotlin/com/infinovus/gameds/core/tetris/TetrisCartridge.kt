package com.infinovus.gameds.core.tetris

import com.infinovus.gameds.core.cartridge.GameCartridge
import com.infinovus.gameds.core.model.ControllerControlId
import com.infinovus.gameds.core.model.ControllerInputEvent
import com.infinovus.gameds.core.model.ControllerSpec
import com.infinovus.gameds.core.model.InputActionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

class SevenBagRandomizer(
    private val random: Random = Random.Default,
) {
    private val queue = ArrayDeque<TetrominoType>()

    fun reset() {
        queue.clear()
        ensureSize(MIN_BUFFER_SIZE)
    }

    fun next(): TetrominoType {
        ensureSize(MIN_BUFFER_SIZE)
        return queue.removeFirst()
    }

    fun peek(count: Int): List<TetrominoType> {
        ensureSize(maxOf(MIN_BUFFER_SIZE, count))
        return queue.take(count)
    }

    private fun ensureSize(minSize: Int) {
        while (queue.size < minSize) {
            val bag = TetrominoType.entries.toMutableList()
            // Fisher-Yates shuffle with the injected Random instance
            for (i in bag.lastIndex downTo 1) {
                val j = random.nextInt(i + 1)
                val tmp = bag[i]
                bag[i] = bag[j]
                bag[j] = tmp
            }
            queue.addAll(bag)
        }
    }

    companion object {
        private const val MIN_BUFFER_SIZE = 7
    }
}

class TetrisCartridge(
    random: Random = Random.Default,
) : GameCartridge<TetrisState> {

    override val id: String = CARTRIDGE_ID

    override val controllerSpec: ControllerSpec = ControllerSpec(
        cartridgeId = CARTRIDGE_ID,
        showDpad = true,
        showAbxy = true,
        showLeftStick = true,
        showRightStick = true,
        showShoulders = true,
        hapticOnPress = true,
    )

    private val bagRandomizer = SevenBagRandomizer(random)

    private val _state = MutableStateFlow(TetrisState())
    override val state: StateFlow<TetrisState> = _state.asStateFlow()

    override fun onInput(event: ControllerInputEvent) {
        if (event.action != InputActionType.PRESS) return

        val current = _state.value
        when (current.phase) {
            TetrisGamePhase.START_MENU -> {
                if (event.controlId == ControllerControlId.BTN_A) {
                    startNewGame()
                }
            }

            TetrisGamePhase.GAME_OVER -> {
                if (event.controlId == ControllerControlId.BTN_A) {
                    startNewGame()
                }
            }

            TetrisGamePhase.PAUSED -> {
                if (event.controlId == ControllerControlId.SYSTEM_MENU) {
                    resumeGame()
                }
            }

            TetrisGamePhase.PLAYING -> {
                when (event.controlId) {
                    ControllerControlId.DPAD_LEFT -> moveLeft()
                    ControllerControlId.DPAD_RIGHT -> moveRight()
                    ControllerControlId.DPAD_DOWN -> softDrop()
                    ControllerControlId.DPAD_UP -> Unit // Explicitly mapped to NONE
                    ControllerControlId.BTN_A -> hardDrop()
                    ControllerControlId.BTN_B -> holdCurrentPiece()
                    ControllerControlId.BTN_X,
                    ControllerControlId.SHOULDER_L1 -> rotateCounterClockwise()
                    ControllerControlId.BTN_Y,
                    ControllerControlId.SHOULDER_R1 -> rotateClockwise()
                    ControllerControlId.SYSTEM_MENU -> pauseGame()
                    else -> Unit
                }
            }
        }
    }

    override fun reset() {
        quitToStartMenu()
    }

    fun setSpeedPreset(preset: TetrisSpeedPreset) {
        val current = _state.value
        if (current.phase == TetrisGamePhase.START_MENU || current.phase == TetrisGamePhase.GAME_OVER) {
            _state.value = current.copy(speedPreset = preset)
        }
    }

    fun cycleSpeedPreset() {
        val current = _state.value
        if (current.phase == TetrisGamePhase.START_MENU || current.phase == TetrisGamePhase.GAME_OVER) {
            _state.value = current.copy(speedPreset = current.speedPreset.next())
        }
    }

    fun startNewGame() {
        val chosenSpeed = _state.value.speedPreset
        bagRandomizer.reset()
        val emptyBoard = TetrisState.emptyBoard()
        val firstType = bagRandomizer.next()
        val spawned = createSpawnPiece(firstType)
        val upcoming = bagRandomizer.peek(TetrisState.NEXT_QUEUE_VISIBLE_COUNT)

        _state.value = TetrisState(
            board = emptyBoard,
            activePiece = spawned,
            ghostOriginRow = computeGhostRow(emptyBoard, spawned),
            holdPiece = null,
            canHold = true,
            nextQueue = upcoming,
            score = 0,
            linesCleared = 0,
            speedPreset = chosenSpeed,
            phase = TetrisGamePhase.PLAYING,
        )
    }

    fun pauseGame() {
        val current = _state.value
        if (current.phase == TetrisGamePhase.PLAYING) {
            _state.value = current.copy(phase = TetrisGamePhase.PAUSED)
        }
    }

    fun resumeGame() {
        val current = _state.value
        if (current.phase == TetrisGamePhase.PAUSED) {
            _state.value = current.copy(phase = TetrisGamePhase.PLAYING)
        }
    }

    fun quitToStartMenu() {
        val chosenSpeed = _state.value.speedPreset
        _state.value = TetrisState(
            speedPreset = chosenSpeed,
            phase = TetrisGamePhase.START_MENU,
        )
    }

    fun moveLeft(): Boolean = tryTranslate(dRow = 0, dCol = -1)

    fun moveRight(): Boolean = tryTranslate(dRow = 0, dCol = +1)

    fun softDrop(): Boolean {
        val current = _state.value
        if (current.phase != TetrisGamePhase.PLAYING) return false
        val piece = current.activePiece ?: return false
        val moved = piece.copy(originRow = piece.originRow + 1)
        return if (isValidPosition(current.board, moved)) {
            _state.value = current.copy(
                activePiece = moved,
                score = current.score + SOFT_DROP_POINTS_PER_CELL,
            )
            true
        } else {
            false
        }
    }

    fun stepGravityTick() {
        val current = _state.value
        if (current.phase != TetrisGamePhase.PLAYING) return
        val piece = current.activePiece ?: return
        val moved = piece.copy(originRow = piece.originRow + 1)
        if (isValidPosition(current.board, moved)) {
            _state.value = current.copy(activePiece = moved)
        } else {
            lockPieceAndAdvance(current, piece, bonusScore = 0)
        }
    }

    fun hardDrop() {
        val current = _state.value
        if (current.phase != TetrisGamePhase.PLAYING) return
        val piece = current.activePiece ?: return
        val targetRow = computeGhostRow(current.board, piece)
        val cellsDropped = (targetRow - piece.originRow).coerceAtLeast(0)
        val landedPiece = piece.copy(originRow = targetRow)
        lockPieceAndAdvance(
            current = current,
            pieceToLock = landedPiece,
            bonusScore = cellsDropped * HARD_DROP_POINTS_PER_CELL,
        )
    }

    fun rotateClockwise(): Boolean = tryRotate(delta = +1)

    fun rotateCounterClockwise(): Boolean = tryRotate(delta = -1)

    fun holdCurrentPiece(): Boolean {
        val current = _state.value
        if (current.phase != TetrisGamePhase.PLAYING || !current.canHold) return false
        val active = current.activePiece ?: return false

        val previousHold = current.holdPiece
        val nextTypeToSpawn = previousHold ?: bagRandomizer.next()
        val spawned = createSpawnPiece(nextTypeToSpawn)
        val upcoming = bagRandomizer.peek(TetrisState.NEXT_QUEUE_VISIBLE_COUNT)

        if (!isValidPosition(current.board, spawned)) {
            _state.value = current.copy(
                holdPiece = active.type,
                canHold = false,
                nextQueue = upcoming,
                phase = TetrisGamePhase.GAME_OVER,
            )
            return true
        }

        _state.value = current.copy(
            activePiece = spawned,
            ghostOriginRow = computeGhostRow(current.board, spawned),
            holdPiece = active.type,
            canHold = false,
            nextQueue = upcoming,
        )
        return true
    }

    /**
     * Package-internal helper for unit testing specific board/piece configurations (e.g., SRS wall kicks).
     */
    internal fun loadStateForTesting(customState: TetrisState) {
        val ghost = customState.activePiece?.let { computeGhostRow(customState.board, it) }
        _state.value = customState.copy(ghostOriginRow = ghost)
    }

    private fun tryTranslate(dRow: Int, dCol: Int): Boolean {
        val current = _state.value
        if (current.phase != TetrisGamePhase.PLAYING) return false
        val piece = current.activePiece ?: return false
        val candidate = piece.copy(
            originRow = piece.originRow + dRow,
            originCol = piece.originCol + dCol,
        )
        if (!isValidPosition(current.board, candidate)) return false
        _state.value = current.copy(
            activePiece = candidate,
            ghostOriginRow = computeGhostRow(current.board, candidate),
        )
        return true
    }

    private fun tryRotate(delta: Int): Boolean {
        val current = _state.value
        if (current.phase != TetrisGamePhase.PLAYING) return false
        val piece = current.activePiece ?: return false

        val targetRotation = ((piece.rotation + delta) % 4 + 4) % 4
        val kicks = SrsTables.wallKickOffsets(
            type = piece.type,
            fromRotation = piece.rotation,
            toRotation = targetRotation,
        )

        for (kick in kicks) {
            val candidate = piece.copy(
                originRow = piece.originRow + kick.dRow,
                originCol = piece.originCol + kick.dCol,
                rotation = targetRotation,
            )
            if (isValidPosition(current.board, candidate)) {
                _state.value = current.copy(
                    activePiece = candidate,
                    ghostOriginRow = computeGhostRow(current.board, candidate),
                )
                return true
            }
        }
        return false
    }

    private fun lockPieceAndAdvance(
        current: TetrisState,
        pieceToLock: ActiveTetromino,
        bonusScore: Int,
    ) {
        val mutableGrid = current.board.map { it.toMutableList() }.toMutableList()
        var lockedAboveTop = false

        for (cell in pieceToLock.occupiedCells()) {
            if (cell.dRow < 0) {
                lockedAboveTop = true
            } else if (cell.dRow in 0 until current.rows && cell.dCol in 0 until current.cols) {
                mutableGrid[cell.dRow][cell.dCol] = pieceToLock.type
            }
        }

        // Clear full rows
        val remainingRows = mutableGrid.filter { row -> row.any { it == null } }
        val clearedCount = current.rows - remainingRows.size
        val newBoard: List<List<TetrominoType?>> = if (clearedCount > 0) {
            List(clearedCount) { List(current.cols) { null } } + remainingRows.map { it.toList() }
        } else {
            mutableGrid.map { it.toList() }
        }

        val linePoints = when (clearedCount) {
            1 -> 100
            2 -> 300
            3 -> 500
            4 -> 800
            else -> 0
        }
        val updatedScore = current.score + bonusScore + linePoints
        val updatedLines = current.linesCleared + clearedCount

        if (lockedAboveTop && clearedCount == 0) {
            _state.value = current.copy(
                board = newBoard,
                activePiece = null,
                ghostOriginRow = null,
                score = updatedScore,
                linesCleared = updatedLines,
                phase = TetrisGamePhase.GAME_OVER,
            )
            return
        }

        val nextType = bagRandomizer.next()
        val nextPiece = createSpawnPiece(nextType)
        val upcoming = bagRandomizer.peek(TetrisState.NEXT_QUEUE_VISIBLE_COUNT)

        if (!isValidPosition(newBoard, nextPiece)) {
            _state.value = current.copy(
                board = newBoard,
                activePiece = nextPiece,
                ghostOriginRow = null,
                canHold = false,
                nextQueue = upcoming,
                score = updatedScore,
                linesCleared = updatedLines,
                phase = TetrisGamePhase.GAME_OVER,
            )
            return
        }

        _state.value = current.copy(
            board = newBoard,
            activePiece = nextPiece,
            ghostOriginRow = computeGhostRow(newBoard, nextPiece),
            canHold = true,
            nextQueue = upcoming,
            score = updatedScore,
            linesCleared = updatedLines,
        )
    }

    private fun createSpawnPiece(type: TetrominoType): ActiveTetromino {
        // I-piece SRS spawn row 1 sits at top visible row 0 when originRow = -1
        val spawnOriginRow = if (type == TetrominoType.I) -1 else 0
        return ActiveTetromino(
            type = type,
            originRow = spawnOriginRow,
            originCol = type.spawnColOffset,
            rotation = 0,
        )
    }

    private fun computeGhostRow(
        board: List<List<TetrominoType?>>,
        piece: ActiveTetromino,
    ): Int {
        var testRow = piece.originRow
        while (isValidPosition(board, piece.copy(originRow = testRow + 1))) {
            testRow++
        }
        return testRow
    }

    private fun isValidPosition(
        board: List<List<TetrominoType?>>,
        piece: ActiveTetromino,
    ): Boolean {
        val rows = board.size
        val cols = board.firstOrNull()?.size ?: TetrisState.BOARD_COLS
        for (cell in piece.occupiedCells()) {
            if (cell.dCol !in 0 until cols) return false
            if (cell.dRow >= rows) return false
            if (cell.dRow < -SPAWN_CEILING_BUFFER) return false
            if (cell.dRow >= 0 && board[cell.dRow][cell.dCol] != null) return false
        }
        return true
    }

    companion object {
        const val CARTRIDGE_ID: String = "tetris_18x10"
        private const val SPAWN_CEILING_BUFFER: Int = 2
        private const val SOFT_DROP_POINTS_PER_CELL: Int = 1
        private const val HARD_DROP_POINTS_PER_CELL: Int = 2
    }
}
