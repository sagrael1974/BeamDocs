package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.PsiErrorElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every case here is a defect class the previous hand-rolled scanner got wrong, or a construct the
 * composable gates must not choke on. Both gates share this analyzer, so both share these tests.
 */
class KotlinSourceAnalyzerTest {

    @Test
    fun trailingCommaDoesNotAddAParameter() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                private val first: First,
                private val second: Second,
            )
            """
        )

        assertEquals(2, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun functionTypeParametersDoNotSwallowLaterParameters() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                private val onEvent: (Int) -> Unit,
                private val second: Second,
                private val third: Third
            )
            """
        )

        assertEquals(3, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun genericArgumentsCountAsOneParameter() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                private val values: Map<String, List<Pair<Int, Int>>>,
                private val second: Second
            )
            """
        )

        assertEquals(2, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun lambdaDefaultValuesWithCommasCountAsOneParameter() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                private val reducer: (Int, Int) -> Int = { left, right -> left + right },
                private val second: Second
            )
            """
        )

        assertEquals(2, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun commasInCommentsAndStringsAreIgnored() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                // first, second, third
                private val separator: String = "a, b, c", /* d, e */
                private val second: Second
            )
            """
        )

        assertEquals(2, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun constructorsWithoutInjectAreNotReported() {
        val model = analyze(
            """
            class Subject(private val first: First)
            """
        )

        assertTrue(model.injectedConstructors.isEmpty())
    }

    @Test
    fun composableLineCountSpansFunKeywordToClosingBrace() {
        val model = analyze(
            """
            @Composable
            fun Subject() {
                val value = 1
            }
            """
        )

        val composable = model.composables.single()
        assertEquals("Subject", composable.name)
        assertEquals(3, composable.lineCount)
    }

    @Test
    fun annotationsAndCommentsAreNotCountedTowardsComposableLength() {
        val model = analyze(
            """
            // leading comment
            @Composable
            @Suppress("LongMethod")
            fun Subject() = Unit
            """
        )

        assertEquals(1, model.composables.single().lineCount)
    }

    @Test
    fun privateNestedAndLocalComposablesAreAllReported() {
        val model = analyze(
            """
            object Host {
                @Composable
                private fun Inner() {
                    @Composable
                    fun Local() = Unit
                }
            }
            """
        )

        assertEquals(
            listOf("Host.Inner", "Host.Inner.Local"),
            model.composables.map { it.name }.sorted(),
        )
    }

    @Test
    fun previewComposablesAreParsedAndFlagged() {
        val model = analyze(
            """
            @Preview
            @Composable
            private fun SubjectPreview() = Unit
            """
        )

        assertTrue(model.composables.single().isPreview)
    }

    @Test
    fun overloadedComposablesGetDistinctNames() {
        val model = analyze(
            """
            @Composable
            fun Subject() = Unit

            @Composable
            fun Subject(value: Int) = Unit
            """
        )

        assertEquals(listOf("Subject", "Subject#2"), model.composables.map { it.name })
    }

    @Test
    fun composableParametersCountTrailingCommasAndFunctionTypesOnce() {
        val model = analyze(
            """
            @Composable
            fun Subject(
                modifier: Modifier = Modifier,
                onClick: () -> Unit,
                state: SubjectState,
            ) = Unit
            """
        )

        assertEquals(3, model.composables.single().parameterCount)
    }

    @Test
    fun windowsLineEndingsAreAccepted() {
        val model = KotlinSourceAnalyzer.analyze(
            sourceKey = "Subject.kt",
            source = "@Composable\r\nfun Subject() {\r\n    val value = 1\r\n}\r\n",
        )

        assertEquals(3, model.composables.single().lineCount)
    }

    @Test
    fun sqlSplitAcrossConcatenatedLiteralsIsReadAsOneStatement() {
        val model = analyze(
            """
            fun migrate(db: Db) {
                db.execSQL(
                    "INSERT OR IGNORE INTO " +
                        "pending_artifact_locators (artifactId, locator) " +
                        "SELECT r.artifactId, t.locator FROM owners t"
                )
            }
            """
        )

        val statement = model.sqlStatements.single()
        assertEquals(SqlVerb.INSERT, statement.verb)
        assertEquals(setOf("pending_artifact_locators"), statement.writeTargets)
    }

    @Test
    fun everyInsertFormNamesItsWriteTarget() {
        val model = analyze(
            """
            fun migrate(db: Db) {
                db.execSQL("INSERT INTO t_plain (a) VALUES (1)")
                db.execSQL("INSERT OR IGNORE INTO t_ignore (a) VALUES (1)")
                db.execSQL("insert or replace into t_replace (a) values (1)")
                db.execSQL("INSERT INTO t_select (a) SELECT a FROM other")
                db.execSQL("REPLACE INTO t_replace_into (a) VALUES (1)")
            }
            """
        )

        assertEquals(
            listOf("t_plain", "t_ignore", "t_replace", "t_select", "t_replace_into"),
            model.sqlStatements.flatMap { it.writeTargets },
        )
    }

    /** `UPDATE a SET x = (SELECT y FROM b)` writes `a` and reads `b`. Only `a` is a write. */
    @Test
    fun anUpdateNamesTheTableItWritesAndNotTheOneItReads() {
        val model = analyze(
            """
            fun migrate(db: Db) {
                db.execSQL(
                    "UPDATE written AS t SET locator = " +
                        "(SELECT r.locator FROM only_read r WHERE r.id = t.id)"
                )
            }
            """
        )

        assertEquals(setOf("written"), model.sqlStatements.single().writeTargets)
    }

    @Test
    fun aSelectIsNotAWriteHoweverManyTablesItNames() {
        val model = analyze(
            """
            fun read(db: Db) {
                db.query("SELECT locator FROM pending_artifact_locators WHERE artifactId = 1")
            }
            """
        )

        val statement = model.sqlStatements.single()
        assertEquals(SqlVerb.SELECT, statement.verb)
        assertTrue(statement.writeTargets.isEmpty())
    }

    /** A target only known at runtime must stay reportable, not collapse into no target at all. */
    @Test
    fun anInterpolatedTableNameStaysVisibleAsAWrite() {
        val model = analyze(
            """
            fun migrate(db: Db, owner: Owner) {
                db.execSQL("INSERT INTO ${'$'}{owner.table} (a) VALUES (1)")
            }
            """
        )

        assertEquals(
            setOf(SqlGrammar.INTERPOLATED_NAME),
            model.sqlStatements.single().writeTargets,
        )
    }

    @Test
    fun aStatementCarriesTheDeclarationItSitsIn() {
        val model = analyze(
            """
            class Subject {
                companion object {
                    val MIGRATION = object : Migration() {
                        fun rewrite(db: Db) {
                            db.execSQL("INSERT INTO t (a) VALUES (1)")
                        }
                    }
                }
            }
            """
        )

        assertEquals("Subject.Companion.MIGRATION.rewrite", model.sqlStatements.single().declarationPath)
    }

    /**
     * User-facing strings start with SQL verbs all the time. None of them may produce a write, and
     * "Update failed" in particular must not name `failed` as a written table.
     */
    @Test
    fun proseIsNeverReadAsAWrite() {
        val model = analyze(
            """
            fun label(): String {
                val message = "Delete this document?"
                val failure = "Update failed"
                val insert = "Insert the page here"
                return message + failure + insert + " Select a folder from the list."
            }
            """
        )

        assertTrue(model.sqlStatements.none { it.writeTargets.isNotEmpty() })
        assertTrue(model.sqlStatements.none { it.verb == SqlVerb.UPDATE })
        assertTrue(model.sqlStatements.none { it.verb == SqlVerb.INSERT })
    }

    @Test
    fun aDaoFunctionReportsItsAnnotationsAndReferencedTypes() {
        val model = analyze(
            """
            interface EscrowDao {
                @Insert
                suspend fun insert(entity: PendingArtifactLocatorEntity)

                @Query("SELECT locator FROM pending_artifact_locators")
                suspend fun read(): List<String>
            }
            """
        )

        val function = model.roomFunctions.single { it.name == "insert" }
        assertEquals(setOf("Insert"), function.annotations)
        assertTrue(function.referencedTypes.contains("PendingArtifactLocatorEntity"))
    }

    /**
     * The shape a call-matching regex cannot see. `ids.forEach(repository::deleteDocument)` deletes
     * every document in the list and contains no `.deleteDocument(` anywhere in the file.
     */
    @Test
    fun aCallableReferenceIsAMemberUsageWithAReceiver() {
        val model = analyze(
            """
            class Subject(private val repository: Repository) {
                fun deleteAll(ids: List<Long>) = ids.forEach(repository::deleteDocument)
            }
            """
        )

        val usage = model.memberUsages.single { it.name == "deleteDocument" }
        assertTrue(usage.isCallableReference)
        assertEquals("repository", usage.receiver)
    }

    @Test
    fun aQualifiedCallKeepsItsReceiverAndABareCallHasNone() {
        val model = analyze(
            """
            class Subject(private val repository: Repository) {
                suspend fun delete(id: Long) {
                    repository.deleteDocument(id)
                    deleteDocument(id)
                }

                private fun deleteDocument(id: Long) = Unit
            }
            """
        )

        val usages = model.memberUsages.filter { it.name == "deleteDocument" && !it.isCallableReference }
        assertEquals(listOf("repository", null), usages.map { it.receiver })
    }

    @Test
    fun aUsageKnowsTheNamedFunctionItSitsIn() {
        val model = analyze(
            """
            class Subject(private val deleter: Deleter) {
                suspend fun deleteOne(id: Long) = deleter.delete(id)

                suspend fun cleanup(ids: List<Long>) {
                    ids.forEach { id -> deleter.delete(id) }
                    ids.forEach(deleter::delete)
                }
            }
            """
        )

        val usages = model.memberUsages.filter { it.receiver == "deleter" }
        assertEquals(listOf("deleteOne", "cleanup", "cleanup"), usages.sortedBy { it.line }.map { it.enclosingFunction })
    }

    @Test
    fun importsAreReportedByFullyQualifiedName() {
        val model = analyze(
            """
            package com.example

            import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion

            class Subject
            """
        )

        assertTrue(
            "com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion" in model.imports
        )
    }

    @Test
    fun leadingBomAndCrlfAreNormalizedByBothEntryPoints() {
        val source = "package a.b\r\n\r\nimport x.Y\r\n\r\nclass C\r\n"
        val withBom = "\uFEFF$source"

        val file = KotlinSourceAnalyzer.parse("Subject.kt", withBom)
        assertEquals("a.b", file.packageFqName.asString())
        assertTrue(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).isEmpty())

        val model = KotlinSourceAnalyzer.analyze("Subject.kt", withBom)
        assertEquals(setOf("x.Y"), model.imports)
        assertEquals(KotlinSourceAnalyzer.analyze("Subject.kt", source), model)
    }

    @Test
    fun bomAwayFromTheStartIsKept() {
        val file = KotlinSourceAnalyzer.parse("Subject.kt", "package a.b\n\nval x = 1 // \uFEFFkept\n")

        assertTrue("\uFEFFkept" in file.text)
    }

    private fun analyze(source: String) =
        KotlinSourceAnalyzer.analyze(sourceKey = "Subject.kt", source = source.trimIndent())
}
