package com.mikepenz.uisdk.components.overlay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.alertdialog.AlertDialogScope
import com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE
import com.mikepenz.uisdk.components.alertdialog.rememberAlertDialogController
import com.mikepenz.uisdk.components.common.HandedOver
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.core.popup.AbortSignal
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What [confirm] asks (ui-sdk `confirm(options)`); the [OverlayHost] turns it into parts.
 *
 * [agentConfirm] is for agents: the whole dialog then needs the approval of the app's `AgentPolicy`, its Cancel too, and
 * an agent is told this reason. Set it for a question only a person may answer: the dialog is composed by the host, so a
 * mark around the call of [confirm] does not reach it.
 *
 * [destructive] marks an answer that deletes or cannot be undone, for your host to style the confirming button.
 */
public data class ConfirmOptions(
    val title: String,
    val description: String? = null,
    val confirmLabel: String? = null,
    val cancelLabel: String? = null,
    val agentConfirm: String? = null,
    val destructive: Boolean = false,
)

private class Mounted(val id: String, val content: @Composable (unmount: () -> Unit) -> Unit)

private class Question(val options: ConfirmOptions, val signal: AbortSignal?) {
    val answer = CompletableDeferred<Boolean>()
}

/**
 * Overlays opened from code (ui-sdk `createOverlays`): a ViewModel or a click handler mounts UI or asks a question, and
 * the [OverlayHost] of the app shows it. Most apps use the shared [overlays]; construct another for a second window or a
 * test.
 */
@Stable
public class Overlays {
    private val mounted = mutableStateListOf<Mounted>()
    private val hosts = mutableStateListOf<Any>()
    private var question by mutableStateOf<Question?>(null)
    private val queue = Mutex()
    private var nextId = 0

    /** Whether an [OverlayHost] is composed for this. Observable. */
    public val hasHost: Boolean get() = hosts.isNotEmpty()

    /**
     * Has the host compose [content] until it is unmounted, and returns its id. [content] gets `unmount`, so that a
     * dialog can leave when it has closed: `Dialog(defaultOpen = true, onOpenChangeComplete = { if (!it) unmount() })`.
     * Mounted before a host is there, it shows once one is.
     *
     * [content] is composed by the host, so agent marks around the call of `mount` do not reach it: wrap it in an
     * `AgentScope` of its own, or the [OverlayHost] in one for everything it shows.
     */
    public fun mount(content: @Composable (unmount: () -> Unit) -> Unit): String {
        val id = "overlay-${++nextId}"
        mounted += Mounted(id, content)
        return id
    }

    /** Takes what [mount] returned [id] for out of the host. False when it is not mounted. */
    public fun unmount(id: String): Boolean = mounted.removeAll { it.id == id }

    /**
     * Asks [options] in an alert dialog of the [OverlayHost] and suspends until it is answered. True when the dialog closed
     * through a Close part whose `value` is [CONFIRM_VALUE]; false for every other way out, for an aborted [signal], when
     * there is no host and when the host leaves the composition first. One question shows at a time; the next waits.
     * Canceling the caller withdraws the question.
     */
    public suspend fun confirm(options: ConfirmOptions, signal: AbortSignal? = null): Boolean = queue.withLock {
        if (!hasHost || signal?.aborted == true) return@withLock false
        val asked = Question(options, signal)
        question = asked
        try {
            asked.answer.await()
        } finally {
            question = null
        }
    }

    /** The first host renders; another one takes over when it leaves. */
    @Composable
    internal fun Host(confirm: @Composable AlertDialogScope.(ConfirmOptions) -> Unit) {
        val host = remember { Any() }
        DisposableEffect(this, host) {
            hosts += host
            onDispose {
                hosts -= host
                if (hosts.isEmpty()) question?.answer?.complete(false)
            }
        }
        if (hosts.firstOrNull() !== host) return
        mounted.forEach { entry -> key(entry.id) { HandedOver { entry.content { val _ = unmount(entry.id) } } } }
        Questions(confirm)
    }

    @Composable
    private fun Questions(confirm: @Composable AlertDialogScope.(ConfirmOptions) -> Unit) {
        val controller = rememberAlertDialogController()
        var shown by remember { mutableStateOf<ConfirmOptions?>(null) }
        AgentScope(confirm = shown?.agentConfirm) {
            AlertDialog(controller = controller) { shown?.let { confirm(it) } }
        }
        LaunchedEffect(this) {
            snapshotFlow { question }.collectLatest { asked ->
                val dialog = controller.target ?: return@collectLatest
                // The one before was withdrawn, or the next question came before the dialog heard of that.
                if (dialog.isOpen) {
                    val _ = dialog.close()
                }
                if (asked == null) return@collectLatest
                shown = asked.options
                val result = dialog.open(signal = asked.signal).await()
                asked.answer.complete(
                    result.returnValue == CONFIRM_VALUE &&
                        (result.reason == PopupReason.ClosePress || result.reason == PopupReason.Action),
                )
            }
        }
    }
}

/** The overlays [confirm] and an `OverlayHost()` use unless told otherwise. */
public val overlays: Overlays = Overlays()

/**
 * Asks through the shared [overlays] and suspends until answered (ui-sdk `confirm(options)`), without a controller or a
 * dialog of your own: `if (confirm(ConfirmOptions("Delete task?", confirmLabel = "Delete"))) delete()`. See
 * [Overlays.confirm] for when it answers false.
 */
public suspend fun confirm(options: ConfirmOptions, signal: AbortSignal? = null): Boolean = overlays.confirm(options, signal)

/**
 * Shows what [overlays] is asked to (ui-sdk `OverlayHost`). Compose it once, **inside** the `PopupHost` and your theme; it
 * takes no place in the layout itself. [confirm] builds the parts of the alert dialog for a question: a backdrop and a
 * content with a title, a Close part to cancel (focused first) and one with `value = CONFIRM_VALUE`.
 *
 * To keep an agent from confirming any question by itself, mark that Close part
 * (`AlertDialogClose(Modifier.agentConfirm("Confirms"), value = CONFIRM_VALUE)`). An `AgentScope` around the host marks
 * everything it shows, mounted overlays included.
 */
@Composable
public fun OverlayHost(
    overlays: Overlays = com.mikepenz.uisdk.components.overlay.overlays,
    confirm: @Composable AlertDialogScope.(ConfirmOptions) -> Unit,
) {
    overlays.Host(confirm)
}
