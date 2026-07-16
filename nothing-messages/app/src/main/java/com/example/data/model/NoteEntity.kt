package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val text: String,
    val dateCreated: Long,
    val dateModified: Long,
    val category: String, // "Notes", "Reminders", "Alarms", "Emails", "Calendar"
    val aiDetectedActions: String?, // JSON string of the detected action structure
    val reminderStatus: String // "NONE", "PENDING", "COMPLETED"
)
