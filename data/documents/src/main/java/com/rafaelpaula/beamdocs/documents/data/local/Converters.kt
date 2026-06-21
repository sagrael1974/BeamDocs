package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.TypeConverter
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
