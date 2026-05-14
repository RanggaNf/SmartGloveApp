package com.smartgloveapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartgloveapp.ui.theme.Dark_EmeraldGreen
import com.smartgloveapp.ui.theme.Dark_Bg800
import com.smartgloveapp.ui.theme.Dark_TextPrimary
import com.smartgloveapp.ui.theme.Dark_CyanAccent

@Composable
fun SpeechModeIndicator(
    isSpeechMode: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ModeTab(
            icon = Icons.Default.Gesture,
            label = "Gesture",
            isSelected = !isSpeechMode,
            selectedColor = Dark_EmeraldGreen,
            onClick = { onToggle(false) }
        )
        ModeTab(
            icon = Icons.Default.Mic,
            label = "Voice",
            isSelected = isSpeechMode,
            selectedColor = Dark_CyanAccent,
            onClick = { onToggle(true) }
        )
    }
}

@Composable
private fun ModeTab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isSelected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit
) {
    val backgroundAlpha by animateColorAsState(
        targetValue = if (isSelected) selectedColor.copy(alpha = 0.2f) else Dark_Bg800,
        label = "bg"
    )

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundAlpha)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) selectedColor else Dark_TextPrimary.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                color = if (isSelected) selectedColor else Dark_TextPrimary.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

