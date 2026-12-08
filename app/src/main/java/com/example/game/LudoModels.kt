package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoBlueLight
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoGreenLight
import com.example.ui.theme.LudoOrange
import com.example.ui.theme.LudoOrangeLight
import com.example.ui.theme.LudoPurple
import com.example.ui.theme.LudoPurpleLight
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoRedLight
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.LudoYellowLight

// 6 Ludo player rang (2/4 player ke liye pehle 4, 6 player ke liye sabhi 6)
enum class LudoColor(
  val displayName: String,
  val primary: Color,
  val tint: Color,
) {
  RED("Red", LudoRed, LudoRedLight),
  GREEN("Green", LudoGreen, LudoGreenLight),
  YELLOW("Yellow", LudoYellow, LudoYellowLight),
  BLUE("Blue", LudoBlue, LudoBlueLight),
  PURPLE("Purple", LudoPurple, LudoPurpleLight),
  ORANGE("Orange", LudoOrange, LudoOrangeLight);

  companion object {
    fun fromNameSafe(raw: String?): LudoColor =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: RED
  }
}

enum class BoardType {
  CLASSIC_CROSS, // 2 ya 4 players ke liye 15x15 cross board
  HEXAGON,       // 6 players ke liye 6-arm hexagon board
}

enum class PlayerType {
  HUMAN,
  BOT,
}

enum class AiDifficulty(val label: String) {
  EASY("Easy"),
  MEDIUM("Medium"),
  HARD("Hard");

  companion object {
    fun fromNameSafe(raw: String?): AiDifficulty =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
  }
}

enum class GameStatus {
  WAITING,
  PLAYING,
  FINISHED;

  companion object {
    fun fromNameSafe(raw: String?): GameStatus =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WAITING
  }
}

// Har player ki seat ka state (tokens: -1 = yard, 0..maxProgress-1 = board, maxProgress = home)
data class LudoPlayerSeat(
  val seatIndex: Int,
  val armIndex: Int, // Physical arm on board (2P me 0 aur 2 opposite arms)
  val color: LudoColor,
  val name: String,
  val playerType: PlayerType = PlayerType.HUMAN,
  val aiDifficulty: AiDifficulty = AiDifficulty.MEDIUM,
  val uid: String = "",
  val aiTakeover: Boolean = false,
  val connected: Boolean = true,
  val lastSeenMs: Long = 0L,
  val tokens: List<Int> = listOf(-1, -1, -1, -1),
  val rank: Int = 0, // 0 = abhi game me hai, 1/2/3... = jeetne ka rank
) {
  val hasFinished: Boolean get() = rank > 0
  val isBotOrTakeover: Boolean get() = playerType == PlayerType.BOT || aiTakeover
}

data class MoveOption(
  val tokenIndex: Int,
  val fromProgress: Int,
  val toProgress: Int,
  val exitsYard: Boolean,
  val reachesHome: Boolean,
  val capturesCount: Int,
)

data class LudoGameState(
  val boardType: BoardType,
  val seats: List<LudoPlayerSeat>,
  val currentTurnSeat: Int = 0,
  val diceValue: Int = 0,
  val rolled: Boolean = false,
  val consecutiveSixes: Int = 0,
  val status: GameStatus = GameStatus.PLAYING,
  val finishedCount: Int = 0,
  val lastAction: String = "Roll the dice to start!",
)

data class MoveResult(
  val nextState: LudoGameState,
  val movedTokenIndex: Int,
  val fromProgress: Int,
  val toProgress: Int,
  val capturedOpponent: Boolean,
  val reachedHome: Boolean,
  val playerFinishedRank: Int,
  val bonusTurn: Boolean,
)
