package com.rafaelpaula.beamdocs.settings.ui

import android.graphics.Bitmap
import android.os.Bundle
import android.util.SparseArray
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.rafaelpaula.beamdocs.settings.ui.components.EncryptedBackupCreateDialog
import com.rafaelpaula.beamdocs.settings.ui.components.EncryptedBackupRestoreDialog

/**
 * Hosts the real create dialog (or, with [restore], the real restore dialog) in a state the test sets: open or closed, idle or creating. A dismiss closes it, as the
 * coordinator does when nothing runs; with [busyOnConfirm] a confirm makes it busy, as the
 * coordinator's create does. Usable for captures in any size or font scale the scene sets.
 */
internal class PasswordDialogHost(
    hasSavedSignature: Boolean = true,
    private val restore: Boolean = false,
    private val busyOnConfirm: Boolean = false,
) {
    var open by mutableStateOf(true)
    var running by mutableStateOf(false)
    var hasSavedSignature by mutableStateOf(hasSavedSignature)

    /** Restore only: the coordinator's wrong-password state, which the dialog shows under its field. */
    var passwordWrong by mutableStateOf(false)

    /** Every password handed to onConfirm, as the text it held at the call. */
    val confirmed: MutableList<String> = mutableListOf()
    var dismissals = 0
        private set

    @Composable
    fun Content() {
        if (!open) return
        val onConfirm: (CharArray) -> Unit = { chars ->
            confirmed += String(chars)
            chars.fill('\u0000')
            if (busyOnConfirm) running = true
        }
        val onDismiss = {
            dismissals++
            open = false
        }
        if (restore) {
            EncryptedBackupRestoreDialog(
                isRunning = running,
                isPasswordWrong = passwordWrong,
                onConfirm = onConfirm,
                onDismiss = onDismiss
            )
        } else {
            EncryptedBackupCreateDialog(
                hasSavedSignature = hasSavedSignature,
                isRunning = running,
                onConfirm = { chars, _ -> onConfirm(chars) },
                onDismiss = onDismiss
            )
        }
    }
}

internal val InDialog: SemanticsMatcher = hasAnyAncestor(isDialog())

/** A text field, enabled or not: disabled fields drop their SetText action, not their text. */
internal val IsTextField: SemanticsMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

/** What `hasText` reads on a node: its Text and its EditableText. */
internal fun SemanticsNode.visibleTexts(): List<String> =
    config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        listOfNotNull(config.getOrNull(SemanticsProperties.EditableText)?.text)

/** The UNMERGED nodes of every root whose Text or EditableText holds [marker]. */
internal fun ComposeTestRule.nodesShowing(marker: String): List<SemanticsNode> =
    onAllNodes(SemanticsMatcher("any node") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .filter { node -> node.visibleTexts().any { marker in it } }

/**
 * The most frequent colour of [bitmap] other than its corner pixel (the surface behind a text
 * button): the solid inside of the label's glyphs.
 */
internal fun inkColor(bitmap: Bitmap): Int {
    val background = bitmap.getPixel(0, 0)
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return pixels.filter { it != background }.groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key
}

/** Every string found in [value], walked recursively: keys, values, nested containers, `toString()`. */
internal fun savedStrings(value: Any?, out: MutableList<String> = mutableListOf()): List<String> {
    when (value) {
        null -> Unit
        is Bundle -> value.keySet().forEach { key ->
            out += key
            @Suppress("DEPRECATION")
            savedStrings(value.get(key), out)
        }
        is CharSequence -> out += value.toString()
        is CharArray -> out += String(value)
        is ByteArray -> out += String(value, Charsets.UTF_8)
        is Array<*> -> value.forEach { savedStrings(it, out) }
        is Iterable<*> -> value.forEach { savedStrings(it, out) }
        is Map<*, *> -> value.forEach { (k, v) -> savedStrings(k, out); savedStrings(v, out) }
        is SparseArray<*> -> (0 until value.size()).forEach { savedStrings(value.valueAt(it), out) }
        is State<*> -> {
            out += value.toString()
            savedStrings(value.value, out)
        }
        else -> out += value.toString()
    }
    return out
}
