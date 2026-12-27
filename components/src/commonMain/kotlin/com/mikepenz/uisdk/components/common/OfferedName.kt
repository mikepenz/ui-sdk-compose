package com.mikepenz.uisdk.components.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * A name a wrapper has for the control inside it: a parent cannot write the semantics of an element of its content, so
 * the control takes it itself. The first of those composed in there gets it, not what that one contains or opens; when
 * it leaves, the next one does.
 */
internal class OfferedName {
    /** `null` while the wrapper has no name to give. */
    var name: String? by mutableStateOf(null)

    /** The controls inside, in the order they appeared. */
    val takers: SnapshotStateList<Any> = mutableStateListOf()

    /** Whether a control has it, so that the wrapper does not say it too. */
    val taken: Boolean get() = takers.isNotEmpty()
}

internal val LocalOfferedName: ProvidableCompositionLocal<OfferedName?> = compositionLocalOf { null }

/**
 * Names a control of your own by what a wrapper around it offers: `TooltipTrigger(focusable = false)` of a label tooltip
 * offers the tooltip's text to the control it wraps, since a wrapper cannot write the semantics of an element inside it.
 * Put it on the element of the control that takes focus, as the shipped buttons and toggles do; without such a wrapper
 * it changes nothing.
 *
 * One control takes the name: the first composed inside the wrapper, and the next one when that leaves. A
 * `contentDescription` set on the element before this modifier still wins.
 */
@Composable
public fun Modifier.takesOfferedName(): Modifier {
    val offer = LocalOfferedName.current ?: return this
    val me = remember { Any() }
    // Registered once applied: a control taking the place of another is composed before that one is gone.
    DisposableEffect(offer) {
        offer.takers += me
        onDispose { offer.takers -= me }
    }
    val name = offer.name?.takeIf { offer.takers.firstOrNull() === me } ?: return this
    return semantics { contentDescription = name }
}
