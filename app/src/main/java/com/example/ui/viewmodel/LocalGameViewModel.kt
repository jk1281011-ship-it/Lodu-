package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundManager
import com.example.game.AiDifficulty
import com.example.game.BoardType
import com.example.game.GameStatus
import com.example.game.LudoAi
import com.example.game.LudoEngine
import com.example.game.LudoGameState
import com.example.game.LudoPlayerSeat
import com.example.game.MoveOption
import com.example.game.PlayerType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LocalSlotConfig(
  val seatIndex: Int,
  val name: String,
  val playerType: PlayerType,
  val difficulty: AiDifficulty,
)

data class LocalGameUiState(
  val gameState: LudoGameState? = null,
  val isRollingDice: Boolean = false,
  val isAnimatingToken: Boolean = false,
  val animatedDiceFace: Int = 1,
  val validMoves: List<MoveOption> = emptyList(),
)

/**
 * Local Pass-and-Play aur Vs Computer match ka state manager.
 * Step-by-step token hop animation aur AI turn scheduling handle karta hai.
 */
class LocalGameViewModel(
  private val soundManager: SoundManager,
) : ViewModel() {

  private val _uiState = MutableStateFlow(LocalGameUiState())
  val uiState: StateFlow<LocalGameUiState> = _uiState.asStateFlow()

  private var turnJob: Job? = null
  private var lastConfigs: List<LocalSlotConfig> = emptyList()

  fun startMatch(configs: List<LocalSlotConfig>) {
    turnJob?.cancel()
    lastConfigs = configs
    val count = configs.size
    val boardType = if (count == 6) BoardType.HEXAGON else BoardType.CLASSIC_CROSS
    val colors = LudoEngine.defaultColorsForCount(count)

    val seats = configs.mapIndexed { idx, cfg ->
      LudoPlayerSeat(
        seatIndex = idx,
        armIndex = LudoEngine.physicalArmForSeat(count, idx),
        color = colors[idx],
        name = cfg.name.ifBlank { if (cfg.playerType == PlayerType.BOT) "${colors[idx].displayName} Bot" else "Player ${idx + 1}" },
        playerType = cfg.playerType,
        aiDifficulty = cfg.difficulty,
      )
    }

    val initialState = LudoGameState(
      boardType = boardType,
      seats = seats,
      currentTurnSeat = 0,
      status = GameStatus.PLAYING,
      lastAction = "${seats.first().name}'s turn — tap dice to roll!",
    )

    _uiState.value = LocalGameUiState(gameState = initialState)
    scheduleBotIfNeeded()
  }

  fun restartMatch() {
    if (lastConfigs.isNotEmpty()) {
      startMatch(lastConfigs)
    }
  }

  fun rollDice() {
    val current = _uiState.value
    val state = current.gameState ?: return
    if (state.status != GameStatus.PLAYING || state.rolled || current.isRollingDice || current.isAnimatingToken) return
    val activeSeat = state.seats[state.currentTurnSeat]
    if (activeSeat.playerType == PlayerType.BOT) return

    executeRoll()
  }

  fun selectToken(tokenIndex: Int) {
    val current = _uiState.value
    val state = current.gameState ?: return
    if (state.status != GameStatus.PLAYING || !state.rolled || current.isRollingDice || current.isAnimatingToken) return
    val activeSeat = state.seats[state.currentTurnSeat]
    if (activeSeat.playerType == PlayerType.BOT) return
    if (current.validMoves.none { it.tokenIndex == tokenIndex }) return

    executeAnimatedMove(tokenIndex)
  }

  private fun executeRoll() {
    turnJob?.cancel()
    turnJob = viewModelScope.launch {
      _uiState.value = _uiState.value.copy(isRollingDice = true)
      soundManager.playDiceRoll()

      repeat(7) {
        _uiState.value = _uiState.value.copy(animatedDiceFace = LudoEngine.rollDiceValue())
        delay(55L)
      }

      val state = _uiState.value.gameState ?: return@launch
      val rolled = LudoEngine.rollDiceValue()
      if (rolled == 6) soundManager.playSixRolled()

      val nextState = LudoEngine.applyRoll(state, rolled)
      val moves = if (nextState.rolled) LudoEngine.getValidMoves(nextState, rolled) else emptyList()

      _uiState.value = _uiState.value.copy(
        gameState = nextState,
        isRollingDice = false,
        animatedDiceFace = rolled,
        validMoves = moves,
      )

      if (!nextState.rolled) {
        // Turn skip hua (no valid moves ya teen lagatar 6)
        delay(650L)
        scheduleBotIfNeeded()
      } else if (nextState.seats[nextState.currentTurnSeat].playerType == PlayerType.BOT) {
        delay(500L)
        val aiChoice = LudoAi.chooseMove(nextState, nextState.seats[nextState.currentTurnSeat].aiDifficulty)
        if (aiChoice != null) {
          executeAnimatedMoveInternal(aiChoice.tokenIndex)
        }
      }
    }
  }

  private fun executeAnimatedMove(tokenIndex: Int) {
    turnJob?.cancel()
    turnJob = viewModelScope.launch {
      executeAnimatedMoveInternal(tokenIndex)
    }
  }

  private suspend fun executeAnimatedMoveInternal(tokenIndex: Int) {
    val state = _uiState.value.gameState ?: return
    val result = LudoEngine.applyMove(state, tokenIndex) ?: return

    _uiState.value = _uiState.value.copy(isAnimatingToken = true, validMoves = emptyList())

    // Step-by-step cell hop animation
    val seatIdx = state.currentTurnSeat
    if (result.fromProgress == -1) {
      soundManager.playTokenHop()
      delay(160L)
    } else {
      for (step in (result.fromProgress + 1)..result.toProgress) {
        val intermediateSeats = state.seats.map { s ->
          if (s.seatIndex == seatIdx) {
            val t = s.tokens.toMutableList()
            t[tokenIndex] = step
            s.copy(tokens = t)
          } else s
        }
        _uiState.value = _uiState.value.copy(gameState = state.copy(seats = intermediateSeats))
        soundManager.playTokenHop()
        delay(105L)
      }
    }

    // Apply final outcome (capture, rank, bonus turn)
    if (result.capturedOpponent) soundManager.playCapture()
    if (result.reachedHome) soundManager.playHomeReached()
    if (result.nextState.status == GameStatus.FINISHED) soundManager.playVictoryFanfare()

    _uiState.value = _uiState.value.copy(
      gameState = result.nextState,
      isAnimatingToken = false,
      validMoves = emptyList(),
    )

    if (result.nextState.status == GameStatus.PLAYING) {
      delay(320L)
      scheduleBotIfNeeded()
    }
  }

  private fun scheduleBotIfNeeded() {
    val state = _uiState.value.gameState ?: return
    if (state.status != GameStatus.PLAYING) return
    val active = state.seats.getOrNull(state.currentTurnSeat) ?: return
    if (active.playerType == PlayerType.BOT && !state.rolled) {
      turnJob = viewModelScope.launch {
        delay(550L)
        executeRoll()
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    turnJob?.cancel()
  }
}
