package com.smartgloveapp.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smartgloveapp.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════
// SETTINGS KEYS
// ═══════════════════════════════════════════════════════════════
object SettingsKeys {
    val THEME_MODE      = stringPreferencesKey("theme_mode")       // "DARK" | "LIGHT" | "SYSTEM"
    val VOICE_MODEL     = stringPreferencesKey("voice_model")       // "standard" | "neural" | "indonesian"
    val MIC_ENABLED     = booleanPreferencesKey("mic_enabled")      // izin mic aktif
    val AUDIO_ENABLED   = booleanPreferencesKey("audio_enabled")    // izin audio output
    val AUTO_LISTEN     = booleanPreferencesKey("auto_listen")      // auto listening mode
    val NOISE_THRESHOLD = intPreferencesKey("noise_threshold")      // 0-100 dB threshold
    val TTS_SPEED       = stringPreferencesKey("tts_speed")         // "slow" | "normal" | "fast"
    val TTS_PITCH       = stringPreferencesKey("tts_pitch")         // "low" | "normal" | "high"
    // Gesture Recognition Settings
    val GESTURE_CONFIDENCE_SENSITIVITY = intPreferencesKey("gesture_confidence_sensitivity")  // 0-100, default 50
    val GESTURE_STREAK_SENSITIVITY = intPreferencesKey("gesture_streak_sensitivity")        // 0-100, default 50
    val GESTURE_VOTE_SENSITIVITY = intPreferencesKey("gesture_vote_sensitivity")            // 0-100, default 50
}

// ═══════════════════════════════════════════════════════════════
// SETTINGS UI STATE
// ═══════════════════════════════════════════════════════════════
data class SettingsUiState(
    val themeMode: AppThemeMode      = AppThemeMode.DARK,
    val voiceModel: String           = "standard",
    val micEnabled: Boolean          = true,
    val audioEnabled: Boolean        = true,
    val autoListen: Boolean          = true,
    val noiseThreshold: Int          = 65,
    val ttsSpeed: String             = "normal",
    val ttsPitch: String             = "normal",
    // Gesture Recognition Settings
    val gestureSensitivity: Int      = 50,  // 0-100: confidence, 50=default
    val gestureStreakSensitivity: Int = 50, // 0-100: streak threshold, 50=default (6 streak)
    val gestureVoteSensitivity: Int   = 50, // 0-100: vote threshold, 50=default (5 votes)
    val isLoading: Boolean           = false
)

// Voice model options
data class VoiceModelOption(
    val id: String,
    val name: String,
    val description: String
)

val VOICE_MODEL_OPTIONS = listOf(
    VoiceModelOption("standard",   "Standar",          "Model dasar, hemat baterai"),
    VoiceModelOption("neural",     "Neural TTS",       "Model neural, kualitas premium"),
    VoiceModelOption("indonesian", "Bahasa Indonesia", "Dioptimalkan untuk Bahasa Indonesia")
)

// TTS Speed options
val TTS_SPEED_OPTIONS = listOf(
    "slow"   to "Lambat",
    "normal" to "Normal",
    "fast"   to "Cepat"
)

// TTS Pitch options
val TTS_PITCH_OPTIONS = listOf(
    "low"    to "Rendah",
    "normal" to "Normal",
    "high"   to "Tinggi"
)

// ═══════════════════════════════════════════════════════════════
// SETTINGS VIEWMODEL
// ═══════════════════════════════════════════════════════════════
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context = application.applicationContext
    private val _uiState = MutableStateFlow(SettingsUiState(isLoading = true))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            context.dataStoreInstance.data
                .catch { _uiState.value = SettingsUiState(isLoading = false) }
                .map { prefs ->
                    SettingsUiState(
                        themeMode      = AppThemeMode.valueOf(
                            prefs[SettingsKeys.THEME_MODE] ?: AppThemeMode.DARK.name
                        ),
                        voiceModel     = prefs[SettingsKeys.VOICE_MODEL] ?: "standard",
                        micEnabled     = prefs[SettingsKeys.MIC_ENABLED] ?: true,
                        audioEnabled   = prefs[SettingsKeys.AUDIO_ENABLED] ?: true,
                        autoListen     = prefs[SettingsKeys.AUTO_LISTEN] ?: true,
                        noiseThreshold = prefs[SettingsKeys.NOISE_THRESHOLD] ?: 65,
                        ttsSpeed       = prefs[SettingsKeys.TTS_SPEED] ?: "normal",
                        ttsPitch       = prefs[SettingsKeys.TTS_PITCH] ?: "normal",
                        gestureSensitivity = prefs[SettingsKeys.GESTURE_CONFIDENCE_SENSITIVITY] ?: 50,
                        gestureStreakSensitivity = prefs[SettingsKeys.GESTURE_STREAK_SENSITIVITY] ?: 50,
                        gestureVoteSensitivity = prefs[SettingsKeys.GESTURE_VOTE_SENSITIVITY] ?: 50,
                        isLoading      = false
                    )
                }
                .collect { settings -> _uiState.value = settings }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.THEME_MODE] = mode.name
            }
        }
    }

    fun setVoiceModel(model: String) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.VOICE_MODEL] = model
            }
        }
    }

    fun setMicEnabled(enabled: Boolean) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.MIC_ENABLED] = enabled
            }
        }
    }

    fun setAudioEnabled(enabled: Boolean) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.AUDIO_ENABLED] = enabled
            }
        }
    }

    fun setAutoListen(enabled: Boolean) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.AUTO_LISTEN] = enabled
            }
        }
    }

    fun setNoiseThreshold(threshold: Int) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.NOISE_THRESHOLD] = threshold
            }
        }
    }

    fun setTtsSpeed(speed: String) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.TTS_SPEED] = speed
            }
        }
    }

    fun setTtsPitch(pitch: String) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.TTS_PITCH] = pitch
            }
        }
    }

    fun setGestureSensitivity(sensitivity: Int) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.GESTURE_CONFIDENCE_SENSITIVITY] = sensitivity.coerceIn(0, 100)
            }
        }
    }

    fun setGestureStreakSensitivity(sensitivity: Int) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.GESTURE_STREAK_SENSITIVITY] = sensitivity.coerceIn(0, 100)
            }
        }
    }

    fun setGestureVoteSensitivity(sensitivity: Int) {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.GESTURE_VOTE_SENSITIVITY] = sensitivity.coerceIn(0, 100)
            }
        }
    }

    fun resetGestureSettings() {
        viewModelScope.launch {
            context.dataStoreInstance.edit { prefs ->
                prefs[SettingsKeys.GESTURE_CONFIDENCE_SENSITIVITY] = 50
                prefs[SettingsKeys.GESTURE_STREAK_SENSITIVITY] = 50
                prefs[SettingsKeys.GESTURE_VOTE_SENSITIVITY] = 50
            }
        }
    }
}
