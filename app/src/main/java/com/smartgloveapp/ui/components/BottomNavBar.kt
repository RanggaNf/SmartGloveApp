package com.smartgloveapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartgloveapp.ui.theme.LocalAppColors

// ═══════════════════════════════════════════════════════════════
// DATA untuk setiap tab
// ═══════════════════════════════════════════════════════════════
data class NavItem(
    val route: String,
    val icon: ImageVector,
    val label: String
)

val NAV_ITEMS = listOf(
    NavItem("conversation", Icons.Filled.Chat,     "Percakapan"),
    NavItem("sensor",       Icons.Filled.Info,     "Sensor"), // Changed from Sensors to Info temporarily or find correct import
    NavItem("settings",     Icons.Filled.Settings, "Pengaturan"),
    NavItem("info",         Icons.Filled.Info,     "Informasi")
)

// ═══════════════════════════════════════════════════════════════
// BOTTOM NAV BAR — compact, tidak tumpang tindih nav sistem HP
// ═══════════════════════════════════════════════════════════════
@Composable
fun BottomNavBar(
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    val c = LocalAppColors.current

    // Container utama dengan navigationBarsPadding supaya tidak ketutup nav bar HP
    Box(
        Modifier
            .fillMaxWidth()
            .background(c.bg900.copy(.97f))
            .border(
                width = 1.dp,
                color = c.glassBorder,
                shape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp)
            )
    ) {
        // Gradient garis atas
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, c.violetPrimary.copy(.4f), Color.Transparent)
                    )
                )
        )

        // Tombol-tombol nav di atas navigationBarsPadding
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()   // ← KUNCI: hindari nav gesture bar HP
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NAV_ITEMS.forEach { item ->
                NavBarItem(
                    item       = item,
                    isSelected = currentRoute == item.route,
                    onClick    = { onNavigate(item.route) }
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// ITEM NAV — animated indicator
// ═══════════════════════════════════════════════════════════════
@Composable
private fun NavBarItem(
    item: NavItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val c = LocalAppColors.current

    val iconColor by animateColorAsState(
        targetValue = if (isSelected) c.violetLight else c.textMuted,
        animationSpec = tween(250),
        label = "navIcon_${item.route}"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) c.violetLight else c.textMuted,
        animationSpec = tween(250),
        label = "navLabel_${item.route}"
    )
    val indicatorSize by animateDpAsState(
        targetValue = if (isSelected) 36.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navIndicator_${item.route}"
    )

    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Icon dengan indicator background
        Box(
            Modifier.size(36.dp),
            contentAlignment = Alignment.Center
        ) {
            // Animated indicator pill
            if (isSelected) {
                Box(
                    Modifier
                        .size(width = indicatorSize, height = 28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.violetPrimary.copy(.18f))
                )
            }
            Icon(
                imageVector        = item.icon,
                contentDescription = item.label,
                tint               = iconColor,
                modifier           = Modifier.size(20.dp)
            )
        }

        Text(
            text       = item.label,
            color      = labelColor,
            fontSize   = 9.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 0.3.sp
        )
    }
}
