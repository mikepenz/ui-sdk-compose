package com.mikepenz.uisdk.compose.semantics

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.core.InternalUiSdkApi

// What an app, or a component part, tells the agent bridge (`:ui-sdk-agent`). Everything here is a semantics property:
// it costs nothing without a reader, and nothing in this module can drive an app.

/** The name an agent sees and addresses this element by; wins over every other name. */
@InternalUiSdkApi
public val AgentLabelKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkAgentLabel")

/** This element and everything inside it is left out of what an agent sees. */
@InternalUiSdkApi
public val AgentHiddenKey: SemanticsPropertyKey<Unit> = SemanticsPropertyKey("UiSdkAgentHidden")

/** Values of this element and everything inside it are redacted. */
@InternalUiSdkApi
public val AgentSecretKey: SemanticsPropertyKey<Unit> = SemanticsPropertyKey("UiSdkAgentSecret")

/**
 * This element is busy: its action is running or its content is loading. Put it beside a state text that says so in the
 * app's words; an agent reads this, not the words.
 */
@InternalUiSdkApi
public val AgentBusyKey: SemanticsPropertyKey<Unit> = SemanticsPropertyKey("UiSdkAgentBusy")

/** Why acting on this element (or anything inside it) needs approval. */
@InternalUiSdkApi
public val AgentConfirmKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkAgentConfirm")

/** The text a component part knows it shows (an option's label, a dialog's title). */
@InternalUiSdkApi
public val AgentNameKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkAgentName")

/** The name of last resort: the key a part stands for, used when nothing on it can be read (iOS and web). */
@InternalUiSdkApi
public val AgentFallbackNameKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkAgentFallbackName")

/** A component's value as text. */
@InternalUiSdkApi
public val AgentValueKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkAgentValue")

/** A component's value that is made when an agent is told it, see [agentValue]. */
@InternalUiSdkApi
public val AgentValueReadKey: SemanticsPropertyKey<() -> String?> = SemanticsPropertyKey("UiSdkAgentValueRead")

/** The choices of a data-driven component, also the ones that are not composed. */
@InternalUiSdkApi
public val AgentItemsKey: SemanticsPropertyKey<() -> List<AgentItem>> = SemanticsPropertyKey("UiSdkAgentItems")

/** Links the parts of one component that live apart (a trigger and its popup content). */
@InternalUiSdkApi
public val AgentOwnerKey: SemanticsPropertyKey<Any> = SemanticsPropertyKey("UiSdkAgentOwner")

/**
 * Sets a component's value directly, for values that no single press or text entry reaches (a date, a color). Returns
 * `null` on success, else why the value was refused.
 */
@InternalUiSdkApi
public val AgentSetKey: SemanticsPropertyKey<(List<String>) -> String?> = SemanticsPropertyKey("UiSdkAgentSet")

/** On the container of a popup's content: the popup it is. */
@InternalUiSdkApi
public val AgentPopupKey: SemanticsPropertyKey<Any> = SemanticsPropertyKey("UiSdkAgentPopup")

/**
 * On an element that stands where a popup is declared (its trigger or anchor): the popups it opens. A popup's content
 * is composed under the `PopupHost`, so this is how it takes [agentHidden], [agentSecret] and [agentConfirm] from there.
 * A popup without one is marked with [AgentScope].
 */
@InternalUiSdkApi
public val AgentOpensKey: SemanticsPropertyKey<List<Any>> = SemanticsPropertyKey("UiSdkAgentOpens")

/**
 * Says that [popup] (a `PopupHandle`) is declared here, so that its content takes the marks of this element and of what
 * contains it. `popupTrigger` and `popupAnchor` already do it.
 */
public fun Modifier.agentOpens(popup: Any): Modifier = semantics {
    val others = (this as? SemanticsConfiguration)?.getOrNull(AgentOpensKey).orEmpty()
    if (popup !in others) this[AgentOpensKey] = others + popup
}.agentNode()

/**
 * One choice of a component: what it stands for ([value]) and what it reads ([label]). [path] names the submenus that lead
 * to it, outermost first, so that it can be reached while they are closed; [confirm] is why choosing it needs approval, as
 * [agentConfirm] says for an element.
 *
 * A [hidden] choice is never told to the agent, which cannot name it, and text in the component that names it is left
 * out. Give it in the data with this flag rather than leaving it out, so that a field or trigger showing it is not told
 * either. It holds while nothing is composed; also mark its element with [agentHidden] while you draw it.
 */
public class AgentItem(
    public val value: String,
    public val label: String,
    public val disabled: Boolean = false,
    public val selected: Boolean = false,
    public val path: List<String> = emptyList(),
    public val confirm: String? = null,
    public val hidden: Boolean = false,
    /** Its label is told as redacted, and the component's value while it is chosen. */
    public val secret: Boolean = false,
)

/**
 * On the root of a lazy component: its rows that the data marks [AgentItem.secret] or [AgentItem.confirm], composed or
 * not, and listed or not. [AgentItem.selected] says the row holds state an action can change, [AgentItem.path] the values
 * of the rows it is under.
 */
@InternalUiSdkApi
public val AgentMarkedKey: SemanticsPropertyKey<() -> List<AgentItem>> = SemanticsPropertyKey("UiSdkAgentMarked")

/** Publishes [AgentMarkedKey]. */
@InternalUiSdkApi
public fun Modifier.agentMarked(rows: () -> List<AgentItem>): Modifier = semantics { this[AgentMarkedKey] = rows }.agentNode()

/** On an element whose press changes rows or options beyond itself: why the data says that needs approval, as of now. */
@InternalUiSdkApi
public val AgentPressKey: SemanticsPropertyKey<() -> List<String>> = SemanticsPropertyKey("UiSdkAgentPress")

/** Publishes [AgentPressKey]; [reasons] are asked about before an agent presses this element, not what is inside it. */
@InternalUiSdkApi
public fun Modifier.agentPressConfirm(reasons: () -> List<String>): Modifier = semantics { this[AgentPressKey] = reasons }.agentNode()

/** What is told in place of the reason of a row or option the data hides. */
@InternalUiSdkApi
public const val AGENT_HIDDEN_REASON: String = "a hidden part needs approval"

/**
 * The marks the data of a component gives the element it composes for an entry. Unlike [agentHidden], [agentSecret] and
 * [agentConfirm] this is allowed on a lazy row, as the data holds while the row is not composed.
 */
@InternalUiSdkApi
public fun Modifier.agentDataMarks(hidden: Boolean, secret: Boolean, confirm: String?): Modifier =
    if (!hidden && !secret && confirm == null) {
        this
    } else {
        semantics {
            if (hidden) this[AgentHiddenKey] = Unit
            if (secret) this[AgentSecretKey] = Unit
            if (confirm != null) this[AgentConfirmKey] = confirm
        }.agentNode()
    }

/**
 * Says that this element is busy: its action is running or its content is loading. Put it beside a state text that says
 * so in the app's words; an agent reads this, not the words.
 */
public fun Modifier.agentBusy(): Modifier = semantics { this[AgentBusyKey] = Unit }.agentNode()

/** Names this element for agents. Also makes an app's own element (not a ui-sdk part) visible on iOS and web. */
public fun Modifier.agentLabel(text: String): Modifier = semantics { this[AgentLabelKey] = text }.agentNode()

/**
 * Hides this element and its content from agents, the popups opened from inside it included. A popup without a trigger,
 * input or anchor (a `Dialog` opened by state) is not reached from a container: use [AgentScope] around it. A toast is
 * shown by its region, not where it is raised: mark it inside the region.
 *
 * It holds only while this element is composed. To hide an option, row or day of a closed or lazy control, mark its data
 * (`ListOption.agentHidden`, `TreeItemData.agentHidden`, `MenuData.Item.agentHidden`, `Calendar(agentHidden = ...)`,
 * [AgentItem.hidden]). On a row of a lazy list or tree this modifier, [agentSecret] and [agentConfirm] throw.
 */
public fun Modifier.agentHidden(): Modifier = semantics { this[AgentHiddenKey] = Unit }.agentNode()
    .then(AgentMarkElement("agentHidden()", "agentHidden = true"))

/**
 * Redacts the values of this element and its content. Password and one-time-code fields are secret without it. It reaches
 * popups as [agentHidden] does; [AgentScope] reaches all of them.
 */
public fun Modifier.agentSecret(): Modifier = semantics { this[AgentSecretKey] = Unit }.agentNode()
    .then(AgentMarkElement("agentSecret()", "agentSecret = true"))

/**
 * Lets an agent act on this element or its content only when the app's policy approves; [reason] is told to it. It reaches
 * popups as [agentHidden] does; [AgentScope] reaches all of them.
 */
public fun Modifier.agentConfirm(reason: String): Modifier = semantics { this[AgentConfirmKey] = reason }.agentNode()
    .then(AgentMarkElement("agentConfirm()", "agentConfirm = \"...\""))

/**
 * Publishes what a component part, or the app, knows and the semantics tree does not show: for one, the [items] of a menu
 * that is closed. Give each property once per element. [items] is what an agent is told even while nothing is composed, so
 * mark what it must not see as [AgentItem.hidden]; a [value] or [set] of your own has to leave those choices out too.
 */
public fun Modifier.agentPart(
    name: String? = null,
    value: String? = null,
    items: (() -> List<AgentItem>)? = null,
    owner: Any? = null,
    set: ((List<String>) -> String?)? = null,
    fallbackName: String? = null,
): Modifier = semantics {
    if (name != null) this[AgentNameKey] = name
    if (fallbackName != null) this[AgentFallbackNameKey] = fallbackName
    if (value != null) this[AgentValueKey] = value
    if (items != null) this[AgentItemsKey] = items
    if (owner != null) this[AgentOwnerKey] = owner
    if (set != null) this[AgentSetKey] = set
}

/**
 * Publishes the value of a component whose text is made of its options, so that a hidden one can be left out of it. The
 * agent bridge calls [read] each time it tells the value, on the UI thread, with the hidden [agentOption] keys of the
 * component in [hiddenAgentOptions]; `null` tells no value. It takes the place of a value given with [agentPart], which
 * is told as it is. Put it on the element that carries the component's `uiSlot`.
 */
public fun Modifier.agentValue(read: () -> String?): Modifier = semantics { this[AgentValueReadKey] = read }.agentNode()

/** What an element of a custom component is to the agent bridge (ui-sdk's part roles), for [AgentPartSpec]. */
public enum class AgentPartRole {
    /** A line of its own: a button, a switch, an input. */
    Control,

    /** A line of its own whose parts (trigger, options, field) merge into it. */
    Group,

    /** A titled container; what is inside is indented under it. */
    Region,

    /** An option of the enclosing group. */
    Item,

    /** Opens the enclosing group. */
    Trigger,

    /** The text field of the enclosing group. */
    Field,

    /** A secondary button of the enclosing group: addressable by name, not listed. */
    Action,

    /** Names the enclosing entry. */
    Label,

    /** Descriptive text. */
    Text,

    /** A slider thumb: carries the value of the enclosing group. */
    Thumb,

    /** Popup content, merged into the group that owns it. */
    Content,

    /** Content shown by a group (a tab panel): read as if it were outside the group. */
    Panel,

    /** Structure only. */
    Part,

    /** Left out, with everything inside. */
    Skip,
}

/**
 * How one element of a custom component is read: [component] ties the parts of one component together and [kind] is
 * what an agent is told it is.
 */
public class AgentPartSpec(
    public val role: AgentPartRole,
    public val component: String,
    public val kind: String = component,
)

/** On an option of a component: what tells it apart, see [agentOption]. An agent is never told it. */
@InternalUiSdkApi
public val AgentOptionKey: SemanticsPropertyKey<Any> = SemanticsPropertyKey("UiSdkAgentOption")

/**
 * Says that this element is the option [key] of a component. While the element is hidden from the agent, a named action or
 * a setter ([agentPart]) of that component is told so ([hiddenAgentOptions]) and has to leave the option as it is. [key] has to differ from the
 * options of every other component: pair it with something of this one, as in `agentOption(board to card.id)`. Use it
 * once per element.
 */
public fun Modifier.agentOption(key: Any): Modifier = semantics { this[AgentOptionKey] = key }.agentNode()

private var hiddenOptions: Set<Any> = emptySet()

/**
 * While a named action, an agent's `set` or the read of an [agentValue] runs: the [agentOption] keys of the options of its
 * component that are hidden from the agent (`agentHidden`, `AgentScope(hidden = true)`). An action has to leave those as
 * they are: it does not name them, and what it does to all options or replaces them with passes over them. A value leaves
 * them out. Empty at any other time. Only options that are composed are known: what your data keeps from agents, check in
 * the data.
 */
public fun hiddenAgentOptions(): Set<Any> = hiddenOptions

/** Runs [block], a named action, a setter or the read of a value, with [options] as its [hiddenAgentOptions]. For what runs them, on the UI thread. */
public fun <T> withHiddenAgentOptions(options: Set<Any>, block: () -> T): T {
    val previous = hiddenOptions
    hiddenOptions = options
    try {
        return block()
    } finally {
        hiddenOptions = previous
    }
}

/** The [AgentPartSpec] of an element of a custom component. */
@InternalUiSdkApi
public val AgentPartKey: SemanticsPropertyKey<AgentPartSpec> = SemanticsPropertyKey("UiSdkAgentPartSpec")

private val agentWord = Regex("[a-z][A-Za-z0-9]{0,39}")

private fun requireAgentWord(word: String, what: String) =
    require(agentWord.matches(word)) { "$what \"$word\" must be a lower-case letter followed by up to 39 letters or digits" }

/**
 * One argument of a named action. [item] says it names an item of the component, which the bridge resolves; [rest], for
 * the last argument only, that it takes zero or more values. A value may be [maxLength] characters long and must satisfy
 * [accepts]. Two arguments are equal when everything but [accepts] is.
 */
public class AgentArg(
    public val name: String,
    public val item: Boolean = false,
    public val rest: Boolean = false,
    public val maxLength: Int = 200,
    public val accepts: (String) -> Boolean = { true },
) {
    init {
        requireAgentWord(name, "Argument name")
        require(maxLength > 0) { "maxLength must be positive" }
    }

    override fun equals(other: Any?): Boolean =
        other is AgentArg && other.name == name && other.item == item && other.rest == rest && other.maxLength == maxLength

    override fun hashCode(): Int = listOf<Any>(name, item, rest, maxLength).hashCode()
}

/**
 * The shape of a named action of a component (ui-sdk `agent.actions`): its [name], its [args] (at most 4, all required
 * but a [AgentArg.rest] one, which comes last), whether the person is always asked first ([confirm]), whether it acts
 * on every item ([allItems], like `openAll` or `selectAll`, refused when they cannot all be listed) and whether it can
 * change items it neither names nor finds selected, open or checked ([unnamedItems], like a `clear` of everything or a
 * date given as text), so that the approval each composed item asks for is asked for. Names are a lower-case letter followed by up to 39 letters
 * or digits. Invalid specs throw.
 */
public class AgentActionSpec(
    public val name: String,
    public val args: List<AgentArg> = emptyList(),
    public val confirm: Boolean = false,
    public val allItems: Boolean = false,
    public val unnamedItems: Boolean = false,
) {
    init {
        requireAgentWord(name, "Action name")
        require(args.size <= MAX_ARGS) { "Action $name takes at most $MAX_ARGS arguments" }
        require(args.dropLast(1).none { it.rest }) { "Action $name: only the last argument can take the rest" }
        require(args.distinctBy { it.name }.size == args.size) { "Action $name repeats an argument name" }
    }

    override fun equals(other: Any?): Boolean =
        other is AgentActionSpec &&
            other.name == name &&
            other.args == args &&
            other.confirm == confirm &&
            other.allItems == allItems &&
            other.unnamedItems == unnamedItems

    override fun hashCode(): Int = listOf<Any>(name, args, confirm, allItems, unnamedItems).hashCode()

    private companion object {
        const val MAX_ARGS = 4
    }
}

/**
 * A named action bound to one element. [label] is the use site's text for a person ("Move card"), `null` only for the
 * library's own actions. [run] gets the positional arguments on the UI thread and returns `null` when done, else why not.
 */
public class AgentAction(
    public val spec: AgentActionSpec,
    public val label: String?,
    public val run: (List<String>) -> String?,
)

/** The named actions of an element. */
@InternalUiSdkApi
public val AgentActionsKey: SemanticsPropertyKey<List<AgentAction>> = SemanticsPropertyKey("UiSdkAgentActions")

/**
 * Publishes the named [actions] of a custom component on this element; use it once per element. Publishing only
 * describes them: nothing in this module runs one. `:ui-sdk-agent` offers an agent those its `AgentPolicy.actions` lists.
 */
public fun Modifier.agentActions(actions: List<AgentAction>): Modifier = semantics { this[AgentActionsKey] = actions }.agentNode()
