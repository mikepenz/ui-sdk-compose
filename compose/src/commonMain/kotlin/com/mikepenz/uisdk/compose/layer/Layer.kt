package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.platform.InspectorInfo
import com.mikepenz.uisdk.compose.popup.isTraversal
import com.mikepenz.uisdk.core.layer.LayerDismissReason
import com.mikepenz.uisdk.core.layer.LayerOptions
import com.mikepenz.uisdk.core.layer.LayerStack
import com.mikepenz.uisdk.core.layer.LayerState

/**
 * A layer of your own (a drawer, a command palette, a custom overlay) on the shared [LayerStack] (ui-sdk `bindLayer`).
 * While [active] it takes part in Escape (topmost only), outside presses and window blur next to every popup. The
 * region that counts as *inside* is whatever [layer] marks; presses elsewhere ask [onDismiss] to close it.
 *
 * Create it with [rememberLayer] and mark the layer's element with [Modifier.layer].
 */
@Stable
public class LayerHandle internal constructor(
    /** The stack the layer joins: the host's, or a private one when no [PopupHost] is above. */
    public val stack: LayerStack,
    internal val host: LayerHost?,
) {
    internal var inPageElements: Int by mutableIntStateOf(0)
    internal val trapRequester = FocusRequester()
    private var boundsState by mutableStateOf<Rect?>(null)
    private var tick by mutableIntStateOf(0)
    internal var binding: LayerState? = null
    internal var active: Boolean = false
    internal var modal: Boolean by mutableStateOf(false)
    internal var closeOnBlur: Boolean = false
    internal var onDismiss: (LayerDismissReason) -> Unit = {}
    internal var extraContains: (Offset) -> Boolean = { false }

    /** Whether no host above renders this layer: Escape is then only seen while focus is inside the marked element. */
    public val standalone: Boolean get() = host == null

    /** The bounds of the element marked with [Modifier.layer] in root coordinates, or null while it is not on screen. */
    public val bounds: Rect? get() = boundsState

    /** Whether the layer is on its stack right now. Observable. */
    public val isBound: Boolean
        get() {
            @Suppress("UNUSED_VARIABLE")
            val read = tick
            return binding?.isBound == true
        }

    internal fun report(rect: Rect?) {
        boundsState = rect
    }

    internal fun contains(target: Any?): Boolean {
        val point = target as? Offset ?: return false
        return boundsState?.contains(point) == true || extraContains(point)
    }

    internal fun bind() {
        if (binding?.isBound == true) return
        binding = stack.bind(
            LayerOptions(
                onDismiss = { reason -> onDismiss(reason) },
                contains = ::contains,
                modal = modal,
                topLayer = true,
                closeOnBlur = closeOnBlur,
            ),
        )
        tick++
    }

    internal fun unbind() {
        binding?.unbind()
        binding = null
        tick++
    }
}

/**
 * Joins the shared layer stack while [active] (ui-sdk `bindLayer`). [onDismiss] receives why the layer is asked to
 * close: Escape while it is topmost, a press outside [Modifier.layer]'s element or the optional [contains] region
 * (pointer positions in root coordinates), or the window losing focus when [closeOnBlur]. The owner decides by changing
 * its own state. A [modal] layer swallows the dismissing press and makes the page inert (for an element inside the page
 * itself see [Modifier.layer]).
 */
@Composable
public fun rememberLayer(
    active: Boolean = true,
    modal: Boolean = false,
    closeOnBlur: Boolean = false,
    contains: (Offset) -> Boolean = { false },
    onDismiss: (LayerDismissReason) -> Unit,
): LayerHandle {
    val host = LocalLayerHost.current
    val handle = remember(host) { LayerHandle(host?.stack ?: LayerStack(), host) }
    val latest by rememberUpdatedState(onDismiss)
    val hostedLayer = remember(handle) {
        HostedLayer(render = null, modal = { handle.modal }, inPage = { handle.inPageElements > 0 })
    }
    // Assigned during composition (not in a SideEffect): effects below run before side effects and bind with these values.
    handle.modal = modal
    handle.closeOnBlur = closeOnBlur
    handle.extraContains = contains
    handle.onDismiss = { latest(it) }
    handle.active = active
    DisposableEffect(handle, active, modal, closeOnBlur) {
        if (active) {
            handle.bind()
            host?.add(hostedLayer)
        }
        onDispose {
            handle.unbind()
            host?.remove(hostedLayer)
        }
    }
    return handle
}

/**
 * Marks this element as the inside of [layer]: its bounds (root coordinates) are what an outside press is measured
 * against. Without a [PopupHost] above (a standalone layer) it also handles Escape while focus is inside the element.
 *
 * The element may sit in the page itself (a panel, a custom sheet) rather than in popup content. A modal layer then keeps
 * the element usable, swallows presses beside it and holds Tab inside; it cannot hide the rest of the page from
 * accessibility services, so render it with `PopupContent` when it must.
 */
public fun Modifier.layer(layer: LayerHandle): Modifier = this
    .then(if (layer.host != null) Modifier.suppressible(layer.host) else Modifier)
    .onGloballyPositioned { layer.report(it.boundsInRoot()) }
    .then(if (layer.modal && !layer.standalone) Modifier.then(InPageElement(layer)).inPageTrap(layer) else Modifier)
    .then(
        if (layer.standalone) {
            Modifier.onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) layer.stack.escape() else false
            }
        } else {
            Modifier
        },
    )

/** Tab stays in a modal layer that sits in the page; the page around it isn't inert then (see [InPageElement]). */
private fun Modifier.inPageTrap(layer: LayerHandle): Modifier = this
    .focusRequester(layer.trapRequester)
    .focusProperties {
        onExit = {
            val free = layer.host?.persistentPressed == true || layer.host?.suppressed == true
            if (layer.inPageElements > 0 && layer.modal && !free) {
                when {
                    requestedFocusDirection == FocusDirection.Next -> layer.trapRequester.requestFocus()
                    requestedFocusDirection.isTraversal -> cancelFocusChange()
                }
            }
        }
    }
    .focusGroup()

/** Counts the elements of [layer] that are part of the page below the host. */
private data class InPageElement(private val layer: LayerHandle) : ModifierNodeElement<InPageNode>() {
    override fun create(): InPageNode = InPageNode(layer)

    override fun update(node: InPageNode): Unit = node.update(layer)

    override fun InspectorInfo.inspectableProperties() {
        name = "layerInPage"
    }
}

private class InPageNode(private var layer: LayerHandle) : Modifier.Node() {
    private var counted = false

    override fun onAttach() {
        counted = findNearestAncestor(PageKey) != null
        if (counted) layer.inPageElements++
    }

    override fun onDetach() {
        if (counted) layer.inPageElements--
        counted = false
    }

    fun update(next: LayerHandle) {
        if (next === layer) return
        onDetach()
        layer = next
        onAttach()
    }
}
