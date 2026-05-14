package com.smartgloveapp.navigation

import android.Manifest
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.smartgloveapp.ui.components.BottomNavBar
import com.smartgloveapp.ui.screen.DashboardScreen
import com.smartgloveapp.ui.screen.InfoScreen
import com.smartgloveapp.ui.screen.SettingsScreen
import com.smartgloveapp.ui.viewmodel.SmartGloveViewModel
import com.smartgloveapp.ui.viewmodel.SettingsViewModel
import com.smartgloveapp.ui.viewmodel.SpeechRecognitionViewModel

// ═══════════════════════════════════════════════════════════════
// ROUTES
// ═══════════════════════════════════════════════════════════════
object Routes {
    const val CONVERSATION = "conversation"
    const val SETTINGS     = "settings"
    const val INFO         = "info"
    const val SENSOR       = "sensor"
}

// ═══════════════════════════════════════════════════════════════
// NAV GRAPH — Main root dengan bottom nav + statusBarsPadding
// ═══════════════════════════════════════════════════════════════
@Composable
fun NavGraph(
    viewModel: SmartGloveViewModel,
    speechViewModel: SpeechRecognitionViewModel,
    settingsViewModel: SettingsViewModel,
    onRequestAudioPermission: () -> Unit
) {
    val uiState      by viewModel.uiState.collectAsState()
    val speechState  by speechViewModel.uiState.collectAsState()
    val settingsState by settingsViewModel.uiState.collectAsState()

    var currentRoute by remember { mutableStateOf(Routes.CONVERSATION) }

    // ── Sinkronisasi TTS settings dari SettingsViewModel ke SmartGloveViewModel ──────────────
    LaunchedEffect(settingsState.ttsSpeed, settingsState.ttsPitch) {
        viewModel.setTtsSettings(settingsState.ttsSpeed, settingsState.ttsPitch)
    }

    // Scaffold manual: Column(statusBarsPadding) → content (weight 1) → BottomNavBar
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()   // padding atas (status bar)
    ) {
        // ── Content area — mengambil semua sisa ruang ──────────────────
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (currentRoute) {
                Routes.CONVERSATION -> DashboardScreen(
                    viewModel             = viewModel,
                    uiState               = uiState,
                    speechViewModel       = speechViewModel,
                    speechUiState         = speechState,
                    onRequestAudioPermission = onRequestAudioPermission,
                    onOpenSettings        = { currentRoute = Routes.SETTINGS }
                )
                Routes.SETTINGS -> SettingsScreen(
                    viewModel             = viewModel,
                    uiState               = uiState,
                    settingsViewModel     = settingsViewModel,
                    settingsState         = settingsState,
                    onRequestMicPermission = onRequestAudioPermission
                )
                Routes.SENSOR -> com.smartgloveapp.ui.screen.RawSensorScreen(
                    viewModel = viewModel,
                    uiState   = uiState
                )
                Routes.INFO -> InfoScreen()
            }
        }

        // ── Bottom Nav Bar ─────────────────────────────────────────────
        // navigationBarsPadding() ada di dalam BottomNavBar sendiri
        BottomNavBar(
            currentRoute = currentRoute,
            onNavigate   = { route -> currentRoute = route }
        )
    }
}
