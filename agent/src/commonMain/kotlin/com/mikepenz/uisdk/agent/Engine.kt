package com.mikepenz.uisdk.agent

import androidx.compose.runtime.Recomposer
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import com.mikepenz.uisdk.compose.semantics.withHiddenAgentOptions
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Frames a tree has to stay the same: while the recomposer is idle, and while something keeps it busy. */
private const val STABLE_IDLE = 2
private const val STABLE_BUSY = 20

/** Or how long, when reading is slow and an animation that changes nothing keeps the recomposer busy. */
private val BUSY_QUIET = 500.milliseconds
private const val MAX_OPTIONS_LISTED = 15

/** How many closed places one search opens, and how deep inside one another. */
private const val MAX_DOORS = 40
private const val MAX_DOOR_DEPTH = 3
private const val QUERY_LIMIT = 50
private const val QUERY_MAX = 100

/** How much of the reasons for an approval, or of what an action answers, a reply tells. */
private const val MAX_REASONS = 200

/** What a layer is, or fills one: `close` dismisses the layer, as Escape does. */
private val DISMISSIBLE = setOf("dialog", "alertdialog", "drawer", "popover", "command")

/** A ref at the start of a reply line: what the agent has been told exists. App text cannot start a line. */
private val TOLD = Regex("^(?: *|appeared: |changed: )(e\\d+) ", RegexOption.MULTILINE)

/** Picks its text from what is typed, instead of from a list of choices. */
private val TYPED = setOf("autocomplete", "command", "trigger-menu")

internal class Step(val on: String, val verb: String, val values: List<String>?, val action: String? = null)

internal class Engine(private val source: UiSource, private val policy: () -> AgentPolicy) {
    private val builder = ScreenBuilder()

    /** What the policy approved during the current step, so that one confirm-marked control is asked about once. */
    private val approved = HashSet<Long>()

    /** The same for an entry that was only data when it was asked about: its ref, value and reason. */
    private var approvedEntry: Triple<String, String?, String>? = null

    /** A `set` that was approved for a confirm-marked control: its ref, the values asked for and the reason. */
    private var approvedSet: Triple<String, List<String>, String>? = null

    /** The closed places the current step was allowed to open. */
    private val permitted = HashSet<Door>()

    /** The labels [AgentPolicy.allow] was told for the values of the step's `set`, by value. */
    private var approvedLabels: Map<String, String> = emptyMap()

    /** The refs replies have named, so that what a closing modal reveals is listed only when it is news. */
    private val told = HashSet<String>()

    private fun tell(reply: String): String = reply.also { TOLD.findAll(it).forEach { match -> told += match.groupValues[1] } }

    private suspend fun screen(): Screen = source.onUi { read() }

    /** Only inside [UiSource.onUi]. */
    private fun read(): Screen = builder.build(source.roots(), policy().actions)

    /**
     * Names read from the platform's accessibility tree lag behind the UI, right after the app starts or a screen changes
     * by itself: there a read waits for them first.
     */
    private suspend fun catchUp() {
        if (((source as? MainThreadSource)?.quietMillis ?: 0) > 0) settle()
    }

    /** When the running `ui_act` call arrived. */
    private var callStarted: TimeMark = TimeSource.Monotonic.markNow()

    suspend fun snapshot(within: String?): String {
        catchUp()
        val screen = screen()
        val scope = within?.let { resolve(screen, it).entry }
        return tell(formatSnapshot(screen, scope))
    }

    // ui_act

    /** [received] is when the call reached the app: approval time counts from then. */
    suspend fun act(steps: List<Step>, received: TimeMark): Pair<String, Boolean> {
        callStarted = received
        catchUp()
        val before = observe(screen())
        var failure: String? = null
        var done = 0
        var pending = false
        val notes = mutableListOf<String>()
        for (step in steps) {
            try {
                perform(step)?.let { notes += it }
                if (!settle()) pending = true
                done++
            } catch (e: AgentFailure) {
                failure = e.message
                settle()
                break
            }
        }
        val delta = formatDelta(before, observe(screen()), told)
        val reply = buildString {
            if (failure == null) {
                append("ok ").append(done).append('/').append(steps.size)
            } else {
                append("failed at step ").append(done + 1).append('/').append(steps.size).append(": ").append(failure)
            }
            if (pending) append(" (pending: still working after ").append(policy().settleTimeout).append(" ms)")
            notes.forEach { append('\n').append(it) }
            append('\n').append(delta.ifEmpty { "no visible change" })
        }
        return tell(reply) to (failure != null)
    }

    private suspend fun perform(step: Step): String? {
        permitted.clear()
        approved.clear()
        approvedEntry = null
        approvedSet = null
        approvedLabels = emptyMap()
        var target = locate(step.on)
        if (step.verb == "run") return run(target, step.action.orEmpty(), step.values.orEmpty()).let { null }
        if (step.verb == "expect") return expect(target, step.values.orEmpty()).let { null }
        check(target)
        val box = if (step.verb == "toggle") target.box()?.takeIf { it.confirm != null } else null
        if (approve(target, step.verb, step.values.orEmpty(), box ?: target.confirmed())) {
            target = same(target)
            if (box != null && target.box()?.confirm != box.confirm) throw changedWhileAsked(target)
        }
        return when (step.verb) {
            "click" -> click(target).let { null }
            "toggle" -> toggle(target).let { null }
            "open" -> open(target, true)
            "close" -> open(target, false)
            "set" -> set(target, step.values ?: throw AgentFailure("set needs a \"value\"")).let { null }
            else -> throw AgentFailure("unknown \"do\": ${step.verb.quoted()}; use click, set, toggle, open, close, run or expect")
        }
    }

    /**
     * [resolve], opening the closed menus and sections a `"Place > Name"` path leads through, and else looking behind the
     * closed sections, tabs and pages for a name that fits nothing on the screen.
     */
    private suspend fun locate(on: String): Target = try {
        resolve(screen(), on)
    } catch (failure: AgentFailure) {
        try {
            along(on, failure)
        } catch (_: NothingCalled) {
            behind(on, failure)
        }
    }

    private suspend fun along(on: String, failure: AgentFailure): Target {
        val place = on.substringBeforeLast('>', "").trim()
        val scope = if (place.isEmpty()) {
            null
        } else {
            try {
                locate(place)
            } catch (_: AgentFailure) {
                null
            }
        }
        if (scope == null || scope.item != null || scope.entry.open != false) throw failure
        check(scope)
        val now = if (approve(scope, "open", emptyList())) same(scope).entry else entry(scope.entry.ref)
        if (!expand(now)) throw failure
        return resolve(screen(), on)
    }

    // closed places

    private class Hit(val route: List<Door>, val on: String)

    /** The one place behind what is closed that holds [on]: it is opened again and left open. */
    private suspend fun behind(on: String, failure: AgentFailure): Target {
        val path = on.split('>').map { it.trim() }.filter { it.isNotEmpty() }
        val name = path.lastOrNull()?.takeUnless { REF.matches(it) } ?: throw failure
        val places = path.dropLast(1)
        val known = screen().controls().map { it.ref }.toSet()
        val hits = mutableListOf<Hit>()
        lookBehind { route, seen, now ->
            // A word of a place names a door on the way, or else something around the control.
            val rest = places.filterNot { place -> route.any { containsWords(it.place, place) } }
            val query = (rest + name).joinToString(" > ")
            try {
                val _ = resolve(now, query) { it.ref !in seen }
                hits += Hit(route, query)
            } catch (_: NothingCalled) {
                // Not here.
            } catch (_: Ambiguous) {
                hits += Hit(route, query)
            }
        }
        // What holds it further in is found there, not also at the door in front of it.
        val found = hits.filter { hit -> hits.none { it !== hit && it.route.take(hit.route.size) == hit.route } }
        if (found.isEmpty()) throw failure
        if (found.size > 1) {
            val listed = found.take(MAX_OPTIONS_LISTED).joinToString { hit -> hit.route.joinToString(" > ") { it.place }.quoted() }
            throw AgentFailure(
                "${name.quoted()} is in ${found.size} closed places: $listed. Put the one you mean first, like " +
                    "${"${found.first().route.last().place} > $name".quoted()}",
            )
        }
        val hit = found.single()
        hit.route.forEach { door -> enter(door) ?: throw failure }
        return resolve(screen(), hit.on) { it.ref !in known }
    }

    /**
     * Opens one closed section, other tab and other page at a time, and what each of those brings with it, shows [visit]
     * the way there, the refs that were on the screen before and the screen as it is then, and puts it back.
     */
    private suspend fun lookBehind(visit: (route: List<Door>, seen: Set<String>, screen: Screen) -> Unit) {
        var opened = 0
        suspend fun walk(route: List<Door>, doors: List<Door>) {
            val queue = ArrayDeque(doors)
            // A pagination shows more of its links from further on; the page chosen now is not one to look through.
            val queued = (doors + screen().chosenPages()).toMutableSet()
            while (queue.isNotEmpty() && opened < MAX_DOORS) {
                val door = queue.removeFirst()
                val before = screen()
                val back = enter(door) ?: continue
                opened++
                try {
                    val now = screen()
                    val way = route + door
                    visit(way, before.controls().map { it.ref }.toSet(), now)
                    if (door.kind == PAGINATION) now.doors().filter { it.sameGroup(door) && queued.add(it) }.forEach(queue::add)
                    if (way.size < MAX_DOOR_DEPTH) {
                        val old = before.doors().toSet()
                        walk(way, now.doors().filter { new -> new !in old && way.none { it.sameGroup(new) } })
                    }
                } finally {
                    withContext(NonCancellable) { back() }
                }
            }
        }
        walk(emptyList(), screen().doors())
    }

    /** Opens [door] and returns what puts it back, or `null` when it cannot be or may not be opened. */
    private suspend fun enter(door: Door): (suspend () -> Unit)? {
        val screen = screen()
        val entry = screen.find(door) ?: return null
        val item = door.item?.let { wanted -> entry.items.firstOrNull { it.label == wanted && it.element != null } }
        // Only a page is reached without its link on screen: stepping towards it.
        if (door.kind == TABS && item == null) return null
        var target = Target(entry, item)
        try {
            check(target)
            if (door !in permitted) {
                if (approve(target, if (door.item == null) "open" else "click", emptyList())) target = same(target)
                permitted += door
            }
            if (door.item == null) {
                val wereOpen = screen.controls().filter { it.kind == SECTION && it.open == true }.map { it.ref }.toList()
                if (!expand(target.entry)) return null
                return {
                    find(entry.ref)?.let { if (it.open == true) fold(it) }
                    // Opening one section of an accordion may have closed another.
                    wereOpen.forEach { ref -> find(ref)?.takeIf { it.open == false }?.let { val _ = expand(it) } }
                }
            }
            val chosen = entry.items.firstOrNull { it.selected }
            val back: suspend () -> Unit = { if (chosen != null) select(entry.ref, door.kind, chosen.label, chosen.page()) }
            select(entry.ref, door.kind, door.item, door.item.toIntOrNull() ?: item?.page())
            if (find(entry.ref)?.items?.none { it.selected && it.label == door.item } == true) {
                back()
                return null
            }
            return back
        } catch (failure: AgentFailure) {
            // No answer in time ends the search; a refusal or a place that does not open is passed over.
            if (policy().allow != null && callStarted.elapsedNow() >= policy().approvalTimeout) throw failure
            return null
        }
    }

    private suspend fun fold(section: Entry) {
        if (section.parts().any { SemanticsActions.Collapse in it.config }) collapse(section) else click(Target(section))
        settle()
    }

    /** Presses the tab or page called [label], stepping towards a [page] whose link is not shown from here. */
    private suspend fun select(ref: String, kind: String, label: String, page: Int?) {
        repeat(MAX_DOORS) {
            val entry = find(ref) ?: return
            if (entry.items.any { it.selected && it.label == label }) return
            val shown = entry.items.filter { it.element != null }
            val item = shown.firstOrNull { it.label == label }
                ?: page?.takeIf { kind == PAGINATION }?.let { wanted ->
                    shown.filter { it.page() != null }.minByOrNull { abs(it.page()!! - wanted) }
                }
            val element = item?.element?.takeUnless { item.selected } ?: return
            invoke(element, SemanticsActions.OnClick, Target(entry, item))
            settle()
        }
    }

    // expect

    /** Fails unless [target] holds [values] now. Reads only. */
    private fun expect(target: Target, values: List<String>) {
        val entry = target.entry
        val item = target.item
        if (entry.secret || item?.secret == true) throw AgentFailure("${target.describe()} is private and cannot be checked")
        val wanted = values.singleOrNull()
        val switch = wanted?.let(::parseSwitch)
        val chosen = entry.items.filter { it.selected }
        val holds = when {
            item != null -> switch == item.selected
            entry.toggle != null && switch != null -> !entry.mixed && entry.toggle == switch
            else -> {
                val shown = entry.shownValue().orEmpty()
                val asked = values.mapNotNull { value -> match(entry.items, value)?.label ?: value.ifEmpty { null } }
                shown.equals(values.joinToString(", "), ignoreCase = true) ||
                    (wanted != null && wanted.toDoubleOrNull() != null && wanted.toDoubleOrNull() == shown.toDoubleOrNull()) ||
                    (chosen.isNotEmpty() && asked.size == chosen.size && chosen.all { it.label in asked }) ||
                    // What has neither is checked by the text of its row.
                    (shown.isEmpty() && entry.items.isEmpty() && wanted != null && containsWords(entry.rowText(), wanted))
            }
        }
        if (holds) return
        val now = when {
            item != null -> if (item.selected) "selected" else "not selected"
            entry.toggle != null -> entry.state(false).joinToString(" ").quoted()
            else -> (entry.shownValue() ?: entry.rowText()).quoted()
        }
        throw AgentFailure("${target.describe()} is $now, not ${values.joinToString(", ").quoted()}")
    }

    private fun Entry.rowText(): String =
        (listOfNotNull(label) + walk().drop(1).filter { it.isText }.mapNotNull { it.label }).distinct().joinToString(" ")

    /** The element whose `agentConfirm` covers this target, if any. */
    private fun Target.confirmed(): Element? = item?.element?.takeIf { it.confirm != null } ?: entry.parts().firstOrNull { it.confirm != null }

    /** The checkbox of a tree row, which a "toggle" of the row presses. */
    private fun Target.box(): Element? = item?.element?.descendants()?.firstOrNull { it.slot == TREE_CHECKBOX }

    /** Why this target needs approval: its element says so, or the data of an entry that is not composed, or its control. */
    private fun Target.reason(element: Element? = confirmed()): String? =
        element?.takeIf { it.slot == TREE_CHECKBOX }?.confirm ?: item?.element?.confirm ?: item?.confirm ?: element?.confirm

    /** The outermost element that carries the same reason: one approval covers what inherits it. */
    private fun Element.confirmRoot(): Long = generateSequence(this) { it.parent }.takeWhile { it.confirm == confirm }.last().node.id

    /**
     * [target] as it is now. Asking can take long, and an approval is for what was asked about only: the same ref and the same
     * option, still saying what it said. A name is never looked up again, as it may by now be another control's.
     */
    private suspend fun same(target: Target): Target {
        fun gone(): Nothing = throw AgentFailure("${target.describe()} is not on screen any more, so it was not pressed")
        var entry = find(target.entry.ref) ?: gone()
        val old = target.item
        var item: Item? = null
        if (old != null) {
            fun Entry.again(): Item? {
                val alike = items.filter { it.value == old.value && it.label == old.label && it.path == old.path }
                return alike.firstOrNull { it.element != null && it.element.node.id == old.element?.node?.id } ?: alike.singleOrNull()
            }
            item = entry.again()
            // The dialog that asked may have closed the popup the option is in.
            if (old.element != null && item?.element == null && entry.open == false && expand(entry)) {
                entry = find(target.entry.ref) ?: gone()
                item = entry.again()
            }
            if (item == null) gone()
        }
        val now = Target(entry, item)
        if (now.differsFrom(target)) throw changedWhileAsked(target)
        check(now)
        return now
    }

    /** Whether this is no longer what was asked about as [asked]. */
    private fun Target.differsFrom(asked: Target): Boolean = entry.kind != asked.entry.kind ||
        entry.label != asked.entry.label ||
        entry.toggle != asked.entry.toggle ||
        entry.surroundings() != asked.entry.surroundings() ||
        item?.selected != asked.item?.selected ||
        reason() != asked.reason()

    private fun changedWhileAsked(target: Target): AgentFailure =
        AgentFailure("${target.describe()} changed while waiting for approval, so it was not pressed")

    /**
     * Asks before a step presses a confirm-marked control it did not name: an option of a group, a checkbox of a
     * container, a clear button. `true` when it asked, so the control has to be taken again with [same].
     */
    private suspend fun guard(target: Target, element: Element? = target.confirmed()): Boolean {
        val reason = target.reason(element) ?: return false
        if (element?.confirm != null && element.confirmRoot() in approved) return false
        val item = target.item
        if (item != null) {
            // Approved while it was only data: its element, composed now, is what was asked about.
            if (Triple(target.entry.ref, item.value, reason) == approvedEntry) {
                if (element?.confirm != null) approved += element.confirmRoot()
                return false
            }
            // An option of the control, in its popup, that the approved `set` named under the same reason.
            if (setCovers(target.entry, item) == reason) return false
        }
        return approve(target, "click", emptyList(), element)
    }

    /**
     * The reason the step's `set` was approved for, when pressing [item] of [entry] is part of what was asked: a value names
     * it in full, or it is unselected to leave exactly those values. An option a value only hinted at is asked about by name.
     */
    private fun setCovers(entry: Entry, item: Item): String? {
        val (ref, values, reason) = approvedSet ?: return null
        val named = values.any { it == item.value || !item.secret && it.equals(item.label, ignoreCase = true) }
        return reason.takeIf { ref == entry.ref && (named || (item.selected && entry.kind !in MENUS)) }
    }

    /** Asks the policy about one change. `true` when something was asked. */
    private suspend fun approve(
        target: Target,
        verb: String,
        values: List<String>,
        element: Element? = target.confirmed(),
    ): Boolean {
        val confirm = target.reason(element)
        val allow = policy().allow
        if (allow == null) {
            if (confirm != null) throw AgentFailure("needs a person: ${confirm.quoted()}. Ask them to do ${target.describe()} themselves")
            return false
        }
        // Only a `set` that picks options has values that stand for them.
        val entry = target.entry
        val picked = if (verb == "set" && target.item == null && !entry.secret && entry.picks()) {
            values.associateWith { match(entry.items, it) }
        } else {
            emptyMap()
        }
        val told = if (entry.secret) values.map { REDACTED } else values
        val request = AgentStep(
            ref = entry.ref,
            kind = entry.kind,
            label = target.item?.label ?: entry.label,
            action = verb,
            values = told,
            confirm = confirm,
            labels = told.map { value -> picked[value]?.let { if (it.element?.secret == true) REDACTED else it.name } ?: value },
        )
        ask(allow, request, target)
        if (picked.isNotEmpty()) approvedLabels = picked.entries.mapNotNull { (value, item) -> item?.let { value to it.name } }.toMap()
        if (element?.confirm != null) approved += element.confirmRoot()
        val item = target.item
        if (item != null && item.element == null && confirm != null) approvedEntry = Triple(target.entry.ref, item.value, confirm)
        if (item == null && verb == "set" && confirm != null) approvedSet = Triple(target.entry.ref, values, confirm)
        // A policy that asked in the app's own dialog answers while that dialog still covers the screen.
        settle()
        return true
    }

    /** Fails unless [allow] approves [request] in time. */
    private suspend fun ask(allow: suspend (AgentStep) -> Boolean, request: AgentStep, target: Target) {
        val left = policy().approvalTimeout - callStarted.elapsedNow()
        val allowed = withTimeoutOrNull(left) { allow(request) }
            ?: throw AgentFailure("no approval in time for ${target.describe()}; nothing was run. Ask the user, then send it again")
        if (!allowed) {
            val confirm = request.confirm
            throw AgentFailure(if (confirm != null) "not approved: ${confirm.quoted(MAX_REASONS)}" else "the app does not allow this")
        }
    }

    /** Whether [target] can be pressed at all; run on a fresh read before every press, as each one changes the screen. */
    private fun check(target: Target) {
        // An option in its own modal popup is reachable although the control that opened it is covered.
        if (target.item?.element?.covered ?: target.entry.covered) throw AgentFailure("${target.describe()} is behind a modal")
        if (target.item?.disabled == true || (target.entry.disabled)) throw AgentFailure("${target.describe()} is disabled")
    }

    private suspend fun entry(ref: String): Entry = screen().byRef(ref) ?: throw AgentFailure("$ref disappeared")

    private suspend fun find(ref: String): Entry? = screen().byRef(ref)

    private suspend fun click(target: Target) {
        val item = target.item
        val entry = target.entry
        if (item != null) {
            val element = item.element
            if (element != null && SemanticsActions.OnClick in element.config) {
                invoke(element, SemanticsActions.OnClick, target)
            } else if (element == null && item.path.isNotEmpty()) {
                pressBelow(entry, item)
            } else {
                choose(entry.ref, listOf(item.value ?: item.label))
            }
            return
        }
        val clickable = entry.parts().firstOrNull { SemanticsActions.OnClick in it.config }
        val expandable = entry.parts().firstOrNull { SemanticsActions.Expand in it.config }
        when {
            clickable != null -> invoke(clickable, SemanticsActions.OnClick, target)
            expandable != null -> invoke(expandable, SemanticsActions.Expand, target)
            entry.parts().any { SemanticsActions.SetText in it.config } ->
                throw AgentFailure("${target.describe()} is a text field; use \"set\"")
            else -> throw AgentFailure("${target.describe()} cannot be clicked")
        }
    }

    private suspend fun toggle(target: Target) {
        val item = target.item
        if (item != null) {
            val box = target.box()
            if (box != null) invoke(box, SemanticsActions.OnClick, target) else click(target)
            return
        }
        val entry = target.entry
        val before = entry.toggle
        when {
            before != null -> {
                click(target)
                settle()
                val now = find(entry.ref)
                if (now != null && now.toggle == before && !now.mixed) {
                    throw AgentFailure("toggle on ${target.describe()} didn't take: it is still ${now.state(false).joinToString(" ")}")
                }
            }
            entry.open != null -> open(target, entry.open != true)
            else -> click(target)
        }
    }

    private suspend fun open(target: Target, open: Boolean): String? {
        val verb = if (open) "open" else "close"
        val item = target.item
        val state = if (item != null) item.open else target.entry.open
        if (!open && state == null && item == null && target.entry.kind in DISMISSIBLE) return dismiss(target).let { null }
        if (state == null) throw AgentFailure("${target.describe()} does not $verb")
        if (state == open) return "${target.describe()} was already ${if (open) "open" else "closed"}"
        val action = if (open) SemanticsActions.Expand else SemanticsActions.Collapse
        val parts = if (item != null) listOfNotNull(item.element) else target.entry.parts()
        val expandable = parts.firstOrNull { action in it.config }
        if (expandable != null) invoke(expandable, action, target) else click(target)
        settle()
        val now = find(target.entry.ref)
        val after = if (item != null) now?.items?.firstOrNull { it.value == item.value && it.label == item.label }?.open else now?.open
        if (after != null && after != open) throw AgentFailure("${target.describe()} did not $verb")
        return null
    }

    /** Closes the innermost layer around [target] the way Escape does, which the app may refuse. */
    private suspend fun dismiss(target: Target) {
        val layer = generateSequence(target.entry.element) { it.parent }.firstOrNull { SemanticsActions.Dismiss in it.config }
            ?: throw AgentFailure("${target.describe()} does not close")
        source.onUi {
            asAgent {
                val _ = layer.config.getOrNull(SemanticsActions.Dismiss)?.action?.invoke()
            }
        }
        settle()
        if (find(target.entry.ref) != null) throw AgentFailure("${target.describe()} did not close: the app keeps it open")
    }

    // run

    /** A named action, its arguments as the action gets them, and why it needs approval. */
    private class Run(
        val target: Target,
        val declared: Declared,
        val values: List<String>,
        val reasons: List<String>,
        val items: List<Item>,
    ) {
        val what: String = "run ${declared.spec.name} on ${target.describe()}"

        /** [values], with the label of each option an argument names. Nothing secret or hidden is offered an action. */
        fun labels(): List<String> {
            val named = items.iterator()
            return values.mapIndexed { index, value -> if (declared.spec.arg(index).item) named.next().name else value }
        }
    }

    /**
     * Runs the named action [name] of the component [asked] names. All is checked before anyone is asked, and checked again
     * on the screen as it is when it runs.
     */
    private suspend fun run(asked: Target, name: String, values: List<String>) {
        if (asked.item != null) throw AgentFailure("run takes a component, not ${asked.describe()}")
        var target = asked
        check(target)
        var declared = target.entry.action(name)
        val what = "run ${declared.spec.name} on ${target.describe()}"
        declared.spec.checkShape(what, values)
        val ref = target.entry.ref
        var opened = false
        try {
            // An option that is named may be in a closed popup: opening it is a step of its own, asked about first.
            if (target.entry.resolve(declared.spec, what, values) == null) {
                if (approve(target, "open", emptyList())) target = same(target)
                check(target)
                opened = expand(target.entry)
                target = Target(entry(ref))
                declared = target.entry.action(name)
                declared.spec.checkShape(what, values)
            }
            val resolved = target.entry.resolve(declared.spec, what, values)
                ?: throw AgentFailure("$what: an option it names is not shown")
            if (declared.spec.allItems && !target.entry.listsAllItems()) {
                throw AgentFailure("$what acts on every option, and not all of them can be listed to see which need approval")
            }
            val run = Run(target, declared, resolved.values, target.entry.actionReasons(declared, resolved.items), resolved.items)
            if (approveRun(run)) {
                // The app's own dialog that asked may have closed the popup.
                val now = entry(ref)
                // Only a control that is still what was asked about is pressed again; invoke() refuses any other.
                if (now.open == false && !Target(now).differsFrom(target) && now.resolve(declared.spec, what, values) == null) {
                    check(Target(now))
                    val _ = expand(now)
                }
            }
            source.onUi { invoke(run, values) }
        } catch (failure: AgentFailure) {
            if (opened) close(ref)
            throw failure
        }
        if (opened) close(ref)
    }

    private suspend fun close(ref: String) {
        settle()
        val now = find(ref) ?: return
        if (now.open == true) collapse(now)
    }

    /** The offered action [name] of this entry. */
    private fun Entry.action(name: String): Declared = actions.firstOrNull { it.spec.name == name } ?: run {
        val offered = if (actions.isEmpty()) "" else "; it has: " + actions.joinToString { it.spec.signature() }
        throw AgentFailure("${Target(this).describe()} has no action ${name.quoted()}$offered")
    }

    /** As [approve], for a named action. `true` when something was asked. */
    private suspend fun approveRun(run: Run): Boolean {
        val confirm = run.reasons.joinToString("; ").ifEmpty { null }
        val allow = policy().allow
        if (allow == null) {
            if (confirm != null) throw AgentFailure("needs a person: ${confirm.quoted(MAX_REASONS)}. Ask them to do it themselves")
            return false
        }
        val request = AgentStep(
            ref = run.target.entry.ref,
            kind = run.target.entry.kind,
            label = run.target.entry.label,
            action = "run",
            values = run.values.toList(),
            confirm = confirm,
            name = run.declared.spec.name,
            actionLabel = run.declared.action.label,
            component = run.declared.element.component,
            labels = run.labels(),
        )
        ask(allow, request, run.target)
        settle()
        return true
    }

    /**
     * Calls the action, on the UI thread and in the same turn as the last look at the screen: it has to be declared as it
     * was asked about, on a component with the same value and the same reasons, with arguments that still name the same.
     */
    private fun invoke(run: Run, values: List<String>) {
        val entry = read().byRef(run.target.entry.ref) ?: throw AgentFailure("${run.target.describe()} is not on screen any more")
        val now = Target(entry)
        val before = run.target.entry
        val declared = entry.action(run.declared.spec.name)
        // Before the arguments are read by it: another spec may take others.
        if (declared.spec != run.declared.spec) throw changedWhileAsked(run.target)
        // The checks of the action as it is now, which a spec's equality leaves out.
        declared.spec.checkShape(run.what, values)
        val resolved = entry.resolve(declared.spec, run.what, values) ?: throw changedWhileAsked(run.target)
        val same = !now.differsFrom(run.target) &&
            declared.action.label == run.declared.action.label &&
            declared.element.component == run.declared.element.component &&
            entry.value == before.value &&
            entry.chosen() == before.chosen() &&
            resolved.values == run.values &&
            // A value can stay while what it was read as changes: the person approved what they read.
            resolved.items.map { it.name } == run.items.map { it.name } &&
            entry.actionReasons(declared, resolved.items) == run.reasons
        if (!same) throw changedWhileAsked(run.target)
        // The component's own popup may cover it, its trigger included: an option that is reachable shows that.
        val covered = (entry.covered || declared.element.covered) && entry.items.none { it.element?.covered == false }
        if (covered) throw AgentFailure("${now.describe()} is behind a modal")
        if (entry.disabled || declared.element.disabled()) throw AgentFailure("${now.describe()} is disabled")
        val refusal = try {
            // What the agent does not see the action has to leave as it is, which only the component can do.
            withHiddenAgentOptions(entry.reached?.hiddenOptions.orEmpty()) { asAgent { declared.action.run(resolved.values) } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AgentFailure("${run.what} failed: ${e::class.simpleName}: ${e.message.orEmpty().clip(MAX_REASONS)}")
        }
        if (refusal != null) throw AgentFailure("${run.what}: ${refusal.clip(MAX_REASONS)}")
    }

    private fun Entry.chosen(): List<Pair<String?, String>> = items.filter { it.selected }.map { it.value to it.label }

    // set

    private suspend fun set(target: Target, values: List<String>) {
        val item = target.item
        val entry = target.entry
        if (item != null) {
            val want = values.singleOrNull()?.let(::parseSwitch)
            if (want == null || want != item.selected) click(target)
            return
        }
        val setter = entry.setter
        val textPart = entry.field ?: entry.element
        val editable = SemanticsActions.SetText in textPart.config
        val choices = entry.hasChoices()
        val toggles = entry.walk().drop(1).filter { it.toggle != null && it.printed }.toList()
        when {
            setter != null -> {
                // As for a named action: the component leaves what is hidden from the agent as it is.
                val error = source.onUi { withHiddenAgentOptions(entry.reached?.hiddenOptions.orEmpty()) { asAgent { setter(values) } } }
                if (error != null) throw AgentFailure("set on ${target.describe()}: ${error.clip(200)}")
            }
            entry.toggle != null -> {
                val want = values.singleOrNull()?.let(::parseSwitch)
                    ?: throw AgentFailure("set on ${target.describe()} takes true or false")
                if (want != entry.toggle) toggle(target)
            }
            editable && !entry.picks() -> type(target, textPart, values)
            choices -> choose(entry.ref, values)
            entry.thumbs.isNotEmpty() -> progress(target, entry.thumbs, values)
            SemanticsActions.SetProgress in entry.element.config -> progress(target, listOf(entry.element), values)
            toggles.isNotEmpty() -> setAll(target, toggles, values)
            else -> throw AgentFailure("${target.describe()} does not take a value")
        }
    }

    private fun Entry.hasChoices(): Boolean = spec?.role == Role.Group &&
        thumbs.isEmpty() &&
        (items.isNotEmpty() || parts().any { SemanticsActions.Expand in it.config || SemanticsActions.Collapse in it.config })

    /** Whether `set` chooses among the options, as [set] goes about it: not by a setter, a switch or typing. */
    private fun Entry.picks(): Boolean {
        if (setter != null || toggle != null || !hasChoices()) return false
        return SemanticsActions.SetText !in (field ?: element).config || kind !in TYPED
    }

    private suspend fun type(target: Target, element: Element, values: List<String>) {
        val text = values.joinToString(", ")
        val accepted = source.onUi {
            asAgent { element.config.getOrNull(SemanticsActions.SetText)?.action?.invoke(AnnotatedString(text)) == true }
        }
        if (!accepted) throw AgentFailure("${target.describe()} does not accept text")
        settle()
        if (target.entry.secret) return
        val now = find(target.entry.ref) ?: return
        val shown = (now.field ?: now.element).get(SemanticsProperties.EditableText)?.text ?: return
        if (shown == text) return
        val still = if (now.tells(shown)) ": it is ${shown.quoted()}" else ""
        throw AgentFailure("set on ${target.describe()} didn't take$still")
    }

    private suspend fun progress(target: Target, thumbs: List<Element>, values: List<String>) {
        val numbers = values.flatMap { it.split("..") }.map { it.trim().toFloatOrNull() }
        if (numbers.size != thumbs.size || numbers.any { it == null }) {
            throw AgentFailure("set on ${target.describe()} takes ${if (thumbs.size == 1) "a number" else "${thumbs.size} numbers"}")
        }
        // Moving the upper thumb first keeps a range from being clamped by its old upper bound, and the other way round.
        val current = thumbs.map { it.get(SemanticsProperties.ProgressBarRangeInfo)?.current ?: 0f }
        val rising = numbers.first()!! > current.first()
        val order = if (rising) thumbs.indices.reversed() else thumbs.indices
        var asked = false
        for (thumb in thumbs) asked = guard(target, thumb) || asked
        if (asked) {
            val _ = same(target)
        }
        for (i in order) {
            val before = entry(target.entry.ref)
            check(Target(before))
            val thumb = before.thumbs.getOrNull(i) ?: before.element
            if (thumb.disabled()) throw AgentFailure("${target.describe()} is disabled")
            val range = thumb.get(SemanticsProperties.ProgressBarRangeInfo)?.range
            val value = numbers[i]!!
            if (range != null && value !in range) {
                throw AgentFailure("set on ${target.describe()} takes ${formatNumber(range.start)} to ${formatNumber(range.endInclusive)}")
            }
            val accepted = source.onUi {
                asAgent { thumb.config.getOrNull(SemanticsActions.SetProgress)?.action?.invoke(value) == true }
            }
            settle()
            val now = find(target.entry.ref) ?: return
            val element = now.thumbs.getOrNull(i) ?: now.element
            val shown = element.get(SemanticsProperties.ProgressBarRangeInfo)?.current
            // A stepped range snaps; only an unmoved value is a refusal.
            if (!accepted && shown != null && abs(shown - value) > 0.001f) {
                throw AgentFailure("set on ${target.describe()} didn't take: it is ${now.told()}")
            }
            if (shown != null && shown == current[i] && abs(shown - value) > 0.001f && range?.start != range?.endInclusive) {
                throw AgentFailure("set on ${target.describe()} didn't take: it is still ${now.told()}")
            }
        }
    }

    /** Sets every toggle of a container: the named ones on, the rest off. */
    private suspend fun setAll(target: Target, toggles: List<Entry>, values: List<String>) {
        val wanted = values.filter { it.isNotEmpty() }
        val unknown = wanted.filter { v -> toggles.none { it.label.equals(v, ignoreCase = true) } }
        if (unknown.isNotEmpty()) {
            throw AgentFailure(
                "${target.describe()} has no ${unknown.joinToString { it.quoted() }}; it has ${toggles.joinToString { it.label.orEmpty().quoted() }}",
            )
        }
        for (child in toggles) {
            val want = wanted.any { child.label.equals(it, ignoreCase = true) }
            if (want == child.toggle && !child.mixed) continue
            var now = Target(entry(child.ref))
            check(now)
            if (guard(now)) now = same(now)
            click(now)
            settle()
        }
    }

    private fun match(items: List<Item>, value: String): Item? =
        items.firstOrNull { it.value == value }
            ?: items.firstOrNull { !it.secret && it.label.equals(value, ignoreCase = true) }
            ?: items.filter { !it.secret && containsWords(it.label, value) }.singleOrNull()

    private fun missing(entry: Entry, value: String): AgentFailure {
        val labels = entry.items.map { it.label }
        val listed = labels.take(MAX_OPTIONS_LISTED).joinToString { it.quoted(30) }
        val more = if (labels.size > MAX_OPTIONS_LISTED) " and ${labels.size - MAX_OPTIONS_LISTED} more (ui_query)" else ""
        val options = if (labels.isEmpty()) "" else "; options: $listed$more"
        return AgentFailure("${Target(entry).describe()} has no option ${value.quoted()}$options")
    }

    /** Selects exactly [values] in a group, opening it and closing it again as needed. */
    private suspend fun choose(ref: String, values: List<String>) {
        var entry = entry(ref)
        val wanted = values.filter { it.isNotEmpty() }
        val wasOpen = entry.open
        if (wanted.isEmpty()) {
            clear(entry)
            return
        }
        val data = entry.first(com.mikepenz.uisdk.compose.semantics.AgentItemsKey) != null
        if (data) wanted.firstOrNull { match(entry.items, it) == null }?.let { throw missing(entry, it) }

        /** That [value] is no option. One that turns out so once the group is opened for it leaves the group closed. */
        suspend fun none(value: String): AgentFailure {
            val failure = missing(entry, value)
            if (wasOpen == false && entry.open == true) collapse(entry)
            return failure
        }

        /** What a person approved as this value has to be what is pressed for it. */
        fun asRead(value: String, item: Item) {
            if ((approvedLabels[value] ?: return) != item.name) throw changedWhileAsked(Target(entry))
        }

        suspend fun shown(value: String): Item {
            var item = match(entry.items, value)
            if (item?.element == null && entry.open != true && expand(entry)) {
                entry = entry(ref)
                item = match(entry.items, value)
            }
            val field = entry.field
            if (item?.element == null && field != null && SemanticsActions.SetText in field.config) {
                // The words of a secret option are not typed: the field's text is told.
                type(Target(entry), field, listOf(item?.takeUnless { it.secret }?.label ?: value))
                entry = entry(ref)
                item = match(entry.items, value)
            }
            val found = item ?: throw none(value)
            if (found.element == null) throw AgentFailure("option ${found.label.quoted()} of ${Target(entry).describe()} is not shown")
            asRead(value, found)
            return found
        }

        suspend fun press(value: String) {
            var target = Target(entry, shown(value))
            check(target)
            if (guard(target)) {
                target = same(target)
                entry = target.entry
            }
            val element = target.item?.element ?: throw AgentFailure("${target.describe()} is not shown")
            invoke(element, SemanticsActions.OnClick, target)
            settle()
        }

        val menu = entry.kind in MENUS
        for (value in wanted) {
            val known = match(entry.items, value)
            if (known != null) asRead(value, known)
            // A menu's entries are pressed: a checked box unchecks.
            if (known != null && known.selected && !menu) continue
            if (known != null && known.element == null && known.path.isNotEmpty()) {
                pressBelow(entry, known)
                entry = find(ref) ?: return
                continue
            }
            press(value)
            // Choosing can remove the whole group (a menu item that navigates away).
            entry = find(ref) ?: return
        }
        if (menu) {
            // A press that is still running keeps the menu, and its pending entry, open.
            val running = wanted.any { match(entry.items, it)?.run { element != null && disabled } == true }
            if (wasOpen == false && entry.open == true && !running) collapse(entry)
            return
        }
        // A group that keeps the others selected takes several: unselect what was not asked for.
        fun Item.key(): String = value ?: label
        val keep = wanted.mapNotNull { match(entry.items, it)?.key() }.toSet()
        if (entry.items.any { it.selected && it.key() in keep }) {
            // A closed picker's data also tells of chosen options that turn out to be hidden once they are composed.
            val closed = entry.open != true && entry.items.any { it.selected && it.key() !in keep && it.element == null }
            if (closed && expand(entry)) {
                entry = entry(ref)
                // So may one that was asked for, and unselecting the rest for its sake would be naming it.
                if (data) wanted.firstOrNull { match(entry.items, it) == null }?.let { throw none(it) }
            }
            for (extra in entry.items.filter { it.selected && it.key() !in keep }.map { it.key() }) {
                press(extra)
                entry = find(ref) ?: return
            }
        }
        if (wasOpen == false && entry.open == true) {
            collapse(entry)
            entry = find(ref) ?: return
        }
        val failed = wanted.mapNotNull { match(entry.items, it) }.filter { it.selectable && !it.selected }
        if (failed.isNotEmpty()) {
            throw AgentFailure("set on ${Target(entry).describe()} didn't take: it is still ${entry.told().quoted()}")
        }
    }

    /** Opens the menu and the submenus that lead to [item], an entry only its data has told of, and presses it. */
    private suspend fun pressBelow(menu: Entry, item: Item) {
        var entry = menu
        val wasOpen = entry.open
        // Asked about under the menu's ref, before anything below it existed: that covers what carries the same reason.
        val asked = approvedEntry?.takeIf { it.first == menu.ref && it.second == item.value }?.third ?: setCovers(menu, item)
        fun cover(element: Element?) {
            if (asked != null && element?.confirm == asked) approved += element.confirmRoot()
        }
        for (step in item.path) {
            if (entry.open != true && expand(entry)) entry = entry(entry.ref)
            val ref = entry.ref
            entry = screen().controls().firstOrNull { sub ->
                sub.kind == "submenu" && sub.label == step && generateSequence(sub.parent) { it.parent }.any { it.ref == ref }
            } ?: throw AgentFailure("submenu ${step.quoted()} of ${Target(entry).describe()} is not shown")
            check(Target(entry))
            cover(Target(entry).confirmed())
            if (guard(Target(entry))) entry = same(Target(entry)).entry
        }
        if (entry.open != true && expand(entry)) entry = entry(entry.ref)
        var target = Target(entry, entry.items.firstOrNull { it.value == item.value && it.label == item.label && it.element != null })
        val element = target.item?.element ?: throw AgentFailure("option ${item.name.quoted()} of ${Target(menu).describe()} is not shown")
        check(target)
        cover(element)
        if (guard(target)) target = same(target)
        invoke(target.item?.element ?: element, SemanticsActions.OnClick, target)
        settle()
        val now = find(menu.ref) ?: return
        val running = find(target.entry.ref)?.items?.any { it.label == item.label && it.element != null && it.disabled } == true
        if (wasOpen == false && now.open == true && !running) collapse(now)
    }

    private suspend fun clear(entry: Entry) {
        val target = Target(entry)
        val button = entry.children.firstOrNull { !it.printed && it.element.slot?.endsWith("-clear") == true }
        if (button != null) {
            var clear = Target(button)
            check(clear)
            if (guard(clear)) clear = same(clear)
            click(clear)
            return
        }
        val selected = entry.items.filter { it.selected }
        if (selected.isEmpty()) return
        val field = entry.field
        if (field != null && SemanticsActions.SetText in field.config) {
            type(target, field, listOf(""))
            return
        }
        // Without a clear button only a multiple choice can be emptied, one option at a time.
        for (item in selected) {
            var now = entry(entry.ref)
            if (now.items.firstOrNull { it.label == item.label }?.element == null && expand(now)) now = entry(entry.ref)
            // Known to be hidden only now that it is composed: it stays.
            if (now.hiddenItems.any { it.value == item.value && it.label == item.label }) continue
            var option = Target(now, now.items.firstOrNull { it.label == item.label && it.element != null } ?: break)
            check(option)
            if (guard(option)) option = same(option)
            invoke(option.item?.element ?: break, SemanticsActions.OnClick, option)
            settle()
        }
        val left = entry(entry.ref)
        collapse(left)
        if (left.items.any { it.selected }) throw AgentFailure("${target.describe()} cannot be cleared")
    }

    private suspend fun expand(entry: Entry): Boolean {
        val part = entry.parts().firstOrNull { SemanticsActions.Expand in it.config }
        when {
            part != null -> invoke(part, SemanticsActions.Expand, Target(entry))
            entry.open == false -> click(Target(entry))
            else -> return false
        }
        settle()
        return true
    }

    private suspend fun collapse(entry: Entry) {
        val part = entry.parts().firstOrNull { SemanticsActions.Collapse in it.config } ?: return
        invoke(part, SemanticsActions.Collapse, Target(entry))
        settle()
    }

    private suspend fun invoke(element: Element, key: SemanticsPropertyKey<AccessibilityAction<() -> Boolean>>, target: Target) {
        val accepted = source.onUi { asAgent { element.config.getOrNull(key)?.action?.invoke() == true } }
        if (!accepted) throw AgentFailure("${target.describe()} did not respond")
    }

    /**
     * Every change the bridge causes runs through here, on the UI thread, so that callbacks, observers and history see
     * `ChangeSource.Agent` and can refuse it. Only what [block] does synchronously is covered.
     */
    private fun <T> asAgent(block: () -> T): T = withSource(ChangeSource.Agent, block)

    // settling

    /** Waits until the tree stops changing. `false` when the timeout hit or something still reports being busy. */
    private suspend fun settle(): Boolean {
        val started = TimeSource.Monotonic.markNow()
        val timeout = policy().settleTimeout
        val quiet = ((source as? MainThreadSource)?.quietMillis ?: 0).milliseconds
        var last: String? = null
        var changed = started
        var stable = 0
        while (true) {
            source.awaitFrame()
            val (signature, busy) = source.onUi {
                val screen = read()
                val signature = lines(screen.roots, allText = true).joinToString("\n") { it.second.line() }
                signature to screen.controls().any { it.busy }
            }
            val working = Recomposer.runningRecomposers.value.any { it.hasPendingWork }
            if (signature == last) {
                stable++
            } else {
                stable = 0
                changed = TimeSource.Monotonic.markNow()
            }
            last = signature
            val still = changed.elapsedNow()
            val idle = !working || stable >= STABLE_BUSY || still >= BUSY_QUIET
            if (!busy && stable >= STABLE_IDLE && idle && still >= quiet) return true
            if (started.elapsedNow() > timeout) return false
        }
    }

    // ui_query

    /** [received] is when the call reached the app, as for [act]. */
    suspend fun query(arguments: QueryArguments, received: TimeMark): String {
        callStarted = received
        permitted.clear()
        approved.clear()
        catchUp()
        val screen = screen()
        val (text, kind) = arguments.text to arguments.kind
        val scope = arguments.within?.let { resolve(screen, it).entry }
        val entries = scope?.let { listOf(it) + it.panel }?.flatMap { it.walk() } ?: screen.all().toList()
        val rows = rows(entries, scope, text, kind).toMutableList()
        if (arguments.closed) {
            if (scope != null) throw AgentFailure("\"closed\" looks through the whole screen; leave out \"within\"")
            lookBehind { route, seen, now ->
                val place = route.joinToString(" > ") { it.place }.quoted(2 * MAX_LABEL)
                val revealed = now.all().filter { if (it.isText) it.label !in screen.all().map(Entry::label) else it.ref !in seen }
                // Its ref is gone once the place is closed again: the name, or "Place > Name", is what a step takes.
                rows(revealed.toList(), null, text, kind).forEach { row ->
                    rows += (if (row.startsWith("text ")) row else row.substringAfter(' ')) + " behind " + place
                }
            }
        }
        val max = (arguments.limit ?: QUERY_LIMIT).coerceIn(1, QUERY_MAX)
        val from = (arguments.from ?: 0).coerceAtLeast(0)
        if (rows.isEmpty()) return "no match"
        if (from >= rows.size) return "no more: ${rows.size} in all"
        val left = rows.size - from - max
        val more = if (left > 0) "\n+$left more: \"from\":${from + max}, or narrow with text, kind or within" else ""
        return tell(rows.drop(from).take(max).joinToString("\n") + more)
    }

    private fun rows(entries: List<Entry>, scope: Entry?, text: String?, kind: String?): List<String> {
        val listAll = scope != null && text == null && kind == null
        fun matches(value: String?) = text == null || value?.contains(text, ignoreCase = true) == true

        val rows = mutableListOf<String>()
        for (entry in entries) {
            if (entry.covered) continue
            val place = entry.parent?.takeIf { it.label != null }?.let { " in ${it.kind} ${it.label.orEmpty().quoted(30)}" }.orEmpty()
            if (entry.isText) {
                if ((text != null || kind == Entry.TEXT) && (kind == null || kind == Entry.TEXT) && matches(entry.label)) {
                    rows += entry.line() + place
                }
                continue
            }
            val value = entry.value.takeUnless { entry.secret }
            val wanted = kind == null || entry.kind.equals(kind, ignoreCase = true)
            val self = wanted && (matches(entry.label) || (text != null && matches(value))) && !(listAll && entry === scope)
            // Asked for by kind, a group says what it offers.
            if (self) rows += entry.line(listItems = kind != null && text == null) + place
            val options = entry.items.filter { item ->
                when {
                    listAll -> entry === scope
                    text != null -> (wanted || kind.equals("option", ignoreCase = true)) && item.name.contains(text, ignoreCase = true)
                    else -> kind.equals("option", ignoreCase = true)
                }
            }
            for (item in options) {
                rows += buildString {
                    append(entry.ref).append(' ').append(entry.kind)
                    val name = entry.label
                    // A menu item is written as the path `on` takes: it is pressed, not chosen.
                    if (entry.kind in MENUS && name != null) {
                        append(' ').append("$name > ${item.name}".quoted(2 * MAX_LABEL))
                    } else {
                        name?.let { append(' ').append(it.quoted()) }
                        append(" option ").append(item.label.quoted())
                    }
                    if (item.selected && !entry.secret) append(" selected")
                    item.open?.let { append(if (it) " open" else " closed") }
                    if (item.disabled) append(" disabled")
                    if (item.confirm != null) append(" confirm")
                }
            }
        }
        return rows
    }
}

private fun parseSwitch(value: String): Boolean? = when (value.lowercase()) {
    "true", "on", "checked", "yes", "1" -> true
    "false", "off", "unchecked", "no", "0" -> false
    else -> null
}

private const val TREE_CHECKBOX = "tree-item-checkbox"
