package com.mikepenz.uisdk.core.gesture

/**
 * How a sheet moves under a finger and after it lets go (ui-sdk `SheetPhysics`; the defaults are `sheetPhysics.ios`).
 * Lengths are in the unit the sheet measures in (dp in the Compose components), times in ms.
 *
 * ui-sdk's `touchSlop` and `mouseSlop` are not here: how far a pointer moves before it drags is the platform's to say, and
 * a smaller value would take drags away from scrollable content.
 *
 * @property response seconds one swing of the settling spring would take without damping.
 * @property dampingRatio damping for a release without momentum and for programmatic moves; 1 does not overshoot.
 * @property momentumDampingRatio damping once a release carries momentum.
 * @property projectionRate the share of its speed a thrown sheet keeps after each millisecond ([projectDistance]).
 * @property minFlingVelocity the release speed in units per ms under which a release carries no momentum: the sheet then
 *   settles on the rest position nearest to where it is.
 * @property skipSnapPoints whether a fast fling may pass snap points; otherwise it stops at the next one.
 * @property rubberBand how quickly a pull past the largest snap point stiffens ([rubberBand]).
 * @property rubberBandDimension the length such a pull approaches and never reaches; null is the sheet's own size.
 * @property velocityHorizon how far back pointer samples count toward the release speed.
 */
public data class SheetPhysics(
    val response: Double = 0.34,
    val dampingRatio: Double = 1.0,
    val momentumDampingRatio: Double = 0.88,
    val projectionRate: Double = 0.99,
    val minFlingVelocity: Double = 0.5,
    val skipSnapPoints: Boolean = true,
    val rubberBand: Double = 1.9,
    val rubberBandDimension: Double? = 24.0,
    val velocityHorizon: Double = 70.0,
) {
    init {
        require(response > 0.0) { "response must be positive" }
        require(dampingRatio > 0.0 && momentumDampingRatio > 0.0) { "damping ratios must be positive" }
    }
}
