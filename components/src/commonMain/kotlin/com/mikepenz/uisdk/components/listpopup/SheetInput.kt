package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import com.mikepenz.uisdk.components.common.HandedOver
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.core.change.ChangeSource

/** How the page's input part is drawn, so a sheet can draw it in its header. */
internal data class InputSpec(
    val modifier: Modifier,
    val textStyle: TextStyle,
    val cursorBrush: Brush,
    val decorationBox: @Composable (inner: @Composable () -> Unit, state: PickerInputState) -> Unit,
    val render: TextPartRender?,
)

/** The [SheetInputMove] whose popup content is being composed: an input composed there has nothing to move. */
private val LocalSheetInputContent = compositionLocalOf<SheetInputMove?> { null }

internal fun ChangeSource.isTouch(): Boolean = this == ChangeSource.Touch || this == ChangeSource.Pen

/**
 * The input of a list popup that a sheet draws in its header (ui-sdk moves its one input there). The page's part leaves
 * its arguments here, stays in place and hidden while the sheet shows, and focus follows the input that takes it.
 */
@Stable
internal class SheetInputMove(private val handle: PopupHandle) {
    private var page: InputSpec? by mutableStateOf(null)

    /** Whether the input part sits on the page; without one it is inside the popup (or there is none). */
    val hasPageInput: Boolean by derivedStateOf { page != null }

    /** Whether the part being composed is in this list's own popup content. */
    val inContent: Boolean
        @Composable get() = LocalSheetInputContent.current === this

    /** Focus target of the page's input. */
    val pageRequester: FocusRequester = FocusRequester()

    /** Focus target of the input in the sheet's header, while it is composed. */
    private var sheetRequester: FocusRequester? = null
    var pageFocused: Boolean by mutableStateOf(false)

    /** Whether the header input has focus, or had it when the sheet closed. */
    private var sheetFocused = false

    /** A finger or pen opened the list: the on-screen keyboard is not asked for. */
    private var openedByTouch = false

    fun opening(source: ChangeSource) {
        openedByTouch = source.isTouch()
    }

    /** Focuses the input: the one in the sheet's header while there is one, else the page's. */
    fun focus() {
        val sheet = sheetRequester?.takeIf { handle.open && handle.presentedAsSheet }
        try {
            (sheet ?: pageRequester).requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }

    /** Focus for an input a pointer of [source] just used; a touch on a sheet must not raise the keyboard. */
    fun focusAfterPress(source: ChangeSource) {
        if (source.isTouch() && handle.open && handle.presentedAsSheet) return
        focus()
    }

    /** The list closed and the input moves back: keyboard and mouse users keep it focused, through [refocus]. */
    fun closed(refocus: () -> Unit = ::focus) {
        if (sheetFocused && !openedByTouch) refocus()
        sheetFocused = false
        openedByTouch = false
    }

    /**
     * For the input part: leaves [spec] for the header, unless this input is itself in the popup (where it takes focus as
     * the list opens), and returns the modifier the part draws with, hidden from assistive technology while the header
     * has the input.
     */
    @Composable
    fun inPage(spec: InputSpec): Modifier {
        if (inContent) return if (hasPageInput) spec.modifier else inPopup(spec.modifier)
        SideEffect { page = spec }
        DisposableEffect(this) { onDispose { page = null } }
        val moved = handle.open && handle.presentedAsSheet
        return if (moved) Modifier.agentHidden().clearAndSetSemantics { }.then(spec.modifier) else spec.modifier
    }

    @Composable
    private fun inPopup(modifier: Modifier): Modifier {
        LaunchedEffect(handle.open) {
            // A finger that opened a sheet does not raise the keyboard.
            if (!handle.open || (openedByTouch && handle.presentedAsSheet)) return@LaunchedEffect
            // The content is placed, and takes focus, only after its first frames.
            withFrameNanos { }
            withFrameNanos { }
            focus()
        }
        return modifier.onFocusChanged { if (it.isFocused || handle.open) sheetFocused = it.isFocused }
    }

    /** Opens the list at a press on an input. A touch that shows the sheet never reaches the page's field. */
    fun pointer(inSheet: Boolean, open: (ChangeSource) -> Unit): Modifier = Modifier.pointerInput(handle, inSheet) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val source = down.type.toChangeSource()
            if (!handle.open) open(source)
            // So the keyboard stays closed until the header input is tapped.
            if (!inSheet && source.isTouch() && handle.open && handle.presentedAsSheet) {
                down.consume()
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }

    /** The popup content: the page's input above [content] while the list is a sheet; [input] draws it. */
    @Composable
    fun Content(sheet: Boolean, input: @Composable (InputSpec, Modifier) -> Unit, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalSheetInputContent provides this) {
            val spec = page
            if (sheet && spec != null) Header(spec, input)
            content()
        }
    }

    @Composable
    private fun Header(spec: InputSpec, input: @Composable (InputSpec, Modifier) -> Unit) {
        val requester = remember { FocusRequester() }
        DisposableEffect(requester) {
            sheetRequester = requester
            onDispose { if (sheetRequester === requester) sheetRequester = null }
        }
        // A mouse or keyboard opening keeps focus in the input as it moves; a touch never focused the page's.
        val takeFocus = handle.open && pageFocused && !openedByTouch
        LaunchedEffect(requester, takeFocus) {
            if (!takeFocus) return@LaunchedEffect
            // The content is placed, and takes focus, only after its first frames.
            withFrameNanos { }
            withFrameNanos { }
            try {
                requester.requestFocus()
            } catch (_: IllegalStateException) {
                // Not attached.
            }
        }
        Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) {
            HandedOver {
                input(
                    spec,
                    Modifier
                        .focusRequester(requester)
                        // Losing focus to the closing sheet does not count: the page's input takes it over then.
                        .onFocusChanged { if (it.isFocused || handle.open) sheetFocused = it.isFocused }
                        .then(spec.modifier),
                )
            }
        }
    }
}
