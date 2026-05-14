package com.smartgloveapp.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey
    val id: Long,
    val sender: String,   // "deaf" | "hearing"
    val text: String,
    val time: String,
    val isVoiced: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
