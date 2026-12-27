package com.mikepenz.uisdk.components.autocomplete

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListDefaults
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.SelectEvent
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiGroup
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiGroup
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.field.invalidSemantics
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.components.input.InputReason
import com.mikepenz.uisdk.components.input.TextEntry
import com.mikepenz.uisdk.components.input.agentLineArg
import com.mikepenz.uisdk.components.input.rememberObservedTextEntry
import com.mikepenz.uisdk.components.listpopup.ActionHost
import com.mikepenz.uisdk.components.listpopup.Announcements
import com.mikepenz.uisdk.components.listpopup.Arrow
import com.mikepenz.uisdk.components.listpopup.AutoHighlight
import com.mikepenz.uisdk.components.listpopup.Content
import com.mikepenz.uisdk.components.listpopup.DefaultCursor
import com.mikepenz.uisdk.components.listpopup.Empty
import com.mikepenz.uisdk.components.listpopup.EmptyState
import com.mikepenz.uisdk.components.listpopup.InputSpec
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
import com.mikepenz.uisdk.components.listpopup.highlightOwner
import com.mikepenz.uisdk.components.listpopup.keyboard
import com.mikepenz.uisdk.components.listpopup.orDefault
import com.mikepenz.uisdk.components.listpopup.relayQuery
import com.mikepenz.uisdk.components.listpopup.rememberPicker
import com.mikepenz.uisdk.components.overlay.OverlayArrowState
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.staysOpen
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.popupHasPopup
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListFilter
import com.mikepenz.uisdk.core.list.ListHighlightDetails
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.containsFilter
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.PopupResult
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.Deferred

/** Why the text of an [Autocomplete] changed (ui-sdk autocomplete reasons). */
public enum class AutocompleteReason {
    /** Typing, pasting or deleting text. */
    InputChange,

    /** A suggestion was chosen (Enter or press). */
    ItemPress,

    /** An arrow key filled in a suggestion (inline completion), or End/ArrowRight accepted it. */
    ListNavigation,

    /** Escape removed the inline completion. */
    EscapeKey,

    /** The clear part was pressed. */
    ClearPress,

    /** A form reset restored the default value. */
    Reset,

    /** A form restore wrote saved text back. */
    Restore,

    /** The controller (or code) changed it. */
    Imperative,
}

/** State of an autocomplete trigger/clear part. */
@Stable
public data class AutocompleteTriggerState(
    val open: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val interaction: InteractionState,
    val invalid: Boolean = false,
)

/** Imperative API of an [Autocomplete] (ui-sdk `createAutocompleteController`). */
@Stable
public class AutocompleteApi internal constructor(private val context: AutocompleteContext) {
    /** Whether the list is open. */
    public val isOpen: Boolean get() = context.handle.open

    /** Opens or closes the list. */
    public fun setOpen(open: Boolean, reason: PopupReason = PopupReason.Imperative): Boolean =
        context.handle.setOpen(open, reason, ChangeSource.Programmatic, "input")

    /** Opens it and returns a promise of the close result. */
    public fun open(reason: PopupReason = PopupReason.Imperative): Deferred<PopupResult> =
        context.handle.open("input", reason = reason)

    /** Closes the list. */
    public fun close(reason: PopupReason = PopupReason.Imperative): Boolean = context.handle.close(reason = reason)

    /** Opens it when closed, closes it when open. */
    public fun toggle(reason: PopupReason = PopupReason.Imperative): Boolean = setOpen(!context.handle.open, reason)

    /** The text. */
    public val value: String get() = context.entry.text

    /** Replaces the text (ignored while disabled or read-only). */
    public fun setValue(value: String, reason: AutocompleteReason = AutocompleteReason.Imperative): Boolean =
        context.canEdit() && context.writeValue(value, reason)

    /** Empties the text. */
    public fun clear(reason: AutocompleteReason = AutocompleteReason.Imperative): Boolean = setValue("", reason)

    /** The highlighted suggestion, or `null`. */
    public val highlighted: String? get() = context.picker.list.highlighted

    /** Highlights the suggestion with [value] (`null` clears); `false` when closed or no enabled match. */
    public fun highlight(value: String?): Boolean {
        if (!context.handle.open) return false
        if (value != null && context.picker.list.options().none { it.value == value && !it.disabled }) return false
        return context.picker.list.highlight(value)
    }

    /** Moves focus to the input. */
    public fun focus() {
        context.focusInput()
    }
}

/** Creates the controller handed to an [Autocomplete]. */
@Composable
public fun rememberAutocompleteController(): Controller<AutocompleteApi> = rememberController()

@Stable
internal class AutocompleteHooks {
    var override: AutocompleteReason? = null
    var onTyped: (String) -> Unit = {}
    var report: (String, AutocompleteReason, ChangeSource) -> Unit = { _, _, _ -> }
}

@Stable
internal class AutocompleteContext(
    val handle: PopupHandle,
    val entry: TextEntry,
    val hooks: AutocompleteHooks,
) {
    lateinit var picker: Picker<String>
    var off = false
    var readOnly = false
    var required = false
    var invalid = false
    var inlineComplete = false
    val api: AutocompleteApi = AutocompleteApi(this)
    var submitOnSelect = false
    var onSubmit: ((String, ChangeSource) -> Unit)? = null
    var blockOutside by mutableStateOf(false)
    var typed by mutableStateOf(false)
    var lastLength = 0
    var typedPrefix = ""
    var completing by mutableStateOf(false)
    var pendingComplete: String? by mutableStateOf(null)
    var openOnFocus = false
    var sheetCapable by mutableStateOf(false)

    /** The page's `AutocompleteInput`, which a sheet draws in its header. */
    val input = SheetInputMove(handle)

    /** The named actions for agents, declared by one part: see [ActionHost]. */
    val actions = ActionHost()

    /** Whether the `PopupHost` around it hides its popups, where an agent opens and closes none, as a person does not. */
    var suppressed: Boolean = false

    fun canEdit() = !off && !readOnly

    /** A form reset or restore: not typing, so the list stays closed. */
    fun formWrite(text: String, reason: AutocompleteReason) {
        typed = false
        completing = false
        typedPrefix = text
        val _ = writeValue(text, reason)
    }

    fun focusInput() {
        input.focus()
    }

    /** Focus back from a sheet that closed. With `openOnFocus` that focus must not open the list again. */
    fun refocusInput() {
        val disabled = handle.options.disabled
        if (openOnFocus) handle.options.disabled = true
        try {
            input.focus()
        } finally {
            handle.options.disabled = disabled
        }
    }

    fun writeValue(text: String, reason: AutocompleteReason): Boolean {
        lastLength = text.length
        hooks.override = reason
        try {
            return entry.set(text, InputReason.Imperative)
        } finally {
            hooks.override = null
        }
    }

    /** An agent's `setValue`: not typing, so no inline completion follows. */
    fun agentWrite(text: String): String? {
        if (entry.text == text) return null
        if (!writeValue(text, AutocompleteReason.Imperative)) return AgentRefusal.CANCELED
        typed = false
        completing = false
        typedPrefix = text
        return null
    }

    fun open(reason: PopupReason, source: ChangeSource): Boolean {
        if (!canEdit()) return false
        input.opening(source)
        return handle.setOpen(true, reason, source, "input")
    }

    fun choose(key: String, source: ChangeSource) {
        if (!canEdit()) return
        val label = picker.labelOf(key)
        typed = false
        completing = false
        writeValue(label, AutocompleteReason.ItemPress)
        handle.setOpen(false, PopupReason.ItemPress, source)
        if (submitOnSelect) onSubmit?.invoke(label, source)
    }

    /** The text field currently shows an inline completion (selected suffix at the end). */
    fun hasCompletion(): Boolean {
        val s = entry.state.selection
        return inlineComplete && completing && !s.collapsed && s.max == entry.state.text.length
    }

    /** Fills in the rest of the suggestion with [label] as selected text after the typed prefix. */
    fun fill(label: String, prefix: String) {
        if (!label.startsWith(prefix, ignoreCase = true) || label.length == prefix.length) return
        val full = prefix + label.substring(prefix.length)
        entry.state.edit {
            replace(0, length, full)
            selection = TextRange(prefix.length, full.length)
        }
        completing = true
    }

    fun removeCompletion(reason: AutocompleteReason) {
        if (!completing) return
        completing = false
        val prefix = typedPrefix
        if (entry.text != prefix) writeValue(prefix, reason)
    }

    fun acceptCompletion(): Boolean {
        if (!hasCompletion()) return false
        completing = false
        val text = entry.text
        entry.state.edit { selection = TextRange(length) }
        val previous = typedPrefix
        typedPrefix = text
        hooks.report(text, AutocompleteReason.ListNavigation, ChangeSource.Keyboard)
        entry.observe(text, previous, ChangeDetails(AutocompleteReason.ListNavigation, ChangeSource.Keyboard))
        return true
    }
}

/** Where an [Autocomplete]'s named actions are declared, best first: the header input of its sheet, its trigger, its input. */
private const val SHEET_INPUT_RANK = 0
private const val TRIGGER_RANK = 1
private const val INPUT_RANK = 2

/** The named actions of an [Autocomplete]; its state is read when one runs. */
private fun autocompleteActions(gate: AgentActionGate, context: AutocompleteContext): List<AgentAction> = listOf(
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
    gate.action("setValue", agentLineArg("text")) { values -> context.agentWrite(values.single()) },
    gate.action("clear") { context.agentWrite("") },
)

private val inputPreset = popoverPreset.copy(
    name = "autocomplete",
    role = null,
    opensOnPress = false,
    movesFocusIn = false,
    restoresFocus = false,
    closesOnTriggerPress = false,
)

/**
 * ui-sdk `Autocomplete`: a text input that suggests values while typing without restricting what can be typed; its value
 * is the *text* ([value]/[defaultValue], controlled when [value] is non-null). Focus stays in the input; the highlight is
 * virtual.
 *
 * - [onValueChange] reports `(text, details)` with an [AutocompleteReason] (callback first, `details.cancel()` refuses).
 * - [items] (options, groups, separators) are filtered by the text ([filter]); [emptyItems] replace them while the text is empty.
 * - **Keys**: arrows move the highlight (opening the list when closed); Enter with a highlight fills the label and closes;
 *   Enter without one runs [onSubmit] with the typed text; Escape closes and keeps the text.
 * - [inlineComplete] appends the rest of the first matching suggestion as selected text (End/ArrowRight accept,
 *   Backspace/Escape remove it); [autoHighlight] highlights the first match while typing ([AutoHighlight.Always]: also on open; [AutoHighlight.Selected] has no effect); [openOnFocus] opens on focus;
 *   [submitOnSelect] runs [onSubmit] when a suggestion is chosen.
 * - **Presentation**: [presentation] shows the suggestions at the input, as a bottom sheet (swipe down to dismiss) or a
 *   sheet on small touch screens ([ListPopupState.sheet]). In a sheet the `AutocompleteInput` moves into the sheet's
 *   header by itself, above the content, with its modifier, text style and decoration (slot `autocomplete-sheet-input`;
 *   still one text). The one left in the page keeps its place on screen and is hidden from assistive technology
 *   meanwhile. A mouse or keyboard opening keeps focus in the input as it moves; a touch opening leaves the keyboard
 *   closed until the header input is tapped. As for Combobox the page is never made inert: with [modal] `True`, and in a
 *   sheet unless [modal] is `False` or `TrapFocus`, a press outside only closes the list.
 * - While the input has focus, the highlighted option's label is announced.
 * - [announcement] speaks match counts once typing pauses, while no `AutocompleteStatus` is composed
 *   ([defaultListAnnouncement] by default; return `null` to say nothing). Opening the list says no count.
 *
 * Inside a `Form` it submits the text under [name] or the `Field`'s name; a reset returns to [defaultValue] (reason
 * `Reset`), a restore writes saved text back (reason `Restore`), and [required] blocks a submission while empty.
 * Enter (and a chosen suggestion with [submitOnSelect]) runs [onSubmit], then submits the form unless it called
 * [SelectEvent.preventDefault].
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 *
 * For agents the trigger, else the input, declares the named actions `setOpen(open)`, `setValue(text)` and `clear`, off
 * until the app's policy lists them (`autocomplete.setValue`). They are refused while it is disabled or read-only; the
 * text is one line, and `setOpen(false)` is refused when it is not [dismissible]. Changes report [AutocompleteReason.Imperative] and `ChangeSource.Agent`.
 *
 * [ListOption.agentHidden] (or [ListGroup.agentHidden]) keeps a suggestion from agents, also while the list is closed:
 * it is not listed, and the field's text is not told while it is that label. Writing text stays free.
 *
 * Every part that emits an element takes a `render` that draws it with an element of the app (see [PartRender]), and
 * the part scopes carry the [AutocompleteApi] of this instance as `api`, for parts the app writes on them.
 */
@Composable
public fun Autocomplete(
    items: List<ListEntry<String>> = emptyList(),
    emptyItems: List<ListEntry<String>>? = null,
    value: String? = null,
    defaultValue: String = "",
    onValueChange: ((String, ChangeDetails<AutocompleteReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onSubmit: ((String, SelectEvent) -> Unit)? = null,
    filter: ListFilter<String> = containsFilter(),
    inlineComplete: Boolean = false,
    autoHighlight: AutoHighlight = AutoHighlight.Off,
    openOnFocus: Boolean = false,
    submitOnSelect: Boolean = false,
    loop: Boolean = true,
    status: OptionsStatus = OptionsStatus.Idle,
    onLoadMore: (() -> Unit)? = null,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    onHighlight: ((String?, ListHighlightDetails) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    modal: OverlayModal? = null,
    consumeOutsidePress: Boolean = modal == OverlayModal.True,
    announcement: ((ListAnnouncement) -> String?)? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<AutocompleteApi>? = null,
    name: String? = null,
    content: @Composable AutocompleteScope.() -> Unit,
) {
    val off = fieldDisabled(disabled)
    val preset = remember(openOnFocus) {
        if (openOnFocus) inputPreset.copy(opensOnFocus = true, focusOpensImmediately = true) else inputPreset
    }
    val handle = rememberPopup(
        preset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        disabled = off || readOnly,
        presentation = presentation,
    )
    val hooks = remember { AutocompleteHooks() }
    val entry = rememberObservedTextEntry(value, defaultValue, { text, details ->
        relayQuery(
            text,
            details,
            { r ->
                when (r) {
                    InputReason.InputChange -> AutocompleteReason.InputChange
                    InputReason.ClearPress -> AutocompleteReason.ClearPress
                    InputReason.Reset -> AutocompleteReason.Reset
                    InputReason.Restore -> AutocompleteReason.Restore
                    InputReason.Imperative -> hooks.override ?: AutocompleteReason.Imperative
                }
            },
            onValueChange,
        )
        if (!details.canceled && details.reason == InputReason.InputChange) hooks.onTyped(text)
    })
    val context = remember(handle, entry, hooks) { AutocompleteContext(handle, entry, hooks) }
    context.off = off
    context.readOnly = readOnly
    context.required = required
    context.invalid = fieldInvalid(invalid)
    context.inlineComplete = inlineComplete
    context.submitOnSelect = submitOnSelect
    context.openOnFocus = openOnFocus
    val form = LocalForm.current
    context.onSubmit = if (onSubmit == null && form == null) {
        null
    } else {
        { text, source ->
            val event = SelectEvent(source)
            onSubmit?.invoke(text, event)
            if (!event.defaultPrevented) {
                val _ = form?.submit()
            }
        }
    }
    hooks.report = { text, reason, source -> onValueChange?.invoke(text, ChangeDetails(reason, source)) }
    hooks.onTyped = { text ->
        val grew = text.length > context.lastLength
        context.lastLength = text.length
        context.typed = true
        context.completing = false
        context.typedPrefix = text
        if (inlineComplete && grew && text.isNotEmpty()) context.pendingComplete = text
    }
    val text = entry.text
    val activeItems = if (text.isEmpty() && emptyItems != null) emptyItems else items
    context.picker = rememberPicker(
        prefix = "autocomplete",
        handle = handle,
        items = activeItems,
        query = text,
        filter = filter,
        loop = loop,
        status = status,
        inert = off || readOnly,
        selected = { emptySet() },
        onHighlight = { key, details ->
            onHighlight?.invoke(key, details)
            if (inlineComplete && key != null && details.source == ChangeSource.Keyboard) {
                context.fill(context.picker.labelOf(key), context.typedPrefix)
            }
        },
        onLoadMore = onLoadMore,
        choose = { key, source -> context.choose(key, source) },
    )
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    context.suppressed = LocalLayerHost.current?.suppressed == true
    context.actions.actions = remember(context, gate) { autocompleteActions(gate, context) }
    controller?.AttachEffect(context.api)
    FormControlEffect(
        values = { listOf(entry.text) },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            resetTarget(value != null, defaultValue, "")?.let { context.formWrite(it, AutocompleteReason.Reset) }
        },
        onRestore = { values -> context.formWrite(values.joinToString(""), AutocompleteReason.Restore) },
        focus = context::focusInput,
    )

    val isOpen = handle.open
    LaunchedEffect(context.typed, text) {
        if (context.typed && !handle.open) context.open(PopupReason.Imperative, ChangeSource.Keyboard)
    }
    LaunchedEffect(context.pendingComplete) {
        val typedText = context.pendingComplete ?: return@LaunchedEffect
        // Let a controlled parent echo the typed text first, so the completion is not reconciled away.
        repeat(3) { withFrameNanos { } }
        context.pendingComplete = null
        if (entry.text != typedText || !context.inlineComplete) return@LaunchedEffect
        val match = context.picker.list.options().firstOrNull { !it.disabled && it.label.startsWith(typedText, ignoreCase = true) }
        if (match != null) context.fill(match.label, typedText)
    }
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(isOpen) {
        if (!isOpen) {
            context.picker.list.highlight(null)
            if (wasOpen) {
                context.typed = false
                if (handle.lastReason == PopupReason.EscapeKey || handle.lastReason == PopupReason.Back) {
                    context.removeCompletion(AutocompleteReason.EscapeKey)
                }
                context.input.closed(context::refocusInput)
            }
        }
        wasOpen = isOpen
    }
    LaunchedEffect(text, isOpen) {
        val list = context.picker.list
        if (!isOpen) return@LaunchedEffect
        val typing = autoHighlight == AutoHighlight.Typing && context.typed
        if ((typing || autoHighlight == AutoHighlight.Always) && !context.completing) list.moveToFirst()
        val current = list.highlighted
        if (current != null && list.options().none { it.value == current }) list.highlight(null)
    }
    val scope = remember(context) { AutocompleteScope(context) }
    context.blockOutside = consumeOutsidePress || (handle.presentedAsSheet && modal != OverlayModal.False && modal != OverlayModal.TrapFocus)
    context.sheetCapable = presentation != Presentation.Popover
    val picker = context.picker
    picker.group = remember(picker) { UiGroup("autocomplete", handle, items = { picker.agentItems { false } }) }
    scope.content()
    picker.Announcements(announcement.orDefault())
}

/** The input and popup parts of an [Autocomplete]. */
@UiPartScope
public class AutocompleteScope internal constructor(private val context: AutocompleteContext) {
    private val picker: Picker<String> get() = context.picker

    /** The imperative API of this autocomplete, the one its `controller` gets. */
    public val api: AutocompleteApi get() = context.api

    /** `AutocompleteLabel`: a caption; pressing it focuses the input. */
    @Composable
    public fun AutocompleteLabel(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(
            render = render,
            state = Unit,
            library = modifier,
            wiring = Modifier
                .uiSlot("autocomplete-label")
                .uiGroup(picker.group)
                .uiPress(enabled = !context.off, focusEnabled = false) { context.focusInput() },
            content = content,
        )
    }

    /**
     * `AutocompleteInput`: the text field. Typing filters and opens the list; ArrowDown/ArrowUp open and move the
     * highlight; Enter fills the highlighted suggestion or submits the typed text; End/ArrowRight accept an inline completion.
     * While the list shows as a sheet it is also drawn in the sheet's header, with the same arguments, and that one takes
     * the input.
     */
    @Composable
    public fun AutocompleteInput(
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
        val highlighted = picker.list.highlighted
        val activeLabel = if (handle.open && highlighted != null) picker.labelOf(highlighted) else null
        val owner = picker.highlightOwner()
        PickerTextField(
            slot = if (inSheet) "autocomplete-sheet-input" else "autocomplete-input",
            entry = context.entry,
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
                .onPreviewKeyEvent { event -> handleKey(event) }
                .then(picker.keyboard { context.entry.state.composition != null })
                .then(context.input.pointer(inSheet) { context.open(PopupReason.TriggerPress, it) })
                .popupTrigger(handle, key = if (inSheet) SHEET_INPUT else INPUT, disabled = !context.canEdit(), focusable = false),
            disabled = context.off,
            readOnly = context.readOnly,
            required = context.required,
            open = handle.open,
            textStyle = textStyle,
            cursorBrush = cursorBrush,
            decorationBox = decorationBox,
        )
    }

    private fun handleKey(event: KeyEvent): Boolean {
        if (!event.isKeyDown || !context.canEdit() || context.entry.state.composition != null) return false
        val handle = context.handle
        val list = picker.list
        return when {
            !handle.open && (event.key == Key.DirectionDown || event.key == Key.DirectionUp) -> {
                context.open(PopupReason.TriggerPress, ChangeSource.Keyboard)
                if (event.key == Key.DirectionDown) {
                    list.moveToFirst(ChangeSource.Keyboard)
                } else {
                    list.options().lastOrNull { !it.disabled }?.let { list.highlight(it.value, ChangeSource.Keyboard) }
                }
                true
            }
            (event.key == Key.MoveEnd || event.key == Key.DirectionRight) && context.hasCompletion() -> context.acceptCompletion()
            event.key == Key.Enter && list.highlighted == null -> {
                val submit = context.onSubmit
                if (submit != null) {
                    context.completing = false
                    handle.setOpen(false, PopupReason.Imperative, ChangeSource.Keyboard)
                    submit(context.entry.text, ChangeSource.Keyboard)
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }

    /** `AutocompleteTrigger`: a button that toggles the suggestions without taking focus from the input. */
    @Composable
    public fun AutocompleteTrigger(
        modifier: Modifier = Modifier,
        render: PartRender<AutocompleteTriggerState>? = null,
        content: @Composable (AutocompleteTriggerState) -> Unit,
    ) {
        val handle = context.handle
        val interaction = rememberInteractionState(disabled = context.off)
        val state = AutocompleteTriggerState(handle.open, context.off, context.readOnly, context.required, interaction.value, context.invalid)
        PartElement(
            render = render,
            state = state,
            library = modifier.agentOpens(handle),
            wiring = Modifier
                .uiSlot("autocomplete-trigger")
                .uiGroup(picker.group)
                .agentActions(context.actions.actionsFor(TRIGGER_RANK))
                .uiPress(enabled = context.canEdit(), focusEnabled = false) { source ->
                    if (handle.open) handle.setOpen(false, PopupReason.TriggerPress, source) else context.open(PopupReason.TriggerPress, source)
                    context.input.focusAfterPress(source)
                }
                .popupTrigger(handle, key = TRIGGER, disabled = !context.canEdit(), focusable = false)
                .semantics { role = Role.Button },
            content = { content(state) },
        )
    }

    /** `AutocompleteClear`: empties the text (reason `ClearPress`) and returns focus to the input; hidden while empty unless [keepMounted]. */
    @Composable
    public fun AutocompleteClear(
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        render: PartRender<AutocompleteTriggerState>? = null,
        content: @Composable (AutocompleteTriggerState) -> Unit,
    ) {
        val interaction = rememberInteractionState(disabled = context.off)
        if (context.entry.text.isEmpty() && !keepMounted) return
        val off = !context.canEdit()
        val state = AutocompleteTriggerState(context.handle.open, context.off, context.readOnly, context.required, interaction.value, context.invalid)
        PartElement(
            render = render,
            state = state,
            library = modifier.agentOpens(context.handle),
            wiring = Modifier
                .uiSlot("autocomplete-clear")
                .uiGroup(picker.group)
                .uiPress(enabled = !off, focusEnabled = false) {
                    context.typed = false
                    context.completing = false
                    context.entry.clear()
                    context.focusInput()
                }
                .popupTrigger(context.handle, key = CLEAR, disabled = off, focusable = false)
                .semantics { role = Role.Button },
            content = { content(state) },
        )
    }

    /**
     * `AutocompleteContent`: the suggestion popup, placed below the input. It never takes focus by itself. [anchor],
     * [arrowSize]/[arrowPadding] (for `AutocompleteArrow`), [keepMounted] and [backdrop] as for `SelectContent`.
     */
    @Composable
    public fun AutocompleteContent(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        anchor: PopupAnchor = PopupAnchor.Trigger,
        arrowSize: DpSize? = null,
        arrowPadding: Dp = 6.dp,
        keepMounted: Boolean = false,
        backdrop: (@Composable () -> Unit)? = null,
        render: PartRender<ListPopupState>? = null,
        content: @Composable AutocompleteContentScope.(ListPopupState) -> Unit,
    ) {
        val scope = remember(context) { AutocompleteContentScope(context) }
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

/** The parts that live inside an [AutocompleteScope.AutocompleteContent]. */
@UiPartScope
public class AutocompleteContentScope internal constructor(private val context: AutocompleteContext) {
    private val picker: Picker<String> get() = context.picker

    /** The imperative API of this autocomplete, the one its `controller` gets. */
    public val api: AutocompleteApi get() = context.api

    /**
     * `AutocompleteList`: the listbox as a `LazyColumn`, so only visible options are composed and the highlighted one is scrolled
     * into view; its height follows the options up to what there is room for, so bound it, and give it a width where
     * rows differ. [item] draws an option (call [AutocompleteItem] in it), [groupLabel] a group header and [separator] a
     * separator. [state] is its scroll state and
     * [cacheWindow] says what stays composed beyond what is visible.
     */
    @Composable
    public fun AutocompleteList(
        modifier: Modifier = Modifier,
        state: LazyListState = rememberLazyListState(),
        cacheWindow: LazyLayoutCacheWindow = LazyListDefaults.cacheWindow(state),
        groupLabel: @Composable (String) -> Unit = { label -> AutocompleteGroupLabel { BasicText(label) } },
        separator: @Composable () -> Unit = { AutocompleteSeparator() },
        render: PartRender<Unit>? = null,
        item: @Composable (ListOption<String>) -> Unit,
    ) {
        picker.OptionList(modifier, state, cacheWindow, render, groupLabel, separator, item)
    }

    /** The entries matching the query, in display order: for a list you lay out yourself. */
    public val filteredItems: List<ListEntry<String>> get() = picker.matching.entries

    /** The highlighted value, to scroll your own virtualized list to it. */
    public val highlighted: String? get() = picker.list.highlighted

    /** `AutocompleteArrow`: points at the input; give `AutocompleteContent` its `arrowSize` so it is positioned. */
    @Composable
    public fun AutocompleteArrow(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayArrowState>? = null,
        content: @Composable (OverlayArrowState) -> Unit,
    ) {
        picker.Arrow(modifier, render, content)
    }

    /** `AutocompleteItem`: the suggestion [value]; [content] receives its [OptionState] (never `selected`). */
    @Composable
    public fun AutocompleteItem(
        value: String,
        modifier: Modifier = Modifier,
        render: PartRender<OptionState>? = null,
        content: @Composable (OptionState) -> Unit,
    ) {
        picker.Option(value, modifier, render, { it }, content)
    }

    /** `AutocompleteItemText`: the suggestion's label with matched parts flagged. */
    @Composable
    public fun AutocompleteItemText(
        modifier: Modifier = Modifier,
        render: PartRender<ItemTextState>? = null,
        content: @Composable (ItemTextState) -> Unit = { BasicText(it.text) },
    ) {
        picker.ItemText(modifier, render, content)
    }

    /** `AutocompleteItemIcon`: decorative icon slot of an item. */
    @Composable
    public fun AutocompleteItemIcon(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("autocomplete-item-icon"), content = content)
    }

    /** `AutocompleteGroupLabel`: the header text of a group. */
    @Composable
    public fun AutocompleteGroupLabel(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("autocomplete-group-label"), content = content)
    }

    /** `AutocompleteSeparator`: a divider. */
    @Composable
    public fun AutocompleteSeparator(modifier: Modifier = Modifier, render: PartRender<Unit>? = null) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("autocomplete-separator"), content = {})
    }

    /** `AutocompleteEmpty`: shown only while nothing matches. */
    @Composable
    public fun AutocompleteEmpty(
        modifier: Modifier = Modifier,
        render: PartRender<EmptyState>? = null,
        content: @Composable (EmptyState) -> Unit,
    ) {
        picker.Empty(modifier, render, content)
    }

    /** `AutocompleteStatus`: a polite live region with the async status and the number of matches. */
    @Composable
    public fun AutocompleteStatus(
        modifier: Modifier = Modifier,
        render: PartRender<StatusState>? = null,
        content: @Composable (StatusState) -> Unit,
    ) {
        picker.Status(modifier, render, content)
    }
}
