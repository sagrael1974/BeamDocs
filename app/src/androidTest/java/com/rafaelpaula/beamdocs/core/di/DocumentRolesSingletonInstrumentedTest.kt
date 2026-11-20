package com.rafaelpaula.beamdocs.core.di

import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.rafaelpaula.beamdocs.HiltGraphTest
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreation
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentMaintenance
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Every document role comes from the production `RepositoryModule` as one instance (B1): the
 * `@Singleton` sits on [DocumentsRepositoryImpl] and each role binding is unscoped. Two instances
 * would split the in-process state the roles share. Run it as `HiltGraphTestRunner` describes.
 */
@HiltAndroidTest
@HiltGraphTest
class DocumentRolesSingletonInstrumentedTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var queries: DocumentQueries
    @Inject lateinit var commands: DocumentCommands
    @Inject lateinit var creation: DocumentCreation
    @Inject lateinit var pendingDocuments: PendingDocuments
    @Inject lateinit var ocrState: DocumentOcrState
    @Inject lateinit var deletion: DocumentDeletion
    @Inject lateinit var maintenance: DocumentMaintenance

    @Before
    fun inject() {
        // The graph asks for WorkManager, which ScannerApp configures; the test application does
        // not, so an in-memory test WorkManager stands in and nothing touches the app's queue.
        WorkManagerTestInitHelper.initializeTestWorkManager(
            ApplicationProvider.getApplicationContext(),
            Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        )
        hilt.inject()
    }

    @Test
    fun everyDocumentRoleIsTheSameRepositoryInstance() {
        val first: Any = queries
        assertTrue("the roles are bound to DocumentsRepositoryImpl", first is DocumentsRepositoryImpl)
        listOf<Any>(commands, creation, pendingDocuments, ocrState, deletion, maintenance).forEach { role ->
            assertSame(first, role)
        }
    }
}
