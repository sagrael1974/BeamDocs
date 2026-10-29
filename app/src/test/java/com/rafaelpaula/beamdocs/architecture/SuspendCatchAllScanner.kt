package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtBreakExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCatchClause
import org.jetbrains.kotlin.psi.KtClassInitializer
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtContinueExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFunction
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtIsExpression
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPropertyAccessor
import org.jetbrains.kotlin.psi.KtReturnExpression
import org.jetbrains.kotlin.psi.KtThrowExpression
import org.jetbrains.kotlin.psi.KtTryExpression
import org.jetbrains.kotlin.psi.KtValueArgument

/**
 * Finds the places where suspend code can swallow its own cancellation: a catch of `Exception` or
 * `Throwable`, or a `runCatching`, inside a suspend context that does not hand the cancellation on.
 *
 * Kotlin delivers cancellation as a `CancellationException`, so a catch-all that returns normally
 * turns "the caller is gone" into "the work failed": a cancelled screen shows an error, a cancelled
 * commit reads as a rollback. The accepted ways out are listed on [Propagation].
 *
 * This analyzer parses and does not resolve. "Suspend context" therefore means: the nearest
 * enclosing named function is `suspend`, or the nearest lambda that decides it is the block of a
 * known coroutine builder ([SUSPEND_LAMBDA_CALLS]) or a property typed `suspend ...`. Any other
 * lambda is read as inline and belongs to its enclosing function, which is right for `let`, `use`,
 * `forEach` and the like. Two consequences a reader must know:
 * - a Flow operator block (`map`, `onEach`, ...) is not recognised on its own: its name is shared
 *   with the inline collection operators, so it counts only inside a suspend function;
 * - a non-inline, non-suspend lambda inside a suspend function counts unless its call is listed
 *   in [NON_SUSPEND_LAMBDA_CALLS].
 */
internal object SuspendCatchAllScanner {

    fun sitesIn(sourceKey: String, source: String): List<SuspendCatchAllSite> {
        val normalized = source.replace("\r\n", "\n").replace('\r', '\n')
        val file = KotlinSourceAnalyzer.parse(sourceKey, normalized)

        val catches = PsiTreeUtil.findChildrenOfType(file, KtCatchClause::class.java)
            .filter { clause -> clause.caughtTypeName() in CATCH_ALL_TYPES }
            .map { clause -> clause to clause.propagation() }
        val runCatchings = PsiTreeUtil.findChildrenOfType(file, KtCallExpression::class.java)
            .filter { call -> call.calleeName() == RUN_CATCHING }
            .map { call -> call to Propagation.NONE }

        val ordinals = mutableMapOf<String, Int>()
        return (catches + runCatchings)
            .filter { (element, _) -> element.isInSuspendContext() }
            .sortedBy { (element, _) -> element.textRange.startOffset }
            .map { (element, propagation) ->
                val function = declarationPathOf(element)
                val kind = when (element) {
                    is KtCatchClause -> "catch ${element.caughtTypeName()}"
                    else -> RUN_CATCHING
                }
                SuspendCatchAllSite(
                    sourceKey = sourceKey,
                    line = normalized.substring(0, element.textRange.startOffset).count { it == '\n' } + 1,
                    function = function,
                    kind = kind,
                    ordinal = ordinals.merge(function, 1, Int::plus) ?: 1,
                    propagation = propagation,
                )
            }
    }

    private fun KtCatchClause.caughtTypeName(): String? =
        catchParameter?.typeReference?.text?.substringAfterLast('.')

    /** How this catch hands cancellation on, checked in the order a reader would look. */
    private fun KtCatchClause.propagation(): Propagation {
        if (precedingCancellationCatchRethrows()) return Propagation.SIBLING_CANCELLATION_CATCH
        val statements = bodyStatements()
        val caught = catchParameter?.name ?: return Propagation.NONE
        return when {
            statements.firstOrNull()?.isEnsureActiveCall() == true -> Propagation.ENSURE_ACTIVE_FIRST
            statements.firstOrNull()?.isCancellationGuard(caught) == true -> Propagation.IS_CANCELLATION_GUARD
            rethrowsUnconditionally(caught) -> Propagation.RETHROWS_CAUGHT
            else -> Propagation.NONE
        }
    }

    /** `catch (e: CancellationException) { ...; throw e }` placed before this catch in the same try. */
    private fun KtCatchClause.precedingCancellationCatchRethrows(): Boolean {
        val tryExpression = parent as? KtTryExpression ?: return false
        return tryExpression.catchClauses
            .takeWhile { clause -> clause !== this }
            .any { clause ->
                val name = clause.catchParameter?.name
                clause.caughtTypeName() == CANCELLATION_TYPE &&
                    name != null &&
                    clause.rethrowsUnconditionally(name)
            }
    }

    /**
     * The last top-level statement is `throw <caught>`, and nothing in the body can leave the catch
     * before it. A `return@label` inside a nested lambda leaves only that lambda and is allowed.
     */
    private fun KtCatchClause.rethrowsUnconditionally(caught: String): Boolean {
        val body = catchBody ?: return false
        val last = bodyStatements().lastOrNull() as? KtThrowExpression ?: return false
        if (last.thrownExpression?.text != caught) return false
        return PsiTreeUtil.findChildrenOfAnyType(
            body,
            KtReturnExpression::class.java,
            KtBreakExpression::class.java,
            KtContinueExpression::class.java,
        ).none { jump -> jump.leavesCatchBody(body) }
    }

    private fun PsiElement.leavesCatchBody(body: PsiElement): Boolean =
        generateSequence(parent) { it.parent }
            .takeWhile { node -> node !== body }
            .none { node -> node is KtLambdaExpression || node is KtFunction }

    private fun KtCatchClause.bodyStatements(): List<KtExpression> =
        (catchBody as? KtBlockExpression)?.statements.orEmpty()

    private fun KtExpression.isEnsureActiveCall(): Boolean {
        val call = when (this) {
            is KtCallExpression -> this
            is KtDotQualifiedExpression -> selectorExpression as? KtCallExpression
            else -> null
        }
        return call?.calleeName() == ENSURE_ACTIVE
    }

    /** `if (e is CancellationException) throw e`, with no `else`. */
    private fun KtExpression.isCancellationGuard(caught: String): Boolean {
        val guard = this as? KtIfExpression ?: return false
        if (guard.`else` != null) return false
        val condition = guard.condition as? KtIsExpression ?: return false
        if (condition.isNegated) return false
        if (condition.leftHandSide.text != caught) return false
        if (condition.typeReference?.text?.substringAfterLast('.') != CANCELLATION_TYPE) return false
        val then = guard.then
        val thrown = (then as? KtThrowExpression)
            ?: (then as? KtBlockExpression)?.statements?.singleOrNull() as? KtThrowExpression
        return thrown?.thrownExpression?.text == caught
    }

    private fun PsiElement.isInSuspendContext(): Boolean {
        var node: PsiElement? = parent
        while (node != null) {
            when (node) {
                is KtNamedFunction -> return node.hasModifier(KtTokens.SUSPEND_KEYWORD)
                is KtLambdaExpression -> node.suspendDecision()?.let { decided -> return decided }
                is KtPropertyAccessor, is KtClassInitializer, is KtClassOrObject -> return false
            }
            node = node.parent
        }
        return false
    }

    /** `true` or `false` when this lambda decides the context, `null` when it inherits it. */
    private fun KtLambdaExpression.suspendDecision(): Boolean? {
        val property = parent as? KtProperty
        if (property != null) {
            return property.typeReference?.text?.trimStart()?.startsWith("suspend") == true
        }
        val callName = enclosingCallOf(this)?.calleeName() ?: return null
        return when (callName) {
            in SUSPEND_LAMBDA_CALLS -> true
            in NON_SUSPEND_LAMBDA_CALLS -> false
            else -> null
        }
    }

    /** The call this lambda is an argument of: trailing `f { }` or `f(block = { })`. */
    private fun enclosingCallOf(lambda: KtLambdaExpression): KtCallExpression? {
        val argument = lambda.parent as? KtLambdaArgument
            ?: lambda.parent as? KtValueArgument
            ?: return null
        return PsiTreeUtil.getParentOfType(argument, KtCallExpression::class.java)
    }

    private fun KtCallExpression.calleeName(): String? =
        (calleeExpression as? KtNameReferenceExpression)?.getReferencedName()

    /**
     * `ClassName.functionName`, outermost first. Lambdas belong to their function; anonymous
     * objects add no segment, so the key survives a reshaped `object :` expression.
     */
    private fun declarationPathOf(element: PsiElement): String =
        generateSequence(element) { it.parent }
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
            .ifEmpty { "<file>" }

    private val CATCH_ALL_TYPES = setOf("Exception", "Throwable")
    private const val CANCELLATION_TYPE = "CancellationException"
    private const val RUN_CATCHING = "runCatching"
    private const val ENSURE_ACTIVE = "ensureActive"

    /** Calls whose lambda runs as a coroutine, wherever the call itself sits. */
    private val SUSPEND_LAMBDA_CALLS = setOf(
        "launch", "async", "runBlocking", "flow", "channelFlow", "callbackFlow", "produce",
        "LaunchedEffect", "produceState", "liveData",
        "withContext", "coroutineScope", "supervisorScope", "withTimeout", "withTimeoutOrNull",
    )

    /** Calls whose lambda cannot suspend, so a cancellation cannot arise inside it. */
    private val NON_SUSPEND_LAMBDA_CALLS = setOf(
        "suspendCancellableCoroutine", "suspendCoroutine", "invokeOnCancellation",
        "invokeOnCompletion", "runCatchingNonSuspending",
    )
}

internal data class SuspendCatchAllSite(
    val sourceKey: String,
    val line: Int,
    val function: String,
    val kind: String,
    /** 1 for the first site of [function] in source order; keeps the key free of line numbers. */
    val ordinal: Int,
    val propagation: Propagation,
) {
    val baselineKey: String get() = "$sourceKey|$function|$kind|#$ordinal"
}

/** The shapes the gate accepts as handing cancellation on. */
internal enum class Propagation {
    /** `catch (e: CancellationException) { throw e }` before the catch-all in the same `try`. */
    SIBLING_CANCELLATION_CATCH,

    /** The catch-all starts with `ensureActive()`: rethrows only if this coroutine is cancelled. */
    ENSURE_ACTIVE_FIRST,

    /** The catch-all starts with `if (e is CancellationException) throw e`. */
    IS_CANCELLATION_GUARD,

    /** The catch-all ends in an unconditional `throw e` of the caught value. */
    RETHROWS_CAUGHT,

    /** Swallows cancellation. Every `runCatching` in a suspend context lands here. */
    NONE,
}
