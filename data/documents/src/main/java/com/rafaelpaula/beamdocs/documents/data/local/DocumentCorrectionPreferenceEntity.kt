package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rafaelpaula.beamdocs.documents.domain.intelligence.NO_TITLE_KEY

@Entity(
    tableName = "document_correction_preferences",
    indices = [
        Index(
            value = [
                "analysisType",
                "normalizedIssuerKey",
                "normalizedTitleKey",
                "folderId"
            ],
            unique = true
        ),
        Index(value = ["analysisType"]),
        Index(value = ["folderId"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class DocumentCorrectionPreferenceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val analysisType: String,
    val normalizedIssuerKey: String,
    val normalizedTitleKey: String = NO_TITLE_KEY,
    val folderId: Long,
    val count: Int,
    val createdAt: Long,
    val lastUsedAt: Long
)

@Entity(
    tableName = "document_correction_memory_rules",
    indices = [
        Index(
            value = [
                "analysisType",
                "normalizedIssuerKey",
                "normalizedTitleKey",
                "targetKind",
                "targetKey"
            ],
            unique = true
        ),
        Index(value = ["analysisType", "normalizedIssuerKey"]),
        Index(value = ["targetKind"])
    ]
)
data class DocumentCorrectionMemoryRuleEntity(
    @PrimaryKey
    val ruleId: String,
    val analysisType: String,
    val normalizedIssuerKey: String,
    val normalizedTitleKey: String,
    val targetKind: String,
    val targetKey: String,
    val positiveCount: Int,
    val negativeCount: Int,
    val createdAt: Long,
    val lastUsedAt: Long
)
