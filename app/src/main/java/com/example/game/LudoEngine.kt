package com.example.game

import kotlin.random.Random

/**
 * Pure deterministic Ludo game rules engine.
 * Dono boards support karta hai:
 * - CLASSIC_CROSS (2 ya 4 players -> 52 outer steps, maxProgress = 56)
 * - HEXAGON (6 players -> 78 outer steps, maxProgress = 82)
 */
object LudoEngine {

  const val STEPS_PER_ARM = 13
  const val HOME_STRETCH_STEPS = 5

  fun armCountFor(boardType: BoardType): Int = when (boardType) {
    BoardType.CLASSIC_CROSS -> 4
    BoardType.HEXAGON -> 6
  }

  fun outerTrackLength(boardType: BoardType): Int = armCountFor(boardType) * STEPS_PER_ARM // 52 or 78

  // Progress 0 = start cell, (trackLen - 2) = last outer cell before home stretch,
  // (trackLen - 1)..(trackLen + 3) = 5 home stretch cells, (trackLen + 4) = HOME!
  fun maxProgress(boardType: BoardType): Int = outerTrackLength(boardType) + HOME_STRETCH_STEPS - 1 // 56 or 82

  // 2 players ke liye opposite arms (0 aur 2), 4 ke liye 0..3, 6 ke liye 0..5
  fun physicalArmForSeat(playerCount: Int, seatIndex: Int): Int = when (playerCount) {
    2 -> if (seatIndex == 0) 0 else 2
    else -> seatIndex
  }

  fun defaultColorsForCount(playerCount: Int): List<LudoColor> = when (playerCount) {
    2 -> listOf(LudoColor.RED, LudoColor.YELLOW)
    4 -> listOf(LudoColor.RED, LudoColor.GREEN, LudoColor.YELLOW, LudoColor.BLUE)
    else -> LudoColor.entries.toList()
  }

  // Har arm ke 2 safe cells: Start cell (arm*13 + 1) aur Star cell (arm*13 + 9)
  fun safeTrackIndices(boardType: BoardType): Set<Int> {
    val arms = armCountFor(boardType)
    val len = outerTrackLength(boardType)
    val safe = mutableSetOf<Int>()
    for (arm in 0 until arms) {
      safe.add((arm * STEPS_PER_ARM + 1) % len)
      safe.add((arm * STEPS_PER_ARM + 9) % len)
    }
    return safe
  }

  fun isSafeTrackIndex(boardType: BoardType, trackIndex: Int): Boolean =
    trackIndex in safeTrackIndices(boardType)

  // Token ka progress outer track index me convert karo (-1 agar yard ya home stretch/home me hai)
  fun toOuterTrackIndex(boardType: BoardType, armIndex: Int, progress: Int): Int? {
    val len = outerTrackLength(boardType)
    if (progress < 0 || progress > len - 2) return null
    return (armIndex * STEPS_PER_ARM + 1 + progress) % len
  }

  fun isTokenInHomeStretch(boardType: BoardType, progress: Int): Boolean {
    val len = outerTrackLength(boardType)
    return progress in (len - 1)..(maxProgress(boardType) - 1)
  }

  // Random dice roll (1..6)
  fun rollDiceValue(random: Random = Random.Default): Int = random.nextInt(1, 7)

  // Valid moves nikaalo current seat aur dice ke liye
  fun getValidMoves(state: LudoGameState, diceValue: Int): List<MoveOption> {
    if (state.status != GameStatus.PLAYING || diceValue !in 1..6) return emptyList()
    val seat = state.seats.getOrNull(state.currentTurnSeat) ?: return emptyList()
    if (seat.hasFinished) return emptyList()

    val maxP = maxProgress(state.boardType)
    val safeSet = safeTrackIndices(state.boardType)
    val options = mutableListOf<MoveOption>()

    seat.tokens.forEachIndexed { tokenIdx, progress ->
      when {
        // Yard me hai -> sirf 6 par bahar aayega
        progress == -1 -> {
          if (diceValue == 6) {
            val targetTrack = toOuterTrackIndex(state.boardType, seat.armIndex, 0)
            val captures = if (targetTrack != null && targetTrack !in safeSet) {
              countOpponentsAtTrack(state, seat.seatIndex, targetTrack)
            } else 0
            options.add(
              MoveOption(
                tokenIndex = tokenIdx,
                fromProgress = -1,
                toProgress = 0,
                exitsYard = true,
                reachesHome = false,
                capturesCount = captures,
              )
            )
          }
        }
        // Board ya home stretch par hai -> exact ya usse kam step bache hon
        progress in 0 until maxP -> {
          val targetProgress = progress + diceValue
          if (targetProgress <= maxP) {
            val targetTrack = toOuterTrackIndex(state.boardType, seat.armIndex, targetProgress)
            val captures = if (targetTrack != null && targetTrack !in safeSet) {
              countOpponentsAtTrack(state, seat.seatIndex, targetTrack)
            } else 0
            options.add(
              MoveOption(
                tokenIndex = tokenIdx,
                fromProgress = progress,
                toProgress = targetProgress,
                exitsYard = false,
                reachesHome = targetProgress == maxP,
                capturesCount = captures,
              )
            )
          }
        }
      }
    }
    return options
  }

  private fun countOpponentsAtTrack(
    state: LudoGameState,
    mySeatIndex: Int,
    trackIndex: Int,
  ): Int {
    var count = 0
    state.seats.forEach { other ->
      if (other.seatIndex != mySeatIndex && !other.hasFinished) {
        other.tokens.forEach { p ->
          if (toOuterTrackIndex(state.boardType, other.armIndex, p) == trackIndex) {
            count++
          }
        }
      }
    }
    return count
  }

  /**
   * Dice roll apply karo:
   * - Agar 3 lagatar 6 aaye to turn cancel karke next player ko bhejo
   * - Agar koi valid move nahi to turn auto-skip karo
   */
  fun applyRoll(state: LudoGameState, rolledValue: Int): LudoGameState {
    if (state.status != GameStatus.PLAYING || state.rolled) return state
    val seat = state.seats.getOrNull(state.currentTurnSeat) ?: return state
    val newSixes = if (rolledValue == 6) state.consecutiveSixes + 1 else 0

    // Rule: Teen baar lagatar 6 aane par chance cancel!
    if (newSixes >= 3) {
      val nextSeat = nextActiveSeatIndex(state.seats, state.currentTurnSeat)
      return state.copy(
        diceValue = rolledValue,
        rolled = false,
        consecutiveSixes = 0,
        currentTurnSeat = nextSeat,
        lastAction = "${seat.name} rolled three 6s! Turn cancelled.",
      )
    }

    val tempState = state.copy(
      diceValue = rolledValue,
      rolled = true,
      consecutiveSixes = newSixes,
    )
    val moves = getValidMoves(tempState, rolledValue)
    if (moves.isEmpty()) {
      // Koi valid move nahi -> turn auto-skip
      val nextSeat = nextActiveSeatIndex(state.seats, state.currentTurnSeat)
      return state.copy(
        diceValue = rolledValue,
        rolled = false,
        consecutiveSixes = 0,
        currentTurnSeat = nextSeat,
        lastAction = "${seat.name} rolled $rolledValue — no valid moves.",
      )
    }

    return tempState.copy(
      lastAction = "${seat.name} rolled $rolledValue! Tap a highlighted token.",
    )
  }

  /**
   * Selected token move karo aur capture, home finish, ranking & bonus chance handle karo.
   */
  fun applyMove(state: LudoGameState, tokenIndex: Int): MoveResult? {
    if (state.status != GameStatus.PLAYING || !state.rolled) return null
    val validMoves = getValidMoves(state, state.diceValue)
    val chosen = validMoves.firstOrNull { it.tokenIndex == tokenIndex } ?: return null

    val currentSeat = state.seats[state.currentTurnSeat]
    val maxP = maxProgress(state.boardType)
    val safeSet = safeTrackIndices(state.boardType)

    // Apna token update karo
    val updatedTokens = currentSeat.tokens.toMutableList()
    updatedTokens[tokenIndex] = chosen.toProgress

    var capturedAny = false
    var capturedNames = ""
    val targetTrack = toOuterTrackIndex(state.boardType, currentSeat.armIndex, chosen.toProgress)

    val updatedSeats = state.seats.map { seat ->
      if (seat.seatIndex == currentSeat.seatIndex) {
        seat.copy(tokens = updatedTokens)
      } else if (targetTrack != null && targetTrack !in safeSet && !seat.hasFinished) {
        // Non-safe box par opponent ke tokens kaato (wapas -1 yard me)
        val oppTokens = seat.tokens.toMutableList()
        var cutHere = false
        for (i in oppTokens.indices) {
          if (toOuterTrackIndex(state.boardType, seat.armIndex, oppTokens[i]) == targetTrack) {
            oppTokens[i] = -1
            cutHere = true
          }
        }
        if (cutHere) {
          capturedAny = true
          capturedNames = seat.name
          seat.copy(tokens = oppTokens)
        } else seat
      } else {
        seat
      }
    }.toMutableList()

    // Check karo kya current player ke sabhi 4 tokens Home pahunch gaye
    var finishedCount = state.finishedCount
    var myRank = 0
    val updatedCurrent = updatedSeats[currentSeat.seatIndex]
    if (updatedCurrent.tokens.all { it == maxP } && !updatedCurrent.hasFinished) {
      finishedCount += 1
      myRank = finishedCount
      updatedSeats[currentSeat.seatIndex] = updatedCurrent.copy(rank = myRank)
    }

    // Check game end: jab sirf 1 active player bache (ya sab finish ho jayein)
    val remaining = updatedSeats.filter { !it.hasFinished }
    var nextStatus = GameStatus.PLAYING
    if (remaining.size <= 1) {
      nextStatus = GameStatus.FINISHED
      if (remaining.size == 1) {
        finishedCount += 1
        val lastSeat = remaining.first()
        updatedSeats[lastSeat.seatIndex] = lastSeat.copy(rank = finishedCount)
      }
    }

    // Bonus chance kab milega: 6 aane par, token kaatne par, ya token Home pahunchne par (jab tak player finish na ho)
    val bonusTurn = (nextStatus == GameStatus.PLAYING) &&
      !updatedSeats[currentSeat.seatIndex].hasFinished &&
      (state.diceValue == 6 || capturedAny || chosen.reachesHome)

    val nextTurnSeat = if (nextStatus == GameStatus.FINISHED) {
      currentSeat.seatIndex
    } else if (bonusTurn) {
      currentSeat.seatIndex
    } else {
      nextActiveSeatIndex(updatedSeats, currentSeat.seatIndex)
    }

    val actionDesc = buildString {
      when {
        myRank > 0 -> append("${currentSeat.name} finished #${myRank}!")
        capturedAny -> append("${currentSeat.name} captured $capturedNames! Bonus roll!")
        chosen.reachesHome -> append("${currentSeat.name} reached Home! Bonus roll!")
        chosen.exitsYard -> append("${currentSeat.name} deployed a token! Roll again!")
        state.diceValue == 6 -> append("${currentSeat.name} rolled 6! Bonus roll!")
        else -> append("${currentSeat.name} moved ${state.diceValue} steps.")
      }
    }

    val nextState = state.copy(
      seats = updatedSeats,
      currentTurnSeat = nextTurnSeat,
      diceValue = 0,
      rolled = false,
      consecutiveSixes = if (bonusTurn && state.diceValue == 6) state.consecutiveSixes else 0,
      status = nextStatus,
      finishedCount = finishedCount,
      lastAction = actionDesc,
    )

    return MoveResult(
      nextState = nextState,
      movedTokenIndex = tokenIndex,
      fromProgress = chosen.fromProgress,
      toProgress = chosen.toProgress,
      capturedOpponent = capturedAny,
      reachedHome = chosen.reachesHome,
      playerFinishedRank = myRank,
      bonusTurn = bonusTurn,
    )
  }

  fun nextActiveSeatIndex(seats: List<LudoPlayerSeat>, fromSeatIndex: Int): Int {
    if (seats.isEmpty()) return 0
    val count = seats.size
    for (offset in 1..count) {
      val candidate = (fromSeatIndex + offset) % count
      if (!seats[candidate].hasFinished) return candidate
    }
    return fromSeatIndex
  }
}
