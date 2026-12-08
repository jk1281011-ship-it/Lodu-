package com.example.data

import androidx.annotation.Keep
import com.example.game.AiDifficulty
import com.example.game.BoardType
import com.example.game.GameStatus
import com.example.game.LudoColor
import com.example.game.LudoEngine
import com.example.game.LudoGameState
import com.example.game.LudoPlayerSeat
import com.example.game.PlayerType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val photoUrl: String? = null,
  val gamesPlayed: Long = 0L,
  val gamesWon: Long = 0L,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
  @DocumentId val id: String = "",
  val roomId: String = "",
  val senderUid: String = "",
  val senderName: String = "",
  val senderColor: String = "RED",
  val text: String = "",
  val kind: String = "TEXT",
  val memberUids: List<String> = emptyList(),
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LudoRoomDoc(
  @DocumentId val id: String = "",
  val roomCode: String = "",
  val hostUid: String = "",
  val status: String = "WAITING",
  val playerCount: Long = 4L,
  val memberUids: List<String> = emptyList(),
  val seats: List<Map<String, Any?>> = emptyList(),
  val currentTurnSeat: Long = 0L,
  val diceValue: Long = 0L,
  val rolled: Boolean = false,
  val consecutiveSixes: Long = 0L,
  val turnStartedAt: Timestamp? = null,
  val turnTimeoutSeconds: Long = 15L,
  val lastAction: String = "",
  val finishedCount: Long = 0L,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toDomainGameState(): LudoGameState {
    val count = playerCount.toInt().let { if (it in listOf(2, 4, 6)) it else 4 }
    val boardType = if (count == 6) BoardType.HEXAGON else BoardType.CLASSIC_CROSS
    val defaultColors = LudoEngine.defaultColorsForCount(count)

    val domainSeats = seats.mapIndexed { idx, map ->
      val seatIndex = (map["seatIndex"] as? Number)?.toInt() ?: idx
      val color = LudoColor.fromNameSafe(map["color"] as? String ?: defaultColors.getOrNull(idx)?.name)
      val uid = (map["uid"] as? String).orEmpty()
      val name = (map["name"] as? String).orEmpty().ifBlank { "Player ${idx + 1}" }
      val bot = (map["bot"] as? Boolean) ?: false
      val difficulty = AiDifficulty.fromNameSafe(map["difficulty"] as? String)
      val aiTakeover = (map["aiTakeover"] as? Boolean) ?: false
      val connected = (map["connected"] as? Boolean) ?: (uid.isNotBlank())
      val lastSeenMs = (map["lastSeenMs"] as? Number)?.toLong() ?: 0L
      val rawTokens = (map["tokens"] as? List<*>)?.map { (it as? Number)?.toInt() ?: -1 }
      val tokens = if (rawTokens != null && rawTokens.size == 4) rawTokens else listOf(-1, -1, -1, -1)
      val rank = (map["rank"] as? Number)?.toInt() ?: 0

      LudoPlayerSeat(
        seatIndex = seatIndex,
        armIndex = LudoEngine.physicalArmForSeat(count, seatIndex),
        color = color,
        name = name,
        playerType = if (bot) PlayerType.BOT else PlayerType.HUMAN,
        aiDifficulty = difficulty,
        uid = uid,
        aiTakeover = aiTakeover,
        connected = connected,
        lastSeenMs = lastSeenMs,
        tokens = tokens,
        rank = rank,
      )
    }

    return LudoGameState(
      boardType = boardType,
      seats = domainSeats,
      currentTurnSeat = currentTurnSeat.toInt().coerceIn(0, (domainSeats.size - 1).coerceAtLeast(0)),
      diceValue = diceValue.toInt().coerceIn(0, 6),
      rolled = rolled,
      consecutiveSixes = consecutiveSixes.toInt().coerceIn(0, 3),
      status = GameStatus.fromNameSafe(status),
      finishedCount = finishedCount.toInt(),
      lastAction = lastAction,
    )
  }
}

fun LudoPlayerSeat.toFirestoreMap(): Map<String, Any> = mapOf(
  "seatIndex" to seatIndex,
  "color" to color.name,
  "uid" to uid,
  "name" to name.take(40),
  "bot" to (playerType == PlayerType.BOT),
  "difficulty" to aiDifficulty.name,
  "aiTakeover" to aiTakeover,
  "connected" to connected,
  "lastSeenMs" to lastSeenMs,
  "tokens" to tokens,
  "rank" to rank,
)
