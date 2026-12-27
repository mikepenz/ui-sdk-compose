package com.mikepenz.uisdk.components.avatar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlinx.coroutines.delay
import kotlin.time.Duration

/** Loading status of the avatar image (`data-loading-status`). */
public enum class AvatarLoadingStatus { Idle, Loading, Loaded, Error }

/** Why the status changed: the image loaded, failed (or has no source), or its source changed / left. */
public enum class AvatarReason { ImageLoad, ImageError, SrcChange }

/** State of every [Avatar] part. */
public data class AvatarState(val loadingStatus: AvatarLoadingStatus)

/** What an [AvatarImage] part exposes to its content: whether it is [visible] and the shared [status]. */
public data class AvatarImageState(val loadingStatus: AvatarLoadingStatus, val visible: Boolean)

/**
 * The image loading state machine of an [Avatar] (no decoding happens here: the app's image loader reports through
 * [AvatarImageScope.onLoad] / [AvatarImageScope.onError]).
 *
 * `Idle -> Loading` (a source arrived) `-> Loaded | Error`; a new source restarts at `Loading`, a loaded image stays
 * visible until its replacement loaded; a missing source or a failed load is `Error`; leaving returns to `Idle`.
 */
@Stable
internal class AvatarModel(private val onChange: () -> ((AvatarLoadingStatus, ChangeDetails<AvatarReason>) -> Unit)?) {
    var status: AvatarLoadingStatus by mutableStateOf(AvatarLoadingStatus.Idle)
        private set
    var hasLoadedBefore: Boolean by mutableStateOf(false)
        private set

    fun transition(next: AvatarLoadingStatus, reason: AvatarReason) {
        if (next == status) return
        status = next
        if (next == AvatarLoadingStatus.Loaded) hasLoadedBefore = true
        if (next == AvatarLoadingStatus.Idle) hasLoadedBefore = false
        onChange()?.invoke(next, ChangeDetails(reason, ChangeSource.Programmatic))
    }

    val imageVisible: Boolean
        get() = status == AvatarLoadingStatus.Loaded || (status == AvatarLoadingStatus.Loading && hasLoadedBefore)
}

/** Reporting handle of an [AvatarImage] part: call from the image loader's callbacks. */
@UiPartScope
public class AvatarImageScope internal constructor(private val model: AvatarModel) {
    /** The image finished loading. */
    public fun onLoad() {
        if (model.status == AvatarLoadingStatus.Loading) model.transition(AvatarLoadingStatus.Loaded, AvatarReason.ImageLoad)
    }

    /** The image failed to load. */
    public fun onError() {
        if (model.status == AvatarLoadingStatus.Loading) model.transition(AvatarLoadingStatus.Error, AvatarReason.ImageError)
    }
}

/** Parts of an [Avatar]. */
@UiPartScope
public class AvatarScope internal constructor(private val model: AvatarModel) {
    /**
     * `AvatarImage`: hosts the image for [source] (any key identifying it; `null` = no image, status `Error`).
     * [content] draws the image and reports back through [AvatarImageScope.onLoad]/[AvatarImageScope.onError]. It is
     * composed while the source is set and drawn only when [AvatarImageState.visible]. [render] draws the element of the
     * part instead ([PartRender]); it stays invisible while the image is not to be seen.
     */
    @Composable
    public fun AvatarImage(
        source: Any?,
        modifier: Modifier = Modifier,
        render: PartRender<AvatarImageState>? = null,
        content: @Composable AvatarImageScope.(AvatarImageState) -> Unit,
    ) {
        DisposableEffect(model) {
            onDispose { model.transition(AvatarLoadingStatus.Idle, AvatarReason.SrcChange) }
        }
        DisposableEffect(model, source) {
            if (source == null) {
                model.transition(AvatarLoadingStatus.Error, AvatarReason.ImageError)
            } else {
                model.transition(AvatarLoadingStatus.Loading, AvatarReason.SrcChange)
            }
            onDispose { }
        }
        if (source != null) {
            val imageScope = remember(model) { AvatarImageScope(model) }
            val visible = model.imageVisible
            val state = AvatarImageState(model.status, visible)
            val strings = LocalScreenReaderStrings.current
            PartElement(
                render,
                state,
                library = modifier.graphicsLayer { alpha = if (visible) 1f else 0f },
                wiring = Modifier
                    .uiSlot("avatar-image")
                    .semantics { stateDescription = strings.imageStatus(model.status).lowercase() },
                content = { imageScope.content(state) },
            )
        }
    }

    /**
     * `AvatarFallback`: shown while no image is displayed. [delay] holds it back to avoid flashing when images load
     * quickly (the first appearance only). [render] draws the element of the part instead ([PartRender]).
     */
    @Composable
    public fun AvatarFallback(
        modifier: Modifier = Modifier,
        delay: Duration? = null,
        render: PartRender<AvatarState>? = null,
        content: @Composable (AvatarState) -> Unit,
    ) {
        var elapsed by remember { mutableStateOf(delay == null || delay <= Duration.ZERO) }
        LaunchedEffect(delay) {
            if (!elapsed && delay != null) {
                kotlinx.coroutines.delay(delay)
                elapsed = true
            }
        }
        if (!model.imageVisible && elapsed) {
            val state = AvatarState(model.status)
            PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("avatar-fallback"), content = { content(state) })
        }
    }
}

/**
 * ui-sdk `Avatar`: shares the image's loading status with its [AvatarScope.AvatarImage] and
 * [AvatarScope.AvatarFallback] parts. [onLoadingStatusChange] fires on every status change with its reason. [render]
 * draws the element of the avatar instead ([PartRender]).
 */
@Composable
public fun Avatar(
    modifier: Modifier = Modifier,
    onLoadingStatusChange: ((AvatarLoadingStatus, ChangeDetails<AvatarReason>) -> Unit)? = null,
    render: PartRender<AvatarState>? = null,
    content: @Composable AvatarScope.(AvatarState) -> Unit,
) {
    val latest by rememberUpdatedState(onLoadingStatusChange)
    val model = remember { AvatarModel { latest } }
    val scope = remember(model) { AvatarScope(model) }
    val state = AvatarState(model.status)
    PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("avatar"), content = { scope.content(state) })
}

/** The word for [status] as the image's state text. */
private fun ScreenReaderStrings.imageStatus(status: AvatarLoadingStatus): String = when (status) {
    AvatarLoadingStatus.Idle -> idle
    AvatarLoadingStatus.Loading -> loading
    AvatarLoadingStatus.Loaded -> loaded
    AvatarLoadingStatus.Error -> error
}
