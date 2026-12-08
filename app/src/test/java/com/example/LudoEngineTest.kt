package com.example

import com.example.game.AiDifficulty
import com.example.game.BoardGeometry
import com.example.game.BoardType
import com.example.game.GameStatus
import com.example.game.LudoAi
import com.example.game.LudoColor
import com.example.game.LudoEngine
import com.example.game.LudoGameState
import com.example.game.LudoPlayerSeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoEngineTest {

  private fun make4PState(): LudoGameState {
    val colors = LudoEngine.defaultColorsForCount(4)
    val seats = colors.mapIndexed { idx, col ->
      LudoPlayerSeat(seatIndex = idx, armIndex = idx, color = col, name = col.displayName)
    }
    return LudoGameState(boardType = BoardType.CLASSIC_CROSS, seats = seats, status = GameStatus.PLAYING)
  }

  @Test
  fun rollingNonSixFromYardSkipsTurn() {
    val state = make4PState()
    val rolled = LudoEngine.applyRoll(state, 4)
    assertFalse(rolled.rolled)
    assertEquals(1, rolled.currentTurnSeat)
  }

  @Test
  fun rollingSixLetsTokenExitYardAndGrantsBonusTurn() {
    val state = make4PState()
    val rolled = LudoEngine.applyRoll(state, 6)
    assertTrue(rolled.rolled)
    val moves = LudoEngine.getValidMoves(rolled, 6)
    assertEquals(4, moves.size)
    val res = LudoEngine.applyMove(rolled, 0)
    assertNotNull(res)
    assertEquals(0, res!!.nextState.seats[0].tokens[0])
    assertTrue(res.bonusTurn)
    assertEquals(0, res.nextState.currentTurnSeat)
  }

  @Test
  fun threeConsecutiveSixesCancelsTurn() {
    var state = make4PState()
    state = LudoEngine.applyRoll(state, 6)
    state = LudoEngine.applyMove(state, 0)!!.nextState
    state = LudoEngine.applyRoll(state, 6)
    state = LudoEngine.applyMove(state, 0)!!.nextState
    val third = LudoEngine.applyRoll(state, 6)
    assertFalse(third.rolled)
    assertEquals(0, third.consecutiveSixes)
    assertEquals(1, third.currentTurnSeat)
  }

  @Test
  fun captureOnNonSafeTileSendsOpponentBackToYard() {
    var state = make4PState()
    // Red at progress 15 -> outer track (0*13 + 1 + 15) = 16
    // Green at progress 2 -> outer track (1*13 + 1 + 2) = 16 (NOT safe: safe are 1,9,14,22...)
    val seats = state.seats.toMutableList()
    seats[0] = seats[0].copy(tokens = listOf(12, -1, -1, -1))
    seats[1] = seats[1].copy(tokens = listOf(2, -1, -1, -1))
    state = state.copy(seats = seats)

    val rolled = LudoEngine.applyRoll(state, 3)
    val res = LudoEngine.applyMove(rolled, 0)!!
    assertTrue(res.capturedOpponent)
    assertTrue(res.bonusTurn)
    assertEquals(-1, res.nextState.seats[1].tokens[0])
  }

  @Test
  fun safeStarProtectsOpponentFromCapture() {
    var state = make4PState()
    // Track index 9 is safe star! Red progress 8 -> track 9.
    // Green progress 47 -> (14 + 47) % 52 = 9.
    val seats = state.seats.toMutableList()
    seats[0] = seats[0].copy(tokens = listOf(5, -1, -1, -1))
    seats[1] = seats[1].copy(tokens = listOf(47, -1, -1, -1))
    state = state.copy(seats = seats)

    val rolled = LudoEngine.applyRoll(state, 3)
    val res = LudoEngine.applyMove(rolled, 0)!!
    assertFalse(res.capturedOpponent)
    assertEquals(47, res.nextState.seats[1].tokens[0])
  }

  @Test
  fun sixPlayerHexagonBoardGeometryAndRankingsWork() {
    val colors = LudoEngine.defaultColorsForCount(6)
    assertEquals(6, colors.size)
    assertEquals(78, LudoEngine.outerTrackLength(BoardType.HEXAGON))
    assertEquals(82, LudoEngine.maxProgress(BoardType.HEXAGON))
    assertEquals(78, BoardGeometry.hexTrackCells().size)
    assertEquals(30, BoardGeometry.hexHomeStretchCells().size)

    val seats = colors.mapIndexed { idx, col ->
      LudoPlayerSeat(
        seatIndex = idx,
        armIndex = idx,
        color = col,
        name = col.displayName,
        tokens = if (idx == 0) listOf(82, 82, 82, 80) else listOf(-1, -1, -1, -1),
      )
    }
    val state = LudoGameState(boardType = BoardType.HEXAGON, seats = seats, status = GameStatus.PLAYING)
    val rolled = LudoEngine.applyRoll(state, 2)
    val aiMove = LudoAi.chooseMove(rolled, AiDifficulty.HARD)!!
    val res = LudoEngine.applyMove(rolled, aiMove.tokenIndex)!!
    assertEquals(1, res.playerFinishedRank)
    assertEquals(1, res.nextState.seats[0].rank)
  }

  @Test
  fun boardGeometryResolvesAllProgressPositionsCleanly() {
    for (arm in 0 until 4) {
      for (p in -1..56) {
        BoardGeometry.tokenCenter(BoardType.CLASSIC_CROSS, arm, 0, p)
      }
    }
    for (arm in 0 until 6) {
      for (p in -1..82) {
        BoardGeometry.tokenCenter(BoardType.HEXAGON, arm, 0, p)
      }
    }
  }
}
