package com.example.game

import kotlin.random.Random

/**
 * Easy / Medium / Hard AI move selector.
 */
object LudoAi {

  fun chooseMove(
    state: LudoGameState,
    difficulty: AiDifficulty,
    random: Random = Random.Default,
  ): MoveOption? {
    val moves = LudoEngine.getValidMoves(state, state.diceValue)
    if (moves.isEmpty()) return null
    if (moves.size == 1) return moves.first()

    return when (difficulty) {
      AiDifficulty.EASY -> moves[random.nextInt(moves.size)]
      AiDifficulty.MEDIUM -> moves.maxByOrNull { scoreMedium(state, it) + random.nextInt(5) }
      AiDifficulty.HARD -> moves.maxByOrNull { scoreHard(state, it) }
    }
  }

  private fun scoreMedium(state: LudoGameState, move: MoveOption): Int {
    var score = 0
    if (move.reachesHome) score += 90
    if (move.capturesCount > 0) score += 85 * move.capturesCount
    if (move.exitsYard) score += 55
    val seat = state.seats[state.currentTurnSeat]
    val destTrack = LudoEngine.toOuterTrackIndex(state.boardType, seat.armIndex, move.toProgress)
    if (destTrack != null && LudoEngine.isSafeTrackIndex(state.boardType, destTrack)) {
      score += 40
    }
    if (LudoEngine.isTokenInHomeStretch(state.boardType, move.toProgress)) {
      score += 35
    }
    score += move.toProgress
    return score
  }

  private fun scoreHard(state: LudoGameState, move: MoveOption): Int {
    var score = scoreMedium(state, move)
    val seat = state.seats[state.currentTurnSeat]
    val trackLen = LudoEngine.outerTrackLength(state.boardType)

    // Check current danger (kya abhi koi opponent 1..6 steps peeche hai?)
    val fromTrack = LudoEngine.toOuterTrackIndex(state.boardType, seat.armIndex, move.fromProgress)
    if (fromTrack != null) {
      val currentlySafe = LudoEngine.isSafeTrackIndex(state.boardType, fromTrack)
      val threatenedNow = isThreatenedAt(state, seat.seatIndex, fromTrack, trackLen)
      if (!currentlySafe && threatenedNow) score += 65 // Khatre se bahar niklo!
      if (currentlySafe && !move.reachesHome) score -= 25 // Safe star chhodne ki thodi penalty
    }

    // Check destination danger
    val toTrack = LudoEngine.toOuterTrackIndex(state.boardType, seat.armIndex, move.toProgress)
    if (toTrack != null && !LudoEngine.isSafeTrackIndex(state.boardType, toTrack)) {
      if (isThreatenedAt(state, seat.seatIndex, toTrack, trackLen)) {
        score -= 48 // Opponent ke range me mat jao agar avoidable ho
      }
    }

    return score
  }

  private fun isThreatenedAt(
    state: LudoGameState,
    mySeatIndex: Int,
    targetTrack: Int,
    trackLen: Int,
  ): Boolean {
    for (other in state.seats) {
      if (other.seatIndex == mySeatIndex || other.hasFinished) continue
      for (p in other.tokens) {
        val oppTrack = LudoEngine.toOuterTrackIndex(state.boardType, other.armIndex, p) ?: continue
        val dist = (targetTrack - oppTrack + trackLen) % trackLen
        if (dist in 1..6) return true
      }
    }
    return false
  }
}
