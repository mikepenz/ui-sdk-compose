package com.mikepenz.uisdk.compose.keys

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.layer.bindEscape
import com.mikepenz.uisdk.core.platform.KeyChord

/**
 * Records the next key chord a person presses, for a "change shortcut" setting. Create it with [rememberChordRecorder],
 * apply [chordRecorder] to a focusable element and call [start].
 *
 * While [recording], that element swallows every key it can name: a chord ends the recording with `onRecord`, Shift, Ctrl,
 * Alt and Meta alone are ignored, and Escape or losing focus end it with `onCancel`. Keys [toKeyChord] cannot name (media,
 * volume and Back keys) pass.
 */
@Stable
public class ChordRecorder internal constructor() {
    internal var onRecord: (KeyChord) -> Unit = {}
    internal var onCancel: () -> Unit = {}
    internal var unshiftedKey = false

    /** Whether a chord is being waited for. Observable. */
    public var recording: Boolean by mutableStateOf(false)
        private set

    internal val requester = FocusRequester()
    internal var focused = false

    /** Keys that are down, also from before [start], so that a held key is not taken for a new chord. */
    private val held = HashSet<Key>()

    /** Keys pressed while recording, whose key-up is swallowed as well. */
    private val taken = HashSet<Key>()

    /** Starts waiting for a chord; the [chordRecorder] element takes focus. */
    public fun start() {
        taken.clear()
        recording = true
    }

    /** Ends the recording without calling `onRecord` or `onCancel`. */
    public fun stop() {
        recording = false
    }

    internal fun cancel() {
        if (!recording) return
        recording = false
        onCancel()
    }

    internal fun handle(event: KeyEvent): Boolean {
        val key = event.key
        if (event.type == KeyEventType.KeyUp) {
            held.remove(key)
            val swallow = taken.remove(key) || recording
            // macOS sends no release for a key let go while Command is held.
            if (key == Key.MetaLeft || key == Key.MetaRight) forgetKeys()
            return swallow
        }
        if (event.type != KeyEventType.KeyDown) return recording
        val repeated = !held.add(key)
        // The rest of the press that was recorded, such as its auto-repeat, stays here.
        if (!recording) return key in taken
        if (event.isModifierKey) return true
        val chord = event.toKeyChord(unshiftedKey)
        if (chord.key.isEmpty()) return false
        if (repeated) return true
        taken.add(key)
        if (key == Key.Escape && !chord.ctrl && !chord.meta && !chord.alt && !chord.shift) {
            cancel()
        } else {
            recording = false
            onRecord(chord)
        }
        return true
    }

    /** Releases that will not be heard are not waited for. */
    internal fun forgetKeys() {
        held.clear()
        taken.clear()
    }

    internal fun focusChanged(hasFocus: Boolean) {
        val lost = focused && !hasFocus
        focused = hasFocus
        if (!hasFocus) forgetKeys()
        if (lost) cancel()
    }
}

/**
 * Creates a [ChordRecorder]. [onRecord] receives the chord (its `key` and modifiers, as [toKeyChord] reports them);
 * [onCancel] runs when a recording ends without one.
 *
 * With [unshiftedKey] a chord with Shift names the key without what Shift composed (Cmd+Shift+1 is `1`, not `!`), for
 * shortcuts registered by key, such as system-wide ones; [toKeyChord] says what each platform can name. `Modifier.shortcut`
 * and `rememberShortcut` still compare the typed character, so on a US keyboard they do not hear `mod+shift+1`.
 */
@Composable
public fun rememberChordRecorder(
    onRecord: (KeyChord) -> Unit,
    unshiftedKey: Boolean = false,
    onCancel: () -> Unit = {},
): ChordRecorder {
    val record by rememberUpdatedState(onRecord)
    val cancel by rememberUpdatedState(onCancel)
    val recorder = remember {
        trackKeyLayout()
        ChordRecorder()
    }
    recorder.onRecord = { record(it) }
    recorder.onCancel = { cancel() }
    recorder.unshiftedKey = unshiftedKey
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) {
        if (!windowFocused) {
            recorder.forgetKeys()
            recorder.cancel()
        }
    }
    DisposableEffect(recorder) { onDispose { recorder.stop() } }
    return recorder
}

/**
 * The element that listens for [recorder]. It adds no focus target: apply it **before** the element's own `focusable`,
 * `press` or `clickable`, which is what takes focus when the recording starts. Without one the recording is canceled.
 *
 * Keys are taken on the way down, ahead of this element's content. A shortcut an ancestor runs on the way down
 * (`Modifier.shortcut`) still hears its keys; `rememberShortcut` shortcuts do not. Inside a `PopupHost`, Escape, also with
 * modifiers, ends the recording and leaves the popup around it open: it cannot be recorded there.
 */
public fun Modifier.chordRecorder(recorder: ChordRecorder): Modifier = composed {
    val host = LocalLayerHost.current
    val recording = recorder.recording
    DisposableEffect(recorder, host, recording) {
        val unbind = if (recording) host?.bindEscape { recorder.cancel() } else null
        onDispose { unbind?.invoke() }
    }
    LaunchedEffect(recorder, recording) {
        if (!recording) return@LaunchedEffect
        if (!recorder.focused) recorder.requester.requestFocus()
        // A recorder that never gets the keys must not wait for them for good.
        repeat(2) { withFrameNanos { } }
        if (!recorder.focused) recorder.cancel()
    }
    DisposableEffect(recorder) {
        onDispose {
            recorder.focusChanged(false)
            recorder.stop()
        }
    }
    Modifier
        .focusRequester(recorder.requester)
        .onFocusChanged { recorder.focusChanged(it.hasFocus) }
        .onPreviewKeyEvent { recorder.handle(it) }
}
