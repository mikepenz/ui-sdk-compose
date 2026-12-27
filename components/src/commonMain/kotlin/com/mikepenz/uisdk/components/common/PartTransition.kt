package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility

/** The default of a part state's `completeTransition`: nothing is animating. */
internal val NoTransition: () -> Unit = {}

/** Enter and exit of one part, in the shape of `PopupHandle`: two style flags and [complete] to end an exit. */
internal class PartTransition(val mounted: Boolean, val startingStyle: Boolean, val endingStyle: Boolean, val complete: () -> Unit)

/** A part shown while [open] is composed from the start at rest; with [animated] it outlives [open] until completed. */
@Composable
internal fun rememberPartTransition(open: Boolean, animated: Boolean): PartTransition {
    var present by remember { mutableStateOf(open) }
    var entered by remember { mutableStateOf(open) }
    val latest by rememberUpdatedState(open)
    val complete = remember {
        {
            if (!latest) present = false
        }
    }
    LaunchedEffect(open) {
        if (open) {
            present = true
            withFrameNanos { }
        }
        entered = open
    }
    val mounted = open || (animated && present)
    return PartTransition(mounted, animated && open && !entered, mounted && !open, complete)
}

/** `inert` for content that is animating out: no pointer, no focus, nothing for screen readers. Apply it last. */
@OptIn(ExperimentalComposeUiApi::class)
internal fun Modifier.exiting(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}
    .focusProperties { onEnter = { cancelFocusChange() } }
    .focusGroup()
    .hideSubtreeFromAccessibility()
