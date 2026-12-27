package com.mikepenz.uisdk.compose.move

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.toSize
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.reportValue
import com.mikepenz.uisdk.compose.drag.PointerFrame
import com.mikepenz.uisdk.compose.drag.sessionGestures
import com.mikepenz.uisdk.compose.drag.toCore
import com.mikepenz.uisdk.compose.drag.toKeyInput
import com.mikepenz.uisdk.compose.drag.trackFrame
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.move.PreviewOptions
import com.mikepenz.uisdk.core.move.PreviewReason
import com.mikepenz.uisdk.core.move.PreviewState
import com.mikepenz.uisdk.core.move.createPreview
import com.mikepenz.uisdk.core.platform.Politeness

/**
 * The Compose side of ui-sdk `createPreview`: try an option before choosing it, with a hover, a press and slide, or the
 * keyboard. Draw the page from [shown]; mark the options with [previewOption] and their container with [previewGroup].
 */
@Stable
public class PreviewHandle internal constructor() {
    internal lateinit var core: PreviewState
    private val obs = Observable()
    internal val options = mutableStateMapOf<String, Rect>()
    internal var chosen: () -> String? = { null }

    internal fun sync() = obs.touchIfChanged { core.preview }

    private fun <T> track(block: () -> T): T = obs.track(block)

    /** The option being tried, or `null`. Observable. */
    public val preview: String? get() = obs.observe { core.preview }

    /** The chosen option. Observable. */
    public val value: String? get() = chosen()

    /** What the page should show: the preview, else the chosen value. Observable. */
    public val shown: String? get() = preview ?: value

    /** Previews [key]; `null`, the chosen or a disabled option ends the preview. */
    public fun show(key: String?, reason: PreviewReason = PreviewReason.Imperative): Boolean = track { core.show(key, reason) }

    /** Ends the preview. */
    public fun clear(): Boolean = track { core.clear() }

    /** Chooses [key], or what is being previewed. */
    public fun choose(key: String? = null): Boolean = track { core.choose(key) }
}

/**
 * Creates the preview behavior (ui-sdk `createPreview`). The chosen option is controlled with [value] or uncontrolled from
 * [defaultValue]; [onValueChange] hears a choice (`item-press`) and may refuse it, [onPreviewChange] hears the option
 * being tried. [label] names an option for screen readers, which hear [message] for a preview from the keyboard.
 */
@Composable
public fun rememberPreview(
    value: String? = null,
    defaultValue: String? = null,
    onValueChange: ((String, ChangeDetails<PreviewReason>) -> Unit)? = null,
    onPreviewChange: ((String?, ChangeDetails<PreviewReason>) -> Unit)? = null,
    disabled: (String) -> Boolean = { false },
    label: (String) -> String = { it },
    message: ((String) -> String)? = null,
    announce: ((String) -> Unit)? = null,
): PreviewHandle {
    val announcer = LocalAnnouncer.current
    val latestValue by rememberUpdatedState(value)
    val latestChange by rememberUpdatedState(onValueChange)
    val latestPreview by rememberUpdatedState(onPreviewChange)
    val latestDisabled by rememberUpdatedState(disabled)
    val latestLabel by rememberUpdatedState(label)
    val latestMessage by rememberUpdatedState(message ?: LocalScreenReaderStrings.current.previewMessage)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Polite); Unit } })
    var internal by remember { mutableStateOf(defaultValue) }
    val reporter = rememberChangeReporter()
    val handle = remember {
        val created = PreviewHandle()
        created.chosen = { latestValue ?: internal }
        created.core = createPreview(
            PreviewOptions(
                choose = { key, details ->
                    latestChange?.invoke(key, details)
                    if (!details.canceled) {
                        reporter.reportValue<String?, PreviewReason>(
                            next = key,
                            current = created.chosen,
                            details = details,
                            ask = { restored, again -> if (restored != null) latestChange?.invoke(restored, again) },
                            write = { restored -> if (latestValue == null) internal = restored },
                        )
                        if (latestValue == null) internal = key
                    }
                    !details.canceled
                },
                value = { created.chosen() },
                set = { next, details ->
                    latestPreview?.invoke(next, details)
                    !details.canceled
                },
                disabled = { latestDisabled(it) },
                label = { latestLabel(it) },
                message = { latestMessage(it) },
                announce = { text -> latestAnnounce?.invoke(text) },
            ),
        )
        created
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    return handle
}

/**
 * The element that holds every option: the preview ends when a mouse leaves it or focus moves out of it (not while a
 * press is sliding).
 */
public fun Modifier.previewGroup(handle: PreviewHandle): Modifier = this
    .onFocusChanged { if (!it.hasFocus && !handle.core.dragging()) handle.clear() }
    .pointerInput(handle) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Exit && !handle.core.dragging()) {
                    if (handle.core.clear(PreviewReason.ItemHover, ChangeSource.Mouse)) handle.sync()
                }
            }
        }
    }

/**
 * Makes this element the option [key]: a mouse hover previews it, a press previews it and slides across the other options,
 * release chooses; Enter or Space chooses, Escape puts the page back. With [previewOnFocus], reaching it with the keyboard
 * (arrow keys in a roving group) previews it. Put it before the element's own focus modifiers.
 */
public fun Modifier.previewOption(
    handle: PreviewHandle,
    key: String,
    disabled: Boolean = false,
    previewOnFocus: Boolean = true,
): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    DisposableEffect(handle, key) { onDispose { handle.options.remove(key) } }
    var pressed by remember { mutableStateOf(false) }
    val selected = handle.value == key
    Modifier
        .trackFrame(frame)
        .onGloballyPositioned { handle.options[key] = Rect(it.positionInRoot(), it.size.toSize()) }
        .onPreviewKeyEvent { event ->
            if (disabled || event.type != KeyEventType.KeyDown) {
                false
            } else {
                withChangeEvent(event) { handle.core.keydown(event.toKeyInput(), key) }.also { handle.sync() }
            }
        }
        .onFocusChanged {
            if (it.isFocused && previewOnFocus && !pressed && !handle.core.dragging()) {
                handle.core.show(key, PreviewReason.ListNavigation, ChangeSource.Keyboard)
                handle.sync()
            }
        }
        .pointerInput(handle, key) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val mouse = event.changes.firstOrNull()?.type == PointerType.Mouse
                    when (event.type) {
                        PointerEventType.Enter -> if (mouse && !disabled && !handle.core.dragging()) {
                            handle.core.show(key, PreviewReason.ItemHover, ChangeSource.Mouse)
                            handle.sync()
                        }
                        PointerEventType.Press -> pressed = true
                        PointerEventType.Release -> pressed = false
                    }
                }
            }
        }
        .pointerInput(handle, key, host, !disabled) {
            if (disabled) return@pointerInput
            sessionGestures(
                frame,
                host,
                begin = { down -> handle.core.pointerDown(down, key, handle.options.mapValues { it.value.toCore() }) },
                afterEvent = handle::sync,
            )
        }
        .semantics {
            this.selected = selected
            if (!disabled) onClick { handle.choose(key) }
        }
}
