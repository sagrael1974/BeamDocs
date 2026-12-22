package com.rafaelpaula.beamdocs.settings.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale

/** The Backup screen state a test drives, and the callbacks it records by name. */
internal class BackupScreenFixture {
    var settings by mutableStateOf(configuredBackupSettings())
    var isBackupRunning by mutableStateOf(false)
    var encryptedState by mutableStateOf(EncryptedBackupUiState())
    var autoRestoreState by mutableStateOf(AutoRestoreUiState())
    val calls = mutableListOf<String>()

    fun binding(): BackupSettingsBinding = BackupSettingsBinding(
        settings = settings,
        folder = BackupFolderBinding(
            pendingIntent = null,
            onPickerConsumed = {},
            onFolderPicked = { _, _, _ -> },
            onChangeFolder = { calls += "changeFolder" }
        ),
        encrypted = BackupEncryptedBinding(
            state = encryptedState,
            onRequestBackup = { calls += "create" },
            onDismissPassword = {},
            onCreate = { _, includeSavedSignature -> calls += "confirm:$includeSavedSignature" },
            onRestoreSourcePicked = {},
            onRestore = {},
            onDismissRestore = {}
        ),
        pdfCopies = BackupPdfCopiesBinding(
            isBackupRunning = isBackupRunning,
            onAutoBackupToggleRequested = { calls += "auto:$it" },
            onBackupNow = { calls += "copyNow" }
        ),
        autoRestore = BackupAutoRestoreBinding(
            state = autoRestoreState,
            onRestoreFromBackupFolder = { calls += "restorePdf" },
            onPreviewSelected = {},
            onRunRestore = {},
            onDismiss = {}
        )
    )

    /** The whole screen, with its real picker launchers. */
    @Composable
    fun Screen(onNavigateBack: () -> Unit = {}) {
        BackupSettingsScreen(
            binding = binding(),
            snackbarHostState = remember { SnackbarHostState() },
            onNavigateBack = onNavigateBack
        )
    }

    /** The content without the launchers, so restoring from a file records a call instead of opening the picker. */
    @Composable
    fun Content() {
        BackupSettingsContent(
            binding = binding(),
            modifier = Modifier.fillMaxSize(),
            onFolderClick = { calls += "folder" },
            onRestoreFromFile = { calls += "restoreFile" },
            onOpenRestorePreview = { calls += "restorePreview" }
        )
    }
}

internal fun configuredBackupSettings(): BackupSettings = BackupSettings(
    treeUri = PersistedSafPermissionToken.fromRawToken(BACKUP_TREE),
    folderDisplayName = BACKUP_FOLDER,
    folderAccessState = BackupFolderAccessState.AVAILABLE,
    initialFullBackupCompleted = true
)

internal fun backupSettingsWithIssues(): BackupSettings = configuredBackupSettings().copy(
    lastOutcome = BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
    lastExportedCount = BACKUP_EXPORTED,
    lastSkippedCount = BACKUP_SKIPPED,
    lastFailedCount = BACKUP_FAILED
)

internal const val BACKUP_TREE = "content://com.android.externalstorage.documents/tree/primary%3ABackup"
/** Synthetic; never a word the screen itself shows ("Backup" is the EN and DE screen title since B1). */
internal const val BACKUP_FOLDER = "Skany"
internal const val BACKUP_EXPORTED = 12
internal const val BACKUP_SKIPPED = 3
internal const val BACKUP_FAILED = 2

/** Backup card (with the folder and its note), PDF files card (B1). A text walk over them fails if one is never seen. */
internal const val BACKUP_LIST_ITEMS = 2

internal val HasTextLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)

/** This text node as it is laid out. */
internal fun SemanticsNode.textLayout(): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
    return layouts.single()
}

/** The WCAG contrast ratio of two RGB colours. */
internal fun ratio(a: Int, b: Int): Double {
    val l1 = luminanceOf(a)
    val l2 = luminanceOf(b)
    return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
}

internal fun SemanticsNode.textValue(): String =
    config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString(" ")

/**
 * Why this text node is cut, or null when it is whole.
 *
 * `hasVisualOverflow` is not usable: the semantics layout is rebuilt at the incoming max width, so a
 * wrap-content text that fits reads as overflowing, and an end-aligned one reports a right edge far
 * past its box (A065: "Zalecane" 272 px wide at right 1931). Cut means an ellipsized line, a line
 * whose glyphs are wider than the box - with one pixel of slack for the rebuilt layout's rounding,
 * "Utwórz backup" measured 469 px in a 468 px one-line box - or lines past `maxLines` or the height,
 * which `didOverflowHeight` reports.
 */
internal fun SemanticsNode.textCut(): String? {
    val layouts = mutableListOf<TextLayoutResult>()
    config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
    val layout = layouts.single()
    val cutLine = (0 until layout.lineCount).firstOrNull { line ->
        layout.isLineEllipsized(line) ||
            layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width + 1f
    }
    if (cutLine == null && !layout.didOverflowHeight) return null
    return "'${textValue()}': line $cutLine (left ${cutLine?.let(layout::getLineLeft)}, right " +
        "${cutLine?.let(layout::getLineRight)}), ${layout.lineCount} lines, height overflow " +
        "${layout.didOverflowHeight}, size ${layout.size}"
}

/**
 * The app theme as the Settings routes host it (`SettingsTheme`: `BeamScreenTheme(BeamScreen.Settings)`
 * inside the app theme), optionally in another language, at another font scale and in a fixed mode.
 * [screen] = null keeps the plain app theme, for a screen that is not a Redesign B surface.
 */
@Composable
internal fun SettingsTestScene(
    locale: Locale? = null,
    fontScale: Float? = null,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    screen: BeamScreen? = BeamScreen.Settings,
    content: @Composable () -> Unit
) {
    ScannerAppTheme(themeMode = themeMode) {
        val baseContext = LocalContext.current
        val context = remember(baseContext, locale) {
            locale?.let { localizedContext(baseContext, it) } ?: baseContext
        }
        val base = LocalDensity.current
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides context.resources.configuration,
            LocalResources provides context.resources,
            LocalDensity provides Density(base.density, fontScale ?: base.fontScale)
        ) {
            if (screen == null) content() else BeamScreenTheme(screen, content)
        }
    }
}

/**
 * The activity with its resources swapped for another locale. It stays a wrapper around the activity
 * so the result registry the screen's launchers look up is still found.
 */
internal fun localizedContext(base: Context, locale: Locale): Context {
    val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
    val localized: Resources = base.createConfigurationContext(configuration).resources
    return object : ContextWrapper(base) {
        override fun getResources(): Resources = localized
    }
}
