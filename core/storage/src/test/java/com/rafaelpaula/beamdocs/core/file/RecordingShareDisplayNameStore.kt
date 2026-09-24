package com.rafaelpaula.beamdocs.core.file

/**
 * In-memory [ShareDisplayNameStore] that records what [ShareManager] publishes and discards.
 * [failPublishAt] makes the publish with that 1-based ordinal answer [failure] instead.
 */
internal class RecordingShareDisplayNameStore(
    private val now: () -> Long,
    var failPublishAt: Int? = null,
    var failure: ShareDisplayNamePublishResult = ShareDisplayNamePublishResult.KeyUnavailable,
    var onPublish: () -> Unit = {},
    var ttlMillis: Long = ShareDisplayNameStore.TTL_MILLIS
) : ShareDisplayNameStore {
    val publishedNames = mutableListOf<String>()
    val publishedTokens = mutableListOf<String>()
    val discardedTokens = mutableListOf<String>()
    private val live = mutableMapOf<String, Pair<String, String>>()

    val liveTokens: Set<String> get() = live.keys

    override fun publish(displayName: String, sharedUri: String): ShareDisplayNamePublishResult {
        onPublish()
        val attempt = publishedNames.size + 1
        publishedNames += displayName
        if (attempt == failPublishAt) return failure
        val token = "%032x".format(attempt)
        publishedTokens += token
        live[token] = displayName to sharedUri
        return ShareDisplayNamePublishResult.Published(token, now() + ttlMillis)
    }

    override fun read(token: String, sharedUri: String): ShareDisplayNameReadResult =
        live[token]?.let { ShareDisplayNameReadResult.Readable(it.first) } ?: ShareDisplayNameReadResult.Missing

    override fun discard(token: String) {
        discardedTokens += token
        live.remove(token)
    }

    override fun sweepExpired() = Unit
}
