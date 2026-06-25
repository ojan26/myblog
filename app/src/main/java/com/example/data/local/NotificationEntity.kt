package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val message: String,
    val postUrl: String, // The article URL associated with the notification
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)
