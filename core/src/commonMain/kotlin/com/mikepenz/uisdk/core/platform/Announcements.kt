package com.mikepenz.uisdk.core.platform

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How urgently a screen reader should read an announcement. */
public enum class Politeness {
    /** Wait for a pause (default). */
    Polite,

    /** Interrupt the current speech; use sparingly. */
    Assertive,
}

/** A message in a live region, valid until [expiresAt] (queue clock milliseconds). */
public data class Announcement(val id: Long, val text: String, val politeness: Politeness, val expiresAt: Long)

/** Default time (ms) after which an announced region is emptied (ui-sdk: seven seconds). */
public val ANNOUNCE_CLEAR_DELAY: Duration = 7.seconds

/**
 * Pure model of ui-sdk's shared live regions (`announce`). One region per [Politeness] holds the latest message and is
 * cleared [clearDelay] after it was announced. The Compose layer renders [current] into an invisible live-region node
 * (or forwards to the platform announcer) and observes via [subscribe] / [revision].
 *
 * Deduplication: announcing the same text again while that text is still in its region is dropped (a live region only
 * speaks when its content changes), and blank text is ignored.
 */
public class AnnouncementQueue(
    private val clock: () -> Long = ::monotonicMillis,
    private val clearDelay: Duration = ANNOUNCE_CLEAR_DELAY,
) {
    private val regions = HashMap<Politeness, Announcement>()
    private val listeners = ArrayList<() -> Unit>()
    private var nextId = 1L

    /** Increments whenever a region changes (announce, expiry, clear); use as a recomposition key. */
    public var revision: Long = 0
        private set

    private fun prune() {
        val now = clock()
        val expired = regions.filterValues { it.expiresAt <= now }.keys
        if (expired.isNotEmpty()) {
            expired.forEach { regions.remove(it) }
            changed()
        }
    }

    private fun changed() {
        revision++
        listeners.toList().forEach { it() }
    }

    /**
     * Writes [text] to the region of [politeness]. Returns the new [Announcement], or `null` when the text is blank or
     * identical to what that region currently holds.
     */
    public fun announce(text: String, politeness: Politeness = Politeness.Polite): Announcement? {
        prune()
        val trimmed = text.trim()
        if (trimmed.isEmpty() || regions[politeness]?.text == trimmed) return null
        val a = Announcement(nextId++, trimmed, politeness, clock() + clearDelay.inWholeMilliseconds)
        regions[politeness] = a
        changed()
        return a
    }

    /** The current message of the [politeness] region, or `""` when empty or expired. */
    public fun current(politeness: Politeness): String {
        prune()
        return regions[politeness]?.text.orEmpty()
    }

    /** All live announcements (assertive first). */
    public fun active(): List<Announcement> {
        prune()
        return listOfNotNull(regions[Politeness.Assertive], regions[Politeness.Polite])
    }

    /**
     * Clock time at which the earliest live announcement expires, or `null` when none is live. Expiry is evaluated
     * lazily on access; consumers schedule a re-read (and a UI refresh) for this time.
     */
    public fun nextExpiry(): Long? {
        prune()
        return regions.values.minOfOrNull { it.expiresAt }
    }

    /** Empties both regions immediately. */
    public fun clear() {
        if (regions.isNotEmpty()) {
            regions.clear()
            changed()
        }
    }

    /** Registers [listener] for region changes; returns a function that unregisters it. */
    public fun subscribe(listener: () -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }
}
