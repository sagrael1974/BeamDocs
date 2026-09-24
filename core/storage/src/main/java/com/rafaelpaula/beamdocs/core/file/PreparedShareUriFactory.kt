package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Builds the content URI a recipient gets for one prepared PDF: the FileProvider URI of the file,
 * plus a fresh random token that [BeamDocsFileProvider] resolves to the recipient file name.
 *
 * The title goes through [PdfExportFileNamePolicy] here and nowhere else on the share path; the
 * URI never carries it. Every call publishes a new token, so a caller that gives up on a
 * preparation must [discard] the tokens it created.
 */
internal class PreparedShareUriFactory(
    private val nameStore: ShareDisplayNameStore,
    private val baseUriFactory: (File) -> Uri?,
    private val parseUri: (String) -> Uri = Uri::parse
) {
    constructor(context: Context, nameStore: ShareDisplayNameStore) : this(
        nameStore = nameStore,
        baseUriFactory = { file ->
            FileProvider.getUriForFile(context, BeamDocsFileProvider.authority(context), file)
        }
    )

    fun create(file: File, displayName: String): PreparedShareUriResult {
        val baseUri = baseUriFactory(file)?.let { ShareBaseUri.of(it.toString()) }
            ?: return PreparedShareUriResult.UriUnavailable
        val recipientName = PdfExportFileNamePolicy.fileName(displayName)
        return when (val published = nameStore.publish(recipientName, baseUri)) {
            is ShareDisplayNamePublishResult.Published -> PreparedShareUriResult.Created(
                PreparedShareUri(
                    uri = parseUri("$baseUri?${BeamDocsFileProvider.TOKEN_PARAMETER}=${published.token}"),
                    token = published.token,
                    expiresAtMillis = published.expiresAtMillis
                )
            )
            else -> PreparedShareUriResult.NameUnavailable
        }
    }

    /** Removes the name published for [shareUri]. Idempotent. */
    fun discard(shareUri: PreparedShareUri) {
        nameStore.discard(shareUri.token)
    }
}

/** A share URI bound to one published name. [uri] carries [token], never the title. */
internal class PreparedShareUri(
    val uri: Uri,
    val token: String,
    val expiresAtMillis: Long
) {
    override fun toString(): String = "PreparedShareUri(<redacted>, expiresAtMillis=$expiresAtMillis)"
}

internal sealed interface PreparedShareUriResult {
    class Created(val shareUri: PreparedShareUri) : PreparedShareUriResult

    /** The file has no content URI. No name was published. */
    data object UriUnavailable : PreparedShareUriResult

    /** The name could not be published; the store left nothing behind. */
    data object NameUnavailable : PreparedShareUriResult
}
