package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.VisibleForTesting
import androidx.core.content.FileProvider
import com.rafaelpaula.beamdocs.core.common.Constants.PDF_EXTENSION
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock

/**
 * The app's FileProvider with one difference: the `_display_name` a recipient reads is the name the
 * share was prepared for, looked up by the random token [PreparedShareUriFactory] put in the URI.
 *
 * Paths, roots, file opening, MIME types and access errors are FileProvider's own. The query and
 * fragment are cut before the delegate sees the URI, so AndroidX's `displayName` parameter cannot
 * choose a name either. A URI without exactly one readable token gets [FALLBACK_DISPLAY_NAME], never
 * the opaque cache file name.
 *
 * The name store is built lazily from the application context: a recipient may query after
 * BeamDocs' process died, and this provider is then the first thing that starts. For the same
 * reason it reads [SystemDefaultZoneClock] directly instead of asking Hilt: this is a construction
 * root outside the graph, and a failure here would silently give the recipient `Scan.pdf`.
 *
 * Open only so the instrumented tests can register it a second time under another component name
 * in a process of its own; [query] is final, so a subclass cannot change what a recipient reads.
 */
open class BeamDocsFileProvider : FileProvider() {
    private val defaultNameStore: ShareDisplayNameStore by lazy {
        val appContext = requireNotNull(context).applicationContext
        EncryptedShareDisplayNameStore(
            cacheDir = appContext.cacheDir,
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
            clock = SystemDefaultZoneClock
        )
    }

    @VisibleForTesting
    @Volatile
    internal var nameStoreOverride: ShareDisplayNameStore? = null

    final override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): Cursor {
        val source = super.query(
            Uri.parse(ShareBaseUri.of(uri.toString())),
            projection,
            selection,
            selectionArgs,
            sortOrder
        )
        val nameColumns = source.columnNames.indices
            .filter { column -> source.columnNames[column] == OpenableColumns.DISPLAY_NAME }
            .toSet()
        if (nameColumns.isEmpty()) return source
        return source.use { withDisplayName(it, nameColumns, displayNameFor(uri)) }
    }

    private fun displayNameFor(uri: Uri): String {
        val token = uri.getQueryParameters(TOKEN_PARAMETER).singleOrNull() ?: return FALLBACK_DISPLAY_NAME
        val result = try {
            (nameStoreOverride ?: defaultNameStore).read(token, uri.toString())
        } catch (exception: RuntimeException) {
            // A recipient's query must not crash on a store that cannot start; it gets the fallback.
            return FALLBACK_DISPLAY_NAME
        }
        return (result as? ShareDisplayNameReadResult.Readable)?.displayName ?: FALLBACK_DISPLAY_NAME
    }

    /** Same columns, order, row count and value types as the delegate; only the name changes. */
    private fun withDisplayName(source: Cursor, nameColumns: Set<Int>, displayName: String): Cursor {
        val copy = MatrixCursor(source.columnNames, source.count)
        source.moveToPosition(-1)
        while (source.moveToNext()) {
            copy.addRow(
                Array<Any?>(source.columnCount) { column ->
                    if (column in nameColumns) displayName else source.valueAt(column)
                }
            )
        }
        return copy
    }

    private fun Cursor.valueAt(column: Int): Any? = when (getType(column)) {
        Cursor.FIELD_TYPE_NULL -> null
        Cursor.FIELD_TYPE_INTEGER -> getLong(column)
        Cursor.FIELD_TYPE_FLOAT -> getDouble(column)
        Cursor.FIELD_TYPE_BLOB -> getBlob(column)
        else -> getString(column)
    }

    companion object {
        /** The query parameter that carries the share-name token. */
        internal const val TOKEN_PARAMETER = "bdn"
        internal const val FALLBACK_DISPLAY_NAME = FileNamingUtils.DEFAULT_DOCUMENT_NAME + PDF_EXTENSION

        fun authority(context: Context): String = "${context.packageName}.provider"
    }
}
