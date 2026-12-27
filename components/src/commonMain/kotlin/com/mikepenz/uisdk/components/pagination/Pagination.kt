package com.mikepenz.uisdk.components.pagination

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentNumberArg
import com.mikepenz.uisdk.components.common.agentNumberOrNull
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState

/** Why the page of a [Pagination] changed. */
public enum class PaginationReason { ItemPress, PreviousPress, NextPress, FirstPress, LastPress, Imperative }

/** State of the [Pagination] root and list: the current [page], the [pageCount] and the window [items]. */
public data class PaginationState(
    val page: Int,
    val pageCount: Int,
    val items: List<PaginationEntry>,
    val disabled: Boolean,
)

/** State of a [PaginationScope.PaginationLink]: [current] marks the current page; [href] is `getHref(page)`. */
public data class PaginationLinkState(
    val page: Int,
    val current: Boolean,
    val disabled: Boolean,
    val href: String?,
    val interaction: InteractionState,
)

/** State of a step ([PaginationScope.PaginationPrevious] and friends): [disabled] at the end it steps towards. */
public data class PaginationStepState(val target: Int, val disabled: Boolean, val interaction: InteractionState) {
    /** The page the step leads to, under its ui-sdk name (same as [target]). */
    val page: Int get() = target
}

/**
 * Imperative API of a [Pagination]. It pages a disabled pagination too: `disabled` stops the user, not the app. Write
 * methods return `false` when canceled or when there is nowhere to go.
 */
@Stable
public class PaginationApi internal constructor(private val model: PaginationModel) {
    /** Current page. */
    public val page: Int get() = model.page

    /** Number of pages. */
    public val pageCount: Int get() = model.pageCount

    /** Goes to [page] (clamped), reporting [reason]. */
    public fun setPage(page: Int, reason: PaginationReason = PaginationReason.Imperative): Boolean =
        model.write(page, reason, ChangeSource.Programmatic)

    /** Next page. */
    public fun next(reason: PaginationReason = PaginationReason.Imperative): Boolean = setPage(model.page + 1, reason)

    /** Previous page. */
    public fun previous(reason: PaginationReason = PaginationReason.Imperative): Boolean = setPage(model.page - 1, reason)

    /** First page. */
    public fun first(reason: PaginationReason = PaginationReason.Imperative): Boolean = setPage(1, reason)

    /** Last page. */
    public fun last(reason: PaginationReason = PaginationReason.Imperative): Boolean = setPage(model.pageCount, reason)
}

/** Creates the controller handed to a [Pagination]. */
@Composable
public fun rememberPaginationController(): Controller<PaginationApi> = rememberController()

@Stable
internal class PaginationModel(private val state: ControllableState<Int, PaginationReason>) {
    var pageCount: Int = 1
    var disabled: Boolean = false
    var siblings: Int = 1
    var boundaries: Int = 1
    val page: Int get() = state.value.coerceIn(1, pageCount)

    /** A change made by the user (a part, or an agent acting as one): refused while disabled. */
    fun go(target: Int, reason: PaginationReason, source: ChangeSource): Boolean = !disabled && write(target, reason, source)

    /** A change made by the app through the controller. */
    fun write(target: Int, reason: PaginationReason, source: ChangeSource): Boolean {
        val clamped = target.coerceIn(1, pageCount)
        return clamped != page && state.change(clamped, reason, source)
    }
}

/** A page number, `first`, `previous`, `next` or `last`. */
private fun PaginationModel.agentSet(values: List<String>): String? {
    val text = values.singleOrNull()?.trim()?.lowercase().orEmpty()
    val target = when (text) {
        "first" -> 1
        "previous" -> page - 1
        "next" -> page + 1
        "last" -> pageCount
        else -> text.toIntOrNull()
    }
    if (target == null || target !in 1..pageCount) return "takes a page from 1 to $pageCount, first, previous, next or last"
    return if (target == page || go(target, PaginationReason.Imperative, ChangeSource.Programmatic)) null else "refused"
}

/** Parts of a [Pagination]. */
private fun paginationActions(
    gate: AgentActionGate,
    model: PaginationModel,
    state: ControllableState<Int, PaginationReason>,
): List<AgentAction> {
    /** To [target], unless that is where it is. */
    fun go(target: Int): String? = if (target == model.page) null else state.agentRequest(target, PaginationReason.Imperative)

    fun step(delta: Int): String? {
        val target = model.page + delta
        return if (target in 1..model.pageCount) go(target) else AgentRefusal.UNAVAILABLE
    }

    return listOf(
        gate.action("setPage", agentNumberArg("page"), unnamedItems = true) { values ->
            val page = agentNumberOrNull(values.single())!!
            when {
                page < 1 || page > model.pageCount -> AgentRefusal.OUT_OF_RANGE
                page % 1.0 != 0.0 -> AgentRefusal.OFF_STEP
                else -> go(page.toInt())
            }
        },
        gate.action("next") { step(1) },
        gate.action("previous") { step(-1) },
        gate.action("first") { go(1) },
        gate.action("last") { go(model.pageCount) },
    )
}

@UiPartScope
public class PaginationScope internal constructor(
    private val model: PaginationModel,
    private val getHref: ((Int) -> String)?,
) {
    /** The controller API of this pagination, for parts of your own. */
    public val api: PaginationApi = PaginationApi(model)

    /**
     * `PaginationList`: the list of items; [content] receives the window entries (pages and ellipses) to map to
     * [PaginationItem]/[PaginationEllipsis] parts. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun PaginationList(
        modifier: Modifier = Modifier,
        render: PartRender<List<PaginationEntry>>? = null,
        content: @Composable PaginationScope.(items: List<PaginationEntry>) -> Unit,
    ) {
        val items = paginationRange(model.page, model.pageCount, model.siblings, model.boundaries)
        PartElement(render, items, library = modifier, wiring = Modifier.uiSlot("pagination-list"), content = { content(items) })
    }

    /**
     * `PaginationItem`: a list entry wrapper. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun PaginationItem(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("pagination-item"), content = content)
    }

    /**
     * `PaginationLink` to [page]: Enter/Space/click go there; the current page is marked `selected`.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun PaginationLink(
        page: Int,
        modifier: Modifier = Modifier,
        render: PartRender<PaginationLinkState>? = null,
        content: @Composable (PaginationLinkState) -> Unit,
    ) {
        val current = model.page == page
        val strings = LocalScreenReaderStrings.current
        val interaction = rememberInteractionState(disabled = model.disabled)
        val state = PaginationLinkState(page, current, model.disabled, getHref?.invoke(page), interaction.value)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("pagination-link")
                .agentPart(name = page.toString())
                .interactionTracking(interaction, focusable = false)
                .uiPress(enabled = !model.disabled, focusEnabled = true) { model.go(page, PaginationReason.ItemPress, it) }
                .semantics {
                    role = Role.Button
                    selected = current
                    if (current) stateDescription = strings.currentPage
                    if (model.disabled) disabled()
                },
            content = { content(state) },
        )
    }

    @Composable
    private fun Step(
        slot: String,
        target: Int,
        reason: PaginationReason,
        modifier: Modifier,
        render: PartRender<PaginationStepState>?,
        content: @Composable (PaginationStepState) -> Unit,
    ) {
        val clamped = target.coerceIn(1, model.pageCount)
        val atEnd = model.disabled || model.page == clamped
        val interaction = rememberInteractionState(disabled = atEnd)
        val requester = remember { FocusRequester() }
        val state = PaginationStepState(clamped, atEnd, interaction.value)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot(slot)
                .focusRequester(requester)
                .interactionTracking(interaction, focusable = false)
                .uiPress(enabled = !atEnd, focusEnabled = true) { model.go(clamped, reason, it) }
                .semantics {
                    role = Role.Button
                    if (atEnd) disabled()
                },
            content = { content(state) },
        )
    }

    /**
     * `PaginationPrevious`: steps back one page; at the first page it is disabled but stays focusable.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun PaginationPrevious(
        modifier: Modifier = Modifier,
        render: PartRender<PaginationStepState>? = null,
        content: @Composable (PaginationStepState) -> Unit,
    ) {
        Step("pagination-previous", model.page - 1, PaginationReason.PreviousPress, modifier, render, content)
    }

    /**
     * `PaginationNext`: steps forward one page; at the last page it is disabled but stays focusable.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun PaginationNext(
        modifier: Modifier = Modifier,
        render: PartRender<PaginationStepState>? = null,
        content: @Composable (PaginationStepState) -> Unit,
    ) {
        Step("pagination-next", model.page + 1, PaginationReason.NextPress, modifier, render, content)
    }

    /**
     * `PaginationFirst`: jumps to page 1. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun PaginationFirst(
        modifier: Modifier = Modifier,
        render: PartRender<PaginationStepState>? = null,
        content: @Composable (PaginationStepState) -> Unit,
    ) {
        Step("pagination-first", 1, PaginationReason.FirstPress, modifier, render, content)
    }

    /**
     * `PaginationLast`: jumps to the last page. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun PaginationLast(
        modifier: Modifier = Modifier,
        render: PartRender<PaginationStepState>? = null,
        content: @Composable (PaginationStepState) -> Unit,
    ) {
        Step("pagination-last", model.pageCount, PaginationReason.LastPress, modifier, render, content)
    }

    /**
     * `PaginationEllipsis`: a gap marker, hidden from assistive technology. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun PaginationEllipsis(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(
            render,
            Unit,
            library = modifier,
            wiring = Modifier.uiSlot("pagination-ellipsis").clearAndSetSemantics {
                uiSlot = "pagination-ellipsis"
                contentDescription = ""
            },
            content = content,
        )
    }
}

/**
 * ui-sdk `Pagination` (a navigation landmark). [page]/[defaultPage] (1-based) control the current page,
 * [onPageChange] reports `(page, details)` with a [PaginationReason] (cancelable). The page count is [pageCount] or
 * `ceil(total / pageSize)`; [siblings]/[boundaries] shape the window. [getHref] makes links expose an `href` in their state.
 * [disabled] stops every page and step from changing the page; the controller still does.
 * [render] draws the element of the pagination instead ([PartRender]).
 *
 * For agents it declares the named actions `setPage(page)`, `next`, `previous`, `first` and `last`, each off until the
 * app's policy lists it (`pagination.next`). They are refused when the pagination is disabled, past the ends and when the
 * change is canceled; they report [PaginationReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun Pagination(
    modifier: Modifier = Modifier,
    page: Int? = null,
    defaultPage: Int = 1,
    onPageChange: ((Int, ChangeDetails<PaginationReason>) -> Unit)? = null,
    pageCount: Int? = null,
    total: Int? = null,
    pageSize: Int = 10,
    siblings: Int = 1,
    boundaries: Int = 1,
    getHref: ((Int) -> String)? = null,
    disabled: Boolean = false,
    controller: Controller<PaginationApi>? = null,
    render: PartRender<PaginationState>? = null,
    content: @Composable PaginationScope.(PaginationState) -> Unit,
) {
    val state = rememberControllable(page, defaultPage, onPageChange)
    state.editable = { !disabled }
    state.observedKey = "page"
    val model = remember(state) { PaginationModel(state) }
    model.pageCount = (pageCount ?: total?.let { (it + pageSize - 1) / pageSize } ?: 1).coerceAtLeast(1)
    model.disabled = disabled
    model.siblings = siblings
    model.boundaries = boundaries
    val scope = remember(model, getHref) { PaginationScope(model, getHref) }
    controller?.AttachEffect(remember(model) { scope.api })
    val gate = rememberAgentActionGate(disabled = disabled, readOnly = false)
    val actions = paginationActions(gate, model, state)
    val current = PaginationState(model.page, model.pageCount, paginationRange(model.page, model.pageCount, siblings, boundaries), disabled)
    PartElement(
        render,
        current,
        library = modifier,
        wiring = Modifier.uiSlot("pagination").agentActions(actions).agentPart(value = model.page.toString(), set = model::agentSet),
        content = { scope.content(current) },
    )
}
