package com.mikepenz.uisdk.core.list

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controllable
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.selection.SelectionState

/** An entry of list data: an option, a group of options or a separator. */
public sealed interface ListEntry<out K>

/**
 * A list option: [value] key, display [label], extra match [keywords] and [disabled] flag.
 *
 * An [agentHidden] option is kept from the agent bridge: components given this data never tell it to an agent, also
 * while their list is closed or has not composed it, and no agent action or `set` names it or changes whether it is
 * chosen, save by choosing another single one. People see and choose it as any other.
 *
 * [agentSecret] redacts its label and, while it is chosen, the component's value; a component with such an option offers
 * agents no named actions. [agentConfirm] is why an action that chooses or unchooses it needs the app's approval. In a
 * lazy list these fields are the only way to mark a row: the `agentX` modifiers fail there.
 *
 * Options compare by their fields, so a freshly built list of equal options equals the previous one (callers need not
 * memoize the items they pass to a list).
 */
public data class ListOption<K : Any>(
    public val value: K,
    public val label: String = value.toString(),
    public val keywords: List<String> = emptyList(),
    public val disabled: Boolean = false,
    public val agentHidden: Boolean = false,
    public val agentSecret: Boolean = false,
    public val agentConfirm: String? = null,
) : ListEntry<K>

/**
 * A labeled group of options; it is dropped from the filtered result when none of its options match.
 *
 * Groups compare by their fields (structurally, like [ListOption]). [agentHidden], [agentSecret] and [agentConfirm] say
 * of the group and every option in it what those of [ListOption] say of one option; an option's own [agentConfirm] wins.
 */
public data class ListGroup<K : Any>(
    public val label: String,
    public val items: List<ListOption<K>>,
    public val agentHidden: Boolean = false,
    public val agentSecret: Boolean = false,
    public val agentConfirm: String? = null,
) : ListEntry<K>

/** A separator; only kept between entries that remain after filtering. */
public data object ListSeparator : ListEntry<Nothing>

/**
 * The options of this data in order, those of its groups included. The options of a marked group carry its agent marks
 * themselves, so a component of your own can read them off each option.
 */
public fun <K : Any> List<ListEntry<K>>.options(): List<ListOption<K>> = flatMap {
    when (it) {
        is ListOption<K> -> listOf(it)
        is ListGroup<K> -> it.markedItems()
        ListSeparator -> emptyList()
    }
}

private fun <K : Any> ListGroup<K>.markedItems(): List<ListOption<K>> = if (!agentHidden && !agentSecret && agentConfirm == null) {
    items
} else {
    items.map {
        it.copy(
            agentHidden = it.agentHidden || agentHidden,
            agentSecret = it.agentSecret || agentSecret,
            agentConfirm = it.agentConfirm ?: agentConfirm,
        )
    }
}

/** Plain strings as list options (value = label). */
public fun listOptionsOf(vararg labels: String): List<ListOption<String>> = labels.map { ListOption(it) }

/**
 * Decides which options match a query. [score] returns `0.0` to hide an option, otherwise a rank: higher ranks come
 * first (equal ranks keep their order).
 */
public fun interface ListFilter<K : Any> {
    /** Rank of [option] for [query]; [query] is already folded with [foldForMatch] (fold labels yourself). */
    public fun score(option: ListOption<K>, query: String): Double
}

/** Lowercases [text] and strips common Latin diacritics, the folding used by the built-in filters. */
public fun foldForMatch(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text.lowercase()) {
        val plain = FOLD[ch]
        if (plain == null) sb.append(ch) else sb.append(plain)
    }
    return sb.toString()
}

private val FOLD: Map<Char, String> = buildMap {
    val groups = mapOf(
        "a" to "àáâãäåāăą",
        "c" to "çćč",
        "d" to "ďđ",
        "e" to "èéêëēėęě",
        "g" to "ğ",
        "i" to "ìíîïīį",
        "l" to "ł",
        "n" to "ñńň",
        "o" to "òóôõöøōő",
        "r" to "ř",
        "s" to "śšş",
        "t" to "ť",
        "u" to "ùúûüūůű",
        "y" to "ýÿ",
        "z" to "źżž",
        "ss" to "ß",
        "ae" to "æ",
        "oe" to "œ",
    )
    for ((plain, chars) in groups) for (c in chars) put(c, plain)
}

private fun texts(o: ListOption<*>): List<String> = (listOf(o.label) + o.keywords).map(::foldForMatch)

// One instance each. A binding keeps its filter in snapshot state, so a factory that hands out a new one on every call
// (as a lambda without captures may on Android) recomposes a list forever.
private val Contains = ListFilter<Any> { o, q -> if (q.isEmpty() || texts(o).any { q in it }) 1.0 else 0.0 }
private val StartsWith = ListFilter<Any> { o, q -> if (q.isEmpty() || texts(o).any { it.startsWith(q) }) 1.0 else 0.0 }
private val KeepAll = ListFilter<Any> { _, _ -> 1.0 }

// The filters read only the label and keywords of an option, never its key.
@Suppress("UNCHECKED_CAST")
private fun <K : Any> ListFilter<Any>.forKeys(): ListFilter<K> = this as ListFilter<K>

/** Default filter: options whose label or keywords contain the query (case and accent insensitive). */
public fun <K : Any> containsFilter(): ListFilter<K> = Contains.forKeys()

/** Filter for options whose label or keywords start with the query. */
public fun <K : Any> startsWithFilter(): ListFilter<K> = StartsWith.forKeys()

/** Keeps every option (for results a server already filtered). */
public fun <K : Any> noFilter(): ListFilter<K> = KeepAll.forKeys()

/** Which element holds focus: the highlighted option itself (`Real`) or an input beside the list (`Virtual`). */
public enum class ListFocus { Real, Virtual }

/** Details of a highlight change: [index] among the matching options (`-1` when nothing is highlighted). */
public class ListHighlightDetails(public val index: Int, public val source: ChangeSource)

private const val PAGE = 10

/** Why a highlight change is asked for, the reason of `onHighlightedChange`. */
public enum class ListHighlightReason {
    /** Code asked for it. */
    Imperative,

    /** Arrow, Page, Home/End or Ctrl+N/P keys. */
    ListNavigation,

    /** Typed characters. */
    Typeahead,

    /** A pointer moved over the option. */
    ItemHover,

    /** A press on the option. */
    ItemPress,

    /** The option itself took focus. */
    ItemFocus,
}

private fun reasonOf(source: ChangeSource): ListHighlightReason = when (source) {
    ChangeSource.Mouse, ChangeSource.Touch, ChangeSource.Pen -> ListHighlightReason.ItemHover
    ChangeSource.Keyboard -> ListHighlightReason.ListNavigation
    else -> ListHighlightReason.Imperative
}

/** What a controlled highlight was last asked to be, and what to do once the owner passes it back. */
private class HighlightRequest<K : Any>(val key: K?, val source: ChangeSource, var then: (() -> Unit)? = null)

/**
 * Kotlin equivalent of `createOptionList`: moves a highlight through options with the keyboard, filters them by a query
 * and can make the selection follow the highlight.
 *
 * - [items] are the options as data (options, groups, separators); [query] + [filter] (default contains) narrow them;
 *   disabled options are skipped by the keyboard. [loop] wraps at the ends.
 * - Keys ([keydown]): Up/Down move one, PageUp/PageDown move [page] (stopping at the ends), Cmd+Down/Cmd+Up last/first,
 *   Ctrl+N/Ctrl+P next/previous when [ctrlNavigation] (Apple platforms), and with [ListFocus.Real] Home/End first/last
 *   and typed characters through the [typeahead] hook. With [ListFocus.Virtual] Home/End/typing stay with the input.
 * - [selection] with [selectionFollowsFocus] chooses the highlighted option on keyboard moves (Shift extends in
 *   multiple mode). With [ListFocus.Real] Shift+Arrow extends a range in multiple mode either way. Choosing otherwise (Enter/Space) is up to the caller.
 * - After the query changes call [moveToFirst]; with no match the highlight becomes `null`.
 * - [onHighlight] runs when the highlight moves; [onEnd] when it reaches the last option (load the next page).
 * - The highlight is uncontrolled until [sync] is called. [onHighlightedChange] runs before every change asked for:
 *   uncontrolled, [ChangeDetails.cancel] refuses it; controlled, nothing changes until the owner passes the new key to
 *   [sync]. [onHighlight] and [onEnd] run when the highlight actually changed, and a selection that follows focus follows
 *   then.
 */
public class OptionListState<K : Any> internal constructor(
    private val source: () -> List<ListEntry<K>>,
    private val query: () -> String = { "" },
    private val filter: () -> ListFilter<K> = { containsFilter() },
    private val loop: () -> Boolean = { true },
    private val focus: ListFocus = ListFocus.Real,
    private val typeahead: ((NavEvent, List<ListOption<K>>, K?) -> K?)? = null,
    private val selection: SelectionState<K>? = null,
    private val selectionFollowsFocus: Boolean = false,
    private val ctrlNavigation: Boolean = false,
    private val page: () -> Int = { PAGE },
    private val onHighlight: ((K?, ListHighlightDetails) -> Unit)? = null,
    private val onEnd: (() -> Unit)? = null,
    initialHighlighted: K? = null,
    onHighlightedChange: ((K?, ChangeDetails<ListHighlightReason>) -> Unit)? = null,
) {
    private val holder = Controllable<K?, ListHighlightReason>(initialHighlighted, onHighlightedChange)
    private var request: HighlightRequest<K>? = null

    /** The highlighted option key, or `null`. */
    public val highlighted: K? get() = holder.value

    /** Whether the caller owns the highlight, see [sync]. */
    public val isControlled: Boolean get() = holder.isControlled

    /** The entries that match the query, in display order: empty groups are removed, separators only sit between entries. */
    public fun items(): List<ListEntry<K>> {
        val q = foldForMatch(query())
        val f = filter()
        val entries = source()
        val out = ArrayList<ListEntry<K>>(entries.size)
        // Ranking applies within each top-level run of plain options.
        val run = Ranked<K>()
        for (entry in entries) {
            when (entry) {
                is ListOption<K> -> run.offer(entry, f.score(entry, q))
                is ListGroup<K> -> {
                    val members = Ranked<K>()
                    for (option in entry.items) members.offer(option, f.score(option, q))
                    if (!members.isEmpty()) {
                        run.drainTo(out)
                        out.add(entry.copy(items = ArrayList<ListOption<K>>(members.size).also { members.drainTo(it) }))
                    }
                }
                ListSeparator -> {
                    run.drainTo(out)
                    out.add(ListSeparator)
                }
            }
        }
        run.drainTo(out)
        return trimSeparators(out)
    }

    // Matching options with their scores. Sorts, best first and stably, only when they are not in that order already.
    private class Ranked<K : Any> {
        private val options = ArrayList<ListOption<K>>()
        private val scores = ArrayList<Double>()
        private var sorted = true

        val size: Int get() = options.size

        fun isEmpty(): Boolean = options.isEmpty()

        fun offer(option: ListOption<K>, score: Double) {
            if (!(score > 0.0)) return
            if (scores.isNotEmpty() && score > scores.last()) sorted = false
            options.add(option)
            scores.add(score)
        }

        fun drainTo(out: MutableList<in ListOption<K>>) {
            if (sorted) {
                out.addAll(options)
            } else {
                options.indices.sortedByDescending { scores[it] }.forEach { out.add(options[it]) }
            }
            options.clear()
            scores.clear()
            sorted = true
        }
    }

    private fun trimSeparators(entries: List<ListEntry<K>>): List<ListEntry<K>> {
        val out = ArrayList<ListEntry<K>>()
        for (e in entries) {
            if (e === ListSeparator && (out.isEmpty() || out.last() === ListSeparator)) continue
            out.add(e)
        }
        while (out.isNotEmpty() && out.last() === ListSeparator) out.removeAt(out.size - 1)
        return out
    }

    /** All matching options (disabled included) in display order. */
    public fun options(): List<ListOption<K>> = items().options()

    /** How many options match the query (for an empty-state message). */
    public fun count(): Int = options().size

    /** Whether the option with [key] matches the query (use to hide non-matching rendered options). */
    public fun shows(key: K): Boolean = options().any { it.value == key }

    /** Whether [key] is highlighted. */
    public fun isHighlighted(key: K): Boolean = key == highlighted

    private fun enabled(): List<ListOption<K>> = options().filter { !it.disabled }

    /**
     * Highlights [key] (or nothing with `null`) for [reason], which follows from [source] unless given. Returns whether
     * the highlight changed or, when controlled, whether the change was asked of the owner; `false` when the callback
     * canceled it.
     */
    public fun highlight(
        key: K?,
        source: ChangeSource = ChangeSource.Programmatic,
        reason: ListHighlightReason = reasonOf(source),
    ): Boolean {
        if (key != null && options().none { it.value == key }) return false
        if (key == highlighted) return false
        // Before the callback, which may already pass the key back.
        if (isControlled) request = HighlightRequest(key, source)
        if (!holder.change(key, reason, source)) {
            request = null
            return false
        }
        if (!isControlled) changed(key, source)
        return true
    }

    /**
     * Makes the highlight controlled and shows [highlighted], the owner's value, `null` for nothing highlighted. It is
     * taken as it is, also when no matching option has that key.
     */
    public fun sync(highlighted: K?) {
        val previous = holder.value
        holder.sync(highlighted)
        if (highlighted == previous) return
        val asked = request?.takeIf { it.key == highlighted }
        request = null
        changed(highlighted, asked?.source ?: ChangeSource.Programmatic)
        asked?.then?.invoke()
    }

    /**
     * Hands the highlight back to this state, which keeps it. A clear that was asked for happens now: an owner whose
     * `null` means "uncontrolled" answers such a request by releasing.
     */
    public fun release() {
        if (!isControlled) return
        holder.release()
        val asked = request
        request = null
        if (asked != null && asked.key == null && holder.value != null) {
            holder.set(null)
            changed(null, asked.source)
        }
    }

    private fun changed(key: K?, source: ChangeSource) {
        val all = options()
        val index = if (key == null) -1 else all.indexOfFirst { it.value == key }
        onHighlight?.invoke(key, ListHighlightDetails(index, source))
        if (key != null && all.isNotEmpty() && all.last().value == key) onEnd?.invoke()
    }

    /**
     * Moves the highlight by [steps] enabled options. With [wrap] (default [loop]) a single step wraps around; larger
     * steps stop at the ends. From no highlight a forward step lands on the first option and a backward step on the
     * last. Highlights nothing when no option matches. Returns the highlighted key.
     */
    public fun move(steps: Int, wrap: Boolean = loop(), source: ChangeSource = ChangeSource.Programmatic): K? {
        val list = enabled()
        if (list.isEmpty()) {
            highlight(null, source)
            return null
        }
        val current = list.indexOfFirst { it.value == highlighted }
        val target = when {
            current < 0 -> if (steps > 0) minOf(steps - 1, list.size - 1) else list.size - 1
            else -> {
                val raw = current + steps
                when {
                    raw in list.indices -> raw
                    wrap && (steps == 1 || steps == -1) -> if (raw < 0) list.size - 1 else 0
                    else -> raw.coerceIn(0, list.size - 1)
                }
            }
        }
        highlight(list[target].value, source)
        return list[target].value
    }

    /** Highlights the first enabled option (call after the query changed); `null` when none matches. */
    public fun moveToFirst(source: ChangeSource = ChangeSource.Programmatic): K? {
        val first = enabled().firstOrNull()?.value
        highlight(first, source)
        return first
    }

    /** Highlights the last enabled option. */
    public fun moveToLast(source: ChangeSource = ChangeSource.Programmatic): K? {
        val last = enabled().lastOrNull()?.value
        highlight(last, source)
        return last
    }

    /** Handles a key press; returns the key moved to, or `null` for keys it does not handle (Enter, Space, Escape...). */
    public fun keydown(event: NavEvent): K? {
        if (event.defaultPrevented || event.alt) return null
        val real = focus == ListFocus.Real
        val moved: K? = when {
            event.key == NavKey.ArrowDown && event.meta -> moveToLast(ChangeSource.Keyboard)
            event.key == NavKey.ArrowUp && event.meta -> moveToFirst(ChangeSource.Keyboard)
            event.key == NavKey.ArrowDown && !event.ctrl -> move(1, loop(), ChangeSource.Keyboard)
            event.key == NavKey.ArrowUp && !event.ctrl -> move(-1, loop(), ChangeSource.Keyboard)
            event.key == NavKey.PageDown && !event.primary -> move(page().coerceAtLeast(1), false, ChangeSource.Keyboard)
            event.key == NavKey.PageUp && !event.primary -> move(-page().coerceAtLeast(1), false, ChangeSource.Keyboard)
            ctrlNavigation && event.ctrl && !event.meta && event.isChar('n') -> move(1, loop(), ChangeSource.Keyboard)
            ctrlNavigation && event.ctrl && !event.meta && event.isChar('p') -> move(-1, loop(), ChangeSource.Keyboard)
            real && event.key == NavKey.Home && !event.primary -> moveToFirst(ChangeSource.Keyboard)
            real && event.key == NavKey.End && !event.primary -> moveToLast(ChangeSource.Keyboard)
            real && event.isTypedCharacter && typeahead != null -> {
                val target = typeahead.invoke(event, enabled(), highlighted)
                if (target != null) highlight(target, ChangeSource.Keyboard, ListHighlightReason.Typeahead)
                target
            }
            else -> null
        }
        val extend = event.shift && selection?.isMultiple == true
        // Shift+Arrow extends a range also where the selection does not follow focus.
        val arrow = event.key == NavKey.ArrowUp || event.key == NavKey.ArrowDown
        if (moved != null && selection != null && (selectionFollowsFocus || real && extend && arrow)) {
            val follow = {
                val _ = if (extend) {
                    selection.extend(moved, null, true, SelectionReason.ListNavigation, ChangeSource.Keyboard)
                } else {
                    selection.choose(moved, SelectionReason.ListNavigation, ChangeSource.Keyboard)
                }
            }
            // Not after a canceled move. A controlled one is followed when the owner makes it, see [sync].
            if (highlighted == moved) follow() else request?.takeIf { it.key == moved }?.then = follow
        }
        return moved
    }
}

/** Creates an [OptionListState]; see it for what the parameters do. */
public fun <K : Any> createOptionList(
    items: () -> List<ListEntry<K>>,
    query: () -> String = { "" },
    filter: () -> ListFilter<K> = { containsFilter() },
    loop: () -> Boolean = { true },
    focus: ListFocus = ListFocus.Real,
    typeahead: ((NavEvent, List<ListOption<K>>, K?) -> K?)? = null,
    selection: SelectionState<K>? = null,
    selectionFollowsFocus: Boolean = false,
    ctrlNavigation: Boolean = false,
    page: () -> Int = { PAGE },
    onHighlight: ((K?, ListHighlightDetails) -> Unit)? = null,
    onEnd: (() -> Unit)? = null,
    initialHighlighted: K? = null,
    onHighlightedChange: ((K?, ChangeDetails<ListHighlightReason>) -> Unit)? = null,
): OptionListState<K> = OptionListState(
    items, query, filter, loop, focus, typeahead, selection, selectionFollowsFocus, ctrlNavigation, page,
    onHighlight, onEnd, initialHighlighted,
    onHighlightedChange,
)
