package com.mikepenz.uisdk.components.button

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.effectiveSource
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.LocalFieldSetDisabled
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.semantics.AgentBusyKey
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withSource
import com.mikepenz.uisdk.core.interaction.InteractionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What a [Button] does to a surrounding `Form` after its `onClick` (the DOM `type`). */
public enum class ButtonType {
    /** Nothing. */
    Button,

    /** Submits the form. */
    Submit,

    /** Resets the form. */
    Reset,
}

/** Details of a press passed to `onClick`: how it happened (ui-sdk `{ source }`). */
public data class ButtonPress(val source: ChangeSource)

/**
 * State of a [Button] (ui-sdk Button state): [pending] while the last press's handler runs, [error] is what that
 * handler threw (cleared by the next press).
 */
public data class ButtonState(
    val disabled: Boolean,
    val pending: Boolean,
    val error: Throwable?,
    val interaction: InteractionState,
)

/**
 * ui-sdk `Button`. A single unstyled part: content receives the [ButtonState].
 *
 * [onClick] is a suspend function: the button stays *pending* (`aria-busy`, presses ignored, focus kept) until it
 * returns; an exception is exposed as [ButtonState.error]. While pending longer than [pendingAnnouncementDelay] the
 * [pendingAnnouncement] is announced politely through the [LocalAnnouncer] (empty text silences it).
 *
 * [disabled] (or a disabled `FieldSet` around it) blocks presses and focus; with [focusableWhenDisabled] the button stays focusable (`aria-disabled`) but
 * presses still do nothing. Enter and Space press it.
 *
 * Inside a `Form`, [type] `Submit` or `Reset` submits or resets it once [onClick] (which may then be `null`) returned
 * without throwing.
 *
 * [render] draws the element of the button instead ([PartRender]).
 */
@Composable
public fun Button(
    onClick: (suspend (ButtonPress) -> Unit)?,
    modifier: Modifier = Modifier,
    focusableWhenDisabled: Boolean = false,
    pendingAnnouncement: String? = null,
    pendingAnnouncementDelay: Duration = 1.seconds,
    type: ButtonType = ButtonType.Button,
    disabled: Boolean = false,
    render: PartRender<ButtonState>? = null,
    content: @Composable (ButtonState) -> Unit,
) {
    val off = disabled || LocalFieldSetDisabled.current
    var pending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    val scope = rememberCoroutineScope()
    val announcer = LocalAnnouncer.current
    val interaction = rememberInteractionState(disabled = off)
    val form = LocalForm.current.takeIf { type != ButtonType.Button }
    val interactive = !off && !pending
    val pendingText = pendingAnnouncement ?: LocalScreenReaderStrings.current.loading
    LaunchedEffect(pending, pendingText) {
        if (pending && pendingText.isNotEmpty()) {
            delay(pendingAnnouncementDelay)
            announcer?.announce(pendingText)
        }
    }
    val state = ButtonState(off, pending, error, interaction.value)
    val strings = LocalScreenReaderStrings.current
    PartElement(
        render,
        state,
        library = modifier,
        wiring = Modifier
            .uiSlot("button")
            .interactionTracking(interaction, focusable = false)
            .uiPress(enabled = interactive, focusEnabled = !off || focusableWhenDisabled) { source ->
                val handler = onClick
                if (handler == null && form == null) return@uiPress
                error = null
                pending = true
                // Read now: the launched work runs outside an enclosing `withSource`.
                val press = ButtonPress(effectiveSource(source))
                scope.launch {
                    try {
                        handler?.invoke(press)
                        when (type) {
                            ButtonType.Submit -> {
                                val _ = form?.submit()
                            }
                            ButtonType.Reset -> if (press.source == ChangeSource.Agent) {
                                withSource(press.source) { form?.reset() }
                            } else {
                                form?.reset()
                            }
                            ButtonType.Button -> Unit
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        error = e
                    } finally {
                        pending = false
                    }
                }
            }
            .semantics {
                role = Role.Button
                if (off) disabled()
                if (pending) {
                    stateDescription = strings.busy
                    this[AgentBusyKey] = Unit
                }
            },
        content = { content(state) },
    )
}
