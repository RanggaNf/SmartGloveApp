package com.smartgloveapp.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smartgloveapp.ui.theme.*
import com.smartgloveapp.ui.viewmodel.SpeechRecognitionUiState
import com.smartgloveapp.ui.viewmodel.SpeechStatus
import com.smartgloveapp.ui.theme.Dark_Bg800
import com.smartgloveapp.ui.theme.Dark_TextPrimary
import com.smartgloveapp.ui.theme.Dark_TextSecondary
import com.smartgloveapp.ui.theme.Dark_RoseRed
import com.smartgloveapp.ui.theme.Dark_CyanAccent
import com.smartgloveapp.ui.theme.Dark_EmeraldGreen
import com.smartgloveapp.ui.theme.Dark_AmberColor
import com.smartgloveapp.ui.theme.Dark_GlassBorder

@Composable
fun SpeechInputPanel(
    state: SpeechRecognitionUiState,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Dark_Bg800,
                    1f to Dark_Bg750
                )
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Modern Title
        Text(
            text = "Voice Input",
            style = MaterialTheme.typography.titleLarge,
            color = Dark_TextPrimary,
            fontWeight = FontWeight.Bold
        )

        StatusIndicatorModern(state)

        TextDisplayModern(state)

        if (state.confidence > 0f) {
            ConfidenceBarModern(confidence = state.confidence)
        }

        ControlButtonsModern(
            state = state,
            onStart = onStartListening,
            onStop = onStopListening,
            onClear = onClear
        )

        if (state.error != null) {
            ErrorMessageModern(error = state.error)
        }
    }
}

@Composable
private fun StatusIndicatorModern(state: SpeechRecognitionUiState) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "pulseAlpha"
    )

    val statusColor = when (state.status) {
        SpeechStatus.LISTENING -> Dark_CyanAccent.copy(alpha = pulseAlpha)
        SpeechStatus.PROCESSING -> Dark_AmberColor
        SpeechStatus.ERROR -> Dark_RoseRed
        else -> Dark_TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.3f))
            .padding(12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Pulsing dot
        Box(
            modifier = Modifier
                .size(12.dp)
                .scale(pulseAlpha)
                .clip(RoundedCornerShape(50.dp))
                .background(statusColor)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = when (state.status) {
                SpeechStatus.LISTENING -> "Listening"
                SpeechStatus.PROCESSING -> "Processing"
                SpeechStatus.ERROR -> "Error"
                else -> "Ready"
            },
            style = MaterialTheme.typography.labelLarge,
            color = statusColor,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TextDisplayModern(state: SpeechRecognitionUiState) {
    val displayText = state.finalText.ifEmpty { state.currentText }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        colors = CardDefaults.cardColors(containerColor = Dark_Bg800),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                AnimatedVisibility(
                    visible = displayText.isNotEmpty(),
                    enter = fadeIn(animationSpec = tween(400)) + scaleIn(),
                    exit = fadeOut(animationSpec = tween(400))
                ) {
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Dark_TextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
            if (displayText.isEmpty()) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Ready for speech",
                    tint = Dark_TextSecondary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Speak now...",
                    style = MaterialTheme.typography.titleLarge,
                    color = Dark_TextSecondary,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun ConfidenceBarModern(confidence: Float) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Dark_Bg750)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Accuracy: ${"%.0f".format(confidence * 100)}%",
                style = MaterialTheme.typography.labelLarge,
                color = Dark_TextPrimary,
                fontWeight = FontWeight.Medium
            )
            LinearProgressIndicator(
                progress = { confidence },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = when {
                    confidence >= 0.8f -> Dark_EmeraldGreen
                    confidence >= 0.6f -> Dark_CyanAccent
                    else -> Dark_AmberColor
                },
                trackColor = Dark_GlassBorder
            )
        }
    }
}

@Composable
private fun ControlButtonsModern(
    state: SpeechRecognitionUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Main Control Button
        Button(
            onClick = {
                if (state.isListening) onStop() else onStart()
            },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.isListening) Dark_RoseRed else Dark_CyanAccent
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (state.isListening) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (state.isListening) "Stop Listening" else "Start Listening",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // Clear Button
        OutlinedButton(
            onClick = onClear,
            modifier = Modifier.weight(1f),
            enabled = state.currentText.isNotEmpty() || state.finalText.isNotEmpty()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("Clear")
            }
        }
    }
}

@Composable
private fun ErrorMessageModern(error: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Dark_RoseRed.copy(alpha = 0.15f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.MicOff,
                contentDescription = "Error",
                tint = Dark_RoseRed,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = error,
                style = MaterialTheme.typography.bodyLarge,
                color = Dark_RoseRed
            )
        }
    }
}

