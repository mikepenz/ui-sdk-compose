package com.mikepenz.uisdk.components.imagecropper

import androidx.compose.ui.unit.IntSize
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import com.mikepenz.uisdk.core.move.ResizeEdge
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Why the crop of an [ImageCropper] changed (ui-sdk reasons). */
public enum class ImageCropperReason(override val id: String) : ChangeReason {
    /** The image became known and the first crop was made. */
    ImageLoad("image-load"),

    /** The selection, a handle or the image was dragged. */
    Drag("drag"),

    /** Two fingers pinched. */
    Pinch("pinch"),

    /** The wheel zoomed. */
    Wheel("wheel"),

    /** An arrow key moved the selection or a handle. */
    StepKey("step-key"),

    /** Plus or Minus zoomed. */
    ZoomKey("zoom-key"),

    /** The zoom input changed. */
    ZoomInput("zoom-input"),

    /** R rotated. */
    RotateKey("rotate-key"),

    /** The rotate button was pressed. */
    RotatePress("rotate-press"),

    /** A flip button was pressed. */
    FlipPress("flip-press"),

    /** `aspectRatio` changed and the crop was refitted. */
    AspectRatioChange("aspect-ratio-change"),

    /** The controller or your code changed the crop. */
    Imperative("imperative"),
}

/** The eight places a selection can be pulled from. */
public enum class HandlePosition(internal val handle: ResizeEdge) {
    /** Top edge. */
    N(ResizeEdge.N),

    /** Right edge. */
    E(ResizeEdge.E),

    /** Bottom edge. */
    S(ResizeEdge.S),

    /** Left edge. */
    W(ResizeEdge.W),

    /** Top right corner. */
    NE(ResizeEdge.NE),

    /** Top left corner. */
    NW(ResizeEdge.NW),

    /** Bottom right corner. */
    SE(ResizeEdge.SE),

    /** Bottom left corner. */
    SW(ResizeEdge.SW),
}

/**
 * State of every [ImageCropper] part: the [crop] (`null` until the image is known), the [zoom] (1 when the crop is as large as
 * allowed at its ratio), flags, [mode], [shape] and the displayed [imageAspect] (width over height after rotation, like
 * `--image-cropper-aspect-ratio`).
 */
public data class ImageCropperState(
    val crop: ImageCrop?,
    val zoom: Double,
    val loading: Boolean,
    val error: Boolean,
    val dragging: Boolean,
    val mode: ImageCropperMode,
    val shape: ImageCropperShape,
    val disabled: Boolean,
    val imageAspect: Double?,
)

/** State of the selection: the [cropper] state and the pointer/keyboard [interaction] of the selection itself. */
public data class ImageCropperSelectionState(
    val cropper: ImageCropperState,
    val interaction: com.mikepenz.uisdk.core.interaction.InteractionState,
)

/** State of the zoom input: the [zoom] within [min]..[max] and [select], which sets it (reason `zoom-input`). */
public data class ImageCropperZoomState(
    val zoom: Double,
    val min: Double,
    val max: Double,
    val disabled: Boolean,
    val select: (Double) -> Boolean,
    val interaction: com.mikepenz.uisdk.core.interaction.InteractionState,
)

/** State of a button part (rotate, flip). */
public data class ImageCropperButtonState(
    val disabled: Boolean,
    val interaction: com.mikepenz.uisdk.core.interaction.InteractionState,
)

/** State of a handle: the [position] it pulls and the cropper state. */
public data class ImageCropperHandleState(
    val position: HandlePosition,
    val cropper: ImageCropperState,
    val interaction: com.mikepenz.uisdk.core.interaction.InteractionState,
)

/** How the viewport shows the image: pixels per image pixel and where the displayed image and the selection sit in the viewport. */
/** Image pixels and zoom: how close a number an agent wrote has to be to what it stands for. */
private const val PIXEL_TOLERANCE = 0.5
private const val ZOOM_TOLERANCE = 0.001

internal data class CropMapping(
    val scale: Double,
    val imageLeft: Double,
    val imageTop: Double,
    val selLeft: Double,
    val selTop: Double,
    val selWidth: Double,
    val selHeight: Double,
)

internal data class CropperConfig(
    val natural: ImageSize?,
    val aspect: Double?,
    val minWidth: Double,
    val minHeight: Double,
    val maxZoom: Double,
    val mode: ImageCropperMode,
)

/** Mutable runtime of an image cropper. */
internal class CropperRuntime {
    val revision: Revision = Revision()
    var config: CropperConfig = CropperConfig(null, null, 1.0, 1.0, 4.0, ImageCropperMode.Box)
    var shape: ImageCropperShape = ImageCropperShape.Rectangle
    var disabled: Boolean = false
    var error: Boolean = false
    var crop: ImageCrop? = null
        private set
    var viewport: IntSize = IntSize.Zero
    var mapping: CropMapping? = null
    var dragging: Boolean = false
        private set
    var pinching: Boolean = false
    private var startCrop: ImageCrop? = null
    private var geometryCache: Pair<Any, CropGeometry>? = null
    var syncedIn: ImageCrop? = null
    var syncedOut: ImageCrop? = null
    private var refitReport: ImageCrop? = null
    private var loadedFor: ImageSize? = null
    private var pendingReports = ArrayList<ImageCropperReason>()

    var onCropChange: ((ImageCrop, ChangeDetails<ImageCropperReason>) -> Unit)? = null
    var onCropCommit: ((ImageCrop, ChangeDetails<ImageCropperReason>) -> Unit)? = null

    val loading: Boolean get() = config.natural == null && !error

    fun geometry(rotation: Int = crop?.rotation ?: 0): CropGeometry? {
        val natural = config.natural ?: return null
        val key = Triple(config, rotation, natural)
        geometryCache?.takeIf { it.first == key }?.let { return it.second }
        val g = CropGeometry(natural, rotation, config.minWidth, config.minHeight, config.aspect, config.maxZoom)
        geometryCache = key to g
        return g
    }

    fun zoom(): Double = crop?.let { c -> geometry()?.zoomOf(c) } ?: 1.0

    fun maxZoom(): Double = crop?.let { c -> geometry()?.maxZoomAt(c) } ?: 1.0

    fun state(): ImageCropperState {
        val g = geometry()
        return ImageCropperState(
            crop = crop,
            zoom = zoom(),
            loading = loading,
            error = error,
            dragging = dragging,
            mode = config.mode,
            shape = shape,
            disabled = disabled,
            imageAspect = g?.let { it.dw / it.dh },
        )
    }

    /**
     * Brings the crop in line with the image and constraints: a new image gets the controlled crop, [defaultCrop] or the default
     * crop (reason `image-load`, reported later by [flush]); a changed `aspectRatio` refits the crop and reports it (reason
     * `aspect-ratio-change`, also for a controlled crop); a controlled crop is applied.
     */
    fun configure(newConfig: CropperConfig, controlled: ImageCrop?, defaultCrop: ImageCrop?) {
        val previous = config
        config = newConfig
        val natural = newConfig.natural
        if (natural == null) {
            loadedFor = null
            if (!error) crop = null
            return
        }
        val g = geometry(controlled?.rotation ?: crop?.rotation ?: defaultCrop?.rotation ?: 0)!!
        if (loadedFor != natural || crop == null) {
            loadedFor = natural
            val start = controlled ?: defaultCrop ?: g.defaultCrop(newConfig.mode == ImageCropperMode.Frame, flipX = false, flipY = false)
            crop = geometry(start.rotation)!!.clamp(start)
            if (controlled == null) pendingReports += ImageCropperReason.ImageLoad
            return
        }
        val current = crop!!
        val ratio = newConfig.aspect
        if (ratio != previous.aspect && ratio != null && controlled != null) {
            refitControlled(controlled, ratio)
        } else if (ratio != previous.aspect && ratio != null) {
            val refit = geometry(current.rotation)!!.refit(current, ratio)
            if (!geometry(current.rotation)!!.same(refit, current)) {
                crop = refit
                pendingReports += ImageCropperReason.AspectRatioChange
            }
        }
        if (controlled != null) syncControlled(controlled)
    }

    /**
     * The ratio changed under a controlled crop. If [value] does not have it, shows the refitted crop and queues it for
     * the owner; until the owner passes another crop, the refitted one stays.
     */
    private fun refitControlled(value: ImageCrop, ratio: Double) {
        val g = geometry(value.rotation) ?: return
        val refit = g.refit(value, ratio)
        if (g.same(refit, value)) return
        crop = refit
        syncedIn = value
        syncedOut = refit
        refitReport = refit
        pendingReports += ImageCropperReason.AspectRatioChange
        revision.bump()
    }

    private fun syncControlled(value: ImageCrop) {
        val now = crop ?: return
        val g = geometry(value.rotation) ?: return
        if (g.same(value, now) || (value == syncedIn && now == syncedOut)) return
        crop = g.clamp(value)
        syncedIn = value
        syncedOut = crop
        revision.bump()
    }

    /** Delivers reports queued during composition (image load, ratio refit); call outside composition. */
    fun flush() {
        if (pendingReports.isEmpty()) return
        val reasons = pendingReports.toList()
        pendingReports.clear()
        val refit = refitReport
        refitReport = null
        val c = crop ?: return
        reasons.forEach { reason ->
            val reported = if (reason == ImageCropperReason.AspectRatioChange) refit ?: c else c
            onCropChange?.invoke(reported, ChangeDetails(reason, ChangeSource.Programmatic))
        }
        revision.bump()
    }

    /** Reports [next] (callback first); returns whether it was accepted. */
    fun report(next: ImageCrop, reason: ImageCropperReason, source: ChangeSource): Boolean {
        val g = geometry(next.rotation) ?: return false
        val fitted = g.clamp(next)
        val now = crop ?: return false
        if (g.same(fitted, now)) return false
        val details = ChangeDetails(reason, source)
        onCropChange?.invoke(fitted, details)
        if (details.canceled) return false
        crop = fitted
        revision.bump()
        return true
    }

    fun commit(reason: ImageCropperReason, source: ChangeSource) {
        val c = crop ?: return
        onCropCommit?.invoke(c, ChangeDetails(reason, source))
    }

    /** A discrete change (key, button): report, then commit. */
    fun apply(next: ImageCrop, reason: ImageCropperReason, source: ChangeSource): Boolean {
        val ok = report(next, reason, source)
        if (ok) commit(reason, source)
        return ok
    }

    // ---- drag ---------------------------------------------------------------------------------------------------

    fun startDrag() {
        if (dragging || crop == null) return
        startCrop = crop
        dragging = true
        revision.bump()
    }

    fun dragStart(): ImageCrop? = startCrop

    /** Forgets a drag in progress without reporting (a second finger turned it into a pinch). */
    fun abortDrag() {
        if (!dragging) return
        dragging = false
        startCrop = null
        revision.bump()
    }

    fun endDrag(canceled: Boolean, reason: ImageCropperReason, source: ChangeSource) {
        if (!dragging) return
        dragging = false
        val start = startCrop
        startCrop = null
        if (canceled && start != null) report(start, reason, source) else commit(reason, source)
        revision.bump()
    }

    // ---- operations -----------------------------------------------------------------------------------------------

    fun rotate(dir: Int, reason: ImageCropperReason, source: ChangeSource): Boolean {
        val c = crop ?: return false
        val g = geometry(c.rotation) ?: return false
        var next = g.rotate(c, dir)
        config.aspect?.let { ratio -> next = geometry(next.rotation)!!.refit(next, ratio) }
        return apply(next, reason, source)
    }

    fun flip(direction: FlipDirection, reason: ImageCropperReason, source: ChangeSource): Boolean {
        val c = crop ?: return false
        return apply(geometry(c.rotation)!!.flip(c, direction), reason, source)
    }

    fun zoomTo(zoom: Double, reason: ImageCropperReason, source: ChangeSource, commit: Boolean = true): Boolean {
        val c = crop ?: return false
        val next = geometry(c.rotation)!!.withZoom(c, zoom)
        return if (commit) apply(next, reason, source) else report(next, reason, source)
    }

    /** Zooms by [factor] about the image point ([ax], [ay]). */
    fun zoomBy(factor: Double, ax: Double, ay: Double, reason: ImageCropperReason, source: ChangeSource): Boolean {
        val c = crop ?: return false
        val g = geometry(c.rotation)!!
        return report(g.withZoom(c, g.zoomOf(c) * factor, ax, ay), reason, source)
    }

    // ---- agents ----------------------------------------------------------------------------------------------------

    /**
     * `setCrop` of an agent, in displayed image pixels: only a selection a person could make. A frame keeps its ratio and
     * stops at the largest zoom.
     */
    fun agentSetCrop(x: Double, y: Double, width: Double, height: Double): String? {
        val current = crop ?: return AgentRefusal.UNAVAILABLE
        val g = geometry(current.rotation) ?: return AgentRefusal.UNAVAILABLE
        val next = current.copy(x = x, y = y, width = width, height = height)
        val fitted = g.clamp(next)
        val off = maxOf(abs(fitted.x - x), abs(fitted.y - y), abs(fitted.width - width), abs(fitted.height - height))
        if (off > PIXEL_TOLERANCE) return AgentRefusal.OUT_OF_RANGE
        if (config.mode == ImageCropperMode.Frame) {
            val ratio = config.aspect ?: (current.width / current.height)
            if (abs(fitted.width - fitted.height * ratio) > PIXEL_TOLERANCE) return AgentRefusal.UNAVAILABLE
            if (g.zoomOf(fitted) > g.maxZoomAt(fitted) + ZOOM_TOLERANCE) return AgentRefusal.OUT_OF_RANGE
        }
        return agentApply(fitted)
    }

    /** `setZoom` of an agent. */
    fun agentSetZoom(zoom: Double): String? {
        val current = crop ?: return AgentRefusal.UNAVAILABLE
        val g = geometry(current.rotation) ?: return AgentRefusal.UNAVAILABLE
        if (zoom < 1.0 - ZOOM_TOLERANCE || zoom > maxZoom() + ZOOM_TOLERANCE) return AgentRefusal.OUT_OF_RANGE
        return agentApply(g.clamp(g.withZoom(current, zoom)))
    }

    /** `rotate` of an agent: a quarter turn. */
    fun agentRotate(direction: String): String? {
        val turn = when (direction.lowercase()) {
            "clockwise" -> 1
            "counterclockwise" -> -1
            else -> return AgentRefusal.ARGUMENTS
        }
        if (crop == null) return AgentRefusal.UNAVAILABLE
        return if (rotate(turn, ImageCropperReason.Imperative, ChangeSource.Agent)) null else AgentRefusal.CANCELED
    }

    /** `flip` of an agent: a mirror across an axis. */
    fun agentFlip(axis: String): String? {
        val direction = FlipDirection.entries.firstOrNull { it.name.equals(axis, ignoreCase = true) } ?: return AgentRefusal.ARGUMENTS
        if (crop == null) return AgentRefusal.UNAVAILABLE
        return if (flip(direction, ImageCropperReason.Imperative, ChangeSource.Agent)) null else AgentRefusal.CANCELED
    }

    private fun agentApply(next: ImageCrop): String? {
        val current = crop ?: return AgentRefusal.UNAVAILABLE
        return when {
            geometry(current.rotation)?.same(next, current) == true -> null
            apply(next, ImageCropperReason.Imperative, ChangeSource.Agent) -> null
            else -> AgentRefusal.CANCELED
        }
    }

    // ---- mapping ----------------------------------------------------------------------------------------------------

    /** Computes where the image and selection are in a viewport of [width] x [height] px for the current crop. */
    fun computeMapping(width: Int, height: Int): CropMapping? {
        val c = crop ?: return null
        val g = geometry(c.rotation) ?: return null
        if (width <= 0 || height <= 0) return null
        return if (config.mode == ImageCropperMode.Frame) {
            val ratio = config.aspect ?: (c.width / c.height)
            val selW = min(width.toDouble(), height * ratio)
            val selH = selW / ratio
            val selLeft = (width - selW) / 2.0
            val selTop = (height - selH) / 2.0
            val scale = selW / c.width
            CropMapping(scale, selLeft - c.x * scale, selTop - c.y * scale, selLeft, selTop, selW, selH)
        } else {
            val scale = min(width / g.dw, height / g.dh)
            val left = (width - g.dw * scale) / 2.0
            val top = (height - g.dh * scale) / 2.0
            CropMapping(scale, left, top, left + c.x * scale, top + c.y * scale, c.width * scale, c.height * scale)
        }
    }

    fun clampScale(scale: Double): Double = max(scale, 1e-9)
}
