package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.LudoEngine
import com.example.game.BoardType
import com.example.game.LudoPlayerSeat
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalIndigoCard
import com.example.ui.theme.RoyalIndigoElevated

/**
 * Compact player HUD card: avatar initial, color ring, turn highlight, 15s timer aur home progress dots.
 */
@Composable
fun PlayerHudCard(
  seat: LudoPlayerSeat,
  boardType: BoardType,
  isCurrentTurn: Boolean,
  showTimer: Boolean,
  secondsRemaining: Int,
  modifier: Modifier = Modifier,
) {
  val borderCol by animateColorAsState(
    targetValue = if (isCurrentTurn) RoyalGold else seat.color.primary.copy(alpha = 0.45f),
    label = "hud_border",
  )
  val bgCol = if (isCurrentTurn) RoyalIndigoElevated else RoyalIndigoCard
  val maxP = LudoEngine.maxProgress(boardType)
  val homeCount = seat.tokens.count { it >= maxP }

  Column(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .background(bgCol)
      .border(width = if (isCurrentTurn) 2.dp else 1.dp, color = borderCol, shape = RoundedCornerShape(14.dp))
      .padding(horizontal = 10.dp, vertical = 8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(CircleShape)
          .background(seat.color.primary)
          .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        if (seat.isBotOrTakeover) {
          Icon(
            imageVector = Icons.Filled.SmartToy,
            contentDescription = "AI Player",
            tint = Color.White,
            modifier = Modifier.size(16.dp),
          )
        } else {
          Text(
            text = seat.name.take(1).uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = seat.name,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          repeat(4) { idx ->
            Box(
              modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (idx < homeCount) RoyalGold else Color.White.copy(alpha = 0.22f))
            )
          }
          if (seat.aiTakeover) {
            Text(
              text = "AI",
              style = MaterialTheme.typography.labelSmall,
              color = RoyalGold,
            )
          }
        }
      }

      if (seat.hasFinished) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.EmojiEvents,
            contentDescription = "Rank ${seat.rank}",
            tint = RoyalGold,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "#${seat.rank}",
            style = MaterialTheme.typography.labelSmall,
            color = RoyalGold,
          )
        }
      } else if (isCurrentTurn && showTimer) {
        Text(
          text = "${secondsRemaining}s",
          style = MaterialTheme.typography.labelSmall,
          color = if (secondsRemaining <= 5) MaterialTheme.colorScheme.error else RoyalGold,
        )
      }
    }

    if (isCurrentTurn && showTimer && !seat.hasFinished) {
      Spacer(modifier = Modifier.height(6.dp))
      LinearProgressIndicator(
        progress = { (secondsRemaining / 15f).coerceIn(0f, 1f) },
        modifier = Modifier
          .fillMaxWidth()
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp)),
        color = if (secondsRemaining <= 5) MaterialTheme.colorScheme.error else RoyalGold,
        trackColor = Color.White.copy(alpha = 0.15f),
      )
    }
  }
}
