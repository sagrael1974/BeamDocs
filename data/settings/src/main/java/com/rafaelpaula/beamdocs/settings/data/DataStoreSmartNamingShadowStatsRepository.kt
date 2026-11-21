package com.rafaelpaula.beamdocs.settings.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingLeakageMetrics
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowAggregateCounts
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowEvent
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsHistory
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsPeriod
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRepository
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsSchema
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DataStore adapter for the aggregate-only shadow snapshot. The compact codec is intentionally
 * closed: it can encode only counters, timestamps and the schema's fixed label.
 */
@Singleton
class DataStoreSmartNamingShadowStatsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val recorder: SmartNamingShadowStatsRecorder,
    dispatchers: CoroutineDispatchers,
    private val clock: Clock
) : SmartNamingShadowStatsRepository {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val currentSchema = SmartNamingShadowStatsSchema.V5_ISSUER_EXTRACTION_RULES

    override val historyFlow: Flow<SmartNamingShadowStatsHistory> = context.dataStore.data.map { preferences ->
        decodeHistory(preferences[HISTORY_KEY]) ?: emptyHistory()
    }

    init {
        scope.launch {
            initialize()
            recorder.snapshots.collect { snapshot -> persistCurrent(snapshot) }
        }
    }

    private suspend fun initialize() {
        val inMemorySnapshot = recorder.snapshot()
        context.dataStore.edit { preferences ->
            val existing = decodeHistory(preferences[HISTORY_KEY])
            val history = when {
                existing == null -> historyFor(inMemorySnapshot)
                existing.current.statsSchemaVersion != currentSchema.version -> {
                    val archived = (listOf(existing.current) + existing.archived).take(MAX_ARCHIVED_PERIODS)
                    SmartNamingShadowStatsHistory(
                        current = newPeriod(inMemorySnapshot),
                        archived = archived
                    )
                }
                else -> existing.copy(
                    current = existing.current.copy(
                        snapshot = recorder.mergePersistedBaseline(existing.current.snapshot)
                    )
                )
            }
            preferences[HISTORY_KEY] = encodeHistory(history)
        }
    }

    private suspend fun persistCurrent(snapshot: SmartNamingShadowStatsSnapshot) {
        context.dataStore.edit { preferences ->
            val existing = decodeHistory(preferences[HISTORY_KEY]) ?: emptyHistory()
            val updated = if (existing.current.statsSchemaVersion == currentSchema.version) {
                existing.copy(current = existing.current.copy(snapshot = snapshot))
            } else {
                SmartNamingShadowStatsHistory(
                    current = newPeriod(snapshot),
                    archived = (listOf(existing.current) + existing.archived).take(MAX_ARCHIVED_PERIODS)
                )
            }
            preferences[HISTORY_KEY] = encodeHistory(updated)
        }
    }

    private fun emptyHistory(): SmartNamingShadowStatsHistory = historyFor(SmartNamingShadowStatsSnapshot())

    private fun historyFor(snapshot: SmartNamingShadowStatsSnapshot) =
        SmartNamingShadowStatsHistory(current = newPeriod(snapshot))

    private fun newPeriod(snapshot: SmartNamingShadowStatsSnapshot) = SmartNamingShadowStatsPeriod(
        statsSchemaVersion = currentSchema.version,
        schemaLabel = currentSchema.label,
        collectionStartedAtEpochMillis = clock.millis(),
        snapshot = snapshot
    )

    private fun encodeHistory(history: SmartNamingShadowStatsHistory): String =
        (listOf(history.current) + history.archived).joinToString(PERIOD_SEPARATOR) { period ->
            val metrics = period.snapshot.leakageMetrics
            listOf(
                period.statsSchemaVersion,
                period.schemaLabel,
                period.collectionStartedAtEpochMillis,
                period.snapshot.decisionCount,
                *SmartNamingShadowEvent.entries.map { period.snapshot.eventCounts[it] ?: 0 }.toTypedArray(),
                metrics.privacyLeakageRate,
                metrics.identifierLeakageCount,
                metrics.personNameLeakageCount,
                metrics.forbiddenAmountInNameCount,
                metrics.safeSuggestionCoverage,
                metrics.suppressionRate,
                period.snapshot.aggregateCounts.privacyLeakageCount,
                period.snapshot.aggregateCounts.safeSuggestionCount,
                period.snapshot.aggregateCounts.suppressedFieldCount,
                period.snapshot.aggregateCounts.candidateFieldCount
            ).joinToString(FIELD_SEPARATOR)
        }

    private fun decodeHistory(encoded: String?): SmartNamingShadowStatsHistory? = encoded
        ?.split(PERIOD_SEPARATOR)
        ?.mapNotNull(::decodePeriod)
        ?.takeIf { it.isNotEmpty() }
        ?.let { SmartNamingShadowStatsHistory(current = it.first(), archived = it.drop(1).take(MAX_ARCHIVED_PERIODS)) }

    private fun decodePeriod(encoded: String): SmartNamingShadowStatsPeriod? = runCatching {
        val fields = encoded.split(FIELD_SEPARATOR)
        val eventOffset = 4
        val metricOffset = eventOffset + SmartNamingShadowEvent.entries.size
        require(fields.size == metricOffset + METRIC_FIELD_COUNT + AGGREGATE_COUNT_FIELD_COUNT)
        SmartNamingShadowStatsPeriod(
            statsSchemaVersion = fields[0].toInt(),
            schemaLabel = fields[1].also(::requireClosedSchemaLabel),
            collectionStartedAtEpochMillis = fields[2].toLong(),
            snapshot = SmartNamingShadowStatsSnapshot(
                eventCounts = SmartNamingShadowEvent.entries.mapIndexed { index, event ->
                    event to fields[eventOffset + index].toInt()
                }.toMap(),
                decisionCount = fields[3].toInt(),
                leakageMetrics = SmartNamingLeakageMetrics(
                    privacyLeakageRate = fields[metricOffset].toFloat(),
                    identifierLeakageCount = fields[metricOffset + 1].toInt(),
                    personNameLeakageCount = fields[metricOffset + 2].toInt(),
                    forbiddenAmountInNameCount = fields[metricOffset + 3].toInt(),
                    safeSuggestionCoverage = fields[metricOffset + 4].toFloat(),
                    suppressionRate = fields[metricOffset + 5].toFloat()
                ),
                aggregateCounts = SmartNamingShadowAggregateCounts(
                    privacyLeakageCount = fields[metricOffset + 6].toInt(),
                    safeSuggestionCount = fields[metricOffset + 7].toInt(),
                    suppressedFieldCount = fields[metricOffset + 8].toInt(),
                    candidateFieldCount = fields[metricOffset + 9].toInt()
                )
            )
        )
    }.getOrNull()

    private fun requireClosedSchemaLabel(label: String) {
        require(SmartNamingShadowStatsSchema.entries.any { it.label == label })
    }

    private companion object {
        val HISTORY_KEY = stringPreferencesKey("smart_naming_shadow_stats_history")
        const val MAX_ARCHIVED_PERIODS = 5
        const val FIELD_SEPARATOR = "\u001F"
        const val PERIOD_SEPARATOR = "\u001E"
        const val METRIC_FIELD_COUNT = 6
        const val AGGREGATE_COUNT_FIELD_COUNT = 4
    }
}
