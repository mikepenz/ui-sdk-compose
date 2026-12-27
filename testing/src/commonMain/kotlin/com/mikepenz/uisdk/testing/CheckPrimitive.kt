package com.mikepenz.uisdk.testing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import com.mikepenz.uisdk.components.primitive.PartFocus
import com.mikepenz.uisdk.components.primitive.PartKeys
import com.mikepenz.uisdk.components.primitive.PartPress
import com.mikepenz.uisdk.components.primitive.PartReading
import com.mikepenz.uisdk.components.primitive.PrimitiveDefinition
import com.mikepenz.uisdk.components.primitive.UiPart
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.focus.NavKey

/**
 * Checks every instance of the custom component [definition] under [root] against what its parts declare, with the same
 * real keys and clicks as [checkPattern] with a [UiPattern]. It throws one [AssertionError] that lists every problem,
 * each naming its part (`primitive/part[key]: ...`), or returns when there are none.
 *
 * The parts are those of the instance wherever they are, popups included. A part that says whether it is expanded
 * (`popupTrigger`, or `uiPart` with `expanded`) and can be pressed is used to open and close what it shows, and every part
 * is checked in the first state that shows it: so a dialog of your own, whose parts are only there while it is open and
 * whose modal popup hides the page from screen readers, passes whether it is open or closed when the check starts.
 * Anything else that only shows parts is for the test to open first. Start with a popup that is not modal closed, or open
 * from a press on its trigger: one that code opened leaves the trigger saying it is collapsed. A part applied with `uiPartDeclared` is held to its
 * declaration exactly like one applied with `uiPart`. It checks:
 *
 * - every interactive part is composed in one of the states, repeated parts have distinct keys, `labelRequired` parts have
 *   a name;
 * - the declared role and reading are there, a secret component's parts are marked, declared actions are published
 *   (they are never run);
 * - a `TabStop` takes focus and is the only one of its instance, Tab reaches every `TabStopEach`, one of a `Roving` part's
 *   uses is a Tab stop, and `Owner` and `None` parts take no focus;
 * - both keys of each declared pair (arrows, Page keys, Home and End) change a value, selection, checked or expanded
 *   state, highlight or focus; Home and End of a value land on the last value it can reach. Enter, Space, Escape,
 *   editing keys and typeahead are not pressed as keys of a part, since the check cannot tell what they should do;
 * - each press kind, by the count of the part or its `pressCount`; a declared part without one is reported
 *   `press NOT VERIFIED`, whatever else it does;
 * - a disabled part does not fire. A button disabled at a limit is accepted: the check moves off the limit with the
 *   instance's own keys first.
 *
 * **It really presses things**, many of them: use callbacks that are harmless to run. It puts focus, values, selection
 * and expanded states back with the component's own parts and Escape; what its presses changed otherwise (a turned page)
 * may stay changed. A part that left the tree before its turn is reported `NOT VERIFIED`.
 */
@OptIn(ExperimentalTestApi::class)
public fun ComposeUiTest.checkPattern(root: SemanticsNodeInteraction, definition: PrimitiveDefinition) {
    PatternCheck(this, root, "checkPattern(${definition.name})").run(hidden = true) {
        val under = root(everything()).subtree()
        val instances = under.mapNotNull { node -> node.part?.takeIf { it.part in definition.parts }?.instance }.distinct()
        if (instances.isEmpty()) {
            stop(
                null,
                "${definition.name}/root: the root has no part of it. Parts are found by what Modifier.uiPart and " +
                    "Modifier.uiPartDeclared write inside UiPrimitive(definition)",
            )
        }
        for (instance in instances) Component(this, definition, instance).check()
    }
}

/** One use of a part, found again by part and key: node ids change when content does. */
private data class Use(val part: UiPart, val key: Any?) {
    val name: String = "${part.primitive}/${part.name ?: "root"}" + (key?.let { "[$it]" } ?: "")
}

private val UiNode.use: Use get() = part!!.let { Use(it.part, it.key) }

/**
 * One instance and its states. A part that says whether it is expanded and can be pressed opens and closes something;
 * the parts each state shows are checked in the first one that shows them, and the state the check found is put back.
 */
private class Component(
    val check: PatternCheck,
    val definition: PrimitiveDefinition,
    private val instance: Any,
) {
    /** The openers found so far, the outer ones first, and whether each is wanted open now. */
    private val wanted = linkedMapOf<Use, Boolean>()
    private val explored = mutableSetOf<Use>()
    private val seen = mutableSetOf<Use>()

    /** The parts a screen reader gets now. */
    fun nodes(tree: UiTree = check.tree()): List<UiNode> = tree.all.filter { belongs(it) }

    fun node(use: Use): UiNode? = nodes().firstOrNull { it.use == use }

    fun belongs(node: UiNode): Boolean = node.part?.instance === instance && node.part.part in definition.parts

    /** The nearest part of this instance at or around [node]. */
    fun partAround(node: UiNode): UiNode? = node.selfAndAncestors().firstOrNull { it.part?.instance === instance }

    /** A trigger says so; one behind a modal layer is taken to be open too, as a popup opened by code says nothing. */
    private val UiNode.opened: Boolean get() = popupExpanded == true || inert

    private fun open(opener: Use): Boolean = nodes(check.everything()).any { it.use == opener && it.opened }

    fun check() {
        discover(nodes(check.everything()))
        visit()
        explore()
        for (part in definition.parts) {
            if (seen.any { it.part === part }) continue
            val name = Use(part, null).name
            if (part.name == null) {
                check.problem(name, "is missing; the root part has to be on an element of every instance")
            } else if (part.interactive) {
                check.problem(
                    name,
                    "is never composed; show it before the check, or open it from a part that says whether it is expanded " +
                        "(popupTrigger, or uiPart with expanded)",
                )
            }
        }
    }

    private fun discover(nodes: List<UiNode>) {
        for (node in nodes) {
            if (node.popupExpanded != null && node.part!!.part.pressing != null) {
                val _ = wanted.getOrPut(node.use) { node.opened }
            }
        }
    }

    /** Checks what this state shows for the first time. */
    private fun visit() {
        val nodes = nodes()
        discover(nodes)
        val fresh = linkedMapOf<Use, UiNode>()
        for (node in nodes) {
            if (node.use !in seen) {
                val _ = fresh.getOrPut(node.use) { node }
            }
        }
        if (fresh.isEmpty()) return
        seen += fresh.keys
        PrimitiveCheck(this, fresh).check()
        settle()
    }

    /** Turns each opener the other way, looks at what that shows, and turns it back. */
    private fun explore() {
        while (true) {
            val opener = wanted.keys.firstOrNull { it !in explored && (node(it)?.disabled == false || open(it)) } ?: return
            explored += opener
            val was = wanted.getValue(opener)
            wanted[opener] = !was
            settle()
            if (open(opener) != was) {
                visit()
                explore()
            } else if (was) {
                check.notVerified(
                    opener.name,
                    "what it hides",
                    "neither a press on it, Escape nor a press inside closes what it opened",
                )
            }
            wanted[opener] = was
            settle()
        }
    }

    /**
     * Brings every opener to how it is wanted: by a press on it, else (behind a modal popup it cannot be pressed) by
     * Escape, else by a press inside what it opened. Focusing or pressing outside a popup closes it, so checks call this.
     */
    fun settle() {
        for ((opener, wantOpen) in wanted.toList()) {
            if (open(opener) == wantOpen) continue
            node(opener)?.takeUnless { it.disabled }?.let { activate(it) }
            if (wantOpen) continue
            if (open(opener)) check.press(Key.Escape)
            if (!open(opener)) continue
            for (use in nodes().filter { it.use != opener && !it.disabled && it.part!!.part.pressing != null }.map { it.use }) {
                node(use)?.let { activate(it) }
                if (!open(opener)) break
            }
        }
    }

    /** One press of the kind the part declares. */
    private fun activate(node: UiNode) {
        val press = node.part!!.part.pressing
        if (press is PartPress.Hold) {
            check.timed {
                check.mouseDown(node.id)
                check.advance(press.delay.inWholeMilliseconds + HOLD_MARGIN)
                check.mouseUp()
                check.advance()
            }
        } else {
            val _ = check.click(node.id)
        }
    }
}

/** The checks of the uses one state shows. */
private class PrimitiveCheck(
    private val component: Component,
    /** The uses to check, as they were when their turn came. Each gets it, or is said not to have had one. */
    private val start: Map<Use, UiNode>,
) {
    private val check = component.check
    private val definition = component.definition

    private fun nodes(tree: UiTree = check.tree()): List<UiNode> = component.nodes(tree)

    private fun node(use: Use): UiNode? = component.node(use)

    private fun partAround(node: UiNode): UiNode? = component.partAround(node)

    private fun uses(filter: (UiNode) -> Boolean): List<Use> = start.filterValues(filter).keys.toList()

    /** [use] as it is now, its popup opened again where the check closed it; null, and said, where it stays gone. */
    private fun present(use: Use, what: String): UiNode? {
        node(use)?.let { return it }
        component.settle()
        return node(use).also {
            if (it == null) check.notVerified(use.name, what, "it left the tree before its turn; check it in a state of its own")
        }
    }

    /** Whether the instance as a whole is disabled, which its root says. */
    private fun off(): Boolean = nodes().any { it.part!!.part.name == null && it.disabled }

    /** What takes focus of [node] itself, not of a part inside it. */
    private fun focusTarget(node: UiNode): UiNode? =
        node.subtree().firstOrNull { it.focusable && partAround(it)?.id == node.id }

    /** Focuses [use] itself; a roving item that is not the Tab stop says it could take focus, and does not. */
    private fun focusOn(use: Use): Boolean {
        val target = node(use)?.let(::focusTarget) ?: return false
        return check.requestFocus(target.id)
    }

    fun check() {
        declarations()
        val values = values()
        val selected = selection()
        focus()
        keys()
        presses()
        component.settle()
        restore(values)
        restoreSelection(selected)
    }

    // --- what the parts say ---

    private fun declarations() {
        val nodes = nodes()
        for ((use, same) in nodes.groupBy { it.use }) {
            if (same.size < 2) continue
            val what = if (use.part.repeated) "give each use of a repeated part its own key" else "the part is not repeated"
            check.problem(use.name, "is on ${same.size} elements; $what")
        }
        for (node in start.values) declarationsOf(node)
    }

    private fun declarationsOf(node: UiNode) {
        val use = node.use
        val part = use.part
        val name = use.name
        if (part.labelRequired && !node.named()) {
            check.problem(name, "has no name, and the part is labelRequired; pass label (or give it a contentDescription)")
        }
        val role = part.role
        if (role != null && node.uiRole != role && (node.uiRole != null || !node.hasPlatformRole(role))) {
            val says = node.uiRole?.let { "says it is a UiRole.$it" } ?: "has no role"
            check.problem(name, "declares UiRole.$role, but its element $says; add Modifier.uiRole(UiRole.$role) to it")
        }
        when (part.reads) {
            PartReading.Range -> if (node.range == null || node.range == ProgressBarRangeInfo.Indeterminate) {
                check.problem(name, "declares that a range is read from it, but has no ProgressBarRangeInfo")
            }
            PartReading.Text -> if (node.stateText.isNullOrBlank()) {
                check.problem(name, "declares that a text is read from it, but has no state description")
            }
            null -> Unit
        }
        if (definition.secret && !node.secret) {
            check.problem(name, "is part of a secret component, but is not marked secret")
        }
        for (spec in part.actions) {
            if (node.actions.none { it.spec == spec }) {
                check.problem(name, "declares the action \"${spec.name}\", but does not publish it")
            }
        }
    }

    /** A screen reader reads the text inside an element only when the element merges it. */
    private fun UiNode.named(): Boolean =
        contentDescription != null || paneTitle != null || text != null || (merging && innerText().isNotBlank())

    // --- focus ---

    private fun focus() {
        for (node in start.values) {
            val name = node.use.name
            when (node.part!!.part.focus) {
                is PartFocus.Owner, is PartFocus.None, PartFocus.ActiveDescendant ->
                    if (node.focusable) check.problem(name, "takes focus, but is declared to take none")
                PartFocus.Native ->
                    if (!node.disabled && focusTarget(node) == null) check.problem(name, "cannot take focus")
                PartFocus.TabStop, PartFocus.TabStopEach, PartFocus.Roving, null -> Unit
            }
        }
        // A disabled component may leave the Tab order.
        if (off()) return
        // One use is the stop; Tab reaching a second one of a repeated part is reported from it.
        uses { it.part!!.part.focus == PartFocus.TabStop && !it.disabled }.firstOrNull()?.let(::tabStop)
        tabStopEach()
        for ((part, uses) in uses { it.part!!.part.focus == PartFocus.Roving }.groupBy { it.part }) roving(part, uses)
    }

    /** Focuses [use] and tabs around; the ids visited, or null when it cannot be focused. */
    private fun tabFrom(use: Use): List<Int>? {
        val node = present(use, "focus") ?: return null
        val target = focusTarget(node)
        if (target == null || !check.requestFocus(target.id)) {
            check.problem(use.name, "cannot take focus, so a keyboard cannot reach it")
            return null
        }
        // With the clock standing still, so that a popup Tab passes out of is still there when it comes back in.
        val visited = check.timed { check.tabCycle() }
        if (target.id !in visited) check.problem(use.name, "takes focus, but Tab never reaches it")
        val _ = check.requestFocus(target.id)
        return visited
    }

    private fun tabStop(use: Use) {
        val visited = tabFrom(use) ?: return
        val tree = check.tree()
        for (id in visited) {
            val at = tree.node(id) ?: continue
            val part = partAround(at) ?: continue
            val declared = part.part!!.part.focus
            if (part.use == use) continue
            if (declared == PartFocus.TabStopEach || declared == PartFocus.Native) continue
            // Focusable content inside a part that only holds it is the app's.
            if (at.id != part.id && (declared == null || declared is PartFocus.None)) continue
            check.problem(part.use.name, "is a second Tab stop next to ${use.name}; the component has one")
        }
    }

    private fun tabStopEach() {
        val each = uses { it.part!!.part.focus == PartFocus.TabStopEach && !it.disabled }
        if (each.isEmpty()) return
        // Read before tabbing, which may leave a popup and close it.
        val others = each.drop(1).mapNotNull { use ->
            present(use, "focus")?.let { node -> use to focusTarget(node)?.id }
        }
        val visited = tabFrom(each.first()) ?: return
        for ((use, target) in others) {
            if (target == null) {
                check.problem(use.name, "cannot take focus, so a keyboard cannot reach it")
            } else if (target !in visited) {
                check.problem(use.name, "is declared a Tab stop of its own, but Tab never reaches it")
            }
        }
    }

    private fun roving(part: UiPart, uses: List<Use>) {
        val enabled = uses.filter { present(it, "focus")?.disabled == false }
        if (enabled.isEmpty()) return
        val entry = enabled.firstOrNull(::focusOn)
        if (entry == null) {
            check.problem(enabled.first().name, "no use of the part takes focus, so a keyboard cannot reach the group")
            return
        }
        val visited = tabFrom(entry) ?: return
        val tree = check.tree()
        val stops = visited.mapNotNull { id -> tree.node(id)?.let(::partAround) }.filter { it.part!!.part === part }
        val second = stops.map { it.use }.distinct().firstOrNull { it != entry }
        if (second != null) {
            check.problem(second.name, "is a second Tab stop next to ${entry.name}; a roving group has one")
        }
    }

    // --- keys ---

    /** The keys of the use: what it handles now, or what it declares where a behavior handles them. */
    private fun keysOf(node: UiNode): Set<NavKey> = node.part!!.keys

    /**
     * The uses among [from] whose keys are pressed: each Tab stop of its own, else the first that keys can be pressed on.
     */
    private fun keyUses(from: Collection<UiNode> = start.values): List<Use> =
        from.filter { keysOf(it).isNotEmpty() }.map { it.use }.distinct().groupBy { it.part }.flatMap { (part, uses) ->
            if (part.focus == PartFocus.TabStopEach) {
                uses
            } else {
                listOf(uses.firstOrNull { node(it)?.disabled == false && focusOn(it) } ?: uses.first())
            }
        }

    /** Focus where the keys of [use] arrive: on it, inside it, else on the instance's Tab stop. */
    private fun focusForKeys(use: Use): Boolean {
        if (focusOn(use)) return true
        val node = node(use) ?: return false
        if (check.hasFocus(node.id)) return true
        if (node.subtree().any { it.focusable && check.requestFocus(it.id) }) return true
        return nodes().filter { it.part!!.part.focus.takesFocus }.map { it.use }.any(::focusOn)
    }

    private fun keys() {
        for (use in keyUses()) {
            val node = present(use, "keys") ?: continue
            if (node.disabled) {
                disabledKeys(use)
                continue
            }
            if (!focusForKeys(use)) {
                check.problem(use.name, "handles keys, but nothing that takes focus reaches it")
                continue
            }
            val keys = keysOf(node)
            val across = horizontalArrows(node)
            val home = NavKey.Home in keys && NavKey.End in keys
            if (home) homeEnd(use, keys, across)
            val pairs = listOf(
                listOfNotNull(Key.DirectionUp.takeIf { NavKey.ArrowUp in keys }, Key.DirectionDown.takeIf { NavKey.ArrowDown in keys }),
                listOfNotNull(
                    across.next.takeIf { across.next.nav() in keys },
                    across.previous.takeIf { across.previous.nav() in keys },
                ),
                listOfNotNull(Key.PageUp.takeIf { NavKey.PageUp in keys }, Key.PageDown.takeIf { NavKey.PageDown in keys }),
                listOfNotNull(
                    Key.MoveHome.takeIf { !home && NavKey.Home in keys },
                    Key.MoveEnd.takeIf { !home && NavKey.End in keys },
                ),
            )
            for (pair in pairs) {
                if (!focusForKeys(use)) break
                when (pair.size) {
                    2 -> pair(use, pair[0], pair[1])
                    1 -> single(use, pair[0], keys)
                }
            }
        }
    }

    private fun Key.nav(): NavKey = if (this == Key.DirectionLeft) NavKey.ArrowLeft else NavKey.ArrowRight

    /** What keys and presses can change in the instance, focus included. */
    private fun state(): String {
        val tree = check.tree()
        val all = nodes(tree).flatMap { it.subtree() }.distinctBy { it.id }
        return all.joinToString("|") { "${it.id} ${it.stateLine()}" } + " focus=${tree.focused?.id}"
    }

    private fun stateAfter(key: Key): String {
        check.pressKeepingFocus(key)
        return state()
    }

    private fun pair(use: Use, first: Key, second: Key) {
        val start = state()
        val there = stateAfter(first)
        if (there != start) {
            if (stateAfter(second) == there) {
                check.problem(use.name, "${keyName(second)} does nothing after ${keyName(first)} moved it")
            }
            return
        }
        // At the end of the first key's way.
        val back = stateAfter(second)
        if (back == there) {
            check.problem(use.name, "${keyName(first)} and ${keyName(second)} are declared, but do nothing")
        } else if (stateAfter(first) == back) {
            check.problem(use.name, "${keyName(first)} is declared, but does nothing")
        }
    }

    /** A key without its opposite: it may be at its end, so it is tried again from elsewhere. */
    private fun single(use: Use, key: Key, keys: Set<NavKey>) {
        val start = state()
        if (stateAfter(key) != start) return
        for (other in keys.mapNotNull { it.toKey() }.filter { it != key }) {
            val moved = stateAfter(other)
            if (moved != start) {
                if (stateAfter(key) == moved) check.problem(use.name, "${keyName(key)} is declared, but does nothing")
                return
            }
        }
        check.problem(use.name, "${keyName(key)} is declared, but does nothing")
    }

    private fun value(use: Use): String? {
        val node = node(use) ?: return null
        return node.range?.current?.toString() ?: node.stateText
    }

    /**
     * Home and End go to two different places and keys still work there. For a value they are the last ones it can
     * reach: the step further changes nothing or wraps to the other one.
     */
    private fun homeEnd(use: Use, keys: Set<NavKey>, across: Arrows) {
        val reads = use.part.reads != null
        fun now(): String? = if (reads) value(use) else state()
        fun after(key: Key): String? {
            check.pressKeepingFocus(key)
            return now()
        }

        val end = after(Key.MoveEnd)
        val home = after(Key.MoveHome)
        if (end == home) {
            check.problem(use.name, "Home and End are declared, but both leave it where it is")
            return
        }
        val forward = listOfNotNull(
            Key.DirectionUp.takeIf { reads && NavKey.ArrowUp in keys },
            across.next.takeIf { across.next.nav() in keys },
            Key.DirectionDown.takeIf { !reads && NavKey.ArrowDown in keys },
        )
        val back = listOfNotNull(
            Key.DirectionDown.takeIf { reads && NavKey.ArrowDown in keys },
            across.previous.takeIf { across.previous.nav() in keys },
            Key.DirectionUp.takeIf { !reads && NavKey.ArrowUp in keys },
        )
        if (reads) {
            for (key in forward) {
                after(Key.MoveEnd)
                val past = after(key)
                if (past != end && past != home) {
                    check.problem(use.name, "End should reach the last value, but ${keyName(key)} still moved it from $end to $past")
                }
            }
            for (key in back) {
                after(Key.MoveHome)
                val past = after(key)
                if (past != home && past != end) {
                    check.problem(use.name, "Home should reach the first value, but ${keyName(key)} still moved it from $home to $past")
                }
            }
        }
        stillAnswers(use, Key.MoveEnd, back)
        stillAnswers(use, Key.MoveHome, forward)
    }

    /** After [jump], focus is still on the component and one of [keys] still moves it. */
    private fun stillAnswers(use: Use, jump: Key, keys: List<Key>) {
        if (keys.isEmpty()) return
        check.pressKeepingFocus(jump)
        val node = node(use)
        if (node == null || nodes().none { check.hasFocus(it.id) }) {
            check.problem(use.name, "loses focus on ${keyName(jump)}")
            return
        }
        val there = state()
        if (keys.none { stateAfter(it) != there }) {
            check.problem(use.name, "stops answering keys after ${keyName(jump)}: ${keys.joinToString { keyName(it) }} changes nothing")
        }
    }

    private fun disabledKeys(use: Use) {
        if (!focusForKeys(use)) return
        val keys = node(use)?.let(::keysOf).orEmpty()
        fun now(): String = nodes().joinToString("|") { it.stateLine() }
        val before = now()
        for (key in keys.mapNotNull { it.toKey() }) {
            check.press(key)
            if (now() != before) {
                check.problem(use.name, "is disabled but ${keyName(key)} still changed the component")
                return
            }
        }
    }

    // --- presses ---

    private fun presses() {
        // The parts there are most of are the content; the few others are controls, which may replace it when pressed.
        val pressable = uses { it.part!!.part.pressing != null }
        val amounts = pressable.groupingBy { it.part }.eachCount()
        for (use in pressable.sortedByDescending { amounts.getValue(it.part) }) {
            var node = present(use, "press") ?: continue
            if (node.part!!.pressCount == null) {
                check.notVerified(use.name, "press", "nothing counts how often it fired; pass pressCount to uiPartDeclared")
                continue
            }
            // Disabled at a limit of the component: go elsewhere first.
            if (node.disabled && !off()) node = moveOffLimit(use) ?: continue
            if (node.disabled) {
                disabledPress(use)
                continue
            }
            when (val press = use.part.pressing) {
                PartPress.Press, PartPress.Toggle -> press(use, toggle = press == PartPress.Toggle)
                is PartPress.Repeat -> repeat(use, press)
                is PartPress.Hold -> hold(use, press)
                is PartPress.None, null -> Unit
            }
            // What it opened or closed, at once: the parts in there have their turn.
            component.settle()
        }
    }

    /** Presses the instance's own keys until [use] is enabled; returns it as it is then. */
    private fun moveOffLimit(use: Use): UiNode? {
        for (other in keyUses(nodes())) {
            if (node(other)?.disabled != false || !focusForKeys(other)) continue
            val keys = node(other)?.let(::keysOf).orEmpty().filter { it in LIMIT_KEYS }.sortedBy { LIMIT_KEYS.indexOf(it) }
            for (key in keys.flatMap { key -> List(LIMIT_PRESSES) { key } }) {
                check.press(key.toKey()!!)
                val node = node(use) ?: return null
                if (!node.disabled) return node
            }
        }
        return node(use)
    }

    /**
     * Puts focus on [use] for its keyboard press [what], enabling it again where an earlier press took it to a limit.
     * Null where it takes no focus, or the press could not be tried, which is said.
     */
    private fun focusForPress(use: Use, what: String): Int? {
        if (!use.part.focus.takesFocus || use.part.focus == PartFocus.Native) return null
        component.settle()
        var node = present(use, what) ?: return null
        if (node.disabled) node = moveOffLimit(use) ?: return null
        if (node.disabled) {
            check.notVerified(
                use.name,
                what,
                "an earlier press disabled it and no key of the component enables it again; check it further from its limit",
            )
            return null
        }
        val target = focusTarget(node)
        if (target == null || !check.requestFocus(target.id)) {
            check.problem(use.name, "cannot take focus, so $what cannot press it")
            return null
        }
        return target.id
    }

    /**
     * How often [use]'s press fired during [action]. The counter is the one of the element there now: inside a popup, each
     * opening composes a new one.
     */
    private fun fired(use: Use, action: () -> Unit): Int = check.countPresses(use.name, node(use)?.part?.pressCount, action) ?: 0

    private fun times(n: Int): String = when (n) {
        0 -> "did not fire"
        1 -> "fired once"
        else -> "fired $n times"
    }

    private fun press(use: Use, toggle: Boolean) {
        val spaceOnly = use.part.role == UiRole.Checkbox || use.part.role == UiRole.Switch

        /** One press by [input]: it fires [expected] times and, for a toggle, flips the checked state. */
        fun once(name: String, expected: Int, input: () -> Unit) {
            val before = node(use)?.toggle
            val fired = fired(use, input)
            if (fired != expected) {
                val should = if (expected == 0) "should not press it" else "should press it once"
                check.problem(use.name, "$name $should, but it ${times(fired)}")
                return
            }
            val node = node(use) ?: return
            if (toggle && expected == 1) {
                if (node.toggle == null) {
                    check.problem(use.name, "is declared to toggle, but says no checked state")
                } else if (node.toggle == before) {
                    check.problem(use.name, "$name should flip its checked state, but it stayed $before")
                }
            }
        }

        val start = node(use)?.toggle
        val id = node(use)?.id ?: return
        once("a click", 1) { check.click(id) }
        component.settle()
        for (key in listOf(Key.Enter, Key.Spacebar)) {
            if (focusForPress(use, keyName(key)) == null) break
            once(keyName(key), if (spaceOnly && key == Key.Enter) 0 else 1) { check.press(key) }
        }
        // Back to the checked state it had.
        component.settle()
        val now = node(use)
        if (toggle && now != null && !now.disabled && now.toggle != start) check.click(now.id)
    }

    /** The value a button moves: the first range of the instance. */
    private fun ranged(): UiNode? = nodes().firstOrNull { it.range != null && it.range != ProgressBarRangeInfo.Indeterminate }

    /** Home and End on the part that handles them, when a part does. */
    private fun jump(key: NavKey): Boolean {
        val use = keyUses(nodes()).firstOrNull { node(it)?.let(::keysOf)?.contains(key) == true } ?: return false
        if (node(use)?.disabled != false || !focusForKeys(use)) return false
        check.press(key.toKey()!!)
        return true
    }

    private fun repeat(use: Use, press: PartPress.Repeat) {
        val subject = use.name
        val before = ranged()?.range?.current
        val id = node(use)?.id ?: return
        val clicked = fired(use) { check.click(id) }
        if (clicked != 1) check.problem(subject, "a click should step it once, but it ${times(clicked)}")
        component.settle()
        // Room to repeat: to the far end from where the button goes.
        val after = ranged()?.range?.current
        if (before != null && after != null && after != before) {
            val _ = jump(if (after > before) NavKey.Home else NavKey.End)
        } else if (before != null) {
            val _ = jump(NavKey.Home)
        }
        var node = node(use) ?: return
        if (node.disabled) node = moveOffLimit(use)?.takeUnless { it.disabled } ?: return

        val count = node.part!!.pressCount ?: return
        check.timed {
            val start = check.test.runOnIdle { count() }
            fun steps(): Int = check.test.runOnIdle { count() } - start
            val applied = !node.part.declaredOnly
            check.mouseDown(node.id)
            check.advance()
            if (steps() != 1) check.problem(subject, "should step once as the press starts, but it ${times(steps())}")
            fun pressed(): Boolean = node(use)?.part?.let { info -> check.test.runOnIdle { info.pressed() } } == true
            if (applied && !pressed() && node(use)?.disabled == false) check.problem(subject, "is held, but does not say it is pressed")
            val wait = press.delay.inWholeMilliseconds + HELD_STEPS * press.interval.inWholeMilliseconds
            check.advance(wait)
            val held = steps()
            val disabled = node(use)?.disabled != false
            if (held < SEVERAL && !disabled) {
                check.problem(
                    subject,
                    "should repeat while it is held, but it ${times(held)} in $wait ms; disable it at a limit, and return true " +
                        "from onStep while there is more to do",
                )
            }
            // Ended by itself: it stays ended.
            if (disabled || (applied && !pressed())) {
                val stopped = steps()
                check.advance(wait)
                if (steps() != stopped) check.problem(subject, "kept firing after it was disabled or stopped")
            }
            check.mouseUp()
            check.advance()
            val released = steps()
            check.advance(wait)
            if (steps() != released) check.problem(subject, "kept firing after the press was released")
        }

        for (key in listOf(Key.Enter, Key.Spacebar)) {
            if (focusForPress(use, keyName(key)) == null) return
            val fired = fired(use) { check.press(key) }
            if (fired != 1) check.problem(subject, "${keyName(key)} should step it once, but it ${times(fired)}")
        }
    }

    private fun hold(use: Use, press: PartPress.Hold) {
        val subject = use.name
        val id = node(use)?.id ?: return
        val clicked = fired(use) { check.click(id) }
        if (clicked != 0) check.problem(subject, "a click should do nothing, only a hold fires it, but it ${times(clicked)}")
        component.settle()

        /** [down] held past the delay fires once, and nothing more after [up]. */
        fun held(name: String, down: (Int) -> Unit, up: () -> Unit) {
            component.settle()
            val node = node(use)?.takeUnless { it.disabled } ?: return
            val count = node.part!!.pressCount ?: return
            check.timed {
                val start = check.test.runOnIdle { count() }
                fun fired(): Int = check.test.runOnIdle { count() } - start
                down(node.id)
                check.advance(press.delay.inWholeMilliseconds + HOLD_MARGIN)
                if (fired() != 1) check.problem(subject, "$name held for ${press.delay} should fire it once, but it ${times(fired())}")
                val once = fired()
                up()
                check.advance(press.delay.inWholeMilliseconds)
                if (fired() != once) check.problem(subject, "$name also fired it when it was let go")
            }
        }

        held("a press", check::mouseDown, check::mouseUp)
        for (key in listOf(Key.Enter, Key.Spacebar)) {
            val focused = focusForPress(use, keyName(key)) ?: return
            held(keyName(key), { check.keyDown(focused, key) }, { check.keyUp(key) })
        }
    }

    private fun disabledPress(use: Use) {
        val node = node(use) ?: return
        val wait = when (val press = use.part.pressing) {
            is PartPress.Repeat -> press.delay.inWholeMilliseconds + HELD_STEPS * press.interval.inWholeMilliseconds
            is PartPress.Hold -> press.delay.inWholeMilliseconds + HOLD_MARGIN
            else -> 0
        }
        val pointer = fired(use) {
            if (wait > 0) {
                check.timed {
                    check.mouseDown(node.id)
                    check.advance(wait)
                    check.mouseUp()
                    check.advance()
                }
            } else {
                check.click(node.id)
            }
        }
        if (pointer != 0) check.problem(use.name, "is disabled but a press ${times(pointer)}")
        val target = node(use)?.let(::focusTarget) ?: return
        if (!check.requestFocus(target.id)) return
        for (key in listOf(Key.Enter, Key.Spacebar)) {
            val fired = fired(use) { check.press(key) }
            if (fired != 0) check.problem(use.name, "is disabled but ${keyName(key)} ${times(fired)}")
        }
    }

    // --- putting it back ---

    private fun values(): Map<Use, Float> =
        nodes().filter { it.part!!.part.reads != null }.mapNotNull { node -> node.range?.let { node.use to it.current } }.toMap()

    /** Which uses say they are selected, of those a press can change. */
    private fun selection(): Map<Use, Boolean> =
        nodes().filter { it.selected != null && it.part!!.part.pressing != null }.associate { it.use to (it.selected == true) }

    /** Presses what was selected, then what still is and was not. */
    private fun restoreSelection(selected: Map<Use, Boolean>) {
        for (wanted in listOf(true, false)) {
            for ((use, was) in selected) {
                val node = node(use) ?: continue
                if (was == wanted && node.selected != was && !node.disabled) {
                    val _ = check.click(node.id)
                }
            }
        }
    }

    /** Twice over, since one value can bound another, as two thumbs do. */
    private fun restore(values: Map<Use, Float>) {
        repeat(2) { restoreOnce(values) }
    }

    private fun restoreOnce(values: Map<Use, Float>) {
        for ((use, start) in values) {
            fun now(): Float? = node(use)?.range?.current
            if (now() == start || node(use)?.disabled != false) continue
            node(use)?.setProgressAction?.let { set ->
                val _ = check.act { set(start) }
            }
            if (now() == start || !focusForKeys(use)) continue
            if (!jump(NavKey.Home)) continue
            for (step in 0 until MAX_RESTORE_STEPS) {
                val before = now() ?: break
                if (before >= start) break
                check.press(Key.DirectionUp)
                if (now() == before) break
            }
        }
    }
}

private val UiPart.pressing: PartPress? get() = press?.takeUnless { it is PartPress.None }

private val PartFocus?.takesFocus: Boolean
    get() = this == PartFocus.TabStop || this == PartFocus.TabStopEach || this == PartFocus.Roving || this == PartFocus.Native

private val UiPart.interactive: Boolean
    get() = (focus != null && focus !is PartFocus.None) || pressing != null || keys is PartKeys.Handled

/** Whether the platform role says what [role] would, for an element without `uiRole`. */
private fun UiNode.hasPlatformRole(role: UiRole): Boolean = when (role) {
    UiRole.Button, UiRole.MenuItem -> this.role == Role.Button
    UiRole.Checkbox -> this.role == Role.Checkbox
    UiRole.Switch -> this.role == Role.Switch
    UiRole.Tab -> this.role == Role.Tab
    UiRole.Radio -> this.role == Role.RadioButton
    UiRole.Spinner -> this.role == Role.ValuePicker
    else -> false
}

private fun NavKey.toKey(): Key? = when (this) {
    NavKey.ArrowUp -> Key.DirectionUp
    NavKey.ArrowDown -> Key.DirectionDown
    NavKey.ArrowLeft -> Key.DirectionLeft
    NavKey.ArrowRight -> Key.DirectionRight
    NavKey.Home -> Key.MoveHome
    NavKey.End -> Key.MoveEnd
    NavKey.PageUp -> Key.PageUp
    NavKey.PageDown -> Key.PageDown
    else -> null
}

/** What can move a component off a limit, the far jumps first. */
private val LIMIT_KEYS = listOf(
    NavKey.Home, NavKey.End, NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowRight, NavKey.ArrowLeft, NavKey.PageUp, NavKey.PageDown,
)

/** How many intervals a repeat is held for past its delay, and how many steps in that time are several. */
private const val HELD_STEPS = 4
private const val SEVERAL = 3

/** How often each key is tried to leave a limit: a page is a few presses away. */
private const val LIMIT_PRESSES = 3

/** How long past its delay a hold is kept, for the frames around it. */
private const val HOLD_MARGIN = 100L

private const val MAX_RESTORE_STEPS = 200
