package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChatMessageDoc
import com.example.game.LudoColor
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalIndigoCard
import com.example.ui.theme.RoyalIndigoSurface

private val QUICK_EMOJIS = listOf("😂", "👏", "🔥", "😎", "😭", "🎲", "👑", "💀")
private val QUICK_PHRASES = listOf("Well played!", "Jaldi chalo!", "Good luck!", "Nice cut!", "Oops!", "Wait...")

/**
 * Online room ka live chat sheet (player name, color dot, quick emojis, ready messages).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatBottomSheet(
  messages: List<ChatMessageDoc>,
  currentUserId: String,
  onSendMessage: (String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var draft by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = RoyalIndigoSurface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Text(
        text = "Room Live Chat",
        style = MaterialTheme.typography.titleLarge,
        color = RoyalGold,
      )
      Spacer(modifier = Modifier.height(8.dp))

      if (messages.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(160.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Say hello or send a quick reaction!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier
            .fillMaxWidth()
            .height(230.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(messages, key = { it.id.ifBlank { "${it.senderUid}_${it.text}_${it.createdAt?.nanoseconds}" } }) { msg ->
            val isMine = msg.senderUid == currentUserId
            val badgeColor = LudoColor.fromNameSafe(msg.senderColor).primary
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isMine) MaterialTheme.colorScheme.primaryContainer else RoyalIndigoCard,
                modifier = Modifier.padding(horizontal = 4.dp),
              ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                      modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = msg.senderName,
                      style = MaterialTheme.typography.labelSmall,
                      color = badgeColor,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = msg.text,
                    style = if (msg.kind == "EMOJI") MaterialTheme.typography.headlineMedium else MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Quick emojis row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        QUICK_EMOJIS.forEach { emoji ->
          TextButton(onClick = { onSendMessage(emoji, "EMOJI") }) {
            Text(text = emoji, fontSize = 22.sp)
          }
        }
      }

      // Quick ready phrases row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        QUICK_PHRASES.forEach { phrase ->
          AssistChip(
            onClick = { onSendMessage(phrase, "QUICK") },
            label = { Text(phrase, style = MaterialTheme.typography.bodyMedium) },
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it.take(300) },
          placeholder = { Text("Type a message...") },
          singleLine = true,
          modifier = Modifier
            .weight(1f)
            .testTag("chat_message_input"),
        )
        Spacer(modifier = Modifier.width(8.dp))
        FilledIconButton(
          onClick = {
            if (draft.isNotBlank()) {
              onSendMessage(draft.trim(), "TEXT")
              draft = ""
            }
          },
          modifier = Modifier
            .size(48.dp)
            .testTag("chat_send_button"),
        ) {
          Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}
