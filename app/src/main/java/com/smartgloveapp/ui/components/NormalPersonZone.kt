package com.smartgloveapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartgloveapp.ui.theme.Dark_Bg800
import com.smartgloveapp.ui.theme.Dark_CyanAccent
import com.smartgloveapp.ui.viewmodel.SpeechRecognitionUiState
import com.smartgloveapp.ui.viewmodel.SpeechRecognitionViewModel
import com.smartgloveapp.ui.viewmodel.SpeechStatus

/**
 * BOTTOM ZONE: Normal Person - Speech Input → Text Output
 * Shows speech recognition and transcribed text
 */
@Composable
fun NormalPersonZone(
    speechUiState: SpeechRecognitionUiState,
    speechViewModel: SpeechRecognitionViewModel,
    gestureIsActive: Boolean,  // NEW: Check if gesture/deaf zone is active
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Define displayText at top level so it's accessible everywhere
    val displayText = if (speechUiState.finalText.isNotEmpty()) {
        speechUiState.finalText
    } else {
        speechUiState.currentText
    }

    // Determine if buttons should be disabled (when gesture is active)
    val isButtonDisabled = gestureIsActive

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = Dark_Bg800,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with emoji + title
        Text(
            text = "🎤 ZONA ORANG NORMAL",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Dark_CyanAccent,
            textAlign = TextAlign.Center
        )

        // Status indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Dark_CyanAccent.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .background(
                        color = if (speechUiState.isListening && !isButtonDisabled) Dark_CyanAccent else Color(0x60, 0x60, 0x60),
                        shape = RoundedCornerShape(50.dp)
                    )
                    .padding(4.dp)
                    .height(8.dp)
            )

            val statusText = when {
                isButtonDisabled -> "⏸️ TERTUNDA (Orang tuli berbicara)"
                speechUiState.status == SpeechStatus.LISTENING -> "🔴 MENDENGARKAN"
                speechUiState.status == SpeechStatus.PROCESSING -> "🟡 MEMPROSES"
                speechUiState.status == SpeechStatus.ERROR -> "⛔ ERROR"
                else -> "⚫ SIAP"
            }

            Text(
                text = statusText,
                fontSize = 12.sp,
                color = Dark_CyanAccent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        // Main text display area (LARGE FONT)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                .padding(20.dp)
                .height(100.dp),
            contentAlignment = Alignment.Center
        ) {
            if (displayText.isNotEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = displayText,
                        fontSize = 20.sp,  // LARGE FONT
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Confidence score (if available)
                    if (speechUiState.confidence > 0f && speechUiState.finalText.isNotEmpty()) {
                        Text(
                            text = "Keyakinan: ✓ ${(speechUiState.confidence * 100).toInt()}%",
                            fontSize = 11.sp,
                            color = Dark_CyanAccent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = "Menunggu suara...",
                    fontSize = 14.sp,
                    color = Color(0.5f, 0.5f, 0.5f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Error message (if any)
        if (speechUiState.error != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF, 0x44, 0x44, 0x22), RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                Text(
                    text = "⚠️ ${speechUiState.error}",
                    fontSize = 11.sp,
                    color = Color(0xFF, 0xAA, 0xAA),
                    textAlign = TextAlign.Start
                )
            }
        }

        // Control buttons (Now with disable logic)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    if (speechUiState.needsPermission) {
                        onRequestPermission()
                    } else {
                        if (speechUiState.isListening) {
                            speechViewModel.stopListening()
                        } else {
                            speechViewModel.startListening(autoMode = true)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (speechUiState.isListening) Color(0xFF, 0x44, 0x44) else Dark_CyanAccent,
                    contentColor = Color.White,
                    disabledContainerColor = Color(0x44, 0x44, 0x55),
                    disabledContentColor = Color(0.6f, 0.6f, 0.6f)
                ),
                shape = RoundedCornerShape(8.dp),
                enabled = !isButtonDisabled  // DISABLED when gesture is active
            ) {
                Icon(
                    imageVector = if (speechUiState.isListening) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = if (speechUiState.isListening) "Berhenti" else "Mulai",
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (speechUiState.isListening) "⏹ Berhenti" else "▶ Mulai",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            Button(
                onClick = {
                    speechViewModel.clearText()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0x44, 0x44, 0x55),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0x33, 0x33, 0x44),
                    disabledContentColor = Color(0.6f, 0.6f, 0.6f)
                ),
                shape = RoundedCornerShape(8.dp),
                enabled = displayText.isNotEmpty() && !isButtonDisabled  // DISABLED when gesture is active
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Hapus",
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "🗑 Hapus",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    }
}
