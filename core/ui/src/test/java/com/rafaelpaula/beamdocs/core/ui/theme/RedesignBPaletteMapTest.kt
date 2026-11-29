package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.lang.reflect.Modifier
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The field-to-role map of the Redesign B palettes and colour schemes (AC2). Every [BeamPalette]
 * field and every [ColorScheme] role of the pinned Material 3 version has one entry; each entry is
 * checked against the value the instance really carries, so a field added to either API, a field
 * with no entry, or one left on a Quiet Professional value without a `Kept` entry fails by name.
 */
class RedesignBPaletteMapTest {

    @Test
    fun theMapNamesExactlyTheFieldsOfBeamPalette() {
        val fields = paletteFieldNames()
        listOf(false, true).forEach { dark ->
            val mapped = redesignBPaletteSources(dark).keys
            assertEquals(
                "BeamPalette fields without a map entry / map entries without a field (dark=$dark)",
                emptySet<String>() to emptySet<String>(),
                (fields - mapped) to (mapped - fields)
            )
        }
    }

    @Test
    fun theMapNamesExactlyTheRolesOfTheColorScheme() {
        val roles = schemeRoleNames()
        val mapped = RedesignBSchemeSources.keys
        assertEquals(
            "ColorScheme roles without a map entry / map entries without a role",
            emptySet<String>() to emptySet<String>(),
            (roles - mapped) to (mapped - roles)
        )
    }

    @Test
    fun everyLightPaletteFieldCarriesTheValueItsMapEntryNames() {
        assertPaletteMatchesMap("light", RedesignBPaletteLight, BeamPaletteLight, RedesignBColor.light, RedesignBColor.folderLight, dark = false)
    }

    @Test
    fun everyDarkPaletteFieldCarriesTheValueItsMapEntryNames() {
        assertPaletteMatchesMap("dark", RedesignBPaletteDark, BeamPaletteDark, RedesignBColor.dark, RedesignBColor.folderDark, dark = true)
    }

    @Test
    fun everyLightSchemeRoleCarriesTheValueItsMapEntryNames() {
        assertSchemeMatchesMap("light", RedesignBLightColorScheme, RedesignBColor.light)
    }

    @Test
    fun everyDarkSchemeRoleCarriesTheValueItsMapEntryNames() {
        assertSchemeMatchesMap("dark", RedesignBDarkColorScheme, RedesignBColor.dark)
    }

    @Test
    fun everyColourRoleIsReadByAFieldOrANamedRole() {
        val consumed = (
            redesignBPaletteSources(false).values + redesignBPaletteSources(true).values + RedesignBSchemeSources.values
            ).filterIsInstance<RedesignBSource.Token>().map { it.key }.toSet()
        listOf("light" to RedesignBColor.light, "dark" to RedesignBColor.dark).forEach { (mode, tokens) ->
            val unconsumed = tokens.keys - consumed
            assertEquals("$mode roles read by no field and not listed as named roles", RedesignBNamedRoles, unconsumed)
        }
        assertTrue(
            "named roles that a field now reads: ${RedesignBNamedRoles.intersect(consumed)}",
            RedesignBNamedRoles.intersect(consumed).isEmpty()
        )
    }

    @Test
    fun lightAndDarkDeclareTheSameRolesAndFolders() {
        assertEquals(RedesignBColor.light.keys, RedesignBColor.dark.keys)
        assertEquals(RedesignBColor.folderLight.keys, RedesignBColor.folderDark.keys)
    }

    private fun assertPaletteMatchesMap(
        mode: String,
        palette: BeamPalette,
        qp: BeamPalette,
        tokens: Map<String, Color>,
        folders: Map<String, Pair<Color, Color>>,
        dark: Boolean
    ) {
        val actual = paletteValues(palette)
        val quiet = paletteValues(qp)
        val failures = redesignBPaletteSources(dark).mapNotNull { (field, source) ->
            val expected = when (source) {
                is RedesignBSource.Token -> tokens.getValue(source.key)
                is RedesignBSource.Folder -> folders.getValue(source.name).let { if (source.ink) it.second else it.first }
                is RedesignBSource.Alias -> actual.getValue(source.of)
                RedesignBSource.Kept -> quiet.getValue(field)
                is RedesignBSource.Value -> source.value
            }
            describeMismatch("$mode palette field '$field'", source, expected, actual.getValue(field))
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun assertSchemeMatchesMap(mode: String, scheme: ColorScheme, tokens: Map<String, Color>) {
        val actual = schemeValues(scheme)
        val failures = RedesignBSchemeSources.mapNotNull { (role, source) ->
            val expected: Any = when (source) {
                is RedesignBSource.Token -> tokens.getValue(source.key)
                is RedesignBSource.Alias -> actual.getValue(source.of)
                is RedesignBSource.Value -> source.value
                else -> error("scheme role '$role' cannot use $source")
            }
            describeMismatch("$mode scheme role '$role'", source, expected, actual.getValue(role))
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun describeMismatch(what: String, source: RedesignBSource, expected: Any, actual: Any): String? =
        if (expected == actual) null else "$what: map says $source = ${show(expected)}, instance has ${show(actual)}"

    private fun show(value: Any): String =
        if (value is Color) String.format(Locale.ROOT, "#%08X", value.toArgb()) else value.toString()

    private fun paletteFieldNames(): Set<String> = paletteFields().map { it.name }.toSet()

    private fun paletteFields() = BeamPalette::class.java.declaredFields
        .filter { !it.isSynthetic && !Modifier.isStatic(it.modifiers) }
        .onEach { it.isAccessible = true }

    /** Field name -> value; a colour field is read from its packed long. */
    private fun paletteValues(palette: BeamPalette): Map<String, Any> = paletteFields().associate { field ->
        field.name to if (field.type == java.lang.Long.TYPE) Color(field.getLong(palette).toULong()) else field.get(palette)
    }

    private fun schemeGetters() = ColorScheme::class.java.methods.filter { method ->
        method.parameterCount == 0 && method.returnType == java.lang.Long.TYPE && ROLE_GETTER.matches(method.name)
    }

    private fun schemeRoleNames(): Set<String> = schemeGetters().map { roleName(it.name) }.toSet()

    private fun schemeValues(scheme: ColorScheme): Map<String, Any> = schemeGetters().associate { method ->
        roleName(method.name) to Color((method.invoke(scheme) as Long).toULong())
    }

    private fun roleName(getter: String): String =
        ROLE_GETTER.matchEntire(getter)!!.groupValues[1].replaceFirstChar { it.lowercase() }

    private companion object {
        /** `getPrimary-0d7_KjU`: the public getter of an inline-class Color property. */
        val ROLE_GETTER = Regex("get([A-Z][A-Za-z]*)-[A-Za-z0-9_]+")
    }
}
