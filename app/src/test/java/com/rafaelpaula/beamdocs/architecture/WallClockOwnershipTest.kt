package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCallableReferenceExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtPackageDirective
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * B3b: production code reads the wall clock only through the injected `java.time.Clock`, which
 * `PlatformModule` provides once as `SystemDefaultZoneClock`. Durations inside the process use the
 * monotonic `TimeSource` instead (B3a).
 *
 * Production code (`main`, `release` and `debug`) may not call or reference
 * `System.currentTimeMillis`, call the zero-argument `now()` of `Instant`, `LocalDate`,
 * `LocalDateTime` or `ZonedDateTime` (or reference `X::now`), use `Clock.system*` or
 * `Clock.System`, or call a zero-argument `Date()`. `now(clock)` and `Date(millis)` read no clock
 * and stay allowed. The gate reads the parsed source, so it also sees a fully qualified receiver
 * (`java.lang.System.currentTimeMillis()`), an aliased import of the receiver, and a member import
 * (`import java.lang.System.currentTimeMillis`, `import java.time.Instant.now`): after a member
 * import a bare call names nothing the gate could see, so the import itself is the violation.
 *
 * `SystemDefaultZoneClock` may be named only where [ALLOWED] says, and a parameter of type `Clock`
 * takes no default: a default is a second place that picks the clock, and it hides a missing
 * injection. Every exception is an exact site with its reason, never a whole file.
 */
class WallClockOwnershipTest {

    @Test
    fun theWallClockIsReadOnlyThroughTheInjectedClock() {
        val files = ProductionSourceCorpus.files(SOURCE_SETS)
        assertTrue(
            "The wall-clock gate scanned ${files.size} files; the corpus is broken.",
            files.size > MIN_EXPECTED_FILES,
        )

        val found = files
            .map { file -> file.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath to file.readText() }
            // Every shape this gate looks for spells one of these names; a file with none of them
            // cannot hold a site, so it is not parsed.
            .filter { (_, text) -> PREFILTER.any { it in text } }
            .flatMap { (sourceKey, text) -> sitesIn(sourceKey, KotlinSourceAnalyzer.parse(sourceKey, text)) }

        val allowed = ALLOWED.map { it.site }
        val missing = allowed.groupingBy { it }.eachCount()
            .filter { (site, expected) -> found.count { it == site } < expected }
            .keys
        assertTrue(
            "The wall-clock gate no longer finds its allowed sites; it may be scanning nothing. " +
                "Missing: $missing",
            missing.isEmpty(),
        )
        assertEquals(
            "Read the wall clock through an injected java.time.Clock (clock.millis(), " +
                "clock.instant(), LocalDate.now(clock)); a Clock parameter takes no default, and " +
                "SystemDefaultZoneClock is named only where PlatformModule and the listed " +
                "construction roots need it.",
            allowed.sortedBy(Site::toString),
            found.sortedBy(Site::toString),
        )
    }

    @Test
    fun theGateSeesEveryShapeOfAWallClockRead() {
        val source = """
            package sample

            import java.lang.System.currentTimeMillis
            import java.time.Clock
            import java.time.Clock.systemUTC
            import java.time.Instant
            import java.time.Instant.now
            import java.time.LocalDate as Day
            import java.util.Date

            class Repository(
                private val clock: Clock = Clock.systemDefaultZone(),
                private val wall: () -> Long = System::currentTimeMillis,
            ) {
                fun call() = System.currentTimeMillis()
                fun qualified() = java.lang.System.currentTimeMillis()
                fun instant() = Instant.now()
                fun aliased() = Day.now()
                fun dateTime() = java.time.LocalDateTime.now()
                fun zoned() = java.time.ZonedDateTime.now()
                fun reference() = Instant::now
                fun utc() = Clock.systemUTC()
                fun date() = Date()
                fun ticks() = kotlin.time.Clock.System.now()
                fun fixed(at: Clock = clock) = SystemDefaultZoneClock.millis()
                fun allowed(clock: Clock) = listOf(Instant.now(clock), Day.now(clock), Date(clock.millis()), System.nanoTime())
            }
        """.trimIndent()

        val shapes = sitesIn(SAMPLE, KotlinSourceAnalyzer.parse(SAMPLE, source)).map { it.declaration to it.shape }

        assertEquals(
            listOf(
                IMPORTS to "import java.lang.System.currentTimeMillis",
                IMPORTS to "import java.time.Clock.systemUTC",
                IMPORTS to "import java.time.Instant.now",
                "Repository" to "default value for clock: Clock",
                "Repository" to "Clock.systemDefaultZone",
                "Repository" to "System::currentTimeMillis",
                "Repository.call" to "System.currentTimeMillis",
                "Repository.qualified" to "System.currentTimeMillis",
                "Repository.instant" to "Instant.now()",
                "Repository.aliased" to "LocalDate.now()",
                "Repository.dateTime" to "LocalDateTime.now()",
                "Repository.zoned" to "ZonedDateTime.now()",
                "Repository.reference" to "Instant::now",
                "Repository.utc" to "Clock.systemUTC",
                "Repository.date" to "Date()",
                "Repository.ticks" to "Clock.System",
                "Repository.fixed" to "default value for at: Clock",
                "Repository.fixed" to SYSTEM_DEFAULT_ZONE_CLOCK,
            ).sortedBy { it.toString() },
            shapes.sortedBy { it.toString() },
        )
    }

    private data class Site(val sourceKey: String, val declaration: String, val shape: String)

    private class Allowed(val site: Site, @Suppress("unused") val reason: String)

    private fun sitesIn(sourceKey: String, file: KtFile): List<Site> {
        // Simple name or alias in this file -> the java type it names.
        val receivers = RECEIVERS.keys.associateBy { it }.toMutableMap()
        val sites = mutableListOf<Site>()
        file.importDirectives.forEach { directive ->
            val imported = directive.importedFqName?.asString() ?: return@forEach
            val owner = RECEIVERS.entries.firstOrNull { (_, fq) -> imported == fq }?.key
            val memberOwner = RECEIVERS.entries.firstOrNull { (_, fq) -> imported.startsWith("$fq.") }?.key
            when {
                owner != null && directive.isAllUnder -> sites += Site(sourceKey, IMPORTS, "import $imported.*")
                owner != null -> directive.aliasName?.let { alias -> receivers[alias] = owner }
                memberOwner != null && isForbiddenMember(memberOwner, imported.substringAfterLast('.')) ->
                    sites += Site(sourceKey, IMPORTS, "import $imported")
            }
        }
        PsiTreeUtil.findChildrenOfType(file, KtNameReferenceExpression::class.java)
            .filterNot { reference -> reference.isInside<KtImportDirective>() || reference.isInside<KtPackageDirective>() }
            .forEach { reference ->
                val name = reference.getReferencedName()
                if (name == SYSTEM_DEFAULT_ZONE_CLOCK) {
                    sites += Site(sourceKey, declarationOf(reference), SYSTEM_DEFAULT_ZONE_CLOCK)
                    return@forEach
                }
                val owner = receivers[name] ?: return@forEach
                shapeOf(owner, reference)?.let { shape -> sites += Site(sourceKey, declarationOf(reference), shape) }
            }
        PsiTreeUtil.findChildrenOfType(file, KtParameter::class.java)
            .filter { parameter -> parameter.hasDefaultValue() }
            .forEach { parameter ->
                val type = parameter.typeReference?.text?.removeSuffix("?")?.substringAfterLast('.')
                if (type == CLOCK) {
                    sites += Site(sourceKey, declarationOf(parameter), "default value for ${parameter.name}: $type")
                }
            }
        return sites
    }

    /** The forbidden shape [reference] (naming [owner]) takes part in, or null for an allowed use. */
    private fun shapeOf(owner: String, reference: KtNameReferenceExpression): String? {
        if (owner == DATE) {
            // `Date()` and `java.util.Date()` alike: the reference is the callee of the call.
            val call = (reference.parent as? KtCallExpression)?.takeIf { it.calleeExpression === reference }
            return if (call != null && call.valueArguments.isEmpty() && call.lambdaArguments.isEmpty()) "Date()" else null
        }
        // A package-qualified receiver (`java.lang.System`, `kotlin.time.Clock`) is one qualifier,
        // whose selector is the reference.
        val qualifier: KtExpression = (reference.parent as? KtDotQualifiedExpression)
            ?.takeIf { it.selectorExpression === reference }
            ?: reference
        (qualifier.parent as? KtCallableReferenceExpression)
            ?.takeIf { it.receiverExpression === qualifier }
            ?.let { callable ->
                val member = callable.callableReference.getReferencedName()
                return if (isForbiddenMember(owner, member)) "$owner::$member" else null
            }
        val dot = (qualifier.parent as? KtDotQualifiedExpression)?.takeIf { it.receiverExpression === qualifier }
            ?: return null
        return when (val selector = dot.selectorExpression) {
            is KtCallExpression -> {
                val member = (selector.calleeExpression as? KtNameReferenceExpression)?.getReferencedName()
                    ?: return null
                when {
                    !isForbiddenMember(owner, member) -> null
                    member == NOW -> if (selector.valueArguments.isEmpty()) "$owner.now()" else null
                    else -> "$owner.$member"
                }
            }
            is KtNameReferenceExpression -> {
                val member = selector.getReferencedName()
                if (isForbiddenMember(owner, member) && member != NOW) "$owner.$member" else null
            }
            else -> null
        }
    }

    private fun isForbiddenMember(owner: String, member: String): Boolean = when (owner) {
        SYSTEM -> member == CURRENT_TIME_MILLIS
        CLOCK -> member.startsWith("system") || member == "System"
        DATE -> false
        else -> member == NOW
    }

    private inline fun <reified T : PsiElement> PsiElement.isInside(): Boolean =
        PsiTreeUtil.getParentOfType(this, T::class.java) != null

    /** The named declarations around [element], outermost first: `Class.function` or `Class.property`. */
    private fun declarationOf(element: PsiElement): String =
        generateSequence(element.parent) { it.parent }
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

    private companion object {
        val SOURCE_SETS = listOf("main", "release", "debug")
        const val MIN_EXPECTED_FILES = 500
        const val IMPORTS = "<imports>"
        const val SAMPLE = "sample/src/main/Sample.kt"
        const val SYSTEM = "System"
        const val CLOCK = "Clock"
        const val DATE = "Date"
        const val NOW = "now"
        const val CURRENT_TIME_MILLIS = "currentTimeMillis"
        const val SYSTEM_DEFAULT_ZONE_CLOCK = "SystemDefaultZoneClock"

        /** Simple name -> fully qualified name of every receiver the gate follows. */
        val RECEIVERS = mapOf(
            SYSTEM to "java.lang.System",
            "Instant" to "java.time.Instant",
            "LocalDate" to "java.time.LocalDate",
            "LocalDateTime" to "java.time.LocalDateTime",
            "ZonedDateTime" to "java.time.ZonedDateTime",
            CLOCK to "java.time.Clock",
            DATE to "java.util.Date",
        )
        val PREFILTER = listOf(CURRENT_TIME_MILLIS, NOW, "system", "System", DATE, CLOCK)

        const val SYSTEM_DEFAULT_ZONE_CLOCK_FILE =
            "core/common/src/main/java/com/rafaelpaula/beamdocs/core/common/SystemDefaultZoneClock.kt"
        const val PLATFORM_MODULE = "app/src/main/java/com/rafaelpaula/beamdocs/core/di/PlatformModule.kt"
        const val FILE_PROVIDER =
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/BeamDocsFileProvider.kt"
        const val REMINDER_SHEET_STATE =
            "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/ReminderSheetState.kt"
        const val MIGRATION_33_TO_34 =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/Migration33To34.kt"

        val ALLOWED = listOf(
            Allowed(
                Site(SYSTEM_DEFAULT_ZONE_CLOCK_FILE, "SystemDefaultZoneClock.instant", "Instant.now()"),
                "The production wall clock itself.",
            ),
            Allowed(
                Site(SYSTEM_DEFAULT_ZONE_CLOCK_FILE, "SystemDefaultZoneClock.millis", "System.currentTimeMillis"),
                "The production wall clock itself.",
            ),
            Allowed(
                Site(PLATFORM_MODULE, "PlatformModule.provideClock", SYSTEM_DEFAULT_ZONE_CLOCK),
                "The one place the injected Clock is built.",
            ),
            Allowed(
                Site(FILE_PROVIDER, "BeamDocsFileProvider.defaultNameStore", SYSTEM_DEFAULT_ZONE_CLOCK),
                "A construction root outside Hilt that a share recipient cold-starts; a Hilt entry " +
                    "point would add a dependency on the path that silently yields Scan.pdf.",
            ),
            Allowed(
                Site(REMINDER_SHEET_STATE, "rememberReminderSheetState", SYSTEM_DEFAULT_ZONE_CLOCK),
                "A composable has no injection seam; confirmSelection() re-reads this clock.",
            ),
            Allowed(
                Site(REMINDER_SHEET_STATE, "rememberReminderSheetState", "default value for clock: Clock"),
                "The same recorded exception: the reminder sheet's clock default.",
            ),
            Allowed(
                Site(MIGRATION_33_TO_34, "Migration33To34.migrate.refusals", "System.currentTimeMillis"),
                "A Room migration runs before the graph that would inject a Clock; this one call " +
                    "dates the overdue-journal census, not the file.",
            ),
        )
    }
}
