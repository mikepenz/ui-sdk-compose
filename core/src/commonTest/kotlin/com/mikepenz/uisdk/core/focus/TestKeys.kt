package com.mikepenz.uisdk.core.focus

fun key(
    k: NavKey,
    shift: Boolean = false,
    ctrl: Boolean = false,
    meta: Boolean = false,
    alt: Boolean = false,
    composing: Boolean = false,
    prevented: Boolean = false,
) = NavEvent(k, 0, shift, ctrl, meta, alt, composing, prevented)

fun ch(c: Char, ctrl: Boolean = false, meta: Boolean = false, shift: Boolean = false, alt: Boolean = false) =
    NavEvent(NavKey.Character, c.code, shift, ctrl, meta, alt)

val Up = key(NavKey.ArrowUp)
val Down = key(NavKey.ArrowDown)
val Left = key(NavKey.ArrowLeft)
val Right = key(NavKey.ArrowRight)
val Home = key(NavKey.Home)
val End = key(NavKey.End)
