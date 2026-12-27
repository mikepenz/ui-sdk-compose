package com.mikepenz.uisdk.components.select

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListDefaults
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiGroup
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.asKeys
import com.mikepenz.uisdk.components.common.asKeysChange
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiGroup
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.components.input.InputReason
import com.mikepenz.uisdk.components.input.TextEntry
import com.mikepenz.uisdk.components.input.agentLineArg
import com.mikepenz.uisdk.components.input.rememberObservedTextEntry
import com.mikepenz.uisdk.components.listpopup.ActionHost
import com.mikepenz.uisdk.components.listpopup.Announcements
import com.mikepenz.uisdk.components.listpopup.Arrow
import com.mikepenz.uisdk.components.listpopup.Content
import com.mikepenz.uisdk.components.listpopup.DefaultCursor
import com.mikepenz.uisdk.components.listpopup.Empty
import com.mikepenz.uisdk.components.listpopup.EmptyState
import com.mikepenz.uisdk.components.listpopup.ItemIndicator
import com.mikepenz.uisdk.components.listpopup.ItemText
import com.mikepenz.uisdk.components.listpopup.ItemTextState
import com.mikepenz.uisdk.components.listpopup.ListAnnouncement
import com.mikepenz.uisdk.components.listpopup.ListPopupState
import com.mikepenz.uisdk.components.listpopup.Option
import com.mikepenz.uisdk.components.listpopup.OptionList
import com.mikepenz.uisdk.components.listpopup.OptionState
import com.mikepenz.uisdk.components.listpopup.OptionsStatus
import com.mikepenz.uisdk.components.listpopup.Picker
import com.mikepenz.uisdk.components.listpopup.PickerInputState
import com.mikepenz.uisdk.components.listpopup.PickerTextField
import com.mikepenz.uisdk.components.listpopup.Status
import com.mikepenz.uisdk.components.listpopup.StatusState
import com.mikepenz.uisdk.components.listpopup.agentOptions
import com.mikepenz.uisdk.components.listpopup.agentReplace
import com.mikepenz.uisdk.components.listpopup.highlightOwner
import com.mikepenz.uisdk.components.listpopup.keyboard
import com.mikepenz.uisdk.components.listpopup.orDefault
import com.mikepenz.uisdk.components.listpopup.relayQuery
import com.mikepenz.uisdk.components.listpopup.rememberPicker
import com.mikepenz.uisdk.components.listpopup.selectAllPart
import com.mikepenz.uisdk.components.overlay.OverlayArrowState
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.staysOpen
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.observedControl
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.popupHasPopup
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.compose.semantics.agentPressConfirm
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.compose.typeahead.rememberTypeahead
import com.mikepenz.uisdk.compose.typeahead.typeaheadTarget
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListFilter
import com.mikepenz.uisdk.core.list.ListHighlightDetails
import com.mikepenz.uisdk.core.list.containsFilter
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.PopupResult
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.Deferred

/** Why the value (or query) of a [Select] changed (ui-sdk select reasons). */
public enum class SelectReason {
    /** An option was chosen by press, Enter or Space. */
    ItemPress,

    /** Typeahead on the closed trigger selected an option. */
    ListNavigation,

    /** The clear part was pressed. */
    ClearPress,

    /** The select-all part toggled every matching option. */
    SelectAll,

    /** The search field's text changed (query reasons only). */
    InputChange,

    /** A form reset restored the default value. */
    Reset,

    /** A form restore wrote a saved value back (ui-sdk `restore`). */
    Restore,

    /** The controller (or code) changed it. */
    Imperative,
}

/** State of a [SelectScope.SelectTrigger]: `data-open`, `data-disabled`, `data-placeholder`, `data-readonly`, `data-required` and the interaction state. */
@Stable
public data class SelectTriggerState(
    val open: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    /** Nothing is selected: show the placeholder. */
    val placeholder: Boolean,
    val interaction: InteractionState,
    val invalid: Boolean = false,
)

/** State of a [SelectScope.SelectValue]: the selected [value], their [labels] (selection order), the joined [label] and whether the [placeholder] shows. */
@Stable
public data class SelectValueState<K : Any>(
    val value: List<K>,
    val labels: List<String>,
    val label: String,
    val placeholder: Boolean,
)

/** State of a select-all part: [checked] when every covered option is selected, [indeterminate] when some are. */
@Stable
public data class SelectSelectAllState(
    val checked: Boolean,
    val indeterminate: Boolean,
    val disabled: Boolean,
    /** The arrow keys or the pointer are on it: Enter toggles. */
    val highlighted: Boolean = false,
)

/** State of the clear part. */
@Stable
public data class SelectClearState(val disabled: Boolean)

/** Imperative API of a [Select] (ui-sdk `createSelectController`); write methods return `false` when canceled or ignored. */
@Stable
public class SelectApi<K : Any> internal constructor(private val context: SelectContext<K>) {
    /** Whether the list is open. */
    public val isOpen: Boolean get() = context.handle.open

    /** Opens or closes the list. */
    public fun setOpen(open: Boolean, reason: PopupReason = PopupReason.Imperative): Boolean =
        context.handle.setOpen(open, reason, ChangeSource.Programmatic, TRIGGER)

    /** Opens it and returns a promise of the close result (resolves once, never fails). */
    public fun open(reason: PopupReason = PopupReason.Imperative): Deferred<PopupResult> =
        context.handle.open(TRIGGER, reason = reason)

    /** Closes the list. */
    public fun close(reason: PopupReason = PopupReason.Imperative): Boolean = context.handle.close(reason = reason)

    /** Opens it when closed, closes it when open. */
    public fun toggle(reason: PopupReason = PopupReason.Imperative): Boolean = context.handle.toggle(reason)

    /** The selected values. */
    public val value: Set<K> get() = context.valueState.value.toSet()

    /** Selects [value] (ignored while disabled or read-only). */
    public fun setValue(value: Set<K>, reason: SelectReason = SelectReason.Imperative): Boolean =
        !context.off && !context.readOnly && context.valueState.change(value.toList(), reason, ChangeSource.Programmatic)

    /** Selects nothing. */
    public fun clear(reason: SelectReason = SelectReason.Imperative): Boolean = setValue(emptySet(), reason)

    /** The search text. */
    public val query: String get() = context.queryEntry.text

    /** Sets the search text. */
    public fun setQuery(query: String, reason: SelectReason = SelectReason.Imperative): Boolean {
        context.queryReason = reason
        return try {
            context.queryEntry.set(query, InputReason.Imperative)
        } finally {
            context.queryReason = null
        }
    }

    /** The highlighted option, or `null`. */
    public val highlighted: K? get() = context.picker.list.highlighted

    /** Highlights the option with [value] (`null` clears); `false` when closed or no enabled match. */
    public fun highlight(value: K?): Boolean {
        if (!context.handle.open) return false
        if (value != null && context.picker.list.options().none { it.value == value && !it.disabled }) return false
        return context.picker.list.highlight(value)
    }

    /** Moves focus to the trigger. */
    public fun focus() {
        context.handle.focusTrigger()
    }

    private companion object {
        const val TRIGGER = "trigger"
    }
}

/** Creates the controller handed to a [Select]. */
@Composable
public fun <K : Any> rememberSelectController(): Controller<SelectApi<K>> = rememberController()

@Stable
internal class SelectContext<K : Any>(
    val handle: PopupHandle,
    val valueState: ControllableState<List<K>, SelectReason>,
    val queryEntry: TextEntry,
) {
    lateinit var picker: Picker<K>
    var queryReason: SelectReason? = null
    var off: Boolean = false
    var readOnly: Boolean = false
    var required: Boolean = false
    var invalid: Boolean = false
    var multiple: Boolean = false
    var consumeOutside: Boolean = false
    var autoFocusInput: Boolean by mutableStateOf(true)
    var itemToLabel: (K) -> String = { it.toString() }
    var searchable: Boolean by mutableStateOf(false)
    val api: SelectApi<K> = SelectApi(this)

    /** The named actions for agents, which the trigger declares. */
    val actions: ActionHost = ActionHost()

    /** Whether the `PopupHost` around it hides its popups, where an agent opens and closes none, as a person does not. */
    var suppressed: Boolean = false

    fun labelOf(key: K): String = picker.option(key)?.label ?: itemToLabel(key)

    fun select(key: K, reason: SelectReason, source: ChangeSource, closeAfter: Boolean) {
        if (off || readOnly) return
        val current = valueState.value
        if (multiple) {
            valueState.change(if (key in current) current - key else current + key, reason, source)
        } else {
            valueState.change(listOf(key), reason, source)
            if (closeAfter) handle.setOpen(false, PopupReason.ItemPress, source)
        }
    }
}

/** The named actions of a [Select]; its items and state are read when one runs. */
private fun <K : Any> selectActions(gate: AgentActionGate, context: SelectContext<K>): List<AgentAction> {
    fun replace(values: List<String>): String? =
        agentReplace(context.picker, context.picker.agentOptions(), values, context.valueState.value, context.multiple) {
            context.valueState.agentRequest(it, SelectReason.Imperative)
        }
    return listOf(
        gate.booleanAction("setOpen", "open") { open ->
            val handle = context.handle
            if (handle.open != open && context.suppressed) return@booleanAction AgentRefusal.DISABLED
            if (!open && handle.staysOpen()) return@booleanAction AgentRefusal.UNAVAILABLE
            agentChange(handle.open == open) { handle.setOpen(open, PopupReason.Imperative, ChangeSource.Agent, "trigger") }
        },
        gate.action("setValue", AgentArg("item", item = true, rest = true)) { replace(it) },
        gate.action("clear") { replace(emptyList()) },
        gate.action("setQuery", agentLineArg("query")) { values ->
            val query = values.single()
            // There is a search text only while a search field is there to show it.
            if (context.suppressed) {
                AgentRefusal.DISABLED
            } else if (!context.handle.open || !context.searchable) {
                AgentRefusal.UNAVAILABLE
            } else {
                agentChange(context.queryEntry.text == query) { context.queryEntry.set(query, InputReason.Imperative) }
            }
        },
    )
}

private val selectPreset = popoverPreset.copy(name = "select", role = null)

/**
 * ui-sdk `Select`: a trigger that opens a popup listbox. Compose the parts in [content]:
 * `SelectTrigger { SelectValue() }` and `SelectContent { SelectList { option -> SelectItem(option.value) { ... } } }`.
 *
 * - **Value**: one key or none ([MultiSelect] takes several). [value] makes it controlled (`Controlled(null)` chooses
 *   nothing, see [Controlled]), else [defaultValue] seeds it; [onValueChange] reports `(key, details)` with a
 *   [SelectReason], callback first, `details.cancel()` refuses.
 * - **Items as data** ([items]: options, groups, separators) drive labels, filtering ([query] + [filter]) and the
 *   keyboard.
 * - **Keyboard**: on the closed trigger Enter/Space/ArrowDown open and typing selects the next matching option; in the
 *   list arrows, Page keys and Home/End move the highlight (focus stays on the content, the highlight is virtual),
 *   Enter/Space/Alt+ArrowUp choose, Escape closes without choosing, typing jumps to the next option (unless a `SelectInput` search is present).
 * - [emptyItems] replace [items] while the search text is empty (recent choices); labels are looked up in both.
 * - **Presentation**: [presentation] shows the list beside the trigger, as a bottom sheet (swipe down to dismiss, reason
 *   `Swipe`; modal unless [modal] says otherwise) or a sheet on small touch screens ([ListPopupState.sheet]). [modal] `true`
 *   makes the page inert while open. [consumeOutsidePress] (ui-sdk `modal="pointer"`, on unless [modal] is `False` or `TrapFocus`) keeps
 *   the outside press that closes the list from also reaching what is behind it.
 * - While the trigger's list or its search field has focus, the highlighted option's label is announced.
 * - With a `SelectInput` and no `SelectStatus`, [announcement] speaks the number of matches once typing pauses
 *   ([defaultListAnnouncement] by default; return `null` to say nothing). Opening the list says no count.
 * - [disabled] / [readOnly] / [required] follow ui-sdk; [dismissible] and [onDismissAttempt] as for every popup.
 *
 * Create it inside a `PopupHost`.
 *
 * Inside a `Form` it submits the selected key under [name] or the `Field`'s name; a reset returns to the default (reason `Reset`), a restore
 * writes saved keys back (reason `Restore`), and [required] blocks a submission while empty.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 *
 * For agents the trigger declares the named actions `setOpen(open)`, `setValue(item…)`, `clear` and `setQuery(query)`,
 * off until the app's policy lists them (`select.setValue`). They are refused while it is disabled or read-only, and
 * `setOpen(false)` when it is not [dismissible].
 * `setValue` takes keys of [items] that are not disabled, one unless in a [MultiSelect], and like `clear` it leaves a
 * disabled key of a multiple choice chosen; `setQuery` needs the open list with a `SelectInput`. Changes report
 * [SelectReason.Imperative] and `ChangeSource.Agent`.
 *
 * To keep an option from agents, mark its data: [ListOption.agentHidden] or [ListGroup.agentHidden] holds while the list
 * is closed, also if it was never opened. Such an option is not told or named, and only another single choice takes its
 * place. A mark on a `SelectItem`'s `modifier` holds only while it is composed.
 *
 * Every part that emits an element takes a `render` that draws it with an element of the app (see [PartRender]), and
 * the part scopes carry the [SelectApi] of this instance as `api`, for parts the app writes on them.
 */
@Composable
public fun <K : Any> Select(
    items: List<ListEntry<K>>,
    emptyItems: List<ListEntry<K>>? = null,
    value: Controlled<K?>? = null,
    defaultValue: K? = null,
    onValueChange: ((K?, ChangeDetails<SelectReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    query: String? = null,
    defaultQuery: String = "",
    onQueryChange: ((String, ChangeDetails<SelectReason>) -> Unit)? = null,
    filter: ListFilter<K> = containsFilter(),
    status: OptionsStatus = OptionsStatus.Idle,
    onLoadMore: (() -> Unit)? = null,
    itemToLabel: (K) -> String = { it.toString() },
    loop: Boolean = true,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    modal: OverlayModal? = null,
    consumeOutsidePress: Boolean = modal == null || modal == OverlayModal.True,
    announcement: ((ListAnnouncement) -> String?)? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<SelectApi<K>>? = null,
    name: String? = null,
    content: @Composable SelectScope<K>.() -> Unit,
) {
    SelectRoot(
        items = items,
        value = value.asKeys(),
        defaultValue = listOfNotNull(defaultValue),
        onValueChange = onValueChange.asKeysChange(),
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        multiple = false,
        query = query,
        defaultQuery = defaultQuery,
        onQueryChange = onQueryChange,
        filter = filter,
        status = status,
        onLoadMore = onLoadMore,
        itemToLabel = itemToLabel,
        loop = loop,
        disabled = disabled,
        readOnly = readOnly,
        required = required,
        invalid = invalid,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        onHighlight = onHighlight,
        controller = controller,
        emptyItems = emptyItems,
        presentation = presentation,
        modal = modal?.let { it == OverlayModal.True },
        consumeOutsidePress = consumeOutsidePress,
        announcement = announcement.orDefault(),
        name = name,
        content = content,
    )
}

/**
 * [Select] with several keys: choosing toggles the option and keeps the list open. [value] / [defaultValue] are lists
 * (controlled when [value] is non-null); [onValueChange] reports the keys. Everything else is as in [Select].
 */
@Composable
public fun <K : Any> MultiSelect(
    items: List<ListEntry<K>>,
    emptyItems: List<ListEntry<K>>? = null,
    value: Set<K>? = null,
    defaultValue: Set<K> = emptySet(),
    onValueChange: ((Set<K>, ChangeDetails<SelectReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    query: String? = null,
    defaultQuery: String = "",
    onQueryChange: ((String, ChangeDetails<SelectReason>) -> Unit)? = null,
    filter: ListFilter<K> = containsFilter(),
    status: OptionsStatus = OptionsStatus.Idle,
    onLoadMore: (() -> Unit)? = null,
    itemToLabel: (K) -> String = { it.toString() },
    loop: Boolean = true,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    modal: OverlayModal? = null,
    consumeOutsidePress: Boolean = modal == null || modal == OverlayModal.True,
    announcement: ((ListAnnouncement) -> String?)? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<SelectApi<K>>? = null,
    name: String? = null,
    content: @Composable SelectScope<K>.() -> Unit,
) {
    SelectRoot(
        items = items,
        value = value?.toList(),
        defaultValue = defaultValue.toList(),
        onValueChange = onValueChange?.let { callback -> { value, details -> callback(value.toSet(), details) } },
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        multiple = true,
        query = query,
        defaultQuery = defaultQuery,
        onQueryChange = onQueryChange,
        filter = filter,
        status = status,
        onLoadMore = onLoadMore,
        itemToLabel = itemToLabel,
        loop = loop,
        disabled = disabled,
        readOnly = readOnly,
        required = required,
        invalid = invalid,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        onHighlight = onHighlight,
        controller = controller,
        emptyItems = emptyItems,
        presentation = presentation,
        modal = modal?.let { it == OverlayModal.True },
        consumeOutsidePress = consumeOutsidePress,
        announcement = announcement.orDefault(),
        name = name,
        content = content,
    )
}

@Composable
private fun <K : Any> SelectRoot(
    items: List<ListEntry<K>>,
    value: List<K>?,
    defaultValue: List<K>,
    onValueChange: ((List<K>, ChangeDetails<SelectReason>) -> Unit)?,
    open: Boolean?,
    defaultOpen: Boolean,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)?,
    onOpenChangeComplete: ((Boolean) -> Unit)?,
    multiple: Boolean,
    query: String?,
    defaultQuery: String,
    onQueryChange: ((String, ChangeDetails<SelectReason>) -> Unit)?,
    filter: ListFilter<K>,
    status: OptionsStatus,
    onLoadMore: (() -> Unit)?,
    itemToLabel: (K) -> String,
    loop: Boolean,
    disabled: Boolean,
    readOnly: Boolean,
    required: Boolean,
    invalid: Boolean,
    dismissible: Boolean,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)?,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)?,
    controller: Controller<SelectApi<K>>?,
    emptyItems: List<ListEntry<K>>?,
    presentation: Presentation,
    modal: Boolean?,
    consumeOutsidePress: Boolean,
    announcement: (ListAnnouncement) -> String?,
    name: String?,
    content: @Composable SelectScope<K>.() -> Unit,
) {
    val off = fieldDisabled(disabled)
    val valueState = rememberControllable(value, defaultValue, onValueChange)
    valueState.editable = { !off && !readOnly }
    val handle = rememberPopup(
        selectPreset,
        onOpenChange = onOpenChange,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChangeComplete = onOpenChangeComplete,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        disabled = off || readOnly,
        modal = modal,
        presentation = presentation,
        sheetModal = true,
    )
    val holder = remember { arrayOfNulls<SelectContext<K>>(1) }
    val queryEntry = rememberObservedTextEntry(query, defaultQuery, { text, details ->
        relayQuery(
            text,
            details,
            { r -> if (r == InputReason.Imperative) holder[0]?.queryReason ?: SelectReason.Imperative else SelectReason.InputChange },
            onQueryChange,
        )
    }, key = "query")
    val context = remember(handle, valueState, queryEntry) { SelectContext(handle, valueState, queryEntry) }
    holder[0] = context
    context.off = off
    context.readOnly = readOnly
    context.required = required
    context.invalid = fieldInvalid(invalid)
    context.multiple = multiple
    context.itemToLabel = itemToLabel
    context.consumeOutside = consumeOutsidePress
    val selected = valueState.value
    context.picker = rememberPicker(
        prefix = "select",
        handle = handle,
        items = if (emptyItems != null && queryEntry.text.isEmpty()) emptyItems else items,
        lookup = if (emptyItems == null) items else items + emptyItems,
        query = queryEntry.text,
        filter = filter,
        loop = loop,
        status = status,
        inert = off || readOnly,
        selected = { selected },
        onHighlight = onHighlight,
        onLoadMore = onLoadMore,
        choose = { key, source -> context.select(key, SelectReason.ItemPress, source, closeAfter = true) },
    )
    context.picker.spaceChooses = !context.searchable
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    context.suppressed = LocalLayerHost.current?.suppressed == true
    context.actions.actions = remember(context, gate) { selectActions(gate, context) }
    controller?.AttachEffect(context.api)
    FormControlEffect(
        values = { valueState.value },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            resetTarget(valueState.isControlled, defaultValue, emptyList())?.let {
                val _ = valueState.change(if (multiple) it else it.take(1), SelectReason.Reset)
            }
        },
        onRestore = { values ->
            @Suppress("UNCHECKED_CAST")
            val keys = values.filterNotNull() as List<K>
            val _ = valueState.change(if (multiple) keys else keys.take(1), SelectReason.Restore)
        },
        focus = {
            val _ = handle.focusTrigger()
        },
    )
    val isOpen = handle.open
    LaunchedEffect(isOpen) {
        val list = context.picker.list
        if (isOpen) {
            val preferred = context.valueState.value.firstOrNull { k -> list.options().any { it.value == k && !it.disabled } }
            if (preferred != null) list.highlight(preferred) else list.moveToFirst()
        } else {
            list.highlight(null)
            if (context.queryEntry.text.isNotEmpty()) context.queryEntry.set("", InputReason.Imperative)
        }
    }
    // Typing in the search highlights the first match.
    val searched = remember { arrayOf("") }
    LaunchedEffect(queryEntry.text, isOpen) {
        val typed = searched[0] != queryEntry.text
        searched[0] = queryEntry.text
        if (isOpen && typed) context.picker.list.moveToFirst()
    }
    val scope = remember(context) { SelectScope(context) }
    val picker = context.picker
    picker.group = remember(picker) { UiGroup("select", handle, items = { picker.agentItems { it in context.valueState.value } }) }
    scope.content()
    // Counts are news about a search: a list without a SelectInput says nothing.
    picker.Announcements(announcement, counts = context.searchable)
}

/** The trigger and popup parts of a [Select]. */
@UiPartScope
public class SelectScope<K : Any> internal constructor(private val context: SelectContext<K>) {
    /** The imperative API of this select, the one its `controller` gets. */
    public val api: SelectApi<K> get() = context.api

    /** `SelectLabel`: a caption; pressing it focuses the trigger. */
    @Composable
    public fun SelectLabel(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(
            render = render,
            state = Unit,
            library = modifier,
            wiring = Modifier
                .uiSlot("select-label")
                .uiGroup(context.picker.group)
                .uiPress(enabled = !context.off, focusEnabled = false) { context.handle.focusTrigger() },
            content = content,
        )
    }

    /**
     * `SelectTrigger`: the button that opens the list (Enter, Space, ArrowDown, press); typing on the focused closed
     * trigger selects the next option starting with the typed text. Semantics: `UiRole.Combobox` on a button, expanded/collapsed.
     */
    @Composable
    public fun SelectTrigger(
        modifier: Modifier = Modifier,
        render: PartRender<SelectTriggerState>? = null,
        content: @Composable (SelectTriggerState) -> Unit,
    ) {
        val handle = context.handle
        val off = context.off
        val interaction = rememberInteractionState(disabled = off)
        val typeahead = rememberTypeahead()
        val options = context.picker.allOptions().distinctBy { it.value }
        val value = context.valueState.value
        val state = SelectTriggerState(handle.open, off, context.readOnly, context.required, value.isEmpty(), interaction.value, context.invalid)
        PartElement(
            render = render,
            state = state,
            library = modifier.agentOpens(handle),
            wiring = Modifier
                .uiSlot("select-trigger")
                .observedControl(context.valueState)
                .uiGroup(context.picker.group)
                .agentActions(context.actions.actionsFor(rank = 0))
                .uiRole(UiRole.Combobox)
                .semantics {
                    popupHasPopup = "listbox"
                    if (off) disabled()
                }
                .fieldControl(disabled = off, required = context.required, invalid = context.invalid)
                .interactionTracking(interaction, focusable = false)
                .typeaheadTarget(
                    typeahead,
                    labels = options.map { it.label },
                    currentIndex = options.indexOfFirst { it.value == value.firstOrNull() },
                    isDisabled = { options[it].disabled },
                    disabled = !(!handle.open && !context.multiple && !off && !context.readOnly),
                ) { index -> context.select(options[index].value, SelectReason.ListNavigation, ChangeSource.Keyboard, closeAfter = false) }
                .onPreviewKeyEvent { event ->
                    if (event.isKeyDown && event.key == Key.DirectionDown && !handle.open && !off && !context.readOnly) {
                        handle.setOpen(true, PopupReason.TriggerPress, ChangeSource.Keyboard, TRIGGER)
                    } else {
                        false
                    }
                }
                .popupTrigger(handle, key = TRIGGER, disabled = !(!off && !context.readOnly))
                .then(if (context.readOnly && !off) Modifier.focusable() else Modifier),
            content = { content(state) },
        )
    }

    /**
     * `SelectValue`: the selected labels, or [placeholder] while nothing is selected. With [maxLabels] the rest
     * collapses into [getMoreLabel]. [content] replaces the default text.
     */
    @Composable
    public fun SelectValue(
        modifier: Modifier = Modifier,
        placeholder: String = "",
        maxLabels: Int? = null,
        getMoreLabel: (Int) -> String = LocalScreenReaderStrings.current.moreValues,
        render: PartRender<SelectValueState<K>>? = null,
        content: (@Composable (SelectValueState<K>) -> Unit)? = null,
    ) {
        val value = context.valueState.value
        val labels = value.map { context.labelOf(it) }
        val shown = if (maxLabels != null && labels.size > maxLabels) {
            labels.take(maxLabels) + getMoreLabel(labels.size - maxLabels)
        } else {
            labels
        }
        val state = SelectValueState(value, labels, shown.joinToString(", "), value.isEmpty())
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier.uiSlot("select-value").uiGroup(context.picker.group),
            content = { if (content != null) content(state) else BasicText(if (state.placeholder) placeholder else state.label) },
        )
    }

    /** `SelectClear`: empties the selection (reason `ClearPress`) and returns focus to the trigger; hidden while empty unless [keepMounted]. */
    @Composable
    public fun SelectClear(
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        render: PartRender<SelectClearState>? = null,
        content: @Composable (SelectClearState) -> Unit,
    ) {
        val off = context.off || context.readOnly
        if (context.valueState.value.isEmpty() && !keepMounted) return
        val state = SelectClearState(off)
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("select-clear")
                .uiGroup(context.picker.group)
                .uiPress(enabled = !off) { source ->
                    context.valueState.change(emptyList(), SelectReason.ClearPress, source)
                    context.handle.focusTrigger()
                }
                .semantics { role = Role.Button },
            content = { content(state) },
        )
    }

    /**
     * `SelectValueIcon`: the icon of the selected option next to the value ([content] draws it for that value). Nothing
     * is rendered while nothing is selected, nor in a [MultiSelect].
     */
    @Composable
    public fun SelectValueIcon(
        modifier: Modifier = Modifier,
        render: PartRender<K>? = null,
        content: @Composable (K) -> Unit,
    ) {
        val value = context.valueState.value.singleOrNull() ?: return
        if (context.multiple) return
        PartElement(
            render = render,
            state = value,
            library = modifier,
            wiring = Modifier.uiSlot("select-value-icon").uiGroup(context.picker.group),
            content = { content(value) },
        )
    }

    /**
     * `SelectContent`: the popup, placed below the trigger (flipping when there is no room). Focus moves onto the
     * content (or the `SelectInput`); the highlight starts on the selected option. [content] receives the placement
     * state and builds the list inside a [SelectContentScope].
     *
     * [anchor] replaces the trigger as what it is placed against; [arrowSize] and [arrowPadding] place a `SelectArrow`;
     * [initialFocus] and [finalFocus] choose where focus goes on open and close; [keepMounted] keeps the list composed
     * (and its scroll position) while closed; [alignItemWithTrigger] overlaps the list on the trigger so the selected
     * option sits over it (mouse and keyboard only, not in a sheet); [backdrop] draws behind it (a sheet's scrim).
     */
    @Composable
    public fun SelectContent(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        anchor: PopupAnchor = PopupAnchor.Trigger,
        arrowSize: DpSize? = null,
        arrowPadding: Dp = 6.dp,
        initialFocus: PopupInitialFocus = PopupInitialFocus.Content,
        finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
        keepMounted: Boolean = false,
        alignItemWithTrigger: Boolean = false,
        backdrop: (@Composable () -> Unit)? = null,
        render: PartRender<ListPopupState>? = null,
        content: @Composable SelectContentScope<K>.(ListPopupState) -> Unit,
    ) {
        val picker = context.picker
        val scope = remember(context) { SelectContentScope(context) }
        val typeahead = rememberTypeahead()
        val options = picker.matching.options
        val highlighted = picker.list.highlighted
        context.autoFocusInput = initialFocus == PopupInitialFocus.Content || initialFocus == PopupInitialFocus.Auto
        picker.trackSelected = alignItemWithTrigger
        val aligned = if (alignItemWithTrigger) alignedAnchor(collisionPadding) else null
        val keys = picker.highlightOwner()
            .typeaheadTarget(
                typeahead,
                labels = options.map { it.label },
                currentIndex = options.indexOfFirst { it.value == highlighted },
                isDisabled = { options[it].disabled },
                disabled = context.searchable,
            ) { index -> picker.list.highlight(options[index].value, ChangeSource.Keyboard) }
            .onPreviewKeyEvent { event -> handleContentKey(event) }
            .then(picker.keyboard { context.queryEntry.state.composition != null })
            // Focus is here, so this says it is a list; Compose has no listbox role for the box itself.
            .semantics { collectionInfo = CollectionInfo(rowCount = options.size, columnCount = 1) }
        picker.Content(
            modifier = modifier,
            side = if (aligned != null) Side.Bottom else side,
            align = if (aligned != null) Align.Start else align,
            sideOffset = if (aligned != null) 0.dp else sideOffset,
            alignOffset = alignOffset,
            collisionPadding = collisionPadding,
            initialFocus = initialFocus,
            keys = keys,
            anchor = aligned ?: anchor,
            finalFocus = finalFocus,
            arrowSize = arrowSize,
            arrowPadding = arrowPadding,
            keepMounted = keepMounted,
            blockOutside = context.consumeOutside,
            backdrop = backdrop,
            render = render,
        ) { state -> scope.content(state) }
    }

    /**
     * The anchor that puts the selected option over the trigger, once both are measured. The line is kept far enough
     * from the window's edges that the content never flips; `null` for touch, sheets and without a selection.
     */
    @Composable
    private fun alignedAnchor(collisionPadding: Dp): PopupAnchor? {
        val handle = context.handle
        val host = LocalLayerHost.current ?: return null
        if (handle.presentedAsSheet || host.lastPointerKind == PointerKind.Touch || context.valueState.value.isEmpty()) return null
        val trigger = handle.triggerBoundsOf() ?: return null
        val content = handle.contentBounds ?: return null
        val item = context.picker.selectedBounds ?: return null
        val padding = with(LocalDensity.current) { collisionPadding.toPx() }
        val top = host.originInRoot.y + padding
        val bottom = host.originInRoot.y + host.size.height - padding - content.height
        val y = (trigger.center.y - (item.center.y - content.top)).coerceIn(top, maxOf(top, bottom))
        return PopupAnchor.Bounds(Rect(trigger.left, y, trigger.right, y))
    }

    private fun handleContentKey(event: androidx.compose.ui.input.key.KeyEvent): Boolean {
        if (!event.isKeyDown || context.queryEntry.state.composition != null) return false
        val picker = context.picker
        val highlighted = picker.list.highlighted
        return when {
            event.key == Key.DirectionUp && event.isAltPressed -> {
                if (highlighted != null) context.select(highlighted, SelectReason.ItemPress, ChangeSource.Keyboard, closeAfter = false)
                context.handle.setOpen(false, PopupReason.ItemPress, ChangeSource.Keyboard)
                true
            }
            event.key == Key.Spacebar && !context.searchable && highlighted != null -> {
                if (picker.option(highlighted)?.disabled != true) picker.choose(highlighted, ChangeSource.Keyboard)
                true
            }
            event.key == Key.MoveHome && !context.searchable -> {
                picker.list.moveToFirst(ChangeSource.Keyboard)
                true
            }
            event.key == Key.MoveEnd && !context.searchable -> {
                picker.list.options().lastOrNull { !it.disabled }?.let { picker.list.highlight(it.value, ChangeSource.Keyboard) }
                true
            }
            else -> false
        }
    }

    private companion object {
        const val TRIGGER = "trigger"
    }
}

/** The parts that live inside a [SelectScope.SelectContent]. */
@UiPartScope
public class SelectContentScope<K : Any> internal constructor(private val context: SelectContext<K>) {
    private val picker: Picker<K> get() = context.picker

    /** The imperative API of this select, the one its `controller` gets. */
    public val api: SelectApi<K> get() = context.api

    /**
     * `SelectInput`: a search field inside the popup (filters the options by the query, closing empties it). Focus
     * moves to it when the list opens; arrows, Enter and Escape still drive the list while typing.
     */
    @Composable
    public fun SelectInput(
        modifier: Modifier = Modifier,
        textStyle: TextStyle = TextStyle.Default,
        cursorBrush: Brush = DefaultCursor,
        render: TextPartRender? = null,
        decorationBox: @Composable (inner: @Composable () -> Unit, state: PickerInputState) -> Unit = { inner, _ -> inner() },
    ) {
        DisposableEffect(context) {
            context.searchable = true
            onDispose { context.searchable = false }
        }
        val requester = remember { FocusRequester() }
        val open = context.handle.open
        LaunchedEffect(requester, open) {
            if (!open || !context.autoFocusInput) return@LaunchedEffect
            withFrameNanos { }
            withFrameNanos { }
            try {
                requester.requestFocus()
            } catch (_: IllegalStateException) {
                // Not attached.
            }
        }
        PickerTextField(
            slot = "select-input",
            entry = context.queryEntry,
            modifier = modifier.agentOpens(context.handle),
            wiring = Modifier.focusRequester(requester),
            render = render,
            disabled = context.off,
            readOnly = false,
            required = false,
            open = context.handle.open,
            textStyle = textStyle,
            cursorBrush = cursorBrush,
            decorationBox = decorationBox,
        )
    }

    /**
     * `SelectList`: the listbox as a `LazyColumn`, so only visible options are composed and the highlighted one is scrolled
     * into view; its height follows the options up to what there is room for, so bound it, and give it a width where
     * rows differ. [item] draws an option (call [SelectItem] in it), [groupLabel] a group header and [separator] a
     * separator. [state] is its scroll state and
     * [cacheWindow] says what stays composed beyond what is visible.
     */
    @Composable
    public fun SelectList(
        modifier: Modifier = Modifier,
        state: LazyListState = rememberLazyListState(),
        cacheWindow: LazyLayoutCacheWindow = LazyListDefaults.cacheWindow(state),
        groupLabel: @Composable (String) -> Unit = { label -> SelectGroupLabel { BasicText(label) } },
        separator: @Composable () -> Unit = { SelectSeparator() },
        render: PartRender<Unit>? = null,
        item: @Composable (com.mikepenz.uisdk.core.list.ListOption<K>) -> Unit,
    ) {
        picker.OptionList(modifier, state, cacheWindow, render, groupLabel, separator, item)
    }

    /** The entries matching the search, in display order: for a list you lay out yourself. */
    public val filteredItems: List<ListEntry<K>> get() = picker.matching.entries

    /** The highlighted value, to scroll your own virtualized list to it. */
    public val highlighted: K? get() = picker.list.highlighted

    /** `SelectArrow`: points at the trigger; give `SelectContent` its `arrowSize` so it is positioned. */
    @Composable
    public fun SelectArrow(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayArrowState>? = null,
        content: @Composable (OverlayArrowState) -> Unit,
    ) {
        picker.Arrow(modifier, render, content)
    }

    /** `SelectScrollUpArrow`: shown while [state] (the list's scroll state) can scroll up; resting the pointer on it scrolls. */
    @Composable
    public fun SelectScrollUpArrow(
        state: ScrollableState,
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        if (state.canScrollBackward) ScrollArrow(state, "select-scroll-up-arrow", -1f, modifier, render, content)
    }

    /** `SelectScrollDownArrow`: shown while [state] can scroll down; resting the pointer on it scrolls. */
    @Composable
    public fun SelectScrollDownArrow(
        state: ScrollableState,
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        if (state.canScrollForward) ScrollArrow(state, "select-scroll-down-arrow", 1f, modifier, render, content)
    }

    /** `SelectItem`: the option with [value]; [content] receives its [OptionState] (selected, highlighted, disabled). */
    @Composable
    public fun SelectItem(
        value: K,
        modifier: Modifier = Modifier,
        render: PartRender<OptionState>? = null,
        content: @Composable (OptionState) -> Unit,
    ) {
        picker.Option(value, modifier, render, { it }, content)
    }

    /** `SelectItemText`: the current item's label with the matched query parts flagged in [ItemTextState.segments]. */
    @Composable
    public fun SelectItemText(
        modifier: Modifier = Modifier,
        render: PartRender<ItemTextState>? = null,
        content: @Composable (ItemTextState) -> Unit = { BasicText(it.text) },
    ) {
        picker.ItemText(modifier, render, content)
    }

    /** `SelectItemIndicator`: rendered only while the current item is selected (always with [keepMounted]). */
    @Composable
    public fun SelectItemIndicator(
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit = {},
    ) {
        picker.ItemIndicator(modifier, keepMounted, render, content)
    }

    /** `SelectItemIcon`: decorative icon slot of an item. */
    @Composable
    public fun SelectItemIcon(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("select-item-icon"), content = content)
    }

    /** `SelectGroupLabel`: the header text of a group. */
    @Composable
    public fun SelectGroupLabel(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("select-group-label"), content = content)
    }

    /** `SelectSeparator`: a divider between options or groups. */
    @Composable
    public fun SelectSeparator(modifier: Modifier = Modifier, render: PartRender<Unit>? = null) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("select-separator"), content = {})
    }

    /** `SelectEmpty`: shown only while no option matches. */
    @Composable
    public fun SelectEmpty(
        modifier: Modifier = Modifier,
        render: PartRender<EmptyState>? = null,
        content: @Composable (EmptyState) -> Unit,
    ) {
        picker.Empty(modifier, render, content)
    }

    /** `SelectStatus`: a polite live region reporting loading state and the number of matches. */
    @Composable
    public fun SelectStatus(
        modifier: Modifier = Modifier,
        render: PartRender<StatusState>? = null,
        content: @Composable (StatusState) -> Unit,
    ) {
        picker.Status(modifier, render, content)
    }

    /**
     * `SelectSelectAll`: (multiple) toggles every matching enabled option (reason `SelectAll`). The arrow keys reach it
     * before the first option (ArrowUp from there, or past the last one when the list loops) and Enter toggles it.
     */
    @Composable
    public fun SelectSelectAll(
        modifier: Modifier = Modifier,
        render: PartRender<SelectSelectAllState>? = null,
        content: @Composable (SelectSelectAllState) -> Unit,
    ) {
        val coverable = picker.list.options().filter { !it.disabled }.map { it.value }
        val current = context.valueState.value
        val checked = coverable.isNotEmpty() && coverable.all { it in current }
        val some = coverable.any { it in current }
        val off = context.off || context.readOnly || !context.multiple || coverable.isEmpty()
        val state = SelectSelectAllState(checked, some && !checked, off, picker.onSelectAll)
        val toggle = { source: ChangeSource ->
            val next = if (checked) current.filter { it !in coverable } else current + coverable.filter { it !in current }
            val _ = context.valueState.change(next, SelectReason.SelectAll, source)
        }
        val highlight = picker.selectAllPart(!off) { toggle(ChangeSource.Keyboard) }
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("select-select-all")
                .agentPressConfirm {
                    val now = context.valueState.value
                    picker.confirmReasons(if (checked) coverable.filter { it in now } else coverable.filter { it !in now })
                }
                .then(highlight)
                .uiPress(enabled = !off, focusEnabled = false, onPress = toggle)
                .semantics { role = Role.Checkbox },
            content = { content(state) },
        )
    }
}

private val SCROLL_ARROW_SPEED = 320.dp

/** Scrolls [state] in [direction] while the pointer rests (mouse) or presses (touch) on it. */
@Composable
private fun ScrollArrow(
    state: ScrollableState,
    slot: String,
    direction: Float,
    modifier: Modifier,
    render: PartRender<Unit>?,
    content: @Composable () -> Unit,
) {
    var active by remember { mutableStateOf(false) }
    val speed = with(LocalDensity.current) { SCROLL_ARROW_SPEED.toPx() }
    LaunchedEffect(active, state) {
        if (!active) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            state.scrollBy(direction * speed * (now - last) / 1_000_000_000f)
            last = now
        }
    }
    PartElement(
        render = render,
        state = Unit,
        library = modifier,
        wiring = Modifier.uiSlot(slot).pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val mouse = event.changes.all { it.type == PointerType.Mouse }
                    when (event.type) {
                        PointerEventType.Enter -> if (mouse) active = true
                        PointerEventType.Exit -> active = false
                        PointerEventType.Press -> active = true
                        PointerEventType.Release -> if (!mouse) active = false
                    }
                }
            }
        },
        content = content,
    )
}
