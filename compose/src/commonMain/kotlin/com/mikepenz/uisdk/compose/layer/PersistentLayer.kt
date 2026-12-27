package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

private class PersistentRegion {
    var bounds: Rect? = null
    private var focused = false

    fun setFocus(host: LayerHost, has: Boolean) {
        if (has == focused) return
        focused = has
        host.persistentFocusCount += if (has) 1 else -1
    }
}

/**
 * Keeps this element usable over every popup and layer of the [PopupHost] (ui-sdk `bindPersistentLayer`): pressing it
 * never dismisses one, a modal layer does not swallow the press, and focus moving into it is not `focus-out`.
 *
 * It does not move the element: content of the page stays below backdrops and, under a modal layer, out of the focus order
 * and the semantics tree. Use [PersistentLayer] to also draw it above everything. While the host is suppressed the
 * element is hidden like every layer.
 */
public fun Modifier.persistentLayer(): Modifier = composed {
    val host = LocalLayerHost.current ?: return@composed Modifier
    val region = remember(host) { PersistentRegion() }
    DisposableEffect(host, region) {
        val release = host.stack.bindPersistentLayer { target ->
            target is Offset && region.bounds?.contains(target) == true
        }
        onDispose {
            release()
            region.setFocus(host, false)
            host.persistentPressed = false
        }
    }
    Modifier
        .suppressible(host)
        .onGloballyPositioned { region.bounds = it.boundsInRoot() }
        .onFocusChanged { region.setFocus(host, it.hasFocus) }
        .pointerInput(host) {
            // Set before the element's own handlers ask for focus and cleared after them.
            awaitPointerEventScope {
                while (true) {
                    val initial = awaitPointerEvent(PointerEventPass.Initial)
                    if (initial.changes.any { it.pressed || it.previousPressed }) host.persistentPressed = true
                    val final = awaitPointerEvent(PointerEventPass.Final)
                    if (final.changes.none { it.pressed }) host.persistentPressed = false
                }
            }
        }
}

/**
 * Renders [content] above every popup and layer of the nearest [PopupHost], modal ones included, and makes it a
 * [persistentLayer]: for toasts, a support widget or a player bar that stays usable while a dialog is open. [alignment]
 * places it in the host and [modifier] applies to its box. The content sees the composition locals
 * of this call site; [providers] are applied on top of them. Only the live regions of
 * [com.mikepenz.uisdk.compose.platform.AnnouncerRegions], one invisible pixel each, stay above it.
 * Without a host the content is composed in place.
 */
@Composable
public fun PersistentLayer(
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.TopStart,
    providers: Array<out ProvidedValue<*>> = emptyArray(),
    content: @Composable () -> Unit,
) {
    HostedPersistentLayer(modifier, alignment, providers, onTop = false, content)
}

/** [PersistentLayer]; [onTop] keeps it above the persistent layers that come later, whatever they cover. */
@Composable
internal fun HostedPersistentLayer(
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.TopStart,
    providers: Array<out ProvidedValue<*>> = emptyArray(),
    onTop: Boolean,
    content: @Composable () -> Unit,
) {
    val host = LocalLayerHost.current
    if (host == null) {
        Box(modifier) { content() }
        return
    }
    val latestModifier by rememberUpdatedState(modifier)
    val latestAlignment by rememberUpdatedState(alignment)
    val latestProviders by rememberUpdatedState(providers)
    val locals by rememberUpdatedState(currentCompositionLocalContext)
    val latestContent by rememberUpdatedState(content)
    val rank = if (onTop) ANNOUNCER_RANK else PERSISTENT_RANK
    val layer = remember(host) {
        HostedLayer(
            render = { h ->
                CompositionLocalProvider(locals) {
                    CompositionLocalProvider(*latestProviders, LocalLayerRank provides rank) {
                        Box(Modifier.fillMaxSize()) {
                            Box(
                                Modifier.align(latestAlignment).persistentLayer().then(latestModifier)
                                    .then(PopupContentHitElement(h)),
                            ) { HandedOver { latestContent() } }
                        }
                    }
                }
            },
            modal = { false },
            active = { false },
            persistent = true,
            rank = rank,
        )
    }
    DisposableEffect(layer) {
        host.add(layer)
        onDispose { host.remove(layer) }
    }
}

/**
 * Composes [content] over the whole [PopupHost], above every popup, layer and [PersistentLayer], as part of nothing that
 * a modal layer makes inert. Unlike [PersistentLayer] it claims no area: the content marks what stays usable with
 * [persistentLayer] itself. Popups opened in it are drawn above it. For a toast region, as `UiSdkRoot`'s is.
 */
@Composable
public fun TopLayer(content: @Composable () -> Unit) {
    val host = LocalLayerHost.current ?: return content()
    val locals by rememberUpdatedState(currentCompositionLocalContext)
    val latestContent by rememberUpdatedState(content)
    val layer = remember(host) {
        HostedLayer(
            render = {
                CompositionLocalProvider(locals) {
                    CompositionLocalProvider(LocalLayerRank provides TOP_RANK) { HandedOver { latestContent() } }
                }
            },
            modal = { false },
            active = { false },
            persistent = true,
            rank = TOP_RANK,
        )
    }
    DisposableEffect(layer) {
        host.add(layer)
        onDispose { host.remove(layer) }
    }
}

/**
 * Runs [request], a focus request for an element of a [persistentLayer], so that a modal layer's focus trap lets focus
 * go there as it does when the element is pressed.
 */
public fun LayerHost.focusPersistent(request: () -> Boolean): Boolean {
    persistentPressed = true
    return try {
        request()
    } finally {
        persistentPressed = false
    }
}
