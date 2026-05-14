package com.smartgloveapp.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "TTSManager"

enum class TtsStatus { INITIALIZING, READY, SPEAKING, ERROR, UNAVAILABLE }

/**
 * Wrapper Android TextToSpeech API untuk SmartGlove.
 *
 * Fitur:
 * - Inisialisasi dengan Locale Indonesia (id_ID)
 * - Speak dengan speed & pitch yang bisa dikonfigurasi (dari Settings)
 * - Anti-spam: skip gesture yang sama dalam DEBOUNCE_MS
 * - StateFlow status untuk UI feedback
 */
class TextToSpeechManager(private val context: Context) {

    companion object {
        private const val DEBOUNCE_MS = 2000L  // 2 detik anti-repeat
        private const val UTT_ID      = "smartglove_utt"
    }

    private val _status = MutableStateFlow(TtsStatus.INITIALIZING)
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    private var tts: TextToSpeech? = null
    private var lastSpokenText  = ""
    private var lastSpokenTimeMs = 0L

    private var currentSpeedRate = 1.0f
    private var currentPitch     = 1.0f

    // ── Initialization ─────────────────────────────────────────────────────

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val locale = Locale("id", "ID")   // Bahasa Indonesia
                val result = tts?.setLanguage(locale)

                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    // Fallback ke locale default sistem
                    val fallback = tts?.setLanguage(Locale.getDefault())
                    if (fallback == TextToSpeech.LANG_MISSING_DATA ||
                        fallback == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Log.w(TAG, "TTS language not supported, using device default")
                    }
                    Log.w(TAG, "Indonesian TTS not available, using system default")
                }

                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _status.value = TtsStatus.SPEAKING
                    }
                    override fun onDone(utteranceId: String?) {
                        _status.value = TtsStatus.READY
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _status.value = TtsStatus.READY
                        Log.w(TAG, "TTS utterance error")
                    }
                })

                _status.value = TtsStatus.READY
                Log.i(TAG, "TTS initialized — locale=${locale.displayName}")
            } else {
                _status.value = TtsStatus.UNAVAILABLE
                Log.e(TAG, "TTS init failed with status=$status")
            }
        }
    }

    // ── Public API ─────────────────────────────────────────────────────────

    /**
     * Ucapkan teks dengan setting speed & pitch yang dikonfigurasi.
     *
     * @param text   Teks yang akan diucapkan
     * @param speed  Speech rate (slow=0.7, normal=1.0, fast=1.4)
     * @param pitch  Pitch (low=0.8, normal=1.0, high=1.2)
     * @param force  Jika true, abaikan debounce (untuk tombol manual)
     */
    fun speak(text: String, speed: String = "normal", pitch: String = "normal", force: Boolean = false) {
        if (_status.value == TtsStatus.UNAVAILABLE || tts == null) return
        if (text.isBlank()) return

        val now = System.currentTimeMillis()

        // Anti-spam: skip jika gesture sama dalam DEBOUNCE_MS (kecuali force)
        if (!force && text == lastSpokenText && (now - lastSpokenTimeMs) < DEBOUNCE_MS) {
            Log.v(TAG, "Debounce skip: '$text'")
            return
        }

        val speedRate = when (speed) {
            "slow" -> 0.7f
            "fast" -> 1.4f
            else   -> 1.0f
        }
        val pitchVal = when (pitch) {
            "low"  -> 0.8f
            "high" -> 1.2f
            else   -> 1.0f
        }

        tts?.setSpeechRate(speedRate)
        tts?.setPitch(pitchVal)

        currentSpeedRate = speedRate
        currentPitch     = pitchVal

        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTT_ID)

        lastSpokenText   = text
        lastSpokenTimeMs = now

        Log.d(TAG, "Speaking: '$text' [speed=$speedRate pitch=$pitchVal]")
    }

    /** Hentikan suara yang sedang diputar */
    fun stop() {
        tts?.stop()
        _status.value = TtsStatus.READY
    }

    /** Cek apakah sedang berbicara */
    fun isSpeaking(): Boolean = tts?.isSpeaking == true

    val isReady: Boolean get() = _status.value == TtsStatus.READY ||
            _status.value == TtsStatus.SPEAKING

    /** Bersihkan resource */
    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        _status.value = TtsStatus.UNAVAILABLE
        Log.i(TAG, "TTS shutdown")
    }
}
