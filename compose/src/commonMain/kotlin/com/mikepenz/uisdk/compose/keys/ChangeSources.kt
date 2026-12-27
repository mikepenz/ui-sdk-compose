package com.mikepenz.uisdk.compose.keys

import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.pointer.PointerType
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.interaction.PointerKind

/**
 * Maps a Compose [PointerType] to the core [PointerKind]. Erasers are treated as pen input; unknown pointers as mouse.
 */
public fun PointerType.toPointerKind(): PointerKind = when (this) {
    PointerType.Touch -> PointerKind.Touch
    PointerType.Stylus, PointerType.Eraser -> PointerKind.Pen
    else -> PointerKind.Mouse
}

/** Maps a Compose [PointerType] to the [ChangeSource] of changes it produces (ui-sdk `sourceOf`). */
public fun PointerType.toChangeSource(): ChangeSource = when (toPointerKind()) {
    PointerKind.Mouse -> ChangeSource.Mouse
    PointerKind.Touch -> ChangeSource.Touch
    PointerKind.Pen -> ChangeSource.Pen
}

/** Changes caused by a key event always come from the keyboard. */
@Suppress("UnusedReceiverParameter")
public fun KeyEvent.toChangeSource(): ChangeSource = ChangeSource.Keyboard
