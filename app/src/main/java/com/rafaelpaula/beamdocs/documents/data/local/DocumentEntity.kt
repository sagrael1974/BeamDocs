package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val fileUri: String,
    val thumbnailUri: String?,
    val createdAt: Long,
    val pageCount: Int
)
