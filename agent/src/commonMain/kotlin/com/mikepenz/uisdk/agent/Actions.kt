package com.mikepenz.uisdk.agent

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import com.mikepenz.uisdk.components.common.UiGroupKey
import com.mikepenz.uisdk.compose.semantics.AGENT_HIDDEN_REASON
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.AgentConfirmKey
import com.mikepenz.uisdk.compose.semantics.AgentItemsKey
import com.mikepenz.uisdk.compose.semantics.AgentOpensKey
import com.mikepenz.uisdk.compose.semantics.AgentOptionKey
import com.mikepenz.uisdk.compose.semantics.AgentOwnerKey
import com.mikepenz.uisdk.compose.semantics.AgentPopupKey
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import kotlinx.coroutines.CancellationException

// The named actions of a component: which of those it declares an agent is offered, what has to be approved before one
// runs, and which arguments it takes. Every rule here fails closed.

/** A named action as one element declares it. */
internal class Declared(val element: Element, val action: AgentAction) {
    val spec: AgentActionSpec get() = action.spec

    /** Whether the app's policy lists it, as `component.name`. */
    fun enabledIn(enabled: Set<String>): Boolean = element.component.let { it != null && "$it.${spec.name}" in enabled }
}

/** `moveCard(card,column)`, `open(item...)`, `clear`. */
internal fun AgentActionSpec.signature(): String =
    if (args.isEmpty()) name else args.joinToString(",", "$name(", ")") { if (it.rest) "${it.name}..." else it.name }

/**
 * All of one component, wherever it is: [elements] are those that can be seen, [secret] whether any of it, seen or not, is
 * secret, [hiddenConfirm] whether a part that is left out of the screen needs approval, and [hiddenOptions] the keys of the
 * options that are hidden from the agent and not also shown by another part.
 */
internal class Reached(val elements: List<Element>, val secret: Boolean, val hiddenConfirm: Boolean, val hiddenOptions: Set<Any>)

/**
 * Finds all of a component: what is below its elements, in the popups they open, and its loose parts. It goes through
 * [raw], so that what is hidden from the agent still counts. [hidden] has the option key of each node that is hidden from
 * the agent and is an option.
 */
internal class Reach(private val raw: List<AgentTreeNode>, private val elements: Map<Long, Element>, private val hidden: Map<Long, Any>) {
    /** The content of each popup, and the loose parts of each component without a root element. */
    private val linked: Map<Any, List<AgentTreeNode>> by lazy {
        val out = HashMap<Any, MutableList<AgentTreeNode>>()
        fun visit(node: AgentTreeNode) {
            node.config.getOrNull(AgentPopupKey)?.let { out.getOrPut(it) { mutableListOf() }.add(node) }
            node.config.getOrNull(UiGroupKey)?.owner?.let { out.getOrPut(it) { mutableListOf() }.add(node) }
            node.children.forEach(::visit)
        }
        raw.forEach(::visit)
        out
    }

    fun from(start: List<Element>): Reached {
        val found = mutableListOf<Element>()
        var secret = false
        var hiddenConfirm = false
        val hiddenOptions = HashSet<Any>()
        val shownOptions = HashSet<Any>()
        val queue = ArrayDeque(start.map { it.node })
        val visited = HashSet<Long>()
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (!visited.add(node.id)) continue
            val element = elements[node.id]
            if (element != null) {
                found += element
                node.config.getOrNull(AgentOptionKey)?.let(shownOptions::add)
                secret = secret || element.secret
                // A stand-in for a component without a root has its parts as elements only.
                element.children.forEach { queue += it.node }
            } else if (AgentConfirmKey in node.config) {
                hiddenConfirm = true
            }
            secret = secret || node.isSecret()
            hidden[node.id]?.let(hiddenOptions::add)
            queue += node.children
            val handles = node.config.getOrNull(AgentOpensKey).orEmpty() +
                listOfNotNull(node.config.getOrNull(AgentOwnerKey), node.config.getOrNull(UiGroupKey)?.owner)
            handles.forEach { handle -> linked[handle]?.let(queue::addAll) }
        }
        return Reached(found, secret, hiddenConfirm, hiddenOptions - shownOptions)
    }

    private fun AgentTreeNode.isSecret(): Boolean = AgentSecretKey in config ||
        SemanticsProperties.Password in config ||
        config.spec()?.kind.let { it == "password" || it == "otp" }
}

/**
 * Whether all the items of this entry are known: only data says so. What is composed may be a part of them, as in a lazy
 * list or a closed popup.
 */
internal fun Entry.listsAllItems(): Boolean = first(AgentItemsKey) != null

/**
 * Why running [declared] on this entry needs approval, [named] being the items its arguments name: every reason on the
 * component and on what is inside it, but of its options only those of the ones named, selected, open or checked, which a
 * setter or `clear` changes, and of all of them for an action on all items.
 */
internal fun Entry.actionReasons(declared: Declared, named: List<Item>): List<String> {
    // Only an entry that was looked through offers actions; never answer "nothing to ask" for another.
    val reached = checkNotNull(reached)
    // The options of the whole component, those of the components inside it and in its popups included.
    val all = inside.flatMap { it.items }
    val (affected, others) = all.partition { item ->
        declared.spec.allItems || declared.spec.unnamedItems || item in named || item.selected || item.open == true || item.checked()
    }
    val left = others.mapNotNullTo(HashSet()) { it.element }
    affected.forEach { item -> item.element?.let(left::remove) }

    /** A reason given by the mark of an option the action leaves alone, and by nothing inside it. */
    fun Element.ofAnotherOption(): Boolean = generateSequence(this) { it.parent }.firstOrNull { AgentConfirmKey in it.config } in left

    return buildList {
        reached.elements.forEach { element -> element.markConfirm?.takeUnless { element.ofAnotherOption() }?.let(::add) }
        affected.forEach { item -> item.confirm?.let(::add) }
        val hidden = inside.flatMap { it.hiddenItems }.any {
            it.confirm != null && (declared.spec.allItems || declared.spec.unnamedItems || it.selected)
        }
        if (reached.hiddenConfirm || hidden) add(AGENT_HIDDEN_REASON)
        // Rows only the data tells of: those holding state, the named ones and what is under them.
        val names = named.mapNotNullTo(HashSet()) { it.value }
        (inside + this@actionReasons).flatMap { it.marked }.forEach { row ->
            val changes = declared.spec.allItems ||
                declared.spec.unnamedItems ||
                row.selected ||
                row.value in names ||
                row.path.any { it in names }
            if (changes) row.confirm?.let(::add)
        }
        if (declared.spec.confirm) add(declared.action.label ?: declared.spec.name)
    }.distinct()
}

/** What the option itself and what is inside it show, which data about it may not say. */
private fun Item.checked(): Boolean = element?.let { option ->
    option.get(SemanticsProperties.Selected) == true ||
        // Half checked counts: clearing or setting all changes it too.
        (sequenceOf(option) + option.descendants())
            .any { (it.get(SemanticsProperties.ToggleableState) ?: ToggleableState.Off) != ToggleableState.Off }
} == true

/** What a `rest` argument takes at most. */
private const val MAX_REST = 200

/** Above this an argument is meant to hold prose, so lines and tabs are part of it. */
private const val ONE_LINE = 200

private const val MAX_OPTIONS = 15

/** Marks that embed or override the direction of text: what a person approves must read as it is. */
private fun Char.reorders(): Boolean = this in '\u202a'..'\u202e' || this in '\u2066'..'\u2069'

private fun Char.refusedIn(arg: AgentArg): Boolean = when {
    this == '\n' || this == '\t' || this == '\u2028' || this == '\u2029' -> arg.maxLength <= ONE_LINE
    else -> isISOControl() || reorders()
}

private fun AgentArg.takes(value: String): Boolean = try {
    accepts(value)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    // What it threw may quote the argument, so none of it is told.
    false
}

internal fun AgentActionSpec.arg(index: Int): AgentArg = args.getOrElse(index) { args.last() }

private fun refused(action: String, arg: AgentArg, why: String): Nothing = throw AgentFailure("$action: argument ${arg.name} $why")

/**
 * The count of [values] and each one's form, before anything is looked up, opened or asked. No message here or below ever
 * repeats a value. [action] says what is being run.
 */
internal fun AgentActionSpec.checkShape(action: String, values: List<String>) {
    val rest = args.lastOrNull()?.rest == true
    val required = if (rest) args.size - 1 else args.size
    if (values.size < required || (!rest && values.size > required)) {
        val takes = if (args.isEmpty()) "no arguments" else "the arguments of ${signature()}"
        throw AgentFailure("$action takes $takes, not ${values.size}")
    }
    if (rest && values.size - required > MAX_REST) refused(action, args.last(), "takes at most $MAX_REST values")
    values.forEachIndexed { index, value ->
        val arg = arg(index)
        if (value.length > arg.maxLength) refused(action, arg, "is longer than ${arg.maxLength} characters")
        if (value.any { it.refusedIn(arg) }) refused(action, arg, "has control characters")
        if (!arg.item && !arg.takes(value)) refused(action, arg, "is not a value it takes")
    }
}

/** The arguments as the action gets them, and the [items] they name. */
internal class Resolved(val values: List<String>, val items: List<Item>)

/**
 * [values] with each item argument turned into the value of the one option it names, matched as `set` matches it. `null`
 * when an option is not composed and opening this closed popup may compose it.
 */
internal fun Entry.resolve(spec: AgentActionSpec, action: String, values: List<String>): Resolved? {
    val named = mutableListOf<Item>()
    val items = argumentItems
    val out = values.mapIndexed { index, value ->
        val arg = spec.arg(index)
        if (!arg.item) return@mapIndexed value
        val matches = items.filter { it.value == value }
            .ifEmpty { items.filter { !it.secret && it.label.equals(value, ignoreCase = true) } }
            .ifEmpty { items.filter { !it.secret && containsWords(it.label, value) } }
        if (matches.size > 1) refused(action, arg, "matches ${matches.size} options of ${describeSelf()}")
        val item = matches.singleOrNull()
        val element = item?.element
        if (element == null) {
            // Data that knows the items and not this one says so without opening anything.
            if (open == false && (item != null || !listsAllItems())) return null
            if (item != null) refused(action, arg, "names an option that is not shown")
            val labels = items.take(MAX_OPTIONS).joinToString { it.label.quoted(30) }
            refused(action, arg, "names no option of ${describeSelf()}" + if (labels.isEmpty()) "" else "; options: $labels")
        }
        if (item.disabled || element.disabled()) refused(action, arg, "names a disabled option")
        if (element.covered) refused(action, arg, "names an option behind a modal")
        val told = item.value ?: refused(action, arg, "names an option without a value")
        if (!arg.takes(told)) refused(action, arg, "is not a value it takes")
        named += item
        told
    }
    return Resolved(out, named)
}

private fun Entry.describeSelf(): String = Target(this).describe()
