package com.smartgloveapp.service.ml

import android.content.Context
import android.util.Log
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

private const val TAG = "GestureRecognitionSvc"

/**
 * Service pembuat mesin Machine Learning (v4.1).
 * Menginisialisasi interpreter TFLite, memuat metadata, dan membangun [GloveRealtimeEngine].
 */
class GestureRecognitionService(private val context: Context) {

    companion object {
        const val MODEL_FILENAME      = "smartglove_model_f32.tflite"
        const val LABEL_MAP_FILENAME  = "label_map.json"
    }

    private var interpreter: Interpreter? = null
    private val labelMap      = mutableMapOf<Int, String>()
    private var isInitialized = false
    private var rilisIndex    = -1

    init {
        loadModel()
        loadLabelMap()
        loadRilisIndex()
    }

    private fun loadModel() {
        try {
            val fd = context.assets.openFd(MODEL_FILENAME)
            val modelBuffer = FileInputStream(fd.fileDescriptor).channel
                .map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            
            interpreter = Interpreter(
                modelBuffer,
                Interpreter.Options().apply {
                    numThreads = 4
                    setUseXNNPACK(true)
                }
            )
            isInitialized = true
            Log.i(TAG, "✓ TFLite Model loaded")
        } catch (e: Exception) {
            Log.e(TAG, "✗ Failed to load TFLite: ${e.message}", e)
            isInitialized = false
        }
    }

    private fun loadLabelMap() {
        try {
            val json = JSONObject(context.assets.open(LABEL_MAP_FILENAME).bufferedReader().use { it.readText() })
            for (key in json.keys()) labelMap[key.toInt()] = json.getString(key)
            Log.i(TAG, "✓ Label map loaded: ${labelMap.size} classes")
        } catch (e: Exception) {
            Log.e(TAG, "✗ Failed to load label map: ${e.message}", e)
        }
    }
    
    private fun loadRilisIndex() {
        try {
            val json = JSONObject(context.assets.open("scaler_params.json").bufferedReader().use { it.readText() })
            rilisIndex = json.optInt("rilis_label_index", -1)
            Log.i(TAG, "✓ Rilis Index loaded: $rilisIndex")
        } catch (e: Exception) {
            Log.e(TAG, "✗ Failed to load metadata rilis: ${e.message}")
        }
    }

    fun isReady(): Boolean = isInitialized && interpreter != null && rilisIndex != -1

    /**
     * Membangun Engine Real-time baru menggunakan arsitektur Per-Frame Accumulation (v4.1).
     * @param gestureSensitivity 0-100: 0=ketat (confidence tinggi), 100=santai (confidence rendah), default 50
     * @param gestureStreakSensitivity 0-100: 0=ketat (6 streak), 100=santai (1 streak), default 50
     * @param gestureVoteSensitivity 0-100: 0=ketat (5 votes), 100=santai (1 vote), default 50
     */
    fun createEngine(
        onWordEmit: (word: String, confidence: Float, voteCount: Int) -> Unit,
        onLiveUpdate: ((label: String, conf: Float) -> Unit)? = null,
        gestureSensitivity: Int = 50,
        gestureStreakSensitivity: Int = 50,
        gestureVoteSensitivity: Int = 50
    ): GloveRealtimeEngine? {
        if (!isReady()) return null
        
        val preprocessor = GloveSensorPreprocessor.loadFromContext(context)
        return GloveRealtimeEngine(
            preprocessor = preprocessor,
            interpreter  = interpreter!!,
            labelMap     = labelMap,
            rilisIndex   = rilisIndex,
            onWordEmit   = onWordEmit,
            onLiveUpdate = onLiveUpdate,
            gestureSensitivity = gestureSensitivity,
            gestureStreakSensitivity = gestureStreakSensitivity,
            gestureVoteSensitivity = gestureVoteSensitivity
        )
    }

    fun close() {
        interpreter?.close()
        interpreter = null
        Log.i(TAG, "Model released")
    }
}
