package com.smartgloveapp.service

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.log10
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class NoiseDetectionService {

    private var audioRecord: AudioRecord? = null
    private var isMonitoring = false
    private var monitoringThread: Thread? = null

    private val _soundLevel = MutableStateFlow(0)
    val soundLevel: Flow<Int> = _soundLevel.asStateFlow()

    private val _isNoiseDetected = MutableStateFlow(false)
    val isNoiseDetected: Flow<Boolean> = _isNoiseDetected.asStateFlow()

    private val listeners = mutableListOf<NoiseDetectionListener>()

    interface NoiseDetectionListener {
        fun onNoiseDetected(level: Int)
        fun onNoiseCleared()
        fun onError(error: String)
    }

    fun addListener(listener: NoiseDetectionListener) {
        listeners.add(listener)
    }

    fun removeListener(listener: NoiseDetectionListener) {
        listeners.remove(listener)
    }

    fun startMonitoring(noiseThreshold: Int = 65) {
        if (isMonitoring) return

        isMonitoring = true
        monitoringThread = Thread {
            monitorAudioLevel(noiseThreshold)
        }
        monitoringThread?.start()
    }

    fun stopMonitoring() {
        isMonitoring = false
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
    }

    @SuppressLint("MissingPermission")
    private fun monitorAudioLevel(noiseThreshold: Int) {
        try {
            val sampleRate = 16000
            val bufferSize = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )

            audioRecord?.startRecording()

            val buffer = ShortArray(bufferSize * 4)
            var wasNoiseDetected = false

            while (isMonitoring) {
                val read = audioRecord?.read(buffer, 0, bufferSize) ?: 0
                if (read > 0) {
                    val rms = calculateRMS(buffer, read)
                    val db = calculateDecibels(rms)

                    _soundLevel.value = db

                    val isNoiseNow = db > noiseThreshold

                    if (isNoiseNow && !wasNoiseDetected) {
                        wasNoiseDetected = true
                        _isNoiseDetected.value = true
                        notifyNoiseDetected(db)
                    } else if (!isNoiseNow && wasNoiseDetected) {
                        wasNoiseDetected = false
                        _isNoiseDetected.value = false
                        notifyNoiseCleared()
                    }
                }
            }
        } catch (e: Exception) {
            notifyError("Noise monitoring error: ${e.message}")
        } finally {
            audioRecord?.stop()
            audioRecord?.release()
            audioRecord = null
        }
    }

    private fun calculateRMS(buffer: ShortArray, read: Int): Double {
        var sum = 0.0
        for (i in 0 until read) {
            val sample = buffer[i].toDouble()
            sum += sample * sample
        }
        return kotlin.math.sqrt(sum / read)
    }

    private fun calculateDecibels(rms: Double): Int {
        // Convert RMS to dB SPL
        // dB = 20 * log10(rms / reference)
        // Reference pressure: 20 µPa for dB SPL
        val reference = 32768.0 // Max value for 16-bit PCM
        val db = if (rms > 0) {
            20 * log10(rms / reference) + 94
        } else {
            0.0
        }
        return db.coerceIn(0.0, 120.0).toInt()
    }

    fun release() {
        stopMonitoring()
        monitoringThread?.join()
    }

    private fun notifyNoiseDetected(level: Int) {
        listeners.forEach { it.onNoiseDetected(level) }
    }

    private fun notifyNoiseCleared() {
        listeners.forEach { it.onNoiseCleared() }
    }

    private fun notifyError(error: String) {
        listeners.forEach { it.onError(error) }
    }
}
