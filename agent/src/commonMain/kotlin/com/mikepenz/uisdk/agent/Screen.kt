package com.mikepenz.uisdk.agent

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import com.mikepenz.uisdk.components.common.UiGroupKey
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.compose.change.ObservedControlKey
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.compose.semantics.AgentActionsKey
import com.mikepenz.uisdk.compose.semantics.AgentBusyKey
import com.mikepenz.uisdk.compose.semantics.AgentFallbackNameKey
import com.mikepenz.uisdk.compose.semantics.AgentHiddenKey
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.compose.semantics.AgentItemsKey
import com.mikepenz.uisdk.compose.semantics.AgentLabelKey
import com.mikepenz.uisdk.compose.semantics.AgentMarkedKey
import com.mikepenz.uisdk.compose.semantics.AgentNameKey
import com.mikepenz.uisdk.compose.semantics.AgentOpensKey
import com.mikepenz.uisdk.compose.semantics.AgentOptionKey
import com.mikepenz.uisdk.compose.semantics.AgentOwnerKey
import com.mikepenz.uisdk.compose.semantics.AgentPopupKey
import com.mikepenz.uisdk.compose.semantics.AgentPressKey
import com.mikepenz.uisdk.compose.semantics.AgentSetKey
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import com.mikepenz.uisdk.compose.semantics.AgentValueKey
import com.mikepenz.uisdk.compose.semantics.AgentValueReadKey
import com.mikepenz.uisdk.compose.semantics.withHiddenAgentOptions

/** An element of the UI tree with what it inherits from its ancestors. */
internal class Element(
    val node: AgentTreeNode,
    val parent: Element?,
    val secret: Boolean,
    val confirm: String?,
    val inert: Boolean,
    /** The [confirm] of the marks alone, without what only a press of this element needs. */
    val markConfirm: String? = confirm,
) {
    val config: SemanticsConfiguration get() = node.config
    val slot: String? = node.config.getOrNull(UiSlotKey)
    val spec: Spec? = node.config.spec()
    val component: String? = node.config.component()
    val children = mutableListOf<Element>()

    /** The options right below that are hidden, which data about them may still tell. */
    val hiddenOptions = mutableListOf<HiddenOption>()
    var order = 0
    var covered = false

    /** Taken from the enclosing `field`. */
    var fieldLabel: String? = null
    var fieldError: String? = null

    fun <T> get(key: SemanticsPropertyKey<T>): T? = config.getOrNull(key)

    fun descendants(): Sequence<Element> = sequence {
        for (child in children) {
            yield(child)
            yieldAll(child.descendants())
        }
    }

    /** The text this element carries itself. */
    fun ownText(): String? =
        get(AgentLabelKey)
            ?: get(AgentNameKey)
            ?: get(SemanticsProperties.ContentDescription)?.takeIf { config.spokenDescription() == null }?.firstOrNull { it.isNotBlank() }
            ?: get(SemanticsProperties.PaneTitle)
            ?: get(SemanticsProperties.Text)?.joinToString(" ") { it.text }?.takeIf { it.isNotBlank() }

    /** Own text, else that of descendants that are not lines or options of their own. */
    fun deepText(): String? = ownText() ?: children
        .filter { it.spec?.role.let { role -> role == null || role == Role.Part || role == Role.Label } && !it.actionable() }
        .mapNotNull { it.deepText() }
        .joinToString(" ")
        .ifEmpty { null }

    fun actionable(): Boolean =
        SemanticsActions.OnClick in config ||
            SemanticsActions.SetText in config ||
            SemanticsActions.SetProgress in config ||
            SemanticsProperties.ToggleableState in config

    fun disabled(): Boolean = SemanticsProperties.Disabled in config
}

/** What a composed option that is left out of the screen stands for. */
internal class HiddenOption(val family: String, val value: String?, val name: String?) {
    fun stands(item: AgentItem): Boolean = if (value != null) value == item.value else name == item.label
}

/** One choice of a group. [element] is `null` while the option is not composed (a closed popup). */
internal class Item(
    /** As the app has it: never told, see [label]. */
    val raw: String,
    val value: String?,
    val element: Element?,
    val selected: Boolean,
    val disabled: Boolean,
    /** Expanded state of a row that has children (tree, waterfall). */
    val open: Boolean? = null,
    val selectable: Boolean = false,
    /** The submenus that lead to it, and why choosing it needs approval, both as the data says. */
    val path: List<String> = emptyList(),
    val confirm: String? = null,
    val secret: Boolean = false,
) {
    /** What is told and matched: not the words of a secret option. */
    val label: String = if (secret) REDACTED else raw

    /** `Share > Email` for an entry of a closed submenu, else the label. */
    val name: String get() = (path + label).joinToString(" > ")
}

/** One line of the agent's view. */
internal class Entry(
    val kind: String,
    val spec: Spec?,
    val element: Element,
    val parent: Entry?,
    /** `false`: addressable by name but not listed (a clear button, a stepper, a control inside an option). */
    var printed: Boolean = true,
) {
    /** Drawn inside an option: listed only while open, and named by part of its label only when nothing else is. */
    var nested = false
    var ref: String = ""
    var label: String? = null
    var value: String? = null
    var toggle: Boolean? = null
    var mixed = false
    var selected = false
    var open: Boolean? = null
    var disabled = false
    var busy = false
    var error: String? = null
    var secret = false
    var confirm: String? = null
    var offscreen = false
    var heading = false
    var items: List<Item> = emptyList()

    /** The controls of this component that are options to its named actions, see [Spec.optionOf]. */
    val optionControls = mutableListOf<Entry>()

    /** Those the data tells of and a hidden option stands for: never printed or matched. */
    var hiddenItems: List<AgentItem> = emptyList()

    /** The rows its data marks secret or confirm, composed or not, where no items tell them. */
    var marked: List<AgentItem> = emptyList()

    /** Whether the data or a mark makes an option of this entry secret. */
    fun holdsSecret(): Boolean = items.any { it.secret } || marked.any { it.secret }

    /** Whether [text], shown by a field of this component, is no name of an option that is hidden and none that is not. */
    fun tells(text: String): Boolean = items.none { it.secret && it.raw == text } &&
        (hiddenItems.none { it.label == text } || items.any { it.label == text })

    /** The named actions its parts declare, and those of them an agent is offered. */
    val declared = mutableListOf<Declared>()
    var actions: List<Declared> = emptyList()

    /** All of the component, for an entry that declares actions, and every entry that is part of it. */
    var reached: Reached? = null
    var inside: List<Entry> = emptyList()
    val children = mutableListOf<Entry>()

    /** For a section: the entries of its panel. They are listed beside it; asking `within` the section includes them. */
    val panel = mutableListOf<Entry>()

    /** And the panel's own elements: all of a section, also what gets no line. */
    val panelElements = mutableListOf<Element>()

    /** The list this entry is in, for [surroundings]. */
    var around: List<Entry> = emptyList()

    var trigger: Element? = null
    var field: Element? = null
    var labelElement: Element? = null
    val thumbs = mutableListOf<Element>()
    val options = mutableListOf<Element>()

    /** Controls drawn inside the options (a row's menu): addressable and queryable, not listed. */
    var insideOptions = 0

    /**
     * What tells this control apart from one that looks the same: the text on its row, and what it is inside of. An element
     * that a list without keys reuses for another row keeps everything else, so an approval is checked against this.
     */
    fun surroundings(): List<String> {
        val own = (trigger ?: element).node.bounds
        val row = around.filter { it.isText && it.element.node.bounds.top < own.bottom && it.element.node.bounds.bottom > own.top }
            .mapNotNull { it.label }
        val above = generateSequence(parent) { it.parent }.flatMap { outer ->
            val texts = if (outer.kind in TEXT_REGIONS) outer.children.filter { it.isText }.mapNotNull { it.label } else emptyList()
            listOf("${outer.kind} ${outer.label}") + texts
        }
        return row + above
    }

    val isText: Boolean get() = kind == TEXT
    val covered: Boolean get() = element.covered

    /** The elements that carry this entry's state. */
    fun parts(): List<Element> = listOfNotNull(element, trigger, field)

    fun <T> first(key: SemanticsPropertyKey<T>): T? = parts().firstNotNullOfOrNull { it.get(key) }

    val setter: ((List<String>) -> String?)? get() = first(AgentSetKey)

    /**
     * What an item argument of a named action can name: the [items] and the [optionControls], several of one value being
     * one option. Read it once the screen is built.
     */
    val argumentItems: List<Item> by lazy {
        items + optionControls.groupBy { it.element.get(AgentValueKey) }.map { (value, same) ->
            val control = same.firstOrNull { !it.disabled } ?: same.first()
            Item(
                control.label ?: value.orEmpty(),
                value,
                control.element,
                selected = false,
                disabled = control.disabled,
                secret = control.element.secret && !secret,
            )
        }
    }

    fun accepts(family: String): Boolean = spec != null && (spec.family == family || family in spec.accepts)

    fun declare(element: Element) {
        element.get(AgentActionsKey)?.forEach { declared += Declared(element, it) }
    }

    fun walk(): Sequence<Entry> = sequence {
        yield(this@Entry)
        for (child in children) yieldAll(child.walk())
    }

    companion object {
        const val TEXT = "text"
    }
}

/** What is on screen: entries in reading order. */
internal class Screen(
    val roots: List<Entry>,
    /** The topmost modal, when one covers the page. */
    val modal: Entry?,
) {
    fun all(): Sequence<Entry> = sequence { for (root in roots) yieldAll(root.walk()) }

    fun controls(): Sequence<Entry> = all().filterNot { it.isText }

    fun byRef(ref: String): Entry? = controls().firstOrNull { it.ref == ref }
}

/** Builds [Screen]s from UI trees. Refs stay with an element as long as the builder lives and are never reused. */
internal class ScreenBuilder {
    private val refs = HashMap<Long, String>()
    private var nextRef = 1

    /** [enabled] is what the app's policy lists of named actions. */
    fun build(roots: List<AgentTreeNode>, enabled: Set<String> = emptySet()): Screen = Build(roots, enabled).screen()

    private inner class Build(nodes: List<AgentTreeNode>, private val enabled: Set<String>) {
        private val popups = nodes.popupMarks()

        /** The hidden options of each component whose parts are linked by an owner. */
        private val hiddenByOwner = HashMap<Any, MutableList<HiddenOption>>()

        /** The option key of each hidden node that has one, for [Reach]. */
        private val hiddenKeys = HashMap<Long, Any>()
        private val tops = nodes.mapNotNull { element(it, null, Marks(), false) }.toMutableList().also(::group)
        private val all: List<Element> = mutableListOf<Element>().also { list ->
            fun visit(e: Element) {
                e.order = list.size
                list.add(e)
                e.children.forEach(::visit)
            }
            tops.forEach(::visit)
        }
        private val contents = HashMap<Any, MutableList<Element>>()
        private val reach by lazy { Reach(nodes, all.associateBy { it.node.id }, hiddenKeys) }

        /** The elements that open each popup, those of its own content aside. */
        private val openers by lazy {
            val out = HashMap<Any, MutableList<Element>>()
            fun visit(e: Element, within: List<Any>) {
                val inside = e.get(AgentPopupKey)?.let { within + it } ?: within
                val opens = e.get(AgentOpensKey).orEmpty() + listOfNotNull(e.get(AgentOwnerKey), e.get(UiGroupKey)?.owner)
                opens.forEach { popup -> if (popup !in inside) out.getOrPut(popup) { mutableListOf() }.add(e) }
                e.children.forEach { visit(it, inside) }
            }
            tops.forEach { visit(it, emptyList()) }
            out
        }

        fun screen(): Screen {
            val modal = all.lastOrNull { it.get(PopupSemantics.Modal) == true }
            cover(modal)
            fields()
            linkContents()
            val roots = mutableListOf<Entry>()
            tops.forEach { walk(it, null, roots, true) }
            rowLabels(roots)
            fallbackNames(roots)
            val screen = Screen(roots, modal?.let { m -> roots.asSequence().flatMap { it.walk() }.firstOrNull { it.element === m } })
            for (entry in screen.controls()) entry.ref = refs.getOrPut(entry.element.node.id) { "e${nextRef++}" }
            val controls = screen.controls().toList()
            controls.forEach { it.element.get(ObservedControlKey)?.identify(it.ref, it.label) }
            controls.filter { it.declared.isNotEmpty() }.forEach { offer(it, controls) }
            // A setter has to be told what is hidden as an action is, also where nothing declares one.
            controls.filter { it.reached == null && it.setter != null }.forEach { it.reached = reach.from(around(it)) }
            return screen
        }

        /**
         * What of its declared actions an entry offers: listed by the policy, declared on one of its parts only, and with
         * nothing secret in, around or behind the component.
         */
        private fun offer(entry: Entry, controls: List<Entry>) {
            val listed = entry.declared.filter { it.enabledIn(enabled) }
            val reached = reach.from(around(entry) + listed.flatMap { componentAround(it.element) })
            entry.reached = reached
            val elements = reached.elements.mapTo(HashSet()) { it.node.id }
            entry.inside = controls.filter { it.element.node.id in elements }
            if (entry.secret || reached.secret || listed.any { withinSecretField(it.element) }) return
            if (entry.holdsSecret() || entry.inside.any { it.holdsSecret() }) return
            entry.actions = entry.declared.groupBy { it.spec.name }.values
                .mapNotNull { it.singleOrNull() }
                .filter { it.enabledIn(enabled) }
        }

        /** Where looking through [entry]'s component starts: its parts, and what is in the popups they own. */
        private fun around(entry: Entry): List<Element> = entry.parts() + entry.thumbs + entry.options +
            entry.declared.map { it.element } + entry.panelElements +
            entry.parts().flatMap { part -> part.get(AgentOwnerKey)?.let { contents[it] }.orEmpty() }

        /** Whether [e] declares an action that would be offered, so that it is worth a line of its own. */
        private fun offers(e: Element): Boolean {
            if (e.get(AgentActionsKey)?.any { Declared(e, it).enabledIn(enabled) } != true) return false
            if (e.secret || withinSecretField(e)) return false
            return !reach.from(listOf(e) + componentAround(e)).secret
        }

        /**
         * [e] and what contains it, and for what lies in a popup's content also the elements that open the popup and what
         * contains those.
         */
        private fun lineage(e: Element): Set<Element> {
            val seen = LinkedHashSet<Element>()
            val queue = ArrayDeque(listOf(e))
            while (queue.isNotEmpty()) {
                var next: Element? = queue.removeFirst()
                while (next != null && seen.add(next)) {
                    next.get(AgentPopupKey)?.let { popup -> openers[popup]?.let(queue::addAll) }
                    next = next.parent
                }
            }
            return seen
        }

        /** A password or one-time code component marks nothing around its field, but what it holds is inside a secret. */
        private fun withinSecretField(e: Element): Boolean = lineage(e).any { it.spec?.kind == "password" || it.spec?.kind == "otp" }

        /**
         * The parts of [e]'s own component that are around it: its root and its triggers. A part that has a line of its own,
         * or declares under a root that has none, still acts for the whole component, so all of it has to be looked through.
         */
        private fun componentAround(e: Element): List<Element> = e.component?.let { own -> lineage(e).filter { it.component == own } }.orEmpty()

        /**
         * A part without a line of its own: its actions are those of the component holding it. Without one, an element with
         * an action to offer becomes the line it is offered on.
         */
        private fun through(e: Element, spec: Spec, holder: Entry?, owner: Entry?, sink: MutableList<Entry>, text: Boolean) {
            when {
                holder != null -> {
                    holder.declare(e)
                    below(e, owner, sink, text)
                }
                offers(e) -> entry(e, spec.kind, Spec(Role.Region, spec.family, spec.kind), owner, sink, text)
                else -> below(e, owner, sink, text)
            }
        }

        /** Converts the tree, leaving out what is hidden from the agent and what a screen reader is not given. */
        private fun element(node: AgentTreeNode, parent: Element?, above: Marks, inert: Boolean): Element? {
            val config = node.config
            val declared = config.getOrNull(AgentPopupKey)?.let { popups[it] }
            val marks = (declared?.within(above) ?: above).at(node)
            if (marks.hidden) {
                hide(node, parent, null)
                return null
            }
            val isInert = inert || config.getOrNull(InertKey) == true
            if (node.isKeptFromReaders) {
                skip(node, parent)
                return null
            }
            val press = config.getOrNull(AgentPressKey)?.invoke().orEmpty()
            val confirm = if (press.isEmpty()) marks.confirm else (listOfNotNull(marks.confirm) + press).distinct().joinToString("; ")
            val out = Element(node, parent, marks.secret, confirm, isInert, marks.confirm)
            if (node.clearsBelow) {
                // It is on screen and the app keeps it from a screen reader: an option in there is hidden like one marked
                // for the agent, so that data about it does not tell it either.
                node.children.forEach { hide(it, out, null) }
            } else {
                node.children.forEach { child -> element(child, out, marks, isInert)?.let(out.children::add) }
            }
            return out
        }

        /** Notes what is marked as hidden from the agent in a subtree that is left out, which data may still tell. */
        private fun skip(node: AgentTreeNode, parent: Element?) {
            if (AgentHiddenKey in node.config) hide(node, parent, null) else node.children.forEach { skip(it, parent) }
        }

        /** Notes the options in a hidden subtree. */
        private fun hide(node: AgentTreeNode, parent: Element?, above: Any?) {
            val config = node.config
            val owner = config.getOrNull(UiGroupKey)?.owner ?: config.getOrNull(AgentOwnerKey) ?: above
            val spec = config.spec()
            config.getOrNull(AgentOptionKey)?.let { hiddenKeys[node.id] = it }
            if (spec?.role == Role.Item) {
                val name = config.getOrNull(AgentLabelKey) ?: config.getOrNull(AgentNameKey) ?: node.text().ifEmpty { null }
                val option = HiddenOption(spec.family, config.getOrNull(AgentValueKey), name)
                owner?.let { hiddenByOwner.getOrPut(it) { mutableListOf() }.add(option) }
                parent?.hiddenOptions?.add(option)
            }
            node.children.forEach { hide(it, parent, owner) }
        }

        private fun AgentTreeNode.text(): String =
            (listOfNotNull(config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }) + children.map { it.text() })
                .filter { it.isNotBlank() }
                .joinToString(" ")

        /** The hidden options of [entry]'s component: below it, and anywhere its owner links to. */
        private fun hiddenOptions(entry: Entry): List<HiddenOption> {
            val owners = entry.parts().flatMap { listOfNotNull(it.get(AgentOwnerKey), it.get(UiGroupKey)?.owner) }.distinct()
            val roots = entry.parts() + owners.flatMap { contents[it].orEmpty() }
            val below = roots.asSequence().flatMap { sequenceOf(it) + it.descendants() }.flatMap { it.hiddenOptions }
            return (below + owners.flatMap { hiddenByOwner[it].orEmpty() }).filter { entry.accepts(it.family) }.toList()
        }

        private fun cover(modal: Element?) {
            val inside = modal?.let { m -> m.descendants().toHashSet().apply { add(m) } }
            for (e in all) {
                val behind = modal != null && inside != null && e !in inside && e.order < modal.order
                e.covered = (e.inert || behind) && !e.inToast()
            }
        }

        // By the slot, not the spec: a part of the app's own that calls itself "toast" gets no way past a modal.
        private fun Element.inToast(): Boolean =
            generateSequence(this) { it.parent }.any { element -> element.slot?.let { SLOTS[it]?.family } == "toast" }

        private fun fields() {
            for (field in all) {
                if (field.slot != "field") continue
                val below = field.descendants().toList()
                val label = below.firstOrNull { it.slot == "field-label" }?.deepText()
                val error = below.firstOrNull { it.slot == "field-error" }?.deepText()
                for (e in below) {
                    e.fieldLabel = label
                    e.fieldError = error
                }
            }
        }

        private fun linkContents() {
            val owners = all.filter { it.spec?.role == Role.Group }.mapNotNull { it.get(AgentOwnerKey) }.toHashSet()
            for (e in all) {
                if (e.spec?.role != Role.Content) continue
                val owner = e.get(AgentOwnerKey) ?: continue
                if (owner in owners) contents.getOrPut(owner) { mutableListOf() }.add(e)
            }
        }

        private fun walk(e: Element, owner: Entry?, sink: MutableList<Entry>, text: Boolean) {
            val spec = e.spec
            if (spec == null) {
                generic(e, owner, sink, text)
                return
            }
            val holder = generateSequence(owner) { it.parent }.firstOrNull { it.accepts(spec.family) }
            // A part that merges into its component declares the component's actions. An option does not: a named action
            // takes the option as an argument. Part and Content are seen to in through().
            val merged = when (spec.role) {
                Role.Group -> holder != null && spec.family in holder.spec!!.accepts
                Role.Control, Role.Region, Role.Item, Role.Skip, Role.Part, Role.Content -> false
                else -> true
            }
            if (merged) holder?.declare(e)
            when (spec.role) {
                Role.Skip -> Unit
                Role.Part -> through(e, spec, holder, owner, sink, text)
                Role.Panel -> {
                    val section = e.sectionRoot()?.let { root -> sink.lastOrNull { it.kind == "section" && it.element.sectionRoot() === root } }
                    val start = sink.size
                    below(e, owner, sink, true)
                    section?.panel?.addAll(sink.subList(start, sink.size))
                    section?.panelElements?.add(e)
                }
                Role.Control -> {
                    entry(e, spec.kind, spec, owner, sink, false)
                    spec.optionOf?.let { asOption(sink.last(), it, owner) }
                }
                Role.Region -> entry(e, spec.kind, spec, owner, sink, true)
                Role.Group -> if (holder != null && spec.family in holder.spec!!.accepts) {
                    below(e, holder, sink, false)
                } else {
                    entry(e, spec.kind, spec, owner, sink, false)
                }
                Role.Item -> if (holder != null) holder.options.add(e) else entry(e, spec.kind, spec, owner, sink, false)
                Role.Trigger -> if (holder != null) {
                    holder.trigger = e
                    below(e, holder, holder.children, false)
                } else {
                    entry(e, spec.kind, spec, owner, sink, false)
                }
                Role.Field -> if (holder != null) {
                    holder.field = e
                    optionsInside(e, holder)
                } else {
                    entry(e, spec.kind, spec, owner, sink, false)
                }
                Role.Action -> if (holder != null) {
                    holder.children.add(finish(Entry(spec.kind, spec, e, holder, printed = false), e.slot))
                } else {
                    entry(e, spec.kind, spec, owner, sink, false)
                }
                Role.Label -> when {
                    holder != null -> holder.labelElement = e
                    // A field's label is read through the field, see fields().
                    e.fieldLabel == null -> e.deepText()?.let { sink.add(textEntry(e, it, owner)) }
                }
                Role.Text -> e.deepText()?.takeUnless { e.secret }?.let { sink.add(textEntry(e, it, owner)) }
                Role.Thumb -> holder?.thumbs?.add(e)
                Role.Content -> if (e.get(AgentOwnerKey)?.let { it in contents } != true) through(e, spec, holder, owner, sink, text)
            }
        }

        /**
         * Adds a control with a value to the options of the [component] it is in, when that one has a line of its own. One
         * of the same kind further out never takes it: it could stand for an option there that is hidden.
         */
        private fun asOption(control: Entry, component: String, owner: Entry?) {
            if (AgentValueKey !in control.element.config) return
            val root = generateSequence(control.element.parent) { it.parent }.firstOrNull { it.slot == component } ?: return
            generateSequence(owner) { it.parent }.firstOrNull { it.element === root }?.optionControls?.add(control)
        }

        private fun Element.sectionRoot(): Element? =
            generateSequence(parent) { it.parent }.firstOrNull { it.slot == "accordion-item" || it.slot == "collapsible" }

        /** The options a field of [holder] draws among its text, as a token input's editor does its tokens. */
        private fun optionsInside(field: Element, holder: Entry) {
            for (child in field.children) {
                val spec = child.spec
                if (spec?.role == Role.Item && holder.accepts(spec.family)) holder.options.add(child) else optionsInside(child, holder)
            }
        }

        private fun below(e: Element, owner: Entry?, sink: MutableList<Entry>, text: Boolean) {
            e.children.forEach { walk(it, owner, sink, text) }
        }

        /** An element that is not a ui-sdk part: the app's own buttons and text. */
        private fun generic(e: Element, owner: Entry?, sink: MutableList<Entry>, text: Boolean) {
            val insideControl = owner?.spec?.role == Role.Control
            if (e.actionable() && !insideControl) {
                val kind = when {
                    SemanticsActions.SetText in e.config -> "input"
                    SemanticsProperties.ToggleableState in e.config -> "checkbox"
                    SemanticsActions.SetProgress in e.config -> "slider"
                    else -> e.get(SemanticsProperties.Role)?.toString()?.lowercase() ?: "button"
                }
                entry(e, kind, null, owner, sink, false)
                return
            }
            if (text && !e.secret) {
                (e.get(AgentLabelKey) ?: e.get(SemanticsProperties.Text)?.joinToString(" ") { it.text })
                    ?.takeIf { it.isNotBlank() }
                    ?.let { sink.add(textEntry(e, it, owner)) }
            }
            below(e, owner, sink, text)
        }

        private fun textEntry(e: Element, text: String, owner: Entry?): Entry = Entry(Entry.TEXT, null, e, owner).also {
            it.label = text
            it.heading = SemanticsProperties.Heading in e.config
        }

        private fun inside(element: Element, group: Entry) {
            for (child in element.children) {
                val spec = child.spec
                val control = spec?.role == Role.Control || spec?.role == Role.Group || (spec == null && child.actionable())
                if (control) {
                    entry(child, spec?.kind ?: "button", spec, group, group.children, false, nested = true)
                    group.insideOptions++
                } else {
                    inside(child, group)
                }
            }
        }

        private fun entry(
            e: Element,
            kind: String,
            spec: Spec?,
            owner: Entry?,
            sink: MutableList<Entry>,
            text: Boolean,
            nested: Boolean = false,
        ) {
            val entry = Entry(kind, spec, e, owner, printed = !nested)
            entry.nested = nested
            entry.around = sink
            sink.add(entry)
            entry.declare(e)
            below(e, entry, entry.children, text)
            val popup = e.get(AgentOwnerKey)
            if (spec?.role == Role.Group && popup != null) {
                contents[popup]?.forEach {
                    entry.declare(it)
                    below(it, entry, entry.children, false)
                }
            }
            entry.options.toList().forEach { inside(it, entry) }
            finish(entry, e.slot)
            // What an agent opened has to show up.
            if (nested && entry.open == true) entry.printed = true
        }

        private fun finish(entry: Entry, slot: String?): Entry {
            val e = entry.element
            entry.secret = entry.parts().any { it.secret } || entry.kind == "password" || entry.kind == "otp"
            entry.confirm = entry.parts().firstNotNullOfOrNull { it.confirm }
            entry.marked = entry.first(AgentMarkedKey)?.invoke().orEmpty()
            entry.items = items(entry)
            // Which one is chosen is the value.
            entry.secret = entry.secret || entry.items.any { it.secret && it.selected }
            dropTold(entry)
            entry.value = value(entry)
            entry.label = label(entry, slot)
            val toggle = entry.first(SemanticsProperties.ToggleableState)
            entry.toggle = toggle?.let { it == ToggleableState.On }
            entry.mixed = toggle == ToggleableState.Indeterminate
            entry.selected = entry.items.isEmpty() && e.get(SemanticsProperties.Selected) == true
            entry.open = listOfNotNull(entry.trigger, entry.field, e).firstNotNullOfOrNull(::openState)
            entry.disabled = entry.parts().any { it.disabled() }
            entry.busy = entry.first(AgentBusyKey) != null ||
                entry.first(SemanticsProperties.StateDescription).let { it == "Busy" || it == "Loading" } ||
                e.get(SemanticsProperties.ProgressBarRangeInfo) == ProgressBarRangeInfo.Indeterminate
            entry.error = entry.first(SemanticsProperties.Error) ?: e.fieldError
            val shown = entry.trigger ?: e
            entry.offscreen = shown.node.bounds.isEmpty && shown.node.size.width > 0 && shown.node.size.height > 0
            return entry
        }

        /** A part beside a hidden choice (a trigger's value, a chip) says it in words of its own: those are not told. */
        private fun dropTold(entry: Entry) {
            val chosen = entry.hiddenItems.filter { it.selected }.map { it.label } +
                entry.items.filter { it.secret && it.selected }.map { it.raw }
            if (chosen.isEmpty()) return
            entry.children.removeAll { child -> child.isText && chosen.any { it in child.label.orEmpty() } }
        }

        private fun items(entry: Entry): List<Item> {
            val composed = entry.options.map { option ->
                val toggle = option.get(SemanticsProperties.ToggleableState)
                val selected = option.get(SemanticsProperties.Selected)
                Item(
                    raw = option.deepText() ?: option.get(AgentFallbackNameKey) ?: option.get(AgentValueKey) ?: "",
                    value = option.get(AgentValueKey),
                    element = option,
                    selected = selected == true || toggle == ToggleableState.On,
                    disabled = option.disabled(),
                    open = openState(option),
                    selectable = selected != null || toggle != null,
                    // A mark of its own: what makes all of the component secret says nothing of its options' names.
                    secret = option.secret && !entry.secret,
                )
            }
            val all: List<AgentItem> = entry.first(AgentItemsKey)?.invoke() ?: return composed
            val byValue = composed.filter { it.value != null }.associateBy { it.value }
            val byLabel = composed.associateBy { it.raw }
            val hidden = hiddenOptions(entry)
            val (gone, data) = all.partition { d -> d.hidden || d.value !in byValue && hidden.any { it.stands(d) } }
            entry.hiddenItems = gone
            val menu = entry.kind in MENUS
            val used = HashSet<Element>()
            val told = data.map { d ->
                // An entry of a closed submenu is not the composed one that reads the same here.
                val shown = if (d.path.isEmpty()) byValue[d.value] ?: byLabel[d.label] else null
                shown?.element?.let { used += it }
                val disabled = d.disabled || shown?.disabled == true
                Item(
                    d.label, d.value, shown?.element, d.selected, disabled, shown?.open,
                    selectable = !menu, path = d.path, confirm = d.confirm,
                    secret = d.secret || shown?.secret == true,
                )
            }
            // A menu may compose entries beside its data.
            return if (menu) told + composed.filter { it.element !in used } else told
        }

        private fun value(entry: Entry): String? {
            val e = entry.element
            if (entry.spec?.tellsValue != false) {
                // A value made of options is read with the hidden ones known, and nothing else stands in for it.
                entry.first(AgentValueReadKey)?.let { read ->
                    return withHiddenAgentOptions(reach.from(around(entry)).hiddenOptions) { read() }
                }
                entry.first(AgentValueKey)?.let { return it }
            }
            // A menu's checked entries are not its value.
            val selected = entry.items.filter { it.selected && entry.kind !in MENUS }
            // What is chosen counts, not what was typed to find it.
            if (selected.isNotEmpty() && entry.thumbs.isEmpty()) return selected.joinToString(", ") { it.label }
            (entry.field ?: e.takeIf { entry.spec?.role != Role.Group })?.get(SemanticsProperties.EditableText)
                ?.let { typed -> return typed.text.takeIf(entry::tells) }
            if (entry.thumbs.isNotEmpty()) {
                return entry.thumbs.mapNotNull { it.get(SemanticsProperties.ProgressBarRangeInfo)?.current?.let(::formatNumber) }
                    .joinToString("..")
            }
            val range = e.get(SemanticsProperties.ProgressBarRangeInfo)
            if (range == null || range == ProgressBarRangeInfo.Indeterminate) return null
            return e.get(SemanticsProperties.StateDescription) ?: formatNumber(range.current)
        }

        private fun label(entry: Entry, slot: String?): String? {
            val e = entry.element
            entry.parts().firstNotNullOfOrNull { it.get(AgentLabelKey) }?.let { return it }
            entry.labelElement?.deepText()?.let { return it }
            entry.trigger?.get(AgentNameKey)?.let { return it }
            e.get(AgentNameKey)?.let { return it }
            // The date picker's trigger describes its value, not the field.
            val described = if (slot == "date-picker") listOfNotNull(e, entry.field) else entry.parts()
            described.firstNotNullOfOrNull { part -> part.get(SemanticsProperties.ContentDescription)?.firstOrNull { it.isNotBlank() } }
                ?.let { return it }
            e.get(SemanticsProperties.PaneTitle)?.let { return it }
            e.fieldLabel?.let { return it }
            // A menu is called what its button says; a select with nothing chosen reads as its placeholder.
            // With a hidden option chosen, its trigger says that one instead.
            if (slot == "menu-trigger" || slot == "menu-sub-trigger") return e.deepText()
            if (slot == "select" && entry.value.isNullOrEmpty() && entry.hiddenItems.none { it.selected }) {
                entry.trigger?.deepText()?.let { return it }
            }
            if (entry.secret || entry.spec?.role == Role.Group || entry.spec?.role == Role.Region) return null
            return e.deepText()
        }

        private fun openState(e: Element): Boolean? {
            e.get(PopupSemantics.Expanded)?.let { return it }
            val state = e.get(SemanticsProperties.StateDescription)?.lowercase()
            return when {
                state?.startsWith("expanded") == true -> true
                state?.startsWith("collapsed") == true -> false
                SemanticsActions.Collapse in e.config -> true
                SemanticsActions.Expand in e.config -> false
                else -> null
            }
        }

        private fun fallbackNames(level: List<Entry>) {
            for (entry in level) {
                if (!entry.isText && entry.label == null) {
                    entry.label = entry.parts().firstNotNullOfOrNull { it.get(AgentFallbackNameKey) }
                }
                fallbackNames(entry.children)
            }
        }

        /** A switch or field without a name of its own takes the text on its row. */
        private fun rowLabels(level: MutableList<Entry>) {
            val used = HashSet<Entry>()
            for (entry in level) {
                if (!entry.isText && entry.label == null && entry.kind in ROW_LABELLED) {
                    val own = (entry.trigger ?: entry.element).node.bounds
                    val text = level
                        .filter { it.isText && it !in used && !it.heading }
                        .filter { it.element.node.bounds.top < own.bottom && it.element.node.bounds.bottom > own.top }
                        .minByOrNull { kotlin.math.abs(it.element.node.bounds.center.x - own.center.x) }
                    if (text != null) {
                        entry.label = text.label
                        used += text
                    }
                }
            }
            level.removeAll(used)
            level.forEach { rowLabels(it.children) }
        }
    }

    private companion object {
        val ROW_LABELLED = setOf("switch", "checkbox", "toggle", "radio", "slider", "input", "select", "number")
    }
}

/** Whole numbers without a fraction, others with at most four decimals. */
internal fun formatNumber(value: Float): String {
    val scaled = kotlin.math.round(value.toDouble() * 10_000).toLong()
    val whole = scaled / 10_000
    val fraction = kotlin.math.abs(scaled % 10_000).toString().padStart(4, '0').trimEnd('0')
    val sign = if (scaled < 0 && whole == 0L) "-" else ""
    return if (fraction.isEmpty()) "$sign$whole" else "$sign$whole.$fraction"
}
