package com.smartgloveapp.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smartgloveapp.ui.theme.LocalAppColors
import com.smartgloveapp.ui.viewmodel.SmartGloveUiState
import com.smartgloveapp.ui.viewmodel.SmartGloveViewModel
import kotlinx.coroutines.delay

// ═══════════════════════════════════════════════════════════════
// CALIBRATION SCREEN - Interactive Modal
// ═══════════════════════════════════════════════════════════════
@Composable
fun CalibrationModal(
    isVisible: Boolean,
    uiState: SmartGloveUiState,
    viewModel: SmartGloveViewModel,
    onDismiss: () -> Unit
) {
    if (!isVisible) return

    val c = LocalAppColors.current
    var currentStep by remember { mutableStateOf(CalibStep.INTRO) }
    var countdown by remember { mutableIntStateOf(0) }

    // Source of truth dari ViewModel
    val progress = uiState.calibrationProgress
    val isCalibratingInVm = uiState.isCalibrating

    // Auto-advance step saat recording selesai (isCalibrating jadi false)
    LaunchedEffect(isCalibratingInVm) {
        if (!isCalibratingInVm) {
            if (currentStep == CalibStep.RECORDING_MIN) {
                delay(500) // Delay agar user sempat lihat 30/30
                currentStep = CalibStep.PREPARE_MAX
            } else if (currentStep == CalibStep.RECORDING_MAX) {
                delay(500)
                currentStep = CalibStep.RESULTS
            }
        }
    }

    Dialog(
        onDismissRequest = {
            viewModel.cancelCalibration()
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(0.7f))
                .clickable {
                    viewModel.cancelCalibration()
                    onDismiss()
                }
        ) {
            Column(
                Modifier
                    .fillMaxWidth(0.92f)
                    .background(c.bg900, RoundedCornerShape(24.dp))
                    .border(1.dp, c.violetPrimary.copy(0.3f), RoundedCornerShape(24.dp))
                    .padding(24.dp)
                    .clickable(enabled = false) { } // Prevent click propagation
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Connection Warning
                if (!uiState.esp32Connected && (currentStep == CalibStep.RECORDING_MIN || currentStep == CalibStep.RECORDING_MAX)) {
                    Surface(
                        color = c.roseRed.copy(0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.WifiOff, null, tint = c.roseRed, modifier = Modifier.size(14.dp))
                            Text("ESP32 Terputus! Data tidak masuk.", color = c.roseRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                when (currentStep) {
                    CalibStep.INTRO -> CalibIntroStep(
                        onStart = { currentStep = CalibStep.PREPARE_MIN }
                    )
                    CalibStep.PREPARE_MIN -> CalibPrepareMinStep(
                        onReady = {
                            currentStep = CalibStep.COUNTDOWN_MIN
                            countdown = 3
                        },
                        onCancel = { onDismiss() }
                    )
                    CalibStep.COUNTDOWN_MIN -> CalibCountdownStep(
                        countdown = countdown,
                        instruction = "Siap? Buka tangan lebar...",
                        onCountdownComplete = {
                            currentStep = CalibStep.RECORDING_MIN
                            viewModel.startFlexCalibrationMin()
                        }
                    )
                    CalibStep.RECORDING_MIN -> CalibRecordingStep(
                        title = "Langkah 1: Tangan Terbuka",
                        instruction = "Tahan posisi tangan terbuka lebar...",
                        progress = progress,
                        accentColor = c.cyanAccent,
                        onCancel = {
                            viewModel.cancelCalibration()
                            currentStep = CalibStep.INTRO
                        }
                    )
                    CalibStep.PREPARE_MAX -> CalibPrepareMaxStep(
                        onReady = {
                            currentStep = CalibStep.COUNTDOWN_MAX
                            countdown = 3
                        },
                        onCancel = {
                            viewModel.cancelCalibration()
                            currentStep = CalibStep.INTRO
                        }
                    )
                    CalibStep.COUNTDOWN_MAX -> CalibCountdownStep(
                        countdown = countdown,
                        instruction = "Siap? Buat kepalan tangan...",
                        onCountdownComplete = {
                            currentStep = CalibStep.RECORDING_MAX
                            viewModel.startFlexCalibrationMax()
                        }
                    )
                    CalibStep.RECORDING_MAX -> CalibRecordingStep(
                        title = "Langkah 2: Kepalan Tangan",
                        instruction = "Tahan posisi kepalan tangan kuat...",
                        progress = progress,
                        accentColor = c.violetLight,
                        onCancel = {
                            viewModel.cancelCalibration()
                            currentStep = CalibStep.INTRO
                        }
                    )
                    CalibStep.RESULTS -> CalibResultsStep(
                        minValues = uiState.calibFlexMin,
                        maxValues = uiState.calibFlexMax,
                        minValuesL = uiState.calibFlexMinL,
                        maxValuesL = uiState.calibFlexMaxL,
                        onSave = { onDismiss() },
                        onRetry = {
                            viewModel.cancelCalibration()
                            currentStep = CalibStep.PREPARE_MIN
                        }
                    )
                }

                // Countdown logic
                LaunchedEffect(currentStep, countdown) {
                    if ((currentStep == CalibStep.COUNTDOWN_MIN || currentStep == CalibStep.COUNTDOWN_MAX) && countdown > 0) {
                        delay(1000)
                        countdown--
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// STEP: INTRO
// ═══════════════════════════════════════════════════════════════
@Composable
private fun CalibIntroStep(onStart: () -> Unit) {
    val c = LocalAppColors.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier.size(70.dp).clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(c.violetPrimary, c.violetGlow))),
            Alignment.Center
        ) {
            Icon(Icons.Filled.Tune, null, tint = Color.White, modifier = Modifier.size(36.dp))
        }

        Text("Kalibrasi Sensor", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
        Text(
            "Sesuaikan sensor agar pengenalan gerak lebih akurat.",
            fontSize = 13.sp, color = c.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        Column(
            Modifier.fillMaxWidth().background(c.bg800, RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InfoPoint("Langkah 1: Tangan terbuka lebar")
            InfoPoint("Langkah 2: Tangan mengepal kuat")
            InfoPoint("Pastikan ESP32 terhubung (Wi-Fi)")
        }

        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c.violetPrimary)
        ) {
            Text("Mulai Sekarang", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun InfoPoint(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(LocalAppColors.current.violetLight))
        Text(text, fontSize = 12.sp, color = LocalAppColors.current.textSecondary)
    }
}

// ═══════════════════════════════════════════════════════════════
// STEP: PREPARE
// ═══════════════════════════════════════════════════════════════
@Composable
private fun CalibPrepareMinStep(onReady: () -> Unit, onCancel: () -> Unit) {
    val c = LocalAppColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        StepIndicator(current = 1, total = 2)
        Text("Langkah 1: Tangan Terbuka", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
        Box(Modifier.size(100.dp).clip(RoundedCornerShape(20.dp)).background(c.cyanAccent.copy(0.1f)), Alignment.Center) {
            Icon(Icons.Filled.PanTool, null, tint = c.cyanAccent, modifier = Modifier.size(50.dp))
        }
        Text("Buka semua jari Anda selebar mungkin.", fontSize = 13.sp, color = c.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Button(onClick = onReady, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = c.cyanAccent)) {
            Text("Saya Siap!", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onCancel) { Text("Batal", color = c.textMuted) }
    }
}

@Composable
private fun CalibPrepareMaxStep(onReady: () -> Unit, onCancel: () -> Unit) {
    val c = LocalAppColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        StepIndicator(current = 2, total = 2)
        Text("Langkah 2: Kepalan Tangan", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
        Box(Modifier.size(100.dp).clip(RoundedCornerShape(20.dp)).background(c.violetLight.copy(0.1f)), Alignment.Center) {
            Icon(Icons.Filled.FrontHand, null, tint = c.violetLight, modifier = Modifier.size(50.dp))
        }
        Text("Kepalkan tangan Anda sekuat mungkin.", fontSize = 13.sp, color = c.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Button(onClick = onReady, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = c.violetLight)) {
            Text("Saya Siap!", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onCancel) { Text("Batal", color = c.textMuted) }
    }
}

// ═══════════════════════════════════════════════════════════════
// STEP: COUNTDOWN
// ═══════════════════════════════════════════════════════════════
@Composable
private fun CalibCountdownStep(countdown: Int, instruction: String, onCountdownComplete: () -> Unit) {
    val c = LocalAppColors.current
    LaunchedEffect(countdown) { if (countdown == 0) onCountdownComplete() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(instruction, fontSize = 14.sp, color = c.textSecondary)
        Box(Modifier.size(120.dp).clip(CircleShape).background(c.violetPrimary.copy(0.1f)), Alignment.Center) {
            Text(countdown.toString(), fontSize = 56.sp, fontWeight = FontWeight.Bold, color = c.violetLight)
        }
        LinearProgressIndicator(progress = { 1f - (countdown / 3f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = c.violetLight, trackColor = c.bg800)
    }
}

// ═══════════════════════════════════════════════════════════════
// STEP: RECORDING
// ═══════════════════════════════════════════════════════════════
@Composable
private fun CalibRecordingStep(
    title: String,
    instruction: String,
    progress: Int,
    accentColor: Color,
    onCancel: () -> Unit
) {
    val c = LocalAppColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
        
        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        val scale by infiniteTransition.animateFloat(
            initialValue = 1f, targetValue = 1.2f,
            animationSpec = infiniteRepeatable(tween(600, easing = FastOutSlowInDescending), RepeatMode.Reverse), label = "s"
        )
        
        Box(Modifier.size(90.dp), Alignment.Center) {
            Box(Modifier.size(70.dp).scale(scale).clip(CircleShape).background(c.roseRed.copy(0.15f)))
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.roseRed))
        }

        Text(instruction, fontSize = 14.sp, color = c.textSecondary)

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("Menerima frame...", fontSize = 12.sp, color = c.textMuted)
                Text("$progress/30", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
            }
            LinearProgressIndicator(
                progress = { (progress / 30f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                color = accentColor,
                trackColor = c.bg800
            )
        }
        
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, c.glassBorder)
        ) {
            Text("Batal & Reset", color = c.textSecondary)
        }
    }
}

private val FastOutSlowInDescending = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

// ═══════════════════════════════════════════════════════════════
// STEP: RESULTS
// ═══════════════════════════════════════════════════════════════
@Composable
private fun CalibResultsStep(
    minValues: FloatArray, maxValues: FloatArray,
    minValuesL: FloatArray, maxValuesL: FloatArray,
    onSave: () -> Unit, onRetry: () -> Unit
) {
    val c = LocalAppColors.current
    val fingers = listOf("Jempol", "Telunjuk", "Tengah", "Manis", "Kelingk.")

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(Icons.Filled.CheckCircle, null, tint = c.emeraldGreen, modifier = Modifier.size(60.dp))
        Text("Kalibrasi Berhasil!", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
        
        Column(Modifier.fillMaxWidth().background(c.bg800, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            fingers.forEachIndexed { i, name ->
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(name, fontSize = 11.sp, color = c.textSecondary, modifier = Modifier.weight(1f))
                    Column(Modifier.weight(1.8f), horizontalAlignment = Alignment.End) {
                        Text("R: Min ${minValues[i].toInt()} Max ${maxValues[i].toInt()}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.cyanAccent)
                        Text("L: Min ${minValuesL[i].toInt()} Max ${maxValuesL[i].toInt()}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.violetLight)
                    }
                }
            }
        }

        Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = c.emeraldGreen)) {
            Text("Simpan & Selesai", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onRetry) { Text("Ulangi Kalibrasi", color = c.textMuted) }
    }
}

@Composable
private fun StepIndicator(current: Int, total: Int) {
    val c = LocalAppColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { i ->
            Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (i < current) c.violetLight else c.bg700))
        }
    }
}

enum class CalibStep { INTRO, PREPARE_MIN, COUNTDOWN_MIN, RECORDING_MIN, PREPARE_MAX, COUNTDOWN_MAX, RECORDING_MAX, RESULTS }
