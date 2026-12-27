package com.mikepenz.uisdk.core.change

import com.mikepenz.uisdk.core.interaction.LastInput
import com.mikepenz.uisdk.core.interaction.PointerKind

/**
 * Maps the observed [input] to a [ChangeSource] (ui-sdk `sourceOf`).
 *
 * `null` (no observed input) is [ChangeSource.Programmatic]. A click that carries neither pointer nor keyboard
 * information (e.g. triggered by a screen reader) is [ChangeSource.Virtual] when [isVirtual] is `true`.
 */
public fun sourceOf(input: LastInput?, isVirtual: Boolean = false): ChangeSource = when {
    isVirtual -> ChangeSource.Virtual
    input == null -> ChangeSource.Programmatic
    input is LastInput.Keyboard -> ChangeSource.Keyboard
    input is LastInput.Pointer -> sourceOf(input.kind)
    else -> ChangeSource.Programmatic
}

/** Maps a pointer [kind] to its [ChangeSource]. */
public fun sourceOf(kind: PointerKind): ChangeSource = when (kind) {
    PointerKind.Mouse -> ChangeSource.Mouse
    PointerKind.Touch -> ChangeSource.Touch
    PointerKind.Pen -> ChangeSource.Pen
}
