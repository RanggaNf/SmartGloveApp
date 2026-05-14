package com.smartgloveapp.data.model

/**
 * Hasil inferensi hierarki 2-level:
 *   1. Category classifier → ANGKA / HURUF / KATA / FRASA
 *   2. Gesture classifier (per kategori) → label spesifik
 */
data class GestureResult(
    val gesture: String,          // Label gesture (misal: "saya", "a", "1")
    val category: String,         // Kategori: "ANGKA" / "HURUF" / "KATA" / "FRASA"
    val confidence: Float,        // Confidence gesture classifier
    val categoryConfidence: Float,// Confidence category classifier
    val top5: List<Pair<String, Float>> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GestureResult) return false
        return gesture == other.gesture && timestamp == other.timestamp
    }
    override fun hashCode(): Int = 31 * gesture.hashCode() + timestamp.hashCode()
}
