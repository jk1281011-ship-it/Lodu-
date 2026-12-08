package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.AiDifficulty
import com.example.game.LudoEngine
import com.example.game.PlayerType
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalIndigoCard
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.RoyalIndigoSurface
import com.example.ui.viewmodel.LocalSlotConfig

/**
 * Vs Computer aur Pass-and-Play ke liye 2 / 4 / 6 player setup screen.
 */
@Composable
fun SetupMatchScreen(
  defaultVsComputer: Boolean,
  defaultPlayerName: String,
  onStartMatch: (List<LocalSlotConfig>) -> Unit,
  onBack: () -> Unit,
) {
  var playerCount by remember { mutableIntStateOf(4) }
  val slots = remember(defaultVsComputer, defaultPlayerName) {
    mutableStateListOf<LocalSlotConfig>().apply {
      val colors = LudoEngine.defaultColorsForCount(6)
      for (i in 0 until 6) {
        val isBot = defaultVsComputer && i > 0
        val name = if (i == 0) defaultPlayerName.ifBlank { "Player 1" }
        else if (isBot) "${colors[i].displayName} Bot"
        else "Player ${i + 1}"
        add(
          LocalSlotConfig(
            seatIndex = i,
            name = name,
            playerType = if (isBot) PlayerType.BOT else PlayerType.HUMAN,
            difficulty = AiDifficulty.MEDIUM,
          )
        )
      }
    }
  }

  val activeColors = LudoEngine.defaultColorsForCount(playerCount)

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
        .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column {
          Text(
            text = if (defaultVsComputer) "Play vs Computer" else "Play with Friends",
            style = MaterialTheme.typography.headlineMedium,
            color = RoyalGold,
          )
          Text(
            text = if (playerCount == 6) "Hexagon 6-Player Board" else "Classic Cross Board",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // 2, 4, 6 Players selector
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf(2, 4, 6).forEachIndexed { idx, count ->
          SegmentedButton(
            selected = playerCount == count,
            onClick = { playerCount = count },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
            modifier = Modifier.testTag("player_count_${count}_button"),
          ) {
            Text("$count Players")
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Column(
        modifier = Modifier
          .weight(1f)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        for (i in 0 until playerCount) {
          val cfg = slots[i]
          val color = activeColors[i]
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = RoyalIndigoCard,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, color.primary.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color.primary)
                )
                Spacer(modifier = Modifier.width(10.dp))
                OutlinedTextField(
                  value = cfg.name,
                  onValueChange = { slots[i] = cfg.copy(name = it.take(20)) },
                  singleLine = true,
                  label = { Text("${color.displayName} Seat") },
                  modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilterChip(
                  selected = cfg.playerType == PlayerType.BOT,
                  onClick = {
                    val nextType = if (cfg.playerType == PlayerType.HUMAN) PlayerType.BOT else PlayerType.HUMAN
                    val nextName = if (nextType == PlayerType.BOT && cfg.name.startsWith("Player")) "${color.displayName} Bot"
                    else if (nextType == PlayerType.HUMAN && cfg.name.endsWith("Bot")) "Player ${i + 1}"
                    else cfg.name
                    slots[i] = cfg.copy(playerType = nextType, name = nextName)
                  },
                  leadingIcon = {
                    Icon(
                      imageVector = if (cfg.playerType == PlayerType.BOT) Icons.Filled.SmartToy else Icons.Filled.Person,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text(if (cfg.playerType == PlayerType.BOT) "AI" else "Human") },
                )
              }

              if (cfg.playerType == PlayerType.BOT) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("AI Level:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  AiDifficulty.entries.forEach { diff ->
                    val selected = cfg.difficulty == diff
                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) RoyalGold else RoyalIndigoSurface)
                        .clickable { slots[i] = cfg.copy(difficulty = diff) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                      Text(
                        text = diff.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) RoyalIndigoDark else Color.White,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Button(
        onClick = { onStartMatch(slots.take(playerCount)) },
        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalIndigoDark),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .testTag("start_local_match_button"),
      ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Start Match", style = MaterialTheme.typography.titleMedium)
      }
    }
  }
}
