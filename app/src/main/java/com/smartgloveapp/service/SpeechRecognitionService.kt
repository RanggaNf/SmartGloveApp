package com.smartgloveapp.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SpeechRecognitionResult(
    val text: String,
    val isFinal: Boolean,
    val confidence: Float = 1.0f
)

interface SpeechRecognitionListener {
    fun onResult(result: SpeechRecognitionResult)
    fun onError(error: String)
    fun onStatusChange(status: String)
}

class SpeechRecognitionService(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private val listeners = mutableListOf<SpeechRecognitionListener>()
    private var isAutoMode = false
    private var isRestartScheduled = false  // Prevent multiple restart calls

    private val _recognitionState = MutableStateFlow<SpeechRecognitionResult?>(null)
    val recognitionState: Flow<SpeechRecognitionResult?> = _recognitionState.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening_: Flow<Boolean> = _isListening.asStateFlow()

    fun addListener(listener: SpeechRecognitionListener) {
        listeners.add(listener)
    }

    fun removeListener(listener: SpeechRecognitionListener) {
        listeners.remove(listener)
    }

suspend fun initializeModel() {
        try {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                notifyError("Speech recognition not available on this device")
                return
            }
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            notifyStatus("Speech recognizer initialized and available")
        } catch (e: Exception) {
            notifyError("Failed to initialize: ${e.message}")
        }
    }

    fun startListening(autoMode: Boolean = false) {
        this.isAutoMode = autoMode
        
        if (_isListening.value && !isRestartScheduled) {
            return // Prevent overlapping starts
        }
        this.isRestartScheduled = false

        try {
            if (speechRecognizer == null || _isListening.value) {
                speechRecognizer?.stopListening()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            }

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    notifyStatus("Ready for speech")
                }

                override fun onBeginningOfSpeech() {
                    notifyStatus("Speech detected")
                }

                override fun onRmsChanged(rmsdB: Float) {
                    // Update sound level if needed
                }

                override fun onBufferReceived(buffer: ByteArray?) {
                }

                override fun onEndOfSpeech() {
                    notifyStatus("Speech ended")
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    val errorMsg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio error"
                        SpeechRecognizer.ERROR_CLIENT -> "Client error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "No permission"
                        SpeechRecognizer.ERROR_NETWORK -> "Network error"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No match"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy"
                        SpeechRecognizer.ERROR_SERVER -> "Server error"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timeout"
                        else -> "Unknown error ($error)"
                    }
                    notifyError(errorMsg)
                    
                    // Auto-restart on recoverable errors for continuous conversation flow
                    val recoverableErrors = listOf(
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                        SpeechRecognizer.ERROR_CLIENT,
                        SpeechRecognizer.ERROR_NETWORK
                    )
                    if (error in recoverableErrors && !isRestartScheduled) {
                        isRestartScheduled = true
                        CoroutineScope(Dispatchers.Main).launch {
                            delay(100) // Minimal delay for smooth restart
                            isRestartScheduled = false
                            startListening(isAutoMode)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (matches != null && matches.isNotEmpty()) {
                        val result = SpeechRecognitionResult(
                            text = matches[0],
                            isFinal = true,
                            confidence = 0.95f
                        )
                        _recognitionState.value = result
                        notifyResult(result)
                        // Don't auto-restart - ViewModel handles restart logic!
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (matches != null && matches.isNotEmpty()) {
                        val result = SpeechRecognitionResult(
                            text = matches[0],
                            isFinal = false,
                            confidence = 0.80f
                        )
                        _recognitionState.value = result
                        notifyResult(result)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {
                }
            })

            val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(android.speech.RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName) // Continuous mode
                // Optimized for conversation: 4s silence tolerance
                putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000)
                putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000)
            }

            speechRecognizer?.startListening(intent)
            notifyStatus("Listening started")
        } catch (e: Exception) {
            notifyError("Failed to start listening: ${e.message}")
        }
    }

    fun stopListening() {
        try {
            isRestartScheduled = false
            speechRecognizer?.stopListening()
            _isListening.value = false
            notifyStatus("Listening stopped")
        } catch (e: Exception) {
            notifyError("Error stopping: ${e.message}")
        }
    }

    fun release() {
        try {
            stopListening()
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (e: Exception) {
            notifyError("Error releasing: ${e.message}")
        }
    }

    private fun notifyResult(result: SpeechRecognitionResult) {
        listeners.forEach { it.onResult(result) }
    }

    private fun notifyError(error: String) {
        listeners.forEach { it.onError(error) }
    }

    private fun notifyStatus(status: String) {
        listeners.forEach { it.onStatusChange(status) }
    }
}
