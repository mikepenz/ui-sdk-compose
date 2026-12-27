package com.mikepenz.uisdk.components.combobox

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeMeasureScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiGroup
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentAnswer
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.asKeys
import com.mikepenz.uisdk.components.common.asKeysChange
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiGroup
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.field.invalidSemantics
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.components.input.InputReason
import com.mikepenz.uisdk.components.input.TextEntry
import com.mikepenz.uisdk.components.input.agentLineArg
import com.mikepenz.uisdk.components.input.rememberObservedTextEntry
import com.mikepenz.uisdk.components.listpopup.ActionHost
import com.mikepenz.uisdk.components.listpopup.Announcements
import com.mikepenz.uisdk.components.listpopup.Arrow
import com.mikepenz.uisdk.components.listpopup.AsyncOptions
import com.mikepenz.uisdk.components.listpopup.AutoHighlight
import com.mikepenz.uisdk.components.listpopup.Content
import com.mikepenz.uisdk.components.listpopup.DefaultCursor
import com.mikepenz.uisdk.components.listpopup.Empty
import com.mikepenz.uisdk.components.listpopup.EmptyState
import com.mikepenz.uisdk.components.listpopup.HostedAnnouncementRegion
import com.mikepenz.uisdk.components.listpopup.InputSpec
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
import com.mikepenz.uisdk.components.listpopup.SheetInputMove
import com.mikepenz.uisdk.components.listpopup.Status
import com.mikepenz.uisdk.components.listpopup.StatusState
import com.mikepenz.uisdk.components.listpopup.activeDescendant
import com.mikepenz.uisdk.components.listpopup.agentReplace
import com.mikepenz.uisdk.components.listpopup.highlightOwner
import com.mikepenz.uisdk.components.listpopup.keyboard
import com.mikepenz.uisdk.components.listpopup.orDefault
import com.mikepenz.uisdk.components.listpopup.relayQuery
import com.mikepenz.uisdk.components.listpopup.rememberPicker
import com.mikepenz.uisdk.components.listpopup.selectAllPart
import com.mikepenz.uisdk.components.listpopup.withDisabled
import com.mikepenz.uisdk.components.overlay.OverlayArrowState
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.staysOpen
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.popupAnchor
import com.mikepenz.uisdk.compose.popup.popupHasPopup
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.compose.semantics.agentPressConfirm
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeResult
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListFilter
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListHighlightDetails
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListSeparator
import com.mikepenz.uisdk.core.list.containsFilter
import com.mikepenz.uisdk.core.list.noFilter
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.PopupResult
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Why the value or query of a [Combobox] changed (ui-sdk combobox reasons). */
public enum class ComboboxReason {
    /** An option was chosen by press or Enter. */
    ItemPress,

    /** Typing, pasting or deleting text; also leaving the input with text that was committed or discarded. */
    InputChange,

    /** The clear part was pressed. */
    ClearPress,

    /** A chip's remove part was pressed, or Backspace/Delete removed a chip. */
    RemovePress,

    /** Escape closed the list and restored the selection (or its label). */
    EscapeKey,

    /** The select-all part toggled every matching option. */
    SelectAll,

    /** A form reset restored the default value. */
    Reset,

    /** A form restore wrote a saved selection back (ui-sdk `restore`); value changes only. */
    Restore,

    /** The controller (or code) changed it. */
    Imperative,
}

/** State of a combobox trigger/clear part: `data-open`, flags and interaction. */
@Stable
public data class ComboboxTriggerState(
    val open: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val interaction: InteractionState,
    val invalid: Boolean = false,
)

/** State of a [ComboboxScope.ComboboxChip]: its [value], the display [label] and whether it can be removed ([disabled] is false). */
@Stable
public data class ComboboxChipState<K : Any>(val value: K, val label: String, val disabled: Boolean)

/** State of [ComboboxScope.ComboboxValue]. */
@Stable
public data class ComboboxValueState<K : Any>(val value: List<K>, val labels: List<String>, val label: String)

/** State of a select-all part. */
@Stable
public data class ComboboxSelectAllState(
    val checked: Boolean,
    val indeterminate: Boolean,
    val disabled: Boolean,
    /** The arrow keys or the pointer are on it: Enter toggles. */
    val highlighted: Boolean = false,
)

/** State of [ComboboxScope.ComboboxChipsOverflow]: how many chips did not fit ([count]) and their [labels]. */
@Stable
public data class ComboboxOverflowState(val count: Int, val labels: List<String>)

/** State of a `ComboboxCreate` row: the [query] it would create, its highlight, whether creation is [pending] and the last [error]. */
@Stable
public data class ComboboxCreateState(val query: String, val highlighted: Boolean, val pending: Boolean, val error: Throwable?)

/** What the composed `ComboboxCreate` part registered. */
internal class CreateSpec<K : Any>(val value: K, val minLength: Int, val onCreate: suspend (String) -> Unit)

/** Imperative API of a [Combobox] (ui-sdk `createComboboxController`); write methods return `false` when canceled or ignored. */
@Stable
public class ComboboxApi<K : Any> internal constructor(private val context: ComboboxContext<K>) {
    /** Whether the list is open. */
    public val isOpen: Boolean get() = context.handle.open

    /** Opens or closes the list. */
    public fun setOpen(open: Boolean, reason: PopupReason = PopupReason.Imperative): Boolean =
        context.handle.setOpen(open, reason, ChangeSource.Programmatic, INPUT)

    /** Opens it and returns a promise of the close result (resolves once, never fails). */
    public fun open(reason: PopupReason = PopupReason.Imperative): Deferred<PopupResult> =
        context.handle.open(INPUT, reason = reason)

    /** Closes the list. */
    public fun close(reason: PopupReason = PopupReason.Imperative): Boolean = context.handle.close(reason = reason)

    /** Opens it when closed, closes it when open. */
    public fun toggle(reason: PopupReason = PopupReason.Imperative): Boolean = setOpen(!context.handle.open, reason)

    /** The selected values. */
    public val value: Set<K> get() = context.valueState.value.toSet()

    /** Selects [value] as a user would (ignored while disabled or read-only). */
    public fun setValue(value: Set<K>, reason: ComboboxReason = ComboboxReason.Imperative): Boolean =
        context.canEdit() && context.valueState.change(value.toList(), reason, ChangeSource.Programmatic)

    /** Selects nothing and empties the input. */
    public fun clear(reason: ComboboxReason = ComboboxReason.Imperative): Boolean {
        if (!context.canEdit()) return false
        val changed = context.valueState.change(emptyList(), reason, ChangeSource.Programmatic)
        context.writeQuery("", reason)
        return changed
    }

    /** The input text. */
    public val query: String get() = context.queryEntry.text

    /** Sets the input text. */
    public fun setQuery(query: String, reason: ComboboxReason = ComboboxReason.Imperative): Boolean {
        context.hooks.override = reason
        return try {
            context.queryEntry.set(query, InputReason.Imperative)
        } finally {
            context.hooks.override = null
        }
    }

    /** The highlighted option's value. */
    public val highlighted: K? get() = context.picker.list.highlighted

    /** Highlights the option with [value] (`null` clears); `false` when closed or no enabled match. */
    public fun highlight(value: K?): Boolean {
        if (!context.handle.open) return false
        if (value != null && context.picker.list.options().none { it.value == value && !it.disabled }) return false
        return context.picker.list.highlight(value)
    }

    /** Moves focus to the input. */
    public fun focus() {
        context.focusInput()
    }

    private companion object {
        const val INPUT = "input"
    }
}

/** Creates the controller handed to a [Combobox]. */
@Composable
public fun <K : Any> rememberComboboxController(): Controller<ComboboxApi<K>> = rememberController()

/** Holds what the query callback needs before the context exists. */
@Stable
internal class QueryHooks {
    var override: ComboboxReason? = null
    var onTyped: (String) -> Unit = {}
}

@Stable
internal class ComboboxContext<K : Any>(
    val handle: PopupHandle,
    val valueState: ControllableState<List<K>, ComboboxReason>,
    val queryEntry: TextEntry,
    val hooks: QueryHooks,
) {
    lateinit var picker: Picker<K>
    var off: Boolean = false
    var readOnly: Boolean = false
    var required: Boolean = false
    var invalid: Boolean = false
    var multiple: Boolean = false
    var keepQuery: Boolean = false
    var maxSelected: Int? = null
    var customValue: ((String) -> K)? = null
    var itemToLabel: (K) -> String = { it.toString() }
    var autoHighlight: AutoHighlight = AutoHighlight.Off
    var typed: Boolean by mutableStateOf(false)
    var hasChips: Boolean by mutableStateOf(false)
    var syncReason: ComboboxReason = ComboboxReason.Imperative
    var blockOutside: Boolean by mutableStateOf(false)
    var sheetCapable: Boolean by mutableStateOf(false)
    var restoreTo: List<K>? = null

    /** The page's `ComboboxInput`, which a sheet draws in its header. */
    val input = SheetInputMove(handle)
    val chipRequesters = HashMap<K, FocusRequester>()
    var hiddenChips: Set<K> by mutableStateOf(emptySet())
    var removedLabel: String? by mutableStateOf(null)
    var create: CreateSpec<K>? by mutableStateOf(null)
    var createPending: Boolean by mutableStateOf(false)
    var createError: Throwable? by mutableStateOf(null)
    lateinit var scope: CoroutineScope
    val api: ComboboxApi<K> = ComboboxApi(this)

    /** The named actions for agents, declared by one part: see [ActionHost]. */
    val actions: ActionHost = ActionHost()

    /** Whether the `PopupHost` around it hides its popups, where an agent opens and closes none, as a person does not. */
    var suppressed: Boolean = false

    /** The options of the data and whether each is disabled, without the create row and the limit of [maxSelected]. */
    var agentOptions: () -> List<Pair<K, Boolean>> = { emptyList() }

    /** Runs the app's creation for the typed text; the handler adds and selects the new option itself. */
    private fun runCreate(spec: CreateSpec<K>) {
        if (createPending) return
        val text = queryEntry.text.trim()
        val before = valueState.value
        createError = null
        createPending = true
        scope.launch {
            try {
                spec.onCreate(text)
                // A controlled owner's new value arrives with the next composition.
                withFrameNanos { }
                if (valueState.value != before) afterCreate()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                createError = e
            } finally {
                createPending = false
            }
        }
    }

    private fun afterCreate() {
        typed = false
        if (multiple) {
            if (!keepQuery) writeQuery("", ComboboxReason.ItemPress)
        } else {
            restoreTo = null
            syncReason = ComboboxReason.ItemPress
            handle.setOpen(false, PopupReason.ItemPress, ChangeSource.Programmatic)
        }
    }

    fun canEdit(): Boolean = !off && !readOnly

    fun labelOf(key: K): String = picker.option(key)?.label ?: itemToLabel(key)

    /** A form reset: the default selection, and the input back to its label (or [query] with several values). */
    fun resetValue(keys: List<K>, query: String) {
        restoreTo = null
        syncReason = ComboboxReason.Reset
        val _ = valueState.change(keys, ComboboxReason.Reset)
        typed = false
        if (multiple) writeQuery(query, ComboboxReason.Reset)
    }

    /** A form restore of a saved selection. */
    fun restoreValue(keys: List<K>) {
        restoreTo = null
        // The label that follows is a query change, which ui-sdk has no `restore` for.
        syncReason = ComboboxReason.Imperative
        val _ = valueState.change(keys, ComboboxReason.Restore)
        typed = false
    }

    fun focusInput() {
        input.focus()
    }

    fun writeQuery(text: String, reason: ComboboxReason) {
        if (queryEntry.text == text) return
        hooks.override = reason
        try {
            queryEntry.set(text, InputReason.Imperative)
        } finally {
            hooks.override = null
        }
    }

    fun open(reason: PopupReason, source: ChangeSource): Boolean {
        if (!canEdit()) return false
        input.opening(source)
        return handle.setOpen(true, reason, source, if (input.hasPageInput) "input" else "trigger")
    }

    fun choose(key: K, source: ChangeSource) {
        if (!canEdit()) return
        create?.takeIf { it.value == key }?.let {
            runCreate(it)
            return
        }
        val current = valueState.value
        if (multiple) {
            valueState.change(if (key in current) current - key else current + key, ComboboxReason.ItemPress, source)
            typed = false
            if (!keepQuery) writeQuery("", ComboboxReason.ItemPress)
        } else {
            valueState.change(listOf(key), ComboboxReason.ItemPress, source)
            restoreTo = null
            typed = false
            syncReason = ComboboxReason.ItemPress
            writeQuery(labelOf(key), ComboboxReason.ItemPress)
            handle.setOpen(false, PopupReason.ItemPress, source)
        }
    }

    fun remove(key: K, reason: ComboboxReason, source: ChangeSource) {
        if (!canEdit()) return
        val label = labelOf(key)
        if (valueState.change(valueState.value - key, reason, source)) removedLabel = label
    }

    /** Commits typed text as a custom value when [customValue] allows it and no option has that label. */
    fun commitCustom(source: ChangeSource): Boolean {
        val make = customValue ?: return false
        val text = queryEntry.text.trim()
        if (text.isEmpty() || multiple || !canEdit()) return false
        val existing = picker.allOptions().firstOrNull { it.label.equals(text, ignoreCase = true) }
        val key = existing?.value ?: make(text)
        valueState.change(listOf(key), ComboboxReason.InputChange, source)
        typed = false
        handle.setOpen(false, PopupReason.ItemPress, source)
        return true
    }

    fun onClosed(reason: PopupReason?) {
        typed = false
        if (multiple) {
            if (!keepQuery) writeQuery("", ComboboxReason.InputChange)
            return
        }
        val escaped = reason == PopupReason.EscapeKey || reason == PopupReason.Back
        if (escaped && valueState.value.isEmpty() && restoreTo != null) {
            valueState.change(restoreTo.orEmpty(), ComboboxReason.EscapeKey, ChangeSource.Keyboard)
        } else if (reason != PopupReason.ItemPress && customValue != null && queryEntry.text.isNotBlank() && valueState.value.isEmpty()) {
            commitCustom(ChangeSource.Keyboard)
        }
        restoreTo = null
        syncReason = if (escaped) ComboboxReason.EscapeKey else ComboboxReason.InputChange
    }

    fun selectedLabelText(): String = valueState.value.firstOrNull()?.let { labelOf(it) }.orEmpty()
}

/** Where a [Combobox]'s named actions are declared, best first: the header input of its sheet, its trigger, its input. */
private const val SHEET_INPUT_RANK = 0
private const val TRIGGER_RANK = 1
private const val INPUT_RANK = 2

/** The named actions of a [Combobox]; its items and state are read when one runs. */
private fun <K : Any> comboboxActions(gate: AgentActionGate, context: ComboboxContext<K>): List<AgentAction> {
    fun replace(values: List<String>, then: () -> String?): String? =
        agentReplace(context.picker, context.agentOptions(), values, context.valueState.value, context.multiple) { keys ->
            val max = context.maxSelected.takeIf { context.multiple }
            if (max != null && keys.size > max) return@agentReplace AgentRefusal.OUT_OF_RANGE
            val result = context.valueState.request(keys, ComboboxReason.Imperative, ChangeSource.Agent)
            if (result != ChangeResult.Requested) return@agentReplace result.agentAnswer()
            // As after a person's choice: nothing is typed any more, so the input shows the new selection.
            context.typed = false
            context.restoreTo = null
            context.syncReason = ComboboxReason.Imperative
            then()
        }
    return listOf(
        gate.booleanAction("setOpen", "open") { open ->
            val handle = context.handle
            if (handle.open != open && context.suppressed) return@booleanAction AgentRefusal.DISABLED
            if (!open && handle.staysOpen()) return@booleanAction AgentRefusal.UNAVAILABLE
            agentChange(handle.open == open) {
                if (open) {
                    context.open(PopupReason.Imperative, ChangeSource.Agent)
                } else {
                    handle.setOpen(false, PopupReason.Imperative, ChangeSource.Agent, "input")
                }
            }
        },
        gate.action("setValue", AgentArg("item", item = true, rest = true)) { values -> replace(values) { null } },
        gate.action("clear") {
            val before = context.valueState.value
            replace(emptyList()) { null } ?: run {
                // With nothing chosen there is still the typed text to empty.
                context.typed = false
                context.restoreTo = null
                context.writeQuery("", ComboboxReason.Imperative)
                // Refused only if nothing at all came of it.
                if (context.queryEntry.text.isEmpty() || context.valueState.value != before) null else AgentRefusal.CANCELED
            }
        },
        gate.action("setQuery", agentLineArg("query")) { values ->
            val query = values.single()
            when {
                context.suppressed -> AgentRefusal.DISABLED
                // There is a search text only while an input is there to show it.
                !context.actions.has(SHEET_INPUT_RANK, INPUT_RANK) -> AgentRefusal.UNAVAILABLE
                context.queryEntry.text != query && !context.queryEntry.set(query, InputReason.Imperative) -> AgentRefusal.CANCELED
                else -> {
                    // Searched as if typed: the list filters by it and opens.
                    context.typed = true
                    if (!context.handle.open) {
                        val _ = context.open(PopupReason.Imperative, ChangeSource.Agent)
                    }
                    null
                }
            }
        },
    )
}

private val inputPreset = popoverPreset.copy(
    name = "combobox",
    role = null,
    opensOnPress = false,
    movesFocusIn = false,
    restoresFocus = false,
    closesOnTriggerPress = false,
)

/**
 * ui-sdk `Combobox`: an input with a popup list whose value is a chosen *option* (the typed text is only a query).
 * Focus stays in the input; the highlight is virtual (`PickerSemantics.ActiveDescendant` on the input names it).
 *
 * - **Value**: one key or none ([MultiCombobox] takes several). [value] makes it controlled (`Controlled(null)` chooses
 *   nothing, see [Controlled]), else [defaultValue] seeds it. [onValueChange]/[onQueryChange] report with a
 *   [ComboboxReason], callback first, `details.cancel()` refuses.
 * - **Query**: [query]/[defaultQuery] (default: the selected option's label). The list filters by the text typed since it
 *   opened ([filter]); choosing, closing and Escape put the selection's label back. In single mode deleting all text
 *   clears the value; Escape right after restores it.
 * - **Keys** (in the input): typing filters and opens; ArrowDown/ArrowUp open and move; Enter chooses the highlight
 *   (with nothing highlighted, [allowCustomValue] commits the text); Escape closes.
 * - [autoHighlight] picks the automatic highlight.
 * - [allowCustomValue] turns unmatched text into the value on Enter or when the list closes. A
 *   `ComboboxCreate` part instead adds a "create what I typed" row that runs your own creation.
 * - [emptyItems] replace [items] while the search is empty (recent choices); labels are looked up in both.
 * - **Presentation**: [presentation] shows the list at the input, as a bottom sheet (swipe down to dismiss, reason
 *   `Swipe`) or a sheet on small touch screens ([ListPopupState.sheet]). In a sheet the `ComboboxInput` moves into the
 *   sheet's header by itself, above the content, with its modifier, text style and decoration (slot
 *   `combobox-sheet-input`; still one query). The one left in the page keeps its place on screen and is hidden from
 *   assistive technology meanwhile. A mouse or keyboard opening keeps focus in the input as it moves; a touch opening
 *   leaves the keyboard closed until the header input is tapped. The page is never made inert (the input must stay
 *   usable): with [modal] `True`, and in a sheet unless [modal] is `False` or `TrapFocus`, a press outside only closes the list and does
 *   not reach what is behind it.
 * - While the input has focus, the highlighted option's label is announced.
 * - [announcement] speaks match counts once typing pauses, while no `ComboboxStatus` is composed, and removed chips at
 *   once ([defaultListAnnouncement] by default; return `null` to say nothing). Opening the list says no count; [pendingAnnouncement] is spoken once a
 *   `ComboboxCreate` has been pending for a second (`""` says nothing).
 *
 * Inside a `Form` it submits one entry per selected key (typed text that is no option is not submitted) under [name] or the `Field`'s name; a reset returns to the default (reason `Reset`), a restore
 * writes saved keys back (reason `Restore`), and [required] blocks a submission while empty.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 *
 * For agents the trigger, else the input, declares the named actions `setOpen(open)`, `setValue(item…)`, `clear` and
 * `setQuery(query)`, off until the app's policy lists them (`combobox.setValue`). They are refused while it is disabled
 * or read-only, and `setOpen(false)` when it is not [dismissible]. `setValue` takes keys of [items] and [emptyItems] that are not disabled, one unless in a [MultiCombobox] and no
 * more than its `maxSelected`, and like `clear` it leaves a disabled key of a multiple choice chosen; `setQuery` searches as
 * typing does, without emptying the value. Changes report [ComboboxReason.Imperative] and `ChangeSource.Agent`.
 *
 * To keep an option from agents, mark its data ([ListOption.agentHidden], [ListGroup.agentHidden]): it holds while the
 * list is closed, and the input's text is not told while it names the option. The mark is read from [items] and
 * [emptyItems], so keep a chosen option in them when you load options as the user types.
 *
 * Every part that emits an element takes a `render` that draws it with an element of the app (see [PartRender]), and
 * the part scopes carry the [ComboboxApi] of this instance as `api`, for parts the app writes on them.
 */
@Composable
public fun <K : Any> Combobox(
    items: List<ListEntry<K>>,
    emptyItems: List<ListEntry<K>>? = null,
    value: Controlled<K?>? = null,
    defaultValue: K? = null,
    onValueChange: ((K?, ChangeDetails<ComboboxReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    query: String? = null,
    defaultQuery: String? = null,
    onQueryChange: ((String, ChangeDetails<ComboboxReason>) -> Unit)? = null,
    filter: ListFilter<K> = containsFilter(),
    autoHighlight: AutoHighlight = AutoHighlight.Off,
    allowCustomValue: ((String) -> K)? = null,
    loop: Boolean = true,
    status: OptionsStatus = OptionsStatus.Idle,
    onLoadMore: (() -> Unit)? = null,
    itemToLabel: (K) -> String = { it.toString() },
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    modal: OverlayModal? = null,
    consumeOutsidePress: Boolean = modal == OverlayModal.True,
    announcement: ((ListAnnouncement) -> String?)? = null,
    pendingAnnouncement: String? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<ComboboxApi<K>>? = null,
    name: String? = null,
    content: @Composable ComboboxScope<K>.() -> Unit,
) {
    ComboboxRoot(
        items = items,
        value = value.asKeys(),
        defaultValue = listOfNotNull(defaultValue),
        onValueChange = onValueChange.asKeysChange(),
        query = query,
        defaultQuery = defaultQuery,
        onQueryChange = onQueryChange,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        filter = filter,
        autoHighlight = autoHighlight,
        allowCustomValue = allowCustomValue,
        multiple = false,
        maxSelected = null,
        keepQuery = false,
        loop = loop,
        status = status,
        onLoadMore = onLoadMore,
        itemToLabel = itemToLabel,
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
        pendingAnnouncement = pendingAnnouncement ?: LocalScreenReaderStrings.current.loading,
        name = name,
        content = content,
    )
}

/**
 * [Combobox] over options loaded on demand: [options] is searched with the typed text while the list is open, pages as the
 * highlight reaches its end, reports loading and errors through `status` (the cause is [AsyncOptions.error]) and keeps
 * the labels of the selection. Everything else is as on the overload that takes `items`.
 */
@Composable
public fun <K : Any> Combobox(
    options: AsyncOptions<K>,
    emptyItems: List<ListEntry<K>>? = null,
    value: Controlled<K?>? = null,
    defaultValue: K? = null,
    onValueChange: ((K?, ChangeDetails<ComboboxReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    query: String? = null,
    defaultQuery: String? = null,
    onQueryChange: ((String, ChangeDetails<ComboboxReason>) -> Unit)? = null,
    autoHighlight: AutoHighlight = AutoHighlight.Off,
    allowCustomValue: ((String) -> K)? = null,
    loop: Boolean = true,
    itemToLabel: (K) -> String = { options.labelOf(it) ?: it.toString() },
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    modal: OverlayModal? = null,
    consumeOutsidePress: Boolean = modal == OverlayModal.True,
    announcement: ((ListAnnouncement) -> String?)? = null,
    pendingAnnouncement: String? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<ComboboxApi<K>>? = null,
    name: String? = null,
    content: @Composable ComboboxScope<K>.() -> Unit,
) {
    ComboboxRoot(
        items = options.items,
        value = value.asKeys(),
        defaultValue = listOfNotNull(defaultValue),
        onValueChange = onValueChange.asKeysChange(),
        query = query,
        defaultQuery = defaultQuery,
        onQueryChange = onQueryChange,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        filter = noFilter(),
        autoHighlight = autoHighlight,
        allowCustomValue = allowCustomValue,
        multiple = false,
        maxSelected = null,
        keepQuery = false,
        loop = loop,
        status = options.status,
        onLoadMore = options::loadMore,
        itemToLabel = itemToLabel,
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
        pendingAnnouncement = pendingAnnouncement ?: LocalScreenReaderStrings.current.loading,
        name = name,
        content = content,
        onSearch = options::setQuery,
    )
}

/**
 * [Combobox] with several keys: the list stays open and the input empties after each choice (unless [keepQuery]),
 * [maxSelected] disables unselected options once reached, Backspace on an empty input removes the last chip and
 * ArrowLeft/Right move between chips. [value] / [defaultValue] are lists (controlled when [value] is non-null).
 * Everything else is as in [Combobox].
 */
@Composable
public fun <K : Any> MultiCombobox(
    items: List<ListEntry<K>>,
    emptyItems: List<ListEntry<K>>? = null,
    value: Set<K>? = null,
    defaultValue: Set<K> = emptySet(),
    onValueChange: ((Set<K>, ChangeDetails<ComboboxReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    query: String? = null,
    defaultQuery: String? = null,
    onQueryChange: ((String, ChangeDetails<ComboboxReason>) -> Unit)? = null,
    filter: ListFilter<K> = containsFilter(),
    autoHighlight: AutoHighlight = AutoHighlight.Off,
    maxSelected: Int? = null,
    keepQuery: Boolean = false,
    loop: Boolean = true,
    status: OptionsStatus = OptionsStatus.Idle,
    onLoadMore: (() -> Unit)? = null,
    itemToLabel: (K) -> String = { it.toString() },
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    modal: OverlayModal? = null,
    consumeOutsidePress: Boolean = modal == OverlayModal.True,
    announcement: ((ListAnnouncement) -> String?)? = null,
    pendingAnnouncement: String? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<ComboboxApi<K>>? = null,
    name: String? = null,
    content: @Composable ComboboxScope<K>.() -> Unit,
) {
    ComboboxRoot(
        items = items,
        value = value?.toList(),
        defaultValue = defaultValue.toList(),
        onValueChange = onValueChange?.let { callback -> { value, details -> callback(value.toSet(), details) } },
        query = query,
        defaultQuery = defaultQuery,
        onQueryChange = onQueryChange,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        filter = filter,
        autoHighlight = autoHighlight,
        allowCustomValue = null,
        multiple = true,
        maxSelected = maxSelected,
        keepQuery = keepQuery,
        loop = loop,
        status = status,
        onLoadMore = onLoadMore,
        itemToLabel = itemToLabel,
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
        pendingAnnouncement = pendingAnnouncement ?: LocalScreenReaderStrings.current.loading,
        name = name,
        content = content,
    )
}

/**
 * [MultiCombobox] over options loaded on demand: [options] is searched with the typed text while the list is open, pages as the
 * highlight reaches its end, reports loading and errors through `status` (the cause is [AsyncOptions.error]) and keeps
 * the labels of the selection. Everything else is as on the overload that takes `items`.
 */
@Composable
public fun <K : Any> MultiCombobox(
    options: AsyncOptions<K>,
    emptyItems: List<ListEntry<K>>? = null,
    value: Set<K>? = null,
    defaultValue: Set<K> = emptySet(),
    onValueChange: ((Set<K>, ChangeDetails<ComboboxReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    query: String? = null,
    defaultQuery: String? = null,
    onQueryChange: ((String, ChangeDetails<ComboboxReason>) -> Unit)? = null,
    autoHighlight: AutoHighlight = AutoHighlight.Off,
    maxSelected: Int? = null,
    keepQuery: Boolean = false,
    loop: Boolean = true,
    itemToLabel: (K) -> String = { options.labelOf(it) ?: it.toString() },
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    modal: OverlayModal? = null,
    consumeOutsidePress: Boolean = modal == OverlayModal.True,
    announcement: ((ListAnnouncement) -> String?)? = null,
    pendingAnnouncement: String? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<ComboboxApi<K>>? = null,
    name: String? = null,
    content: @Composable ComboboxScope<K>.() -> Unit,
) {
    ComboboxRoot(
        items = options.items,
        value = value?.toList(),
        defaultValue = defaultValue.toList(),
        onValueChange = onValueChange?.let { callback -> { value, details -> callback(value.toSet(), details) } },
        query = query,
        defaultQuery = defaultQuery,
        onQueryChange = onQueryChange,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        filter = noFilter(),
        autoHighlight = autoHighlight,
        allowCustomValue = null,
        multiple = true,
        maxSelected = maxSelected,
        keepQuery = keepQuery,
        loop = loop,
        status = options.status,
        onLoadMore = options::loadMore,
        itemToLabel = itemToLabel,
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
        pendingAnnouncement = pendingAnnouncement ?: LocalScreenReaderStrings.current.loading,
        name = name,
        content = content,
        onSearch = options::setQuery,
    )
}

@Composable
private fun <K : Any> ComboboxRoot(
    items: List<ListEntry<K>>,
    value: List<K>?,
    defaultValue: List<K>,
    onValueChange: ((List<K>, ChangeDetails<ComboboxReason>) -> Unit)?,
    query: String?,
    defaultQuery: String?,
    onQueryChange: ((String, ChangeDetails<ComboboxReason>) -> Unit)?,
    open: Boolean?,
    defaultOpen: Boolean,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)?,
    onOpenChangeComplete: ((Boolean) -> Unit)?,
    filter: ListFilter<K>,
    autoHighlight: AutoHighlight,
    allowCustomValue: ((String) -> K)?,
    multiple: Boolean,
    maxSelected: Int?,
    keepQuery: Boolean,
    loop: Boolean,
    status: OptionsStatus,
    onLoadMore: (() -> Unit)?,
    itemToLabel: (K) -> String,
    disabled: Boolean,
    readOnly: Boolean,
    required: Boolean,
    invalid: Boolean,
    dismissible: Boolean,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)?,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)?,
    controller: Controller<ComboboxApi<K>>?,
    emptyItems: List<ListEntry<K>>?,
    presentation: Presentation,
    modal: Boolean?,
    consumeOutsidePress: Boolean,
    announcement: (ListAnnouncement) -> String?,
    pendingAnnouncement: String,
    name: String?,
    content: @Composable ComboboxScope<K>.() -> Unit,
    onSearch: ((String) -> Unit)? = null,
) {
    val off = fieldDisabled(disabled)
    val valueState = rememberControllable(value, defaultValue, onValueChange)
    valueState.editable = { !off && !readOnly }
    val handle = rememberPopup(
        inputPreset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        disabled = off || readOnly,
        presentation = presentation,
    )
    val hooks = remember { QueryHooks() }
    val initialLabel = remember {
        defaultValue.firstOrNull()?.let { k ->
            (items + emptyItems.orEmpty()).flatMap { e -> if (e is ListOption<K>) listOf(e) else if (e is ListGroup<K>) e.items else emptyList() }
                .firstOrNull { it.value == k }?.label ?: itemToLabel(k)
        }.orEmpty().takeIf { !multiple }.orEmpty()
    }
    val queryEntry = rememberObservedTextEntry(query, defaultQuery ?: initialLabel, { text, details ->
        relayQuery(
            text,
            details,
            { r ->
                when (r) {
                    InputReason.InputChange -> ComboboxReason.InputChange
                    InputReason.ClearPress -> ComboboxReason.ClearPress
                    InputReason.Reset -> ComboboxReason.Reset
                    InputReason.Restore -> ComboboxReason.Restore
                    InputReason.Imperative -> hooks.override ?: ComboboxReason.Imperative
                }
            },
            onQueryChange,
        )
        if (!details.canceled && details.reason == InputReason.InputChange) hooks.onTyped(text)
    }, key = "query")
    val context = remember(handle, valueState, queryEntry) { ComboboxContext(handle, valueState, queryEntry, hooks) }
    context.off = off
    context.readOnly = readOnly
    context.required = required
    context.invalid = fieldInvalid(invalid)
    context.multiple = multiple
    context.keepQuery = keepQuery
    context.maxSelected = maxSelected
    context.customValue = allowCustomValue
    context.itemToLabel = itemToLabel
    context.autoHighlight = autoHighlight
    context.scope = rememberCoroutineScope()
    hooks.onTyped = { text ->
        context.typed = true
        if (!multiple && text.isEmpty() && valueState.value.isNotEmpty()) {
            context.restoreTo = valueState.value
            valueState.change(emptyList(), ComboboxReason.InputChange, ChangeSource.Keyboard)
        }
    }
    val selected = valueState.value
    val effectiveQuery = if (context.typed) queryEntry.text else ""
    if (onSearch != null) {
        // What the built-in filter would go by: the text typed, not the label of the selection.
        LaunchedEffect(effectiveQuery, handle.open) { if (handle.open) onSearch(effectiveQuery) }
    }
    val source = if (emptyItems != null && effectiveQuery.isEmpty()) emptyItems else items
    val limited = remember(source, selected, maxSelected, multiple) {
        if (maxSelected != null && multiple) withDisabled(source) { it !in selected && selected.size >= maxSelected } else source
    }
    val lookup = if (emptyItems == null) items else items + emptyItems
    context.agentOptions = {
        lookup.flatMap { e -> if (e is ListOption<K>) listOf(e) else if (e is ListGroup<K>) e.items else emptyList() }
            .map { it.value to it.disabled }
    }
    // The create row: offered for typed text that no option is named after, kept while its creation runs.
    val create = context.create?.takeIf { spec ->
        val text = effectiveQuery.trim()
        context.createPending ||
            text.length >= spec.minLength &&
            flatLabels(lookup).none { it.equals(text, ignoreCase = true) }
    }
    val effectiveItems = if (create != null) limited + ListOption(create.value, effectiveQuery.trim(), disabled = context.createPending) else limited
    // Remembered: the listbox takes a new instance as a new filter, and on wasmJs one per composition never settles.
    val effectiveFilter = remember(create, filter) {
        if (create != null) {
            ListFilter<K> { option, q -> if (option.value == create.value) Double.MIN_VALUE else filter.score(option, q) }
        } else {
            filter
        }
    }
    context.picker = rememberPicker(
        prefix = "combobox",
        handle = handle,
        items = effectiveItems,
        lookup = if (create == null && emptyItems == null) limited else lookup,
        query = effectiveQuery,
        filter = effectiveFilter,
        loop = loop,
        status = status,
        inert = off || readOnly,
        selected = { selected },
        onHighlight = onHighlight,
        onLoadMore = onLoadMore,
        choose = { key, source -> context.choose(key, source) },
    )
    context.picker.createKey = create?.value
    var announcePending by remember { mutableStateOf(false) }
    LaunchedEffect(context.createPending) {
        announcePending = false
        if (context.createPending) {
            delay(PENDING_ANNOUNCE_DELAY)
            announcePending = true
        }
    }
    LaunchedEffect(effectiveQuery, handle.open) { context.removedLabel = null }
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    context.suppressed = LocalLayerHost.current?.suppressed == true
    context.actions.actions = remember(context, gate) { comboboxActions(gate, context) }
    controller?.AttachEffect(context.api)
    FormControlEffect(
        values = { valueState.value },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            resetTarget(valueState.isControlled, defaultValue, emptyList())?.let {
                context.resetValue(if (multiple) it else it.take(1), defaultQuery.orEmpty())
            }
        },
        onRestore = { values ->
            @Suppress("UNCHECKED_CAST")
            val keys = values.filterNotNull() as List<K>
            context.restoreValue(if (multiple) keys else keys.take(1))
        },
        focus = context::focusInput,
    )

    val isOpen = handle.open
    // Typing opens the list.
    LaunchedEffect(context.typed, queryEntry.text) {
        if (context.typed && !handle.open) context.open(PopupReason.Imperative, ChangeSource.Keyboard)
    }
    // The selection's label follows the value (single mode) unless the user is typing.
    LaunchedEffect(selected, context.typed, isOpen) {
        if (!multiple && !context.typed) context.writeQuery(context.selectedLabelText(), context.syncReason)
    }
    // Opening and closing.
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(isOpen) {
        val list = context.picker.list
        if (isOpen) {
            val selectedKey = valueState.value.firstOrNull { k -> list.options().any { it.value == k && !it.disabled } }
            when (autoHighlight) {
                AutoHighlight.Always -> if (selectedKey != null) list.highlight(selectedKey) else list.moveToFirst()
                AutoHighlight.Selected -> if (selectedKey != null) list.highlight(selectedKey)
                else -> Unit
            }
        } else {
            list.highlight(null)
            if (wasOpen) context.onClosed(handle.lastReason)
            context.input.closed { if (context.input.hasPageInput) {
                context.input.focus()
            } else { val _ = handle.focusTrigger() } }
        }
        wasOpen = isOpen
    }
    // Automatic highlight follows the query.
    LaunchedEffect(effectiveQuery, isOpen) {
        val list = context.picker.list
        if (!isOpen) return@LaunchedEffect
        if (autoHighlight == AutoHighlight.Typing || autoHighlight == AutoHighlight.Always) {
            if (context.typed) list.moveToFirst()
        }
        val current = list.highlighted
        if (current != null && list.options().none { it.value == current }) list.highlight(null)
    }
    val scope = remember(context) { ComboboxScope(context) }
    // ui-sdk `modal`: the input has to stay usable, so presses outside are blocked instead of making the page inert.
    context.blockOutside = consumeOutsidePress || (handle.presentedAsSheet && modal != false)
    context.sheetCapable = presentation != Presentation.Popover
    val picker = context.picker
    picker.group = remember(picker) { UiGroup("combobox", handle, items = { picker.agentItems { it in context.valueState.value } }) }
    scope.content()
    picker.Announcements(announcement, context.removedLabel)
    if (context.create != null) {
        HostedAnnouncementRegion("combobox-pending", if (announcePending) pendingAnnouncement else "")
    }
}

private const val PENDING_ANNOUNCE_DELAY = 1000L

@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.hiddenSubtree(): Modifier =
    agentHidden().clearAndSetSemantics { }.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()

private fun <K : Any> flatLabels(entries: List<ListEntry<K>>): Sequence<String> = entries.asSequence().flatMap {
    when (it) {
        is ListOption<K> -> sequenceOf(it.label)
        is ListGroup<K> -> it.items.asSequence().map { o -> o.label }
        ListSeparator -> emptySequence()
    }
}

/** The input, chips and popup parts of a [Combobox]. */
@UiPartScope
public class ComboboxScope<K : Any> internal constructor(private val context: ComboboxContext<K>) {
    private val picker: Picker<K> get() = context.picker

    /** The imperative API of this combobox, the one its `controller` gets. */
    public val api: ComboboxApi<K> get() = context.api

    /** `ComboboxLabel`: a caption; pressing it focuses the input (the list stays closed). */
    @Composable
    public fun ComboboxLabel(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(
            render = render,
            state = Unit,
            library = modifier,
            wiring = Modifier
                .uiSlot("combobox-label")
                .uiGroup(picker.group)
                .uiPress(enabled = !context.off, focusEnabled = false) { context.focusInput() },
            content = content,
        )
    }

    /**
     * `ComboboxInput`: the text field. Typing filters the list and opens it; ArrowDown/ArrowUp open and move the
     * highlight; Enter chooses; Backspace on an empty input removes the last chip (multiple). While the list shows as a
     * sheet it is also drawn in the sheet's header, with the same arguments, and that one takes the input.
     */
    @Composable
    public fun ComboboxInput(
        modifier: Modifier = Modifier,
        textStyle: TextStyle = TextStyle.Default,
        cursorBrush: Brush = DefaultCursor,
        render: TextPartRender? = null,
        decorationBox: @Composable (inner: @Composable () -> Unit, state: PickerInputState) -> Unit = { inner, _ -> inner() },
    ) {
        val drawn = context.input.inPage(InputSpec(modifier, textStyle, cursorBrush, decorationBox, render))
        InputField(false, drawn, textStyle, cursorBrush, render, decorationBox)
    }

    @Composable
    private fun InputField(
        inSheet: Boolean,
        modifier: Modifier,
        textStyle: TextStyle,
        cursorBrush: Brush,
        render: TextPartRender?,
        decorationBox: @Composable (inner: @Composable () -> Unit, state: PickerInputState) -> Unit,
    ) {
        val handle = context.handle
        // An input inside the popup neither triggers it nor anchors it.
        val inPopup = !inSheet && context.input.inContent && !context.input.hasPageInput
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val highlighted = picker.list.highlighted
        val activeLabel = if (handle.open && highlighted != null) picker.labelOf(highlighted) else null
        val owner = picker.highlightOwner()
        PickerTextField(
            slot = if (inSheet) "combobox-sheet-input" else "combobox-input",
            entry = context.queryEntry,
            modifier = modifier.agentOpens(handle),
            render = render,
            wiring = Modifier
                .uiGroup(picker.group)
                .agentActions(context.actions.actionsFor(if (inSheet) SHEET_INPUT_RANK else INPUT_RANK))
                .then(owner)
                .then(
                    if (inSheet) {
                        Modifier
                    } else {
                        Modifier.focusRequester(context.input.pageRequester).onFocusChanged { context.input.pageFocused = it.isFocused }
                    },
                )
                .uiRole(UiRole.Combobox)
                .semantics {
                    popupHasPopup = "listbox"
                    activeLabel?.let { activeDescendant = it }
                }
                .invalidSemantics(context.invalid)
                .onPreviewKeyEvent { event -> handleInputKey(event, rtl, inSheet) }
                .then(picker.keyboard { context.queryEntry.state.composition != null })
                .then(
                    if (inPopup) {
                        Modifier
                    } else {
                        Modifier
                            .then(context.input.pointer(inSheet) { context.open(PopupReason.TriggerPress, it) })
                            .popupTrigger(handle, key = if (inSheet) SHEET_INPUT else INPUT, disabled = !context.canEdit(), focusable = false)
                            .then(if (inSheet || context.hasChips) Modifier else Modifier.popupAnchor(handle))
                    },
                ),
            disabled = context.off,
            readOnly = context.readOnly,
            required = context.required,
            open = handle.open,
            textStyle = textStyle,
            cursorBrush = cursorBrush,
            decorationBox = decorationBox,
        )
    }

    private fun handleInputKey(event: KeyEvent, rtl: Boolean, inSheet: Boolean): Boolean {
        val entry = context.queryEntry
        if (!event.isKeyDown || !context.canEdit() || entry.state.composition != null) return false
        val handle = context.handle
        val list = picker.list
        val atStart = entry.state.selection == TextRange.Zero
        val value = context.valueState.value
        return when {
            !handle.open && (event.key == Key.DirectionDown || event.key == Key.DirectionUp) -> {
                context.open(PopupReason.TriggerPress, ChangeSource.Keyboard)
                if (event.key == Key.DirectionDown) {
                    val selected = value.firstOrNull { k -> list.options().any { it.value == k && !it.disabled } }
                    if (selected != null) list.highlight(selected, ChangeSource.Keyboard) else list.moveToFirst(ChangeSource.Keyboard)
                } else {
                    list.options().lastOrNull { !it.disabled }?.let { list.highlight(it.value, ChangeSource.Keyboard) }
                }
                true
            }
            event.key == Key.Enter && list.highlighted == null && !picker.onSelectAll -> context.commitCustom(ChangeSource.Keyboard)
            event.key == Key.Backspace && context.multiple && entry.text.isEmpty() && value.isNotEmpty() -> {
                context.remove(value.last(), ComboboxReason.RemovePress, ChangeSource.Keyboard)
                true
            }
            // The chips stay in the page, out of reach of the input in a sheet.
            !inSheet && event.key == (if (rtl) Key.DirectionRight else Key.DirectionLeft) && context.multiple && atStart && value.isNotEmpty() -> {
                value.lastOrNull { it !in context.hiddenChips }?.let { context.chipRequesters[it] }?.let { r ->
                    try {
                        r.requestFocus()
                    } catch (_: IllegalStateException) {
                        // Not composed.
                    }
                }
                true
            }
            else -> false
        }
    }

    /**
     * `ComboboxTrigger`: a button that toggles the list without taking focus from the input. With the `ComboboxInput`
     * inside `ComboboxContent` it is the control itself: it is in the tab order, Enter, Space and the arrow keys open the
     * list, focus goes to that input and comes back when the list closes.
     */
    @Composable
    public fun ComboboxTrigger(
        modifier: Modifier = Modifier,
        render: PartRender<ComboboxTriggerState>? = null,
        content: @Composable (ComboboxTriggerState) -> Unit,
    ) {
        val handle = context.handle
        val interaction = rememberInteractionState(disabled = context.off)
        val standalone = !context.input.hasPageInput
        val state = ComboboxTriggerState(handle.open, context.off, context.readOnly, context.required, interaction.value, context.invalid)
        PartElement(
            render = render,
            state = state,
            library = modifier.agentOpens(handle),
            wiring = Modifier
                .uiSlot("combobox-trigger")
                .uiGroup(picker.group)
                .agentActions(context.actions.actionsFor(TRIGGER_RANK))
                .popupTrigger(handle, key = TRIGGER, disabled = !context.canEdit(), focusable = false, openOnArrowKeys = standalone)
                .then(if (standalone) Modifier.popupAnchor(handle) else Modifier)
                .uiPress(enabled = context.canEdit(), focusEnabled = standalone && context.canEdit()) { source ->
                    if (handle.open) handle.setOpen(false, PopupReason.TriggerPress, source) else context.open(PopupReason.TriggerPress, source)
                    if (!standalone) context.input.focusAfterPress(source)
                }
                .semantics { role = Role.Button },
            content = { content(state) },
        )
    }

    /** `ComboboxClear`: empties the value and the input (reason `ClearPress`) and keeps focus in the input; hidden while there is nothing to clear unless [keepMounted]. */
    @Composable
    public fun ComboboxClear(
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        render: PartRender<ComboboxTriggerState>? = null,
        content: @Composable (ComboboxTriggerState) -> Unit,
    ) {
        val interaction = rememberInteractionState(disabled = context.off)
        val hasContent = context.valueState.value.isNotEmpty() || context.queryEntry.text.isNotEmpty()
        if (!hasContent && !keepMounted) return
        val off = !context.canEdit()
        val state = ComboboxTriggerState(context.handle.open, context.off, context.readOnly, context.required, interaction.value, context.invalid)
        PartElement(
            render = render,
            state = state,
            library = modifier.agentOpens(context.handle),
            wiring = Modifier
                .uiSlot("combobox-clear")
                .uiGroup(picker.group)
                .uiPress(enabled = !off, focusEnabled = false) { source ->
                    context.valueState.change(emptyList(), ComboboxReason.ClearPress, source)
                    context.restoreTo = null
                    context.typed = false
                    context.writeQuery("", ComboboxReason.ClearPress)
                    context.focusInput()
                }
                .popupTrigger(context.handle, key = CLEAR, disabled = off, focusable = false)
                .semantics { role = Role.Button },
            content = { content(state) },
        )
    }

    /**
     * `ComboboxChips`: the wrapper of chips and the input (multiple). The popup is placed against it instead of the
     * input; it forms a focus group the arrow keys move through.
     */
    @Composable
    public fun ComboboxChips(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        DisposableEffect(context) {
            context.hasChips = true
            onDispose { context.hasChips = false }
        }
        PartElement(
            render = render,
            state = Unit,
            library = modifier.agentOpens(context.handle),
            wiring = Modifier
                .uiSlot("combobox-chips")
                .uiGroup(picker.group)
                .popupAnchor(context.handle)
                .focusGroup(),
            content = content,
        )
    }

    /** `ComboboxChip`: the selected [value] as a focusable chip; Left/Right move between chips and the input, Backspace/Delete remove it. */
    @Composable
    public fun ComboboxChip(
        value: K,
        modifier: Modifier = Modifier,
        render: PartRender<ComboboxChipState<K>>? = null,
        content: @Composable (ComboboxChipState<K>) -> Unit,
    ) {
        val requester = remember(value) { FocusRequester() }
        DisposableEffect(value) {
            context.chipRequesters[value] = requester
            onDispose { context.chipRequesters.remove(value) }
        }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val state = ComboboxChipState(value, context.labelOf(value), !context.canEdit())
        PartElement(
            render = render,
            state = state,
            library = modifier.agentOpens(context.handle),
            wiring = Modifier
                .uiSlot("combobox-chip")
                .uiGroup(picker.group)
                .focusRequester(requester)
                .onPreviewKeyEvent { event -> handleChipKey(event, value, rtl) }
                .popupTrigger(context.handle, key = "chip:$value", focusable = false)
                .focusable()
                .semantics { role = Role.Button },
            content = { content(state) },
        )
    }

    private fun handleChipKey(event: KeyEvent, value: K, rtl: Boolean): Boolean {
        if (!event.isKeyDown) return false
        val values = context.valueState.value
        val index = values.indexOf(value)
        fun focus(requester: FocusRequester?) {
            try {
                requester?.requestFocus()
            } catch (_: IllegalStateException) {
                // Not composed.
            }
        }
        val forward = if (rtl) Key.DirectionLeft else Key.DirectionRight
        val backward = if (rtl) Key.DirectionRight else Key.DirectionLeft
        return when (event.key) {
            backward -> {
                if (index > 0) focus(context.chipRequesters[values[index - 1]])
                true
            }
            forward -> {
                if (index in 0 until values.lastIndex) focus(context.chipRequesters[values[index + 1]]) else context.focusInput()
                true
            }
            Key.Backspace, Key.Delete -> {
                context.remove(value, ComboboxReason.RemovePress, ChangeSource.Keyboard)
                context.focusInput()
                true
            }
            else -> false
        }
    }

    /** `ComboboxChipRemove`: removes [value] (reason `RemovePress`); never takes focus. */
    @Composable
    public fun ComboboxChipRemove(
        value: K,
        modifier: Modifier = Modifier,
        render: PartRender<ComboboxChipState<K>>? = null,
        content: @Composable (ComboboxChipState<K>) -> Unit,
    ) {
        val state = ComboboxChipState(value, context.labelOf(value), !context.canEdit())
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("combobox-chip-remove")
                .uiGroup(picker.group)
                .uiPress(enabled = !state.disabled, focusEnabled = false) { source ->
                    context.remove(value, ComboboxReason.RemovePress, source)
                    context.focusInput()
                }
                .semantics { role = Role.Button },
            content = { content(state) },
        )
    }

    /** `ComboboxValue`: the selected labels as text (collapsed with [maxLabels] / [getMoreLabel]) or your own [content]. */
    @Composable
    public fun ComboboxValue(
        modifier: Modifier = Modifier,
        maxLabels: Int? = null,
        getMoreLabel: (Int) -> String = LocalScreenReaderStrings.current.moreValues,
        render: PartRender<ComboboxValueState<K>>? = null,
        content: (@Composable (ComboboxValueState<K>) -> Unit)? = null,
    ) {
        val value = context.valueState.value
        val labels = value.map { context.labelOf(it) }
        val shown = if (maxLabels != null && labels.size > maxLabels) labels.take(maxLabels) + getMoreLabel(labels.size - maxLabels) else labels
        val state = ComboboxValueState(value, labels, shown.joinToString(", "))
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier.uiSlot("combobox-value").uiGroup(picker.group),
            content = { if (content != null) content(state) else BasicText(state.label) },
        )
    }

    /** `ComboboxValueIcon`: the selected option's icon beside the input (single mode only, nothing without a selection). */
    @Composable
    public fun ComboboxValueIcon(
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
            wiring = Modifier.uiSlot("combobox-value-icon").uiGroup(picker.group),
            content = { content(value) },
        )
    }

    /**
     * `ComboboxChipsOverflow` (multiple): the chips of the value on one line. [chip] draws one (call [ComboboxChip] in
     * it); those that do not fit are hidden and [content] shows how many, after the last visible chip. Give it a bounded
     * width (e.g. `Modifier.weight(1f)` beside the input).
     */
    @Composable
    public fun ComboboxChipsOverflow(
        chip: @Composable (K) -> Unit,
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable (ComboboxOverflowState) -> Unit,
    ) {
        val values = context.valueState.value
        val labels = values.map { context.labelOf(it) }
        val measure: SubcomposeMeasureScope.(Constraints) -> MeasureResult = { constraints ->
            val loose = Constraints(maxHeight = constraints.maxHeight)
            // Chips that do not fit stay composed (to be measured) but are cut off from semantics and focus.
            val chips = values.map { value ->
                subcompose(value) { Box(if (value in context.hiddenChips) Modifier.hiddenSubtree() else Modifier) { chip(value) } }
                    .first()
                    .measure(loose)
            }
            val max = constraints.maxWidth
            fun more(slot: String, from: Int) = subcompose(slot) {
                Box { content(ComboboxOverflowState(values.size - from, labels.drop(from))) }
            }.first().measure(loose)
            var shown = values.size
            var indicator: Placeable? = null
            if (chips.sumOf { it.width } > max) {
                // Reserve room for the widest indicator (everything hidden), then fill the rest with chips.
                var room = max - more("reserve", 0).width
                shown = chips.indexOfFirst { chip ->
                    room -= chip.width
                    room < 0
                }.coerceAtLeast(0)
                indicator = more("more", shown)
            }
            context.hiddenChips = values.drop(shown).toSet()
            val width = chips.take(shown).sumOf { it.width } + (indicator?.width ?: 0)
            val height = maxOf(chips.maxOfOrNull { it.height } ?: 0, indicator?.height ?: 0)
            layout(width.coerceIn(constraints.minWidth, max), height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
                var x = 0
                chips.take(shown).forEach {
                    it.placeRelative(x, (height - it.height) / 2)
                    x += it.width
                }
                indicator?.let { it.placeRelative(x, (height - it.height) / 2) }
            }
        }
        // The layout is the part's own: an element of the app goes around it.
        PartElement(
            render = render,
            state = Unit,
            library = modifier,
            wiring = Modifier.uiSlot("combobox-chips-overflow").uiGroup(picker.group),
            content = { SubcomposeLayout(measurePolicy = measure) },
            element = { wired, _ -> SubcomposeLayout(wired, measure) },
        )
    }

    /**
     * `ComboboxContent`: the popup list, placed below the input (or the chips). It never takes focus by itself.
     * [anchor], [arrowSize]/[arrowPadding] (for `ComboboxArrow`), [keepMounted] and [backdrop] as for `SelectContent`.
     */
    @Composable
    public fun ComboboxContent(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        anchor: PopupAnchor = PopupAnchor.Element,
        arrowSize: DpSize? = null,
        arrowPadding: Dp = 6.dp,
        keepMounted: Boolean = false,
        backdrop: (@Composable () -> Unit)? = null,
        render: PartRender<ListPopupState>? = null,
        content: @Composable ComboboxContentScope<K>.(ListPopupState) -> Unit,
    ) {
        val scope = remember(context) { ComboboxContentScope(context) }
        picker.Content(
            modifier = modifier,
            side = side,
            align = align,
            sideOffset = sideOffset,
            alignOffset = alignOffset,
            collisionPadding = collisionPadding,
            initialFocus = PopupInitialFocus.None,
            keys = Modifier,
            anchor = anchor,
            arrowSize = arrowSize,
            arrowPadding = arrowPadding,
            keepMounted = keepMounted,
            blockOutside = context.blockOutside,
            backdrop = backdrop,
            render = render,
        ) { state ->
            val header: @Composable (InputSpec, Modifier) -> Unit = { spec, drawn ->
                InputField(true, drawn, spec.textStyle, spec.cursorBrush, spec.render, spec.decorationBox)
            }
            if (!context.sheetCapable) {
                context.input.Content(state.sheet, header) { scope.content(state) }
            } else {
                Column { context.input.Content(state.sheet, header) { scope.content(state) } }
            }
        }
    }

    private companion object {
        const val INPUT = "input"
        const val SHEET_INPUT = "sheet-input"
        const val TRIGGER = "trigger"
        const val CLEAR = "clear"
    }
}

/** The parts that live inside a [ComboboxScope.ComboboxContent]. */
@UiPartScope
public class ComboboxContentScope<K : Any> internal constructor(private val context: ComboboxContext<K>) {
    private val picker: Picker<K> get() = context.picker

    /** The imperative API of this combobox, the one its `controller` gets. */
    public val api: ComboboxApi<K> get() = context.api

    /**
     * `ComboboxCreate`: a row offering to create what was typed, shown while the query has [minLength] characters and no
     * option is named exactly like it. It takes part in the keyboard highlight as the last row. [value] is a key of your
     * choosing that no real option uses. Choosing it runs [onCreate] with the typed text: add the option and select it
     * there (creating alone changes nothing). While it suspends the row is pending; an exception is kept as its error.
     */
    @Composable
    public fun ComboboxCreate(
        value: K,
        onCreate: suspend (query: String) -> Unit,
        modifier: Modifier = Modifier,
        minLength: Int = 1,
        render: PartRender<ComboboxCreateState>? = null,
        content: @Composable (ComboboxCreateState) -> Unit,
    ) {
        val latest by rememberUpdatedState(onCreate)
        DisposableEffect(context, value, minLength) {
            val spec = CreateSpec(value, minLength) { latest(it) }
            context.create = spec
            onDispose { if (context.create === spec) context.create = null }
        }
        val text = context.queryEntry.text.trim()
        // The row is an option under a slot of its own, which therefore comes first.
        val own = Modifier.uiSlot("combobox-create")
        val element: PartRender<ComboboxCreateState>? = if (render == null) {
            null
        } else {
            { wiring, state, inner -> render(own.then(wiring), state, inner) }
        }
        picker.Option(
            value = value,
            modifier = if (render == null) modifier.then(own) else modifier,
            render = element,
            partState = { ComboboxCreateState(text, it.highlighted, context.createPending, context.createError) },
            content = content,
        )
    }

    /**
     * `ComboboxList`: the listbox as a `LazyColumn`, so only visible options are composed and the highlighted one is scrolled
     * into view; its height follows the options up to what there is room for, so bound it, and give it a width where
     * rows differ. [item] draws an option (call [ComboboxItem] in it), [groupLabel] a group header and [separator] a
     * separator. [state] is its scroll state and
     * [cacheWindow] says what stays composed beyond what is visible.
     */
    @Composable
    public fun ComboboxList(
        modifier: Modifier = Modifier,
        state: LazyListState = rememberLazyListState(),
        cacheWindow: LazyLayoutCacheWindow = LazyListDefaults.cacheWindow(state),
        groupLabel: @Composable (String) -> Unit = { label -> ComboboxGroupLabel { BasicText(label) } },
        separator: @Composable () -> Unit = { ComboboxSeparator() },
        render: PartRender<Unit>? = null,
        item: @Composable (ListOption<K>) -> Unit,
    ) {
        picker.OptionList(modifier, state, cacheWindow, render, groupLabel, separator, item)
    }

    /** The entries matching the query, in display order: for a list you lay out yourself. */
    public val filteredItems: List<ListEntry<K>>
        get() = picker.matching.entries.filterNot { it is ListOption<K> && it.value == picker.createKey }

    /** The highlighted value, to scroll your own virtualized list to it. */
    public val highlighted: K? get() = picker.list.highlighted

    /** `ComboboxArrow`: points at the input; give `ComboboxContent` its `arrowSize` so it is positioned. */
    @Composable
    public fun ComboboxArrow(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayArrowState>? = null,
        content: @Composable (OverlayArrowState) -> Unit,
    ) {
        picker.Arrow(modifier, render, content)
    }

    /** `ComboboxItem`: the option [value]; [content] receives its [OptionState]. */
    @Composable
    public fun ComboboxItem(
        value: K,
        modifier: Modifier = Modifier,
        render: PartRender<OptionState>? = null,
        content: @Composable (OptionState) -> Unit,
    ) {
        picker.Option(value, modifier, render, { it }, content)
    }

    /** `ComboboxItemText`: the item's label with matched query parts flagged. */
    @Composable
    public fun ComboboxItemText(
        modifier: Modifier = Modifier,
        render: PartRender<ItemTextState>? = null,
        content: @Composable (ItemTextState) -> Unit = { BasicText(it.text) },
    ) {
        picker.ItemText(modifier, render, content)
    }

    /** `ComboboxItemIndicator`: rendered while the current item is selected (always with [keepMounted]). */
    @Composable
    public fun ComboboxItemIndicator(
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit = {},
    ) {
        picker.ItemIndicator(modifier, keepMounted, render, content)
    }

    /** `ComboboxItemIcon`: decorative icon slot of an item. */
    @Composable
    public fun ComboboxItemIcon(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("combobox-item-icon"), content = content)
    }

    /** `ComboboxGroupLabel`: the header text of a group. */
    @Composable
    public fun ComboboxGroupLabel(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("combobox-group-label"), content = content)
    }

    /** `ComboboxSeparator`: a divider. */
    @Composable
    public fun ComboboxSeparator(modifier: Modifier = Modifier, render: PartRender<Unit>? = null) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("combobox-separator"), content = {})
    }

    /** `ComboboxEmpty`: shown only while no option matches. */
    @Composable
    public fun ComboboxEmpty(
        modifier: Modifier = Modifier,
        render: PartRender<EmptyState>? = null,
        content: @Composable (EmptyState) -> Unit,
    ) {
        picker.Empty(modifier, render, content)
    }

    /** `ComboboxStatus`: a polite live region with the async status and the number of matches. */
    @Composable
    public fun ComboboxStatus(
        modifier: Modifier = Modifier,
        render: PartRender<StatusState>? = null,
        content: @Composable (StatusState) -> Unit,
    ) {
        picker.Status(modifier, render, content)
    }

    /** `ComboboxSelectAll`: (multiple) toggles every matching enabled option (reason `SelectAll`), unless that would exceed `maxSelected`. The arrow keys reach it before the first option and Enter toggles it. */
    @Composable
    public fun ComboboxSelectAll(
        modifier: Modifier = Modifier,
        render: PartRender<ComboboxSelectAllState>? = null,
        content: @Composable (ComboboxSelectAllState) -> Unit,
    ) {
        val coverable = picker.list.options().filter { !it.disabled && it.value != picker.createKey }.map { it.value }
        val current = context.valueState.value
        val checked = coverable.isNotEmpty() && coverable.all { it in current }
        val limit = context.maxSelected
        val exceeds = limit != null && !checked && (current + coverable.filter { it !in current }).size > limit
        val off = !context.canEdit() || !context.multiple || coverable.isEmpty() || exceeds
        val state = ComboboxSelectAllState(checked, coverable.any { it in current } && !checked, off, picker.onSelectAll)
        val toggle = { source: ChangeSource ->
            val next = if (checked) current.filter { it !in coverable } else current + coverable.filter { it !in current }
            val _ = context.valueState.change(next, ComboboxReason.SelectAll, source)
        }
        val highlight = picker.selectAllPart(!off) { toggle(ChangeSource.Keyboard) }
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("combobox-select-all")
                .agentPressConfirm {
                    val now = context.valueState.value
                    picker.confirmReasons(if (checked) coverable.filter { it in now } else coverable.filter { it !in now })
                }
                .uiGroup(picker.group)
                .then(highlight)
                .uiPress(enabled = !off, focusEnabled = false, onPress = toggle)
                .semantics { role = Role.Checkbox },
            content = { content(state) },
        )
    }
}
