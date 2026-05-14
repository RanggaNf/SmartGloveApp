package com.smartgloveapp.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "transcriptions")
data class TranscriptionEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val confidence: Float = 1.0f,
    val isManual: Boolean = false,
    val isFinal: Boolean = true
)

data class Transcription(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val confidence: Float = 1.0f,
    val isManual: Boolean = false,
    val isFinal: Boolean = true
)
