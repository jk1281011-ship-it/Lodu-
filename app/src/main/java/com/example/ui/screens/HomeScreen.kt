package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoOrange
import com.example.ui.theme.LudoPurple
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalIndigoCard
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.RoyalIndigoSurface

@Composable
fun HomeScreen(
  playerName: String,
  onPlayVsComputer: () -> Unit,
  onPlayOnline: () -> Unit,
  onPlayWithFriends: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(listOf(RoyalIndigoDark, RoyalIndigoSurface, RoyalIndigoDark))
      )
      .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Top bar: Player chip + Settings button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(RoyalIndigoCard)
            .border(1.dp, RoyalGold.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .background(RoyalGold),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = playerName.take(1).uppercase(),
              style = MaterialTheme.typography.labelLarge,
              color = RoyalIndigoDark,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = playerName,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
          )
        }

        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(RoyalIndigoCard)
            .testTag("home_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = "Settings",
            tint = RoyalGold,
          )
        }
      }

      // Hero Banner with title overlay
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(190.dp)
          .clip(RoundedCornerShape(24.dp))
          .border(1.5.dp, RoyalGold.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_home_banner),
          contentDescription = "Ludo Royale Hero Banner",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color.Transparent, RoyalIndigoDark.copy(alpha = 0.88f))
              )
            )
            .padding(18.dp),
          contentAlignment = Alignment.BottomStart,
        ) {
          Column {
            Text(
              text = "Ludo Royale",
              style = MaterialTheme.typography.headlineLarge,
              color = RoyalGold,
            )
            Text(
              text = "2 • 4 Classic Cross & 6-Player Hexagon",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.9f),
            )
          }
        }
      }

      // 6 color dots decorative pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
      ) {
        listOf(LudoRed, LudoGreen, LudoYellow, LudoBlue, LudoPurple, LudoOrange).forEach { c ->
          Box(
            modifier = Modifier
              .padding(horizontal = 5.dp)
              .size(12.dp)
              .clip(CircleShape)
              .background(c)
          )
        }
      }

      // Play Mode Cards
      ModeCard(
        title = "Play Online",
        subtitle = "Create or join 6-digit room, live chat & 15s turn timer",
        icon = Icons.Filled.Public,
        accentColor = LudoGreen,
        testTag = "mode_online_card",
        onClick = onPlayOnline,
      )

      ModeCard(
        title = "Play vs Computer",
        subtitle = "2, 4 or 6 players • Easy, Medium & Hard AI opponents",
        icon = Icons.Filled.SmartToy,
        accentColor = RoyalGold,
        testTag = "mode_computer_card",
        onClick = onPlayVsComputer,
      )

      ModeCard(
        title = "Play with Friends",
        subtitle = "Local Pass & Play on one device (2, 4 or 6 players)",
        icon = Icons.Filled.Groups,
        accentColor = LudoBlue,
        testTag = "mode_friends_card",
        onClick = onPlayWithFriends,
      )
    }
  }
}

@Composable
private fun ModeCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = RoyalIndigoCard,
    tonalElevation = 4.dp,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.5.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
      .clip(RoundedCornerShape(20.dp))
      .clickable(onClick = onClick)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(54.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(accentColor.copy(alpha = 0.2f))
          .border(1.5.dp, accentColor, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = accentColor,
          modifier = Modifier.size(30.dp),
        )
      }
      Spacer(modifier = Modifier.width(16.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
