package com.mikepenz.uisdk.components.rating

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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentNumber
import com.mikepenz.uisdk.components.common.agentNumberArg
import com.mikepenz.uisdk.components.common.agentNumberOrNull
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.submitFormOnEnter
import com.mikepenz.uisdk.components.form.tryFocus
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.rating.RatingItemFill
import com.mikepenz.uisdk.core.rating.RatingKey
import com.mikepenz.uisdk.core.rating.RatingMachine
import com.mikepenz.uisdk.core.rating.RatingReason
import com.mikepenz.uisdk.core.rating.createRating
import com.mikepenz.uisdk.core.rating.defaultRatingLabel

/** State of the [Rating] root: the [value] (score or `null`), the hover-[highlighted] score and the flags. */
public data class RatingState(
    val value: Double?,
    val highlighted: Double?,
    val max: Int,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val invalid: Boolean = false,
)

/** State of a [RatingScope.RatingItem]: the core item state ([fill] 0..1, [checked], [highlighted]) plus interaction. */
public data class RatingItemState(val item: RatingItemFill, val interaction: InteractionState) {
    /** Share of the star covered by the shown score (`--rating-fill`). */
    val fill: Double get() = item.fill

    /** The star is the one the score ends in. */
    val checked: Boolean get() = item.checked

    /** The star is covered by the hover preview. */
    val highlighted: Boolean get() = item.highlighted

    /** The star is covered completely (`data-filled`). */
    val filled: Boolean get() = item.filled

    /** The star is covered partially (`data-partial`). */
    val partial: Boolean get() = item.partial
}

internal data class RatingConfig(
    val max: Int,
    val step: Double,
    val deselectable: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val loop: Boolean,
    val previewOnHover: Boolean,
)

@Stable
internal class RatingRuntime {
    val revision: Revision = Revision()
    lateinit var state: RatingMachine
    var config: RatingConfig? = null
    var syncedInput: Double? = null
    var hasSynced: Boolean = false
    var syncedResult: Double? = null
    var reporter: ChangeReporter? = null
    var onChange: ((Double?, ChangeDetails<RatingReason>) -> Unit)? = null
    val focusRequester: FocusRequester = FocusRequester()

    /** `getValueLabel`; state, so a new one renames the stars. */
    var valueLabel: (Double, Int) -> String by mutableStateOf(::defaultRatingLabel)

    fun <T> mutate(block: (RatingMachine) -> T): T {
        val result = block(state)
        revision.bump()
        return result
    }
}

/** Imperative API of a [Rating] (ui-sdk `createRatingController`). */
@Stable
public class RatingApi internal constructor(private val runtime: RatingRuntime) {
    /** Current score, `null` when unrated. */
    public val value: Double? get() = runtime.state.value

    /** Sets the score, reporting [reason]; `false` for a score no star shows, when canceled or unchanged. */
    public fun setValue(score: Double?, reason: RatingReason = RatingReason.Imperative): Boolean =
        runtime.mutate { it.setValue(score, reason) }

    /** Focuses the rating. */
    public fun focus() {
        try {
            runtime.focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }
}

private fun RatingRuntime.agentSet(values: List<String>): String? {
    val text = values.singleOrNull()?.trim()?.substringBefore(" of ") ?: return "takes one score"
    val score = if (text.isEmpty()) null else text.toDoubleOrNull() ?: return "takes a number"
    if (score == state.value) return null
    return if (mutate { it.setValue(score) }) null else "refused: no star shows that score"
}

/** Creates the controller handed to a [Rating]. */
@Composable
public fun rememberRatingController(): Controller<RatingApi> = rememberController()

/** Parts of a [Rating]. */
@UiPartScope
public class RatingScope internal constructor(private val runtime: RatingRuntime, private val rtl: Boolean) {
    /** The controller API of this rating, for parts of your own. */
    public val api: RatingApi = RatingApi(runtime)

    /**
     * `RatingItem` number [index] (0-based star). Pressing it scores the star (the left/right half when `step` is
     * fractional); hovering previews the score. [content] draws the star from [RatingItemState.fill].
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun RatingItem(
        index: Int,
        modifier: Modifier = Modifier,
        render: PartRender<RatingItemState>? = null,
        content: @Composable (RatingItemState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val interaction = rememberInteractionState(disabled = state.disabled)
        val width = remember { IntArray(1) }
        val item = state.items.getOrNull(index) ?: return
        fun within(x: Float): Double {
            val w = width[0].coerceAtLeast(1)
            val f = (x / w).toDouble().coerceIn(0.0, 1.0)
            return if (rtl) 1.0 - f else f
        }
        val interactive = !state.disabled && !state.readOnly
        val score = state.scores.firstOrNull { it > index && it <= index + 1.0 + 1e-9 }
        val current = RatingItemState(item, interaction.value)
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier
                .uiSlot("rating-item")
                .onSizeChanged { width[0] = it.width }
                .interactionTracking(interaction, focusable = false)
                .pointerInput(state, interactive) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            val touch = change.type == PointerType.Touch
                            when (event.type) {
                                PointerEventType.Move, PointerEventType.Enter ->
                                    if (interactive && !touch) runtime.mutate { it.hover(index, within(change.position.x), false) }
                                PointerEventType.Exit -> if (interactive) runtime.mutate { it.leave() }
                                PointerEventType.Release -> if (interactive && change.pressed.not()) {
                                    val picked = state.scoreAt(index, within(change.position.x))
                                    runtime.mutate { it.select(picked, change.type.toChangeSource()) }
                                    if (touch) runtime.mutate { it.leave() }
                                    runCatchingFocus(runtime)
                                }
                                else -> Unit
                            }
                        }
                    }
                }
                .semantics {
                    role = Role.RadioButton
                    selected = item.checked
                    if (!interactive) disabled()
                    if (score != null && interactive) {
                        onClick {
                            runtime.mutate { it.select(score, ChangeSource.Virtual) }
                            true
                        }
                    }
                    contentDescription = runtime.valueLabel(score ?: (index + 1.0), state.max)
                },
            content = { content(current) },
        )
    }
}

private fun runCatchingFocus(runtime: RatingRuntime) {
    try {
        runtime.focusRequester.requestFocus()
    } catch (_: IllegalStateException) {
        // Not composed.
    }
}

/**
 * ui-sdk `Rating`: a radio group of stars with scores `step, 2*step ... max`. [value] makes it controlled
 * (`Controlled(null)` is an empty rating, see [Controlled]); otherwise [defaultValue] seeds it.
 *
 * The group is one tab stop. Arrow keys check the adjacent score and stop at the ends unless [loop]; Space checks the
 * focused score, or clears it when [deselectable]; Enter is left alone. [readOnly] shows any score (an average) as an
 * image named by [getValueLabel]. [previewOnHover] highlights the hovered score (never for touch).
 *
 * [getValueLabel] only shapes what a screen reader reads: the name of each star, of the current score and of a
 * read-only rating. [render] draws the element of the rating instead ([PartRender]).
 *
 * For agents it declares the named action `setValue(number)`, off until the app's policy lists `rating.setValue`. It is
 * refused when the rating is disabled or read-only, for a score no star shows and when the change is canceled; it reports
 * [RatingReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun Rating(
    modifier: Modifier = Modifier,
    value: Controlled<Double?>? = null,
    defaultValue: Double? = null,
    onValueChange: ((Double?, ChangeDetails<RatingReason>) -> Unit)? = null,
    max: Int = 5,
    step: Double = 1.0,
    deselectable: Boolean = false,
    loop: Boolean = false,
    previewOnHover: Boolean = true,
    getValueLabel: (Double, Int) -> String = ::defaultRatingLabel,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<RatingApi>? = null,
    name: String? = null,
    render: PartRender<RatingState>? = null,
    content: @Composable RatingScope.(RatingState) -> Unit,
) {
    val controlled = value != null
    val current = value?.value
    val runtime = remember { RatingRuntime() }
    runtime.reporter = rememberChangeReporter()
    val off = fieldDisabled(disabled)
    val isInvalid = fieldInvalid(invalid)
    runtime.reporter?.editable = { !off && !readOnly }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val config = RatingConfig(max, step, deselectable, off, readOnly, loop, previewOnHover)
    runtime.onChange = onValueChange
    runtime.valueLabel = getValueLabel
    if (runtime.config != config) {
        val initial = if (runtime.config != null) runtime.state.value else if (controlled) current else defaultValue
        runtime.state = createRating(
            max = max,
            step = step,
            initialValue = initial,
            deselectable = deselectable,
            disabled = off,
            readOnly = readOnly,
            loop = loop,
            previewOnHover = previewOnHover,
            onValueChange = { v, d ->
                val previous = runtime.state.value
                runtime.onChange?.invoke(v, d)
                runtime.reporter?.reportRequest(v, previous, d, current = { runtime.state.value }, apply = { t -> runtime.mutate { it.restore(t) } })
            },
        )
        runtime.config = config
    }
    if (controlled &&
        runtime.state.value != current &&
        !(runtime.hasSynced && runtime.syncedInput == current && runtime.state.value == runtime.syncedResult)
    ) {
        runtime.state.syncValue(current)
        runtime.hasSynced = true
        runtime.syncedInput = current
        runtime.syncedResult = runtime.state.value
        runtime.revision.bump()
    }
    runtime.revision.read()
    val scope = remember(runtime, rtl) { RatingScope(runtime, rtl) }
    controller?.AttachEffect(remember(runtime) { scope.api })
    FormControlEffect(
        values = {
            runtime.revision.read()
            listOfNotNull(runtime.state.value)
        },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            if (!controlled || defaultValue != null) runtime.mutate { it.reset(defaultValue) }
        },
        onRestore = { values -> runtime.mutate { it.restore((values.firstOrNull() as? Number)?.toDouble()) } },
        focus = { runtime.focusRequester.tryFocus() },
    )
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = listOf(
        gate.action("setValue", agentNumberArg("number"), unnamedItems = true) { values ->
            val score = agentNumberOrNull(values.single())!!
            val scores = runtime.state.scores
            when {
                score < scores.first() || score > scores.last() -> AgentRefusal.OUT_OF_RANGE
                score !in scores -> AgentRefusal.OFF_STEP
                else -> agentChange(isThere = runtime.state.value == score) {
                    runtime.mutate { it.setValue(score, RatingReason.Imperative) }
                }
            }
        },
    )
    val state = runtime.state
    val info = RatingState(state.value, state.highlighted, max, off, readOnly, required, isInvalid)
    val label = state.valueLabel(getValueLabel)
    val interactive = !off && !readOnly
    val keyModifier = Modifier.onPreviewKeyEvent { event ->
        if (!interactive || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val ratingKey = when (event.key) {
            Key.DirectionRight -> if (rtl) RatingKey.ArrowLeft else RatingKey.ArrowRight
            Key.DirectionLeft -> if (rtl) RatingKey.ArrowRight else RatingKey.ArrowLeft
            Key.DirectionUp -> RatingKey.ArrowUp
            Key.DirectionDown -> RatingKey.ArrowDown
            Key.Spacebar, Key.DirectionCenter -> RatingKey.Space
            Key.MoveHome -> RatingKey.Home
            Key.MoveEnd -> RatingKey.End
            else -> return@onPreviewKeyEvent false
        }
        runtime.mutate { it.onKey(ratingKey) }
    }
    PartElement(
        render,
        info,
        library = modifier,
        wiring = Modifier
            .uiSlot("rating")
            .agentActions(actions)
            .agentPart(
                value = state.value?.let { "${agentNumber(it)} of $max" },
                set = if (readOnly) null else runtime::agentSet,
            )
            .submitFormOnEnter()
            .focusRequester(runtime.focusRequester)
            .fieldControl(disabled = off, required = required, invalid = isInvalid)
            .then(if (readOnly) Modifier else Modifier.focusable(enabled = !off).then(keyModifier))
            .then(
                if (readOnly) {
                    Modifier.clearAndSetSemantics {
                        uiSlot = "rating"
                        role = Role.Image
                        if (label != null) contentDescription = label
                    }
                } else {
                    Modifier
                        .uiRole(UiRole.RadioGroup, disabled = off)
                        .semantics { if (label != null) stateDescription = label }
                },
            ),
        content = { scope.content(info) },
    )
}
