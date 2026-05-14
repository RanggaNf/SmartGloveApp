package com.smartgloveapp.ui.screen

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartgloveapp.ui.theme.LocalAppColors

// ═══════════════════════════════════════════════════════════════
// INFO SCREEN
// ═══════════════════════════════════════════════════════════════
@Composable
fun InfoScreen() {
    val c = LocalAppColors.current
    val scrollState = rememberScrollState()

    // Animasi logo
    val inf = rememberInfiniteTransition(label = "info")
    val glow by inf.animateFloat(
        .15f, .5f,
        infiniteRepeatable(tween(2200, easing = EaseInOutSine), RepeatMode.Reverse),
        "glow"
    )
    val rotate by inf.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(12000, easing = LinearEasing)),
        "rot"
    )

    Box(Modifier.fillMaxSize().background(c.bg950)) {
        // Background glow
        Box(
            Modifier.fillMaxWidth().height(300.dp).align(Alignment.TopCenter)
                .background(
                    Brush.radialGradient(
                        listOf(c.violetGlow.copy(.09f), Color.Transparent)
                    )
                )
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            // ── Header ──────────────────────────────────────────────────
            InfoHeader()

            // ── Hero logo ───────────────────────────────────────────────
            Column(
                Modifier.fillMaxWidth().padding(vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Animated ring around logo
                Box(Modifier.size(90.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(90.dp)
                            .rotate(rotate)
                            .clip(CircleShape)
                            .border(
                                2.dp,
                                Brush.sweepGradient(
                                    listOf(c.violetPrimary.copy(.6f), c.cyanAccent.copy(.3f), Color.Transparent, c.violetPrimary.copy(.6f))
                                ),
                                CircleShape
                            )
                    )
                    Box(
                        Modifier.size(72.dp).clip(RoundedCornerShape(20.dp))
                            .background(Brush.linearGradient(listOf(c.violetGlow.copy(.85f), c.cyanAccent.copy(.6f))))
                            .border(1.dp, c.violetLight.copy(glow), RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PanTool, null, tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                }

                Text(
                    "SmartGlove",
                    fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    color = c.textPrimary, letterSpacing = (-.5).sp
                )
                Text(
                    "Versi 1.0.0",
                    fontSize = 13.sp, color = c.textMuted, fontWeight = FontWeight.Medium
                )
                Box(
                    Modifier.clip(RoundedCornerShape(6.dp))
                        .background(c.violetPrimary.copy(.15f))
                        .border(1.dp, c.violetLight.copy(.3f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Komunikasi Inklusif · Berbasis Gestur",
                        fontSize = 11.sp, color = c.violetLight, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center)
                }
            }

            // ── Tentang ──────────────────────────────────────────────────
            InfoSection(title = "Tentang Aplikasi", icon = Icons.Filled.Info) {
                Text(
                    "SmartGlove adalah aplikasi komunikasi inklusif yang menghubungkan pengguna tunarungu/bisu " +
                    "dengan masyarakat umum. Menggunakan sarung tangan pintar berbasis sensor IMU yang " +
                    "ditransmisikan melalui ESP32 via Wi-Fi TCP, aplikasi menerjemahkan gestur tangan " +
                    "menjadi ucapan dan sebaliknya secara real-time.",
                    fontSize = 13.sp, color = c.textSecondary,
                    lineHeight = 21.sp, modifier = Modifier.padding(14.dp)
                )
            }

            // ── Cara Penggunaan ──────────────────────────────────────────
            InfoSection(title = "Cara Menggunakan", icon = Icons.Filled.Help) {
                UsageStep(
                    number  = "1",
                    title   = "Hubungkan ESP32",
                    desc    = "Pastikan HP Anda aktif sebagai hotspot. Nyalakan sarung tangan SmartGlove, ESP32 akan otomatis terhubung ke TCP server di port 8080.",
                    color   = c.violetPrimary
                )
                UsageStep(
                    number  = "2",
                    title   = "Mode TULI (Gestur → Suara)",
                    desc    = "Pilih tab TULI di panel bawah. Tekan tombol play, lalu lakukan gestur tangan. Gestur akan dikenali oleh AI dan diubah menjadi suara.",
                    color   = c.violetLight
                )
                UsageStep(
                    number  = "3",
                    title   = "Mode DENGAR (Suara → Teks)",
                    desc    = "Pilih tab DENGAR. Mikrofon akan aktif dan mendengarkan. Ucapan orang di sekitar akan diubah menjadi teks yang tampil di layar.",
                    color   = c.cyanAccent
                )
                UsageStep(
                    number  = "4",
                    title   = "Percakapan Dua Arah",
                    desc    = "Kedua mode bisa bergantian dalam satu sesi. Riwayat percakapan tersimpan di layar chat.",
                    color   = c.emeraldGreen,
                    isLast  = true
                )
            }

            // ── Spesifikasi ──────────────────────────────────────────────
            InfoSection(title = "Spesifikasi Teknis", icon = Icons.Filled.Code) {
                SpecItem(Icons.Filled.Bluetooth, c.cyanAccent, "Protokol Komunikasi", "TCP/Wi-Fi · Port 8080")
                SpecDivider()
                SpecItem(Icons.Filled.Memory, c.violetLight, "Mikrokontroler", "ESP32 Master + Slave")
                SpecDivider()
                SpecItem(Icons.Filled.Sensors, c.emeraldGreen, "Sensor", "Flex + IMU (22 fitur)")
                SpecDivider()
                SpecItem(Icons.Filled.SmartToy, c.amberColor, "AI Model", "TFLite Gesture Classifier")
                SpecDivider()
                SpecItem(Icons.Filled.Android, c.roseRed, "Platform", "Android 7+ (API 24)")
            }

            // ── Kreator ──────────────────────────────────────────────────
            InfoSection(title = "Kreator", icon = Icons.Filled.Build) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .background(Brush.linearGradient(listOf(c.violetGlow, c.cyanAccent.copy(.6f)))),
                            Alignment.Center
                        ) {
                            Icon(Icons.Filled.Build, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Column {
                            Text("Rangga", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                            Text("Pengembang & Kreator Sistem", fontSize = 12.sp, color = c.textMuted)
                        }
                    }
                    Text(
                        "Aplikasi beserta sistem SmartGlove ini dibuat sepenuhnya oleh Rangga sebagai solusi " +
                        "inovatif untuk memfasilitasi komunikasi inklusif dan aksesibel bagi penyandang tunarungu " +
                        "menggunakan teknologi terdepan dalam kecerdasan buatan dan Internet of Things.",
                        fontSize = 13.sp, color = c.textSecondary, lineHeight = 20.sp
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// INFO HEADER
// ═══════════════════════════════════════════════════════════════
@Composable
private fun InfoHeader() {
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
                    .background(Brush.linearGradient(listOf(c.cyanAccent.copy(.8f), c.violetGlow))),
                Alignment.Center
            ) {
                Icon(Icons.Filled.Info, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Column {
                Text("Informasi", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                Text("Tentang SmartGlove", fontSize = 12.sp, color = c.textSecondary)
            }
        }
        Box(
            Modifier.fillMaxWidth().height(1.dp).align(Alignment.BottomCenter)
                .background(Brush.horizontalGradient(
                    listOf(Color.Transparent, c.cyanAccent.copy(.3f), Color.Transparent)
                ))
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// INFO SECTION CONTAINER
// ═══════════════════════════════════════════════════════════════
@Composable
private fun InfoSection(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalAppColors.current
    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        Row(
            Modifier.padding(bottom = 8.dp, start = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = c.cyanAccent, modifier = Modifier.size(14.dp))
            Text(title.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Black,
                color = c.cyanAccent, letterSpacing = 1.5.sp)
        }
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.bg800)
                .border(1.dp, c.glassBorder, RoundedCornerShape(14.dp))
        ) {
            content()
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// USAGE STEP
// ═══════════════════════════════════════════════════════════════
@Composable
private fun UsageStep(
    number: String,
    title: String,
    desc: String,
    color: Color,
    isLast: Boolean = false
) {
    val c = LocalAppColors.current
    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(color.copy(.2f))
                    .border(1.dp, color.copy(.5f), CircleShape),
                Alignment.Center
            ) {
                Text(number, fontSize = 12.sp, fontWeight = FontWeight.Black, color = color)
            }
            if (!isLast) {
                Box(Modifier.width(1.5.dp).height(20.dp).background(c.glassBorderHi))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
            Text(desc, fontSize = 12.sp, color = c.textSecondary, lineHeight = 18.sp)
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// SPEC ITEM
// ═══════════════════════════════════════════════════════════════
@Composable
private fun SpecItem(icon: ImageVector, tint: Color, label: String, value: String) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = c.textPrimary, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.sp, color = c.textSecondary)
    }
}

@Composable
private fun SpecDivider() {
    val c = LocalAppColors.current
    Box(Modifier.fillMaxWidth().padding(start = 41.dp).height(1.dp).background(c.glassBorder))
}
