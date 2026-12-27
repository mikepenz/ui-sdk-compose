package com.mikepenz.uisdk.components.carousel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.toSize
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.LayoutPartElement
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentNumberArg
import com.mikepenz.uisdk.components.common.agentNumberOrNull
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.roving.ItemRegistry
import com.mikepenz.uisdk.components.roving.OrderAxis
import com.mikepenz.uisdk.components.roving.RovingGroup
import com.mikepenz.uisdk.components.roving.onPreviewNav
import com.mikepenz.uisdk.components.roving.pressable
import com.mikepenz.uisdk.components.roving.rememberEntry
import com.mikepenz.uisdk.components.roving.rememberRovingGroup
import com.mikepenz.uisdk.components.roving.rovingItem
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.carousel.CarouselKey
import com.mikepenz.uisdk.core.carousel.CarouselOrientation
import com.mikepenz.uisdk.core.carousel.CarouselPageReason
import com.mikepenz.uisdk.core.carousel.CarouselPlayReason
import com.mikepenz.uisdk.core.carousel.CarouselState
import com.mikepenz.uisdk.core.carousel.createCarousel
import com.mikepenz.uisdk.core.carousel.isSlideInert
import com.mikepenz.uisdk.core.carousel.nearestPage
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.number.StepLayout
import com.mikepenz.uisdk.core.position.Align
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** State of the [Carousel] root; [pageCount] is `null` until the viewport and slides are measured. */
@Immutable
public data class CarouselRootState(
    val page: Int,
    val pageCount: Int?,
    val playing: Boolean,
    val paused: Boolean,
    val orientation: Orientation,
    val canPrevious: Boolean,
    val canNext: Boolean,
)

/** State of the viewport. */
@Immutable
public data class CarouselViewportState(val orientation: Orientation, val dragging: Boolean)

/** State of a slide: [index] is `-1` until measured, [active] when on the current page, [inView] when at least half visible. */
@Immutable
public data class CarouselSlideState(val index: Int, val active: Boolean, val inView: Boolean, val orientation: Orientation)

/** State of the Previous/Next buttons (a disabled button stays focusable and does nothing). */
@Immutable
public data class CarouselButtonState(val disabled: Boolean, val interaction: InteractionState)

/** State of the indicator group. */
@Immutable
public data class CarouselIndicatorGroupState(val page: Int, val pageCount: Int?)

/** State of an indicator: [page] is 1-based (0 until known). */
@Immutable
public data class CarouselIndicatorState(val page: Int, val selected: Boolean, val interaction: InteractionState)

/** State of the play toggle. */
@Immutable
public data class CarouselPlayToggleState(val playing: Boolean, val paused: Boolean, val interaction: InteractionState)

/** Imperative API of a carousel (ui-sdk `createCarouselController`); write methods return `false` when canceled or impossible. */
public class CarouselApi internal constructor(private val holder: CarouselHolder, private val scroll: () -> Double) {
    /** Current 1-based page. */
    public val page: Int get() = holder.core.page

    /** Number of pages, `null` until measured. */
    public val pageCount: Int? get() = holder.core.pageCount

    /** Shows [page] (1-based, reason [CarouselPageReason.Imperative]). */
    public fun setPage(page: Int, reason: CarouselPageReason = CarouselPageReason.Imperative): Boolean = holder.core.scrollTo(page, reason).also { holder.bump() }

    /** Next page (wraps with `loop`). */
    public fun next(reason: CarouselPageReason = CarouselPageReason.Imperative): Boolean = holder.core.moveBy(1, reason).also { holder.bump() }

    /** Previous page (wraps with `loop`). */
    public fun previous(reason: CarouselPageReason = CarouselPageReason.Imperative): Boolean = holder.core.moveBy(-1, reason).also { holder.bump() }

    /** Whether [next] can move. */
    public val canNext: Boolean get() = holder.core.canNext

    /** Whether [previous] can move. */
    public val canPrevious: Boolean get() = holder.core.canPrevious

    /**
     * How far the slides have scrolled, 0 on the first page to 1 on the last (ui-sdk `getProgress` /
     * `--carousel-progress`). Snapshot state that changes every frame: read it while drawing or laying out.
     */
    public val progress: Double get() = scroll()

    /** Progress 0..1 through the current autoplay interval. */
    public val autoplayProgress: Double get() = holder.core.progress

    /** Whether rotation is on. */
    public val isPlaying: Boolean get() = holder.core.playing

    /** Starts/stops rotation. */
    public fun setPlaying(playing: Boolean, reason: CarouselPlayReason = CarouselPlayReason.Imperative): Boolean =
        holder.core.setPlaying(playing, reason).also { holder.bump() }

    /** Starts rotation. */
    public fun play(reason: CarouselPlayReason = CarouselPlayReason.Imperative): Boolean = setPlaying(true, reason)

    /** Stops rotation. */
    public fun pause(reason: CarouselPlayReason = CarouselPlayReason.Imperative): Boolean = setPlaying(false, reason)
}

/** The carousels currently attached to a controller: what parts outside a [Carousel] render from. */
private val attachedCarousels = mutableStateMapOf<Controller<CarouselApi>, CarouselContext>()

private val carouselListeners = HashMap<Controller<CarouselApi>, MutableList<() -> Unit>>()

private fun notifyListeners(controller: Controller<CarouselApi>?) {
    if (controller != null) carouselListeners[controller]?.toList()?.forEach { it() }
}

/**
 * Calls [listener] when the carousel behind this controller changes page or rotation, attaches or detaches (ui-sdk
 * `controller.subscribe`). Returns the function that unsubscribes; call it, the listener is held until then.
 * In composition read [state] instead.
 */
public fun Controller<CarouselApi>.subscribe(listener: () -> Unit): () -> Unit {
    carouselListeners.getOrPut(this) { mutableListOf() }.add(listener)
    return {
        carouselListeners[this]?.let {
            it.remove(listener)
            if (it.isEmpty()) carouselListeners.remove(this)
        }
    }
}

/** The state of the attached carousel as snapshot state, so anything reading it follows it; `null` while detached. */
public val Controller<CarouselApi>.state: CarouselRootState?
    get() = attachedCarousels[this]?.let { it.holder.rootState(it.orientation) }

/** Creates the controller to pass to [Carousel]. */
@Composable
public fun rememberCarouselController(): Controller<CarouselApi> = rememberController()

/**
 * The named actions of a carousel. [accepted] and [playAccepted] say whether the app's callback took the last change: a
 * controlled carousel stores nothing itself, so what the model answers does not tell.
 */
private fun carouselActions(
    gate: AgentActionGate,
    holder: CarouselHolder,
    accepted: BooleanArray,
    playAccepted: BooleanArray,
): List<AgentAction> {
    /** To [target] (1-based), a page the carousel has. */
    fun go(target: Int): String? {
        if (target == holder.core.page) return null
        accepted[0] = true
        val _ = holder.core.scrollTo(target, CarouselPageReason.Imperative)
        holder.bump()
        return if (accepted[0]) null else AgentRefusal.CANCELED
    }

    fun step(delta: Int): String? {
        val count = holder.core.pageCount ?: return AgentRefusal.UNAVAILABLE
        val possible = if (delta > 0) holder.core.canNext else holder.core.canPrevious
        if (!possible || count == 0) return AgentRefusal.UNAVAILABLE
        return go((holder.core.page - 1 + delta).mod(count) + 1)
    }

    fun play(playing: Boolean): String? {
        if (playing == holder.core.playing) return null
        playAccepted[0] = true
        val _ = holder.core.setPlaying(playing, CarouselPlayReason.Imperative)
        holder.bump()
        return if (playAccepted[0]) null else AgentRefusal.CANCELED
    }

    return listOf(
        gate.action("setPage", agentNumberArg("page")) { values ->
            val page = agentNumberOrNull(values.single())!!
            val count = holder.core.pageCount
            when {
                count == null -> AgentRefusal.UNAVAILABLE
                page < 1 || page > count -> AgentRefusal.OUT_OF_RANGE
                page % 1.0 != 0.0 -> AgentRefusal.OFF_STEP
                else -> go(page.toInt())
            }
        },
        gate.action("next") { step(1) },
        gate.action("previous") { step(-1) },
        gate.booleanAction("setPlaying", "playing", run = ::play),
        gate.action("play") { play(true) },
        gate.action("pause") { play(false) },
    )
}

/** Compose-observable holder around the core [CarouselState]. */
@Stable
internal class CarouselHolder(val core: CarouselState) {
    var version: Int by mutableIntStateOf(0)
        private set

    var onBump: () -> Unit = {}

    fun bump() {
        version++
        onBump()
    }

    fun rootState(orientation: Orientation): CarouselRootState = read {
        CarouselRootState(page, pageCount, playing, paused, orientation, canPrevious, canNext)
    }

    inline fun <R> read(block: CarouselState.() -> R): R {
        val _ = version
        return core.block()
    }
}

@Stable
internal class CarouselUi {
    var viewportMain: Int by mutableIntStateOf(0)
    var slideMain: Int by mutableIntStateOf(0)
    var slideCount: Int by mutableIntStateOf(0)
    var dragging: Boolean by mutableStateOf(false)
    var dragPx: Float by mutableFloatStateOf(0f)
    val offset = Animatable(0f)

    /** Focus targets of the slides by index, the slide that holds focus, and the viewport's. */
    val slideFocus = HashMap<Int, FocusRequester>()
    var focusedSlide: Int = -1
    val viewportFocus = FocusRequester()

    /** After keys paged away from a slide that has focus, focus moves to the slide that comes in. */
    fun followFocus(core: CarouselState) {
        if (focusedSlide < 0) return
        val start = core.pages.getOrNull(core.page - 1)?.startSlide ?: return
        if (start == focusedSlide) return
        // A slide with nothing to focus leaves it on the viewport.
        viewportFocus.requestFocus()
        slideFocus[start]?.requestFocus()
    }

    /** Where a free drag came to rest, in slide units; holds while the page stays [freePage]. */
    var freeScroll: Double by mutableStateOf(0.0)
    var freePage: Int by mutableIntStateOf(-1)

    /** Where the slides rest, in slide units. */
    fun restingScroll(core: CarouselState): Double = if (freePage == core.page) freeScroll else core.scroll

    /** How far the slides are scrolled right now, in slide units; follows animation and drag. */
    fun currentScroll(): Double = if (slideMain <= 0) 0.0 else ((offset.value + dragPx) / slideMain).toDouble()

    fun progress(core: CarouselState): Double {
        val end = core.pages.lastOrNull()?.scroll ?: 0.0
        return if (end <= 0.0) 0.0 else (currentScroll() / end).coerceIn(0.0, 1.0)
    }
}

internal class CarouselContext(
    val holder: CarouselHolder,
    val ui: CarouselUi,
    val registry: ItemRegistry,
    val orientation: Orientation,
    val rtl: Boolean,
    val slidesPerPage: Int?,
    val drag: Boolean,
    val disabled: Boolean,
    val reducedMotion: Boolean,
    val dragFree: Boolean,
    val api: CarouselApi,
) {
    val horizontal: Boolean get() = orientation == Orientation.Horizontal
}

private class IndicatorGroupContext(val group: RovingGroup)

private val LocalIndicatorGroup = compositionLocalOf<IndicatorGroupContext?> { null }

private fun NavEvent.toCarouselKey(): CarouselKey? = when (key) {
    NavKey.ArrowLeft -> CarouselKey.ArrowLeft
    NavKey.ArrowRight -> CarouselKey.ArrowRight
    NavKey.ArrowUp -> CarouselKey.ArrowUp
    NavKey.ArrowDown -> CarouselKey.ArrowDown
    NavKey.Home -> CarouselKey.Home
    NavKey.End -> CarouselKey.End
    else -> null
}

/** All four arrows move between indicators: the cross-axis arrows act like the along-axis ones (next = Down/Right). */
private fun indicatorKey(key: CarouselKey, horizontal: Boolean, rtl: Boolean): CarouselKey {
    val next = if (horizontal) (if (rtl) CarouselKey.ArrowLeft else CarouselKey.ArrowRight) else CarouselKey.ArrowDown
    val previous = if (horizontal) (if (rtl) CarouselKey.ArrowRight else CarouselKey.ArrowLeft) else CarouselKey.ArrowUp
    return when (key) {
        CarouselKey.ArrowDown, CarouselKey.ArrowRight -> if (horizontal == (key == CarouselKey.ArrowRight)) key else next
        CarouselKey.ArrowUp, CarouselKey.ArrowLeft -> if (horizontal == (key == CarouselKey.ArrowLeft)) key else previous
        else -> key
    }
}

private fun KeyEvent.toCarouselKey(): CarouselKey? = when (key) {
    Key.DirectionLeft -> CarouselKey.ArrowLeft
    Key.DirectionRight -> CarouselKey.ArrowRight
    Key.DirectionUp -> CarouselKey.ArrowUp
    Key.DirectionDown -> CarouselKey.ArrowDown
    Key.MoveHome -> CarouselKey.Home
    Key.MoveEnd -> CarouselKey.End
    else -> null
}

/**
 * ui-sdk `Carousel`: slides in a clipped viewport with pages, previous/next buttons, indicators and autoplay.
 *
 * - **Pages** are 1-based and computed by the core model from the measured viewport and slide size: [slidesPerPage] slides
 *   per page (`null` = as many as fit) — slides size themselves
 *   (`Modifier.fillMaxWidth(1f / 3)` on each shows three), [align], [loop] (wraps pages; the visual transition rewinds to the target page
 *   instead of an endless strip), [skipSnaps]. `page` (null = uncontrolled) / `defaultPage`; `onPageChange(page, details)`
 *   runs first and may `cancel()`; `onPageChangeComplete(page)` after the scroll animation settled.
 * - **Keyboard**: in the viewport arrows along [orientation] (swapped in RTL) and Home/End change page; indicators are a
 *   tablist with one tab stop on the current page where all four arrows move between indicators and show their page.
 * - **Autoplay**: `playing`/`defaultPlaying`, [interval] ms per page (wraps regardless of `loop`); pauses while hovered,
 *   pressed or scrolled out of view; stops when focus enters, when the user pages manually, or on swipe; never starts by itself with
 *   [reducedMotion]. [drag] enables swiping the viewport; with [dragFree] a swipe coasts and stays where it stops
 *   (the nearest page becomes current; one page at most unless [skipSnaps]). [disabled] turns the carousel off: every slide shows in
 *   wrapping rows, without slide names, and Previous, Next, the indicators and the play toggle are not composed.
 * - **Outside the carousel**: [CarouselPrevious], [CarouselNext], [CarouselIndicatorGroup] and [CarouselPlayToggle] also
 *   exist taking a [controller]; [Controller.state][state] and [subscribe] report changes.
 * - `onPlayingChange(playing, details)` with [CarouselPlayReason].
 *
 * Slot `carousel`. A wheel or trackpad along [orientation] pages the viewport (reason `scroll`). For the `--carousel-*` variables read
 * [CarouselScope.scrollProgress] and [CarouselScope.itemProgress] (scrolling) or [CarouselApi.autoplayProgress] (autoplay).
 *
 * [render] draws the element of the root instead, and each part's `render` that of the part ([PartRender]).
 *
 * For agents it declares the named actions `setPage(page)`, `next`, `previous`, `setPlaying(playing)`, `play` and
 * `pause`, each off until the app's policy lists it (`carousel.next`). They are refused when the carousel is disabled,
 * before it is measured, past the ends and when the change is canceled. They report [CarouselPageReason.Imperative] or
 * [CarouselPlayReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun Carousel(
    modifier: Modifier = Modifier,
    page: Int? = null,
    defaultPage: Int = 1,
    onPageChange: ((Int, ChangeDetails<CarouselPageReason>) -> Unit)? = null,
    onPageChangeComplete: ((Int) -> Unit)? = null,
    playing: Boolean? = null,
    defaultPlaying: Boolean = false,
    onPlayingChange: ((Boolean, ChangeDetails<CarouselPlayReason>) -> Unit)? = null,
    interval: Duration = 5.seconds,
    orientation: Orientation = Orientation.Horizontal,
    align: Align = Align.Start,
    slidesPerPage: Int? = 1,
    loop: Boolean = false,
    skipSnaps: Boolean = false,
    drag: Boolean = true,
    dragFree: Boolean = false,
    disabled: Boolean = false,
    reducedMotion: Boolean = false,
    controller: Controller<CarouselApi>? = null,
    render: PartRender<CarouselRootState>? = null,
    content: @Composable CarouselScope.(CarouselRootState) -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pageCb by rememberUpdatedState(onPageChange)
    val completeCb by rememberUpdatedState(onPageChangeComplete)
    val playingCb by rememberUpdatedState(onPlayingChange)
    val pageControlled by rememberUpdatedState(page != null)
    val playingControlled by rememberUpdatedState(playing != null)
    val suppress = remember { booleanArrayOf(false) }
    val reporter = rememberChangeReporter()
    reporter.editable = { !disabled }
    val accepted = remember { booleanArrayOf(true) }
    val playAccepted = remember { booleanArrayOf(true) }
    val keepPage = remember { intArrayOf(page ?: defaultPage) }
    val keepPlaying = remember { booleanArrayOf(playing ?: defaultPlaying) }
    val holder = remember(slidesPerPage, align, loop, orientation, rtl, skipSnaps, disabled, interval, reducedMotion) {
        lateinit var model: CarouselState
        model = createCarousel(
            slideCount = 0,
            slidesPerPage = slidesPerPage,
            initialPage = keepPage[0],
            align = align,
            loop = loop,
            orientation = if (orientation == Orientation.Horizontal) CarouselOrientation.Horizontal else CarouselOrientation.Vertical,
            layout = if (rtl) StepLayout.Rtl else StepLayout.Ltr,
            skipSnaps = skipSnaps,
            disabled = disabled,
            interval = interval,
            initialPlaying = keepPlaying[0],
            reducedMotion = reducedMotion,
            onPageChange = { p, d ->
                if (!suppress[0]) {
                    val previous = model.page
                    pageCb?.invoke(p, d)
                    accepted[0] = !d.canceled
                    reporter.report(p, previous, d, "page") { restored ->
                        val target = restored as Int
                        if (model.page == target) return@report true
                        accepted[0] = false
                        val _ = model.scrollTo(target)
                        accepted[0]
                    }
                    if (pageControlled) d.cancel()
                }
            },
            onPageChangeComplete = { p -> completeCb?.invoke(p) },
            onPlayingChange = { v, d ->
                if (!suppress[0]) {
                    playingCb?.invoke(v, d)
                    playAccepted[0] = !d.canceled
                    if (playingControlled) d.cancel()
                }
            },
        )
        CarouselHolder(model)
    }
    keepPage[0] = holder.core.page
    keepPlaying[0] = holder.core.playing
    val ui = remember(holder) { CarouselUi() }
    val registry = remember(holder) { ItemRegistry(axis = { if (orientation == Orientation.Horizontal) OrderAxis.Horizontal else OrderAxis.Vertical }, rtl = { rtl }) }
    val api = remember(holder) {
        CarouselApi(holder) { ui.progress(holder.core) }
    }
    val gate = rememberAgentActionGate(disabled = disabled, readOnly = false)
    val actions = carouselActions(gate, holder, accepted, playAccepted)
    val ctx = CarouselContext(holder, ui, registry, orientation, rtl, slidesPerPage, drag, disabled, reducedMotion, dragFree, api)
    holder.onBump = { notifyListeners(controller) }
    if (controller != null) {
        DisposableEffect(controller, holder, ui, orientation, rtl, slidesPerPage, disabled) {
            attachedCarousels[controller] = ctx
            onDispose {
                if (attachedCarousels[controller] === ctx) attachedCarousels.remove(controller)
                notifyListeners(controller)
            }
        }
    }

    // Controlled page / playing: push the caller's value into the model without reporting it back.
    LaunchedEffect(holder, page) {
        if (page != null && page != holder.core.page) {
            suppress[0] = true
            val _ = holder.core.scrollTo(page)
            suppress[0] = false
            holder.bump()
        }
    }
    LaunchedEffect(holder, playing) {
        if (playing != null && playing != holder.core.playing) {
            suppress[0] = true
            val _ = holder.core.setPlaying(playing, CarouselPlayReason.Imperative)
            suppress[0] = false
            holder.bump()
        }
    }

    // Layout inputs: number of slides and how many are visible.
    val visible = if (ui.viewportMain > 0 && ui.slideMain > 0) ui.viewportMain.toDouble() / ui.slideMain else null
    LaunchedEffect(holder, ui.slideCount, visible) {
        val _ = holder.core.setLayout(ui.slideCount, visible)
        holder.bump()
    }

    // Scroll animation towards the current page.
    val settledPage = remember(holder) { intArrayOf(-1) }
    LaunchedEffect(holder, holder.read { this.page }, holder.read { pages }, ui.slideMain) {
        if (ui.dragging || ui.slideMain <= 0) return@LaunchedEffect
        val target = (ui.restingScroll(holder.core) * ui.slideMain).toFloat()
        val first = settledPage[0] < 0
        if (first || reducedMotion) ui.offset.snapTo(target) else ui.offset.animateTo(target, tween(ANIMATION_MS))
        if (!first && settledPage[0] != holder.core.page) holder.core.settled()
        settledPage[0] = holder.core.page
    }

    // Autoplay clock.
    val isPlaying = holder.read { this.playing }
    LaunchedEffect(holder, isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val delta = ((now - last) / NANOS_PER_MS).coerceAtLeast(0L)
            last = now
            val before = holder.core.page
            if (holder.core.tick(delta) && holder.core.page != before) holder.bump()
        }
    }

    controller?.AttachEffect(api)
    if (controller != null) DisposableEffect(controller, api) {
        notifyListeners(controller)
        onDispose { }
    }

    val scope = remember(ctx.holder, ui, orientation, rtl, slidesPerPage, drag, disabled, dragFree) { CarouselScope(ctx) }
    val state = holder.rootState(orientation)
    PartElement(
        render,
        state,
        library = modifier,
        wiring = Modifier
            .uiSlot("carousel")
            .agentActions(actions)
            .onGloballyPositioned {
                val out = it.boundsInWindow().isEmpty
                if (holder.core.outOfView != out) {
                    holder.core.outOfView = out
                    holder.bump()
                }
            }
            .pointerInput(holder) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Enter -> holder.core.hovered = true
                            PointerEventType.Exit -> holder.core.hovered = false
                            PointerEventType.Press -> holder.core.touching = true
                            PointerEventType.Release -> holder.core.touching = false
                        }
                        holder.bump()
                    }
                }
            }
            .onFocusChanged {
                if (it.hasFocus && holder.core.onFocusIn()) holder.bump()
            }
            .focusGroup(),
        content = { scope.content(state) },
    )
}

private const val ANIMATION_MS = 300
private const val WHEEL_GESTURE_MS = 200L
private const val NANOS_PER_MS = 1_000_000L

/** Parts of a [Carousel]. */
@UiPartScope
public class CarouselScope internal constructor(private val ctx: CarouselContext) {
    /** The controller API of this carousel, for parts of your own. */
    public val api: CarouselApi get() = ctx.api

    /**
     * `--carousel-progress`: 0 on the first page to 1 on the last, following drag and animation. Read it while drawing or
     * laying out (`Modifier.graphicsLayer`, `drawBehind`) to avoid recomposing every frame.
     */
    public fun scrollProgress(): Float = ctx.ui.progress(ctx.holder.core).toFloat()

    /**
     * `--carousel-item-progress` of slide [index] ([CarouselSlideState.index]): 0 at rest, towards 1 while it waits a page
     * ahead and towards -1 as it moves a page behind. Read it while drawing, like [scrollProgress].
     */
    public fun itemProgress(index: Int): Float {
        val core = ctx.holder.core
        val own = core.pages.lastOrNull { it.startSlide <= index } ?: return 0f
        val perPage = (ctx.slidesPerPage ?: 1).coerceAtLeast(1)
        return ((own.scroll - ctx.ui.currentScroll()) / perPage).coerceIn(-1.0, 1.0).toFloat()
    }

    /**
     * The clipped scrolling area (`carousel-viewport`). It takes focus: arrows along the orientation (swapped in RTL)
     * show the next/previous page, Home/End the first/last. Keys that a focused control inside a slide handled are left
     * alone. Swiping follows the pointer and settles on a page when `drag` is on. [render] draws the element of the
     * viewport instead ([PartRender]); the slides stay clipped to and sized by the space it gives its content.
     */
    @Composable
    public fun CarouselViewport(
        modifier: Modifier = Modifier,
        render: PartRender<CarouselViewportState>? = null,
        content: @Composable (CarouselViewportState) -> Unit,
    ) {
        val c = ctx
        val scope = rememberCoroutineScope()
        val dir = if (c.rtl && c.horizontal) -1f else 1f
        val interaction = rememberInteractionState(disabled = c.disabled)
        val dragState = rememberDraggableState { delta ->
            c.ui.dragPx -= delta * dir
        }
        // Where the slides are: the element of the part, or what an element of the app gives its content.
        val frame = (if (c.disabled) Modifier else Modifier.clipToBounds())
            .onSizeChanged { c.ui.viewportMain = if (c.horizontal) it.width else it.height }
        val state = CarouselViewportState(c.orientation, c.ui.dragging)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("carousel-viewport")
                .draggable(
                    state = dragState,
                    orientation = c.orientation,
                    enabled = c.drag && !c.disabled,
                    onDragStarted = {
                        c.ui.dragging = true
                        c.ui.offset.stop()
                    },
                    onDragStopped = { velocity ->
                        val ui = c.ui
                        val pageMain = (ui.slideMain * (c.slidesPerPage ?: c.holder.core.pageCount?.let { 1 } ?: 1)).coerceAtLeast(1)
                        val dragPages = ui.dragPx.toDouble() / pageMain
                        val velocityPages = -(velocity * dir).toDouble() / pageMain
                        ui.offset.snapTo(ui.offset.value + ui.dragPx)
                        ui.dragPx = 0f
                        ui.dragging = false
                        if (c.dragFree) {
                            ui.coast(c.holder.core, -(velocity * dir))
                        } else {
                            val _ = c.holder.core.swipe(dragPages, velocityPages)
                        }
                        c.holder.bump()
                        val target = (ui.restingScroll(c.holder.core) * ui.slideMain).toFloat()
                        scope.launch { ui.offset.animateTo(target, tween(ANIMATION_MS)) }
                    },
                )
                .pointerInput(c.holder, c.disabled, c.orientation, c.rtl) {
                    if (c.disabled) return@pointerInput
                    var last = Long.MIN_VALUE / 2
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            if (event.type != PointerEventType.Scroll || change.isConsumed) continue
                            val delta = if (c.horizontal) change.scrollDelta.x * dir else change.scrollDelta.y
                            if (delta == 0f) continue
                            // A trackpad reports one swipe as many events: they page once.
                            val fresh = change.uptimeMillis - last > WHEEL_GESTURE_MS
                            val paged = fresh && c.holder.core.moveBy(if (delta > 0) 1 else -1, CarouselPageReason.Scroll)
                            if (paged || !fresh) {
                                change.consume()
                                last = change.uptimeMillis
                                c.holder.bump()
                            }
                        }
                    }
                }
                .onKeyEvent { e ->
                    if (c.disabled || e.type != KeyEventType.KeyDown || e.isCtrlPressed || e.isMetaPressed || e.isAltPressed) {
                        false
                    } else {
                        val key = e.toCarouselKey()
                        if (key != null && c.holder.core.onViewportKey(key)) {
                            c.holder.bump()
                            c.ui.followFocus(c.holder.core)
                            true
                        } else {
                            false
                        }
                    }
                }
                .focusRequester(c.ui.viewportFocus)
                .interactionTracking(interaction, focusable = !c.disabled),
            content = { if (render == null) content(state) else Box(frame) { content(state) } },
        ) { element, inner -> Box(element.then(frame)) { inner() } }
    }

    /**
     * Lays the slides out in a row (column when vertical) and scrolls them with the current page (`carousel-content`).
     * Each slide takes its own size, at most the viewport's when `slidesPerPage` is a number; paging assumes equal sizes.
     * [render] draws an element around that layout instead ([PartRender]).
     */
    @Composable
    public fun CarouselContent(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        val c = ctx
        LayoutPartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("carousel-content")) { element ->
            Slides(c, element, content)
        }
    }

    @Composable
    private fun Slides(c: CarouselContext, modifier: Modifier, content: @Composable () -> Unit) {
        Layout(content = content, modifier = modifier) { measurables, constraints ->
            val horizontal = c.horizontal
            val viewportMain = if (horizontal) constraints.maxWidth else constraints.maxHeight
            val per = c.slidesPerPage
            // Slides size themselves, up to the viewport when pages hold a number of them.
            val most = if (per != null) viewportMain else Constraints.Infinity
            val placeables = measurables.map { m ->
                val childConstraints = if (horizontal) {
                    Constraints(maxWidth = most, maxHeight = constraints.maxHeight)
                } else {
                    Constraints(maxWidth = constraints.maxWidth, maxHeight = most)
                }
                m.measure(childConstraints)
            }
            if (c.disabled) return@Layout grid(placeables, constraints)
            val cross = placeables.maxOfOrNull { if (horizontal) it.height else it.width } ?: 0
            val width = if (horizontal) viewportMain.coerceAtMost(constraints.maxWidth) else cross.coerceIn(constraints.minWidth, constraints.maxWidth)
            val height = if (horizontal) cross.coerceIn(constraints.minHeight, constraints.maxHeight) else viewportMain.coerceAtMost(constraints.maxHeight)
            layout(width, height) {
                val scroll = c.ui.offset.value + c.ui.dragPx
                var position = -scroll
                placeables.forEach { p ->
                    val main = if (horizontal) p.width else p.height
                    if (horizontal) {
                        val x = if (c.rtl) (width - main - position) else position
                        p.place(x.roundToInt(), 0)
                    } else {
                        p.place(0, position.roundToInt())
                    }
                    position += main
                }
            }
        }
    }

    /** A carousel that is turned off shows every slide: rows that wrap at the width it has. */
    private fun MeasureScope.grid(placeables: List<Placeable>, constraints: Constraints): MeasureResult {
        val places = ArrayList<IntOffset>(placeables.size)
        var x = 0
        var y = 0
        var row = 0
        var widest = 0
        for (p in placeables) {
            if (x > 0 && x + p.width > constraints.maxWidth) {
                x = 0
                y += row
                row = 0
            }
            places += IntOffset(x, y)
            x += p.width
            row = maxOf(row, p.height)
            widest = maxOf(widest, x)
        }
        return layout(constraints.constrainWidth(widest), constraints.constrainHeight(y + row)) {
            placeables.forEachIndexed { i, p -> p.placeRelative(places[i]) }
        }
    }

    /**
     * One slide (`carousel-item`), named "N of M" for accessibility. Slides less than half in view are hidden from
     * accessibility; pressing a visible slide that is not on the current page shows its page (reason `item-press`).
     * [render] draws the element of the slide instead ([PartRender]).
     */
    @Composable
    public fun CarouselItem(
        modifier: Modifier = Modifier,
        render: PartRender<CarouselSlideState>? = null,
        content: @Composable (CarouselSlideState) -> Unit,
    ) {
        val c = ctx
        val entry = rememberEntry(null)
        DisposableEffect(c.registry, entry) {
            c.registry.register(entry)
            c.ui.slideCount = c.registry.ordered().size
            onDispose {
                c.registry.unregister(entry)
                c.ui.slideCount = c.registry.ordered().size
            }
        }
        val index = c.registry.ordered().indexOf(entry)
        var item = if (index >= 0) c.holder.read { item(index) } else null
        val visible = c.holder.core.visible
        if (item != null && visible != null && c.ui.freePage == c.holder.core.page) {
            item = item.copy(inView = !isSlideInert(index, c.ui.freeScroll, visible))
        }
        val total = c.registry.ordered().size
        val strings = LocalScreenReaderStrings.current
        val state = CarouselSlideState(index, item?.active == true, item?.inView == true, c.orientation)
        val focus = remember { FocusRequester() }
        DisposableEffect(c.ui, index) {
            c.ui.slideFocus[index] = focus
            onDispose {
                if (c.ui.slideFocus[index] === focus) c.ui.slideFocus.remove(index)
                if (c.ui.focusedSlide == index) c.ui.focusedSlide = -1
            }
        }
        PartElement(
            render,
            state,
            // The slot of the slide is measured, whatever element is drawn in it.
            library = modifier
                .onSizeChanged { size ->
                    val main = if (c.horizontal) size.width else size.height
                    if (main > 0 && index <= 0) c.ui.slideMain = main
                }
                // Unclipped: a slide outside the viewport must keep its position, the order of the slides comes from it.
                .onGloballyPositioned { c.registry.placed(entry, Rect(it.positionInRoot(), it.size.toSize())) },
            wiring = Modifier
                .uiSlot("carousel-item")
                .then(if (c.disabled) Modifier else Modifier.semantics { contentDescription = strings.position(index + 1, total) })
                .focusRequester(focus)
                .onFocusChanged {
                    if (it.hasFocus) {
                        c.ui.focusedSlide = index
                    } else if (c.ui.focusedSlide == index) {
                        c.ui.focusedSlide = -1
                    }
                }
                .focusGroup()
                .pointerInput(index, state.active, state.inView, c.disabled) {
                    if (c.disabled || state.active || !state.inView) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            if (e.type == PointerEventType.Release) {
                                val pages = c.holder.core.pages
                                val target = pages.lastOrNull { it.startSlide <= index }?.index
                                if (target != null) {
                                    val _ = c.holder.core.goTo(target + 1, ChangeSource.Mouse)
                                    c.holder.bump()
                                }
                            }
                        }
                    }
                }
                // Last: a slide out of view keeps its own semantics and nothing after them.
                .then(if (!c.disabled && index >= 0 && !state.inView && c.holder.core.pageCount != null) Modifier.hideSubtreeFromAccessibility() else Modifier),
            content = { content(state) },
        )
    }

    /**
     * Shows the previous page (`carousel-previous`). Stays focusable and does nothing at the start (unless `loop`). [render]
     * draws its element instead ([PartRender]).
     */
    @Composable
    public fun CarouselPrevious(
        modifier: Modifier = Modifier,
        render: PartRender<CarouselButtonState>? = null,
        content: @Composable (CarouselButtonState) -> Unit,
    ) {
        NavButton(ctx, "carousel-previous", modifier, render, content, canMove = { canPrevious }) { source -> previous(source) }
    }

    /**
     * Shows the next page (`carousel-next`). Stays focusable and does nothing at the end (unless `loop`). [render]
     * draws its element instead ([PartRender]).
     */
    @Composable
    public fun CarouselNext(
        modifier: Modifier = Modifier,
        render: PartRender<CarouselButtonState>? = null,
        content: @Composable (CarouselButtonState) -> Unit,
    ) {
        NavButton(ctx, "carousel-next", modifier, render, content, canMove = { canNext }) { source -> next(source) }
    }

    /**
     * The page indicators (`carousel-indicator-group`), a tablist with one tab stop on the current page; all four arrows
     * (RTL aware) move between indicators and show their page, Home/End go to the ends. [render] draws the element of
     * the group instead ([PartRender]).
     */
    @Composable
    public fun CarouselIndicatorGroup(
        modifier: Modifier = Modifier,
        render: PartRender<CarouselIndicatorGroupState>? = null,
        content: @Composable (CarouselIndicatorGroupState) -> Unit,
    ) {
        val c = ctx
        if (c.disabled) return
        val page = c.holder.read { page }
        val group = rememberRovingGroup(
            orientation = RovingOrientation.Both,
            loop = true,
            remember = false,
            preferredValue = page,
        )
        val gctx = remember(group) { IndicatorGroupContext(group) }
        CompositionLocalProvider(LocalIndicatorGroup provides gctx) {
            val state = CarouselIndicatorGroupState(page, c.holder.read { pageCount })
            PartElement(
                render,
                state,
                library = modifier,
                wiring = Modifier
                    .uiSlot("carousel-indicator-group")
                    .uiRole(UiRole.TabList)
                    .onPreviewNav { e ->
                        val key = e.toCarouselKey()?.let { indicatorKey(it, c.horizontal, c.rtl) }
                        if (c.disabled || key == null || e.primary || e.alt) {
                            false
                        } else {
                            val focused = group.handle.focusedKey?.let { group.indexOf(it) } ?: (page - 1)
                            val target = c.holder.core.onIndicatorKey(key, focused)
                            c.holder.bump()
                            if (target != null) group.focus(group.registry.ordered().getOrNull(target))
                            target != null
                        }
                    }
                    .focusGroup(),
                content = { content(state) },
            )
        }
    }

    /**
     * One page indicator (`carousel-indicator`) for the 1-based [page] (default: its position in the group). Hidden
     * (not composed) beyond the page count; pressing it shows the page. [render] draws its element instead
     * ([PartRender]).
     */
    @Composable
    public fun CarouselIndicator(
        modifier: Modifier = Modifier,
        page: Int? = null,
        render: PartRender<CarouselIndicatorState>? = null,
        content: @Composable (CarouselIndicatorState) -> Unit,
    ) {
        val c = ctx
        val g = LocalIndicatorGroup.current ?: error("CarouselIndicator must be used inside CarouselIndicatorGroup")
        val entry = remember { com.mikepenz.uisdk.components.roving.ItemEntry() }
        val resolved = page ?: (g.group.registry.ordered().indexOf(entry) + 1)
        entry.value = resolved
        val count = c.holder.read { pageCount }
        val hidden = count != null && resolved > count
        entry.focusable = !hidden
        if (hidden) {
            // Stay registered (so positions stay stable) but compose nothing.
            DisposableEffect(g.group.registry, entry) {
                g.group.registry.register(entry)
                onDispose { g.group.registry.unregister(entry) }
            }
            return
        }
        val selected = c.holder.read { this.page } == resolved
        val interaction = rememberInteractionState(disabled = c.disabled, selected = selected)
        val state = CarouselIndicatorState(resolved.coerceAtLeast(0), selected, interaction.value)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("carousel-indicator")
                .uiRole(UiRole.Tab, selected = selected, disabled = c.disabled, index = resolved - 1, count = count)
                .pressable(enabled = !c.disabled) { source ->
                    val _ = c.holder.core.goTo(resolved, source)
                    c.holder.bump()
                }
                .interactionTracking(interaction, focusable = false)
                .rovingItem(g.group, entry),
            content = { content(state) },
        )
    }

    /**
     * Starts/stops rotation (`carousel-play-toggle`); it can start rotation even with reduced motion. [render] draws
     * its element instead ([PartRender]).
     */
    @Composable
    public fun CarouselPlayToggle(
        modifier: Modifier = Modifier,
        render: PartRender<CarouselPlayToggleState>? = null,
        content: @Composable (CarouselPlayToggleState) -> Unit,
    ) {
        PlayToggle(ctx, modifier, render, content)
    }
}

/** Lets a free drag coast from where it was let go with [velocity] px/s; the nearest page becomes current. */
private fun CarouselUi.coast(core: CarouselState, velocity: Float) {
    val pages = core.pages
    if (pages.isEmpty() || slideMain <= 0) return
    val decayed = exponentialDecay<Float>().calculateTargetValue(offset.value, velocity).toDouble() / slideMain
    val from = core.page - 1
    val lowest = if (core.skipSnaps) pages.first().scroll else pages[(from - 1).coerceAtLeast(0)].scroll
    val highest = if (core.skipSnaps) pages.last().scroll else pages[(from + 1).coerceAtMost(pages.lastIndex)].scroll
    val rest = decayed.coerceIn(minOf(lowest, currentScroll()), maxOf(highest, currentScroll())).coerceIn(0.0, pages.last().scroll)
    val _ = core.swipeTo(nearestPage(pages, rest) + 1)
    freeScroll = rest
    freePage = core.page
}

@Composable
private fun NavButton(
    c: CarouselContext?,
    slot: String,
    modifier: Modifier,
    render: PartRender<CarouselButtonState>?,
    content: @Composable (CarouselButtonState) -> Unit,
    canMove: CarouselState.() -> Boolean,
    move: CarouselState.(ChangeSource) -> Boolean,
) {
    if (c?.disabled == true) return
    val disabledNow = c == null || !c.holder.read(canMove)
    val interaction = rememberInteractionState(disabled = disabledNow)
    val state = CarouselButtonState(disabledNow, interaction.value)
    PartElement(
        render,
        state,
        library = modifier,
        wiring = Modifier
            .uiSlot(slot)
            .semantics {
                role = Role.Button
                if (disabledNow) disabled()
            }
            .pressable(enabled = !disabledNow) { source ->
                if (c != null) {
                    val _ = c.holder.core.move(source)
                    c.holder.bump()
                }
            }
            .interactionTracking(interaction, focusable = true),
        content = { content(state) },
    )
}

@Composable
private fun PlayToggle(
    c: CarouselContext?,
    modifier: Modifier,
    render: PartRender<CarouselPlayToggleState>?,
    content: @Composable (CarouselPlayToggleState) -> Unit,
) {
    if (c?.disabled == true) return
    val off = c == null
    val interaction = rememberInteractionState(disabled = off)
    val playing = c?.holder?.read { playing } == true
    val paused = c?.holder?.read { paused } == true
    val state = CarouselPlayToggleState(playing, paused, interaction.value)
    PartElement(
        render,
        state,
        library = modifier,
        wiring = Modifier
            .uiSlot("carousel-play-toggle")
            .semantics {
                role = Role.Button
                if (off) disabled()
            }
            .pressable(enabled = !off) {
                if (c != null) {
                    val _ = c.holder.core.togglePlaying()
                    c.holder.bump()
                }
            }
            .interactionTracking(interaction, focusable = true),
        content = { content(state) },
    )
}

/** `CarouselPrevious` outside its carousel, driving the one attached to [controller]; disabled while none is. */
@Composable
public fun CarouselPrevious(
    controller: Controller<CarouselApi>,
    modifier: Modifier = Modifier,
    render: PartRender<CarouselButtonState>? = null,
    content: @Composable (CarouselButtonState) -> Unit,
) {
    NavButton(attachedCarousels[controller], "carousel-previous", modifier, render, content, canMove = { canPrevious }) { source -> previous(source) }
}

/** `CarouselNext` outside its carousel, driving the one attached to [controller]; disabled while none is. */
@Composable
public fun CarouselNext(
    controller: Controller<CarouselApi>,
    modifier: Modifier = Modifier,
    render: PartRender<CarouselButtonState>? = null,
    content: @Composable (CarouselButtonState) -> Unit,
) {
    NavButton(attachedCarousels[controller], "carousel-next", modifier, render, content, canMove = { canNext }) { source -> next(source) }
}

/** `CarouselPlayToggle` outside its carousel, for the one attached to [controller]. */
@Composable
public fun CarouselPlayToggle(
    controller: Controller<CarouselApi>,
    modifier: Modifier = Modifier,
    render: PartRender<CarouselPlayToggleState>? = null,
    content: @Composable (CarouselPlayToggleState) -> Unit,
) {
    PlayToggle(attachedCarousels[controller], modifier, render, content)
}

/**
 * `CarouselIndicatorGroup` outside its carousel, for the one attached to [controller]; put `CarouselIndicator`s inside.
 * Composes nothing while no carousel is attached.
 */
@Composable
public fun CarouselIndicatorGroup(
    controller: Controller<CarouselApi>,
    modifier: Modifier = Modifier,
    render: PartRender<CarouselIndicatorGroupState>? = null,
    content: @Composable CarouselScope.(CarouselIndicatorGroupState) -> Unit,
) {
    val c = attachedCarousels[controller] ?: return
    val scope = remember(c.holder, c.ui, c.orientation, c.rtl, c.disabled) { CarouselScope(c) }
    scope.CarouselIndicatorGroup(modifier, render) { scope.content(it) }
}
