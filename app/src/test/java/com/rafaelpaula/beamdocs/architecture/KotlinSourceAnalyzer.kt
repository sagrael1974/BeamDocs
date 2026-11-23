package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.cli.jvm.compiler.IdeaStandaloneExecutionSetup
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreApplicationEnvironment
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreApplicationEnvironmentMode
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreProjectEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.Disposable
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.idea.KotlinFileType
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.parsing.KotlinParserDefinition
import org.jetbrains.kotlin.psi.KtAnnotated
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCallableReferenceExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtEscapeStringTemplateEntry
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtLiteralStringTemplateEntry
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtPrimaryConstructor
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtSecondaryConstructor
import org.jetbrains.kotlin.psi.KtStringTemplateEntry
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

/**
 * Single Kotlin source analyzer behind every architecture size gate.
 *
 * The gates previously counted constructor parameters by hand, which over-counted on a trailing
 * comma and under-counted whenever a function-type parameter's `->` was read as a closing generic
 * bracket. Rather than repair that scanner and add a second one for composables, both gates read
 * one PSI model. See ADR-7 in `docs/design/ARCHITECTURE_REVISION_PLAN.md` for the measurement
 * semantics this implements.
 */
internal object KotlinSourceAnalyzer {

    /**
     * The parsed file behind [analyze], for a gate that needs a shape the model does not
     * carry. Normalization matches [analyze] so a CRLF source parses the same way.
     */
    fun parse(sourceKey: String, source: String): KtFile =
        psiFactory.createFile(sourceKey.substringAfterLast('/'), normalize(source))

    /**
     * Line endings become `\n` and one leading UTF-8 BOM is dropped: the Kotlin lexer reads
     * U+FEFF as a bad character and loses the `package` header. A U+FEFF elsewhere is content.
     */
    private fun normalize(source: String): String =
        source.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')

    fun analyze(sourceKey: String, source: String): KotlinSourceModel {
        val normalized = normalize(source)
        val file = psiFactory.createFile(sourceKey.substringAfterLast('/'), normalized)
        val lineStarts = lineStartsOf(normalized)

        return KotlinSourceModel(
            sourceKey = sourceKey,
            imports = importsIn(file),
            injectedConstructors = injectedConstructorsIn(sourceKey, file),
            composables = composablesIn(sourceKey, file, lineStarts),
            topLevel = topLevelCountsIn(file),
            mentionsComposable = COMPOSABLE_MARKER in normalized,
            sqlStatements = sqlStatementsIn(sourceKey, file, lineStarts),
            roomFunctions = roomFunctionsIn(sourceKey, file),
            memberUsages = memberUsagesIn(sourceKey, file, lineStarts),
        )
    }

    fun nameReferences(sourceKey: String, source: String, name: String): List<Int> {
        val normalized = normalize(source)
        val file = psiFactory.createFile(sourceKey.substringAfterLast('/'), normalized)
        val lineStarts = lineStartsOf(normalized)
        return PsiTreeUtil.findChildrenOfType(file, KtNameReferenceExpression::class.java)
            .filter { it.getReferencedName() == name }
            .map { lineOf(it.textRange.startOffset, lineStarts) }
    }

    private fun importsIn(file: KtFile): Set<String> =
        file.importDirectives.mapNotNull { it.importedFqName?.asString() }.toSet()

    /**
     * Every place a named member is *used*: called as `receiver.name(...)` or `name(...)`, and
     * referenced as `receiver::name` or `::name`.
     *
     * The callable reference is the half a text scanner always misses. `ids.forEach(repo::delete)`
     * calls `delete` on every element and contains no `.delete(` anywhere, so a gate written as a
     * call-shaped regex reads the file as clean. Both shapes are one usage here, told apart by
     * [MemberUsage.isCallableReference] for gates that care.
     *
     * [MemberUsage.receiver] is source text, not a resolved type -- this analyzer parses, it does
     * not resolve. A gate that needs to know *which* `deleteDocument` was called cannot learn it
     * from here and must say so.
     */
    private fun memberUsagesIn(
        sourceKey: String,
        file: KtFile,
        lineStarts: List<Int>,
    ): List<MemberUsage> {
        val calls = PsiTreeUtil.findChildrenOfType(file, KtCallExpression::class.java)
            .mapNotNull { call ->
                val name = (call.calleeExpression as? KtNameReferenceExpression)
                    ?.getReferencedName()
                    ?: return@mapNotNull null
                MemberUsage(
                    sourceKey = sourceKey,
                    line = lineOf(call.textRange.startOffset, lineStarts),
                    name = name,
                    receiver = receiverTextOf(call),
                    isCallableReference = false,
                    enclosingFunction = enclosingFunctionOf(call),
                )
            }
        val references =
            PsiTreeUtil.findChildrenOfType(file, KtCallableReferenceExpression::class.java)
                .map { reference ->
                    MemberUsage(
                        sourceKey = sourceKey,
                        line = lineOf(reference.textRange.startOffset, lineStarts),
                        name = reference.callableReference.getReferencedName(),
                        receiver = reference.receiverExpression?.text,
                        isCallableReference = true,
                        enclosingFunction = enclosingFunctionOf(reference),
                    )
                }
        return calls + references
    }

    /** The innermost named function around [element]; a lambda belongs to the function it is in. */
    private fun enclosingFunctionOf(element: PsiElement): String? =
        PsiTreeUtil.getParentOfType(element, KtNamedFunction::class.java)?.name

    /** The `x` of `x.name(...)`, and nothing for a call with no explicit receiver. */
    private fun receiverTextOf(call: KtCallExpression): String? =
        (call.parent as? KtDotQualifiedExpression)
            ?.takeIf { qualified -> qualified.selectorExpression === call }
            ?.receiverExpression
            ?.text

    /**
     * Every SQL statement written as a string literal, with its write target resolved.
     *
     * SQL in this repo is assembled from concatenated literals across several lines, so a scanner
     * that reads one line at a time cannot see `"INSERT INTO " + "some_table"` at all. The
     * reconstruction here is structural: it takes the outermost expression a string literal belongs
     * to -- through `+`, parentheses and `trimIndent()` -- and renders every template entry under it
     * in order. An interpolated value becomes a `?` placeholder, because it is not
     * knowable here and pretending otherwise would invent a table name.
     */
    private fun sqlStatementsIn(
        sourceKey: String,
        file: KtFile,
        lineStarts: List<Int>,
    ): List<SqlStatementDeclaration> {
        val roots = PsiTreeUtil.findChildrenOfType(file, KtStringTemplateExpression::class.java)
            .map { literal -> outermostStringExpressionOf(literal) }
            .distinctBy { expression -> expression.textRange.startOffset }

        return roots.flatMap { expression ->
            SqlGrammar.statementsOf(renderStringExpression(expression)).map { statement ->
                SqlStatementDeclaration(
                    sourceKey = sourceKey,
                    line = lineOf(expression.textRange.startOffset, lineStarts),
                    declarationPath = declarationPathOf(expression),
                    verb = statement.verb,
                    writeTargets = statement.writeTargets,
                )
            }
        }
    }

    /**
     * Room DAO functions with the annotations and referenced types a write gate needs. Reported for
     * every DAO function, so a gate can state its own rule instead of this class guessing one.
     */
    private fun roomFunctionsIn(sourceKey: String, file: KtFile): List<RoomFunctionDeclaration> =
        PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java)
            .filter { function -> function.annotationEntries.isNotEmpty() }
            .map { function ->
                RoomFunctionDeclaration(
                    sourceKey = sourceKey,
                    name = function.name ?: "<anonymous>",
                    annotations = function.annotationEntries
                        .mapNotNull { entry -> entry.shortName?.asString() }
                        .toSet(),
                    referencedTypes = referencedTypeNamesOf(function),
                )
            }

    /** Parameter and return types, unwrapped from generics: `List<FooEntity>` yields `FooEntity`. */
    private fun referencedTypeNamesOf(function: KtNamedFunction): Set<String> {
        val typeText = buildString {
            function.valueParameters.forEach { parameter ->
                append(parameter.typeReference?.text.orEmpty())
                append(' ')
            }
            append(function.typeReference?.text.orEmpty())
        }
        return TYPE_NAME_PATTERN.findAll(typeText).map { it.value }.toSet()
    }

    /**
     * Walks out of the literal to the whole expression it is part of. Stopping at the literal would
     * split one statement into fragments; stopping too late would merge two unrelated arguments.
     */
    private fun outermostStringExpressionOf(literal: KtStringTemplateExpression): KtExpression {
        var current: KtExpression = literal
        while (true) {
            val parent = current.parent
            val next: KtExpression? = when {
                parent is KtBinaryExpression &&
                    parent.operationToken == KtTokens.PLUS -> parent

                parent is KtParenthesizedExpression -> parent

                parent is KtDotQualifiedExpression &&
                    parent.receiverExpression === current &&
                    parent.selectorName() in STRING_SHAPING_CALLS -> parent

                else -> null
            }
            current = next ?: return current
        }
    }

    private fun KtDotQualifiedExpression.selectorName(): String? =
        (selectorExpression as? KtCallExpression)?.calleeExpression?.text

    private fun renderStringExpression(expression: KtExpression): String =
        PsiTreeUtil.findChildrenOfType(expression, KtStringTemplateEntry::class.java)
            .joinToString(separator = "") { entry ->
                when (entry) {
                    is KtLiteralStringTemplateEntry -> entry.text
                    is KtEscapeStringTemplateEntry -> entry.unescapedValue
                    // A value only known at runtime. It becomes a named token rather than a gap,
                    // so a write to an interpolated table name stays visible as a write.
                    else -> " ${SqlGrammar.INTERPOLATED_NAME} "
                }
            }

    /**
     * `AppDatabase.Companion.MIGRATION_26_27.escrowAndRewritePendingOwners`, outermost first.
     *
     * Anonymous declarations are skipped rather than named. `val MIGRATION = object : Migration()`
     * is the shape every migration in this repo uses, and letting its unnamed object into the path
     * would add a segment that carries nothing and changes whenever the shape does.
     */
    private fun declarationPathOf(element: PsiElement): String =
        generateSequence<PsiElement>(element) { it.parent }
            .mapNotNull { node ->
                when (node) {
                    is KtNamedFunction -> node.name
                    is KtProperty -> node.name
                    is KtClassOrObject -> node.name
                    else -> null
                }
            }
            .toList()
            .asReversed()
            .joinToString(".")

    private fun injectedConstructorsIn(sourceKey: String, file: KtFile): List<InjectedConstructorDeclaration> {
        val primary = PsiTreeUtil.findChildrenOfType(file, KtPrimaryConstructor::class.java)
        val secondary = PsiTreeUtil.findChildrenOfType(file, KtSecondaryConstructor::class.java)
        return (primary + secondary)
            .filter { constructor -> constructor.hasAnnotationNamed(INJECT_ANNOTATION) }
            .map { constructor ->
                InjectedConstructorDeclaration(
                    sourceKey = sourceKey,
                    className = constructor.containingClassOrObject?.name ?: "<anonymous>",
                    parameterCount = constructor.valueParameters.size,
                )
            }
    }

    private fun composablesIn(
        sourceKey: String,
        file: KtFile,
        lineStarts: List<Int>,
    ): List<ComposableDeclaration> {
        val seenNames = mutableMapOf<String, Int>()
        return PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java)
            .filter { function -> function.hasAnnotationNamed(COMPOSABLE_ANNOTATION) }
            .map { function ->
                val qualifiedName = qualifiedNameOf(function)
                val occurrence = seenNames.merge(qualifiedName, 1, Int::plus) ?: 1
                ComposableDeclaration(
                    sourceKey = sourceKey,
                    name = if (occurrence == 1) qualifiedName else "$qualifiedName#$occurrence",
                    parameterCount = function.valueParameters.size,
                    lineCount = lineCountOf(function, lineStarts),
                    isPreview = function.annotationEntries.any { entry ->
                        entry.shortName?.asString()?.contains(PREVIEW_ANNOTATION) == true
                    },
                )
            }
    }

    /**
     * Top-level declarations counted for the name-independent Compose file gate. `@Preview`
     * functions are left out of both counts, so adding a preview never moves a file across the line.
     */
    private fun topLevelCountsIn(file: KtFile): TopLevelCounts {
        val counted = file.declarations.filterNot { declaration ->
            declaration is KtNamedFunction && declaration.isPreviewFunction()
        }
        return TopLevelCounts(
            total = counted.size,
            composableFunctions = counted.count { declaration ->
                declaration is KtNamedFunction && declaration.hasAnnotationNamed(COMPOSABLE_ANNOTATION)
            },
        )
    }

    private fun KtNamedFunction.isPreviewFunction(): Boolean =
        annotationEntries.any { entry -> entry.shortName?.asString()?.contains(PREVIEW_ANNOTATION) == true }

    /**
     * Physical lines from the `fun` keyword to the end of the body, per ADR-7. A function without a
     * body (expected only in interfaces) measures its declaration.
     */
    private fun lineCountOf(function: KtNamedFunction, lineStarts: List<Int>): Int {
        val startOffset = (function.funKeyword ?: function).textRange.startOffset
        val endOffset = function.textRange.endOffset
        return lineOf(endOffset, lineStarts) - lineOf(startOffset, lineStarts) + 1
    }

    private fun qualifiedNameOf(function: KtNamedFunction): String {
        val segments = generateSequence<PsiElement>(function) { it.parent }
            .mapNotNull { element ->
                when (element) {
                    is KtNamedFunction -> element.name ?: "<anonymous>"
                    is KtClassOrObject -> element.name ?: "<anonymous>"
                    else -> null
                }
            }
            .toList()
            .asReversed()
        return segments.joinToString(".")
    }

    private fun KtAnnotated.hasAnnotationNamed(shortName: String): Boolean =
        annotationEntries.any { entry -> entry.shortName?.asString() == shortName }

    private fun lineStartsOf(source: String): List<Int> {
        val starts = mutableListOf(0)
        source.forEachIndexed { index, character ->
            if (character == '\n') starts += index + 1
        }
        return starts
    }

    private fun lineOf(offset: Int, lineStarts: List<Int>): Int {
        val index = lineStarts.binarySearch(offset)
        return if (index >= 0) index + 1 else -index - 1
    }

    private val TYPE_NAME_PATTERN = Regex("[A-Z][A-Za-z0-9_]*")
    private val STRING_SHAPING_CALLS = setOf("trimIndent", "trimMargin", "toString")

    private const val INJECT_ANNOTATION = "Inject"
    private const val COMPOSABLE_ANNOTATION = "Composable"
    private const val PREVIEW_ANNOTATION = "Preview"
    private const val COMPOSABLE_MARKER = "@Composable"

    private val disposable: Disposable = Disposer.newDisposable("BeamDocsArchitectureGate")

    // Parser-only IntelliJ core environment: a Kotlin application/project environment with the
    // `.kt` file type and parser definition registered, and no compiler configuration, analysis
    // or plugin extensions. It only builds syntax trees, which is all the gates read.
    private val psiFactory: KtPsiFactory by lazy {
        IdeaStandaloneExecutionSetup.doSetup()
        val application = KotlinCoreApplicationEnvironment.create(
            disposable,
            KotlinCoreApplicationEnvironmentMode.Production,
        )
        application.registerFileType(KotlinFileType.INSTANCE, "kt")
        application.registerParserDefinition(KotlinParserDefinition())
        val project = KotlinCoreProjectEnvironment(disposable, application).project
        KtPsiFactory(project, markGenerated = false)
    }
}

internal data class KotlinSourceModel(
    val sourceKey: String = "",
    val imports: Set<String> = emptySet(),
    val injectedConstructors: List<InjectedConstructorDeclaration>,
    val composables: List<ComposableDeclaration>,
    val topLevel: TopLevelCounts = TopLevelCounts(),
    val mentionsComposable: Boolean = false,
    val sqlStatements: List<SqlStatementDeclaration> = emptyList(),
    val roomFunctions: List<RoomFunctionDeclaration> = emptyList(),
    val memberUsages: List<MemberUsage> = emptyList(),
)

/**
 * One use of a named member: `receiver.name(...)`, `name(...)`, `receiver::name` or `::name`.
 *
 * [receiver] is the source text of the qualifier and `null` when there is none. It is deliberately
 * not a type: this analyzer parses without resolution, so two different `deleteDocument` members
 * are indistinguishable here and a gate that needs to tell them apart has to add its own evidence.
 */
internal data class MemberUsage(
    val sourceKey: String,
    val line: Int,
    val name: String,
    val receiver: String?,
    val isCallableReference: Boolean,
    /** The named function the usage sits in, `null` at class or file level. */
    val enclosingFunction: String? = null,
)

/**
 * One SQL statement found in a string literal. [writeTargets] holds the tables the statement writes
 * rows into, which is not the same as the tables it mentions: a table read inside a subquery of an
 * `UPDATE` is not written, and the gates that use this must not confuse the two.
 */
internal data class SqlStatementDeclaration(
    val sourceKey: String,
    val line: Int,
    val declarationPath: String,
    val verb: SqlVerb,
    val writeTargets: Set<String>,
)

internal enum class SqlVerb { INSERT, REPLACE, UPDATE, DELETE, SELECT, SCHEMA, OTHER }

internal data class RoomFunctionDeclaration(
    val sourceKey: String,
    val name: String,
    val annotations: Set<String>,
    val referencedTypes: Set<String>,
)

internal data class InjectedConstructorDeclaration(
    val sourceKey: String,
    val className: String,
    val parameterCount: Int,
)

/**
 * Top-level declarations of one file, `@Preview` functions excluded: all of them, and how many are
 * `@Composable` functions.
 */
internal data class TopLevelCounts(
    val total: Int = 0,
    val composableFunctions: Int = 0,
)

internal data class ComposableDeclaration(
    val sourceKey: String,
    val name: String,
    val parameterCount: Int,
    val lineCount: Int,
    val isPreview: Boolean,
)
