package com.smartgloveapp.data.model

/**
 * Data sensor dari ESP32 Master — DUAL GLOVE (kanan + kiri).
 *
 * Format UDP dari GloveMaster.ino:
 * DATA|F:<flex_L>|A:<accel_L>|G:<gyro_L>|F:<flex_R>|A:<accel_R>|G:<gyro_R>|BAT:...
 *
 * PENTING DATA FLOW:
 * 1. FLEX:
 *    - Dikirim ESP32 sebagai RAW ADC (0-4095)
 *    - Di Android: dinormalisasi (0..1) via FlexCalibrator
 *
 * 2. ACCEL & GYRO:
 *    - Dikirim ESP32 SUDAH dalam satuan: g (accel) dan deg/s (gyro)
 *    - Di Android: LANGSUNG PAKAI, JANGAN dinormalisasi lagi!
 *    - GloveSensorPreprocessor akan apply mean/scale dari training
 *
 * flexRaw[0..4]  : Raw ADC kanan (R=MASTER), 0-4095
 * flexRaw[5..9]  : Raw ADC kiri (L=SLAVE), 0-4095
 * accelFloats[3] : Akselerometer kanan (R) dalam g (dari ESP32 raw/16384)
 * gyroFloats[3]  : Giroskop kanan (R) dalam deg/s (dari ESP32 raw/131)
 * accelFloatsL[3] : Akselerometer kiri (L) dalam g (dari ESP32 raw/16384)
 * gyroFloatsL[3]  : Giroskop kiri (L) dalam deg/s (dari ESP32 raw/131)
 */
data class SensorData(
    val flexRaw: IntArray      = IntArray(10),   // [0-4]=kanan, [5-9]=kiri
    val accelFloats: FloatArray = FloatArray(3),  // g (kanan, sudah dikonversi ESP32)
    val gyroFloats: FloatArray  = FloatArray(3),  // deg/s (kanan, sudah dikonversi ESP32)
    val accelFloatsL: FloatArray = FloatArray(3), // g (kiri, sudah dikonversi ESP32)
    val gyroFloatsL: FloatArray  = FloatArray(3), // deg/s (kiri, sudah dikonversi ESP32)
    val accelRaw: IntArray      = IntArray(3),    // raw int16 backward compat (kanan)
    val gyroRaw: IntArray       = IntArray(3),    // raw int16 backward compat (kanan)
    val battery: Float          = 0f,             // tegangan volt kanan
    val batteryRawR: Int        = 0,              // raw ADC baterai kanan (0-4095)
    val batteryRawL: Int        = 0,              // raw ADC baterai kiri (0-4095)
    val slaveConnected: Boolean = false,          // flag slave terhubung
    val timestamp: Long         = System.currentTimeMillis()
) {
    /** Flex kanan saja [0..4] */
    val flexRight: IntArray get() = flexRaw.copyOfRange(0, 5)

    /** Flex kiri saja [5..9] */
    val flexLeft: IntArray get() = flexRaw.copyOfRange(5, 10)

    /**
     * Bangun 22-dim frame setelah kalibrasi/konversi.
     *
     * Layout SESUAI TRAINING (dari data_collection.py CSV):
     *   [0-4]   flex_L normalized (0..1) — HANYA flex yang dinormalisasi!
     *   [5-7]   accel_L dalam g — LANGSUNG PAKAI (sudah dalam satuan yang benar dari ESP32)
     *   [8-10]  gyro_L dalam deg/s — LANGSUNG PAKAI (sudah dalam satuan yang benar dari ESP32)
     *   [11-15] flex_R normalized (0..1) — HANYA flex yang dinormalisasi!
     *   [16-18] accel_R dalam g — LANGSUNG PAKAI
     *   [19-21] gyro_R dalam deg/s — LANGSUNG PAKAI
     *
     * PENTING:
     * - HANYA FLEX yang dinormalisasi (0-4095 ADC → 0..1)
     * - Accel & Gyro TIDAK dinormalisasi (sudah dalam g dan deg/s dari ESP32)
     * - GloveSensorPreprocessor akan apply mean/scale untuk semua 22, jadi data MUST sesuai training
     *
     * @param normalizedFlexLeft FloatArray(5) flex kiri normalized (0..1)
     * @param normalizedFlexRight FloatArray(5) flex kanan normalized (0..1)
     */
    fun toFrame22(normalizedFlexLeft: FloatArray, normalizedFlexRight: FloatArray): FloatArray {
        val frame = FloatArray(22)
        var idx = 0

        // Flex kiri normalized (0..1) [0-4]
        for (i in 0..4) frame[idx++] = normalizedFlexLeft[i]

        // Accel kiri dalam g [5-7] — LANGSUNG PAKAI, sudah dari ESP32
        for (i in 0..2) frame[idx++] = accelFloatsL[i]

        // Gyro kiri dalam deg/s [8-10] — LANGSUNG PAKAI, sudah dari ESP32
        for (i in 0..2) frame[idx++] = gyroFloatsL[i]

        // Flex kanan normalized (0..1) [11-15]
        for (i in 0..4) frame[idx++] = normalizedFlexRight[i]

        // Accel kanan dalam g [16-18] — LANGSUNG PAKAI
        for (i in 0..2) frame[idx++] = accelFloats[i]

        // Gyro kanan dalam deg/s [19-21] — LANGSUNG PAKAI
        for (i in 0..2) frame[idx++] = gyroFloats[i]

        return frame
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SensorData) return false
        return timestamp == other.timestamp
    }

    override fun hashCode(): Int = timestamp.hashCode()
}
