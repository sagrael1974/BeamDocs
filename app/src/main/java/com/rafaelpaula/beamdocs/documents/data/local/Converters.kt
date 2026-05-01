package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.TypeConverter
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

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
}
