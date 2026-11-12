package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * BK0a: `MIGRATION_34_35` on real SQLite, alone and as the 33 -> 35 chain. Every row keeps its
 * `analysisType` and `category` and every other table stays as it was; every document becomes
 * `typeSource = AUTO`, because schema 34 cannot tell a manual type from an analysis (DQ10).
 */
@RunWith(AndroidJUnit4::class)
class Migration34To35Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun migrate34To35KeepsTypeAndCategoryAndMarksEveryRowAuto() {
        val before = givenADatabase(34) { db -> populate(db) }

        val db = helper.runMigrationsAndValidate(TEST_DB, 35, true, AppDatabase.MIGRATION_34_35)

        assertEquals(35, db.version)
        assertEquals(TYPES, typesOf(db))
        assertEquals(listOf("AUTO", "AUTO", "AUTO"), typeSourcesOf(db))
        assertOnlyTheMarkerWasAdded(before, Version33Rows.contents { sql -> db.query(sql) })
    }

    @Test
    fun migrate33To35ChainKeepsTypeAndCategoryAndMarksEveryRowAuto() {
        givenADatabase(33) { db -> populate(db) }

        val db = helper.runMigrationsAndValidate(TEST_DB, 35, true, *AppDatabase.ALL_MIGRATIONS)

        assertEquals(35, db.version)
        assertEquals(TYPES, typesOf(db))
        assertEquals(listOf("AUTO", "AUTO", "AUTO"), typeSourcesOf(db))
    }

    @Test
    fun aMigratedDatabaseOpensInRoomWithAutoProvenance() = runBlocking {
        givenADatabase(34) { db -> populate(db) }
        helper.runMigrationsAndValidate(TEST_DB, 35, true, AppDatabase.MIGRATION_34_35).close()

        val room = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DB)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .build()
        try {
            val document = requireNotNull(room.documentsDao().getById(1L))
            assertEquals("INSURANCE" to "insurance", document.analysisType to document.category)
            assertEquals(DocumentTypeSource.AUTO, document.typeSource)
        } finally {
            room.close()
        }
    }

    private fun assertOnlyTheMarkerWasAdded(before: Map<String, List<String>>, after: Map<String, List<String>>) {
        assertEquals(before.keys, after.keys)
        after.forEach { (table, rows) ->
            val expected = before.getValue(table).let { old ->
                if (table == "documents") old.map { "$it|typeSource=s:AUTO" }.sorted() else old
            }
            assertEquals("$table keeps its rows", expected, rows)
        }
    }

    /** Three documents: a type with its category, a type without one, and no type at all. */
    private fun populate(db: SupportSQLiteDatabase) {
        Version33Rows.folder(db, id = 3L, name = "Bills")
        (1L..3L).forEach { id -> Version33Rows.document(db, id = id, folderId = 3L) }
        db.execSQL("UPDATE documents SET analysisType = 'INSURANCE', category = 'insurance' WHERE id = 1")
        db.execSQL("UPDATE documents SET analysisType = 'BANK', category = NULL WHERE id = 2")
        Version33Rows.reminder(db, reminderId = "r1", documentId = 1L)
        Version33Rows.correctionMemoryRule(db, ruleId = "rule-1")
    }

    private fun typesOf(db: SupportSQLiteDatabase): List<String> =
        db.query("SELECT id, analysisType, category FROM documents ORDER BY id").use { cursor ->
            buildList {
                while (cursor.moveToNext()) add("${cursor.getLong(0)}:${cursor.getString(1)}:${cursor.getString(2)}")
            }
        }

    private fun typeSourcesOf(db: SupportSQLiteDatabase): List<String> =
        db.query("SELECT typeSource FROM documents ORDER BY id").use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }

    private fun givenADatabase(version: Int, seed: (SupportSQLiteDatabase) -> Unit): Map<String, List<String>> {
        val db = helper.createDatabase(TEST_DB, version)
        try {
            seed(db)
            return Version33Rows.contents { sql -> db.query(sql) }
        } finally {
            db.close()
        }
    }

    private companion object {
        const val TEST_DB = "migration-34-35-test"
        val TYPES = listOf("1:INSURANCE:insurance", "2:BANK:null", "3:null:null")
    }
}
