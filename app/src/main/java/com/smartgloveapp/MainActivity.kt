package com.smartgloveapp

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import com.smartgloveapp.navigation.NavGraph
import com.smartgloveapp.ui.theme.AppThemeMode
import com.smartgloveapp.ui.theme.SmartGloveAppTheme
import com.smartgloveapp.ui.viewmodel.SmartGloveViewModel
import com.smartgloveapp.ui.viewmodel.SettingsViewModel
import com.smartgloveapp.ui.viewmodel.SpeechRecognitionViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: SmartGloveViewModel by viewModels()
    private val speechViewModel: SpeechRecognitionViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()

    private val requestAudioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) speechViewModel.onPermissionGranted()
        else           speechViewModel.onPermissionDenied()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Aktifkan SplashScreen API — WAJIB dipanggil SEBELUM setContent
        installSplashScreen()
        enableEdgeToEdge()

        setContent {
            // Baca preferensi tema dari DataStore (persistent)
            val settingsState by settingsViewModel.uiState.collectAsState()
            val systemDark = isSystemInDarkTheme()

            val isDark = when (settingsState.themeMode) {
                AppThemeMode.DARK   -> true
                AppThemeMode.LIGHT  -> false
                AppThemeMode.SYSTEM -> systemDark
            }

            // ── Atur warna icon status bar & nav bar sesuai tema ─────────
            // isDark = true  → icon status bar PUTIH (light icons on dark bg)
            // isDark = false → icon status bar HITAM (dark icons on light bg)
            SideEffect {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                // isAppearanceLightStatusBars = true  → ikon gelap (untuk background terang)
                // isAppearanceLightStatusBars = false → ikon terang (untuk background gelap)
                insetsController.isAppearanceLightStatusBars    = !isDark
                insetsController.isAppearanceLightNavigationBars = !isDark
            }

            SmartGloveAppTheme(isDark = isDark) {
                NavGraph(
                    viewModel                = viewModel,
                    speechViewModel          = speechViewModel,
                    settingsViewModel        = settingsViewModel,
                    onRequestAudioPermission = {
                        requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Pausa sistem gesture - stop TTS yang sedang jalan
        viewModel.stopSystem()
    }

    override fun onResume() {
        super.onResume()
        // Bisa auto-start sistem gesture jika user setting minta
        // Untuk sekarang, user click tombol MULAI
    }
}