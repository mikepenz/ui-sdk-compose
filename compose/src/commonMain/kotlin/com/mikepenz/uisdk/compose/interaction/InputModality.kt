package com.mikepenz.uisdk.compose.interaction

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.keys.isModifierKey
import com.mikepenz.uisdk.compose.keys.toPointerKind
import com.mikepenz.uisdk.core.interaction.InputModalityTracker

/**
 * The shared [InputModalityTracker] of the nearest [InputModalityProvider], or `null`. Focus usually arrives *after* the
 * key press that caused it (Tab), and that key press is seen by the previously focused element, so keyboard-vs-pointer
 * has to be tracked above the elements.
 */
public val LocalInputModality: ProvidableCompositionLocal<InputModalityTracker?> = staticCompositionLocalOf<InputModalityTracker?> { null }

/**
 * Observes every key-down (preview pass) and pointer press below it, never consuming anything, and publishes the
 * resulting modality through [LocalInputModality]. Elements tracked with [rememberInteractionState] use it to decide
 * whether focus came from the keyboard (`focusVisible`). Put it once near the root.
 *
 * Bare modifier keys and hover movement do not change the modality (matching `:focus-visible`).
 */
@Composable
public fun InputModalityProvider(
    modifier: Modifier = Modifier,
    tracker: InputModalityTracker = remember { InputModalityTracker() },
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalInputModality provides tracker) {
        Box(modifier.inputModality(tracker)) { content() }
    }
}

/** Feeds [tracker] from key-downs and pointer presses of this subtree without consuming events. */
public fun Modifier.inputModality(tracker: InputModalityTracker): Modifier = this
    .onPreviewKeyEvent { event ->
        if (event.isKeyDown) tracker.onKeyDown(isModifier = event.isModifierKey)
        false
    }
    .pointerInput(tracker) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) {
                    event.changes.firstOrNull()?.let { tracker.onPointer(it.type.toPointerKind()) }
                }
            }
        }
    }
