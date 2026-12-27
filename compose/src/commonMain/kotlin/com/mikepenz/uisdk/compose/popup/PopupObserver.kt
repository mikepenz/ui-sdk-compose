package com.mikepenz.uisdk.compose.popup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Tells whether the pointer or keyboard focus is in a popup opened from inside [content], popups of those popups
 * included. A popup is drawn by the `PopupHost`, outside the element that declares it, so that element's own hover and
 * focus modifiers do not see it. For a region that holds something while a person is in it, as `ToastRegion` holds its
 * timers. Both callbacks report changes only; a popup that closes or leaves counts as left.
 */
@Composable
public fun ObservePopups(
    onPointerInsideChange: (Boolean) -> Unit = {},
    onFocusInsideChange: (Boolean) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val outer = LocalPopupObserver.current
    val observer = remember(outer) { PopupObserver(outer) }
    SideEffect {
        observer.onPointer = onPointerInsideChange
        observer.onFocus = onFocusInsideChange
    }
    CompositionLocalProvider(LocalPopupObserver provides observer, content = content)
}

/** The popups below one [ObservePopups] that the pointer or focus is in; what it hears it passes to the [outer] one. */
internal class PopupObserver(private val outer: PopupObserver?) {
    var onPointer: (Boolean) -> Unit = {}
    var onFocus: (Boolean) -> Unit = {}
    private val hovered = HashSet<Any>()
    private val focused = HashSet<Any>()

    fun pointer(popup: Any, inside: Boolean) {
        if (hovered.update(popup, inside)) onPointer(inside)
        outer?.pointer(popup, inside)
    }

    fun focus(popup: Any, inside: Boolean) {
        if (focused.update(popup, inside)) onFocus(inside)
        outer?.focus(popup, inside)
    }

    /** Adds or removes [popup]; returns whether the set went from empty to not, or back. */
    private fun HashSet<Any>.update(popup: Any, inside: Boolean): Boolean =
        if (inside) add(popup) && size == 1 else remove(popup) && isEmpty()
}

internal val LocalPopupObserver = staticCompositionLocalOf<PopupObserver?> { null }
