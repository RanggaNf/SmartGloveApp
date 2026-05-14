package com.smartgloveapp.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smartgloveapp.service.SpeechRecognitionResult
import com.smartgloveapp.service.SpeechRecognitionService
import com.smartgloveapp.util.PermissionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

/**
 * UI State untuk speech recognition (session-only, no database)
 */
data class SpeechRecognitionUiState(
    val currentText: String = "",                    // Current sentence being spoken
    val finalText: String = "",                      // Last completed sentence
    val confidence: Float = 0f,                      // Confidence score (0-1)
    val isListening: Boolean = false,                // Microphone active
    val error: String? = null,                       // Error message
    val status: SpeechStatus = SpeechStatus.IDLE,   // Overall status
    val needsPermission: Boolean = false,            // Permission request needed
    val isAutoMode: Boolean = false,                 // Auto-listening mode (continuous)
    val showSilenceConfirmation: Boolean = false,    // Show silence confirmation dialog
    val silenceCountdown: Int = 0                    // Countdown for auto-confirm (seconds)
)

enum class SpeechStatus {
    IDLE,
    LISTENING,
    PROCESSING,
    ERROR
}

/**
 * ViewModel untuk speech recognition (session-only)
 * - Manual mode (user click button)
 * - No database storage
 * - Real-time display of partial + final results
 */
class SpeechRecognitionViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SpeechRecognitionUiState())
    val uiState: StateFlow<SpeechRecognitionUiState> = _uiState.asStateFlow()

    private val context: Context = application.applicationContext
    private val speechService = SpeechRecognitionService(context)
    private val permissionManager = PermissionManager(context)

    private var lastSpeechTime: Long = 0  // Track last speech detection
    private var silenceCheckJob: Job? = null  // Background job for silence checking

    /**
     * Start listening untuk speech recognition
     * autoMode: jika true, listening terus tanpa manual start/stop
     */
    fun startListening(autoMode: Boolean = false) {
        // Check permission
        if (!permissionManager.isAudioPermissionGranted(context)) {
            _uiState.value = _uiState.value.copy(
                needsPermission = true,
                error = "Audio permission required"
            )
            return
        }

        // Reset any ongoing silence check
        silenceCheckJob?.cancel()

        // Start listening
        lastSpeechTime = System.currentTimeMillis()  // Reset timer
        _uiState.value = _uiState.value.copy(
            status = SpeechStatus.LISTENING,
            isListening = true,
            currentText = "",
            finalText = "",
            confidence = 0f,
            error = null,
            needsPermission = false,
            isAutoMode = autoMode,
            showSilenceConfirmation = false,
            silenceCountdown = 0
        )

        // Start silence checking job
        silenceCheckJob?.cancel()
        silenceCheckJob = viewModelScope.launch {
            while (isActive && autoMode && _uiState.value.isListening) {
                delay(1000)  // Check every 1 second
                val timeSinceSpeech = System.currentTimeMillis() - lastSpeechTime

                // If 50 seconds of silence detected
                if (timeSinceSpeech > 5000 && !_uiState.value.showSilenceConfirmation) { // 5s for conversation pace
                    // Show confirmation dialog with 3 second countdown
                    _uiState.value = _uiState.value.copy(
                        showSilenceConfirmation = true,
                        silenceCountdown = 3
                    )

                    // Start countdown from 3 to 0
                    var countdown = 3
                    while (countdown > 0 && _uiState.value.showSilenceConfirmation && isActive) {
                        delay(1000)  // 1 second per countdown
                        countdown--
                        _uiState.value = _uiState.value.copy(
                            silenceCountdown = countdown
                        )
                    }

                    // Auto-confirm after countdown finishes
                    if (_uiState.value.showSilenceConfirmation && isActive) {
                        speechService.stopListening()
                        val savedText = _uiState.value.currentText
                        _uiState.value = _uiState.value.copy(
                            isListening = false,
                            finalText = if (savedText.isNotEmpty()) savedText else _uiState.value.finalText,
                            currentText = "",
                            showSilenceConfirmation = false,
                            silenceCountdown = 0,
                            status = SpeechStatus.IDLE
                        )
                    }
                    return@launch
                }
            }
        }

        viewModelScope.launch {
            // Setup listener untuk results
            object : com.smartgloveapp.service.SpeechRecognitionListener {
                override fun onResult(result: SpeechRecognitionResult) {
                    // PENTING: Update last speech time HANYA saat ada speech terdeteksi
                    lastSpeechTime = System.currentTimeMillis()

                    // Reset confirmation jika ada speech baru
                    if (_uiState.value.showSilenceConfirmation) {
                        _uiState.value = _uiState.value.copy(
                            showSilenceConfirmation = false,
                            silenceCountdown = 0
                        )
                    }

                    // In auto mode, show text only (no confidence, no delay)
                    if (autoMode && result.isFinal) {
                        // Auto-mode: Replace text with final result, ready for next phrase
                        _uiState.value = _uiState.value.copy(
                            finalText = result.text,
                            currentText = "",
                            confidence = 0f,
                            status = SpeechStatus.LISTENING
                        )

                        // IMPORTANTE: Auto-restart listening for continuous speech
                        // User bisa terus berbicara tanpa delay
                        viewModelScope.launch {
                            delay(100)  // Minimal delay for smooth continuous
                            if (autoMode && !_uiState.value.showSilenceConfirmation) {
                                lastSpeechTime = System.currentTimeMillis()  // Reset timer
                                speechService.startListening()  // Restart immediately
                            }
                        }
                    } else if (autoMode) {
                        // Partial text while speaking - SHOW IMMEDIATELY!
                        _uiState.value = _uiState.value.copy(
                            currentText = result.text,
                            status = SpeechStatus.LISTENING
                        )
                    } else {
                        // Manual mode: Show partial + final as before
                        _uiState.value = _uiState.value.copy(
                            currentText = result.text,
                            finalText = if (result.isFinal) result.text else _uiState.value.finalText,
                            confidence = if (result.isFinal) result.confidence else 0f,
                            status = if (result.isFinal) SpeechStatus.PROCESSING else SpeechStatus.LISTENING
                        )

                        if (result.isFinal) {
                            viewModelScope.launch {
                                delay(500)
                                _uiState.value = _uiState.value.copy(
                                    status = SpeechStatus.IDLE
                                )
                            }
                        }
                    }
                }

                override fun onError(error: String) {
                    val savedText = _uiState.value.currentText
                    _uiState.value = _uiState.value.copy(
                        status = SpeechStatus.ERROR,
                        error = error,
                        isListening = false,
                        finalText = if (savedText.isNotEmpty()) savedText else _uiState.value.finalText,
                        currentText = ""
                    )
                    // Auto-clear error - service will auto-restart
                    viewModelScope.launch {
                        delay(2000)
                        clearError()
                    }
                }

                override fun onStatusChange(status: String) {
                    // Optional: update status
                }
            }.let { speechService.addListener(it) }
        }

        speechService.startListening()
    }

    /**
     * Permission sudah granted - proceed dengan listening
     */
    fun onPermissionGranted() {
        _uiState.value = _uiState.value.copy(needsPermission = false)
        startListening()
    }

    /**
     * Permission ditolak oleh user
     */
    fun onPermissionDenied() {
        _uiState.value = _uiState.value.copy(
            needsPermission = false,
            error = "Audio permission denied by user"
        )
    }

    /**
     * Stop listening
     */
    fun stopListening() {
        silenceCheckJob?.cancel()
        speechService.stopListening()
        val savedText = _uiState.value.currentText
        _uiState.value = _uiState.value.copy(
            isListening = false,
            finalText = if (savedText.isNotEmpty()) savedText else _uiState.value.finalText,
            currentText = "",
            showSilenceConfirmation = false,
            silenceCountdown = 0,
            status = SpeechStatus.IDLE
        )
    }

    /**
     * User continues speaking after silence confirmation
     */
    fun continueSpeaking() {
        lastSpeechTime = System.currentTimeMillis()
        _uiState.value = _uiState.value.copy(
            showSilenceConfirmation = false,
            silenceCountdown = 0
        )
    }

    /**
     * User confirms silence - finalize text and stop
     */
    fun confirmSilence() {
        silenceCheckJob?.cancel()
        speechService.stopListening()
        val savedText = _uiState.value.currentText
        _uiState.value = _uiState.value.copy(
            isListening = false,
            finalText = if (savedText.isNotEmpty()) savedText else _uiState.value.finalText,
            currentText = "",
            showSilenceConfirmation = false,
            silenceCountdown = 0,
            status = SpeechStatus.IDLE
        )
    }

    /**
     * Clear current text (session memory only)
     */
    fun clearText() {
        _uiState.value = _uiState.value.copy(
            currentText = "",
            finalText = "",
            confidence = 0f,
            error = null
        )
    }

    /**
     * Clear error message
     */
    fun clearError() {
        _uiState.value = _uiState.value.copy(
            error = null
        )
    }

    /**
     * Session-only: Get current full text
     */
    fun getCurrentFullText(): String {
        val state = _uiState.value
        return if (state.finalText.isNotEmpty()) state.finalText else state.currentText
    }

    override fun onCleared() {
        super.onCleared()
        stopListening()
        speechService.release()
    }
}
