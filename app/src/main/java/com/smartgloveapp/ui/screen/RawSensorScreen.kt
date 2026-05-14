package com.smartgloveapp.ui.screen

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartgloveapp.data.model.SensorData
import com.smartgloveapp.service.ml.FlexCalibrator
import com.smartgloveapp.ui.theme.LocalAppColors
import com.smartgloveapp.ui.viewmodel.SmartGloveUiState
import com.smartgloveapp.ui.viewmodel.SmartGloveViewModel

private val FINGER_LABELS = listOf("Jempol", "Telunjuk", "Tengah", "Manis", "Kelingking")

// ═══════════════════════════════════════════════════════════════
// RAW SENSOR SCREEN
// ═══════════════════════════════════════════════════════════════
@Composable
fun RawSensorScreen(
    viewModel: SmartGloveViewModel,
    uiState: SmartGloveUiState
) {
    val c = LocalAppColors.current
    val scrollState = rememberScrollState()

    Box(Modifier.fillMaxSize().background(c.bg950)) {
        // Top glow
        Box(
            Modifier.fillMaxWidth().height(220.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(c.cyanAccent.copy(.06f), Color.Transparent)))
        )

        Column(
            Modifier.fillMaxSize().verticalScroll(scrollState)
        ) {
            // ── Header ──────────────────────────────────────────────────────
            SensorScreenHeader(uiState = uiState)

            Spacer(Modifier.height(8.dp))

            // ── Connection chip ─────────────────────────────────────────────
            ConnectionStatusChip(uiState = uiState)

            Spacer(Modifier.height(12.dp))

            // ── Flex Kanan ────────────────────────────────────────────────
            SensorCard(title = "Flex Kanan (Master) — Raw ADC", icon = Icons.Filled.BarChart) {
                FlexBarChart(
                    label    = "Kanan",
                    rawAdc   = uiState.rawFlexAdc,
                    maxValue = 4095,
                    baseColor = c.cyanAccent
                )
            }

            Spacer(Modifier.height(10.dp))

            // ── Flex Kiri ─────────────────────────────────────────────────
            SensorCard(
                title = "Flex Kiri (Slave) — Raw ADC",
                icon  = Icons.Filled.BarChart,
                statusLabel = if (uiState.slaveConnected) "SLAVE OK" else "SLAVE WAITING",
                statusOk    = uiState.slaveConnected
            ) {
                FlexBarChart(
                    label    = "Kiri",
                    rawAdc   = uiState.rawFlexAdcL,
                    maxValue = 4095,
                    baseColor = c.violetLight
                )
            }

            Spacer(Modifier.height(10.dp))

            // ── Normalized Preview ──────────────────────────────────────────
            SensorCard(title = "Normalized Kanan (0.0 – 1.0)", icon = Icons.Filled.Tune) {
                NormalizedFlexBars(normalized = uiState.normalizedFlex)
            }

            Spacer(Modifier.height(10.dp))

            SensorCard(title = "Normalized Kiri (0.0 – 1.0)", icon = Icons.Filled.Tune) {
                NormalizedFlexBars(normalized = uiState.normalizedFlexL)
            }

            Spacer(Modifier.height(10.dp))

            // ── IMU Preview ─────────────────────────────────────────────────
            uiState.latestSensor?.let { sensor ->
                SensorCard(title = "IMU Kanan — Accel & Gyro", icon = Icons.Filled.Sensors) {
                    ImuValueGrid(sensor = sensor, isLeft = false)
                }
                Spacer(Modifier.height(10.dp))
                SensorCard(title = "IMU Kiri — Accel & Gyro", icon = Icons.Filled.Sensors) {
                    ImuValueGrid(sensor = sensor, isLeft = true)
                }
            }

            Spacer(Modifier.height(10.dp))

            // ── Battery Info ─────────────────────────────────────────────────
            uiState.latestSensor?.let { sensor ->
                SensorCard(title = "Status Baterai", icon = Icons.Filled.Battery3Bar) {
                    BatteryRow(sensor = sensor, batPct = uiState.batteryLevel)
                }
            }

            Spacer(Modifier.height(10.dp))

            // ── Calibration info ────────────────────────────────────────────
            SensorCard(title = "Rentang Kalibrasi (Kanan)", icon = Icons.Filled.Settings) {
                CalibRangeTable(
                    flexMin = uiState.calibFlexMin,
                    flexMax = uiState.calibFlexMax
                )
            }

            Spacer(Modifier.height(10.dp))

            SensorCard(title = "Rentang Kalibrasi (Kiri)", icon = Icons.Filled.Settings) {
                CalibRangeTable(
                    flexMin = uiState.calibFlexMinL,
                    flexMax = uiState.calibFlexMaxL
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

// ── Header ────────────────────────────────────────────────────────────────────
@Composable
private fun SensorScreenHeader(uiState: SmartGloveUiState) {
    val c = LocalAppColors.current
    Box(
        Modifier.fillMaxWidth()
            .background(c.bg900.copy(.95f))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(c.cyanAccent, c.violetPrimary))),
                Alignment.Center
            ) {
                Icon(Icons.Filled.Sensors, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Column {
                Text("Monitor Sensor", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                Text("Data ADC & IMU realtime — Kanan & Kiri", fontSize = 12.sp, color = c.textSecondary)
            }
        }
        Box(
            Modifier.fillMaxWidth().height(1.dp).align(Alignment.BottomCenter)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, c.cyanAccent.copy(.3f), Color.Transparent)))
        )
    }
}

// ── Connection chip ───────────────────────────────────────────────────────────
@Composable
private fun ConnectionStatusChip(uiState: SmartGloveUiState) {
    val c = LocalAppColors.current
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "sensorPulse"
    )

    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ESP32 Master
        val (masterColor, masterLabel) = if (uiState.esp32Connected)
            Pair(c.emeraldGreen, "Master · ${uiState.esp32IpAddress}")
        else
            Pair(c.textMuted, "Master Tidak Terhubung")

        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp))
            .background(masterColor.copy(if (uiState.esp32Connected) pulse else 0.4f)))
        Text(masterLabel, fontSize = 12.sp, color = masterColor, fontWeight = FontWeight.Medium)

        Spacer(Modifier.weight(1f))

        // ESP32 Slave chip
        val slaveColor = if (uiState.slaveConnected) c.emeraldGreen else c.amberColor
        val slaveLabel = if (uiState.slaveConnected) "Slave OK" else "Slave Waiting"
        Box(
            Modifier.clip(RoundedCornerShape(10.dp))
                .background(slaveColor.copy(.12f))
                .border(1.dp, slaveColor.copy(.35f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp))
                    .background(slaveColor.copy(if (uiState.slaveConnected) pulse else 0.5f)))
                Text(slaveLabel, fontSize = 10.sp, color = slaveColor, fontWeight = FontWeight.Bold)
            }
        }

        if (!uiState.lastGestureResult?.category.isNullOrEmpty()) {
            Box(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .background(c.violetPrimary.copy(.2f))
                    .border(1.dp, c.violetLight.copy(.4f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(uiState.lastGestureResult?.category ?: "", fontSize = 11.sp, color = c.violetLight, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ── Flex Bar Chart ────────────────────────────────────────────────────────────
@Composable
private fun FlexBarChart(label: String, rawAdc: IntArray, maxValue: Int, baseColor: Color) {
    val c = LocalAppColors.current
    // Gunakan warna sedikit berbeda tiap jari
    val barColors = listOf(
        baseColor,
        c.violetPrimary,
        c.emeraldGreen,
        c.amberColor,
        c.roseRed
    )

    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rawAdc.forEachIndexed { i, adc ->
            val fraction = (adc.toFloat() / maxValue).coerceIn(0f, 1f)
            val barCol = if (i < barColors.size) barColors[i] else baseColor

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    FINGER_LABELS.getOrElse(i) { "F$i" },
                    fontSize = 11.sp, color = c.textSecondary,
                    modifier = Modifier.width(70.dp)
                )
                Box(
                    Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(9.dp))
                        .background(c.bg700)
                ) {
                    Box(
                        Modifier.fillMaxHeight()
                            .fillMaxWidth(fraction)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                Brush.horizontalGradient(listOf(baseColor.copy(.6f), barCol))
                            )
                    )
                }
                Text(
                    "$adc",
                    fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    color = barCol, modifier = Modifier.width(40.dp)
                )
            }
        }
    }
}

// ── Normalized bars ───────────────────────────────────────────────────────────
@Composable
private fun NormalizedFlexBars(normalized: FloatArray) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        normalized.forEachIndexed { i, v ->
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(8.dp))
                        .background(c.bg700),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .fillMaxHeight(v)
                            .background(
                                Brush.verticalGradient(listOf(c.cyanAccent, c.violetPrimary))
                            )
                    )
                }
                Text("%.2f".format(v), fontSize = 10.sp, color = c.cyanAccent, fontWeight = FontWeight.Bold)
                Text(
                    FINGER_LABELS.getOrElse(i) { "F$i" }.take(4),
                    fontSize = 9.sp, color = c.textMuted
                )
            }
        }
    }
}

// ── IMU value grid ────────────────────────────────────────────────────────────
@Composable
private fun ImuValueGrid(sensor: SensorData, isLeft: Boolean) {
    val c = LocalAppColors.current
    val axisLabels = listOf("X", "Y", "Z")
    val accel = if (isLeft) sensor.accelFloatsL else sensor.accelFloats
    val gyro = if (isLeft) sensor.gyroFloatsL else sensor.gyroFloats

    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Akselerometer (g)", fontSize = 11.sp, color = c.textMuted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            axisLabels.forEachIndexed { i, ax ->
                ImuChip(label = ax, value = "%.3f".format(accel[i]), color = c.cyanAccent)
            }
        }
        Text("Giroskop (°/s)", fontSize = 11.sp, color = c.textMuted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            axisLabels.forEachIndexed { i, ax ->
                ImuChip(label = ax, value = "%.1f".format(gyro[i]), color = c.violetLight)
            }
        }
    }
}

@Composable
private fun RowScope.ImuChip(label: String, value: String, color: Color) {
    val c = LocalAppColors.current
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
            .background(color.copy(.08f))
            .border(1.dp, color.copy(.25f), RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 10.sp, color = color.copy(.7f), fontWeight = FontWeight.Bold)
        Text(value, fontSize = 12.sp, color = color, fontWeight = FontWeight.Bold)
    }
}

// ── Battery Row ───────────────────────────────────────────────────────────────
@Composable
private fun BatteryRow(sensor: SensorData, batPct: Int) {
    val c = LocalAppColors.current
    val batColor = when {
        batPct > 50 -> c.emeraldGreen
        batPct > 20 -> c.amberColor
        else        -> c.roseRed
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Kanan (master)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Kanan (Master)", fontSize = 10.sp, color = c.textMuted)
            Text("Raw ADC: ${sensor.batteryRawR}", fontSize = 12.sp, color = c.textSecondary)
            val volt = (sensor.batteryRawR / 4095f) * 3.3f * 2.0f
            Text("%.2fV".format(volt), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = batColor)
            LinearProgressIndicator(
                progress = { batPct / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = batColor, trackColor = c.bg700
            )
            Text("$batPct%", fontSize = 10.sp, color = batColor, fontWeight = FontWeight.Bold)
        }
        // Kiri (slave)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Kiri (Slave)", fontSize = 10.sp, color = c.textMuted)
            Text("Raw ADC: ${sensor.batteryRawL}", fontSize = 12.sp, color = c.textSecondary)
            val voltL = (sensor.batteryRawL / 4095f) * 3.3f * 2.0f
            Text("%.2fV".format(voltL), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
        }
    }
}

// ── Calibration range table ───────────────────────────────────────────────────
@Composable
private fun CalibRangeTable(flexMin: FloatArray, flexMax: FloatArray) {
    val c = LocalAppColors.current
    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("Jari", fontSize = 10.sp, color = c.textMuted, modifier = Modifier.weight(1.5f))
            Text("Min", fontSize = 10.sp, color = c.cyanAccent, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text("Max", fontSize = 10.sp, color = c.violetLight, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text("Range", fontSize = 10.sp, color = c.emeraldGreen, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassBorder))
        FINGER_LABELS.forEachIndexed { i, name ->
            val mn = flexMin.getOrElse(i) { FlexCalibrator.DEFAULT_MIN[i] }
            val mx = flexMax.getOrElse(i) { FlexCalibrator.DEFAULT_MAX[i] }
            Row(Modifier.fillMaxWidth()) {
                Text(name, fontSize = 11.sp, color = c.textSecondary, modifier = Modifier.weight(1.5f))
                Text("${mn.toInt()}", fontSize = 11.sp, color = c.cyanAccent, modifier = Modifier.weight(1f))
                Text("${mx.toInt()}", fontSize = 11.sp, color = c.violetLight, modifier = Modifier.weight(1f))
                Text("${(mx - mn).toInt()}", fontSize = 11.sp, color = c.emeraldGreen, modifier = Modifier.weight(1f))
            }
        }
    }
}

// ── Card container ─────────────────────────────────────────────────────────────
@Composable
private fun SensorCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    statusLabel: String? = null,
    statusOk: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalAppColors.current
    Column(Modifier.padding(horizontal = 14.dp)) {
        Row(
            Modifier.padding(bottom = 6.dp, start = 2.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, null, tint = c.cyanAccent, modifier = Modifier.size(13.dp))
                Text(
                    title.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.Black,
                    color = c.cyanAccent, letterSpacing = 1.sp
                )
            }
            if (statusLabel != null) {
                val sColor = if (statusOk) c.emeraldGreen else c.amberColor
                Text(
                    statusLabel, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    color = sColor
                )
            }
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
