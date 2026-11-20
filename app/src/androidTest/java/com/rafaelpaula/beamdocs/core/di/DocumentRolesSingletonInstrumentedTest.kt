package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.RequiresHiltGraphRunner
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
 * would split the in-process state the roles share. Runs under `HiltGraphTestRunner`.
 */
@HiltAndroidTest
class DocumentRolesSingletonInstrumentedTest {

    @get:Rule(order = 0)
    val requiresHiltGraphRunner = RequiresHiltGraphRunner()

    @get:Rule(order = 1)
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
