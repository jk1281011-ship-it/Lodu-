package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundManager
import com.example.data.ChatMessageDoc
import com.example.data.LudoRoomDoc
import com.example.data.OnlineRepository
import com.example.game.AiDifficulty
import com.example.game.GameStatus
import com.example.game.LudoColor
import com.example.game.LudoEngine
import com.example.game.MoveOption
import com.example.game.PlayerType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

/**
 * Online Multiplayer + Live Chat ViewModel (currentUserId se keyed).
 * 15-sec turn timer, 8-sec heartbeat, 30-sec disconnect AI takeover aur unread chat counter manage karta hai.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class OnlineViewModel(
  private val repository: OnlineRepository,
  private val soundManager: SoundManager,
  val currentUserId: String,
) : ViewModel() {

  private val _activeRoomCode = MutableStateFlow<String?>(null)
  val activeRoomCode: StateFlow<String?> = _activeRoomCode.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _secondsRemaining = MutableStateFlow(15)
  val secondsRemaining: StateFlow<Int> = _secondsRemaining.asStateFlow()

  private val _isChatOpen = MutableStateFlow(false)
  val isChatOpen: StateFlow<Boolean> = _isChatOpen.asStateFlow()

  private val _unreadChatCount = MutableStateFlow(0)
  val unreadChatCount: StateFlow<Int> = _unreadChatCount.asStateFlow()

  private val _isRollingUi = MutableStateFlow(false)
  val isRollingUi: StateFlow<Boolean> = _isRollingUi.asStateFlow()

  private var seenMessageCount = 0
  private var previousTurnKey = ""
  private var lastPlayActionNote = ""
  private var timerAndPresenceJob: Job? = null

  val myRooms: StateFlow<UiState<List<LudoRoomDoc>>> = repository.observeMyRooms(currentUserId)
    .map<List<LudoRoomDoc>, UiState<List<LudoRoomDoc>>> { UiState.Success(it) }
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val root = firestoreError ?: error
      Log.w(TAG, "Failed observing rooms", root)
      emit(UiState.Error(root.message ?: "Failed to load online rooms"))
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val activeRoom: StateFlow<UiState<LudoRoomDoc?>> = _activeRoomCode
    .flatMapLatest { code ->
      if (code.isNullOrBlank()) flowOf(UiState.Success(null))
      else repository.observeRoom(code)
        .map<LudoRoomDoc?, UiState<LudoRoomDoc?>> { UiState.Success(it) }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val root = firestoreError ?: error
          Log.w(TAG, "Failed observing room $code", root)
          emit(UiState.Error(root.message ?: "Failed to sync room"))
        }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(null))

  val chatMessages: StateFlow<List<ChatMessageDoc>> = _activeRoomCode
    .flatMapLatest { code ->
      if (code.isNullOrBlank()) flowOf(emptyList())
      else repository.observeChatMessages(code)
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          Log.w(TAG, "Chat listener error", firestoreError ?: error)
          emit(emptyList())
        }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  init {
    // Chat unread badge tracking
    viewModelScope.launch {
      chatMessages.collect { list ->
        if (_isChatOpen.value) {
          seenMessageCount = list.size
          _unreadChatCount.value = 0
        } else if (list.size > seenMessageCount) {
          val newOnes = list.drop(seenMessageCount).count { it.senderUid != currentUserId }
          if (newOnes > 0) _unreadChatCount.value += newOnes
          seenMessageCount = list.size
        }
      }
    }

    // Sound effects + AI / 15s turn timer loop jab room PLAYING ho
    viewModelScope.launch {
      activeRoom.collect { state ->
        val room = (state as? UiState.Success)?.data
        if (room != null && room.status == GameStatus.PLAYING.name) {
          if (room.lastAction != lastPlayActionNote) {
            lastPlayActionNote = room.lastAction
            if (room.lastAction.contains("captured", ignoreCase = true)) soundManager.playCapture()
            else if (room.lastAction.contains("Home", ignoreCase = true)) soundManager.playHomeReached()
            else if (room.lastAction.contains("rolled 6", ignoreCase = true)) soundManager.playSixRolled()
            else if (room.rolled) soundManager.playDiceRoll()
          }
          val turnKey = "${room.roomCode}:${room.currentTurnSeat}:${room.rolled}:${room.turnStartedAt?.seconds ?: 0L}"
          if (turnKey != previousTurnKey) {
            previousTurnKey = turnKey
            restartTurnCountdownAndBot(room)
          }
        } else {
          if (room?.status == GameStatus.FINISHED.name && room.lastAction != lastPlayActionNote) {
            lastPlayActionNote = room.lastAction
            soundManager.playVictoryFanfare()
          }
          timerAndPresenceJob?.cancel()
        }
      }
    }
  }

  fun syncUserProfile(displayName: String, photoUrl: String?) {
    viewModelScope.launch {
      repository.ensureUserProfile(displayName, photoUrl)
    }
  }

  fun createRoom(hostName: String, playerCount: Int, onEnteredRoom: (String) -> Unit) {
    viewModelScope.launch {
      _isBusy.value = true
      _statusBanner.value = null
      val res = repository.createRoom(hostName, playerCount)
      _isBusy.value = false
      res.onSuccess { code ->
        enterRoom(code)
        onEnteredRoom(code)
      }.onFailure { err ->
        _statusBanner.value = err.localizedMessage ?: "Failed to create room"
      }
    }
  }

  fun joinRoom(roomCode: String, playerName: String, onEnteredRoom: (String) -> Unit) {
    viewModelScope.launch {
      _isBusy.value = true
      _statusBanner.value = null
      val res = repository.joinRoom(roomCode, playerName)
      _isBusy.value = false
      res.onSuccess { code ->
        enterRoom(code)
        onEnteredRoom(code)
      }.onFailure { err ->
        _statusBanner.value = err.localizedMessage ?: "Failed to join room"
      }
    }
  }

  fun enterRoom(roomCode: String) {
    seenMessageCount = 0
    _unreadChatCount.value = 0
    previousTurnKey = ""
    lastPlayActionNote = ""
    _activeRoomCode.value = roomCode
    startHeartbeatLoop(roomCode)
  }

  fun exitRoom() {
    val code = _activeRoomCode.value
    timerAndPresenceJob?.cancel()
    heartbeatJob?.cancel()
    _activeRoomCode.value = null
    if (code != null) {
      viewModelScope.launch {
        repository.leaveWaitingRoom(code)
      }
    }
  }

  fun toggleLobbySeatBot(seatIndex: Int, difficulty: AiDifficulty = AiDifficulty.MEDIUM) {
    val code = _activeRoomCode.value ?: return
    viewModelScope.launch {
      repository.toggleLobbySeatBot(code, seatIndex, difficulty)
    }
  }

  fun startMatch() {
    val code = _activeRoomCode.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.startMatch(code)
      _isBusy.value = false
      res.onFailure { _statusBanner.value = it.localizedMessage ?: "Could not start match" }
    }
  }

  fun rollOnlineDice() {
    val code = _activeRoomCode.value ?: return
    if (_isRollingUi.value) return
    viewModelScope.launch {
      _isRollingUi.value = true
      soundManager.playDiceRoll()
      delay(280L)
      val res = repository.performOnlineRoll(code)
      _isRollingUi.value = false
      res.onFailure { _statusBanner.value = it.localizedMessage ?: "Roll failed" }
    }
  }

  fun selectOnlineToken(tokenIndex: Int) {
    val code = _activeRoomCode.value ?: return
    viewModelScope.launch {
      soundManager.playTokenHop()
      val res = repository.performOnlineMove(code, tokenIndex)
      res.onFailure { _statusBanner.value = it.localizedMessage ?: "Move failed" }
    }
  }

  fun setChatOpen(open: Boolean) {
    _isChatOpen.value = open
    if (open) {
      seenMessageCount = chatMessages.value.size
      _unreadChatCount.value = 0
    }
  }

  fun sendChatMessage(text: String, kind: String = "TEXT") {
    val room = (activeRoom.value as? UiState.Success)?.data ?: return
    val state = room.toDomainGameState()
    val mySeat = state.seats.firstOrNull { it.uid == currentUserId }
    val senderName = mySeat?.name ?: "Player"
    val senderColor = mySeat?.color ?: LudoColor.RED
    viewModelScope.launch {
      repository.sendChatMessage(
        roomCode = room.roomCode,
        senderName = senderName,
        senderColor = senderColor,
        text = text,
        kind = kind,
        memberUids = room.memberUids,
      ).onFailure {
        _statusBanner.value = it.localizedMessage ?: "Message failed"
      }
    }
  }

  fun validMovesForRoom(room: LudoRoomDoc?): List<MoveOption> {
    if (room == null || room.status != GameStatus.PLAYING.name || !room.rolled) return emptyList()
    val state = room.toDomainGameState()
    val active = state.seats.getOrNull(state.currentTurnSeat) ?: return emptyList()
    if (active.uid != currentUserId || active.isBotOrTakeover) return emptyList()
    return LudoEngine.getValidMoves(state, state.diceValue)
  }

  fun clearBanner() {
    _statusBanner.value = null
  }

  private fun restartTurnCountdownAndBot(room: LudoRoomDoc) {
    timerAndPresenceJob?.cancel()
    timerAndPresenceJob = viewModelScope.launch {
      val state = room.toDomainGameState()
      val activeSeat = state.seats.getOrNull(state.currentTurnSeat) ?: return@launch
      val coordinatorUid = state.seats
        .firstOrNull { it.uid.isNotBlank() && it.connected && !it.aiTakeover }?.uid
        ?: room.hostUid

      // Bot ya AI-takeover seat ke liye coordinator turant move chalega
      if (activeSeat.isBotOrTakeover && currentUserId == coordinatorUid) {
        _secondsRemaining.value = 15
        delay(if (state.rolled) 700L else 850L)
        repository.executeAiOrTimeoutStep(room.roomCode, isTimeoutForced = false)
        return@launch
      }

      // 15 second turn timer
      val startMs = room.turnStartedAt?.toDate()?.time ?: System.currentTimeMillis()
      while (true) {
        val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(0)
        val left = (15 - elapsedSec).coerceIn(0, 15)
        _secondsRemaining.value = left
        if (left == 0) {
          if (currentUserId == coordinatorUid || currentUserId == activeSeat.uid) {
            repository.executeAiOrTimeoutStep(room.roomCode, isTimeoutForced = true)
          }
          break
        }
        delay(500L)
      }
    }
  }

  private var heartbeatJob: Job? = null

  private fun startHeartbeatLoop(roomCode: String) {
    heartbeatJob?.cancel()
    heartbeatJob = viewModelScope.launch {
      while (true) {
        repository.syncPresenceAndTakeovers(roomCode)
        delay(8_000L)
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    timerAndPresenceJob?.cancel()
    heartbeatJob?.cancel()
  }

  private companion object {
    const val TAG = "OnlineVM"
  }
}
