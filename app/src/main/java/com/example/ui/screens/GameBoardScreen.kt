package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessageDoc
import com.example.game.GameStatus
import com.example.game.LudoGameState
import com.example.game.MoveOption
import com.example.game.PlayerType
import com.example.ui.components.ChatBottomSheet
import com.example.ui.components.DiceWidget
import com.example.ui.components.LudoBoardCanvas
import com.example.ui.components.PlayerHudCard
import com.example.ui.components.WinnerPodiumDialog
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalIndigoCard
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.RoyalIndigoSurface

/**
 * Shared responsive gameplay screen for both Local/AI matches and Online Multiplayer.
 */
@Composable
fun GameBoardScreen(
  gameState: LudoGameState,
  validMoves: List<MoveOption>,
  isRollingDice: Boolean,
  animatedDiceFace: Int,
  soundEnabled: Boolean,
  isOnline: Boolean,
  roomCode: String?,
  currentUserId: String,
  secondsRemaining: Int,
  chatMessages: List<ChatMessageDoc>,
  unreadChatCount: Int,
  isChatOpen: Boolean,
  onToggleSound: () -> Unit,
  onRollDice: () -> Unit,
  onTokenTapped: (Int) -> Unit,
  onOpenChat: (Boolean) -> Unit,
  onSendChat: (String, String) -> Unit,
  onRestartLocal: () -> Unit,
  onExitMatch: () -> Unit,
) {
  val context = LocalContext.current
  var showExitConfirm by remember { mutableStateOf(false) }

  BackHandler {
    if (gameState.status == GameStatus.FINISHED) onExitMatch() else showExitConfirm = true
  }

  val activeSeat = gameState.seats.getOrNull(gameState.currentTurnSeat)
  val isMyTurn = if (isOnline) {
    activeSeat != null && activeSeat.uid == currentUserId && !activeSeat.isBotOrTakeover
  } else {
    activeSeat != null && activeSeat.playerType == PlayerType.HUMAN
  }

  val canRoll = gameState.status == GameStatus.PLAYING && !gameState.rolled && !isRollingDice && isMyTurn
  val canTapToken = gameState.status == GameStatus.PLAYING && gameState.rolled && !isRollingDice && isMyTurn

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(RoyalIndigoDark, RoyalIndigoSurface, RoyalIndigoDark)))
      .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 620.dp)
        .fillMaxSize()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // TOP CONTROLS BAR
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = {
            if (gameState.status == GameStatus.FINISHED) onExitMatch() else showExitConfirm = true
          },
          modifier = Modifier.size(48.dp),
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Leave match", tint = Color.White)
        }

        if (isOnline && !roomCode.isNullOrBlank()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .clip(RoundedCornerShape(50))
              .background(RoyalIndigoCard)
              .padding(horizontal = 12.dp, vertical = 4.dp),
          ) {
            Text(
              text = "Room #$roomCode",
              style = MaterialTheme.typography.labelLarge,
              color = RoyalGold,
            )
            IconButton(
              onClick = {
                val shareText = "Join my Ludo Royale match! Room Code: $roomCode\nludoroyale://join/$roomCode"
                val intent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, "Share Room"))
              },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(Icons.Filled.Share, contentDescription = "Share room code", tint = Color.White, modifier = Modifier.size(18.dp))
            }
          }
        } else {
          Text(
            text = if (gameState.seats.size == 6) "6P Hexagon Ludo" else "Ludo Royale",
            style = MaterialTheme.typography.titleLarge,
            color = RoyalGold,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onToggleSound,
            modifier = Modifier
              .size(48.dp)
              .testTag("game_sound_toggle"),
          ) {
            Icon(
              imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
              contentDescription = if (soundEnabled) "Mute sound" else "Enable sound",
              tint = RoyalGold,
            )
          }
          if (isOnline) {
            IconButton(
              onClick = { onOpenChat(true) },
              modifier = Modifier
                .size(48.dp)
                .testTag("open_chat_button"),
            ) {
              BadgedBox(
                badge = {
                  if (unreadChatCount > 0) {
                    Badge { Text(unreadChatCount.toString()) }
                  }
                }
              ) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Open room chat", tint = Color.White)
              }
            }
          }
        }
      }

      // PLAYER HUD GRID (Top Half)
      val topSeats = gameState.seats.take((gameState.seats.size + 1) / 2)
      val bottomSeats = gameState.seats.drop((gameState.seats.size + 1) / 2)

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        topSeats.forEach { seat ->
          PlayerHudCard(
            seat = seat,
            boardType = gameState.boardType,
            isCurrentTurn = seat.seatIndex == gameState.currentTurnSeat && gameState.status == GameStatus.PLAYING,
            showTimer = isOnline,
            secondsRemaining = secondsRemaining,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // CENTER BOARD CANVAS
      Box(
        modifier = Modifier
          .weight(1f, fill = false)
          .fillMaxWidth()
          .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
      ) {
        LudoBoardCanvas(
          gameState = gameState,
          validMoves = if (canTapToken) validMoves else emptyList(),
          canInteract = canTapToken,
          onTokenTapped = onTokenTapped,
          modifier = Modifier.widthIn(max = 460.dp),
        )
      }

      // PLAYER HUD GRID (Bottom Half)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        bottomSeats.forEach { seat ->
          PlayerHudCard(
            seat = seat,
            boardType = gameState.boardType,
            isCurrentTurn = seat.seatIndex == gameState.currentTurnSeat && gameState.status == GameStatus.PLAYING,
            showTimer = isOnline,
            secondsRemaining = secondsRemaining,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // BOTTOM DICE & ACTION STRIP
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = RoyalIndigoCard,
        modifier = Modifier
          .fillMaxWidth()
          .border(1.5.dp, (activeSeat?.color?.primary ?: RoyalGold).copy(alpha = 0.65f), RoundedCornerShape(20.dp)),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = activeSeat?.let { "${it.name}'s Turn" } ?: "Ludo Royale",
              style = MaterialTheme.typography.titleMedium,
              color = activeSeat?.color?.primary ?: RoyalGold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = gameState.lastAction,
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.9f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            if (gameState.consecutiveSixes > 0) {
              Text(
                text = "Sixes streak: ${gameState.consecutiveSixes}/3",
                style = MaterialTheme.typography.labelSmall,
                color = RoyalGold,
              )
            }
          }

          Spacer(modifier = Modifier.width(12.dp))

          DiceWidget(
            value = if (isRollingDice) animatedDiceFace else if (gameState.diceValue > 0) gameState.diceValue else animatedDiceFace,
            isRolling = isRollingDice,
            canRoll = canRoll,
            activeColor = activeSeat?.color ?: com.example.game.LudoColor.RED,
            onRollClick = onRollDice,
            size = 64.dp,
          )
        }
      }
    }
  }

  if (isOnline && isChatOpen) {
    ChatBottomSheet(
      messages = chatMessages,
      currentUserId = currentUserId,
      onSendMessage = onSendChat,
      onDismiss = { onOpenChat(false) },
    )
  }

  if (gameState.status == GameStatus.FINISHED) {
    WinnerPodiumDialog(
      seats = gameState.seats,
      allowPlayAgain = !isOnline,
      onPlayAgain = onRestartLocal,
      onBackHome = onExitMatch,
    )
  }

  if (showExitConfirm) {
    AlertDialog(
      onDismissRequest = { showExitConfirm = false },
      containerColor = RoyalIndigoSurface,
      title = { Text("Leave Match?", color = RoyalGold) },
      text = {
        Text(
          text = if (isOnline) "If you leave for more than 30 seconds, Computer AI will take over your turn."
          else "Your current local match progress will be lost.",
          textAlign = TextAlign.Start,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showExitConfirm = false
            onExitMatch()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Leave")
        }
      },
      dismissButton = {
        TextButton(onClick = { showExitConfirm = false }) { Text("Stay") }
      },
    )
  }
}
