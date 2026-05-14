package com.smartgloveapp.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.Preferences
import com.smartgloveapp.data.model.SensorData
import com.smartgloveapp.data.repository.TranscriptionRepository
import com.smartgloveapp.data.local.entity.Transcription
import com.smartgloveapp.service.NoiseDetectionService
import com.smartgloveapp.service.SpeechRecognitionListener
import com.smartgloveapp.service.SpeechRecognitionResult
import com.smartgloveapp.service.SpeechRecognitionService
import com.smartgloveapp.service.TextToSpeechManager
import com.smartgloveapp.service.TtsStatus
import com.smartgloveapp.service.WifiSensorServer
import com.smartgloveapp.service.GroqAiService
import com.smartgloveapp.service.ml.FlexCalibrator
import com.smartgloveapp.service.ml.GestureRecognitionService
import com.smartgloveapp.service.ml.GloveSensorPreprocessor
import com.smartgloveapp.data.model.GestureResult
import com.smartgloveapp.data.model.PredictionResult
import com.smartgloveapp.util.PermissionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import com.smartgloveapp.service.ml.GloveRealtimeEngine
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "SmartGloveVM"

/**
 * Single instance of DataStore for the whole application to avoid IllegalStateException.
 */
val Context.dataStoreInstance by preferencesDataStore(name = "smartglove_settings")

// ── Konstanta logika kata & TTS ──────────────────────────────────────────────
private const val MIN_LETTERS_FOR_WORD  = 1       // min huruf agar terbentuk kata (langsung flush meski 1 huruf)
private const val MIN_WORDS_TO_SPEAK    = 2       // min kata sebelum TTS otomatis
// FIX v4.3.7: Adaptive delay per jumlah kata (bukan fixed 8s stuck)
// 1 kata: 30s (tunggu lama buat kata tambahan), 2 kata: 6s, 3+ kata: 4s
private const val ONE_WORD_DELAY_MS     = 30000L  // tunggu 30 detik untuk 1 kata saja (menunggu kata tambahan!)
private const val TWO_WORD_DELAY_MS     = 20000L   // tunggu 6 detik untuk 2 kata
private const val THREE_PLUS_DELAY_MS   = 10000L   // tunggu 4 detik untuk 3+ kata
private const val PHRASE_FINALIZE_DELAY = 500L    // 0.5 detik langsung setelah frasa
private const val LETTER_FLUSH_DELAY    = 1000L   // 1 detik tunggu huruf berikutnya
private const val GESTURE_ACTIVITY_THRESHOLD = 0.15f  // confidence min untuk dianggap ada gerakan incoming
// FIX v4.3.7: Batasi total extension time agar tidak stuck selamanya
private const val MAX_EXTENSION_TOTAL_MS = 8000L  // maksimal 8 detik total extension dari base delay (naikkan juga)

// ═══════════════════════════════════════════════════════════════
// CALIBRATION STATE
// ═══════════════════════════════════════════════════════════════
enum class CalibrationStep { NONE, MIN, MAX }

// ═══════════════════════════════════════════════════════════════
// UI STATE
// ═══════════════════════════════════════════════════════════════
data class SmartGloveUiState(
    val status: SystemStatus = SystemStatus.IDLE,
    val rawText: String = "Sistem Siap",
    val aiText: String = "",
    // Battery
    val batteryLevel: Int = 100,
    val battery: Float = 0f,
    // Connection
    val isConnected: Boolean = false,
    val wifiServerRunning: Boolean = false,
    val esp32Connected: Boolean = false,
    val esp32IpAddress: String = "",
    val lastSensorTimeMs: Long = 0L,
    // Sensor raw
    val latestSensor: SensorData? = null,
    val rawFlexAdc: IntArray = IntArray(5),
    val rawFlexAdcL: IntArray = IntArray(5),
    val normalizedFlex: FloatArray = FloatArray(5),
    val normalizedFlexL: FloatArray = FloatArray(5),
    val slaveConnected: Boolean = false,
    // Speech
    val speechText: String = "",
    val isSpeechRecording: Boolean = false,
    val soundLevel: Int = 0,
    val isNoiseDetectionActive: Boolean = true,
    // History
    val transcriptionHistory: List<Transcription> = emptyList(),
    val noiseThreshold: Int = 65,
    val isSpeechModeActive: Boolean = false,
    // TTS
    val isTtsEnabled: Boolean = true,
    val ttsReady: Boolean = false,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    // Calibration
    val isCalibrating: Boolean = false,
    val calibrationStep: CalibrationStep = CalibrationStep.NONE,
    val calibrationProgress: Int = 0,
    val calibFlexMin: FloatArray = FlexCalibrator.DEFAULT_MIN.copyOf(),
    val calibFlexMax: FloatArray = FlexCalibrator.DEFAULT_MAX.copyOf(),
    val calibFlexMinL: FloatArray = FlexCalibrator.DEFAULT_MIN.copyOf(),
    val calibFlexMaxL: FloatArray = FlexCalibrator.DEFAULT_MAX.copyOf(),
    // ─── Gesture Recognition ─────────────────────────────────────
    val currentGesture: String = "",          // Gestur terakhir terdeteksi
    val gestureConfidence: Float = 0.0f,      // Confidence 0..1
    val isGestureBuffering: Boolean = false,  // Preprocessor sedang aktif
    val segmenterBufferSize: Int = 0,         // Frame buffer saat ini
    val gestureBufferProgress: Float = 0f,   // 0..1 progress mengisi buffer
    val classifierReady: Boolean = false,
    val accumulatedWords: List<String> = emptyList(), // Kata-kata sesi TULI aktif
    val rawSentence: String = "",             // Live preview kata terkumpul
    val lastGestureResult: GestureResult? = null,
    val isGestureRecognitionReady: Boolean = false,
    // ─── Bubble signal (1 sesi TULI = 1 bubble) ──────────────────
    // Saat non-null, DashboardScreen akan push ke chat lalu clearPendingDeafBubble()
    val pendingDeafBubble: String? = null
)

enum class SystemStatus {
    IDLE, RECEIVING, SPEAKING, SPEECH_RECORDING
}

class SmartGloveViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SmartGloveUiState())
    val uiState: StateFlow<SmartGloveUiState> = _uiState.asStateFlow()

    private val context: Context = application.applicationContext
    private val transcriptionRepository = TranscriptionRepository(context)
    private val permissionManager       = PermissionManager(context)
    private val noiseDetectionService   = NoiseDetectionService()
    private val speechRecognitionService= SpeechRecognitionService(context)
    private val ttsManager              = TextToSpeechManager(context)
    private val gestureRecognitionService = GestureRecognitionService(context)
    private var preprocessor: GloveSensorPreprocessor? = null
    private var realtimeEngine: GloveRealtimeEngine?   = null
    private val inferenceThread = Executors.newSingleThreadExecutor()

    private val flexCalibratorLeft  = FlexCalibrator("glove_calib_left")
    private val flexCalibratorRight = FlexCalibrator("glove_calib_right")

    private var ttsSpeed = "normal"
    private var ttsPitch = "normal"
    private var gestureSensitivity = 50                // 0-100, default 50
    private var gestureStreakSensitivity = 50          // 0-100, default 50
    private var gestureVoteSensitivity = 50            // 0-100, default 50

    private val wifiSensorServer = WifiSensorServer(
        port               = 8080,
        onFrame            = { data -> handleSensorFrame(data) },
        onClientConnected  = { ip ->
            _uiState.update { it.copy(esp32Connected = true, esp32IpAddress = ip) }
        },
        onClientDisconnected = {
            _uiState.update { it.copy(esp32Connected = false, esp32IpAddress = "") }
        },
        onServerStatus     = { running ->
            _uiState.update { it.copy(wifiServerRunning = running) }
        }
    )

    private var isGestureSystemRunning = false
    private var lastFrameMs = 0L
    private var lastUiUpdateMs = 0L
    private var frameCount = 0L
    private val isInferencing = AtomicBoolean(false)
    private var lastSpokenGesture = ""
    private var autoFinalizeJob: Job? = null
    private val letterBuffer   = mutableListOf<String>()  // huruf pending (spell-out nama)
    private var letterFlushJob: Job? = null

    init {
        flexCalibratorRight.setDefaults(
            FlexCalibrator.DEFAULT_MIN_RIGHT,
            FlexCalibrator.DEFAULT_MAX_RIGHT
        )
        flexCalibratorLeft.loadFromPrefs(context)
        flexCalibratorRight.loadFromPrefs(context)
        _uiState.update {
            it.copy(
                calibFlexMin  = flexCalibratorRight.flexMin.copyOf(),
                calibFlexMax  = flexCalibratorRight.flexMax.copyOf(),
                calibFlexMinL = flexCalibratorLeft.flexMin.copyOf(),
                calibFlexMaxL = flexCalibratorLeft.flexMax.copyOf()
            )
        }

        setupNoiseDetection()
        setupSpeechRecognition()
        loadTranscriptionHistory()
        observeTtsStatus()
        loadGestureSensitivitySetting()
        initializeGestureRecognition()

        wifiSensorServer.start(viewModelScope)

        // Watchdog: disconnect jika tidak ada frame selama 3 detik
        viewModelScope.launch {
            while (true) {
                delay(1000)
                val now = System.currentTimeMillis()
                if (lastFrameMs > 0 && now - lastFrameMs > 3000) {
                    if (_uiState.value.esp32Connected) {
                        _uiState.update { it.copy(esp32Connected = false) }
                    }
                }
            }
        }
    }

    // ─── TTS ─────────────────────────────────────────────────────

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsManager.status.collectLatest { status ->
                _uiState.update {
                    it.copy(ttsStatus = status, ttsReady = status == TtsStatus.READY || status == TtsStatus.SPEAKING)
                }
            }
        }
    }

    // ─── Sensor Frame Handler ─────────────────────────────────────

    private fun handleSensorFrame(data: SensorData) {
        lastFrameMs = System.currentTimeMillis()

        val flexRight = data.flexRight
        val flexLeft  = data.flexLeft

        // Kalibrasi sedang berjalan → proses frame kalibrasi saja
        if (flexCalibratorLeft.isCalibrating || flexCalibratorRight.isCalibrating) {
            val doneLeft  = flexCalibratorLeft.pushCalibFrame(flexLeft)
            val doneRight = flexCalibratorRight.pushCalibFrame(flexRight)
            val done = doneLeft && doneRight

            _uiState.update { state ->
                state.copy(
                    calibrationProgress = flexCalibratorRight.calibProgress,
                    isCalibrating       = !done,
                    calibrationStep     = if (done) CalibrationStep.NONE else state.calibrationStep
                )
            }
            if (done) {
                flexCalibratorLeft.saveToPrefs(context)
                flexCalibratorRight.saveToPrefs(context)
                _uiState.update {
                    it.copy(
                        calibFlexMin  = flexCalibratorRight.flexMin.copyOf(),
                        calibFlexMax  = flexCalibratorRight.flexMax.copyOf(),
                        calibFlexMinL = flexCalibratorLeft.flexMin.copyOf(),
                        calibFlexMaxL = flexCalibratorLeft.flexMax.copyOf()
                    )
                }
            }
            val normL = flexCalibratorLeft.normalize(flexLeft)
            val normR = flexCalibratorRight.normalize(flexRight)
            _uiState.update {
                it.copy(
                    rawFlexAdc      = flexRight.copyOf(),
                    rawFlexAdcL     = flexLeft.copyOf(),
                    normalizedFlex  = normR,
                    normalizedFlexL = normL,
                    slaveConnected  = data.slaveConnected
                )
            }
            return
        }

        val normFlexLeft  = flexCalibratorLeft.normalize(flexLeft)
        val normFlexRight = flexCalibratorRight.normalize(flexRight)

        val batVolt = if (data.batteryRawR > 10) (data.batteryRawR / 4095f) * 3.3f * 2.0f else data.battery
        val batPct  = ((batVolt - 3.0f) / 1.2f * 100).coerceIn(0f, 100f).toInt()

        val now = System.currentTimeMillis()
        if (now - lastUiUpdateMs > 50L) { // Throttle UI State update ke 20 FPS
            lastUiUpdateMs = now
            _uiState.update {
                it.copy(
                    esp32Connected   = true,
                    lastSensorTimeMs = data.timestamp,
                    latestSensor     = data,
                    rawFlexAdc       = flexRight.copyOf(),
                    rawFlexAdcL      = flexLeft.copyOf(),
                    normalizedFlex   = normFlexRight.copyOf(),
                    normalizedFlexL  = normFlexLeft.copyOf(),
                    slaveConnected   = data.slaveConnected,
                    battery          = batVolt,
                    batteryLevel     = batPct
                )
            }
        }

        if (frameCount++ % 30 == 0L) {
            Log.d(TAG, "📊 Frame #$frameCount norm: R=[%.2f,%.2f,%.2f...] L=[%.2f,%.2f,%.2f...]".format(
                normFlexRight.getOrNull(0) ?: 0f, normFlexRight.getOrNull(1) ?: 0f, normFlexRight.getOrNull(2) ?: 0f,
                normFlexLeft.getOrNull(0)  ?: 0f, normFlexLeft.getOrNull(1)  ?: 0f, normFlexLeft.getOrNull(2)  ?: 0f
            ))
        }

        // Pipeline gesture — aktif hanya saat sistem running (preprocessor urus state-nya sendiri)
        if (isGestureSystemRunning) {
            processGestureFrame(data, normFlexLeft, normFlexRight)
        }
    }

    // ─── Continuous Pipeline Variables ───────────────────────────
    // Dihandle internal oleh engine, ViewModel tidak butuh history

    // ─── Gesture Pipeline ────────────────────────────────────────

    private fun processGestureFrame(
        rawData: SensorData,
        normFlexLeft: FloatArray,
        normFlexRight: FloatArray
    ) {
        val engine = realtimeEngine ?: return
        val pProc  = preprocessor ?: return

        // 1. Array-fy
        val frame22 = rawData.toFrame22(normFlexLeft, normFlexRight)

        // 2. Terapkan pre-proses Gyro Trim
        val processedFrame = pProc.processArray(frame22)

        // 3. PUSH ke Buffer Engine di Main/BLE Thread (Sangat Cepat, O(1), memastikan time-series utuh)
        engine.pushFrame(processedFrame)

        // 4. ✅ ONLY RUN INFERENCE IN TULI MODE (isGestureBuffering = true)
        // Jangan jalankan model saat mendengarkan audio (DENGAR mode)
        // Ini mencegah interferensi selama percakapan normal
        if (!_uiState.value.isGestureBuffering) {
            return
        }

        // 5. Submit Task Inferensi secara Aman (Drop/Lewati jika thread sebelumnya masih memproses)
        // Ini memastikan Delay real-time adalah 0 Detik (Anti-Lag Antrean)
        if (engine.isReadyForInference() && isInferencing.compareAndSet(false, true)) {
            inferenceThread.submit {
                try {
                    engine.runInferenceTask()
                } finally {
                    isInferencing.set(false)
                }
            }
        }
    }

    private fun handleWordEmitted(newWord: String, conf: Float, votes: Int) {
        Log.i(TAG, "✓ Kata Ter-Emit: '$newWord' (Conf: ${(conf*100).toInt()}%, Votes: $votes)")
        val isPhrase = newWord.contains("_")
        val isLetter = newWord.length == 1 && newWord[0].isLetter()

        when {
            // ── FRASA: emit segera tanpa menunggu jumlah kata ─────────────
            isPhrase -> {
                letterFlushJob?.cancel()
                flushLetterBuffer()
                addWordToAccumulated(newWord, conf)
                Log.i(TAG, "⭐ Frasa: '${newWord.replace("_", " ")}' — finalisasi cepat")
                scheduleAutoFinalize(PHRASE_FINALIZE_DELAY)
            }
            // ── HURUF TUNGGAL: kumpulkan di letterBuffer ───────────────────
            isLetter -> {
                letterFlushJob?.cancel()
                letterBuffer.add(newWord.uppercase())
                Log.i(TAG, "🔡 Letter buffer: $letterBuffer")
                updateRawSentencePreview()
                // Flush otomatis jika tidak ada huruf baru selama LETTER_FLUSH_DELAY
                letterFlushJob = viewModelScope.launch {
                    delay(LETTER_FLUSH_DELAY)
                    val flushed = flushLetterBuffer()
                    if (flushed) scheduleAutoFinalize()
                }
            }
            // ── KATA BIASA: flush huruf tertunda, lalu tambahkan kata ──────
            else -> {
                letterFlushJob?.cancel()
                flushLetterBuffer()
                addWordToAccumulated(newWord, conf)
                scheduleAutoFinalize()
            }
        }
    }

    /** Tambahkan kata ke accumulatedWords dan perbarui UI state. */
    private fun addWordToAccumulated(word: String, conf: Float = 0f) {
        val current = _uiState.value.accumulatedWords
        if (word == current.lastOrNull()) return  // skip duplikat
        val updated   = current + word
        val display   = updated.joinToString(" ") { it.replace("_", " ") }
        val dummyTop5 = realtimeEngine?.getVoteSnapshot()
            ?.map { Pair(it.first, it.second.toFloat() / 100f) } ?: emptyList()
        _uiState.update {
            it.copy(
                currentGesture    = word,
                gestureConfidence = conf,
                accumulatedWords  = updated,
                rawSentence       = display,
                aiText            = "${word.replace("_", " ")} (${(conf * 100).toInt()}%)",
                lastGestureResult = GestureResult(
                    gesture            = word,
                    category           = inferCategory(word),
                    confidence         = conf,
                    categoryConfidence = conf,
                    top5               = dummyTop5
                )
            )
        }
    }

    /**
     * Gabungkan huruf di letterBuffer → satu kata.
     * Hanya flush jika >= MIN_LETTERS_FOR_WORD. Return true jika ada kata ditambahkan.
     * Contoh: [R,A,N,G,G,A] → "Rangga"
     */
    private fun flushLetterBuffer(): Boolean {
        if (letterBuffer.isEmpty()) return false
        if (letterBuffer.size < MIN_LETTERS_FOR_WORD) {
            Log.d(TAG, "🗑 Letter buffer dibuang (${letterBuffer.size} < $MIN_LETTERS_FOR_WORD): $letterBuffer")
            letterBuffer.clear()
            return false
        }
        val raw    = letterBuffer.joinToString("")
        val joined = raw[0].uppercaseChar() + raw.substring(1).lowercase()
        letterBuffer.clear()
        Log.i(TAG, "🔡 Letter → '$joined'")
        addWordToAccumulated(joined)
        return true
    }

    /** Tampilkan preview rawSentence + huruf tertunda dalam kurung siku. */
    private fun updateRawSentencePreview() {
        val words   = _uiState.value.accumulatedWords
        val preview = if (letterBuffer.isNotEmpty()) " [${letterBuffer.joinToString("")}]" else ""
        _uiState.update {
            it.copy(rawSentence = words.joinToString(" ") { it.replace("_", " ") } + preview)
        }
    }

    /**
     * Jadwalkan auto-finalize dengan delay ADAPTIF per jumlah kata (v4.3.6)
     * FIX: Versi lama stuck di 8 detik untuk 1 kata dan terus extend tanpa batas.
     * 
     * NEW BEHAVIOR (adaptif):
     * - Frasa (mengandung "_")  → 0.5 detik (emit langsung)
     * - 3+ kata                 → 2 detik (kalimat panjang, emit cepat)
     * - 2 kata                  → 4 detik (kalimat pendek, tunggu reasonably)
     * - 1 kata                  → 8 detik (single word, kasih banyak waktu untuk kata kedua)
     * 
     * Extension (DENGAN BATAS MAKSIMAL 4 detik total):
     * - Jika ada gesture activity → extend 600ms (tapi tidak boleh melebihi max)
     * - Jika 1 kata dan no activity → extend 600ms untuk patient waiting
     * 
     * Total timeout maksimal:
     * - 1 kata: 8s + max 4s extension = 12 detik max (bukan unlimited seperti dulu)
     * - 2 kata: 4s + max 4s extension = 8 detik max
     * - 3+ kata: 2s + max 4s extension = 6 detik max
     */
    private fun scheduleAutoFinalize(delayMs: Long? = null) {
        autoFinalizeJob?.cancel()
        val words      = _uiState.value.accumulatedWords
        val hasPhrase  = words.any { it.contains("_") }
        val wordCount  = words.size
        
        val baseDelay = delayMs ?: when {
            hasPhrase   -> PHRASE_FINALIZE_DELAY
            wordCount >= 3 -> THREE_PLUS_DELAY_MS    // 3+ kata: 2 detik
            wordCount == 2 -> TWO_WORD_DELAY_MS      // 2 kata: 4 detik
            else        -> ONE_WORD_DELAY_MS         // 1 kata: 8 detik
        }
        
        autoFinalizeJob = viewModelScope.launch {
            var elapsedMs = 0L
            var extensionUsedMs = 0L  // track berapa banyak extension sudah dipakai
            val step = 200L  // check gesture activity setiap 200ms
            var consecutiveInactiveChecks = 0
            
            while (elapsedMs < baseDelay && isGestureSystemRunning) {
                delay(step)
                elapsedMs += step
                
                // Check: masih ada gesture activity (vote/prediction masuk)?
                val voteSnapshot = realtimeEngine?.getVoteSnapshot() ?: emptyList()
                val hasActivity = voteSnapshot.isNotEmpty()
                val currentWords = _uiState.value.accumulatedWords.size
                
                // FIX v4.3.6: Smart extension dengan batas maksimal (tidak unlimited)
                if (hasActivity && currentWords < 4) {
                    // Ada activity detected → extend 600ms (tapi cek batas maksimal)
                    if (extensionUsedMs < MAX_EXTENSION_TOTAL_MS) {
                        val extraTime = 600L
                        Log.d(TAG, "🔄 Activity detected (${currentWords} word/s)! Extending ${extraTime}ms (used: ${extensionUsedMs}/${MAX_EXTENSION_TOTAL_MS})")
                        elapsedMs = baseDelay - extraTime
                        extensionUsedMs += extraTime
                        consecutiveInactiveChecks = 0
                    } else {
                        Log.d(TAG, "🛑 Extension limit reached (${MAX_EXTENSION_TOTAL_MS}ms used)")
                    }
                } else {
                    consecutiveInactiveChecks++
                    // Toleransi: jika hanya 1 kata tanpa activity, beri kesempatan untuk kata kedua
                    if (consecutiveInactiveChecks >= 3 && currentWords == 1 && extensionUsedMs < MAX_EXTENSION_TOTAL_MS) {
                        consecutiveInactiveChecks = 0
                        val extraTime = 600L
                        Log.d(TAG, "⏳ Waiting for 2nd word (1 word mode)... extending ${extraTime}ms")
                        elapsedMs = baseDelay - extraTime
                        extensionUsedMs += extraTime
                    }
                }
            }
            
            if (!isGestureSystemRunning) return@launch
            letterFlushJob?.cancel()
            flushLetterBuffer()
            val current = _uiState.value.accumulatedWords
            if (current.isNotEmpty()) {
                val wordsStr = current.joinToString(", ")
                Log.i(TAG, "⏰ Timeout: Auto-finalizing [$wordsStr] (${current.size} word/s, total: ${elapsedMs}ms)")
                // FIX v4.3.6: Jangan auto-speak for 1 word only
                // - 1 kata: silent (user bisa manual speak jika mau)
                // - 2+ kata: auto-polish & auto-speak
                val shouldAutoSpeak = current.size >= MIN_WORDS_TO_SPEAK
                finalizeDeafSession(shouldSpeak = shouldAutoSpeak)
            }
        }
    }


    // ─── Session finalization ─────────────────────────────────────

    /**
     * Finalisasi sesi TULI: kumpulkan semua kata, polish via Groq AI (jika 2+ kata),
     * lalu TTS dan kirim sebagai bubble.
     * 
     * FIX v4.3.6: Jangan auto-speak untuk 1 kata saja
     * - 1 kata: Groq tidak polish, bubble silent (user bisa manual speak)
     * - 2+ kata: Groq polish → TTS → bubble (auto-speak)
     *
     * Alur: kata mentah → GroqAiService.polish() → TTS + bubble
     * Fallback otomatis ke kalimat asli jika Groq gagal/timeout.
     */
    fun finalizeDeafSession(shouldSpeak: Boolean = false) {
        autoFinalizeJob?.cancel()
        letterFlushJob?.cancel()
        flushLetterBuffer()  // gabungkan huruf tertunda
        val words = _uiState.value.accumulatedWords
        if (words.isEmpty()) {
            Log.d(TAG, "→ Sesi TULI difinalisasi (kosong, tidak ada bubble)")
            return
        }
        // Kalimat mentah: ganti '_' dengan spasi
        val rawSentence = words.joinToString(" ") { it.replace("_", " ") }

        // Reset akumulasi kata segera agar sesi berikutnya bersih
        _uiState.update {
            it.copy(
                accumulatedWords  = emptyList(),
                rawSentence       = "",
                currentGesture    = "",
                gestureConfidence = 0f
            )
        }

        if (shouldSpeak) {
            // Polish async: Groq AI → TTS → bubble
            viewModelScope.launch {
                Log.i(TAG, "🤖 Groq AI polish: '$rawSentence'")
                val polished = GroqAiService.polish(rawSentence)
                Log.i(TAG, "♪ TTS Full Sentence: '$polished'")
                ttsManager.speak(polished, ttsSpeed, ttsPitch, force = true)
                Log.i(TAG, "📨 Finalisasi sesi TULI → bubble: '$polished' [speed=$ttsSpeed pitch=$ttsPitch]")
                _uiState.update { it.copy(pendingDeafBubble = polished) }
            }
        } else {
            // Tidak perlu TTS untuk 1 kata (atau manual stop) — langsung bubble tanpa polish
            Log.i(TAG, "📨 Finalisasi sesi TULI (silent) → bubble: '$rawSentence'")
            _uiState.update { it.copy(pendingDeafBubble = rawSentence) }
        }
    }

    /**
     * Dipanggil DashboardScreen setelah bubble sudah ditambahkan ke chat list.
     */
    fun clearPendingDeafBubble() {
        _uiState.update { it.copy(pendingDeafBubble = null) }
    }

    // ─── System control ──────────────────────────────────────────

    fun startSystem() {
        if (isGestureSystemRunning) return
        isGestureSystemRunning = true
        frameCount = 0
        lastSpokenGesture = ""
        // Bersihkan akumulasi dari sesi sebelumnya
        _uiState.update {
            it.copy(
                status            = SystemStatus.RECEIVING,
                rawText           = "Menerima Data...",
                isConnected       = true,
                accumulatedWords  = emptyList(),
                rawSentence       = "",
                currentGesture    = "",
                gestureConfidence = 0f,
                pendingDeafBubble = null
            )
        }
        realtimeEngine?.reset()
        letterBuffer.clear()
        letterFlushJob?.cancel()
        _uiState.update { it.copy(isGestureBuffering = true) }
        Log.i(TAG, "✓ Sistem gesture dimulai — menunggu gerakan")
    }

    fun stopSystem() {
        // Finalisasi sesi saat ini sebelum berhenti
        autoFinalizeJob?.cancel()
        finalizeDeafSession(shouldSpeak = false)
        isGestureSystemRunning = false
        lastSpokenGesture = ""
        realtimeEngine?.reset()
        _uiState.update {
            it.copy(
                isGestureBuffering    = false,
                status                = SystemStatus.IDLE,
                rawText               = "Berhenti",
                isConnected           = false,
                segmenterBufferSize   = 0,
                gestureBufferProgress = 0f
            )
        }
        Log.i(TAG, "✓ Sistem gesture dihentikan")
    }

    /**
     * Hentikan gesture buffering (pindah ke mode DENGAR).
     * Pastikan panggil finalizeDeafSession() sebelum ini jika perlu push bubble.
     */
    fun stopGestureBuffering() {
        realtimeEngine?.reset()
        _uiState.update {
            it.copy(
                isGestureBuffering    = false,
                segmenterBufferSize   = 0,
                gestureBufferProgress = 0f
            )
        }
        Log.i(TAG, "→ Gesture buffering dihentikan")
    }

    /**
     * Mulai gesture buffering lagi (kembali dari mode DENGAR ke TULI).
     * Akumulasi kata TIDAK direset — lanjutkan sesi yang sama.
     */
    fun startGestureBuffering() {
        if (!isGestureSystemRunning) return
        realtimeEngine?.reset() // Reset engine on un-pause to avoid dirty windows
        _uiState.update { it.copy(isGestureBuffering = true) }
        Log.i(TAG, "→ Gesture buffering dilanjutkan")
    }

    // ─── Utility ─────────────────────────────────────────────────

    private fun inferCategory(gesture: String): String = when {
        gesture.length == 1 && gesture[0].isLetter() -> "HURUF"
        gesture.all { it.isDigit() }                 -> "ANGKA"
        gesture.contains("_")                        -> "FRASA"
        else                                         -> "KATA"
    }

    private fun speakGestureResult(text: String) {
        if (!_uiState.value.isTtsEnabled) return
        val toSpeak = text.replace("_", " ")
        if (toSpeak == lastSpokenGesture) {
            Log.d(TAG, "⏭ TTS: skip repeat '$toSpeak'")
            return
        }
        lastSpokenGesture = toSpeak
        ttsManager.speak(toSpeak, ttsSpeed, ttsPitch, force = true)
        Log.i(TAG, "♪ TTS: '$toSpeak' [speed=$ttsSpeed pitch=$ttsPitch]")
    }

    fun clearAccumulatedGestures() {
        lastSpokenGesture = ""
        letterBuffer.clear()
        letterFlushJob?.cancel()
        autoFinalizeJob?.cancel()
        _uiState.update {
            it.copy(
                accumulatedWords  = emptyList(),
                rawSentence       = "",
                currentGesture    = "",
                gestureConfidence = 0f
            )
        }
        Log.i(TAG, "→ Akumulasi gestur dibersihkan")
    }

    // ─── Calibration ─────────────────────────────────────────────

    fun startFlexCalibrationMin() {
        flexCalibratorLeft.startCalibMin()
        flexCalibratorRight.startCalibMin()
        _uiState.update { it.copy(isCalibrating = true, calibrationStep = CalibrationStep.MIN) }
    }

    fun startFlexCalibrationMax() {
        flexCalibratorLeft.startCalibMax()
        flexCalibratorRight.startCalibMax()
        _uiState.update { it.copy(isCalibrating = true, calibrationStep = CalibrationStep.MAX) }
    }

    fun cancelCalibration() {
        flexCalibratorLeft.cancelCalib()
        flexCalibratorRight.cancelCalib()
        _uiState.update { it.copy(isCalibrating = false, calibrationStep = CalibrationStep.NONE) }
    }

    fun resetCalibration() {
        flexCalibratorLeft.resetToDefault(context)
        flexCalibratorRight.resetToDefault(context)
        _uiState.update {
            it.copy(
                calibFlexMin  = FlexCalibrator.DEFAULT_MIN.copyOf(),
                calibFlexMax  = FlexCalibrator.DEFAULT_MAX.copyOf(),
                calibFlexMinL = FlexCalibrator.DEFAULT_MIN.copyOf(),
                calibFlexMaxL = FlexCalibrator.DEFAULT_MIN.copyOf()
            )
        }
    }

    // ─── TTS & Misc ──────────────────────────────────────────────

    fun setTtsEnabled(enabled: Boolean) { _uiState.update { it.copy(isTtsEnabled = enabled) } }
    
    fun setTtsSettings(speed: String, pitch: String) {
        ttsSpeed = speed
        ttsPitch = pitch
        Log.d(TAG, "TTS Settings updated: speed=$speed, pitch=$pitch")
    }
    
    fun speakText(text: String) {
        if (_uiState.value.isTtsEnabled) ttsManager.speak(text, ttsSpeed, ttsPitch, force = true)
    }

    // ─── Noise & Speech setup ─────────────────────────────────────

    private fun setupNoiseDetection() {
        noiseDetectionService.addListener(object : NoiseDetectionService.NoiseDetectionListener {
            override fun onNoiseDetected(level: Int) { _uiState.update { it.copy(soundLevel = level) } }
            override fun onNoiseCleared()             { _uiState.update { it.copy(soundLevel = 0) } }
            override fun onError(error: String)       {}
        })
    }

    private fun setupSpeechRecognition() {
        speechRecognitionService.addListener(object : SpeechRecognitionListener {
            override fun onResult(result: SpeechRecognitionResult) {
                _uiState.update { it.copy(speechText = result.text) }
            }
            override fun onError(error: String)          {}
            override fun onStatusChange(status: String)  {}
        })
    }

    private fun loadGestureSensitivitySetting() {
        viewModelScope.launch {
            try {
                // Gunakan debounce agar tidak reload engine berkali-kali saat slider digeser cepat
                // Gunakan distinctUntilChanged agar hanya reload jika nilai sensitivitas berubah
                context.dataStoreInstance.data
                    .map { prefs ->
                        Triple(
                            prefs[intPreferencesKey("gesture_confidence_sensitivity")] ?: 50,
                            prefs[intPreferencesKey("gesture_streak_sensitivity")] ?: 50,
                            prefs[intPreferencesKey("gesture_vote_sensitivity")] ?: 50
                        )
                    }
                    .distinctUntilChanged()
                    .debounce(500) // Tunggu 500ms setelah user berhenti menggeser
                    .collect { (conf, streak, vote) ->
                        gestureSensitivity = conf
                        gestureStreakSensitivity = streak
                        gestureVoteSensitivity = vote
                        
                        Log.d(TAG, "✓ Gesture settings loaded: Confidence=$gestureSensitivity% | Streak=$gestureStreakSensitivity% | Vote=$gestureVoteSensitivity%")
                        
                        // Lakukan re-inisialisasi di background agar UI tidak freeze
                        withContext(Dispatchers.IO) {
                            initializeGestureRecognition()
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load gesture sensitivity: ${e.message}")
                gestureSensitivity = 50
                gestureStreakSensitivity = 50
                gestureVoteSensitivity = 50
            }
        }
    }

    private fun initializeGestureRecognition() {
        val isReady = gestureRecognitionService.isReady()
        if (isReady) {
            preprocessor = GloveSensorPreprocessor.loadFromContext(context)
            realtimeEngine = gestureRecognitionService.createEngine(
                onWordEmit = { word, conf, votes ->
                    handleWordEmitted(word, conf, votes)
                },
                onLiveUpdate = { label, conf ->
                    // Menampilkan live UI bar saat window digeser
                },
                gestureSensitivity = gestureSensitivity,
                gestureStreakSensitivity = gestureStreakSensitivity,
                gestureVoteSensitivity = gestureVoteSensitivity
            )
        }
        _uiState.update { it.copy(isGestureRecognitionReady = isReady, classifierReady = isReady) }
        Log.i(TAG, if (isReady) "✓ Gesture Recognition ready" else "✗ Gesture Recognition NOT ready")
    }

    // ─── History ─────────────────────────────────────────────────

    fun clearTranscriptionHistory() {
        viewModelScope.launch {
            transcriptionRepository.deleteAllTranscriptions()
            _uiState.update { it.copy(transcriptionHistory = emptyList()) }
        }
    }

    private fun loadTranscriptionHistory() {
        viewModelScope.launch {
            transcriptionRepository.getRecentTranscriptions(50).collectLatest { history ->
                _uiState.update { it.copy(transcriptionHistory = history) }
            }
        }
    }

    // ─── Lifecycle ───────────────────────────────────────────────

    override fun onCleared() {
        super.onCleared()
        autoFinalizeJob?.cancel()
        wifiSensorServer.stop()
        speechRecognitionService.release()
        noiseDetectionService.release()
        ttsManager.shutdown()
        gestureRecognitionService.close()
        realtimeEngine?.reset()
    }
}