package com.smartgloveapp.service.ml

/**
 * FlexCalibrator — Kalibrasi flex sensor ADC ke normalized [0.0, 1.0].
 *
 * Prosedur kalibrasi 2-tahap:
 *  1. Tangan lurus → rekam 30 frame → rata-rata → flex_min[5]
 *  2. Kepalan tangan → rekam 30 frame → rata-rata → flex_max[5]
 *
 * Normalisasi:
 *  normalized[i] = (raw[i] - flexMin[i]) / (flexMax[i] - flexMin[i])
 *  lalu clamp ke [0.0, 1.0]
 *
 * Default values used if calibration not done.
 */
class FlexCalibrator(
    private val prefsKey: String = "glove_calibration"
) {
    companion object {
        const val CALIB_FRAMES = 30  // jumlah frame untuk rekam rata-rata

        // Default calibration values dari training data collection (per-hand calibrated)
        // Estas values dari calibration_values.json saat training gesture recognition
        val DEFAULT_MIN = floatArrayOf(1951f, 1749f, 1292f, 2728f, 3089f)  // LEFT hand
        val DEFAULT_MAX = floatArrayOf(3195f, 2830f, 2985f, 3836f, 4093f)  // LEFT hand

        // RIGHT hand defaults (untuk future use jika needed)
        val DEFAULT_MIN_RIGHT = floatArrayOf(2719f, 2845f, 2089f, 1272f, 1239f)
        val DEFAULT_MAX_RIGHT = floatArrayOf(3855f, 4095f, 3849f, 2271f, 1941f)
    }

    // ── State ──────────────────────────────────────────────────────────────
    var flexMin: FloatArray = DEFAULT_MIN.copyOf()
        private set
    var flexMax: FloatArray = DEFAULT_MAX.copyOf()
        private set

    // Buffer untuk akumulasi frame selama kalibrasi
    private val calibBuffer = mutableListOf<IntArray>()
    var isCalibrating: Boolean = false
        private set
    var calibPhase: CalibPhase = CalibPhase.NONE
        private set

    /** Progress 0..CALIB_FRAMES */
    val calibProgress: Int get() = calibBuffer.size

    enum class CalibPhase { NONE, MIN, MAX }

    // ── Calibration API ────────────────────────────────────────────────────

    /** Mulai rekam fase MIN (tangan lurus). Panggil sekali. */
    fun startCalibMin() {
        calibBuffer.clear()
        isCalibrating = true
        calibPhase = CalibPhase.MIN
    }

    /** Mulai rekam fase MAX (kepalan). Panggil setelah MIN selesai. */
    fun startCalibMax() {
        calibBuffer.clear()
        isCalibrating = true
        calibPhase = CalibPhase.MAX
    }

    /**
     * Push satu frame ADC ke buffer kalibrasi.
     * Kembalikan true saat kalibrasi selesai (30 frame terkumpul).
     * Panggil dari handleSensorFrame ketika isCalibrating == true.
     */
    fun pushCalibFrame(rawAdc: IntArray): Boolean {
        if (!isCalibrating || rawAdc.size < 5) return false
        calibBuffer.add(rawAdc.copyOf())
        if (calibBuffer.size >= CALIB_FRAMES) {
            finalizeCalib()
            return true
        }
        return false
    }

    /** Hitung rata-rata buffer dan simpan ke flexMin/flexMax */
    private fun finalizeCalib() {
        val avg = FloatArray(5) { i ->
            calibBuffer.map { it[i].toFloat() }.average().toFloat()
        }
        when (calibPhase) {
            CalibPhase.MIN -> flexMin = avg
            CalibPhase.MAX -> flexMax = avg
            CalibPhase.NONE -> Unit
        }
        calibBuffer.clear()
        isCalibrating = false
        calibPhase = CalibPhase.NONE
    }

    /** Batalkan kalibrasi yang sedang berjalan */
    fun cancelCalib() {
        calibBuffer.clear()
        isCalibrating = false
        calibPhase = CalibPhase.NONE
    }

    /** Set custom default values (untuk RIGHT hand atau custom calibration) */
    fun setDefaults(minValues: FloatArray, maxValues: FloatArray) {
        if (minValues.size == 5 && maxValues.size == 5) {
            flexMin = minValues.copyOf()
            flexMax = maxValues.copyOf()
        }
    }

    // ── Normalize ──────────────────────────────────────────────────────────

    /**
     * Normalisasi 5 nilai flex ADC ke [0.0, 1.0].
     * Gunakan setiap frame untuk input ke model.
     */
    fun normalize(rawAdc: IntArray): FloatArray {
        return FloatArray(5) { i ->
            val range = flexMax[i] - flexMin[i]
            if (range <= 0f) 0f
            else ((rawAdc[i].toFloat() - flexMin[i]) / range).coerceIn(0f, 1f)
        }
    }

    // ── Persistence ────────────────────────────────────────────────────────

    fun saveToPrefs(context: android.content.Context) {
        val prefs = context.getSharedPreferences(prefsKey, android.content.Context.MODE_PRIVATE)
        prefs.edit()
            .putString("flex_min", flexMin.joinToString(","))
            .putString("flex_max", flexMax.joinToString(","))
            .apply()
    }

    fun loadFromPrefs(context: android.content.Context) {
        val prefs = context.getSharedPreferences(prefsKey, android.content.Context.MODE_PRIVATE)
        prefs.getString("flex_min", null)?.split(",")?.mapNotNull { it.toFloatOrNull() }
            ?.toFloatArray()?.let { if (it.size == 5) flexMin = it }
        prefs.getString("flex_max", null)?.split(",")?.mapNotNull { it.toFloatOrNull() }
            ?.toFloatArray()?.let { if (it.size == 5) flexMax = it }
    }

    fun resetToDefault(context: android.content.Context) {
        flexMin = DEFAULT_MIN.copyOf()
        flexMax = DEFAULT_MAX.copyOf()
        val prefs = context.getSharedPreferences(prefsKey, android.content.Context.MODE_PRIVATE)
        prefs.edit().remove("flex_min").remove("flex_max").apply()
    }
}
