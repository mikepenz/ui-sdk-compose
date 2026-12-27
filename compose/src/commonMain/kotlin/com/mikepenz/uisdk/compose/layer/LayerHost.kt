package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.restoreFocusedChild
import androidx.compose.ui.focus.saveFocusedChild
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupReturnTargetNode
import com.mikepenz.uisdk.compose.popup.RESTORE_ATTEMPTS
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.layer.LayerStack
import kotlinx.coroutines.CoroutineScope

/**
 * The nearest [LayerHost] (provided by [PopupHost]), or `null` when the app did not place one. Popups and layers
 * created without a host fall back to their own stack; see [com.mikepenz.uisdk.compose.popup.PopupContent].
 */
public val LocalLayerHost: ProvidableCompositionLocal<LayerHost?> = staticCompositionLocalOf<LayerHost?> { null }

/** Semantics key set on the part of the tree a modal layer makes inert (ui-sdk `inert`), readable by tests and accessibility bridges. */
public val InertKey: SemanticsPropertyKey<Boolean> = SemanticsPropertyKey("UiSdkInert")

/** Writes [InertKey] into a semantics block. */
public var SemanticsPropertyReceiver.inert: Boolean by InertKey

/**
 * One thing rendered by a [LayerHost]: a layer's [render] content and whether it makes the rest of the tree inert.
 * Created by popups and by [rememberLayer]; not meant to be constructed by apps.
 */
@Stable
public class HostedLayer internal constructor(
    internal val render: (@Composable (LayerHost) -> Unit)?,
    internal val modal: () -> Boolean,
    /** False while the layer only keeps closed content composed, so it asks for no keys. */
    internal val active: () -> Boolean = { true },
    /** Rendered above every other layer, also above modal ones (a persistent layer). */
    internal val persistent: Boolean = false,
    /** The popup this layer renders, null for layers of your own. */
    internal val popup: PopupHandle? = null,
    /** Whether the layer's element is part of the page below the host instead of rendered above it. */
    internal val inPage: () -> Boolean = { false },
    /**
     * Order among the layers above all others: `null` for an ordinary layer, else [PERSISTENT_RANK] and up. A popup
     * opened inside such a layer takes its rank, so it is not drawn under what it was opened from.
     */
    internal val rank: Int? = null,
)

/**
 * The state behind [PopupHost]: the shared [stack] every popup and layer below joins (so Escape and outside presses
 * close them topmost first), the layers it renders above the page, and the geometry of the host in the window.
 *
 * All pointer targets handed to [stack] are [Offset]s in root (window) coordinates.
 */
@Stable
public class LayerHost internal constructor(
    /** The stack shared by everything below the host. */
    public val stack: LayerStack = LayerStack(),
) {
    internal val entries = mutableStateListOf<HostedLayer>()

    /** One per text field whose keys the library handles: while any answers `true`, Escape is the input method's. */
    internal val composing = mutableListOf<() -> Boolean>()

    /** Attached to the page below the host, so the element focused there can be remembered while a popup takes focus. */
    internal val pageRequester = FocusRequester()

    /** The focused element marked with [com.mikepenz.uisdk.compose.popup.popupReturnTarget], on the page or in a popup. */
    internal var focusedTarget: PopupReturnTargetNode? = null

    /** Outlives the popups, to hand focus back after one left the composition. */
    internal var scope: CoroutineScope? = null

    /** Remembers which element of the page has focus right now; false when none does. */
    internal fun savePageFocus(): Boolean = runCatching { pageRequester.saveFocusedChild() }.getOrDefault(false)

    /** Gives focus back to the element [savePageFocus] remembered; false when there is none or it cannot take focus yet. */
    internal fun restorePageFocus(): Boolean = runCatching { pageRequester.restoreFocusedChild() }.getOrDefault(false)

    /** Whether the layers are hidden ([PopupHost]'s `suppressed`, or that of a host above this one). Observable. */
    public var suppressed: Boolean by mutableStateOf(false)
        private set

    /** Whether the popups below close when the window loses focus ([PopupHost]'s `closeOnWindowBlur`). */
    internal var closeOnWindowBlur: Boolean? = null

    /** How many layer elements hold focus, to take it from them when they are hidden. */
    internal var layerFocusCount: Int = 0

    /** Counts the times the host got suppressed, so a gesture under way then is not finished later. */
    internal var suppressions: Int = 0

    /** Where focus was when the host got suppressed. */
    internal var suppressedFocus: SuppressedFocus? = null

    /**
     * Called while [PopupHost] composes, before anything below reads [suppressed]: focus is still where the user left it
     * ([focused] tells whether it is below the host at all), and the layers are hidden in the same frame.
     */
    internal fun updateSuppressed(value: Boolean, focused: () -> Boolean) {
        Snapshot.withoutReadObservation {
            if (value == suppressed) return
            if (value) {
                suppressions++
                persistentPressed = false
                // Locked again before focus was back: what was saved for it still stands.
                if (focused()) captureFocus()?.let { suppressedFocus = it }
            }
            suppressed = value
        }
    }

    private fun captureFocus(): SuppressedFocus? {
        val popup = entries.lastOrNull { it.popup?.hasFocusInside == true }?.popup
        popup?.saveContentFocus()
        val page = popup == null && savePageFocus()
        // Null when nothing worth returning to has focus (the host's own key target).
        return SuppressedFocus(focusedTarget, popup, page).takeIf { focusedTarget != null || popup != null || page }
    }

    /**
     * Hands focus back to the element that had it before the host got suppressed, unless a popup opened in the meantime
     * moves focus into itself (it then returns there when it closes).
     */
    internal suspend fun restoreSuppressedFocus() {
        val popups = entries.mapNotNull { it.popup }
        val newer = popups.any { it.openedSuppressed && it.open && it.preset.movesFocusIn }
        popups.forEach { it.openedSuppressed = false }
        val saved = suppressedFocus ?: return
        if (!newer) focusAgain(saved)
        // Suppressed again meanwhile: keep it for the next time.
        if (!suppressed) suppressedFocus = null
    }

    private suspend fun focusAgain(saved: SuppressedFocus) {
        for (attempt in 0 until RESTORE_ATTEMPTS) {
            // The layers are placed again, and the page gets its inertness back, with the next frame.
            withFrameNanos { }
            if (suppressed) return
            if (saved.target?.focus() == true) return
            val popup = saved.popup
            if (popup != null && !popup.open) {
                popup.restoreFocus()
                return
            }
            // The marked element may be gone: what its surroundings remember is the next best.
            if (saved.target == null || attempt == RESTORE_ATTEMPTS - 1) {
                if (popup?.restoreContentFocus() ?: (saved.page && restorePageFocus())) return
            }
        }
    }

    /** Where the host's top left corner sits in the window. */
    public var originInRoot: Offset by mutableStateOf(Offset.Zero)
        internal set

    /** The host's size in pixels. */
    public var size: IntSize by mutableStateOf(IntSize.Zero)
        internal set

    /** The kind of the last pointer that pressed anywhere below the host; selects the sheet presentation on touch. */
    public var lastPointerKind: PointerKind by mutableStateOf(PointerKind.Mouse)
        internal set

    /**
     * Whether a modal layer is open, which makes the rest of the page inert. Observable. Still true for a hidden modal
     * layer while [suppressed], when the page is not inert but its shortcuts keep resting.
     */
    public val modalOpen: Boolean get() = entries.any { it.modal() }

    /** Whether the page as a whole is inert: a modal layer rendered above it (not one around part of the page) is open. */
    internal val pageInert: Boolean get() = !suppressed && entries.any { it.modal() && !it.inPage() }

    /**
     * Set while the pointer hit test runs when it landed on the content of a popup (see [PopupContentHitElement]); read and
     * cleared by the host's own pointer node right after, to decide whether the siblings below may see that press too.
     */
    internal var contentHit: Boolean = false

    /** Set by the host's catcher layer (the lowest child of the host) when a press hit nothing but the host itself. */
    internal var emptyHit: Boolean = false

    /** Whether presses that hit the host's content are also shared with the siblings below (see [PopupHost]). */
    internal var contentPassesThrough: Boolean = false

    internal fun add(layer: HostedLayer) {
        if (layer !in entries) entries.add(layer)
    }

    internal fun remove(layer: HostedLayer) {
        entries.remove(layer)
    }

    /** Moves an attached layer on top, keeping its composition (kept-mounted content that opens again). */
    internal fun raise(layer: HostedLayer) {
        if (entries.lastOrNull() !== layer && entries.remove(layer)) entries.add(layer)
    }

    /** How many persistent layer elements hold focus; popups don't read that as focus leaving them. */
    internal var persistentFocusCount by mutableIntStateOf(0)

    /**
     * Whether a pointer is pressing a persistent layer element right now. A focus trap lets focus leave for it then, so a
     * text field above a modal popup can be focused.
     */
    public var persistentPressed: Boolean = false
        internal set

    /** Whether something below the host has focus, and whether that is only the key sentinel. */
    internal var hasFocus by mutableStateOf(false)
    internal var sentinelFocused by mutableStateOf(false)

    /** No element of the page or of a layer has focus. */
    internal val nothingFocused: Boolean get() = !hasFocus || sentinelFocused

    /** Called for every press below the host. */
    internal val pressListeners = mutableListOf<() -> Unit>()
}

/** Creates a [LayerHost] to pass to [PopupHost] when the app needs the stack outside of composition (tests, controllers). */
@Composable
public fun rememberLayerHost(): LayerHost = remember { LayerHost() }

/**
 * Renders [content] with layers above it. Place it once near the root, below the app's theme providers: popups and
 * layers render here, so they stay above the page, are positioned in one coordinate space, and share Escape, outside
 * press and window-blur handling through [LayerHost.stack].
 *
 * - **Escape** closes the topmost interested layer only.
 * - **Back** (Android's button or gesture, through `LocalNavigationEventDispatcherOwner`) closes the topmost popup or
 *   layer the same way, before the app's own navigation sees it; a popup reports the reason `back`.
 * - **Outside presses** (mouse or pen at once, touch on release without scrolling) dismiss the topmost layer; a modal
 *   layer also swallows the press and makes [content] inert: focus cannot reach it ([focusProperties]), screen readers
 *   find nothing of it and its semantics carry [InertKey]. A test still finds its elements in the unmerged semantics
 *   tree (`useUnmergedTree = true`), which is where iOS and the web require it to look. The popups below the topmost
 *   modal popup (a dialog under a second one) are hidden from screen readers and carry [InertKey] the same way. A modal layer around part of
 *   [content] itself (see [Modifier.layer]) swallows presses too, but can only hold Tab inside; the page around it stays
 *   reachable for accessibility services.
 * - **Window blur** closes a popup whose preset says so (the built-in presets do not); [closeOnWindowBlur] `true`
 *   makes every popup below close with `window-blur` (an app lock), `false` none. A popup's own `closeOnWindowBlur` wins. A layer of your own asks with `rememberLayer(closeOnBlur = true)`.
 * - **Suppression** ([suppressed], for a locked app) hides every layer without closing it.
 * - **Pointer transparency:** a press that hits no pointer handling node inside the host (empty area) is shared with the
 *   siblings below the host, so a full size host placed as a sibling overlay does not block the page underneath. A press that
 *   hits a pointer handling node of the host's [content] or of a popup is taken by it and does **not** also reach the
 *   siblings, so overlays built on a host (gates, sheets, banners) cannot leak clicks. See [contentPassesThrough].
 *
 * @param contentPassesThrough opt in to the previous behavior: presses on pointer handling content of the host are also
 *   delivered to the siblings below. Only for a decorative host that is placed over other content on purpose.
 *
 * @param closeOnWindowBlur whether the popups below close when the window loses focus; `null` follows each preset.
 *
 * @param suppressed hides every popup, layer and persistent layer while `true`, including ones opened meanwhile. They
 *   stay composed with their state but are not placed: nothing of them is drawn, in the semantics tree (accessibility,
 *   tests, agents) or reachable by pointer, keys or focus, and the page is not inert. Escape, outside presses, focus-out,
 *   window blur and Back pass them by, and a change a user or a timer would make (trigger, hover, dismissal) is refused
 *   without calling `onOpenChange`; code still opens and closes them. Back goes to the app (a Back handler the app itself put into
 *   a popup's content stays registered). Once `false` again, focus
 *   returns to the element that had it: exactly for elements marked with
 *   [com.mikepenz.uisdk.compose.popup.popupReturnTarget] (every library part), else as far as one focus group remembers.
 *   A host inside a suppressed one is suppressed too. Windows of their own (the platform's `Popup` and `Dialog`, popups
 *   composed outside any host) are not hidden.
 *
 * Create popups, layers and swipe actions (`rememberPopup`, `rememberLayer`, `rememberSwipeActions`) **below** the host,
 * inside its [content]: they bind to the stack at creation. Popup content sees the composition locals of its call site.
 */
@Composable
public fun PopupHost(
    modifier: Modifier = Modifier,
    host: LayerHost = rememberLayerHost(),
    contentPassesThrough: Boolean = false,
    suppressed: Boolean = false,
    closeOnWindowBlur: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    // Before the popups below are created: one that starts open reads it right away.
    host.closeOnWindowBlur = closeOnWindowBlur
    SideEffect {
        host.contentPassesThrough = contentPassesThrough
        host.scope = scope
    }
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(host, windowInfo) {
        // Only a loss counts: a window that is not focused yet (Android, while it opens) has not blurred.
        var previous = windowInfo.isWindowFocused
        snapshotFlow { windowInfo.isWindowFocused }.collect { focused ->
            if (previous && !focused && !host.suppressed) host.stack.windowBlur()
            previous = focused
        }
    }
    val outer = LocalLayerHost.current?.takeIf { it !== host }
    val hidden = suppressed || outer?.suppressed == true
    host.updateSuppressed(hidden) { host.hasFocus }
    val isInert = host.pageInert
    val keySentinel = remember { FocusRequester() }
    val layersOpen = !hidden && host.entries.any { it.active() }
    val focusManager = LocalFocusManager.current
    DisposableEffect(host, hidden) {
        // Not placed is not enough for keys: whatever is hidden gives up focus. Focus that moved elsewhere stays.
        if (hidden && (host.layerFocusCount > 0 || host.persistentFocusCount > 0 || host.sentinelFocused)) {
            focusManager.clearFocus(force = true)
        }
        onDispose { }
    }
    LaunchedEffect(host, hidden) {
        if (!hidden) host.restoreSuppressedFocus()
    }
    LaunchedEffect(layersOpen, host.hasFocus) {
        // Keys only reach a focused element. With a layer open and nothing focused (a hover-opened tooltip), park focus on a
        // zero sized sentinel so Escape still arrives; give it back once the layers are gone.
        if (layersOpen && !host.hasFocus) {
            keySentinel.requestFocus()
        } else if (!layersOpen && host.sentinelFocused) {
            focusManager.clearFocus()
        }
    }
    CompositionLocalProvider(LocalLayerHost provides host) {
        Box(modifier.layerHostInput(host).onFocusChanged { host.hasFocus = it.hasFocus }.focusGroup()) {
            // Lowest child: only hit where nothing above it was, so reaching it means the press landed on empty host area.
            Box(Modifier.matchParentSize().then(HostCatcherElement(host)))
            Box(
                Modifier
                    .size(0.dp)
                    .focusProperties { canFocus = layersOpen && host.nothingFocused }
                    .onFocusChanged { host.sentinelFocused = it.isFocused }
                    .focusRequester(keySentinel)
                    .focusable()
                    .semantics { hideFromAccessibility() },
            )
            Box(
                Modifier
                    .then(
                        if (isInert) {
                            Modifier.focusProperties { canFocus = false }.inertPage().then(InertElement)
                        } else {
                            Modifier
                        },
                    )
                    .focusRequester(host.pageRequester)
                    .focusGroup()
                    .then(PageElement),
            ) { content() }
            if (isInert) InertPageCover()
            Box(Modifier.fillMaxSize()) {
                val layers = host.entries.filterNot { it.drawsAbove() }
                // The popups below the topmost modal one are inert like the page. A modal layer of your own, which renders
                // nothing here, may have its element inside one of them, so it makes none of them inert.
                val topModal = if (hidden) -1 else layers.indexOfLast { it.render != null && it.modal() }
                layers.forEachIndexed { index, layer ->
                    key(layer) {
                        if (index == topModal && index > 0) InertPageCover()
                        // Registered before the layer's content, so Back handlers inside it come first.
                        LayerBackEffect(host, layer)
                        layer.render?.let { render ->
                            val behind = if (index < topModal) Modifier.inertPage().then(InertElement) else Modifier
                            Box(Modifier.suppressible(host).then(behind)) { render(host) }
                        }
                    }
                }
                for (layer in host.entries.filter { it.drawsAbove() }.sortedBy { it.rank }) {
                    key(layer) {
                        if (!layer.persistent) LayerBackEffect(host, layer)
                        layer.render?.let { render -> Box(Modifier.suppressible(host)) { render(host) } }
                    }
                }
            }
        }
    }
}

/**
 * Registers Back for one open layer. The dispatcher asks the newest handler first, so nested popups close innermost
 * first, and handlers the app added earlier (its navigation) wait until no layer is left.
 */
@Composable
private fun LayerBackEffect(host: LayerHost, layer: HostedLayer) {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher ?: return
    val popup = layer.popup
    // Not the exit animation: a closing popup must not swallow Back.
    val handlesBack = if (popup != null) popup.open && (popup.preset.closesOnEscape || popup.modal) else layer.active()
    if (!handlesBack) return
    val handler = remember(dispatcher, host) {
        // Hidden layers leave Back to the app.
        object : NavigationEventHandler<NavigationEventInfo>(NavigationEventInfo.None, isBackEnabled = !host.suppressed) {
            override fun onBackCompleted() {
                val _ = host.stack.back()
            }
        }
    }
    DisposableEffect(handler) {
        dispatcher.addHandler(handler)
        onDispose { handler.remove() }
    }
    // Disabled, not removed, while hidden: added again it would come before the Back handlers of the layer's own content.
    val hidden = host.suppressed
    SideEffect { handler.isBackEnabled = !hidden }
}

internal const val PERSISTENT_RANK = 0
internal const val TOP_RANK = 1
internal const val ANNOUNCER_RANK = 2

/** The [HostedLayer.rank] of the persistent layer the content is in, if any. */
internal val LocalLayerRank = compositionLocalOf<Int?> { null }

// A modal popup stays with the others, which it makes inert.
private fun HostedLayer.drawsAbove(): Boolean = persistent || (rank != null && popup?.modal == false)

internal object PageKey

/** Marks the page below the host, so a layer can tell whether its element is part of it. */
/** Marks a subtree a modal layer makes inert, so that shortcuts declared in it rest. */
internal data object InertMarkerKey

private data object InertElement : ModifierNodeElement<InertNode>() {
    override fun create(): InertNode = InertNode()

    override fun update(node: InertNode): Unit = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "popupHostInert"
    }
}

private class InertNode : Modifier.Node(), TraversableNode {
    override val traverseKey: Any get() = InertMarkerKey
}

private data object PageElement : ModifierNodeElement<PageNode>() {
    override fun create(): PageNode = PageNode()

    override fun update(node: PageNode): Unit = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "popupHostPage"
    }
}

private class PageNode : Modifier.Node(), TraversableNode {
    override val traverseKey: Any get() = PageKey
}

private class DownRecord(val position: Offset, val kind: PointerKind)

internal fun Modifier.layerHostInput(host: LayerHost): Modifier = this
    .onGloballyPositioned {
        host.originInRoot = it.positionInRoot()
        host.size = it.size
    }
    .onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape && !host.suppressed) host.stack.escape(host.composing.any { it() }) else false
    }
    .then(HostPointerElement(host))

/**
 * The host's pointer observer. Unlike `Modifier.pointerInput` it **shares** the pointer input with the siblings below it
 * (see [PointerInputModifierNode.sharePointerInputWithSiblings]) for presses on empty host area while no modal layer is
 * open, so a full size host placed as a sibling overlay is transparent: it still sees every press (to dismiss and to learn
 * the pointer kind), but does not take the hit from the page underneath. Presses that hit pointer handling content of the
 * host (or popup content) are not shared unless [PopupHost]'s `contentPassesThrough` is set, and a modal layer swallows
 * the press and makes everything inert.
 */
private class HostPointerElement(private val host: LayerHost) : ModifierNodeElement<HostPointerNode>() {
    override fun create(): HostPointerNode = HostPointerNode(host)

    override fun update(node: HostPointerNode) = node.update(host)

    override fun equals(other: Any?): Boolean = other is HostPointerElement && other.host === host

    override fun hashCode(): Int = host.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "layerHostInput"
    }
}

private class HostPointerNode(private var host: LayerHost) : DelegatingNode(), PointerInputModifierNode {
    private val input = delegate(SuspendingPointerInputModifierNode { observePresses(host) })

    fun update(host: LayerHost) {
        if (this.host !== host) {
            this.host = host
            input.resetPointerInputHandler()
        }
    }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) =
        input.onPointerEvent(pointerEvent, pass, bounds)

    override fun onCancelPointerInput() = input.onCancelPointerInput()

    override fun sharePointerInputWithSiblings(): Boolean {
        // Evaluated by the parent right after hit testing the host's subtree (see HostCatcherNode for what was set by then).
        val onPopupContent = host.contentHit
        val onEmptyArea = host.emptyHit
        host.contentHit = false
        host.emptyHit = false
        if (onPopupContent || (host.modalOpen && !host.suppressed)) return false
        return onEmptyArea || host.contentPassesThrough
    }
}

/** Places [HostCatcherNode] below everything else in the host. */
private class HostCatcherElement(private val host: LayerHost) : ModifierNodeElement<HostCatcherNode>() {
    override fun create(): HostCatcherNode = HostCatcherNode(host)

    override fun update(node: HostCatcherNode) {
        node.host = host
    }

    override fun equals(other: Any?): Boolean = other is HostCatcherElement && other.host === host

    override fun hashCode(): Int = host.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "layerHostCatcher"
    }
}

/**
 * Sits on a full size layer under the host's content. The hit test visits children topmost first and only reaches this one
 * when no pointer handling node above it took the press, so its sharing query marks "the press landed on empty host area";
 * the host's own node reads that flag right after to decide whether the siblings below may see the press too.
 */
private class HostCatcherNode(var host: LayerHost) : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) = Unit

    override fun onCancelPointerInput() = Unit

    override fun sharePointerInputWithSiblings(): Boolean {
        host.emptyHit = true
        return true
    }
}

/**
 * Marks the element it is applied to (the popup content) as something that intercepts pointer input: it takes the press
 * for itself instead of sharing it with the siblings below the [PopupHost]. It has no pointer handling of its own; it
 * only tells the host's node, at hit test time, that the content was hit (the host decides sharing after hitting its
 * subtree, see [HostPointerNode]).
 */
internal class PopupContentHitElement(private val host: LayerHost) : ModifierNodeElement<PopupContentHitNode>() {
    override fun create(): PopupContentHitNode = PopupContentHitNode(host)

    override fun update(node: PopupContentHitNode) {
        node.host = host
    }

    override fun equals(other: Any?): Boolean = other is PopupContentHitElement && other.host === host

    override fun hashCode(): Int = host.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "popupContentHit"
    }
}

internal class PopupContentHitNode(var host: LayerHost) : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) = Unit

    override fun onCancelPointerInput() = Unit

    override fun sharePointerInputWithSiblings(): Boolean {
        host.contentHit = true
        return false
    }
}

private suspend fun PointerInputScope.observePresses(host: LayerHost) {
    val swallowed = HashSet<PointerId>()
    val downs = HashMap<PointerId, DownRecord>()
    val interrupted = HashSet<PointerId>()
    var suppressions = host.suppressions
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (suppressions != host.suppressions) {
                suppressions = host.suppressions
                // A gesture under way when the layers were hidden ends here: consumed, it is no click and no drag.
                interrupted += downs.keys
                interrupted += swallowed
                downs.clear()
                swallowed.clear()
                host.stack.pointerCancel()
            }
            for (change in event.changes) {
                if (change.id in interrupted) {
                    change.consume()
                    if (!change.pressed) interrupted.remove(change.id)
                    continue
                }
                // Hidden layers take no part: presses are the page's, and dismiss nothing.
                if (host.suppressed) continue
                val root = change.position + host.originInRoot
                val kind = change.type.toGestureKind()
                val pressedNow = change.pressed
                val before = change.previousPressed
                if (pressedNow && !before) {
                    host.lastPointerKind = kind
                    host.pressListeners.forEach { it() }
                    downs[change.id] = DownRecord(root, kind)
                    val swallow = host.stack.isInert(root)
                    val outcome = host.stack.pointerDown(root, kind)
                    if (swallow || outcome.consumed) {
                        swallowed += change.id
                        change.consume()
                    }
                } else if (pressedNow) {
                    val down = downs[change.id]
                    if (down != null && down.kind == PointerKind.Touch && (root - down.position).getDistance() > viewConfiguration.touchSlop) {
                        host.stack.pointerUp(moved = true)
                        downs.remove(change.id)
                    }
                    if (change.id in swallowed) change.consume()
                } else if (before) {
                    val down = downs.remove(change.id)
                    // Already consumed here: the system took the touch over (Android's back gesture), so it was no press.
                    if (down != null && down.kind == PointerKind.Touch) {
                        if (change.isConsumed) host.stack.pointerCancel() else host.stack.pointerUp(moved = false)
                    }
                    if (swallowed.remove(change.id)) change.consume()
                }
            }
        }
    }
}

/**
 * Joins the stack for the duration of a gesture so Escape reaches it (topmost first) and the host keeps a key target
 * alive while nothing is focused. Returns the function that leaves again. Used by drags and resizes to cancel on Escape.
 */
internal fun LayerHost.bindEscape(onEscape: () -> Unit): () -> Unit {
    val binding = stack.bind(
        com.mikepenz.uisdk.core.layer.LayerOptions(
            onDismiss = { reason -> if (reason == com.mikepenz.uisdk.core.layer.LayerDismissReason.EscapeKey) onEscape() },
        ),
    )
    val hosted = HostedLayer(render = null, modal = { false })
    add(hosted)
    return {
        binding.unbind()
        remove(hosted)
    }
}
