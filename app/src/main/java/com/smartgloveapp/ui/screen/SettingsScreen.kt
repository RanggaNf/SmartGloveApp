package com.smartgloveapp.ui.screen

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartgloveapp.ui.theme.AppThemeMode
import com.smartgloveapp.ui.theme.LocalAppColors
import com.smartgloveapp.ui.viewmodel.*

// ═══════════════════════════════════════════════════════════════
// SETTINGS SCREEN
// ═══════════════════════════════════════════════════════════════
@Composable
fun SettingsScreen(
    viewModel: SmartGloveViewModel,
    uiState: SmartGloveUiState,
    settingsViewModel: SettingsViewModel,
    settingsState: SettingsUiState,
    onRequestMicPermission: () -> Unit
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var showCalibrationModal by remember { mutableStateOf(false) }

    // Calibration Modal
    if (showCalibrationModal) {
        CalibrationModal(
            isVisible = showCalibrationModal,
            uiState = uiState,
            viewModel = viewModel,
            onDismiss = { showCalibrationModal = false }
        )
    }

    Box(Modifier.fillMaxSize().background(c.bg950)) {
        // Radial glow
        Box(
            Modifier.fillMaxWidth().height(200.dp).align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(c.violetGlow.copy(.06f), Color.Transparent)
                    )
                )
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            // ── Header ──────────────────────────────────────────────────
            SettingsHeader()

            Spacer(Modifier.height(8.dp))

            // ── SECTION: Tampilan ────────────────────────────────────────
            SettingsSection(title = "Tampilan", icon = Icons.Filled.Palette) {
                ThemeModeSelector(
                    current  = settingsState.themeMode,
                    onChange = { settingsViewModel.setThemeMode(it) }
                )
            }

            // ── SECTION: Mikrofon & Audio ────────────────────────────────
            SettingsSection(title = "Mikrofon & Audio", icon = Icons.Filled.Mic) {
                SettingsToggle(
                    icon        = Icons.Filled.Mic,
                    iconTint    = c.cyanAccent,
                    title       = "Izin Mikrofon",
                    subtitle    = "Diperlukan untuk mode DENGAR",
                    checked     = settingsState.micEnabled,
                    onChecked   = { enabled ->
                        settingsViewModel.setMicEnabled(enabled)
                        if (enabled) onRequestMicPermission()
                    }
                )
                SettingsDivider()
                SettingsToggle(
                    icon      = Icons.Filled.VolumeUp,
                    iconTint  = c.violetLight,
                    title     = "Output Audio (TTS)",
                    subtitle  = "Ucapkan gesture yang terdeteksi",
                    checked   = uiState.isTtsEnabled,
                    onChecked = { enabled ->
                        settingsViewModel.setAudioEnabled(enabled)
                        viewModel.setTtsEnabled(enabled)
                    }
                )
                SettingsDivider()
                SettingsToggle(
                    icon      = Icons.Filled.RecordVoiceOver,
                    iconTint  = c.emeraldGreen,
                    title     = "Auto Listening",
                    subtitle  = "Mulai dengar otomatis saat sesi aktif",
                    checked   = settingsState.autoListen,
                    onChecked = { settingsViewModel.setAutoListen(it) }
                )
                SettingsDivider()
                // Buka pengaturan izin sistem Android
                SettingsActionRow(
                    icon     = Icons.Filled.OpenInNew,
                    iconTint = c.amberColor,
                    title    = "Pengaturan Izin Sistem",
                    subtitle = "Kelola izin mic di pengaturan Android",
                    onClick  = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    }
                )
            }

            // ── SECTION: Model Suara ─────────────────────────────────────
            SettingsSection(title = "Model Suara (TTS)", icon = Icons.Filled.GraphicEq) {
                VoiceModelSelector(
                    current  = settingsState.voiceModel,
                    onChange = { settingsViewModel.setVoiceModel(it) }
                )
                SettingsDivider()
                OptionsRow(
                    title   = "Kecepatan Bicara",
                    icon    = Icons.Filled.Speed,
                    options = TTS_SPEED_OPTIONS,
                    current = settingsState.ttsSpeed,
                    onChange = { settingsViewModel.setTtsSpeed(it) }
                )
                SettingsDivider()
                OptionsRow(
                    title    = "Nada Suara",
                    icon     = Icons.Filled.Tune,
                    options  = TTS_PITCH_OPTIONS,
                    current  = settingsState.ttsPitch,
                    onChange = { settingsViewModel.setTtsPitch(it) }
                )
            }

            // ── SECTION: Gesture Recognition ─────────────────────────────
            SettingsSection(title = "Gesture Recognition", icon = Icons.Filled.Tune) {
                GestureSensitivitySlider(
                    current  = settingsState.gestureSensitivity,
                    onChange = { settingsViewModel.setGestureSensitivity(it) }
                )
                SettingsDivider()
                GestureStreakSensitivitySlider(
                    current  = settingsState.gestureStreakSensitivity,
                    onChange = { settingsViewModel.setGestureStreakSensitivity(it) }
                )
                SettingsDivider()
                GestureVoteSensitivitySlider(
                    current  = settingsState.gestureVoteSensitivity,
                    onChange = { settingsViewModel.setGestureVoteSensitivity(it) }
                )
                SettingsDivider()
                ResetGestureSettingsButton(
                    onReset = { settingsViewModel.resetGestureSettings() }
                )
            }

            // ── SECTION: Koneksi ─────────────────────────────────────────
            SettingsSection(title = "Koneksi TCP", icon = Icons.Filled.Wifi) {
                SettingsInfoRow(
                    icon     = Icons.Filled.Wifi,
                    iconTint = if (uiState.wifiServerRunning) c.emeraldGreen else c.textMuted,
                    title    = "TCP Server",
                    value    = if (uiState.wifiServerRunning) "Port 8080 · Aktif" else "Tidak Aktif"
                )
                SettingsDivider()
                SettingsInfoRow(
                    icon     = Icons.Filled.Router,
                    iconTint = if (uiState.esp32Connected) c.cyanAccent else c.textMuted,
                    title    = "ESP32",
                    value    = if (uiState.esp32Connected)
                                   "Terhubung · ${uiState.esp32IpAddress}"
                               else
                                   "Tidak Terhubung"
                )

            }

            // ── SECTION: Kalibrasi Sensor ────────────────────────────────
            SettingsSection(title = "Kalibrasi SmartGlove", icon = Icons.Filled.Tune) {
                // Info Status Kalibrasi
                val isCalibrating = uiState.isCalibrating
                val pStep = uiState.calibrationStep

                SettingsInfoRow(
                    icon     = Icons.Filled.SettingsEthernet,
                    iconTint = if (isCalibrating) c.amberColor else c.textMuted,
                    title    = "Status Kalibrasi",
                    value    = if (isCalibrating) "Step: $pStep (${uiState.calibrationProgress}/30)" else "Idle"
                )
                SettingsDivider()
                
                // Tombol Mulai Kalibrasi Interaktif
                SettingsActionRow(
                    icon     = Icons.Filled.PlayArrow,
                    iconTint = c.violetLight,
                    title    = "Mulai Kalibrasi Interaktif",
                    subtitle = "Ikuti panduan langkah demi langkah",
                    onClick  = { showCalibrationModal = true }
                )
                SettingsDivider()
                
                // Reset Calibration
                SettingsActionRow(
                    icon     = Icons.Filled.Restore,
                    iconTint = c.roseRed,
                    title    = "Reset Kalibrasi",
                    subtitle = "Kembalikan ke nilai default",
                    onClick  = { viewModel.resetCalibration() }
                )
            }

            // ── SECTION: Data & Reset ────────────────────────────────────
            SettingsSection(title = "Data & Reset", icon = Icons.Filled.Storage) {
                SettingsActionRow(
                    icon     = Icons.Filled.DeleteSweep,
                    iconTint = c.roseRed,
                    title    = "Hapus Riwayat Percakapan",
                    subtitle = "Menghapus semua percakapan yang tersimpan",
                    onClick  = { viewModel.clearTranscriptionHistory() }
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// HEADER
// ═══════════════════════════════════════════════════════════════
@Composable
private fun SettingsHeader() {
    val c = LocalAppColors.current
    Box(
        Modifier.fillMaxWidth()
            .background(c.bg900.copy(.95f))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(c.violetGlow, c.violetPrimary))),
                Alignment.Center
            ) {
                Icon(Icons.Filled.Settings, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Column {
                Text("Pengaturan", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                Text("Kelola preferensi aplikasi", fontSize = 12.sp, color = c.textSecondary)
            }
        }
        // Garis bawah
        Box(
            Modifier.fillMaxWidth().height(1.dp).align(Alignment.BottomCenter)
                .background(Brush.horizontalGradient(
                    listOf(Color.Transparent, c.violetPrimary.copy(.3f), Color.Transparent)
                ))
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// SECTION CONTAINER
// ═══════════════════════════════════════════════════════════════
@Composable
private fun SettingsSection(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalAppColors.current
    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        // Section label
        Row(
            Modifier.padding(bottom = 8.dp, start = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = c.violetLight, modifier = Modifier.size(14.dp))
            Text(
                title.uppercase(),
                fontSize = 10.sp, fontWeight = FontWeight.Black,
                color = c.violetLight, letterSpacing = 1.5.sp
            )
        }

        // Card
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.bg800)
                .border(1.dp, c.glassBorder, RoundedCornerShape(14.dp))
        ) {
            content()
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// THEME MODE SELECTOR
// ═══════════════════════════════════════════════════════════════
@Composable
private fun ThemeModeSelector(current: AppThemeMode, onChange: (AppThemeMode) -> Unit) {
    val c = LocalAppColors.current
    val options = listOf(
        Triple(AppThemeMode.DARK,   Icons.Filled.DarkMode,   "Gelap"),
        Triple(AppThemeMode.LIGHT,  Icons.Filled.LightMode,  "Terang"),
        Triple(AppThemeMode.SYSTEM, Icons.Filled.BrightnessAuto, "Sistem")
    )

    Row(
        Modifier
            .fillMaxWidth()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (mode, icon, label) ->
            val isSelected = current == mode
            val bg by animateColorAsState(
                if (isSelected) c.violetPrimary.copy(.2f) else Color.Transparent,
                tween(250), "theme_bg_$mode"
            )
            val border by animateColorAsState(
                if (isSelected) c.violetLight.copy(.6f) else c.glassBorder,
                tween(250), "theme_border_$mode"
            )
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(10.dp))
                    .clickable { onChange(mode) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(icon, null,
                    tint = if (isSelected) c.violetLight else c.textMuted,
                    modifier = Modifier.size(20.dp))
                Text(label,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) c.violetLight else c.textMuted)
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// VOICE MODEL SELECTOR
// ═══════════════════════════════════════════════════════════════
@Composable
private fun VoiceModelSelector(current: String, onChange: (String) -> Unit) {
    val c = LocalAppColors.current
    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pilih Model", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
        VOICE_MODEL_OPTIONS.forEach { option ->
            val isSelected = current == option.id
            val bg by animateColorAsState(
                if (isSelected) c.violetPrimary.copy(.15f) else Color.Transparent,
                tween(200), "vm_bg_${option.id}"
            )
            val border by animateColorAsState(
                if (isSelected) c.violetLight.copy(.5f) else c.glassBorder,
                tween(200), "vm_border_${option.id}"
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(10.dp))
                    .clickable { onChange(option.id) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(8.dp).clip(CircleShape)
                            .background(if (isSelected) c.violetLight else c.textMuted)
                    )
                    Column {
                        Text(option.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) c.textPrimary else c.textSecondary)
                        Text(option.description, fontSize = 11.sp, color = c.textMuted)
                    }
                }
                if (isSelected) {
                    Icon(Icons.Filled.CheckCircle, null, tint = c.violetLight, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// OPTIONS ROW (kecepatan/nada suara)
// ═══════════════════════════════════════════════════════════════
@Composable
private fun OptionsRow(
    title: String,
    icon: ImageVector,
    options: List<Pair<String, String>>,
    current: String,
    onChange: (String) -> Unit
) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = c.violetLight.copy(.7f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.textPrimary,
            modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { (key, label) ->
                val isSelected = current == key
                Box(
                    Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            if (isSelected) c.violetPrimary.copy(.25f) else c.bg700
                        )
                        .border(
                            1.dp,
                            if (isSelected) c.violetLight.copy(.5f) else c.glassBorder,
                            RoundedCornerShape(7.dp)
                        )
                        .clickable { onChange(key) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        label, fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) c.violetLight else c.textMuted
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// TOGGLE ROW
// ═══════════════════════════════════════════════════════════════
@Composable
private fun SettingsToggle(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                .background(iconTint.copy(.12f)),
            Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
            Text(subtitle, fontSize = 11.sp, color = c.textMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            modifier = Modifier.height(26.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor   = Color.White,
                checkedTrackColor   = c.violetPrimary,
                uncheckedThumbColor = c.textMuted,
                uncheckedTrackColor = c.bg700
            )
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// ACTION ROW (tap to perform action)
// ═══════════════════════════════════════════════════════════════
@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val c = LocalAppColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                .background(iconTint.copy(.12f)),
            Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
            Text(subtitle, fontSize = 11.sp, color = c.textMuted)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
    }
}

// ═══════════════════════════════════════════════════════════════
// INFO ROW (hanya tampilkan info, tidak bisa diklik)
// ═══════════════════════════════════════════════════════════════
@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String
) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                .background(iconTint.copy(.12f)),
            Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = c.textPrimary, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.Medium)
    }
}

// ═══════════════════════════════════════════════════════════════
// DIVIDER
// ═══════════════════════════════════════════════════════════════
@Composable
private fun SettingsDivider() {
    val c = LocalAppColors.current
    Box(
        Modifier.fillMaxWidth().padding(start = 60.dp).height(1.dp)
            .background(c.glassBorder)
    )
}

// ═══════════════════════════════════════════════════════════════
// GESTURE SENSITIVITY SLIDER
// ═══════════════════════════════════════════════════════════════
@Composable
private fun GestureSensitivitySlider(
    current: Int,
    onChange: (Int) -> Unit
) {
    val c = LocalAppColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // Header dengan title dan nilai
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Sensitivitas Gesture",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.textPrimary
            )
            Text(
                "${if (current < 33) "Ketat" else if (current < 67) "Normal" else "Santai"} (${current}%)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = c.violetLight
            )
        }

        Spacer(Modifier.height(8.dp))

        // Slider
        Slider(
            value = current.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = c.violetPrimary,
                activeTrackColor = c.violetPrimary,
                inactiveTrackColor = c.glassBorder
            )
        )

        Spacer(Modifier.height(10.dp))

        // Info text dengan deskripsi
        Row(
            Modifier
                .fillMaxWidth()
                .background(c.bg800.copy(.5f), RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Filled.Info,
                null,
                modifier = Modifier.size(16.dp),
                tint = c.cyanAccent
            )
            Text(
                when {
                    current < 33 -> "Ketat: Gesture harus jelas & percaya diri. Cocok untuk lingkungan bising."
                    current < 67 -> "Normal: Keseimbangan antara akurasi & responsivitas. Rekomendasi."
                    else -> "Santai: Gesture mudah terdeteksi. Cocok untuk gerakan halus & cepat."
                },
                fontSize = 11.sp,
                color = c.textSecondary,
                lineHeight = 15.sp
            )
        }

        Spacer(Modifier.height(8.dp))

        // Legend dengan level-level
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(4.dp).background(c.textMuted, CircleShape))
                Text("0%: Confidence ≥ 45% (sangat ketat)", fontSize = 10.sp, color = c.textSecondary)
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(4.dp).background(c.violetPrimary, CircleShape))
                Text("50%: Confidence ≥ 35% (normal)", fontSize = 10.sp, color = c.textSecondary)
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(4.dp).background(c.emeraldGreen, CircleShape))
                Text("100%: Confidence ≥ 22% (sangat santai)", fontSize = 10.sp, color = c.textSecondary)
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// GESTURE STREAK SENSITIVITY SLIDER
// ═══════════════════════════════════════════════════════════════
@Composable
private fun GestureStreakSensitivitySlider(
    current: Int,
    onChange: (Int) -> Unit
) {
    val c = LocalAppColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Streak Sensitivity",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.textPrimary
            )
            Text(
                "${if (current < 33) "Ketat" else if (current < 67) "Normal" else "Santai"} (${current}%)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = c.cyanAccent
            )
        }

        Spacer(Modifier.height(8.dp))

        Slider(
            value = current.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = c.cyanAccent,
                activeTrackColor = c.cyanAccent,
                inactiveTrackColor = c.glassBorder
            )
        )

        Spacer(Modifier.height(10.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .background(c.bg800.copy(.5f), RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Filled.Info,
                null,
                modifier = Modifier.size(16.dp),
                tint = c.cyanAccent
            )
            Text(
                when {
                    current < 33 -> "Ketat: Gesture perlu berulang banyak kali (10x). Stabil tapi lambat."
                    current < 67 -> "Normal: Gesture berulang 6x. Balance antara responsif & akurat."
                    else -> "Santai: Gesture hanya 1x sudah terdeteksi. Cepat tapi berisiko false positive."
                },
                fontSize = 11.sp,
                color = c.textSecondary,
                lineHeight = 15.sp
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// GESTURE VOTE SENSITIVITY SLIDER
// ═══════════════════════════════════════════════════════════════
@Composable
private fun GestureVoteSensitivitySlider(
    current: Int,
    onChange: (Int) -> Unit
) {
    val c = LocalAppColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Vote Sensitivity",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.textPrimary
            )
            Text(
                "${if (current < 33) "Ketat" else if (current < 67) "Normal" else "Santai"} (${current}%)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = c.emeraldGreen
            )
        }

        Spacer(Modifier.height(8.dp))

        Slider(
            value = current.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = c.emeraldGreen,
                activeTrackColor = c.emeraldGreen,
                inactiveTrackColor = c.glassBorder
            )
        )

        Spacer(Modifier.height(10.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .background(c.bg800.copy(.5f), RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Filled.Info,
                null,
                modifier = Modifier.size(16.dp),
                tint = c.emeraldGreen
            )
            Text(
                when {
                    current < 33 -> "Ketat: Gesture perlu 8+ votes. Hanya gesture jelas yang lolos."
                    current < 67 -> "Normal: Gesture perlu 5 votes. Rekomendasi untuk penggunaan standar."
                    else -> "Santai: Gesture hanya 1 vote sudah bisa terdeteksi. Sangat responsif."
                },
                fontSize = 11.sp,
                color = c.textSecondary,
                lineHeight = 15.sp
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// RESET GESTURE SETTINGS BUTTON
// ═══════════════════════════════════════════════════════════════
@Composable
private fun ResetGestureSettingsButton(
    onReset: () -> Unit
) {
    val c = LocalAppColors.current
    var showConfirmDialog by remember { mutableStateOf(false) }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            icon = { Icon(Icons.Filled.Warning, null, tint = c.amberColor) },
            title = { Text("Reset Semua Gesture Settings?", color = c.textPrimary) },
            text = {
                Text(
                    "Ketiga slider akan dikembalikan ke nilai default:\n" +
                            "• Confidence Sensitivity: 50%\n" +
                            "• Streak Sensitivity: 50%\n" +
                            "• Vote Sensitivity: 50%",
                    color = c.textSecondary,
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReset()
                        showConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.roseRed
                    )
                ) {
                    Text("Reset", color = Color.White)
                }
            },
            dismissButton = {
                Button(
                    onClick = { showConfirmDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.bg700
                    )
                ) {
                    Text("Batal", color = c.textPrimary)
                }
            },
            containerColor = c.bg800,
            tonalElevation = 4.dp
        )
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clickable { showConfirmDialog = true }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                .background(c.roseRed.copy(.12f)),
            Alignment.Center
        ) {
            Icon(Icons.Filled.Restore, null, tint = c.roseRed, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Reset ke Default", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = c.textPrimary)
            Text("Kembalikan semua slider gesture ke nilai awal", fontSize = 11.sp,
                color = c.textSecondary)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(20.dp))
    }
}

// ═══════════════════════════════════════════════════════════════
// ═══════════════════════════════════════════════════════════════
@Composable
private fun TtsTestRow(
    ttsReady: Boolean,
    ttsStatusLabel: String,
    onTest: () -> Unit
) {
    val c = LocalAppColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                .background(c.violetPrimary.copy(.12f)),
            Alignment.Center
        ) {
            Icon(
                Icons.Filled.RecordVoiceOver, null,
                tint = c.violetLight, modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Uji Suara", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
            Text("Status: $ttsStatusLabel", fontSize = 11.sp, color = c.textMuted)
        }
        Button(
            onClick  = onTest,
            enabled  = ttsReady,
            modifier = Modifier.height(34.dp),
            shape    = RoundedCornerShape(9.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            colors   = ButtonDefaults.buttonColors(
                containerColor     = c.violetPrimary.copy(.8f),
                contentColor       = Color.White,
                disabledContainerColor = c.bg700,
                disabledContentColor   = c.textMuted
            )
        ) {
            Icon(Icons.Filled.VolumeUp, null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text("Test", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
