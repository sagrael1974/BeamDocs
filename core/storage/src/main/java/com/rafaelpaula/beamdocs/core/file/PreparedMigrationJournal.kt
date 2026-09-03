package com.rafaelpaula.beamdocs.core.file

import java.io.File

/**
 * The on-disk record of storage migrations that were prepared but not yet committed.
 *
 * A prepared migration is a crash window: the secure copy exists, the document row still points at
 * the plaintext original, and only this journal knows the pair. `MigrateExistingDocumentStorageUseCase`
 * replays it on the next start, so the encoding has to survive a path that contains a tab, a newline
 * or a backslash — which is why the fields are escaped rather than merely joined.
 *
 * It lives beside the store instead of inside it because it shares nothing with the readable caches:
 * no lock, no in-memory map, no cipher. The store keeps the [SecureDocumentMigrationStore] contract
 * and delegates the four journal operations here.
 */
internal class PreparedMigrationJournal(private val filesDir: File) {

    private val journalFile: File
        get() = File(filesDir, DIRECTORY)
            .also { it.mkdirs() }
            .resolve(FILE_NAME)

    fun load(): List<PreparedDocumentStorageMigration> =
        journalFile
            .takeIf { it.exists() && it.isFile }
            ?.readLines()
            ?.mapNotNull(::decode)
            .orEmpty()

    fun save(migration: PreparedDocumentStorageMigration) {
        val current = load()
            .filterNot { it.documentId == migration.documentId }
            .plus(migration)
        write(current)
    }

    fun markCommitted(documentId: Long) {
        val current = load().map { migration ->
            if (migration.documentId == documentId) migration.copy(committed = true) else migration
        }
        write(current)
    }

    fun clear(documentId: Long) {
        write(load().filterNot { it.documentId == documentId })
    }

    private fun write(migrations: List<PreparedDocumentStorageMigration>) {
        val file = journalFile
        if (migrations.isEmpty()) {
            file.delete()
            return
        }
        file.writeText(
            migrations.joinToString(separator = "\n") { migration -> encode(migration) },
            Charsets.UTF_8
        )
    }

    private fun encode(migration: PreparedDocumentStorageMigration): String =
        listOf(
            migration.documentId.toString(),
            migration.committed.toString(),
            migration.plainPdfPath,
            migration.securePdfPath,
            migration.plainThumbnailPath.orEmpty(),
            migration.secureThumbnailPath.orEmpty()
        ).joinToString(separator = "\t", transform = ::escapeField)

    private fun decode(line: String): PreparedDocumentStorageMigration? {
        val fields = splitLine(line)
        if (fields.size != 6) return null
        return PreparedDocumentStorageMigration(
            documentId = fields[0].toLongOrNull() ?: return null,
            committed = fields[1].toBooleanStrictOrNull() ?: return null,
            plainPdfPath = fields[2],
            securePdfPath = fields[3],
            plainThumbnailPath = fields[4].takeIf { it.isNotBlank() },
            secureThumbnailPath = fields[5].takeIf { it.isNotBlank() }
        )
    }

    private fun escapeField(value: String): String =
        buildString {
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    '\t' -> append("\\t")
                    '\n' -> append("\\n")
                    else -> append(char)
                }
            }
        }

    private fun splitLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var escaping = false
        line.forEach { char ->
            if (escaping) {
                current.append(
                    when (char) {
                        't' -> '\t'
                        'n' -> '\n'
                        '\\' -> '\\'
                        else -> char
                    }
                )
                escaping = false
            } else {
                when (char) {
                    '\\' -> escaping = true
                    '\t' -> {
                        fields += current.toString()
                        current.clear()
                    }
                    else -> current.append(char)
                }
            }
        }
        fields += current.toString()
        return fields
    }

    private companion object {
        const val DIRECTORY = "StorageMigrationJournal"
        const val FILE_NAME = "prepared.tsv"
    }
}
