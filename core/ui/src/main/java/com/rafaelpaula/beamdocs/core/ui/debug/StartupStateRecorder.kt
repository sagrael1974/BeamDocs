package com.rafaelpaula.beamdocs.core.ui.debug

/** A surface the start can show. The latest one still composed is what the screen shows. */
enum class StartupSurface(internal val label: String) {
    SHELL_BLANK("shell-blank"),
    SHELL_LOCKED("shell-locked"),
    HOME_LOADING("home-loading"),
    HOME_SKELETON("home-skeleton"),
    HOME_EMPTY_WELCOME("home-empty-welcome"),
    HOME_CONTENT("home-content"),
    HOME_ERROR("home-error")
}

/** An entrance animation the start can run. */
enum class StartupAnimation(internal val label: String) {
    TABS("tabs"),
    SCAN("scan"),
    CONTENT_FADE("content-fade")
}

/**
 * The probe's bookkeeping, without Android: what is composed, which first-screen thumbnails are
 * still open and which entrance animations run. It keeps one entry per change of the screen or the
 * chrome, never one per frame. Labels carry state names and counts only.
 *
 * A card's thumbnail is settled when the card has none (its placeholder is final) or the image
 * for its readable copy loaded or failed. A card still waiting for that copy is open.
 */
internal class StartupStateRecorder(private val startedAtMillis: Long) {
    private val surfaces = ArrayList<StartupSurface>()
    private val cards = LinkedHashMap<Any, CardThumbnail>()
    private val settledImages = HashSet<String>()
    private val runningAnimations = LinkedHashMap<Any, StartupAnimation>()
    private val entries = ArrayList<Entry>()
    private var screen = ""
    private var chrome = ""

    /** What the screen shows now, as its entry reads. */
    val screenLabel: String get() = screen

    fun enter(surface: StartupSurface, atMillis: Long) {
        surfaces.remove(surface)
        surfaces.add(surface)
        publish(atMillis)
    }

    fun leave(surface: StartupSurface, atMillis: Long) {
        surfaces.remove(surface)
        publish(atMillis)
    }

    fun card(key: Any, hasThumbnail: Boolean, thumbnailUri: String?, atMillis: Long) {
        cards[key] = CardThumbnail(hasThumbnail = hasThumbnail, thumbnailUri = thumbnailUri)
        publish(atMillis)
    }

    fun cardGone(key: Any, atMillis: Long) {
        cards.remove(key)
        publish(atMillis)
    }

    fun imageSettled(thumbnailUri: String, atMillis: Long) {
        settledImages.add(thumbnailUri)
        publish(atMillis)
    }

    fun animation(token: Any, animation: StartupAnimation, running: Boolean, atMillis: Long) {
        if (running) runningAnimations[token] = animation else runningAnimations.remove(token)
        publish(atMillis)
    }

    /** The splash lifted. Its own entry, so the sequence reads what was hidden and what was shown. */
    fun reveal(reason: String, atMillis: Long) {
        append(Channel.REVEAL, "reveal($reason)", atMillis)
    }

    fun summary(): String = entries.joinToString(separator = " | ") { "+${it.atMillis} ${it.label}" }

    private fun publish(atMillis: Long) {
        val nextScreen = screenLabel()
        if (nextScreen != screen) {
            screen = nextScreen
            append(Channel.SCREEN, nextScreen, atMillis)
        }
        val nextChrome = chromeLabel()
        if (nextChrome != chrome) {
            chrome = nextChrome
            append(Channel.CHROME, nextChrome, atMillis)
        }
    }

    /** Changes within one millisecond are one apply of the composition: only its result counts. */
    private fun append(channel: Channel, label: String, atMillis: Long) {
        val elapsed = atMillis - startedAtMillis
        val sameApply = entries.indexOfLast { it.channel == channel }
            .takeIf { it >= 0 && entries[it].atMillis == elapsed }
        val entry = Entry(channel = channel, label = label, atMillis = elapsed)
        if (sameApply != null) entries[sameApply] = entry else entries.add(entry)
    }

    private fun screenLabel(): String {
        val surface = surfaces.lastOrNull() ?: return "nav-other"
        if (surface != StartupSurface.HOME_CONTENT) return surface.label
        val open = cards.values.count { !it.settled() }
        return if (cards.isEmpty() || open > 0) {
            "$CONTENT_PLACEHOLDERS(open=$open/${cards.size})"
        } else {
            "$CONTENT_SETTLED(cards=${cards.size})"
        }
    }

    private fun chromeLabel(): String {
        val running = runningAnimations.values.distinct().sortedBy { it.ordinal }
        return if (running.isEmpty()) {
            "chrome-rest"
        } else {
            "chrome-animating(${running.joinToString(separator = ",") { it.label }})"
        }
    }

    private fun CardThumbnail.settled(): Boolean =
        !hasThumbnail || (thumbnailUri != null && thumbnailUri in settledImages)

    private data class CardThumbnail(val hasThumbnail: Boolean, val thumbnailUri: String?)

    private data class Entry(val channel: Channel, val label: String, val atMillis: Long)

    private enum class Channel { SCREEN, CHROME, REVEAL }

    companion object {
        const val CONTENT_PLACEHOLDERS = "home-content-placeholders"
        const val CONTENT_SETTLED = "home-content-settled"
    }
}
