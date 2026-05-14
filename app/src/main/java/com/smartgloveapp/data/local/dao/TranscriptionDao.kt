package com.smartgloveapp.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.smartgloveapp.data.local.entity.TranscriptionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TranscriptionDao {
    @Insert
    suspend fun insertTranscription(transcription: TranscriptionEntity)

    @Query("SELECT * FROM transcriptions ORDER BY timestamp DESC")
    fun getAllTranscriptions(): Flow<List<TranscriptionEntity>>

    @Query("SELECT * FROM transcriptions WHERE id = :id")
    suspend fun getTranscriptionById(id: String): TranscriptionEntity?

    @Delete
    suspend fun deleteTranscription(transcription: TranscriptionEntity)

    @Query("DELETE FROM transcriptions")
    suspend fun deleteAllTranscriptions()

    @Query("SELECT * FROM transcriptions WHERE isFinal = 1 ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentTranscriptions(limit: Int = 50): Flow<List<TranscriptionEntity>>

    @Query("SELECT COUNT(*) FROM transcriptions")
    fun getTranscriptionCount(): Flow<Int>
}
