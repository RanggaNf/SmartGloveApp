package com.smartgloveapp.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.smartgloveapp.data.local.dao.TranscriptionDao
import com.smartgloveapp.data.local.dao.ChatMessageDao
import com.smartgloveapp.data.local.entity.TranscriptionEntity
import com.smartgloveapp.data.local.entity.ChatMessageEntity

@Database(
    entities = [TranscriptionEntity::class, ChatMessageEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transcriptionDao(): TranscriptionDao
    abstract fun chatMessageDao(): ChatMessageDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "smart_glove_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
