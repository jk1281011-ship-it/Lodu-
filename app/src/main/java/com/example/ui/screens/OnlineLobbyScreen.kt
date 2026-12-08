package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.AiDifficulty
import com.example.game.GameStatus
import com.example.game.PlayerType
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalIndigoCard
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.RoyalIndigoSurface
import com.example.ui.viewmodel.OnlineViewModel
import com.example.ui.viewmodel.UiState

/**
 * Online Multiplayer Lobby: Create Room (2/4/6 players), Join by 6-digit code,
 * share link, waiting room bot-fill & start match.
 */
@Composable
fun OnlineLobbyScreen(
  viewModel: OnlineViewModel,
  playerName: String,
  initialJoinCode: String?,
  onMatchActive: (String) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val activeRoomState by viewModel.activeRoom.collectAsStateWithLifecycle()
  val myRoomsState by viewModel.myRooms.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

  var selectedCount by remember { mutableIntStateOf(4) }
  var joinCodeInput by remember(initialJoinCode) { mutableStateOf(initialJoinCode.orEmpty()) }

  val activeRoom = (activeRoomState as? UiState.Success)?.data

  // Jab match PLAYING ho jaye, turant game board screen par le jao
  LaunchedEffect(activeRoom?.status, activeRoom?.roomCode) {
    if (activeRoom != null && activeRoom.status == GameStatus.PLAYING.name) {
      onMatchActive(activeRoom.roomCode)
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(RoyalIndigoDark, RoyalIndigoSurface)))
      .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 580.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = {
            if (activeRoom != null) viewModel.exitRoom() else onBack()
          },
          modifier = Modifier.size(48.dp),
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (activeRoom == null) "Online Multiplayer" else "Room #${activeRoom.roomCode}",
          style = MaterialTheme.typography.headlineMedium,
          color = RoyalGold,
        )
      }

      if (banner != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = banner!!,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      if (activeRoom == null) {
        // CREATE ROOM CARD
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = RoyalIndigoCard,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, RoyalGold.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Create a New Room", style = MaterialTheme.typography.titleLarge, color = RoyalGold)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              listOf(2, 4, 6).forEachIndexed { idx, count ->
                SegmentedButton(
                  selected = selectedCount == count,
                  onClick = { selectedCount = count },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                ) {
                  Text(if (count == 6) "6P Hex" else "${count}P")
                }
              }
            }
            Button(
              onClick = { viewModel.createRoom(playerName, selectedCount) {} },
              enabled = !isBusy,
              colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalIndigoDark),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("create_room_button"),
            ) {
              if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = RoyalIndigoDark)
              else {
                Icon(Icons.Filled.AddCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Create 6-Digit Room")
              }
            }
          }
        }

        // JOIN ROOM CARD
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = RoyalIndigoCard,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LudoGreen.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Join with 6-Digit Code", style = MaterialTheme.typography.titleLarge, color = LudoGreen)
            OutlinedTextField(
              value = joinCodeInput,
              onValueChange = { joinCodeInput = it.filter(Char::isDigit).take(6) },
              label = { Text("Room Code (e.g. 482915)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("join_room_code_input"),
            )
            Button(
              onClick = { viewModel.joinRoom(joinCodeInput, playerName) {} },
              enabled = !isBusy && joinCodeInput.length == 6,
              colors = ButtonDefaults.buttonColors(containerColor = LudoGreen, contentColor = RoyalIndigoDark),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("join_room_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Join Room")
            }
          }
        }

        // ACTIVE ROOMS TO REJOIN
        val myRooms = (myRoomsState as? UiState.Success)?.data.orEmpty()
        if (myRooms.isNotEmpty()) {
          Text("Your Active Rooms", style = MaterialTheme.typography.titleLarge, color = Color.White)
          myRooms.forEach { room ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = RoyalIndigoCard,
              modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.enterRoom(room.roomCode) },
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column {
                  Text(
                    text = "Room #${room.roomCode}",
                    style = MaterialTheme.typography.titleMedium,
                    color = RoyalGold,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "${room.playerCount} Players • ${room.status}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text("Rejoin", style = MaterialTheme.typography.labelLarge, color = LudoGreen)
              }
            }
          }
        }
      } else {
        // WAITING LOBBY VIEW
        val state = activeRoom.toDomainGameState()
        val isHost = activeRoom.hostUid == viewModel.currentUserId

        Surface(
          shape = RoundedCornerShape(20.dp),
          color = RoyalIndigoCard,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, RoyalGold.copy(alpha = 0.6f), RoundedCornerShape(20.dp)),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text("Share Room Code", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                  text = activeRoom.roomCode,
                  style = MaterialTheme.typography.headlineLarge,
                  color = RoyalGold,
                )
              }
              OutlinedButton(
                onClick = {
                  val shareText = "Join my Ludo Royale match! Room Code: ${activeRoom.roomCode}\nLink: ludoroyale://join/${activeRoom.roomCode}"
                  val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                  }
                  context.startActivity(Intent.createChooser(intent, "Invite Friends"))
                },
                modifier = Modifier.testTag("share_room_button"),
              ) {
                Icon(Icons.Filled.Share, contentDescription = "Share room", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Invite")
              }
            }

            Text(
              text = "${activeRoom.playerCount}-Player ${if (activeRoom.playerCount == 6L) "Hexagon" else "Classic"} Match",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White,
            )
          }
        }

        state.seats.forEach { seat ->
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = RoyalIndigoCard,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, seat.color.primary.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(seat.color.primary)
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(seat.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                  text = when {
                    seat.uid.isNotBlank() -> if (seat.uid == activeRoom.hostUid) "Host" else "Joined"
                    seat.playerType == PlayerType.BOT -> "Computer AI (${seat.aiDifficulty.label})"
                    else -> "Open slot — share code to invite"
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (isHost && seat.uid.isBlank()) {
                FilterChip(
                  selected = seat.playerType == PlayerType.BOT,
                  onClick = { viewModel.toggleLobbySeatBot(seat.seatIndex, AiDifficulty.MEDIUM) },
                  leadingIcon = { Icon(Icons.Filled.SmartToy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                  label = { Text(if (seat.playerType == PlayerType.BOT) "Bot" else "+Bot") },
                )
              }
            }
          }
        }

        if (isHost) {
          Button(
            onClick = { viewModel.startMatch() },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalIndigoDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("start_online_match_button"),
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Start Match (Empty slots become AI)")
          }
        } else {
          Text(
            text = "Waiting for host to start the match...",
            style = MaterialTheme.typography.bodyLarge,
            color = RoyalGold,
          )
        }
      }
    }
  }
}
