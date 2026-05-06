package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "folder_preferences",
    indices = [
        Index(value = ["category", "folderId"], unique = true),
        Index(value = ["category"]),
        Index(value = ["folderId"])
    ]
)
data class FolderPreferenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val folderId: Long,
    val count: Int = 1,
    val lastUsedAt: Long = System.currentTimeMillis()
)
