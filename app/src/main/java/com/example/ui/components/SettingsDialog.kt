package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalIndigoSurface

@Composable
fun SettingsDialog(
  settings: AppSettings,
  userDisplayName: String,
  onToggleSound: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onSaveName: (String) -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
) {
  var nameDraft by remember(settings.preferredName, userDisplayName) {
    mutableStateOf(settings.preferredName.ifBlank { userDisplayName })
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = RoyalIndigoSurface,
    title = {
      Text("Settings", style = MaterialTheme.typography.headlineMedium, color = RoyalGold)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Sound Effects", style = MaterialTheme.typography.titleMedium)
            Text("Dice roll, hop & capture audio", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = settings.soundEnabled,
            onCheckedChange = onToggleSound,
            modifier = Modifier.testTag("settings_sound_switch"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Vibration / Haptics", style = MaterialTheme.typography.titleMedium)
            Text("Tactile feedback on dice & captures", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = settings.hapticsEnabled,
            onCheckedChange = onToggleHaptics,
            modifier = Modifier.testTag("settings_haptics_switch"),
          )
        }

        OutlinedTextField(
          value = nameDraft,
          onValueChange = { nameDraft = it.take(24) },
          label = { Text("Nickname") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(4.dp))
        OutlinedButton(
          onClick = {
            onDismiss()
            onSignOut()
          },
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("sign_out_button"),
        ) {
          Text("Sign Out")
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onSaveName(nameDraft.trim())
          onDismiss()
        },
        modifier = Modifier.testTag("settings_done_button"),
      ) {
        Text("Save")
      }
    },
  )
}
