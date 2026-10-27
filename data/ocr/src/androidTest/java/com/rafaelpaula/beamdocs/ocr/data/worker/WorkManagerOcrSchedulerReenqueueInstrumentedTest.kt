package com.rafaelpaula.beamdocs.ocr.data.worker

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Expired-draft cleanup cancels OCR first and, when the deletion is skipped because the draft was
 * saved meanwhile, enqueues it again. That repair only works if the earlier cancel cannot reach the
 * new work: `cancel` does not wait, so this proves on real WorkManager that enqueue → cancel →
 * enqueue for one document leaves exactly one work that is not cancelled.
 *
 * The test APK has no Hilt worker factory, so the new work may fail to start; FAILED is still not
 * CANCELLED, and the state that matters here is decided before the worker runs.
 */
@RunWith(AndroidJUnit4::class)
class WorkManagerOcrSchedulerReenqueueInstrumentedTest {

    private val workManager =
        WorkManager.getInstance(InstrumentationRegistry.getInstrumentation().targetContext)
    private val scheduler = WorkManagerOcrScheduler(workManager)

    @After
    fun tearDown() {
        workManager.cancelUniqueWork(OcrWorker.getWorkName(DOCUMENT_ID)).result.get()
        workManager.pruneWork().result.get()
    }

    @Test
    fun enqueueAfterCancelLeavesOneWorkThatIsNotCancelled() {
        scheduler.enqueue(DOCUMENT_ID)
        scheduler.cancel(DOCUMENT_ID)
        scheduler.enqueue(DOCUMENT_ID)

        val infos = workInfos()
        val live = infos.filter { it.state != WorkInfo.State.CANCELLED }

        assertEquals("states: ${infos.map { it.state }}", 1, live.size)
    }

    /** The control that keeps the case above from passing vacuously: the cancel itself does land. */
    @Test
    fun cancelAfterEnqueueLeavesNoLiveWork() {
        scheduler.enqueue(DOCUMENT_ID)
        scheduler.cancel(DOCUMENT_ID)

        val infos = workInfos()

        assertTrue("states: ${infos.map { it.state }}", infos.isNotEmpty())
        assertTrue("states: ${infos.map { it.state }}", infos.all { it.state == WorkInfo.State.CANCELLED })
    }

    private fun workInfos(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(OcrWorker.getWorkName(DOCUMENT_ID)).get()

    private companion object {
        /** No real document has this id, so a worker that does start finds nothing to read. */
        const val DOCUMENT_ID = Long.MAX_VALUE - 7
    }
}
