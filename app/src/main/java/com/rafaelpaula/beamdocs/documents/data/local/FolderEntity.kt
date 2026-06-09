package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "folders",
    indices = [Index(value = ["name"], unique = true)]
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, // COLLATE NOCASE will be added in migration SQL
    val createdAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false
)
