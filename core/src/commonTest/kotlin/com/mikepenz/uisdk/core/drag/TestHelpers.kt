package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.PointerKind

fun ptr(x: Double, y: Double, id: Int = 0, kind: PointerKind = PointerKind.Mouse, t: Double = 0.0, button: Int = 0, shift: Boolean = false) =
    PointerInput(x, y, pointerId = id, kind = kind, timeStamp = t, button = button, shift = shift)

fun key(key: String, shift: Boolean = false, alt: Boolean = false, ctrl: Boolean = false, meta: Boolean = false) =
    KeyInput(key, shift = shift, alt = alt, ctrl = ctrl, meta = meta)
