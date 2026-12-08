package com.rafaelpaula.beamdocs.documents.ui.list

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The Dokumenty root as Redesign B draws it (S3-B2a): the production `DocumentsRoute` binding of the
 * Dokumenty entry inside `BeamScreenTheme(BeamScreen.Folders)`, in a box of [widthDp] (null: the
 * window), over the in-memory fakes. Synthetic documents and folders only. The system font scale is
 * whatever the emulator has (`settings put system font_scale`), never an override, so the
 * non-linear scaling of Android 14 shows as users get it.
 */
internal class DocumentsRootBScene(private val composeRule: StartReturnRule) {
    val scene = StartReturnScene(composeRule)
    var mode by mutableStateOf(ThemeMode.LIGHT)
    var localeTag by mutableStateOf("pl-PL")
    var widthDp by mutableStateOf<Int?>(360)

    fun show(
        items: List<DocumentItem> = seed(),
        folders: List<FolderItem> = FOLDERS_SEED,
        reminders: List<DocumentReminder> = emptyList(),
        folderSearch: Boolean = false,
        librarySource: Flow<List<DocumentItem>>? = null
    ) {
        scene.start(
            items = items,
            folders = FakeFoldersRepository(MutableStateFlow(folders)),
            reminders = reminders,
            folderSearch = folderSearch
        ) {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(localeTag))) {
                ScannerAppTheme(themeMode = mode) {
                    val size = widthDp?.let { Modifier.size(width = it.dp, height = SCENE_HEIGHT) } ?: Modifier.fillMaxSize()
                    Box(modifier = size) {
                        BeamScreenTheme(BeamScreen.Folders) {
                            scene.ProductionBindingRoute(
                                entry = DocumentsRouteEntry(DocumentsTopLevelMode.Folders),
                                isCurrentBackStackEntry = true
                            )
                        }
                    }
                }
            }
        }
        librarySource?.let { scene.repository.librarySource = it }
        scene.settle()
    }

    /** Strings of the scene's own locale, which the activity's resources do not follow. */
    fun resources(): android.content.res.Resources {
        val base = composeRule.activity.resources.configuration
        val configuration = Configuration(base).apply { setLocale(Locale.forLanguageTag(localeTag)) }
        return composeRule.activity.createConfigurationContext(configuration).resources
    }

    fun string(id: Int): String = resources().getString(id)

    fun optionPhrase(labelId: Int, count: Int, folders: Boolean = false): String = resources().getQuantityString(
        if (folders) {
            com.rafaelpaula.beamdocs.core.ui.R.plurals.documents_option_folders_a11y
        } else {
            com.rafaelpaula.beamdocs.core.ui.R.plurals.documents_option_documents_a11y
        },
        count,
        string(labelId),
        count
    )

    fun update(block: () -> Unit) {
        composeRule.runOnIdle(block)
        scene.settle()
    }

    companion object {
        val SCENE_HEIGHT = 760.dp
        val DAY: LocalDate = LocalDate.of(2026, 9, 15)
        val FOLDERS_SEED = listOf(FolderItem(7L, "Synthetic Alpha", 1L), FolderItem(8L, "Synthetic Beta", 2L))

        /** 1 and 3 unfiled, 1 and 2 important; 2, 4 and 5 in Alpha; 6 in Beta. */
        fun seed(): List<DocumentItem> = listOf(
            document(1L, isFavorite = true),
            document(2L, folderId = 7L, isFavorite = true),
            document(3L),
            document(4L, folderId = 7L),
            document(5L, folderId = 7L),
            document(6L, folderId = 8L)
        )

        /** [count] documents, every 7th important: four-digit totals for the large-text cells. */
        fun many(count: Int): List<DocumentItem> =
            (1..count).map { document(it.toLong(), folderId = if (it % 5 == 0) 7L else null, isFavorite = it % 7 == 0) }

        fun document(id: Long, folderId: Long? = null, isFavorite: Boolean = false): DocumentItem =
            viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId, isFavorite = isFavorite)
                .copy(createdAt = DAY.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli() + id)
    }
}
