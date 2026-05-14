package com.smartgloveapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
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
import com.smartgloveapp.ui.theme.Dark_EmeraldGreen
import com.smartgloveapp.ui.viewmodel.SmartGloveUiState
import com.smartgloveapp.ui.viewmodel.SystemStatus

/**
 * TOP ZONE: Deaf Person - Gesture Input → Text Output
 * Shows gesture recognition and AI translation
 */
@Composable
fun DeafPersonZone(
    uiState: SmartGloveUiState,
    speechIsActive: Boolean,  // NEW: Check if speech/normal zone is active
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            text = "🎭 ZONA ORANG TULI",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Dark_EmeraldGreen,
            textAlign = TextAlign.Center
        )

        // Status indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Dark_EmeraldGreen.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .background(
                        color = if (uiState.status == SystemStatus.RECEIVING && !speechIsActive) Dark_EmeraldGreen else Color(0x60, 0x60, 0x60),
                        shape = RoundedCornerShape(50.dp)
                    )
                    .padding(4.dp)
                    .height(8.dp)
            )

            val statusText = when {
                speechIsActive -> "⏸️ TERTUNDA (Orang normal berbicara)"
                uiState.status == SystemStatus.RECEIVING -> "🟢 MENERIMA GESTURE"
                uiState.status == SystemStatus.SPEAKING -> "🟣 BERBICARA"
                else -> "⚫ SIAP"
            }

            Text(
                text = statusText,
                fontSize = 12.sp,
                color = Dark_EmeraldGreen,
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
            if (uiState.aiText.isNotEmpty()) {
                Text(
                    text = uiState.aiText,
                    fontSize = 20.sp,  // LARGE FONT
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = "Menunggu gesture...",
                    fontSize = 14.sp,
                    color = Color(0.5f, 0.5f, 0.5f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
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
                onClick = { /* TODO: Implement copy to clipboard */ },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Dark_EmeraldGreen.copy(alpha = 0.8f),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0x44, 0x44, 0x55),
                    disabledContentColor = Color(0.6f, 0.6f, 0.6f)
                ),
                shape = RoundedCornerShape(8.dp),
                enabled = uiState.aiText.isNotEmpty() && !speechIsActive  // DISABLED when speech is active
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Salin",
                    modifier = Modifier.padding(end = 4.dp)
                )
                Text(
                    text = "📋 Salin",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = onClear,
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
                enabled = uiState.aiText.isNotEmpty() && !speechIsActive  // DISABLED when speech is active
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Hapus",
                    modifier = Modifier.padding(end = 4.dp)
                )
                Text(
                    text = "🗑 Hapus",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
