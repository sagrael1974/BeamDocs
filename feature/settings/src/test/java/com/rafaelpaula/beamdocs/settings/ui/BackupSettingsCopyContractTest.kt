package com.rafaelpaula.beamdocs.settings.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * One word per thing on the backup screen, in every locale (B1): the backup is the
 * password-protected `.bdbak` file, the plain PDFs are "PDF files in folder", the shared folder is
 * the save folder and bringing PDFs back is an import. The terms come from [LOCALE_TERMS].
 */
class BackupSettingsCopyContractTest {
    @Test
    fun backupScreenAndLocalizedResources_doNotExposeTechnicalArchiveJargon() {
        val source = File("src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsScreen.kt")
        val resourceRoot = File("../../core/ui/src/main/res")
        require(source.isFile) { "BackupSettingsScreen.kt must be resolved module-relatively" }
        require(resourceRoot.isDirectory) { "core:ui resources must be resolved explicitly" }

        val userFacingText = resourceRoot.walkTopDown()
            .filter { it.isFile && it.name == "strings.xml" }
            .flatMap { file -> namedTexts(file.readText()) }
            .filter { (name, _) -> BACKUP_KEY_PREFIXES.any(name::startsWith) }
            .map { (_, text) -> text }
            .joinToString("\n")
        listOf("manifest", "aad", "payload", "encrypted payload", "prepare failure")
            .forEach { forbidden ->
                assertFalse(
                    "backup settings copy must not expose '$forbidden'",
                    userFacingText.contains(forbidden, ignoreCase = true)
                )
            }
    }

    /**
     * Widened from the six PDF labels: every text about the PDF files in the folder (title, switch,
     * status, buttons, run and result messages, import sheet) names neither a backup, nor a copy, nor
     * a restore. The two texts that point away from the backup are asserted whole instead.
     */
    @Test
    fun pdfFileTexts_neverCallTheFilesABackupACopyOrARestore() {
        LOCALE_TERMS.forEach { (locale, terms) ->
            val texts = localeTexts(locale)
            val keys = PDF_FILE_KEYS + texts.keys.filter { it.startsWith("restore_auto_") } - POINTER_KEYS
            assertTrue("$locale has no import sheet texts", keys.any { it.startsWith("restore_auto_") })
            keys.forEach { key ->
                val values = texts[key] ?: throw AssertionError("$locale must declare $key")
                values.forEach { value ->
                    (terms.backupWords + terms.restoreWord).forEach { word ->
                        assertFalse(
                            "$locale $key must not say '$word': $value",
                            Regex(word, RegexOption.IGNORE_CASE).containsMatchIn(value)
                        )
                    }
                }
            }
            // The rank is carried by its own section label, never by a title prefix.
            assertFalse(
                "$locale backup_pdf_copies_title must not start with the section label",
                texts.one("backup_pdf_copies_title").startsWith(texts.one("backup_advanced_section"), ignoreCase = true)
            )
        }
    }

    /** The two PDF texts that may use the backup word, because they point away from it. */
    @Test
    fun theTwoPointersAwayFromTheBackup_areAssertedWhole() {
        LOCALE_TERMS.keys.forEach { locale ->
            val texts = localeTexts(locale)
            val (description, nothingFound) = POINTER_TEXTS.getValue(locale)
            assertEquals("$locale backup_pdf_copies_desc", description, texts.one("backup_pdf_copies_desc"))
            assertEquals("$locale restore_auto_no_manifest", nothingFound, texts.one("restore_auto_no_manifest"))
        }
    }

    @Test
    fun theSharedFolder_isTheSaveFolder_neverABackupFolder() {
        LOCALE_TERMS.forEach { (locale, terms) ->
            val texts = localeTexts(locale)
            assertEquals(
                "$locale backup_shared_folder_title",
                terms.saveFolder.lowercase(),
                texts.one("backup_shared_folder_title").lowercase()
            )
            FOLDER_KEYS.forEach { key ->
                val value = texts.one(key)
                // The last word of the term survives declension ("folderu zapisu").
                val saveWord = terms.saveFolder.substringAfterLast(' ')
                assertTrue("$locale $key must name the save folder: $value", value.contains(saveWord, ignoreCase = true))
                (terms.backupWords + terms.restoreWord).forEach { word ->
                    assertFalse("$locale $key must not say '$word': $value", Regex(word, RegexOption.IGNORE_CASE).containsMatchIn(value))
                }
            }
        }
    }

    @Test
    fun theFourTerms_nameTheirThingInEveryLocale() {
        LOCALE_TERMS.forEach { (locale, terms) ->
            val texts = localeTexts(locale)
            assertEquals("$locale PDF files in folder", terms.pdfFiles, texts.one("backup_pdf_copies_title"))
            assertEquals("$locale import", terms.import, texts.one("backup_pdf_restore_action"))
            listOf("settings_data_backup", "backup_beamdocs_title", "backup_beamdocs_last_title", "backup_beamdocs_create_action", "backup_beamdocs_restore_action")
                .forEach { key ->
                    val value = texts.one(key)
                    assertTrue(
                        "$locale $key must use the backup word: $value",
                        terms.backupWords.any { Regex(it, RegexOption.IGNORE_CASE).containsMatchIn(value) }
                    )
                }
        }
    }

    /** "Przywróć" names one thing: restoring the backup. No other button on the screen says it. */
    @Test
    fun exactlyOneVisibleAction_isARestore_andItRestoresTheBackup() {
        LOCALE_TERMS.forEach { (locale, terms) ->
            val texts = localeTexts(locale)
            val restoreWord = Regex(terms.restoreWord, RegexOption.IGNORE_CASE)
            val restoring = SCREEN_ACTION_KEYS.filter { key -> restoreWord.containsMatchIn(texts.one(key)) }
            assertEquals("$locale screen actions that restore", listOf("backup_beamdocs_restore_action"), restoring)
            if (terms.restoreVerbFirst) {
                val label = texts.one("backup_beamdocs_restore_action")
                assertTrue("$locale restore label must start with the restore word: $label", restoreWord.find(label)?.range?.first == 0)
            }
        }
    }

    /** The value under "Ostatnia kopia zapasowa" / "Ostatni zapis PDF" never repeats its title. */
    @Test
    fun lastRunValues_doNotRepeatTheirTitle() {
        LOCALE_TERMS.forEach { (locale, terms) ->
            val texts = localeTexts(locale)
            val backupTitle = texts.one("backup_beamdocs_last_title")
            ENCRYPTED_LAST_VALUE_KEYS.forEach { key ->
                texts.getValue(key).forEach { value ->
                    assertFalse("$locale $key repeats its title: $value", value.contains(backupTitle, ignoreCase = true))
                    terms.backupWords.forEach { word ->
                        assertFalse("$locale $key repeats the backup word: $value", Regex(word, RegexOption.IGNORE_CASE).containsMatchIn(value))
                    }
                }
            }
            val pdfTitle = texts.one("backup_pdf_last_title")
            PDF_LAST_VALUE_KEYS.forEach { key ->
                texts.getValue(key).forEach { value ->
                    assertFalse("$locale $key repeats its title: $value", value.contains(pdfTitle, ignoreCase = true))
                }
            }
        }
    }

    /** "Nothing found" sends a `.bdbak` to the restore button by the label the button really has. */
    @Test
    fun nothingFound_namesTheRestoreButtonByItsCurrentLabel() {
        LOCALE_TERMS.keys.forEach { locale ->
            val texts = localeTexts(locale)
            val label = texts.one("backup_beamdocs_restore_action")
            val sentence = texts.one("restore_auto_no_manifest")
            assertTrue("$locale restore_auto_no_manifest must name \"$label\": $sentence", sentence.contains(label))
        }
    }

    @Test
    fun countPlurals_showTheCountInEveryQuantityOfEveryLocale() {
        val resourceRoot = File("../../core/ui/src/main/res")
        LOCALE_DIRECTORIES.forEach { directory ->
            val plurals = PLURALS_PATTERN.findAll(resourceRoot.resolve(directory).resolve("strings.xml").readText())
                .associate { match -> match.groupValues[1] to match.groupValues[2] }
            COUNT_PLURALS.forEach { (key, countPlaceholder) ->
                val body = plurals[key] ?: throw AssertionError("$directory must declare <plurals name=\"$key\">")
                val items = ITEM_PATTERN.findAll(body).map { it.groupValues[1] to it.groupValues[2] }.toList()
                assertTrue("$directory $key has no items", items.isNotEmpty())
                // French and Portuguese use "one" for 0 as well, so no quantity may drop the number.
                items.forEach { (quantity, text) ->
                    assertTrue("$directory $key $quantity must show $countPlaceholder: $text", text.contains(countPlaceholder))
                }
            }
        }
    }

    /** The words of one locale; each word is a case-insensitive pattern. */
    private data class Terms(
        val backupWords: List<String>,
        val restoreWord: String,
        val saveFolder: String,
        val pdfFiles: String,
        val import: String,
        val restoreVerbFirst: Boolean = true
    )

    private fun Map<String, List<String>>.one(key: String): String =
        get(key)?.single() ?: throw AssertionError("missing string $key")

    private companion object {
        val BACKUP_KEY_PREFIXES = listOf("backup_", "encrypted_backup_", "encrypted_restore_", "restore_auto_")
        val STRING_PATTERN = Regex("""<string\s+name="([^"]+)">([^<]*)</string>""")
        val PLURALS_PATTERN = Regex("""<plurals\s+name="([^"]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
        val ITEM_PATTERN = Regex("""<item\s+quantity="([^"]+)">([^<]*)</item>""")
        val LOCALE_DIRECTORIES = listOf(
            "values", "values-de", "values-es", "values-fr", "values-it", "values-nl", "values-pl", "values-pt"
        )
        val COUNT_PLURALS = mapOf(
            "backup_last_completed" to "%1\$d",
            "encrypted_backup_last_completed" to "%2\$d",
            "encrypted_backup_last_completed_with_issues" to "%2\$d"
        )

        /** Backup word(s) with "copy", restore word, save folder, PDF files in folder, import. */
        val LOCALE_TERMS = mapOf(
            "values-pl" to Terms(listOf("backup", "zapasow", "kopi"), "przywr", "folder zapisu", "Pliki PDF w folderze", "Importuj PDF-y z folderu"),
            "values" to Terms(listOf("backup", "back up", "backing up", "\\bcop(y|ies|ied)\\b"), "restor", "save folder", "PDF files in folder", "Import PDFs from folder"),
            "values-de" to Terms(listOf("backup", "sicherung", "kopie"), "wiederherstell", "Speicherordner", "PDF-Dateien im Ordner", "PDFs aus Ordner importieren", restoreVerbFirst = false),
            "values-es" to Terms(listOf("backup", "copia"), "restaur", "carpeta de guardado", "Archivos PDF en la carpeta", "Importar PDF desde la carpeta"),
            "values-fr" to Terms(listOf("backup", "sauvegard", "copie"), "restaur", "dossier d'enregistrement", "Fichiers PDF dans le dossier", "Importer des PDF depuis le dossier"),
            "values-it" to Terms(listOf("backup", "copia", "copie"), "ripristin", "cartella di salvataggio", "File PDF nella cartella", "Importa PDF dalla cartella"),
            "values-nl" to Terms(listOf("back-up", "backup", "kopie"), "herstel", "opslagmap", "PDF-bestanden in map", "PDF's importeren uit map", restoreVerbFirst = false),
            "values-pt" to Terms(listOf("backup", "cópia", "copia"), "restaur", "pasta de salvamento", "Arquivos PDF na pasta", "Importar PDFs da pasta")
        )

        /** Every text about the PDF files in the folder, besides the import sheet's `restore_auto_*`. */
        val PDF_FILE_KEYS = setOf(
            "backup_advanced_section", "backup_pdf_copies_title", "backup_pdf_auto_title", "backup_pdf_last_title",
            "backup_pdf_copy_now_action", "backup_pdf_restore_action", "backup_auto_initial_full_pending",
            "backup_auto_choose_folder_first", "backup_auto_access_lost_desc", "backup_auto_access_lost_enabled_desc",
            "backup_auto_enabled_folder_desc", "backup_auto_disabled_folder_desc", "backup_folder_saved_backup_started",
            "backup_folder_saved_auto_enabled", "backup_running", "backup_finished", "backup_failed", "backup_last_never",
            "backup_last_completed", "backup_last_completed_with_issues", "backup_last_failed", "backup_last_dated"
        )
        val POINTER_KEYS = setOf("backup_pdf_copies_desc", "restore_auto_no_manifest")
        val FOLDER_KEYS = listOf(
            "backup_choose_folder_first", "backup_folder_selected", "backup_change_folder_failed", "backup_folder_changed"
        )
        val SCREEN_ACTION_KEYS = listOf(
            "backup_choose_folder_action", "backup_choose_folder_again", "backup_change_folder",
            "backup_beamdocs_create_action", "backup_beamdocs_restore_action", "backup_pdf_copy_now_action",
            "backup_running", "backup_pdf_restore_action"
        )
        val ENCRYPTED_LAST_VALUE_KEYS = listOf(
            "encrypted_backup_last_never", "encrypted_backup_last_failed", "encrypted_backup_last_completed",
            "encrypted_backup_last_completed_with_issues", "encrypted_backup_last_signature_skipped"
        )
        val PDF_LAST_VALUE_KEYS = listOf(
            "backup_last_never", "backup_last_completed", "backup_last_completed_with_issues", "backup_last_failed"
        )

        /** backup_pdf_copies_desc and restore_auto_no_manifest, whole, as the app shows them. */
        val POINTER_TEXTS = mapOf(
            "values-pl" to (
                "Zwykłe pliki PDF bez hasła, które otworzysz w każdej aplikacji. To nie jest kopia zapasowa: nie odtworzy całej biblioteki." to
                    "W tym folderze nie ma plików PDF zapisanych przez BeamDocs. Szukaj folderu z podfolderem BeamDocs. Kopię zapasową (.bdbak) przywrócisz przyciskiem „Przywróć kopię zapasową”."
                ),
            "values" to (
                "Plain PDF files without a password that open in any app. This is not a backup: it does not bring back your whole library." to
                    "This folder has no PDF files saved by BeamDocs. Look for a folder with a BeamDocs subfolder. To restore a backup (.bdbak), use “Restore backup”."
                ),
            "values-de" to (
                "Normale PDF-Dateien ohne Passwort, die du in jeder App öffnest. Das ist kein Backup: Es holt nicht deine ganze Bibliothek zurück." to
                    "In diesem Ordner gibt es keine von BeamDocs gespeicherten PDF-Dateien. Suche einen Ordner mit dem Unterordner BeamDocs. Ein Backup (.bdbak) holst du mit „Backup wiederherstellen“ zurück."
                ),
            "values-es" to (
                "Archivos PDF normales sin contraseña que abres en cualquier app. No es una copia de seguridad: no recupera toda la biblioteca." to
                    "En esta carpeta no hay archivos PDF guardados por BeamDocs. Busca una carpeta con la subcarpeta BeamDocs. Una copia de seguridad (.bdbak) se recupera con «Restaurar copia de seguridad»."
                ),
            "values-fr" to (
                "Des fichiers PDF ordinaires sans mot de passe, lisibles dans n'importe quelle app. Ce n'est pas une sauvegarde : ils ne récupèrent pas toute la bibliothèque." to
                    "Ce dossier ne contient aucun fichier PDF enregistré par BeamDocs. Cherchez un dossier qui contient le sous-dossier BeamDocs. Pour une sauvegarde (.bdbak), utilisez « Restaurer la sauvegarde »."
                ),
            "values-it" to (
                "Normali file PDF senza password, che apri con qualsiasi app. Non è un backup: non recupera l'intera libreria." to
                    "In questa cartella non ci sono file PDF salvati da BeamDocs. Cerca una cartella con la sottocartella BeamDocs. Un backup (.bdbak) si recupera con «Ripristina backup»."
                ),
            "values-nl" to (
                "Gewone PDF-bestanden zonder wachtwoord die je in elke app opent. Dit is geen back-up: je hele bibliotheek komt er niet mee terug." to
                    "Deze map bevat geen PDF-bestanden die door BeamDocs zijn opgeslagen. Zoek een map met de submap BeamDocs. Een back-up (.bdbak) zet je terug met “Back-up herstellen”."
                ),
            "values-pt" to (
                "Arquivos PDF comuns sem senha, que você abre em qualquer app. Isso não é um backup: não recupera a biblioteca inteira." to
                    "Esta pasta não tem arquivos PDF salvos pelo BeamDocs. Procure uma pasta com a subpasta BeamDocs. Um backup (.bdbak) é recuperado com “Restaurar backup”."
                )
        )

        /** Every `<string>` value and every `<plurals>` item, each paired with its resource name. */
        fun namedTexts(xml: String): Sequence<Pair<String, String>> =
            STRING_PATTERN.findAll(xml).map { it.groupValues[1] to it.groupValues[2] } +
                PLURALS_PATTERN.findAll(xml).flatMap { plural ->
                    ITEM_PATTERN.findAll(plural.groupValues[2]).map { plural.groupValues[1] to it.groupValues[2] }
                }

        /** The texts of one locale as Android shows them: escapes and entities resolved. */
        fun localeTexts(directory: String): Map<String, List<String>> =
            namedTexts(File("../../core/ui/src/main/res").resolve(directory).resolve("strings.xml").readText())
                .groupBy({ it.first }, { decode(it.second) })

        fun decode(raw: String): String =
            raw.replace("\\'", "'")
                .replace(Regex("&#(\\d+);")) { it.groupValues[1].toInt().toChar().toString() }
                .replace("&amp;", "&")
    }
}
