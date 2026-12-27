package com.mikepenz.uisdk.components.roving

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.components.common.takesOfferedName
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.keys.toKeyChord
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey

/**
 * Makes an element pressable without adding a focus target (focus comes from the roving item modifier): primary
 * pointer click, the accessibility click action and Enter/Space ([enter]/[space]) key presses. A disabled element
 * ignores everything. [onPress] receives the [ChangeSource] of the input.
 */
@Composable
internal fun Modifier.pressable(
    enabled: Boolean,
    enter: Boolean = true,
    space: Boolean = true,
    onPress: (ChangeSource) -> Unit,
): Modifier {
    val pressNow by rememberUpdatedState(onPress)
    return this
        .takesOfferedName()
        .semantics {
            onClick {
                if (enabled) pressNow(ChangeSource.Virtual)
                enabled
            }
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                waitForUpOrCancellation() ?: return@awaitEachGesture
                pressNow(down.type.toChangeSource())
            }
        }
        .onKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown || e.isCtrlPressed || e.isMetaPressed || e.isAltPressed) return@onKeyEvent false
            val isEnter = e.key == Key.Enter || e.key == Key.NumPadEnter || e.key == Key.DirectionCenter
            val hit = (enter && isEnter) || (space && e.key == Key.Spacebar)
            if (hit && enabled) pressNow(ChangeSource.Keyboard)
            hit
        }
}

/** Flips the element horizontally in right-to-left layouts when [mirror] is set (ui-sdk `*Icon` `mirror`). */
@Composable
internal fun Modifier.mirroredInRtl(mirror: Boolean): Modifier =
    if (mirror && LocalLayoutDirection.current == LayoutDirection.Rtl) graphicsLayer { scaleX = -1f } else this

/** Converts a key-down event to a [NavEvent]; `null` for key-up events. */
internal fun KeyEvent.toNav(): NavEvent? {
    if (type != KeyEventType.KeyDown) return null
    val nav = when (key) {
        Key.DirectionUp -> NavKey.ArrowUp
        Key.DirectionDown -> NavKey.ArrowDown
        Key.DirectionLeft -> NavKey.ArrowLeft
        Key.DirectionRight -> NavKey.ArrowRight
        Key.MoveHome -> NavKey.Home
        Key.MoveEnd -> NavKey.End
        Key.PageUp -> NavKey.PageUp
        Key.PageDown -> NavKey.PageDown
        Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> NavKey.Enter
        Key.Spacebar -> NavKey.Space
        Key.Escape -> NavKey.Escape
        Key.Tab -> NavKey.Tab
        else -> null
    }
    if (nav != null) return NavEvent(nav, 0, isShiftPressed, isCtrlPressed, isMetaPressed, isAltPressed)
    var cp = utf16CodePoint
    // Android (and synthetic events) report no character for a chord such as Ctrl+A: the key names it.
    if (cp <= CONTROL_MAX || cp == DEL) cp = toKeyChord().key.singleOrNull()?.code ?: 0
    return if (cp > CONTROL_MAX && cp != DEL) {
        NavEvent(NavKey.Character, cp, isShiftPressed, isCtrlPressed, isMetaPressed, isAltPressed)
    } else {
        NavEvent(NavKey.Other, 0, isShiftPressed, isCtrlPressed, isMetaPressed, isAltPressed)
    }
}

/** Handles key-down events as [NavEvent]s before the children see them; return `true` to consume the key. */
internal fun Modifier.onPreviewNav(handler: (NavEvent) -> Boolean): Modifier =
    onPreviewKeyEvent { e -> e.toNav()?.let(handler) ?: false }

private const val CONTROL_MAX = 31
private const val DEL = 127
