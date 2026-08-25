package com.rafaelpaula.beamdocs.documents.domain.model

import java.time.LocalDate
import java.time.ZoneOffset

object DocumentDate {
    fun parseEpochMillis(value: String?): Long? {
        if (value?.matches(ISO_DATE) != true) return null
        return runCatching {
            LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
    }

    private val ISO_DATE = Regex("\\d{4}-\\d{2}-\\d{2}")
}
