package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.reportValue
import com.mikepenz.uisdk.compose.drag.PointerFrame
import com.mikepenz.uisdk.compose.drag.sessionGestures
import com.mikepenz.uisdk.compose.drag.toCore
import com.mikepenz.uisdk.compose.drag.toKeyInput
import com.mikepenz.uisdk.compose.drag.trackFrame
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.move.AreaAxis
import com.mikepenz.uisdk.core.move.AreaOptions
import com.mikepenz.uisdk.core.move.AreaReason
import com.mikepenz.uisdk.core.move.AreaState
import com.mikepenz.uisdk.core.move.AreaValue
import com.mikepenz.uisdk.core.move.createArea

/**
 * The Compose side of ui-sdk `createArea`: a two dimensional value picked on a surface (color saturation/brightness,
 * a pad). [value] is observable and [fractions] gives the thumb's place as 0..1 on each axis (y counts from the bottom).
 */
@Stable
public class AreaHandle internal constructor() {
    internal lateinit var core: AreaState
    private val obs = Observable()
    internal var rect: androidx.compose.ui.geometry.Rect = androidx.compose.ui.geometry.Rect.Zero

    internal fun touch() = obs.touch()

    internal fun sync() = obs.touchIfChanged { core.value }

    internal fun <T> track(block: () -> T): T = obs.track(block)

    private fun <T> observe(block: () -> T): T = obs.observe(block)

    /** The current value. Observable. */
    public val value: AreaValue get() = observe { core.value }

    /** The value as fractions of each axis range, 0..1 (y from the bottom). Observable. */
    public val fractions: AreaValue get() = observe { core.fractions() }

    /** The text screen readers hear for the thumb, like "Saturation 40%, Brightness 80%". Observable. */
    public val valueText: String get() = observe { core.valueText() }

    /** Sets the value with reason `imperative`. */
    public fun set(next: AreaValue): Boolean = track { core.set(next) }
}

/**
 * Creates the area behavior (ui-sdk `createArea`). Controlled when [value] is non-null: [onValueChange] hears every
 * step (a drag reports many) and [onCommit] once when a pointer lifts or a key press settled. [x] and [y] describe the
 * axes (range, step, label); [valueText] overrides the spoken text; `rtl` follows the layout direction.
 */
@Composable
public fun rememberArea(
    value: AreaValue? = null,
    defaultValue: AreaValue = AreaValue(0.0, 0.0),
    onValueChange: ((AreaValue, ChangeDetails<AreaReason>) -> Unit)? = null,
    onCommit: ((AreaValue, ChangeDetails<AreaReason>) -> Unit)? = null,
    x: AreaAxis = AreaAxis(),
    y: AreaAxis = AreaAxis(),
    valueText: ((AreaValue) -> String)? = null,
    disabled: Boolean = false,
): AreaHandle {
    val rtl = isRtl()
    val latestChange by rememberUpdatedState(onValueChange)
    val latestCommit by rememberUpdatedState(onCommit)
    val latestX by rememberUpdatedState(x)
    val latestY by rememberUpdatedState(y)
    val latestText by rememberUpdatedState(valueText)
    val latestDisabled by rememberUpdatedState(disabled)
    val latestRtl by rememberUpdatedState(rtl)
    val reporter = rememberChangeReporter()
    val controlled by rememberUpdatedState(value != null)
    val handle = remember {
        val created = AreaHandle()
        // A drag reports many values; observers hear the one it settles on, with the value from before it.
        var before: AreaValue? = null

        fun settle(next: AreaValue, previous: AreaValue, details: ChangeDetails<AreaReason>) {
            reporter.reportValue(
                next = next,
                current = { created.core.value },
                previous = previous,
                details = details,
                ask = { restored, again -> latestChange?.invoke(restored, again) },
                write = { restored -> if (!controlled) created.track { created.core.updateValue(restored) } },
            )
        }
        created.core = createArea(
            value ?: defaultValue,
            AreaOptions(
                set = { next, details ->
                    latestChange?.invoke(next, details)
                    if (!details.canceled) {
                        if (details.reason == AreaReason.Imperative) {
                            settle(next, created.core.value, details)
                        } else if (before == null) {
                            before = created.core.value
                        }
                    }
                    !details.canceled
                },
                x = { latestX },
                y = { latestY },
                valueText = valueText?.let { { v: AreaValue -> latestText?.invoke(v) ?: "" } },
                onCommit = { v, details ->
                    latestCommit?.invoke(v, details)
                    before?.let { settle(v, it, details) }
                    before = null
                },
                disabled = { latestDisabled },
                rtl = { latestRtl },
            ),
        )
        created
    }
    if (value != null) {
        SideEffect { if (handle.core.value != value) handle.track { handle.core.updateValue(value) } }
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    return handle
}

/**
 * Makes this element the surface of [handle]: a primary mouse press jumps the value under the pointer and follows it,
 * even past the edges. A finger or pen changes nothing as it goes down: it takes the value once it moves past the touch
 * slop, either way, since both axes are a value, or as it lifts from a tap. So a tap that stops a fling, a canceled touch
 * and a gesture something around the surface takes first change nothing.
 */
public fun Modifier.areaSurface(handle: AreaHandle, disabled: Boolean = false): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    Modifier
        .trackFrame(frame)
        .onGloballyPositioned { handle.rect = it.boundsInRoot() }
        .pointerInput(handle, host, !disabled) {
            if (disabled) return@pointerInput
            sessionGestures(
                frame,
                host,
                begin = { handle.core.pointerDown(it, handle.rect.toCore()) },
                afterEvent = handle::sync,
                deferTouch = true,
            )
        }
}

/** Makes this element the thumb: focusable, arrows step each axis (Shift ten steps), Page keys move y, Home/End take x to its ends; semantics describe the value. */
public fun Modifier.areaThumb(handle: AreaHandle, disabled: Boolean = false): Modifier = this
    .onPreviewKeyEvent { event ->
        if (disabled || event.type != KeyEventType.KeyDown) {
            false
        } else {
            withChangeEvent(event) { handle.track { handle.core.keydown(event.toKeyInput()) } }
        }
    }
    .focusable(!disabled)
    .semantics { stateDescription = handle.valueText }
