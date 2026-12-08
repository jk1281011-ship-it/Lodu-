package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.LudoPlayerSeat
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalIndigoCard
import com.example.ui.theme.RoyalIndigoSurface

/**
 * Match complete hone par 1st, 2nd, 3rd... ranking podium dialog.
 */
@Composable
fun WinnerPodiumDialog(
  seats: List<LudoPlayerSeat>,
  allowPlayAgain: Boolean,
  onPlayAgain: () -> Unit,
  onBackHome: () -> Unit,
) {
  val ranked = seats.sortedWith(compareBy { if (it.rank > 0) it.rank else Int.MAX_VALUE })

  AlertDialog(
    onDismissRequest = {},
    containerColor = RoyalIndigoSurface,
    icon = {
      Icon(
        imageVector = Icons.Filled.EmojiEvents,
        contentDescription = "Winner Trophy",
        tint = RoyalGold,
        modifier = Modifier.size(44.dp),
      )
    },
    title = {
      Text(
        text = "Match Complete!",
        style = MaterialTheme.typography.headlineMedium,
        color = RoyalGold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ranked.forEachIndexed { idx, seat ->
          val rankLabel = when (val r = if (seat.rank > 0) seat.rank else idx + 1) {
            1 -> "1st"
            2 -> "2nd"
            3 -> "3rd"
            else -> "${r}th"
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(RoyalIndigoCard)
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = rankLabel,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = if (idx == 0) RoyalGold else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.width(38.dp),
            )
            Box(
              modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(seat.color.primary)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = seat.name,
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
            )
          }
        }
      }
    },
    confirmButton = {
      if (allowPlayAgain) {
        Button(
          onClick = onPlayAgain,
          modifier = Modifier.testTag("podium_play_again_button"),
        ) {
          Text("Play Again")
        }
      } else {
        Button(
          onClick = onBackHome,
          modifier = Modifier.testTag("podium_home_button"),
        ) {
          Text("Back to Home")
        }
      }
    },
    dismissButton = {
      if (allowPlayAgain) {
        OutlinedButton(
          onClick = onBackHome,
          modifier = Modifier.testTag("podium_home_button"),
        ) {
          Text("Home")
        }
      }
    },
  )
}
