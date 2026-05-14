package com.smartgloveapp.service.ml

import android.content.Context
import android.util.Log
import org.json.JSONObject
import kotlin.math.abs

private const val TAG = "GloveSensorPreprocessor"

/**
 * Preprocessor sensor SmartGlove (v4.1 — tidak ada perubahan logika).
 *
 * File ini tidak memerlukan perubahan untuk perbaikan v4.3.
 * Semua fix ada di GloveRealtimeEngine.kt.
 *
 * Bertindak sebagai Transformer Murni tanpa menampung buffer
 * (diurus GloveRealtimeEngine).
 *
 * Pipeline urutan WAJIB (harus sama di training & Android):
 *   1. flex raw ADC  → normalisasi 0–1  (dibagi 1023)
 *   2. gyro trim     → magnitude < gyroThreshold → 0.0
 *   3. StandardScaler (fit on train only, params dari scaler_params.json)
 *   4. Resample ke targetTimesteps (300)
 *   5. Masuk model TFLite [1, 300, 22]
 */
class GloveSensorPreprocessor(
    private val mean: FloatArray,
    private val std: FloatArray,
    private val gyroThreshold: Float = 1.2f,
    private val targetTimesteps: Int = 300
) {
    companion object {
        const val FEATURES = 22

        fun loadFromContext(context: Context): GloveSensorPreprocessor {
            return try {
                val json = JSONObject(
                    context.assets.open("scaler_params.json").bufferedReader().use { it.readText() }
                )
                val meanArr = json.getJSONArray("mean")
                val stdArr  = json.getJSONArray("std")
                val mean = FloatArray(FEATURES) { meanArr.getDouble(it).toFloat() }
                val std  = FloatArray(FEATURES) { stdArr.getDouble(it).toFloat() }
                val gyroThresh = json.optDouble("gyro_trim_threshold", 1.2).toFloat()
                val steps = json.optInt("n_timesteps", 300)

                GloveSensorPreprocessor(mean, std, gyroThresh, steps)
            } catch (e: Exception) {
                Log.e(TAG, "Gagal load scaler_params: ${e.message}", e)
                // Fallback default — std = 1 agar tidak divide by zero
                GloveSensorPreprocessor(FloatArray(FEATURES), FloatArray(FEATURES) { 1f })
            }
        }
    }

    /** Parsing JSON ESP32 dari format mentah → FloatArray siap pipeline */
    fun parseFrame(json: JSONObject): FloatArray {
        val frame = FloatArray(FEATURES)
        try {
            // Flex kiri — normalisasi 0–1 (raw ADC 0–1023)
            frame[0]  = json.optDouble("flex1_L", 0.0).toFloat() / 1023f
            frame[1]  = json.optDouble("flex2_L", 0.0).toFloat() / 1023f
            frame[2]  = json.optDouble("flex3_L", 0.0).toFloat() / 1023f
            frame[3]  = json.optDouble("flex4_L", 0.0).toFloat() / 1023f
            frame[4]  = json.optDouble("flex5_L", 0.0).toFloat() / 1023f

            // Acc kiri (tidak di-trim)
            frame[5]  = json.optDouble("accX_L", 0.0).toFloat()
            frame[6]  = json.optDouble("accY_L", 0.0).toFloat()
            frame[7]  = json.optDouble("accZ_L", 0.0).toFloat()

            // Gyro kiri — TRIM (Noise MPU6050 handler)
            frame[8]  = gyroTrim(json.optDouble("gyroX_L", 0.0).toFloat())
            frame[9]  = gyroTrim(json.optDouble("gyroY_L", 0.0).toFloat())
            frame[10] = gyroTrim(json.optDouble("gyroZ_L", 0.0).toFloat())

            // Flex kanan — normalisasi 0–1
            frame[11] = json.optDouble("flex1_R", 0.0).toFloat() / 1023f
            frame[12] = json.optDouble("flex2_R", 0.0).toFloat() / 1023f
            frame[13] = json.optDouble("flex3_R", 0.0).toFloat() / 1023f
            frame[14] = json.optDouble("flex4_R", 0.0).toFloat() / 1023f
            frame[15] = json.optDouble("flex5_R", 0.0).toFloat() / 1023f

            // Acc kanan
            frame[16] = json.optDouble("accX_R", 0.0).toFloat()
            frame[17] = json.optDouble("accY_R", 0.0).toFloat()
            frame[18] = json.optDouble("accZ_R", 0.0).toFloat()

            // Gyro kanan — TRIM
            frame[19] = gyroTrim(json.optDouble("gyroX_R", 0.0).toFloat())
            frame[20] = gyroTrim(json.optDouble("gyroY_R", 0.0).toFloat())
            frame[21] = gyroTrim(json.optDouble("gyroZ_R", 0.0).toFloat())
        } catch (e: Exception) {
            Log.e(TAG, "Parsing error: ${e.message}")
        }
        return frame
    }

    /** Pipeline data dari FloatArray yang sudah di-parse */
    fun processArray(frameWithFlexNorm: FloatArray): FloatArray {
        val frame = frameWithFlexNorm.copyOf()
        // Gyro kiri — TRIM
        frame[8]  = gyroTrim(frame[8])
        frame[9]  = gyroTrim(frame[9])
        frame[10] = gyroTrim(frame[10])
        // Gyro kanan — TRIM
        frame[19] = gyroTrim(frame[19])
        frame[20] = gyroTrim(frame[20])
        frame[21] = gyroTrim(frame[21])
        return frame
    }

    private fun gyroTrim(value: Float): Float =
        if (abs(value) < gyroThreshold) 0.0f else value

    private fun resample(frames: List<FloatArray>): Array<FloatArray> {
        val srcLen = frames.size
        if (srcLen == 0) return Array(targetTimesteps) { FloatArray(FEATURES) }

        return Array(targetTimesteps) { t ->
            val srcIdx = (t.toFloat() / targetTimesteps * srcLen)
                .toInt().coerceIn(0, srcLen - 1)
            frames[srcIdx].copyOf()
        }
    }

    private fun applyScaler(frames: Array<FloatArray>): Array<FloatArray> {
        return Array(frames.size) { t ->
            FloatArray(FEATURES) { f ->
                val s = if (std[f] > 1e-8f) std[f] else 1.0f
                (frames[t][f] - mean[f]) / s
            }
        }
    }

    /**
     * Pipeline lengkap: Resample → StandardScale → Return [1][300][22]
     * Urutan ini WAJIB konsisten dengan urutan training di notebook.
     */
    fun prepareInput(frames: List<FloatArray>): Array<Array<FloatArray>> {
        val resampled = resample(frames)
        val scaled    = applyScaler(resampled)
        return arrayOf(scaled)
    }
}