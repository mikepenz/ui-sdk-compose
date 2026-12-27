package com.mikepenz.uisdk.compose.layer

import androidx.compose.ui.input.pointer.PointerType
import com.mikepenz.uisdk.core.gesture.PointerKind

/** Maps a Compose [PointerType] to the gesture [PointerKind] the layer, drag and move behaviors use (erasers count as pens). */
internal fun PointerType.toGestureKind(): PointerKind = when (this) {
    PointerType.Touch -> PointerKind.Touch
    PointerType.Stylus, PointerType.Eraser -> PointerKind.Pen
    else -> PointerKind.Mouse
}
