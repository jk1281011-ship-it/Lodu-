package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.audio.SoundManager
import com.example.data.AppSettings
import com.example.data.OnlineRepository
import com.example.data.SettingsRepository
import com.example.game.GameStatus
import com.example.ui.components.SettingsDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GameBoardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnlineLobbyScreen
import com.example.ui.screens.SetupMatchScreen
import com.example.ui.screens.signOutUser
import com.example.ui.theme.LudoRoyaleTheme
import com.example.ui.theme.RoyalGold
import com.example.ui.viewmodel.LocalGameViewModel
import com.example.ui.viewmodel.OnlineViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object Routes {
  const val HOME = "home"
  const val SETUP_COMPUTER = "setup_computer"
  const val SETUP_FRIENDS = "setup_friends"
  const val LOCAL_GAME = "local_game"
  const val ONLINE_LOBBY = "online_lobby"
  const val ONLINE_GAME = "online_game/{roomCode}"
  fun onlineGame(code: String) = "online_game/$code"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val deepLinkCode = extractJoinCode(intent)
    setContent {
      LudoRoyaleTheme(darkTheme = true) {
        LudoAppRoot(initialDeepLinkCode = deepLinkCode)
      }
    }
  }

  private fun extractJoinCode(intent: Intent?): String? {
    val uri = intent?.data ?: return null
    val segment = uri.lastPathSegment ?: return null
    return segment.takeIf { it.matches(Regex("^[0-9]{6}$")) }
  }
}

@Composable
fun LudoAppRoot(initialDeepLinkCode: String?) {
  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      currentUser = auth.currentUser
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
  } else {
    key(user.uid) {
      AuthenticatedApp(
        currentUserId = user.uid,
        googleDisplayName = user.displayName.orEmpty().ifBlank { "Player" },
        googlePhotoUrl = user.photoUrl?.toString(),
        initialDeepLinkCode = initialDeepLinkCode,
      )
    }
  }
}

@Composable
private fun AuthenticatedApp(
  currentUserId: String,
  googleDisplayName: String,
  googlePhotoUrl: String?,
  initialDeepLinkCode: String?,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val settingsRepo = remember(context) { SettingsRepository(context) }
  val soundManager = remember(context) { SoundManager(context) }

  val settings by settingsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
  LaunchedEffect(settings.soundEnabled, settings.hapticsEnabled) {
    soundManager.soundEnabled = settings.soundEnabled
    soundManager.hapticsEnabled = settings.hapticsEnabled
  }

  val onlineViewModel: OnlineViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY])
        val dbId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        OnlineViewModel(OnlineRepository(db), soundManager, currentUserId)
      }
    }
  )

  val localGameViewModel: LocalGameViewModel = viewModel(
    key = "local_$currentUserId",
    factory = viewModelFactory {
      initializer { LocalGameViewModel(soundManager) }
    }
  )

  LaunchedEffect(currentUserId, googleDisplayName) {
    onlineViewModel.syncUserProfile(googleDisplayName, googlePhotoUrl)
  }

  val navController = rememberNavController()
  var showSettings by remember { mutableStateOf(false) }
  val activePlayerName = settings.preferredName.ifBlank { googleDisplayName }

  LaunchedEffect(initialDeepLinkCode) {
    if (!initialDeepLinkCode.isNullOrBlank()) {
      navController.navigate(Routes.ONLINE_LOBBY) { launchSingleTop = true }
    }
  }

  NavHost(
    navController = navController,
    startDestination = Routes.HOME,
  ) {
    composable(Routes.HOME) {
      HomeScreen(
        playerName = activePlayerName,
        onPlayVsComputer = { navController.navigate(Routes.SETUP_COMPUTER) },
        onPlayOnline = { navController.navigate(Routes.ONLINE_LOBBY) },
        onPlayWithFriends = { navController.navigate(Routes.SETUP_FRIENDS) },
        onOpenSettings = { showSettings = true },
      )
    }

    composable(Routes.SETUP_COMPUTER) {
      SetupMatchScreen(
        defaultVsComputer = true,
        defaultPlayerName = activePlayerName,
        onStartMatch = { configs ->
          localGameViewModel.startMatch(configs)
          navController.navigate(Routes.LOCAL_GAME)
        },
        onBack = { navController.popBackStack() },
      )
    }

    composable(Routes.SETUP_FRIENDS) {
      SetupMatchScreen(
        defaultVsComputer = false,
        defaultPlayerName = activePlayerName,
        onStartMatch = { configs ->
          localGameViewModel.startMatch(configs)
          navController.navigate(Routes.LOCAL_GAME)
        },
        onBack = { navController.popBackStack() },
      )
    }

    composable(Routes.LOCAL_GAME) {
      val localState by localGameViewModel.uiState.collectAsStateWithLifecycle()
      val gs = localState.gameState
      if (gs != null) {
        GameBoardScreen(
          gameState = gs,
          validMoves = localState.validMoves,
          isRollingDice = localState.isRollingDice,
          animatedDiceFace = localState.animatedDiceFace,
          soundEnabled = settings.soundEnabled,
          isOnline = false,
          roomCode = null,
          currentUserId = currentUserId,
          secondsRemaining = 15,
          chatMessages = emptyList(),
          unreadChatCount = 0,
          isChatOpen = false,
          onToggleSound = { scope.launch { settingsRepo.setSoundEnabled(!settings.soundEnabled) } },
          onRollDice = { localGameViewModel.rollDice() },
          onTokenTapped = { localGameViewModel.selectToken(it) },
          onOpenChat = {},
          onSendChat = { _, _ -> },
          onRestartLocal = { localGameViewModel.restartMatch() },
          onExitMatch = { navController.popBackStack(Routes.HOME, inclusive = false) },
        )
      }
    }

    composable(Routes.ONLINE_LOBBY) {
      OnlineLobbyScreen(
        viewModel = onlineViewModel,
        playerName = activePlayerName,
        initialJoinCode = initialDeepLinkCode,
        onMatchActive = { code ->
          navController.navigate(Routes.onlineGame(code)) { launchSingleTop = true }
        },
        onBack = {
          onlineViewModel.exitRoom()
          navController.popBackStack()
        },
      )
    }

    composable(
      route = Routes.ONLINE_GAME,
      arguments = listOf(navArgument("roomCode") { type = NavType.StringType }),
    ) { backStackEntry ->
      val code = backStackEntry.arguments?.getString("roomCode").orEmpty()
      val roomState by onlineViewModel.activeRoom.collectAsStateWithLifecycle()
      val secondsRemaining by onlineViewModel.secondsRemaining.collectAsStateWithLifecycle()
      val messages by onlineViewModel.chatMessages.collectAsStateWithLifecycle()
      val unreadCount by onlineViewModel.unreadChatCount.collectAsStateWithLifecycle()
      val isChatOpen by onlineViewModel.isChatOpen.collectAsStateWithLifecycle()
      val isRollingUi by onlineViewModel.isRollingUi.collectAsStateWithLifecycle()

      LaunchedEffect(code) {
        if (onlineViewModel.activeRoomCode.value != code && code.isNotBlank()) {
          onlineViewModel.enterRoom(code)
        }
      }

      when (val rs = roomState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = RoyalGold)
        }
        is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(rs.message)
        }
        is UiState.Success -> {
          val room = rs.data
          if (room == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(color = RoyalGold)
            }
          } else {
            val domainState = room.toDomainGameState()
            val validMoves = onlineViewModel.validMovesForRoom(room)
            GameBoardScreen(
              gameState = domainState,
              validMoves = validMoves,
              isRollingDice = isRollingUi,
              animatedDiceFace = if (domainState.diceValue > 0) domainState.diceValue else 6,
              soundEnabled = settings.soundEnabled,
              isOnline = true,
              roomCode = room.roomCode,
              currentUserId = currentUserId,
              secondsRemaining = secondsRemaining,
              chatMessages = messages,
              unreadChatCount = unreadCount,
              isChatOpen = isChatOpen,
              onToggleSound = { scope.launch { settingsRepo.setSoundEnabled(!settings.soundEnabled) } },
              onRollDice = { onlineViewModel.rollOnlineDice() },
              onTokenTapped = { onlineViewModel.selectOnlineToken(it) },
              onOpenChat = { onlineViewModel.setChatOpen(it) },
              onSendChat = { txt, kind -> onlineViewModel.sendChatMessage(txt, kind) },
              onRestartLocal = {},
              onExitMatch = {
                onlineViewModel.exitRoom()
                navController.popBackStack(Routes.HOME, inclusive = false)
              },
            )
          }
        }
      }
    }
  }

  if (showSettings) {
    SettingsDialog(
      settings = settings,
      userDisplayName = googleDisplayName,
      onToggleSound = { enabled -> scope.launch { settingsRepo.setSoundEnabled(enabled) } },
      onToggleHaptics = { enabled -> scope.launch { settingsRepo.setHapticsEnabled(enabled) } },
      onSaveName = { newName -> scope.launch { settingsRepo.setPreferredName(newName) } },
      onSignOut = {
        onlineViewModel.exitRoom()
        signOutUser(credentialManager, scope)
      },
      onDismiss = { showSettings = false },
    )
  }
}
