package com.mikepenz.uisdk.core.focus

/** Logical keys understood by the navigation behaviors (focus, selection, list, tree, inline edit). */
public enum class NavKey {
    ArrowUp,
    ArrowDown,
    ArrowLeft,
    ArrowRight,
    Home,
    End,
    PageUp,
    PageDown,
    Enter,
    Space,
    Escape,
    Tab,
    Backspace,
    Delete,
    F2,

    /** A printable character; the code point is in [NavEvent.codePoint] (never a physical key). */
    Character,
    Other,
}

/**
 * A platform independent key press fed to the pure navigation behaviors.
 *
 * The Compose layer converts a `KeyEvent` into this type. [primary] is the "Ctrl/Cmd" modifier of the file manager
 * convention; [ctrl] and [meta] are exposed separately for the few rules (Cmd+Down, Ctrl+N) that distinguish them.
 */
public class NavEvent(
    public val key: NavKey,
    public val codePoint: Int = 0,
    public val shift: Boolean = false,
    public val ctrl: Boolean = false,
    public val meta: Boolean = false,
    public val alt: Boolean = false,
    /** `true` while an input method composition is active (Enter then confirms the composition). */
    public val composing: Boolean = false,
    /** `true` when an earlier handler already handled the event. */
    public val defaultPrevented: Boolean = false,
) {
    /** Ctrl on most platforms, Cmd on Apple platforms; either counts as the "primary" modifier. */
    public val primary: Boolean get() = ctrl || meta

    /** `true` for an arrow key. */
    public val isArrow: Boolean
        get() = key == NavKey.ArrowUp || key == NavKey.ArrowDown || key == NavKey.ArrowLeft || key == NavKey.ArrowRight

    /** `true` when this is the printable character [c] (case-insensitive). */
    public fun isChar(c: Char): Boolean =
        key == NavKey.Character && codePoint in 0..0xFFFF && codePoint.toChar().lowercaseChar() == c.lowercaseChar()

    /** The typed character as a string (empty unless [key] is [NavKey.Character]); handles supplementary code points. */
    public val character: String
        get() = when {
            key != NavKey.Character || codePoint <= 0 -> ""
            codePoint < 0x10000 -> codePoint.toChar().toString()
            else -> {
                val v = codePoint - 0x10000
                charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
            }
        }

    /** `true` for a printable character typed without Ctrl/Cmd/Alt (Shift is allowed). */
    public val isTypedCharacter: Boolean get() = key == NavKey.Character && !primary && !alt

    override fun toString(): String = "NavEvent($key" + (if (key == NavKey.Character) " '${codePoint.toChar()}'" else "") +
        (if (shift) " +shift" else "") + (if (ctrl) " +ctrl" else "") + (if (meta) " +meta" else "") +
        (if (alt) " +alt" else "") + ")"
}

/** A zero based grid position. */
public data class GridCell(public val row: Int, public val col: Int)

/** An axis aligned box (`getBoundingClientRect` analogue); larger `top` values are lower on screen. */
public data class SpatialRect(
    public val left: Double,
    public val top: Double,
    public val right: Double,
    public val bottom: Double,
) {
    /** Horizontal center. */
    public val centerX: Double get() = (left + right) / 2.0

    /** Vertical center. */
    public val centerY: Double get() = (top + bottom) / 2.0

    /** `true` when this box overlaps [other] (touching edges count as overlap). */
    public fun intersects(other: SpatialRect): Boolean =
        left <= other.right && right >= other.left && top <= other.bottom && bottom >= other.top
}
