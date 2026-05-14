package com.smartgloveapp.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.smartgloveapp.ui.theme.LocalAppColors
import com.smartgloveapp.ui.viewmodel.*
import com.smartgloveapp.data.repository.ChatMessageRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════
// DATA MODEL
// ═══════════════════════════════════════════════════════════════
data class ChatMessage(
    val id: Long,
    val sender: String,   // "deaf" | "hearing"
    val text: String,
    val time: String,
    val isVoiced: Boolean = false
)

// ═══════════════════════════════════════════════════════════════
// SOUND WAVE (inline, right side of deaf bubble)
// ═══════════════════════════════════════════════════════════════
@Composable
private fun SoundWave(modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val t = rememberInfiniteTransition(label = "sw")
    val heights = listOf(6f, 14f, 9f, 12f, 5f)
    val delays  = listOf(0, 120, 240, 80, 200)
    Row(modifier.height(16.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        heights.forEachIndexed { i, max ->
            val h by t.animateFloat(
                3f, max,
                infiniteRepeatable(tween(600, delays[i], EaseInOutSine), RepeatMode.Reverse),
                "sw$i"
            )
            Box(Modifier.width(3.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(c.violetLight))
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// WAVEFORM BARS
// ═══════════════════════════════════════════════════════════════
@Composable
private fun WaveformBars(isActive: Boolean, color: Color, barCount: Int = 24, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wf")
    val bars = remember(barCount) {
        List(barCount) { i ->
            val s = (i * 137 + 41) % 100
            (s / 100f) * 0.85f + 0.15f
        }
    }
    Row(
        modifier.height(32.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        bars.forEachIndexed { i, tgt ->
            val h by transition.animateFloat(
                0.1f, if (isActive) tgt else 0.1f,
                infiniteRepeatable(
                    tween(300 + (i % 6) * 80, i * 38, EaseInOutSine),
                    RepeatMode.Reverse
                ), "wf$i"
            )
            Box(
                Modifier.width(3.dp).fillMaxHeight(h).clip(RoundedCornerShape(2.dp))
                    .background(Brush.verticalGradient(listOf(color.copy(.85f), color.copy(.2f))))
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// TYPING DOTS
// ═══════════════════════════════════════════════════════════════
@Composable
private fun TypingDots(modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val t = rememberInfiniteTransition(label = "td")
    Row(modifier, Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
        repeat(3) { i ->
            val y by t.animateFloat(0f, -6f,
                infiniteRepeatable(tween(450, i * 140, EaseInOutSine), RepeatMode.Reverse), "td$i")
            Box(Modifier.offset(y = y.dp).size(6.dp).clip(CircleShape).background(c.violetLight))
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// GLOVE LOGO
// ═══════════════════════════════════════════════════════════════
@Composable
private fun GloveLogo(connected: Boolean, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val t = rememberInfiniteTransition(label = "gl")
    val glow by t.animateFloat(.15f, .55f,
        infiniteRepeatable(tween(2200, easing = EaseInOutSine), RepeatMode.Reverse), "gl")
    Box(
        modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Brush.linearGradient(listOf(c.violetGlow.copy(.75f), c.cyanAccent.copy(.5f))))
            .border(1.dp, if (connected) c.violetLight.copy(glow) else c.glassBorder, RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.PanTool, null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

// ═══════════════════════════════════════════════════════════════
// CHAT BUBBLE
// ═══════════════════════════════════════════════════════════════
@Composable
private fun ChatBubble(msg: ChatMessage) {
    val c = LocalAppColors.current
    val isDeaf = msg.sender == "deaf"
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isDeaf) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isDeaf) {
            Box(
                Modifier.size(26.dp).clip(CircleShape)
                    .background(c.bg700)
                    .border(1.dp, c.glassBorder, CircleShape),
                Alignment.Center
            ) {
                Icon(Icons.Filled.Mic, null, tint = c.cyanAccent, modifier = Modifier.size(13.dp))
            }
            Spacer(Modifier.width(7.dp))
        }

        Column(
            Modifier.widthIn(max = 270.dp),
            horizontalAlignment = if (isDeaf) Alignment.End else Alignment.Start
        ) {
            val shape = if (isDeaf)
                RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
            else
                RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)

            Box(
                Modifier
                    .clip(shape)
                    .background(
                        if (isDeaf)
                            Brush.linearGradient(listOf(c.violetGlow, c.violetPrimary))
                        else
                            SolidColor(c.bg750)
                    )
                    .border(1.dp, if (isDeaf) c.violetLight.copy(.2f) else c.glassBorder, shape)
                    .padding(horizontal = 13.dp, vertical = 10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        msg.text, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        color = if (isDeaf) Color.White else c.textPrimary,
                        lineHeight = 21.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (msg.isVoiced) SoundWave()
                }
            }

            Row(
                Modifier.padding(top = 3.dp, start = 2.dp, end = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(msg.time, fontSize = 10.sp, color = c.textMuted, fontWeight = FontWeight.Bold)
                if (isDeaf) Icon(Icons.Filled.DoneAll, null, tint = c.violetLight.copy(.7f), modifier = Modifier.size(12.dp))
                else        Icon(Icons.Filled.DoneAll, null, tint = c.textMuted,              modifier = Modifier.size(12.dp))
            }
        }

        if (isDeaf) {
            Spacer(Modifier.width(7.dp))
            Box(
                Modifier.size(26.dp).clip(CircleShape)
                    .background(c.violetPrimary.copy(.2f))
                    .border(1.dp, c.violetLight.copy(.3f), CircleShape),
                Alignment.Center
            ) {
                Icon(Icons.Filled.PanTool, null, tint = c.violetLight, modifier = Modifier.size(13.dp))
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// PROCESSING CARD
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProcessingCard(
    transcript: String,
    activeZone: String,
    isListening: Boolean,
    // Deaf zone additions
    currentGesture: String = "",
    confidenceLevel: Float = 0f,
    bufferProgress: Float = 0f,
    classifierReady: Boolean = false,
    // Sentence accumulation + AI
    accumulatedWords: List<String> = emptyList(),
    rawSentence: String = "",
    isPolishing: Boolean = false
) {
    val c = LocalAppColors.current
    val isDeaf = activeZone == "deaf"
    val glowA by rememberInfiniteTransition(label = "pc").animateFloat(
        .2f, .6f, infiniteRepeatable(tween(1200, easing = EaseInOutSine), RepeatMode.Reverse), "pca"
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isDeaf) Arrangement.End else Arrangement.Start
    ) {
        val shape = if (isDeaf) RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp)
                    else        RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp)
        Box(
            Modifier.widthIn(min = 160.dp, max = 290.dp)
                .clip(shape)
                .background(c.bg800.copy(.97f))
                .border(1.dp, c.violetPrimary.copy(if (isListening || isDeaf) glowA else .25f), shape)
                .padding(13.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                // Header row
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        when {
                            isPolishing -> TypingDots()
                            isDeaf && accumulatedWords.isEmpty() && currentGesture.isEmpty() -> TypingDots()
                            else -> Box(
                                Modifier.size(7.dp).clip(CircleShape)
                                    .background(if (isDeaf) c.violetLight else if (isListening) c.emeraldLight else c.textMuted)
                            )
                        }
                        Text(
                            if (isDeaf) "SIGN-TO-VOICE" else "VOICE-TO-TEXT",
                            fontSize = 9.sp, fontWeight = FontWeight.Black,
                            color = if (isPolishing) c.cyanAccent else c.violetLight, letterSpacing = 1.2.sp
                        )
                    }
                    // Status dot
                    Box(
                        Modifier.size(7.dp).clip(CircleShape)
                            .background(
                                when {
                                    isPolishing -> c.cyanAccent
                                    isDeaf && classifierReady -> c.emeraldLight
                                    isDeaf && !classifierReady -> c.amberColor
                                    isListening -> c.emeraldLight
                                    else -> c.textMuted
                                }
                            )
                    )
                }

                if (isDeaf) {
                    when {
                        // ── Sedang memperbaiki kalimat dengan AI
                        isPolishing -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                // Kalimat mentah (kata-kata terkumpul) tetap tampil
                                if (rawSentence.isNotEmpty()) {
                                    Text(
                                        rawSentence,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c.textSecondary,
                                        lineHeight = 19.sp
                                    )
                                }
                                // Label AI processing
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TypingDots()
                                    Text(
                                        "Memperbaiki kalimat dengan AI...",
                                        fontSize = 11.sp,
                                        color = c.cyanAccent,
                                        fontWeight = FontWeight.Medium,
                                        fontStyle = FontStyle.Italic
                                    )
                                }
                            }
                        }

                        // ── Buffer filling (belum cukup frame)
                        bufferProgress < 1f && accumulatedWords.isEmpty() -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    Arrangement.SpaceBetween,
                                    Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Mengumpulkan frame…",
                                        fontSize = 11.sp,
                                        color = c.textSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        "${(bufferProgress * 100).toInt()}%",
                                        fontSize = 10.sp,
                                        color = c.violetLight,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { bufferProgress },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                    color = c.violetPrimary,
                                    trackColor = c.bg700
                                )
                            }
                        }

                        // ── Kata-kata terakumulasi (tampil live)
                        accumulatedWords.isNotEmpty() -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                // Baris kata-kata individual (badge-style)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    accumulatedWords.forEachIndexed { idx, word ->
                                        val isLatest = idx == accumulatedWords.lastIndex
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (isLatest)
                                                        Brush.linearGradient(listOf(c.violetGlow, c.violetPrimary))
                                                    else
                                                        SolidColor(c.bg700)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isLatest) c.violetLight.copy(.4f) else c.glassBorder,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                word,
                                                fontSize = 12.sp,
                                                fontWeight = if (isLatest) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isLatest) Color.White else c.textSecondary
                                            )
                                        }
                                    }
                                }
                                // Confidence bar untuk kata terakhir
                                if (confidenceLevel > 0f) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        Arrangement.spacedBy(7.dp),
                                        Alignment.CenterVertically
                                    ) {
                                        LinearProgressIndicator(
                                            progress = { confidenceLevel },
                                            modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)),
                                            color = when {
                                                confidenceLevel > 0.85f -> c.emeraldGreen
                                                confidenceLevel > 0.72f -> c.violetLight
                                                else -> c.amberColor
                                            },
                                            trackColor = c.bg700
                                        )
                                        Text(
                                            "${"%.0f".format(confidenceLevel * 100)}%",
                                            fontSize = 9.sp,
                                            color = c.textMuted,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                // Hint tunggu
                                Text(
                                    "Diam 3 detik → AI perbaiki kalimat",
                                    fontSize = 9.sp,
                                    color = c.textMuted,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // ── Default: menunggu gesture
                        else -> {
                            Text(
                                "Mendeteksi gestur tangan…",
                                fontSize = 13.sp, color = c.textSecondary,
                                fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    // Hearing zone
                    Text(
                        transcript.ifEmpty { "Bicara sekarang…" },
                        fontSize = 13.sp, color = c.textSecondary,
                        fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Filled.VolumeUp, null, tint = c.violetLight.copy(.5f), modifier = Modifier.size(11.dp))
                        Text("STT AKTIF", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = c.textMuted, letterSpacing = .8.sp)
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// SILENCE DIALOG
// ═══════════════════════════════════════════════════════════════
@Composable
private fun SilenceCard(countdown: Int, onConfirm: () -> Unit, onContinue: () -> Unit) {
    val c = LocalAppColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.bg800)
            .border(1.dp, c.amberColor.copy(.45f), RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.amberColor.copy(.12f)), Alignment.Center) {
                Icon(Icons.Filled.MicOff, null, tint = c.amberColor, modifier = Modifier.size(20.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Selesai berbicara?", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                Text("Tidak ada suara terdeteksi.", fontSize = 13.sp, color = c.textSecondary)
                Text("Auto-konfirmasi dalam $countdown detik", fontSize = 12.sp, color = c.amberColor, fontWeight = FontWeight.SemiBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedButton(
                    onClick = onContinue, modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, c.violetLight.copy(.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.violetLight)
                ) {
                    Icon(Icons.Filled.Mic, null, Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Lanjut", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onConfirm, modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.roseRed, contentColor = Color.White)
                ) {
                    Icon(Icons.Filled.Check, null, Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Selesai", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// HEADER — Compact: logo + nama + status + battery (warna saja)
// ═══════════════════════════════════════════════════════════════
@Composable
private fun AppHeader(
    connected: Boolean,
    esp32Connected: Boolean,
    battery: Float,
    batteryLevel: Int,
    onClearChat: () -> Unit
) {
    val c = LocalAppColors.current
    val t = rememberInfiniteTransition(label = "hdr")
    val glowA by t.animateFloat(.08f, .2f,
        infiniteRepeatable(tween(2500, easing = EaseInOutSine), RepeatMode.Reverse), "hg")

    // Gunakan langsung batteryLevel yang siap pakai (0..100) atau -1 jika tak ada
    val batPct = if (battery > 0f) batteryLevel else -1

    // Warna baterai dynamis (hanya warna, tanpa teks angka)
    fun batColor(pct: Int) = when {
        pct < 0  -> c.textMuted
        pct > 50 -> c.emeraldGreen
        pct > 20 -> c.amberColor
        else     -> c.roseRed
    }
    fun batIcon(pct: Int) = when {
        pct < 0  -> Icons.Filled.BatteryUnknown
        pct > 80 -> Icons.Filled.BatteryFull
        pct > 50 -> Icons.Filled.Battery5Bar
        pct > 30 -> Icons.Filled.Battery3Bar
        pct > 10 -> Icons.Filled.Battery1Bar
        else     -> Icons.Filled.BatteryAlert
    }

    Box(Modifier.fillMaxWidth().background(c.bg900.copy(.95f))) {
        // Garis bawah gradient halus
        Box(
            Modifier.fillMaxWidth().height(1.dp).align(Alignment.BottomCenter)
                .background(Brush.horizontalGradient(
                    listOf(Color.Transparent, c.violetPrimary.copy(glowA * 3f), Color.Transparent)
                ))
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically
        ) {
            // Kiri: logo + judul + status dot — IMPROVED ALIGNMENT
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                GloveLogo(esp32Connected)

                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start,
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(
                        "SmartGlove",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary,
                        letterSpacing = (-.3).sp,
                        lineHeight = 20.sp
                    )
                    // Status: titik dot + teks ALIGNED dengan title
                    val dotColor   = if (esp32Connected) c.emeraldGreen else c.roseRed
                    val statusText = when {
                        esp32Connected -> "Terhubung"
                        connected      -> "Menunggu ESP32"
                        else           -> "Terputus"
                    }
                    val dotAlpha by t.animateFloat(
                        1f, if (esp32Connected) .3f else 1f,
                        infiniteRepeatable(tween(900, easing = EaseInOutSine), RepeatMode.Reverse), "dot"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.height(18.dp)
                    ) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor.copy(dotAlpha))
                        )
                        Text(
                            statusText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.textSecondary,
                            letterSpacing = 0.sp,
                            lineHeight = 13.sp
                        )
                    }
                }
            }

            // Kanan: battery icons (warna saja, tanpa angka) + hapus
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(if (c.isDark) .25f else .06f))
                    .border(1.dp, c.glassBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Baterai Master (Kanan)
                Icon(batIcon(batPct), "Baterai", tint = batColor(batPct),
                    modifier = Modifier.size(16.dp))

                // Divider
                Box(Modifier.width(1.dp).height(14.dp).background(c.glassBorder))

                // Tombol hapus chat
                Box(
                    Modifier.size(26.dp).clip(RoundedCornerShape(6.dp))
                        .background(c.bg800)
                        .border(1.dp, c.glassBorder, RoundedCornerShape(6.dp))
                        .clickable(onClick = onClearChat),
                    Alignment.Center
                ) {
                    Icon(Icons.Filled.DeleteOutline, "Hapus",
                        tint = c.textSecondary, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// ZONE SWITCHER  — TULI | DENGAR
// ═══════════════════════════════════════════════════════════════
@Composable
private fun ZoneSwitcher(activeZone: String, onSwitch: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    BoxWithConstraints(
        modifier.fillMaxWidth().height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(if (c.isDark) .4f else .07f))
            .border(1.dp, c.glassBorder, RoundedCornerShape(12.dp))
    ) {
        val halfW = maxWidth / 2
        val pillX by animateDpAsState(
            if (activeZone == "deaf") 4.dp else halfW,
            spring(stiffness = Spring.StiffnessMediumLow), "pillX"
        )
        val isDeaf = activeZone == "deaf"

        Box(
            Modifier.offset(x = pillX, y = 3.dp)
                .width(halfW - 8.dp).height(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (isDeaf)
                        Brush.linearGradient(listOf(c.violetGlow, c.violetPrimary))
                    else
                        Brush.linearGradient(listOf(Color(0xFF065F6E), Color(0xFF0E7490)))
                )
        )

        Row(Modifier.fillMaxSize()) {
            listOf(
                Triple("deaf",    Icons.Filled.PanTool, "TULI"),
                Triple("hearing", Icons.Filled.Mic,     "DENGAR")
            ).forEach { (zone, icon, label) ->
                val active = activeZone == zone
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable { onSwitch(zone) },
                    Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(icon, null,
                            tint = if (active) Color.White else c.textMuted,
                            modifier = Modifier.size(15.dp))
                        Text(label,
                            fontSize = 11.sp, fontWeight = FontWeight.Black,
                            color = if (active) Color.White else c.textMuted,
                            letterSpacing = 1.5.sp)
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// MAIN BUTTON (play/stop ripple)
// ═══════════════════════════════════════════════════════════════
@Composable
private fun MainButton(isStarted: Boolean, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val inf = rememberInfiniteTransition(label = "mb")
    val ripScale by inf.animateFloat(1f, 1.75f,
        infiniteRepeatable(tween(1600, easing = EaseOutCirc), RepeatMode.Restart), "rs")
    val ripAlpha by inf.animateFloat(.45f, 0f,
        infiniteRepeatable(tween(1600, easing = EaseOutCirc), RepeatMode.Restart), "ra")
    // Saat idle: lingkaran putih, icon VIOLET (kontras di dark & light mode)
    // Saat aktif: lingkaran merah, icon putih
    val btnColor  by animateColorAsState(if (isStarted) c.roseRed else Color.White, tween(300), "bc")
    val iconColor by animateColorAsState(if (isStarted) Color.White else c.violetPrimary, tween(300), "ic")
    val borderColor by animateColorAsState(
        if (isStarted) c.roseRed.copy(.55f) else c.violetPrimary.copy(.5f), tween(300), "brd"
    )

    Box(Modifier.size(64.dp), Alignment.Center) {
        if (isStarted) {
            Box(Modifier.size(64.dp).scale(ripScale).clip(CircleShape).background(c.roseRed.copy(ripAlpha)))
        }
        Box(
            Modifier.size(64.dp).clip(CircleShape)
                .background(btnColor)
                .border(3.5.dp, borderColor, CircleShape)
                .clickable(onClick = onClick),
            Alignment.Center
        ) {
            AnimatedContent(isStarted,
                transitionSpec = { scaleIn(tween(200)) togetherWith scaleOut(tween(180)) },
                label = "ic"
            ) { active ->
                Icon(
                    if (active) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    null, tint = iconColor,
                    modifier = Modifier.size(if (active) 26.dp else 30.dp)
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// CONTROLS PANEL (bottom sheet)
// ═══════════════════════════════════════════════════════════════
@Composable
private fun ControlsPanel(
    isStarted: Boolean,
    activeZone: String,
    isListening: Boolean,
    onToggleStart: () -> Unit,
    onSwitchZone: (String) -> Unit
) {
    val c = LocalAppColors.current
    val inf = rememberInfiniteTransition(label = "cp")
    val dotA by inf.animateFloat(1f, .3f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), "da")
    val spkA by inf.animateFloat(.35f, 1f,
        infiniteRepeatable(tween(1000, easing = EaseInOutSine), RepeatMode.Reverse), "sa")

    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(Brush.verticalGradient(listOf(c.bg800.copy(.97f), c.bg900.copy(.98f))))
            .border(BorderStroke(1.dp, c.glassBorder), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Drag handle kecil di atas
        Box(Modifier.width(36.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(c.bg700))

        ZoneSwitcher(activeZone, onSwitchZone)

        // Spectrum Indicator – compact
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            WaveformBars(
                isActive = isListening,
                color = if (isStarted) c.violetLight else c.textMuted,
                modifier = Modifier.height(20.dp)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            MainButton(isStarted, onToggleStart)

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    if (isStarted) "SESI AKTIF" else "MULAI PERCAKAPAN",
                    fontSize = 9.5.sp, fontWeight = FontWeight.Black,
                    color = c.textMuted, letterSpacing = 1.8.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (activeZone == "hearing" && isStarted) {
                        Icon(Icons.Filled.VolumeUp, null,
                            tint = c.violetLight.copy(spkA), modifier = Modifier.size(9.dp))
                    } else {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(c.emeraldGreen.copy(dotA)))
                    }
                    Text(
                        if (activeZone == "hearing" && isStarted) "VOICE OUTPUT AKTIF" else "AI SIAP",
                        fontSize = 8.5.sp, color = c.textMuted,
                        fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
                        fontStyle = FontStyle.Italic
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// MAIN DASHBOARD SCREEN
// ═══════════════════════════════════════════════════════════════
@Composable
fun DashboardScreen(
    viewModel: SmartGloveViewModel,
    uiState: SmartGloveUiState,
    speechViewModel: SpeechRecognitionViewModel,
    speechUiState: SpeechRecognitionUiState,
    onRequestAudioPermission: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val c = LocalAppColors.current
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    val isGloveConnected = uiState.isConnected
    val isEsp32Connected = uiState.esp32Connected

    // Initialize chat repository for persistence
    val context = androidx.compose.ui.platform.LocalContext.current
    val chatRepository = remember { ChatMessageRepository(context) }

    var isStarted  by remember { mutableStateOf(false) }
    var activeZone by remember { mutableStateOf("deaf") }
    
    // Define default welcome messages
    val defaultMessages = listOf(
        ChatMessage(1L, "hearing", "Selamat datang di SmartGlove! Platform komunikasi inovatif untuk mempermudah percakapan antara Anda dengan pendengar.", "09:00"),
        ChatMessage(2L, "deaf",    "Terima kasih! Saya siap membantu berkomunikasi dengan lebih lancar menggunakan gestur tangan dan suara.",         "09:01", isVoiced = true)
    )
    
    var messages   by remember {
        mutableStateOf(defaultMessages)
    }
    val listState = rememberLazyListState()

    // Load messages from database on first composition
    LaunchedEffect(Unit) {
        val savedMessages = chatRepository.getAllMessagesSync()
        if (savedMessages.isNotEmpty()) {
            // Load saved messages from database
            messages = chatRepository.entitiesToChatMessages(savedMessages)
        } else {
            // First time - save default messages to database
            defaultMessages.forEach { message ->
                try {
                    chatRepository.saveMessage(message)
                } catch (e: Exception) {
                    // Ignore errors
                }
            }
        }
    }

    // Save new messages to database whenever they change (but don't resave defaults)
    LaunchedEffect(messages.size) {
        if (messages.size > defaultMessages.size) {
            // Only save new messages that were added after defaults
            val newMessages = messages.drop(defaultMessages.size)
            newMessages.forEach { message ->
                try {
                    chatRepository.saveMessage(message)
                } catch (e: Exception) {
                    // Ignore duplicate key errors
                }
            }
        }
    }

    val liveTranscript = when {
        activeZone == "hearing" && speechUiState.currentText.isNotEmpty() -> speechUiState.currentText
        activeZone == "hearing" -> speechUiState.finalText
        else -> uiState.aiText
    }

    // Create coroutine scope for database operations
    val coroutineScope = rememberCoroutineScope()

    // Update polishing state untuk trigger scroll
    val isPolishing by remember {
        derivedStateOf {
            activeZone == "deaf" && uiState.accumulatedWords.isNotEmpty() && 
            isStarted && uiState.rawSentence.isNotEmpty()
        }
    }

    // ── Auto-scroll ke pesan terbaru (bubble atau processing card) ────────────────────────
    LaunchedEffect(messages.size, isStarted, isPolishing, uiState.accumulatedWords.size, activeZone) {
        // Delay kecil agar layout sudah settle sebelum scroll
        delay(100)
        val scrollTarget = if (isStarted) messages.size else messages.size - 1
        if (scrollTarget >= 0) listState.animateScrollToItem(scrollTarget, scrollOffset = -200)
    }

    LaunchedEffect(speechUiState.finalText) {
        val text = speechUiState.finalText
        if (text.isNotEmpty() && activeZone == "hearing" && isStarted) {
            messages = messages + ChatMessage(
                id = System.currentTimeMillis(),
                sender = "hearing",
                text = text,
                time = fmt.format(Date())
            )
            speechViewModel.clearText()
        }
    }

    // ── Bubble Deaf: push ke chat saat ViewModel memberi sinyal pendingDeafBubble ──────────
    // Satu sesi TULI (dari Start sampai Stop/SwitchZone) menghasilkan SATU bubble
    LaunchedEffect(uiState.pendingDeafBubble) {
        val text = uiState.pendingDeafBubble
        if (!text.isNullOrEmpty()) {
            messages = messages + ChatMessage(
                id       = System.currentTimeMillis(),
                sender   = "deaf",
                text     = text,
                time     = fmt.format(Date()),
                isVoiced = true
            )
            viewModel.clearPendingDeafBubble()
        }
    }

    fun pushAndSwitch(zone: String) {
        if (zone == activeZone) return  // Tidak ada perpindahan

        if (isStarted) {
            // ── Keluar dari zona TULI ───────────────────────────────────
            if (activeZone == "deaf") {
                // 1. Finalisasi sesi: kata terkumpul → bubble (via pendingDeafBubble)
                viewModel.finalizeDeafSession()
                // 2. Hentikan gesture preprocessing
                viewModel.stopGestureBuffering()
            }

            // ── Keluar dari zona DENGAR ─────────────────────────────────
            if (activeZone == "hearing") {
                // Simpan teks speech yang sedang berjalan
                val t = speechUiState.currentText.ifEmpty { speechUiState.finalText }
                if (t.isNotEmpty()) {
                    messages = messages + ChatMessage(
                        id     = System.currentTimeMillis(),
                        sender = "hearing",
                        text   = t,
                        time   = fmt.format(Date())
                    )
                    speechViewModel.clearText()
                }
                speechViewModel.stopListening()
            }
        }

        activeZone = zone

        if (isStarted) {
            when (zone) {
                "hearing" -> {
                    // Mulai speech recognition
                    if (!speechUiState.needsPermission) speechViewModel.startListening(autoMode = true)
                    else onRequestAudioPermission()
                }
                "deaf" -> {
                    // Lanjutkan gesture buffering (akumulasi kata TIDAK direset — sesi berlanjut)
                    viewModel.startGestureBuffering()
                }
            }
        }
    }

    // ROOT UI
    Box(Modifier.fillMaxSize().background(c.bg950)) {

        // Radial glow
        Canvas(Modifier.fillMaxWidth().height(300.dp).align(Alignment.TopCenter)) {
            drawCircle(
                Brush.radialGradient(
                    listOf(c.violetGlow.copy(.07f), Color.Transparent),
                    center = Offset(size.width * .5f, 0f),
                    radius = size.width * .7f
                ), radius = size.width * .7f,
                center = Offset(size.width * .5f, 0f)
            )
        }

        Column(Modifier.fillMaxSize()) {

            // HEADER
            AppHeader(
                connected      = isGloveConnected,
                esp32Connected = isEsp32Connected,
                battery        = uiState.battery,
                batteryLevel   = uiState.batteryLevel,
                onClearChat    = { 
                    // Clear from both memory and database
                    messages = emptyList()
                    // Clear from database asynchronously
                    coroutineScope.launch {
                        chatRepository.deleteAllMessages()
                    }
                }
            )

            // CHAT AREA
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(messages, key = { it.id }) { ChatBubble(it) }

                if (isStarted) {
                    item {
                        ProcessingCard(
                            transcript      = liveTranscript,
                            activeZone      = activeZone,
                            isListening     = speechUiState.isListening,
                            currentGesture  = if (activeZone == "deaf") uiState.currentGesture else "",
                            confidenceLevel = uiState.gestureConfidence,
                            bufferProgress  = uiState.gestureBufferProgress,
                            classifierReady = uiState.classifierReady,
                            accumulatedWords = uiState.accumulatedWords,
                            rawSentence     = uiState.rawSentence,
                            isPolishing     = false
                        )
                    }
                }

                if (activeZone == "hearing" && speechUiState.showSilenceConfirmation) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        SilenceCard(
                            countdown  = speechUiState.silenceCountdown,
                            onConfirm  = {
                                val saved = speechUiState.currentText.ifEmpty { speechUiState.finalText }
                                if (saved.isNotEmpty()) {
                                    messages = messages + ChatMessage(System.currentTimeMillis(), "hearing", saved, fmt.format(Date()))
                                    speechViewModel.clearText()
                                }
                                speechViewModel.confirmSilence()
                            },
                            onContinue = { speechViewModel.continueSpeaking() }
                        )
                    }
                }
            }

            // BOTTOM CONTROLS
            ControlsPanel(
                isStarted   = isStarted,
                activeZone  = activeZone,
                isListening = speechUiState.isListening,
                onToggleStart = {
                    isStarted = !isStarted
                    if (isStarted) {
                        // ── MULAI SESI ──────────────────────────────────────────
                        viewModel.startSystem()  // Ini selalu mulai gesture system
                        if (activeZone == "hearing") {
                            // Mode DENGAR: mulai speech, tapi gesture system siap di latar belakang
                            if (!speechUiState.needsPermission) speechViewModel.startListening(autoMode = true)
                            else onRequestAudioPermission()
                            // Gesture tidak aktif di mode DENGAR
                            viewModel.stopGestureBuffering()
                        }
                        // Mode TULI: gesture sudah otomatis aktif oleh startSystem()
                    } else {
                        // ── HENTIKAN SESI ──────────────────────────────────────
                        if (activeZone == "hearing") {
                            // Simpan teks speech yang sedang berjalan sebagai bubble
                            val saved = speechUiState.currentText.ifEmpty { speechUiState.finalText }
                            if (saved.isNotEmpty()) {
                                messages = messages + ChatMessage(
                                    id     = System.currentTimeMillis(),
                                    sender = "hearing",
                                    text   = saved,
                                    time   = fmt.format(Date())
                                )
                            }
                            speechViewModel.stopListening()
                            speechViewModel.clearText()
                        }
                        // stopSystem() otomatis panggil finalizeDeafSession() → push bubble TULI jika ada
                        viewModel.stopSystem()
                    }
                },
                onSwitchZone = { ::pushAndSwitch.invoke(it) }
            )
        }
    }
}
