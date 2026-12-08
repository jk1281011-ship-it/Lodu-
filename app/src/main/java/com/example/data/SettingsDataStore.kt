package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "ludo_royale_settings")

data class AppSettings(
  val soundEnabled: Boolean = true,
  val hapticsEnabled: Boolean = true,
  val preferredName: String = "",
)

class SettingsRepository(private val context: Context) {

  private object Keys {
    val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val PREFERRED_NAME = stringPreferencesKey("preferred_name")
  }

  val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
    AppSettings(
      soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
      hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
      preferredName = prefs[Keys.PREFERRED_NAME] ?: "",
    )
  }

  suspend fun setSoundEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
  }

  suspend fun setPreferredName(name: String) {
    context.settingsDataStore.edit { it[Keys.PREFERRED_NAME] = name.take(30) }
  }
}
