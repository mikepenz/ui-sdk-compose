package com.mikepenz.uisdk.components.calendar

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import com.mikepenz.uisdk.core.date.IsoDate

/**
 * Which focusable day cells are on screen. The grids have one tab stop, and its cell may not be (a month scrolled out of
 * a lazy list, a day the app leaves out): [standIn] then names a cell that may take focus in its place, so Tab does not
 * pass the calendar by. The days' counterpart of what the roving focus bindings do for their items.
 */
internal class PlacedDays {
    private val days = HashMap<IsoDate, MutableList<DayPlacedNode>>()

    operator fun contains(date: IsoDate): Boolean = date in days

    fun add(node: DayPlacedNode, date: IsoDate) {
        days.getOrPut(date) { ArrayList(1) }.add(node)
    }

    fun remove(node: DayPlacedNode, date: IsoDate) {
        val nodes = days[date] ?: return
        nodes.remove(node)
        if (nodes.isEmpty()) days.remove(date)
    }

    /**
     * The day that may take focus in place of [stop], or `null` while [stop] is on screen: the first fully visible one,
     * else the first that shows, else the first. Ask only while no day holds focus.
     */
    fun standIn(stop: () -> IsoDate?): IsoDate? {
        if (days.isEmpty()) return null
        val wanted = stop() ?: return null
        if (wanted in days) return null
        val ordered = days.keys.sorted()
        return ordered.firstOrNull { shows(it, fully = true) } ?: ordered.firstOrNull { shows(it, fully = false) } ?: ordered.first()
    }

    private fun shows(date: IsoDate, fully: Boolean): Boolean = days[date]?.any { it.shows(fully) } == true
}

/** Tells [days] while the cell of [date] is placed. */
internal class DayPlacedNode(private var days: PlacedDays, private var date: IsoDate) :
    Modifier.Node(),
    LayoutAwareModifierNode,
    UnplacedAwareModifierNode {
    private var placed = false

    override fun onPlaced(coordinates: LayoutCoordinates) {
        if (placed) return
        placed = true
        days.add(this, date)
    }

    override fun onUnplaced(): Unit = forget()

    override fun onReset(): Unit = forget()

    override fun onDetach(): Unit = forget()

    fun update(days: PlacedDays, date: IsoDate) {
        if (this.days === days && this.date == date) return
        val was = placed
        forget()
        this.days = days
        this.date = date
        if (was) {
            placed = true
            days.add(this, date)
        }
    }

    fun shows(fully: Boolean): Boolean {
        if (!isAttached) return false
        val coordinates = requireLayoutCoordinates()
        val shown = coordinates.boundsInRoot()
        if (shown.isEmpty) return false
        return !fully || (shown.width > coordinates.size.width - 1 && shown.height > coordinates.size.height - 1)
    }

    private fun forget() {
        if (!placed) return
        placed = false
        days.remove(this, date)
    }
}

internal data class DayPlacedElement(val days: PlacedDays, val date: IsoDate) : ModifierNodeElement<DayPlacedNode>() {
    override fun create(): DayPlacedNode = DayPlacedNode(days, date)

    override fun update(node: DayPlacedNode): Unit = node.update(days, date)

    override fun InspectorInfo.inspectableProperties() {
        name = "dayPlaced"
    }
}
