package com.example.data

import android.content.Context
import com.example.R
import com.example.game.AiDifficulty
import com.example.game.GameStatus
import com.example.game.LudoAi
import com.example.game.LudoColor
import com.example.game.LudoEngine
import com.example.game.LudoPlayerSeat
import com.example.game.PlayerType
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/**
 * Online Multiplayer + Live Chat Firestore Repository.
 * Har mutation transactions aur server timestamps ke through hoti hai taaki cheating aur race conditions na hon.
 */
class OnlineRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google first.")

  suspend fun ensureUserProfile(displayName: String, photoUrl: String?): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "users/$uid"
    return try {
      val ref = db.collection("users").document(uid)
      val snap = ref.get().await()
      val safeName = displayName.trim().ifBlank { "Player" }.take(40)
      if (!snap.exists()) {
        val payload = buildMap<String, Any> {
          put("userId", uid)
          put("displayName", safeName)
          if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(500))
          put("gamesPlayed", 0L)
          put("gamesWon", 0L)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }
        ref.set(payload).await()
      } else {
        val updates = buildMap<String, Any> {
          put("displayName", safeName)
          if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(500))
          put("updatedAt", FieldValue.serverTimestamp())
        }
        ref.update(updates).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun createRoom(hostName: String, playerCount: Int): Result<String> {
    val validCount = if (playerCount in listOf(2, 4, 6)) playerCount else 4
    var attemptPath = "rooms"
    return try {
      val uid = requireUserId()
      val cleanName = hostName.trim().ifBlank { "Host" }.take(40)
      val colors = LudoEngine.defaultColorsForCount(validCount)
      val nowMs = System.currentTimeMillis()

      // Unique 6-digit room code generate karo
      var createdCode: String? = null
      for (attempt in 0..8) {
        val code = Random.nextInt(100000, 1000000).toString()
        val ref = db.collection("rooms").document(code)
        attemptPath = ref.path
        val existing = ref.get().await()
        if (!existing.exists()) {
          val seats = List(validCount) { idx ->
            if (idx == 0) {
              LudoPlayerSeat(
                seatIndex = 0,
                armIndex = LudoEngine.physicalArmForSeat(validCount, 0),
                color = colors[0],
                name = cleanName,
                playerType = PlayerType.HUMAN,
                uid = uid,
                connected = true,
                lastSeenMs = nowMs,
              ).toFirestoreMap()
            } else {
              LudoPlayerSeat(
                seatIndex = idx,
                armIndex = LudoEngine.physicalArmForSeat(validCount, idx),
                color = colors[idx],
                name = "Waiting...",
                playerType = PlayerType.HUMAN,
                uid = "",
                connected = false,
                lastSeenMs = 0L,
              ).toFirestoreMap()
            }
          }

          val payload = mapOf(
            "roomCode" to code,
            "hostUid" to uid,
            "status" to GameStatus.WAITING.name,
            "playerCount" to validCount,
            "memberUids" to listOf(uid),
            "seats" to seats,
            "currentTurnSeat" to 0,
            "diceValue" to 0,
            "rolled" to false,
            "consecutiveSixes" to 0,
            "turnStartedAt" to FieldValue.serverTimestamp(),
            "turnTimeoutSeconds" to 15,
            "lastAction" to "$cleanName created the room",
            "finishedCount" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          ref.set(payload).await()
          createdCode = code
          break
        }
      }
      if (createdCode == null) {
        Result.failure(IllegalStateException("Could not allocate a room code. Please try again."))
      } else {
        Result.success(createdCode)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, attemptPath)
      Result.failure(e)
    }
  }

  suspend fun joinRoom(roomCode: String, playerName: String): Result<String> {
    val cleanCode = roomCode.trim()
    if (!cleanCode.matches(Regex("^[0-9]{6}$"))) {
      return Result.failure(IllegalArgumentException("Enter a valid 6-digit room code."))
    }
    val docRef = db.collection("rooms").document(cleanCode)
    return try {
      val uid = requireUserId()
      val cleanName = playerName.trim().ifBlank { "Player" }.take(40)
      val nowMs = System.currentTimeMillis()

      db.runTransaction { tx ->
        val snap = tx.get(docRef)
        val room = snap.toObject(LudoRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("Room $cleanCode not found.")

        // Agar user pehle se member hai to seedha rejoin allow karo
        if (uid in room.memberUids) {
          return@runTransaction cleanCode
        }
        if (room.status != GameStatus.WAITING.name) {
          throw IllegalStateException("Match has already started in room $cleanCode.")
        }
        val state = room.toDomainGameState()
        val openSeat = state.seats.firstOrNull { it.uid.isBlank() && it.playerType == PlayerType.HUMAN }
          ?: throw IllegalStateException("Room $cleanCode is full!")

        val updatedSeats = state.seats.map { seat ->
          if (seat.seatIndex == openSeat.seatIndex) {
            seat.copy(uid = uid, name = cleanName, connected = true, lastSeenMs = nowMs).toFirestoreMap()
          } else {
            seat.toFirestoreMap()
          }
        }

        tx.update(
          docRef,
          mapOf(
            "memberUids" to (room.memberUids + uid),
            "seats" to updatedSeats,
            "lastAction" to "$cleanName joined!",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        cleanCode
      }.await()

      Result.success(cleanCode)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  fun observeRoom(roomCode: String): Flow<LudoRoomDoc?> = flow {
    val uid = requireUserId()
    val ref = db.collection("rooms").document(roomCode)
    emitAll(
      ref.snapshots()
        .map { snap ->
          if (snap.exists()) snap.toObject(LudoRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          else null
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, ref.path)
          }
          throw error
        }
    )
  }

  fun observeMyRooms(userId: String): Flow<List<LudoRoomDoc>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "User mismatch" }
    val path = "rooms"
    emitAll(
      db.collection(path)
        .whereArrayContains("memberUids", userId)
        .snapshots()
        .map { qs ->
          qs.toObjects(LudoRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter { it.status != GameStatus.FINISHED.name }
            .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun toggleLobbySeatBot(roomCode: String, seatIndex: Int, difficulty: AiDifficulty): Result<Unit> {
    val ref = db.collection("rooms").document(roomCode)
    return try {
      val uid = requireUserId()
      db.runTransaction { tx ->
        val room = tx.get(ref).toObject(LudoRoomDoc::class.java) ?: return@runTransaction
        if (room.hostUid != uid || room.status != GameStatus.WAITING.name) return@runTransaction
        val state = room.toDomainGameState()
        val updatedSeats = state.seats.map { seat ->
          if (seat.seatIndex == seatIndex && seat.uid.isBlank()) {
            if (seat.playerType == PlayerType.BOT) {
              seat.copy(playerType = PlayerType.HUMAN, name = "Waiting...").toFirestoreMap()
            } else {
              seat.copy(
                playerType = PlayerType.BOT,
                aiDifficulty = difficulty,
                name = "${seat.color.displayName} Bot",
              ).toFirestoreMap()
            }
          } else {
            seat.toFirestoreMap()
          }
        }
        tx.update(
          ref,
          mapOf(
            "seats" to updatedSeats,
            "lastAction" to "Lobby updated by host",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun startMatch(roomCode: String): Result<Unit> {
    val ref = db.collection("rooms").document(roomCode)
    return try {
      val uid = requireUserId()
      val nowMs = System.currentTimeMillis()
      db.runTransaction { tx ->
        val room = tx.get(ref).toObject(LudoRoomDoc::class.java)
          ?: throw IllegalStateException("Room not found")
        if (room.hostUid != uid || room.status != GameStatus.WAITING.name) return@runTransaction

        val state = room.toDomainGameState()
        // Empty human slots ko automatically Medium Bot bana do taaki game start ho sake
        val readySeats = state.seats.map { seat ->
          if (seat.uid.isBlank() && seat.playerType == PlayerType.HUMAN) {
            seat.copy(
              playerType = PlayerType.BOT,
              aiDifficulty = AiDifficulty.MEDIUM,
              name = "${seat.color.displayName} Bot",
            ).toFirestoreMap()
          } else {
            seat.copy(lastSeenMs = if (seat.uid.isNotBlank()) nowMs else 0L).toFirestoreMap()
          }
        }

        tx.update(
          ref,
          mapOf(
            "seats" to readySeats,
            "status" to GameStatus.PLAYING.name,
            "currentTurnSeat" to 0,
            "diceValue" to 0,
            "rolled" to false,
            "consecutiveSixes" to 0,
            "turnStartedAt" to FieldValue.serverTimestamp(),
            "lastAction" to "Match started! ${state.seats.first().name}'s turn.",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun leaveWaitingRoom(roomCode: String): Result<Unit> {
    val ref = db.collection("rooms").document(roomCode)
    return try {
      val uid = requireUserId()
      val snap = ref.get().await()
      val room = snap.toObject(LudoRoomDoc::class.java) ?: return Result.success(Unit)
      if (room.status != GameStatus.WAITING.name) return Result.success(Unit)
      if (room.hostUid == uid && room.memberUids.size <= 1) {
        ref.delete().await()
      } else if (uid in room.memberUids) {
        val state = room.toDomainGameState()
        val updatedSeats = state.seats.map { seat ->
          if (seat.uid == uid) {
            seat.copy(uid = "", name = "Waiting...", connected = false).toFirestoreMap()
          } else seat.toFirestoreMap()
        }
        ref.update(
          mapOf(
            "memberUids" to room.memberUids.filter { it != uid },
            "seats" to updatedSeats,
            "lastAction" to "A player left the lobby",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun performOnlineRoll(roomCode: String): Result<Int> {
    val ref = db.collection("rooms").document(roomCode)
    return try {
      val uid = requireUserId()
      val rolledValue = db.runTransaction { tx ->
        val room = tx.get(ref).toObject(LudoRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("Room missing")
        if (room.status != GameStatus.PLAYING.name || room.rolled) return@runTransaction 0
        val state = room.toDomainGameState()
        val seat = state.seats.getOrNull(state.currentTurnSeat) ?: return@runTransaction 0
        if (seat.uid != uid || seat.isBotOrTakeover) return@runTransaction 0

        val roll = LudoEngine.rollDiceValue()
        val next = LudoEngine.applyRoll(state, roll)
        tx.update(
          ref,
          mapOf(
            "currentTurnSeat" to next.currentTurnSeat,
            "diceValue" to next.diceValue,
            "rolled" to next.rolled,
            "consecutiveSixes" to next.consecutiveSixes,
            "turnStartedAt" to FieldValue.serverTimestamp(),
            "lastAction" to next.lastAction.take(200),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        roll
      }.await()
      Result.success(rolledValue)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun performOnlineMove(roomCode: String, tokenIndex: Int): Result<Boolean> {
    val ref = db.collection("rooms").document(roomCode)
    return try {
      val uid = requireUserId()
      val moved = db.runTransaction { tx ->
        val room = tx.get(ref).toObject(LudoRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return@runTransaction false
        if (room.status != GameStatus.PLAYING.name || !room.rolled) return@runTransaction false
        val state = room.toDomainGameState()
        val seat = state.seats.getOrNull(state.currentTurnSeat) ?: return@runTransaction false
        if (seat.uid != uid) return@runTransaction false

        val moveResult = LudoEngine.applyMove(state, tokenIndex) ?: return@runTransaction false
        val next = moveResult.nextState
        tx.update(
          ref,
          mapOf(
            "seats" to next.seats.map { it.toFirestoreMap() },
            "status" to next.status.name,
            "currentTurnSeat" to next.currentTurnSeat,
            "diceValue" to next.diceValue,
            "rolled" to next.rolled,
            "consecutiveSixes" to next.consecutiveSixes,
            "finishedCount" to next.finishedCount,
            "turnStartedAt" to FieldValue.serverTimestamp(),
            "lastAction" to next.lastAction.take(200),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        true
      }.await()
      Result.success(moved)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ref.path)
      Result.failure(e)
    }
  }

  /**
   * Bot / AI-takeover turns aur 15-sec turn timeout auto-move execute karta hai.
   */
  suspend fun executeAiOrTimeoutStep(roomCode: String, isTimeoutForced: Boolean): Result<Unit> {
    val ref = db.collection("rooms").document(roomCode)
    return try {
      requireUserId()
      db.runTransaction { tx ->
        val room = tx.get(ref).toObject(LudoRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return@runTransaction
        if (room.status != GameStatus.PLAYING.name) return@runTransaction
        val state = room.toDomainGameState()
        val seat = state.seats.getOrNull(state.currentTurnSeat) ?: return@runTransaction

        if (!isTimeoutForced && !seat.isBotOrTakeover) return@runTransaction

        if (!state.rolled) {
          val roll = LudoEngine.rollDiceValue()
          val next = LudoEngine.applyRoll(state, roll)
          val timeoutPrefix = if (isTimeoutForced && !seat.isBotOrTakeover) "[Auto] " else ""
          tx.update(
            ref,
            mapOf(
              "currentTurnSeat" to next.currentTurnSeat,
              "diceValue" to next.diceValue,
              "rolled" to next.rolled,
              "consecutiveSixes" to next.consecutiveSixes,
              "turnStartedAt" to FieldValue.serverTimestamp(),
              "lastAction" to (timeoutPrefix + next.lastAction).take(200),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        } else {
          val chosen = LudoAi.chooseMove(state, seat.aiDifficulty)
          if (chosen == null) {
            val nextSeat = LudoEngine.nextActiveSeatIndex(state.seats, state.currentTurnSeat)
            tx.update(
              ref,
              mapOf(
                "currentTurnSeat" to nextSeat,
                "diceValue" to 0,
                "rolled" to false,
                "consecutiveSixes" to 0,
                "turnStartedAt" to FieldValue.serverTimestamp(),
                "lastAction" to "${seat.name}'s turn skipped (timeout)",
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
          } else {
            val moveResult = LudoEngine.applyMove(state, chosen.tokenIndex) ?: return@runTransaction
            val next = moveResult.nextState
            val prefix = if (isTimeoutForced && !seat.isBotOrTakeover) "[Auto] " else ""
            tx.update(
              ref,
              mapOf(
                "seats" to next.seats.map { it.toFirestoreMap() },
                "status" to next.status.name,
                "currentTurnSeat" to next.currentTurnSeat,
                "diceValue" to next.diceValue,
                "rolled" to next.rolled,
                "consecutiveSixes" to next.consecutiveSixes,
                "finishedCount" to next.finishedCount,
                "turnStartedAt" to FieldValue.serverTimestamp(),
                "lastAction" to (prefix + next.lastAction).take(200),
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
          }
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ref.path)
      Result.failure(e)
    }
  }

  /**
   * Player presence heartbeat (8s interval) + 30s disconnect ke baad AI takeover + reconnect reclaim.
   */
  suspend fun syncPresenceAndTakeovers(roomCode: String): Result<Unit> {
    val ref = db.collection("rooms").document(roomCode)
    return try {
      val uid = requireUserId()
      val nowMs = System.currentTimeMillis()
      db.runTransaction { tx ->
        val room = tx.get(ref).toObject(LudoRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return@runTransaction
        if (room.status != GameStatus.PLAYING.name) return@runTransaction
        val state = room.toDomainGameState()
        var changed = false
        var actionNote = room.lastAction

        val updatedSeats = state.seats.map { seat ->
          when {
            seat.uid == uid -> {
              val reclaimed = seat.aiTakeover
              if (!seat.connected || reclaimed || nowMs - seat.lastSeenMs >= 6_000L) {
                changed = true
                if (reclaimed) actionNote = "${seat.name} reconnected!"
                seat.copy(connected = true, aiTakeover = false, lastSeenMs = nowMs).toFirestoreMap()
              } else seat.toFirestoreMap()
            }
            seat.uid.isNotBlank() && seat.playerType == PlayerType.HUMAN && !seat.aiTakeover &&
              seat.lastSeenMs > 0L && (nowMs - seat.lastSeenMs >= 30_000L) -> {
              changed = true
              actionNote = "${seat.name} disconnected (30s) — AI took over!"
              seat.copy(connected = false, aiTakeover = true, aiDifficulty = AiDifficulty.MEDIUM).toFirestoreMap()
            }
            else -> seat.toFirestoreMap()
          }
        }

        if (changed) {
          tx.update(
            ref,
            mapOf(
              "seats" to updatedSeats,
              "lastAction" to actionNote.take(200),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ref.path)
      Result.failure(e)
    }
  }

  fun observeChatMessages(roomCode: String): Flow<List<ChatMessageDoc>> = flow {
    val uid = requireUserId()
    val path = "rooms/$roomCode/messages"
    emitAll(
      db.collection("rooms").document(roomCode).collection("messages")
        .whereArrayContains("memberUids", uid)
        .snapshots()
        .map { qs ->
          qs.toObjects(ChatMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun sendChatMessage(
    roomCode: String,
    senderName: String,
    senderColor: LudoColor,
    text: String,
    kind: String,
    memberUids: List<String>,
  ): Result<Unit> {
    val cleanText = text.trim().take(300)
    if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
    val messagesRef = db.collection("rooms").document(roomCode).collection("messages").document()
    return try {
      val uid = requireUserId()
      val safeMembers = if (uid in memberUids) memberUids else (memberUids + uid)
      val payload = mapOf(
        "roomId" to roomCode,
        "senderUid" to uid,
        "senderName" to senderName.trim().ifBlank { "Player" }.take(40),
        "senderColor" to senderColor.name,
        "text" to cleanText,
        "kind" to kind,
        "memberUids" to safeMembers.take(6),
        "createdAt" to FieldValue.serverTimestamp(),
      )
      messagesRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, messagesRef.path)
      Result.failure(e)
    }
  }
}
