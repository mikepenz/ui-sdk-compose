package com.mikepenz.uisdk.components.fileinput

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentItemValue
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItems
import com.mikepenz.uisdk.components.controlsupport.RovingGroup
import com.mikepenz.uisdk.components.controlsupport.rovingItem
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.components.form.tryFocus
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState

/** Why the files of a [FileInput] changed. */
public enum class FileInputReason { Picker, Drop, Paste, RemovePress, Reset, Restore, Imperative }

/** What changed with a value update: the [added] and [removed] files and the [rejected] files of the same batch. */
public data class FileInputChange(
    val added: List<FileEntry>,
    val removed: List<FileEntry>,
    val rejected: List<FileRejection>,
)

/** What the host's picker should offer (the `<input type=file>` attributes of ui-sdk). */
public data class FileRequest(
    val accept: String,
    val multiple: Boolean,
    val directory: Boolean,
    val capture: FileCapture?,
)

/** Camera preference for a [FileRequest] (ui-sdk `capture`). */
public enum class FileCapture { Environment, User, Any }

/** State of the [FileInput] root, trigger and list. */
public data class FileInputState(
    val value: List<FileEntry>,
    val disabled: Boolean,
    val required: Boolean,
    val dragging: Boolean,
    val invalid: Boolean = false,
)

/** State of the dropzone: [dragging] with [dragAccept]/[dragReject] telling whether the dragged files would be accepted. */
public data class FileInputDropzoneState(
    val dragging: Boolean,
    val dragAccept: Boolean,
    val dragReject: Boolean,
    val disabled: Boolean,
)

/** State of a list item. */
public data class FileInputItemState(val file: FileEntry, val index: Int, val disabled: Boolean, val interaction: InteractionState)

/** State of the item remove button. */
public data class FileInputItemRemoveState(val file: FileEntry, val disabled: Boolean, val interaction: InteractionState)

/**
 * The default screen reader message for a change (ui-sdk `announcement`): the added and rejected counts, or the removed
 * files. `null` when there is nothing to say.
 */
public fun fileInputAnnouncement(change: FileInputChange, strings: ScreenReaderStrings = ScreenReaderStrings()): String? {
    val parts = buildList {
        if (change.added.isNotEmpty()) add(strings.filesAdded(change.added.size))
        if (change.rejected.isNotEmpty()) add(strings.filesRejected(change.rejected.size))
        if (isEmpty() && change.removed.size == 1) add(strings.fileRemoved(relativePath(change.removed.single())))
        if (isEmpty() && change.removed.size > 1) add(strings.filesRemoved(change.removed.size))
    }
    return parts.joinToString(" ").ifEmpty { null }
}

/** Imperative API of a [FileInput] (ui-sdk `createFileInputController`). */
@Stable
public class FileInputApi internal constructor(internal val model: FileModel) {
    /** The current files. */
    public val value: List<FileEntry> get() = model.value

    /** Opens the picker: the host's `onRequestFiles`, else the [LocalFilePlatform]'s; `false` with neither. */
    public fun open(): Boolean = model.request()

    /** Offers files, validated and merged; returns the rejections. From your own picker pass `FileInputReason.Picker`. */
    public fun addFiles(files: List<FileEntry>, reason: FileInputReason = FileInputReason.Imperative): List<FileRejection> =
        model.add(files, reason, ChangeSource.Programmatic)

    /** Files dropped on the dropzone (reason `Drop`). */
    public fun drop(files: List<FileEntry>): List<FileRejection> = model.add(files, FileInputReason.Drop, ChangeSource.Mouse)

    /** Files pasted into the dropzone (reason `Paste`). */
    public fun paste(files: List<FileEntry>): List<FileRejection> = model.add(files, FileInputReason.Paste, ChangeSource.Keyboard)

    /** A drag entered/moved over the dropzone with [files] (`null` ends the drag); updates the dropzone state. */
    public fun drag(files: List<FileEntry>?) {
        model.drag(files)
    }

    /** Focuses the trigger. */
    public fun focus() {
        model.trigger.tryFocus()
    }

    /** Whether files are being dragged over a drop zone. */
    public val isDragging: Boolean get() = model.dragFiles != null

    /** Replaces all files, reporting [reason]; returns `false` when canceled or unchanged. */
    public fun setValue(files: List<FileEntry>, reason: FileInputReason = FileInputReason.Imperative): Boolean =
        model.replace(files, reason)

    /** Removes [file], reporting [reason]. */
    public fun remove(file: FileEntry, reason: FileInputReason = FileInputReason.Imperative): Boolean =
        model.remove(file, reason, ChangeSource.Programmatic)

    /** Empties the input, reporting [reason]. */
    public fun clear(reason: FileInputReason = FileInputReason.Imperative): Boolean = model.replace(emptyList(), reason)
}

/** Creates the controller handed to a [FileInput] (may be used by a trigger outside the root). */
@Composable
public fun rememberFileInputController(): Controller<FileInputApi> = rememberController()

@Stable
internal class FileModel {
    var value: List<FileEntry> by mutableStateOf(emptyList())
    var controlled: Boolean = false
    var dragFiles: List<FileEntry>? by mutableStateOf(null)
    var accept: String = ""
    var multiple: Boolean = false
    var directory: Boolean = false
    var capture: FileCapture? = null
    var maxFiles: Int? = null
    var minSize: Long? = null
    var maxSize: Long? = null
    var disabled: Boolean = false
    var validate: ((FileEntry, List<FileEntry>) -> List<String>)? = null
    var onChange: ((List<FileEntry>, FileInputChange, ChangeDetails<FileInputReason>) -> Unit)? = null
    var onReject: ((List<FileRejection>, ChangeDetails<FileInputReason>) -> Unit)? = null
    var onRequestFiles: ((FileRequest) -> Unit)? = null
    var platform: FilePlatform? = null
    var announce: (FileInputChange) -> Unit = {}
    val trigger: FocusRequester = FocusRequester()
    val roving: RovingGroup = RovingGroup(null, loop = false)
    val api: FileInputApi = FileInputApi(this)

    fun fileRequest(): FileRequest = FileRequest(accept, multiple || directory, directory, capture)

    fun request(): Boolean {
        if (disabled) return false
        val host = onRequestFiles
        val native = platform
        when {
            host != null -> host(fileRequest())
            native != null -> native.pickFiles(fileRequest()) { add(it, FileInputReason.Picker, ChangeSource.Programmatic) }
            else -> return false
        }
        return true
    }

    private fun commit(next: List<FileEntry>, change: FileInputChange, reason: FileInputReason, source: ChangeSource): Boolean {
        if (next == value && change.rejected.isEmpty()) return false
        val details = ChangeDetails(reason, source)
        if (next != value) {
            onChange?.invoke(next, change, details)
            if (details.canceled) return false
            if (!controlled) value = next
        }
        announce(change)
        if (change.rejected.isNotEmpty()) onReject?.invoke(change.rejected, ChangeDetails(reason, source))
        return next != value || !controlled
    }

    fun add(files: List<FileEntry>, reason: FileInputReason, source: ChangeSource): List<FileRejection> {
        if (disabled || files.isEmpty()) return emptyList()
        val isMultiple = multiple || directory
        val current = if (isMultiple) value else emptyList()
        val limit = maxFiles
        val capacity = if (!isMultiple) 1 else (limit?.let { (it - current.size).coerceAtLeast(0) } ?: Int.MAX_VALUE)
        val result = filterFiles(files, accept, minSize, maxSize, validate, capacity)
        val fresh = result.accepted.filter { f -> current.none { it.key == f.key } }
        val next = current + fresh
        val removed = value.filter { v -> next.none { it.key == v.key } }
        commit(next, FileInputChange(fresh, removed, result.rejected), reason, source)
        return result.rejected
    }

    fun replace(files: List<FileEntry>, reason: FileInputReason): Boolean {
        if (disabled) return false
        val removed = value.filter { v -> files.none { it.key == v.key } }
        val added = files.filter { f -> value.none { it.key == f.key } }
        return commit(files, FileInputChange(added, removed, emptyList()), reason, ChangeSource.Programmatic)
    }

    fun remove(file: FileEntry, reason: FileInputReason, source: ChangeSource): Boolean {
        if (disabled) return false
        val next = value.filter { it.key != file.key }
        if (next.size == value.size) return false
        return commit(next, FileInputChange(emptyList(), listOf(file), emptyList()), reason, source)
    }

    fun drag(files: List<FileEntry>?) {
        dragFiles = if (disabled) null else files
    }

    fun dropzone(): FileInputDropzoneState {
        val dragged = dragFiles
        if (dragged == null) return FileInputDropzoneState(false, false, false, disabled)
        // Files the platform can't read before the drop: dragging, neither accepted nor rejected.
        if (dragged.isEmpty()) return FileInputDropzoneState(true, false, false, disabled)
        val isMultiple = multiple || directory
        val capacity = if (!isMultiple) 1 else (maxFiles?.let { (it - value.size).coerceAtLeast(0) } ?: Int.MAX_VALUE)
        val result = filterFiles(dragged, accept, minSize, maxSize, validate, capacity)
        val accepting = result.accepted.isNotEmpty()
        return FileInputDropzoneState(true, accepting, !accepting, disabled)
    }
}

/**
 * A `FileInputTrigger` outside its file input (in a toolbar...), connected by the [controller] passed to both.
 * [disabled] is its own; a disabled file input ignores it too.
 */
@Composable
public fun FileInputTrigger(
    controller: Controller<FileInputApi>,
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
    render: PartRender<Unit>? = null,
    content: @Composable () -> Unit,
) {
    val interaction = rememberInteractionState(disabled = disabled)
    PartElement(
        render = render,
        state = Unit,
        library = modifier,
        wiring = Modifier
            .uiSlot("file-input-trigger")
            .interactionTracking(interaction, focusable = false)
            .uiPress(enabled = !disabled) { controller.target?.open() }
            .semantics {
                role = Role.Button
                if (disabled) disabled()
            },
        content = content,
    )
}

/** Parts of a [FileInput]. */
@UiPartScope
public class FileInputScope internal constructor(private val model: FileModel, private val required: Boolean, private val invalid: Boolean = false) {
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: FileInputApi get() = model.api

    private fun info(): FileInputState = FileInputState(model.value, model.disabled, required, model.dragFiles != null, invalid)

    /** `FileInputTrigger`: a button that opens the picker (`onRequestFiles`, or the [LocalFilePlatform]). */
    @Composable
    public fun FileInputTrigger(
        modifier: Modifier = Modifier,
        render: PartRender<FileInputState>? = null,
        content: @Composable (FileInputState) -> Unit,
    ) {
        val interaction = rememberInteractionState(disabled = model.disabled)
        val state = info()
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("file-input-trigger")
                .interactionTracking(interaction, focusable = false)
                .fieldControl(disabled = model.disabled, required = required, invalid = invalid, onPress = { model.request() })
                .focusRequester(model.trigger)
                .uiPress(enabled = !model.disabled) { model.request() }
                .semantics {
                    role = Role.Button
                    if (model.disabled) disabled()
                },
            content = { content(state) },
        )
    }

    /**
     * `FileInputDropzone`: the area files are dropped or pasted on. With a [LocalFilePlatform] it takes drops and
     * Ctrl/Cmd+V pastes itself; without one the host wires its events to [FileInputApi.drag], [FileInputApi.drop] and
     * [FileInputApi.paste]. The state tells whether the dragged files would be accepted.
     */
    @Composable
    public fun FileInputDropzone(
        modifier: Modifier = Modifier,
        render: PartRender<FileInputDropzoneState>? = null,
        content: @Composable (FileInputDropzoneState) -> Unit,
    ) {
        val platform = LocalFilePlatform.current
        val state = model.dropzone()
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("file-input-dropzone")
                .dropFiles({ model }, platform)
                .pasteFiles({ model }, platform),
            content = { content(state) },
        )
    }

    /**
     * `FileInputList`: the chosen files. The list is one tab stop; arrows, Home and End move between items, Delete and
     * Backspace remove the focused file (Backspace moves focus to the next item).
     */
    @Composable
    public fun FileInputList(
        modifier: Modifier = Modifier,
        render: PartRender<List<FileEntry>>? = null,
        content: @Composable FileInputListScope.(List<FileEntry>) -> Unit,
    ) {
        val files = model.value
        val scope = remember(model) { FileInputListScope(model) }
        PartElement(
            render = render,
            state = files,
            library = modifier,
            wiring = Modifier
                .uiSlot("file-input-list")
                .semantics { collectionInfo = CollectionInfo(rowCount = files.size, columnCount = 1) },
            content = { scope.content(files) },
        )
    }
}

/** Parts of a [FileInputScope.FileInputList]. */
@UiPartScope
public class FileInputListScope internal constructor(private val model: FileModel) {
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: FileInputApi get() = model.api

    /** `FileInputItem` for [file] at [index]. */
    @Composable
    public fun FileInputItem(
        file: FileEntry,
        index: Int,
        modifier: Modifier = Modifier,
        render: PartRender<FileInputItemState>? = null,
        content: @Composable FileInputItemScope.(FileInputItemState) -> Unit,
    ) {
        val interaction = rememberInteractionState(disabled = model.disabled)
        val scope = remember(model, file) { FileInputItemScope(model, file) }
        val state = FileInputItemState(file, index, model.disabled, interaction.value)
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("file-input-item")
                // What `file-input.removeFile` names it by.
                .agentPart(value = agentItemValue(file.key), fallbackName = file.name)
                .agentOption(model, file.key)
                .interactionTracking(interaction, focusable = false)
                .rovingItem(model.roving, file.key, !model.disabled)
                .focusable(enabled = !model.disabled)
                .onPreviewKeyEvent { event ->
                    if (model.disabled || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.key != Key.Delete && event.key != Key.Backspace) return@onPreviewKeyEvent false
                    val files = model.value
                    val position = files.indexOfFirst { it.key == file.key }
                    val neighbour = files.getOrNull(position + 1) ?: files.getOrNull(position - 1)
                    if (model.remove(file, FileInputReason.RemovePress, ChangeSource.Keyboard) && neighbour != null) {
                        model.roving.focus(neighbour.key)
                    }
                    true
                }
                .semantics { contentDescription = "${relativePath(file)}, ${formatFileSize(file.size)}" },
            content = { scope.content(state) },
        )
    }
}

/** Parts of a [FileInputListScope.FileInputItem]. */
@UiPartScope
public class FileInputItemScope internal constructor(private val model: FileModel, private val file: FileEntry) {
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: FileInputApi get() = model.api

    /** `FileInputItemRemove`: removes this file (reason `RemovePress`); not in the tab order; named after its file. */
    @Composable
    public fun FileInputItemRemove(
        modifier: Modifier = Modifier,
        render: PartRender<FileInputItemRemoveState>? = null,
        content: @Composable (FileInputItemRemoveState) -> Unit,
    ) {
        val interaction = rememberInteractionState(disabled = model.disabled)
        val state = FileInputItemRemoveState(file, model.disabled, interaction.value)
        val strings = LocalScreenReaderStrings.current
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("file-input-item-remove")
                .interactionTracking(interaction, focusable = false)
                .uiPress(enabled = !model.disabled, focusEnabled = false) { source ->
                    model.remove(file, FileInputReason.RemovePress, source)
                }
                .semantics {
                    role = Role.Button
                    contentDescription = strings.removeFile(relativePath(file))
                    if (model.disabled) disabled()
                },
            content = { content(state) },
        )
    }
}

/** Details of a [FileInput] change. */
public class FileInputChangeDetails(
    reason: FileInputReason,
    source: ChangeSource,
    /** The files added, removed and rejected. */
    public val change: FileInputChange,
) : ChangeDetails<FileInputReason>(reason, source)

/**
 * ui-sdk `FileInput`: the root validates and holds the chosen files
 * ([accept], [multiple], [directory], [maxFiles], [minSize]/[maxSize], [validate]; order: type, size, validate,
 * `maxFiles`) and exposes the parts. Compose has no common file picker: either provide a [LocalFilePlatform] (picker,
 * drop and paste then work by themselves; [rememberFilePlatform]), or open your own picker in [onRequestFiles] (called by
 * `FileInputTrigger`/the controller's `open()`, and winning over the platform's) and hand the result back with
 * [FileInputApi.addFiles]; drop and paste events then go through [FileInputApi.drop]/[FileInputApi.paste].
 *
 * [onValueChange] reports `(files, change, details)` with a [FileInputReason] (callback first, cancelable);
 * [onReject] reports rejected files. Without [multiple] a new file replaces the current one. [value] makes it
 * controlled. Changes are spoken through `LocalAnnouncer` with the [announcement] message (`null` for [fileInputAnnouncement]; return `null` from it for silence).
 *
 * The root and every part that emits an element take a `render` that draws it with an element of the app (see
 * [PartRender]), and the part scopes carry the
 * [FileInputApi] of this instance as `api`, for parts the app writes on them.
 *
 * For agents the root declares the named actions `removeFile(item…)` (the files shown as `FileInputItem`), `clear` and
 * `open` (the picker, for the person to choose in), off until the app's policy lists them (`file-input.open`). None of
 * them can add a file, and `clear` keeps the files whose `FileInputItem` is hidden from the agent. All are refused while the input is disabled; changes report [FileInputReason.Imperative] and
 * `ChangeSource.Agent`.
 */
@Composable
public fun FileInput(
    modifier: Modifier = Modifier,
    value: List<FileEntry>? = null,
    defaultValue: List<FileEntry> = emptyList(),
    onValueChange: ((List<FileEntry>, FileInputChangeDetails) -> Unit)? = null,
    onReject: ((List<FileRejection>, ChangeDetails<FileInputReason>) -> Unit)? = null,
    onRequestFiles: ((FileRequest) -> Unit)? = null,
    accept: String = "",
    multiple: Boolean = false,
    directory: Boolean = false,
    capture: FileCapture? = null,
    maxFiles: Int? = null,
    minSize: Long? = null,
    maxSize: Long? = null,
    validate: ((file: FileEntry, accepted: List<FileEntry>) -> List<String>)? = null,
    announcement: ((FileInputChange) -> String?)? = null,
    disabled: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<FileInputApi>? = null,
    name: String? = null,
    render: PartRender<FileInputState>? = null,
    content: @Composable FileInputScope.(FileInputState) -> Unit,
) {
    val isInvalid = fieldInvalid(invalid)
    val model = remember { FileModel().also { it.value = value ?: defaultValue } }
    model.controlled = value != null
    if (value != null && model.value != value) model.value = value
    model.accept = accept
    model.multiple = multiple
    model.directory = directory
    model.capture = capture
    model.maxFiles = maxFiles
    model.minSize = minSize
    model.maxSize = maxSize
    model.validate = validate
    model.disabled = fieldDisabled(disabled)
    model.onChange = onValueChange?.let { callback ->
        { next, change, details ->
            val out = FileInputChangeDetails(details.reason, details.source, change)
            callback(next, out)
            if (out.canceled) details.cancel()
        }
    }
    model.onReject = onReject
    model.onRequestFiles = onRequestFiles
    model.platform = LocalFilePlatform.current
    val announcer = LocalAnnouncer.current
    val strings = LocalScreenReaderStrings.current
    model.announce = { change -> (if (announcement != null) announcement(change) else fileInputAnnouncement(change, strings))?.let { val _ = announcer?.announce(it) } }
    controller?.AttachEffect(model.api)
    FormControlEffect(
        values = { model.value },
        name = name,
        disabled = model.disabled,
        required = required,
        onReset = {
            resetTarget(model.controlled, defaultValue, emptyList())?.let { model.replace(it, FileInputReason.Reset) }
        },
        onRestore = { values -> model.replace(values.filterIsInstance<FileEntry>(), FileInputReason.Restore) },
        focus = { model.trigger.tryFocus() },
    )
    val scope = remember(model, required, isInvalid) { FileInputScope(model, required, isInvalid) }
    val state = FileInputState(model.value, model.disabled, required, model.dragFiles != null, isInvalid)
    val gate = rememberAgentActionGate(disabled = model.disabled, readOnly = false)
    val actions = remember(model, gate) { fileActions(gate, model) }
    val wiring = Modifier.uiSlot("file-input").agentActions(actions)
    PartElement(render, state, library = modifier, wiring = wiring, content = { scope.content(state) })
}

/** The named actions of a file input. None takes a file or a path: what is chosen stays the person's choice. */
private fun fileActions(gate: AgentActionGate, model: FileModel): List<AgentAction> {
    /** One change for all of them: a controlled input has the old list until its owner passes the new one. */
    fun keep(files: List<FileEntry>): String? =
        agentChange(files.size == model.value.size) { model.replace(files, FileInputReason.Imperative) }
    return listOf(
        gate.action("removeFile", AgentArg("item", item = true, rest = true)) { values ->
            withAgentItems(values, model.value.map { it.key }, disabled = { agentHides(model, it) }, multiple = true) { chosen ->
                keep(model.value.filterNot { it.key in chosen })
            }
        },
        gate.action("clear", unnamedItems = true) { keep(model.value.filter { agentHides(model, it.key) }) },
        gate.action("open") { if (model.request()) null else AgentRefusal.UNAVAILABLE },
    )
}
