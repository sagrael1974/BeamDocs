package com.rafaelpaula.beamdocs.documents.domain.naming

import kotlinx.coroutines.flow.Flow

/** Persists and exposes local aggregate-only diagnostics outside the naming pipeline. */
interface SmartNamingShadowStatsRepository {
    val historyFlow: Flow<SmartNamingShadowStatsHistory>
}
