package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.TypeConverter
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus

class Converters {
    @TypeConverter
    fun fromOcrStatus(status: OcrStatus): String {
        return status.name
    }

    @TypeConverter
    fun toOcrStatus(value: String): OcrStatus {
        return try {
            OcrStatus.valueOf(value)
        } catch (e: Exception) {
            OcrStatus.NONE
        }
    }

    @TypeConverter
    fun fromDocumentNameSource(source: DocumentNameSource): String =
        source.name

    @TypeConverter
    fun toDocumentNameSource(value: String): DocumentNameSource =
        try {
            DocumentNameSource.valueOf(value)
        } catch (e: Exception) {
            DocumentNameSource.USER
        }

    @TypeConverter
    fun fromDocumentTypeSource(source: DocumentTypeSource): String =
        source.name

    /** An unreadable value is unknown provenance, which is [DocumentTypeSource.AUTO] (DQ10). */
    @TypeConverter
    fun toDocumentTypeSource(value: String): DocumentTypeSource =
        try {
            DocumentTypeSource.valueOf(value)
        } catch (e: Exception) {
            DocumentTypeSource.AUTO
        }

    @TypeConverter
    fun fromPendingScanSessionSourceType(sourceType: PendingScanSessionSourceType): String =
        sourceType.name

    @TypeConverter
    fun toPendingScanSessionSourceType(value: String): PendingScanSessionSourceType =
        try {
            PendingScanSessionSourceType.valueOf(value)
        } catch (e: Exception) {
            PendingScanSessionSourceType.SCAN
        }

    @TypeConverter
    fun fromPendingScanSessionStatus(status: PendingScanSessionStatus): String =
        status.name

    @TypeConverter
    fun toPendingScanSessionStatus(value: String): PendingScanSessionStatus =
        try {
            PendingScanSessionStatus.valueOf(value)
        } catch (e: Exception) {
            PendingScanSessionStatus.CREATING
        }
}
