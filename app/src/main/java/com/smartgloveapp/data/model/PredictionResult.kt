package com.smartgloveapp.data.model

/**
 * Hasil inferensi TFLite untuk satu window gesture.
 */
data class PredictionResult(
    val gesture: String,
    val confidence: Float,
    val allProbs: FloatArray,
    val top5: List<Pair<String, Float>>
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PredictionResult) return false
        return gesture == other.gesture && confidence == other.confidence
    }
    override fun hashCode(): Int = 31 * gesture.hashCode() + confidence.hashCode()
}
