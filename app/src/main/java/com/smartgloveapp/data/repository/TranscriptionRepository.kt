package com.smartgloveapp.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.smartgloveapp.data.local.entity.Transcription
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class TranscriptionRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        "transcriptions",
        Context.MODE_PRIVATE
    )

    private val _transcriptions = MutableStateFlow<List<Transcription>>(emptyList())

    init {
        loadFromPrefs()
    }

    suspend fun insertTranscription(transcription: Transcription) {
        val current = _transcriptions.value.toMutableList()
        current.add(0, transcription)
        _transcriptions.value = current.take(100)
        saveToPrefs()
    }

    fun getAllTranscriptions(): Flow<List<Transcription>> {
        return _transcriptions.asStateFlow()
    }

    suspend fun getTranscriptionById(id: String): Transcription? {
        return _transcriptions.value.find { it.id == id }
    }

    suspend fun deleteTranscription(transcription: Transcription) {
        _transcriptions.value = _transcriptions.value.filter { it.id != transcription.id }
        saveToPrefs()
    }

    suspend fun deleteAllTranscriptions() {
        _transcriptions.value = emptyList()
        saveToPrefs()
    }

    fun getRecentTranscriptions(limit: Int = 50): Flow<List<Transcription>> {
        return _transcriptions.asStateFlow()
    }

    fun getTranscriptionCount(): Flow<Int> {
        val flow = object : Flow<Int> {
            override suspend fun collect(collector: kotlinx.coroutines.flow.FlowCollector<Int>) {
                _transcriptions.collect {
                    collector.emit(it.size)
                }
            }
        }
        return flow
    }

    private fun saveToPrefs() {
        val editor = prefs.edit()
        val json = _transcriptions.value.joinToString("|") {
            "${it.id}::${it.text.replace("|", " ").replace("::", " ")}::${it.timestamp}::${it.confidence}::${it.isManual}::${it.isFinal}"
        }
        editor.putString("all_transcriptions", json)
        editor.apply()
    }

    private fun loadFromPrefs() {
        val json = prefs.getString("all_transcriptions", "") ?: ""
        if (json.isEmpty()) {
            _transcriptions.value = emptyList()
            return
        }

        val items = json.split("|").mapNotNull { item ->
            if (item.isBlank()) return@mapNotNull null
            val parts = item.split("::")
            if (parts.size >= 6) {
                Transcription(
                    id = parts[0],
                    text = parts[1],
                    timestamp = parts[2].toLongOrNull() ?: System.currentTimeMillis(),
                    confidence = parts[3].toFloatOrNull() ?: 1.0f,
                    isManual = parts[4].toBoolean(),
                    isFinal = parts[5].toBoolean()
                )
            } else {
                null
            }
        }
        _transcriptions.value = items
    }
}
