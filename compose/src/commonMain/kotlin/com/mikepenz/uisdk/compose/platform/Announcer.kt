package com.mikepenz.uisdk.compose.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import com.mikepenz.uisdk.compose.layer.HostedPersistentLayer
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.platform.ANNOUNCE_CLEAR_DELAY
import com.mikepenz.uisdk.core.platform.Announcement
import com.mikepenz.uisdk.core.platform.AnnouncementQueue
import com.mikepenz.uisdk.core.platform.Politeness
import com.mikepenz.uisdk.core.platform.monotonicMillis
import kotlinx.coroutines.delay
import kotlin.time.Duration

/** Test tag of the polite live-region node emitted by [AnnouncerRegions]. */
public const val POLITE_REGION_TAG: String = "uisdk-live-polite"

/** Test tag of the assertive live-region node emitted by [AnnouncerRegions]. */
public const val ASSERTIVE_REGION_TAG: String = "uisdk-live-assertive"

/**
 * Compose front of the core [AnnouncementQueue] (ui-sdk `announce`). [announce] writes a message; [AnnouncerRegions]
 * renders each live region as an invisible semantics node with `liveRegion`, which screen readers speak when the text
 * changes. Reading [polite]/[assertive] in composition subscribes to changes, including expiry.
 */
@Stable
public class Announcer internal constructor(
    /** The underlying pure queue. */
    public val queue: AnnouncementQueue,
    private val clock: () -> Long,
) {
    private var tick by mutableLongStateOf(0L)
    private val unsubscribe = queue.subscribe { tick++ }

    /** The current polite message, or `""`. Observable. */
    public val polite: String get() = read(Politeness.Polite)

    /** The current assertive message, or `""`. Observable. */
    public val assertive: String get() = read(Politeness.Assertive)

    /** Current message of the [politeness] region. Observable. */
    public fun current(politeness: Politeness): String = read(politeness)

    private fun read(politeness: Politeness): String {
        @Suppress("UNUSED_VARIABLE")
        val subscribe = tick
        return queue.current(politeness)
    }

    /** Announces [text] to screen readers; see [AnnouncementQueue.announce]. */
    public fun announce(text: String, politeness: Politeness = Politeness.Polite): Announcement? =
        queue.announce(text, politeness)

    /** Empties both live regions immediately. */
    public fun clear(): Unit = queue.clear()

    /** Re-evaluates expiry (lazily pruned in [queue]) and refreshes observers. */
    public fun refresh() {
        queue.active()
        tick++
    }

    internal suspend fun awaitExpiry() {
        val next = queue.nextExpiry() ?: return
        val wait = next - clock()
        if (wait > 0) delay(wait)
        refresh()
    }

    internal fun dispose() = unsubscribe()
}

/**
 * Remembers an [Announcer] over a fresh [AnnouncementQueue] using [clock] and [clearDelay] (messages disappear after
 * seven seconds by default). Pass [queue] to share one across the app. Emit its regions once near the root with
 * [AnnouncerRegions] or [AnnouncerHost].
 */
@Composable
public fun rememberAnnouncer(
    clock: () -> Long = ::monotonicMillis,
    clearDelay: Duration = ANNOUNCE_CLEAR_DELAY,
    queue: AnnouncementQueue = remember(clock, clearDelay) { AnnouncementQueue(clock, clearDelay) },
): Announcer {
    val announcer = remember(queue, clock) { Announcer(queue, clock) }
    androidx.compose.runtime.DisposableEffect(announcer) { onDispose(announcer::dispose) }
    return announcer
}

/** The nearest [Announcer] provided by [AnnouncerHost], or `null`. */
public val LocalAnnouncer: ProvidableCompositionLocal<Announcer?> = staticCompositionLocalOf<Announcer?> { null }

/**
 * Emits the two invisible live-region nodes (polite and assertive) of [announcer] and clears expired messages on
 * schedule. Nodes are tagged [POLITE_REGION_TAG] / [ASSERTIVE_REGION_TAG] and draw nothing; they take no room, but
 * each is one pixel large and on a pixel of its own, since Android and iOS leave a node without bounds, and Android one
 * that others cover, out of what a screen reader reads. So keep them inside the window and uncovered. A region without a
 * message is hidden from screen readers. Below a [PopupHost] they are a persistent layer of it above every other one,
 * [PersistentLayer]s composed later included: a modal layer, which hides the page from screen readers, leaves them
 * readable, and nothing of the host covers them; [modifier] then applies inside that layer, at the host's top left corner.
 */
@Composable
public fun AnnouncerRegions(announcer: Announcer, modifier: Modifier = Modifier) {
    val polite = announcer.polite
    val assertive = announcer.assertive
    LaunchedEffect(announcer, polite, assertive) { announcer.awaitExpiry() }
    // Without a host this composes where it is. On top: Android leaves out a region another layer covers.
    HostedPersistentLayer(onTop = true) {
        Box(modifier) {
            LiveRegion(Modifier.tagged(POLITE_REGION_TAG, polite), LiveRegionMode.Polite, polite)
            LiveRegion(Modifier.tagged(ASSERTIVE_REGION_TAG, assertive), LiveRegionMode.Assertive, assertive)
        }
    }
}

/**
 * One invisible polite live region holding [text], for a part that speaks a state of its own, such as the option a
 * picker highlights. A screen reader speaks the text when it changes; unlike a message of an [Announcer] it stays until
 * it changes again, and an empty one is hidden from screen readers. No [AnnouncerHost] is needed. [modifier] applies to
 * the node that holds the text, for a slot or a test tag.
 *
 * It is placed like the regions of [AnnouncerRegions]: it takes no room where it is called, has a pixel of its own at
 * the top left corner and, below a [PopupHost], lies above every [PersistentLayer], so neither a clip around the caller
 * nor a layer composed later takes it from a screen reader.
 */
@Composable
public fun AnnouncementRegion(text: String, modifier: Modifier = Modifier) {
    HostedPersistentLayer(onTop = true) { LiveRegion(modifier, LiveRegionMode.Polite, text) }
}

private fun Modifier.tagged(tag: String, message: String): Modifier = semantics {
    testTag = tag
    text = AnnotatedString(message)
}

@Composable
private fun LiveRegion(modifier: Modifier, mode: LiveRegionMode, text: String) {
    val semantics = modifier.semantics {
        liveRegion = mode
        contentDescription = text
        // With bounds, an empty region would be a blank stop on the way through the screen.
        if (text.isEmpty()) hideFromAccessibility()
    }
    // The node has a pixel to be read from, placed by a parent that takes none.
    val column = remember { RegionColumn() }
    Layout(content = { Layout(content = {}, modifier = semantics) { _, _ -> layout(1, 1) {} } }) { measurables, _ ->
        val region = measurables.first().measure(Constraints.fixed(1, 1))
        layout(0, 0) { region.place(column.index, 0) }
    }
}

private val takenColumns = mutableSetOf<Int>()

/** The column of one region's pixel: of regions on the same one, Android reads only the last. */
private class RegionColumn : RememberObserver {
    val index: Int = generateSequence(0) { it + 1 }.first { takenColumns.add(it) }

    override fun onRemembered(): Unit = Unit

    override fun onForgotten() {
        val _ = takenColumns.remove(index)
    }

    override fun onAbandoned(): Unit = onForgotten()
}

/**
 * Provides [announcer] through [LocalAnnouncer] to [content] and emits its live regions after it. Place once at the
 * root of a window/screen.
 */
@Composable
public fun AnnouncerHost(
    announcer: Announcer = rememberAnnouncer(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalAnnouncer provides announcer) {
        content()
        AnnouncerRegions(announcer)
    }
}
