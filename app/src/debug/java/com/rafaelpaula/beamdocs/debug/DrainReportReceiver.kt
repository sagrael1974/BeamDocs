package com.rafaelpaula.beamdocs.debug

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.artifact.TransitionalStateCensus
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlin.concurrent.thread

/**
 * Debug-only drain report (maintainability plan, D2). It exists only in the debug source set, and
 * the manifest guards it with `android.permission.DUMP`, so `adb shell` can call it and no other app
 * can. Run it through `scripts/drain_report.sh`.
 *
 * The census only reads. The result goes back to the caller through the broadcast result, never to
 * logcat, and it carries counts under fixed keys only. A failure reports the exception class name,
 * never its message, because a SQLite message can quote a stored value.
 */
class DrainReportReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface DrainReportEntryPoint {
        fun appDatabase(): AppDatabase
    }

    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val database = EntryPointAccessors
            .fromApplication(context.applicationContext, DrainReportEntryPoint::class.java)
            .appDatabase()
        thread(name = "drain-report") {
            try {
                val db = database.openHelper.readableDatabase
                val counts = TransitionalStateCensus.count(db, System.currentTimeMillis())
                result.resultCode = Activity.RESULT_OK
                result.resultData = (listOf("schema=${db.version}") + counts.reportLines()).joinToString(" ")
            } catch (failure: Exception) {
                result.resultCode = Activity.RESULT_CANCELED
                result.resultData = "census_failed=${failure.javaClass.simpleName}"
            } finally {
                result.finish()
            }
        }
    }
}
