package com.mikepenz.uisdk.compose.platform

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.keys.composedByAlt
import com.mikepenz.uisdk.compose.keys.toKeyChord
import com.mikepenz.uisdk.compose.keys.trackKeyLayout
import com.mikepenz.uisdk.compose.layer.InertMarkerKey
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.popup.LocalPopupParent
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.platform.ShortcutInput
import com.mikepenz.uisdk.core.platform.ShortcutLayer
import com.mikepenz.uisdk.core.platform.ShortcutOptions
import com.mikepenz.uisdk.core.platform.ShortcutRegistry
import com.mikepenz.uisdk.core.platform.ariaKeyshortcuts
import com.mikepenz.uisdk.core.platform.createShortcutRegistry
import com.mikepenz.uisdk.core.platform.formatShortcut

/** The registry of the surrounding [ShortcutHost], or `null`. */
public val LocalShortcutRegistry: ProvidableCompositionLocal<ShortcutRegistry?> = staticCompositionLocalOf<ShortcutRegistry?> { null }

/** The layer shortcuts declared here belong to; provided by [ShortcutLayer]. */
public val LocalShortcutLayer: ProvidableCompositionLocal<ShortcutLayer?> = staticCompositionLocalOf<ShortcutLayer?> { null }

internal class HostState {
    var textSessions = 0
    var markedInputs = 0
    val held = HashSet<Key>()
    var repeated = false
    var swallowTyped = false
    val inInput: Boolean get() = textSessions > 0 || markedInputs > 0
}

internal val LocalShortcutHostState = staticCompositionLocalOf<HostState?> { null }

/** Creates the registry [ShortcutHost] uses, with `mod` resolved through [LocalIsApple]. */
@Composable
public fun rememberShortcutRegistry(): ShortcutRegistry {
    val apple by rememberUpdatedState(LocalIsApple.current)
    return remember { createShortcutRegistry { apple } }
}

/**
 * Where the app's global shortcuts live (ui-sdk `registerShortcut`): it hears the keys that nothing below it used and
 * runs what was declared with [rememberShortcut] or registered in [registry]. Place it at the root, **around**
 * `PopupHost`, so keys pressed in popups reach it too.
 *
 * While a text field has focus only shortcuts with Ctrl, Meta or Alt run, unless their [ShortcutInput] says otherwise.
 * With [captureKeys] the host takes focus when nothing inside it has it, so shortcuts work before anything was clicked;
 * turn it off if something else owns that. Custom editors that are not text fields mark themselves with [shortcutInput].
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
public fun ShortcutHost(
    modifier: Modifier = Modifier,
    registry: ShortcutRegistry = rememberShortcutRegistry(),
    captureKeys: Boolean = true,
    content: @Composable () -> Unit,
) {
    val state = remember {
        trackKeyLayout()
        HostState()
    }
    val sentinel = remember { FocusRequester() }
    var hostFocused by remember { mutableStateOf(false) }
    var sentinelFocused by remember { mutableStateOf(false) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    // A key released in another window never reports; forget what was held.
    LaunchedEffect(windowFocused) { state.held.clear() }
    if (captureKeys) {
        LaunchedEffect(hostFocused) {
            if (!hostFocused) {
                // Give a focus move under way the chance to land first.
                repeat(2) { withFrameNanos { } }
                if (!hostFocused) sentinel.requestFocus()
            }
        }
    }
    CompositionLocalProvider(LocalShortcutRegistry provides registry, LocalShortcutHostState provides state) {
        Box(
            modifier
                .onPreviewKeyEvent { event ->
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            state.repeated = !state.held.add(event.key)
                            val chord = event.toKeyChord()
                            val typed = chord.key.length == 1 && !chord.ctrl && !chord.meta && !chord.alt
                            // A field would type the character before it bubbled up, so those are taken on the way down.
                            state.swallowTyped = state.inInput &&
                                typed &&
                                withChangeEvent(event) {
                                    registry.handle(chord, inInput = true, repeated = state.repeated) { it == ShortcutInput.Always }
                                }
                            state.swallowTyped
                        }
                        KeyEventType.KeyUp -> {
                            state.held.remove(event.key)
                            state.swallowTyped = false
                            false
                        }
                        else -> state.swallowTyped
                    }
                }
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val chord = event.toKeyChord()
                    val ran = withChangeEvent(event) { registry.handle(chord, inInput = state.inInput, repeated = state.repeated) }
                    // Desktop inserts what Option composed from a later event, which the shortcut takes too.
                    if (ran && state.inInput && event.composedByAlt(chord)) state.swallowTyped = true
                    ran
                }
                .onFocusChanged {
                    hostFocused = it.hasFocus
                    // With nothing focused the release never arrives; the next press would look like a repeat.
                    if (!it.hasFocus) state.held.clear()
                }
                .focusGroup(),
            propagateMinConstraints = true,
        ) {
            if (captureKeys) {
                Box(
                    Modifier
                        .requiredSize(0.dp)
                        .focusProperties { canFocus = !hostFocused || sentinelFocused }
                        .onFocusChanged { sentinelFocused = it.isFocused }
                        .focusRequester(sentinel)
                        .focusable()
                        .semantics { hideFromAccessibility() },
                )
            }
            InterceptPlatformTextInput({ request, next ->
                state.textSessions++
                try {
                    next.startInputMethod(request)
                } finally {
                    state.textSessions--
                }
            }) { content() }
        }
    }
}

/** Marks a custom editor: while it has focus, shortcuts treat keys as typing, as in a text field. */
public fun Modifier.shortcutInput(): Modifier = composed {
    val state = LocalShortcutHostState.current ?: return@composed Modifier
    var focused by remember { mutableStateOf(false) }
    DisposableEffect(state) {
        onDispose { if (focused) state.markedInputs-- }
    }
    Modifier.onFocusChanged {
        if (it.hasFocus != focused) {
            focused = it.hasFocus
            state.markedInputs += if (focused) 1 else -1
        }
    }
}

/**
 * Gives the shortcuts declared in [content] precedence over the page's (ui-sdk `layer`), like a popup's own. While a
 * [modal] layer is composed, shortcuts below it rest.
 */
@Composable
public fun ShortcutLayer(modal: Boolean = true, content: @Composable () -> Unit) {
    val registry = requireNotNull(LocalShortcutRegistry.current) { "ShortcutLayer needs a ShortcutHost above it." }
    var layer by remember { mutableStateOf<ShortcutLayer?>(null) }
    // The layer of a hidden popup does not keep the shortcuts below it at rest.
    val hidden = LocalLayerHost.current?.suppressed == true && LocalPopupParent.current != null
    DisposableEffect(registry, modal, hidden) {
        val opened = if (hidden) null else registry.openLayer(modal)
        if (opened != null) layer = opened
        onDispose { opened?.let { registry.closeLayer(it) } }
    }
    CompositionLocalProvider(LocalShortcutLayer provides layer, content = content)
}

/** Turns the scope [name] on while this element has focus inside it. */
public fun Modifier.shortcutScope(name: String): Modifier = composed {
    val registry = LocalShortcutRegistry.current ?: return@composed Modifier
    var focused by remember { mutableStateOf(false) }
    DisposableEffect(registry, name) {
        onDispose { if (focused) registry.setScope(name, false) }
    }
    Modifier.onFocusChanged {
        if (it.hasFocus != focused) {
            focused = it.hasFocus
            registry.setScope(name, focused)
        }
    }
}

/**
 * Declares a global shortcut for as long as this is composed (ui-sdk `registerShortcut`): [keys] like `"mod+k"` run
 * [onTrigger] wherever focus is inside the [ShortcutHost]. [description] is what a help screen shows (see
 * [ShortcutRegistry.list]), [scope] limits it to a named area, [repeat] runs it again while the keys are held and
 * [condition] is checked on every press.
 *
 * Page shortcuts declared inside `PopupHost` pause while a modal popup is open; those declared in the popup's content,
 * and [persistent] ones, keep working. Those declared in a popup rest while its `PopupHost` is suppressed. Among shortcuts with the same keys the one in the topmost layer, then the latest, wins.
 */
@Composable
public fun rememberShortcut(
    keys: String,
    description: String? = null,
    scope: String? = null,
    allowInInput: ShortcutInput = ShortcutInput.Modifier,
    repeat: Boolean = false,
    persistent: Boolean = false,
    condition: () -> Boolean = { true },
    onTrigger: () -> Unit,
) {
    val registry = requireNotNull(LocalShortcutRegistry.current) { "rememberShortcut needs a ShortcutHost above it." }
    val layer = LocalShortcutLayer.current
    val host = LocalLayerHost.current
    val onPage = LocalPopupParent.current == null && layer == null
    val latestCondition by rememberUpdatedState(condition)
    val latestTrigger by rememberUpdatedState(onTrigger)
    DisposableEffect(registry, keys, description, scope, layer, allowInInput, repeat, persistent, host, onPage) {
        val remove = registry.register(
            keys,
            ShortcutOptions(
                description = description,
                scope = scope,
                layer = layer,
                allowInInput = allowInInput,
                repeat = repeat,
                persistent = persistent,
                condition = {
                    latestCondition() && (onPage || host?.suppressed != true) && (persistent || !onPage || host?.modalOpen != true)
                },
            ),
        ) { latestTrigger() }
        onDispose { remove() }
    }
}

/** The [ShortcutBinding.global] half of [shortcuts]. */
internal fun Modifier.globalShortcuts(bindings: List<ShortcutBinding>): Modifier = composed {
    val registry = LocalShortcutRegistry.current
    if (registry == null) return@composed Modifier
    val layer = LocalShortcutLayer.current
    val host = LocalLayerHost.current
    val popup = LocalPopupParent.current
    val latest by rememberUpdatedState(bindings.toList())
    val anchor = remember { ShortcutAnchor() }
    val specs = bindings.map { it.spec }
    DisposableEffect(registry, specs, layer, host, popup) {
        val removals = specs.mapIndexed { index, spec ->
            val options = ShortcutOptions(
                layer = layer,
                condition = {
                    anchor.attachedAndActive() &&
                        host?.suppressed != true &&
                        popup?.open != false &&
                        (popup != null || host == null || !host.modalOpen || host.pageInert)
                },
            )
            registry.register(spec, options) { latest[index].action() }
        }
        onDispose { removals.forEach { it() } }
    }
    ShortcutAnchorElement(anchor)
}

private class ShortcutAnchor {
    var node: ShortcutAnchorNode? = null

    fun attachedAndActive(): Boolean = node?.let { it.isAttached && it.findNearestAncestor(InertMarkerKey) == null } == true
}

private data class ShortcutAnchorElement(private val anchor: ShortcutAnchor) : ModifierNodeElement<ShortcutAnchorNode>() {
    override fun create(): ShortcutAnchorNode = ShortcutAnchorNode(anchor)

    override fun update(node: ShortcutAnchorNode) {
        node.anchor = anchor
        anchor.node = node
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "shortcuts"
    }
}

private class ShortcutAnchorNode(var anchor: ShortcutAnchor) : Modifier.Node() {
    override fun onAttach() {
        anchor.node = this
    }
}

/** A shortcut as people read it and as assistive technology announces it. */
public data class ShortcutHint(
    /** Like `⌘K` or `Ctrl+K`. */
    val text: String,
    /** The `aria-keyshortcuts` value, like `Meta+K`. */
    val ariaKeyshortcuts: String,
)

/** The [ShortcutHint] of [keys] on this platform (ui-sdk `useShortcutHint`). */
@Composable
public fun rememberShortcutHint(keys: String): ShortcutHint {
    val apple = LocalIsApple.current
    return remember(keys, apple) { ShortcutHint(formatShortcut(keys, apple), ariaKeyshortcuts(keys, apple)) }
}
