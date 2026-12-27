package com.mikepenz.uisdk.components.primitive

import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.AgentPartSpec
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.time.Duration

/** What the parts of one builder share: which definition they belong to. */
internal class DefinitionToken(val secret: Boolean)

/**
 * One part of a custom component, as [PrimitiveBuilder.part] declared it. [uiPart] applies it to an element; checks hold
 * that element to it.
 */
public class UiPart internal constructor(
    /** The name of the component. */
    public val primitive: String,
    /** The part's name, `null` for the root. */
    public val name: String?,
    /** The widget role, `null` for a part that is none. */
    public val role: UiRole?,
    /** How it takes focus. */
    public val focus: PartFocus?,
    /** What a press does. */
    public val press: PartPress?,
    /** The keys it handles. */
    public val keys: PartKeys?,
    /** What is read from it as its value. */
    public val reads: PartReading?,
    /** Whether an instance uses it more than once; each use then has a key. */
    public val repeated: Boolean,
    /** Whether every use must supply a name; the definition never holds text. */
    public val labelRequired: Boolean,
    /** What the element is to the agent bridge. */
    public val agent: AgentPartSpec,
    /** The named actions every use binds. */
    public val actions: List<AgentActionSpec>,
    internal val token: DefinitionToken,
) {
    /** The `uiSlot` of the part: the component's name, followed by `-` and the part's name. */
    public val slot: String = if (name == null) primitive else "$primitive-$name"

    internal val handledKeys: Set<NavKey> get() = (keys as? PartKeys.Handled)?.keys.orEmpty()

    /** `primitive` or `primitive/part`. */
    override fun toString(): String = if (name == null) primitive else "$primitive/$name"
}

/** A custom component: its name and parts, checked by [PrimitiveBuilder.build]. */
public class PrimitiveDefinition internal constructor(
    /** The name, kebab-case. */
    public val name: String,
    /** Whether the values of every part are redacted, for agents and observers. */
    public val secret: Boolean,
    /** The parts in the order they were declared. */
    public val parts: List<UiPart>,
    internal val token: DefinitionToken,
) {
    /**
     * The parts that apply the highlight of the [PartFocus.ActiveDescendant] parts: those that take focus and handle
     * keys, else the containers that handle keys.
     */
    internal val highlightOwners: Set<UiPart> = if (parts.none { it.focus == PartFocus.ActiveDescendant }) {
        emptySet()
    } else {
        val handling = parts.filter { it.handledKeys.isNotEmpty() }
        handling.filter { it.isOneStop || it.focus == PartFocus.Native }
            .ifEmpty { handling.filter { it.focus == null } }
            .toSet()
    }
}

/**
 * Declares a custom component (ui-sdk `definePrimitive`): its name and its parts, each with what it needs to work by
 * keyboard, pointer, screen reader and agent. Keep the parts and the [PrimitiveDefinition] in an object, wrap an instance
 * in [UiPrimitive] and put [uiPart] on the element of each part.
 *
 * ```
 * object StepperParts {
 *     private val builder = PrimitiveBuilder("value-stepper")
 *     val root = builder.part(role = UiRole.Spinner, focus = PartFocus.TabStop, keys = PartKeys.Handled(arrows), reads = PartReading.Range)
 *     val increment = builder.part("increment", role = UiRole.Button, focus = PartFocus.Owner(root), press = PartPress.Repeat())
 *     val definition = builder.build()
 * }
 * ```
 *
 * [name] is kebab-case and not the name of a shipped component, whose agent permissions it would share. With [secret] the
 * values of every part are redacted for agents and observers, and the component has no named actions.
 */
public class PrimitiveBuilder(private val name: String, private val secret: Boolean = false) {
    private val token = DefinitionToken(secret)
    private val parts = mutableListOf<UiPart>()
    private var built = false

    /**
     * Declares a part; [name] `null` is the root. Mistakes are collected and thrown together by [build].
     *
     * @param role the widget it is. Most widget roles demand [focus], [press], [keys] or [reads]; say `None(why)` where a
     *   part has none on purpose.
     * @param repeated whether an instance uses the part more than once; each use then passes a key.
     * @param labelRequired whether every use supplies the part's name.
     * @param agent what the element is to the agent bridge. Default: a button is a control, or an action when another part
     *   does its job; checkboxes and switches are controls; a combobox is a group as the root, the group's field where it
     *   is a [PartFocus.Native] part and else its trigger; options, tabs, menu items, tree items and radios are items;
     *   sliders, spin buttons, listboxes, tab lists, menus, trees and radio groups are groups; everything else is structure
     *   ([AgentPartRole.Part]). A checkbox that only shows the state of another part (as in a tree row) is better declared
     *   [AgentPartRole.Part].
     * @param agentKind what an agent is told the element is. Default: the component's name for the root, and for other
     *   parts the role (`"button"`, `"option"`...) where it says enough, `"input"` or `"button"` for a combobox.
     * @param actions the named actions of the part, which every use binds.
     */
    public fun part(
        name: String? = null,
        role: UiRole? = null,
        focus: PartFocus? = null,
        press: PartPress? = null,
        keys: PartKeys? = null,
        reads: PartReading? = null,
        repeated: Boolean = false,
        labelRequired: Boolean = false,
        agent: AgentPartRole? = null,
        agentKind: String? = null,
        actions: List<AgentActionSpec> = emptyList(),
    ): UiPart {
        check(!built) { "${this.name}: a part cannot be declared after build()" }
        val spec = AgentPartSpec(
            role = agent ?: defaultAgentRole(name, role, focus),
            component = this.name,
            kind = agentKind ?: name?.let { roleKind(role, focus) } ?: this.name,
        )
        val part = UiPart(this.name, name, role, focus, press, keys, reads, repeated, labelRequired, spec, actions.toList(), token)
        parts += part
        return part
    }

    /**
     * The definition. Throws one [IllegalArgumentException] that lists every problem, each as `primitive/part: ...`
     * (in an object initializer the JVM wraps it in an `ExceptionInInitializerError`, with the list in its cause).
     */
    public fun build(): PrimitiveDefinition {
        val problems = problems()
        require(problems.isEmpty()) { problems.joinToString("\n", prefix = "Primitive \"$name\" cannot be built:\n") }
        built = true
        return PrimitiveDefinition(name, secret, parts.toList(), token)
    }

    private fun problems(): List<String> {
        val problems = mutableListOf<String>()

        fun report(part: String?, problem: String) {
            problems += "$name/${part ?: "root"}: $problem"
        }

        if (!KEBAB.matches(name)) report(null, "the name \"$name\" is not kebab-case")
        if (name in SHIPPED_FAMILIES) {
            report(null, "\"$name\" is the name of a shipped component, whose agent permissions this one would share")
        }
        if (parts.none { it.name == null }) report(null, "there is no root part")
        for ((part, same) in parts.groupBy { it.name }) {
            if (same.size > 1) report(part, "declared ${same.size} times")
        }
        for (part in parts) problemsOf(part) { report(part.name, it) }
        val stops = parts.filter { it.focus == PartFocus.TabStop }.distinctBy { it.name }
        for (part in stops.drop(1)) {
            report(
                part.name,
                "a second PartFocus.TabStop, after ${stops.first()}, but an instance has one: use PartFocus.TabStopEach " +
                    "for a part that is a Tab stop of its own (a dialog's cancel and confirm buttons), or " +
                    "PartFocus.Roving for repeated items that share one",
            )
        }
        val handling = parts.firstOrNull { it.handledKeys.isNotEmpty() }
        if (handling != null && parts.none { it.focus.takesFocus }) report(handling.name, "handles keys, but no part takes focus")
        val declared = mutableSetOf<String>()
        for (part in parts) {
            for (action in part.actions) {
                if (!declared.add(action.name)) report(part.name, "the action name \"${action.name}\" is used twice")
            }
        }
        return problems
    }

    private fun problemsOf(part: UiPart, report: (String) -> Unit) {
        val partName = part.name
        if (partName != null && !KEBAB.matches(partName)) report("the part name \"$partName\" is not kebab-case")
        val role = part.role
        if (part.focus == null && role in FOCUS_ROLES) report("a $role needs a focus, or PartFocus.None(why)")
        if (part.press == null && role in PRESS_ROLES) report("a $role needs a press, or PartPress.None(why)")
        if (part.keys == null && role in KEY_ROLES) report("a $role needs keys, or PartKeys.None(why)")
        if (part.reads == null && role in READ_ROLES) report("a $role needs what is read from it (reads)")
        if (part.reads != null && role !in READ_ROLES) report("only a slider or spin button has a value to read (reads)")
        if (part.press == PartPress.Toggle && role !in CHECKABLE_ROLES) {
            report("Toggle needs a role with a checked state: ${CHECKABLE_ROLES.joinToString()}")
        }
        when (val focus = part.focus) {
            is PartFocus.Owner -> {
                if (focus.part.token !== token) {
                    report("its owner ${focus.part} is a part of another builder")
                } else if (focus.part.handledKeys.isEmpty()) {
                    report("its owner ${focus.part} handles no keys")
                }
            }
            is PartFocus.None -> if (focus.why.isBlank()) report("PartFocus.None needs a reason")
            PartFocus.Roving, PartFocus.ActiveDescendant -> if (!part.repeated) report("${part.focus} is for a repeated part")
            PartFocus.TabStop, PartFocus.TabStopEach, PartFocus.Native, null -> Unit
        }
        when (val press = part.press) {
            is PartPress.None -> if (press.why.isBlank()) report("PartPress.None needs a reason")
            is PartPress.Repeat -> if (press.delay <= Duration.ZERO || press.interval <= Duration.ZERO) report("Repeat needs positive times")
            is PartPress.Hold -> if (press.delay <= Duration.ZERO) report("Hold needs a positive delay")
            PartPress.Press, PartPress.Toggle, null -> Unit
        }
        when (val keys = part.keys) {
            is PartKeys.None -> if (keys.why.isBlank()) report("PartKeys.None needs a reason")
            is PartKeys.Handled -> if (keys.keys.isEmpty()) report("handles an empty set of keys; say PartKeys.None(why)")
            null -> Unit
        }
        if (part.actions.isNotEmpty()) {
            if (part.agent.role == AgentPartRole.Skip) report("a part agents skip can have no actions")
            if (secret) report("a secret component can have no actions")
        }
    }
}

/** A Tab stop that is one element. */
internal val UiPart.isOneStop: Boolean
    get() = focus == PartFocus.TabStop || focus == PartFocus.TabStopEach && !repeated

private val PartFocus?.takesFocus: Boolean
    get() = this == PartFocus.TabStop || this == PartFocus.TabStopEach || this == PartFocus.Roving || this == PartFocus.Native

/** As the shipped components register the same widget. */
private fun defaultAgentRole(name: String?, role: UiRole?, focus: PartFocus?): AgentPartRole = when (role) {
    UiRole.Button -> if (focus is PartFocus.Owner) AgentPartRole.Action else AgentPartRole.Control
    UiRole.Checkbox, UiRole.Switch -> AgentPartRole.Control
    UiRole.Combobox -> when {
        name == null -> AgentPartRole.Group
        focus == PartFocus.Native -> AgentPartRole.Field
        else -> AgentPartRole.Trigger
    }
    UiRole.Option, UiRole.Tab, UiRole.MenuItem, UiRole.TreeItem, UiRole.Radio -> AgentPartRole.Item
    UiRole.Slider, UiRole.Spinner, UiRole.Listbox, UiRole.TabList, UiRole.Menu, UiRole.Tree, UiRole.RadioGroup ->
        AgentPartRole.Group
    else -> AgentPartRole.Part
}

/** What the agent bridge calls a part of this role in the shipped components, `null` when the role does not say. */
private fun roleKind(role: UiRole?, focus: PartFocus?): String? = when (role) {
    UiRole.Button, UiRole.Option, UiRole.Tab, UiRole.MenuItem, UiRole.TreeItem, UiRole.Radio, UiRole.Checkbox,
    UiRole.Switch,
    -> role.name.lowercase()
    UiRole.Combobox -> if (focus == PartFocus.Native) "input" else "button"
    else -> null
}

private val KEBAB = Regex("[a-z][a-z0-9]*(-[a-z0-9]+)*")

private val FOCUS_ROLES = setOf(
    UiRole.Button, UiRole.Option, UiRole.Tab, UiRole.MenuItem, UiRole.TreeItem, UiRole.Radio, UiRole.Checkbox,
    UiRole.Switch, UiRole.Slider, UiRole.Spinner, UiRole.Combobox,
)

private val PRESS_ROLES = setOf(
    UiRole.Button, UiRole.Option, UiRole.Tab, UiRole.MenuItem, UiRole.Radio, UiRole.Checkbox, UiRole.Switch,
)

private val KEY_ROLES = setOf(
    UiRole.Listbox, UiRole.TabList, UiRole.Menu, UiRole.Menubar, UiRole.Tree, UiRole.RadioGroup, UiRole.Toolbar,
    UiRole.Slider, UiRole.Spinner,
)

private val READ_ROLES = setOf(UiRole.Slider, UiRole.Spinner)

private val CHECKABLE_ROLES = setOf(UiRole.Button, UiRole.Checkbox, UiRole.Switch, UiRole.MenuItem)

/**
 * The component names of `:ui-sdk-agent`'s slot table, which `AgentPolicy.actions` permits actions by. One string, so that
 * its check for unmapped slot names does not read these component names as slots.
 */
private val SHIPPED_FAMILIES: Set<String> = (
    "accordion alert-dialog autocomplete avatar button calendar carousel checkbox checkbox-group collapsible " +
    "color-picker combobox command date-input date-picker dialog drawer field field-set file-input form hover-card " +
    "image-cropper input menu menu-sub menubar meter navigation-menu number-input otp-input " +
    "pagination password-input popover progress radio-group rating resizable segmented-control select " +
    "separator slider stepper switch tabs time-input timeline toast toggle toggle-group token-input " +
    "toolbar tooltip tree trigger-menu waterfall"
    ).split(' ').toSet()
