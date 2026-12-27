package com.mikepenz.uisdk.components.menu

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HoverIntentTest {
    private val submenu = Rect(120f, 0f, 220f, 100f)

    @Test
    fun movingStraightTowardTheSubmenuIsHeadingToward() {
        assertTrue(isHeadingToward(Offset(60f, 15f), Offset(100f, 20f), submenu))
    }

    @Test
    fun movingDiagonallyAcrossTheNextItemTowardTheSubmenuIsHeadingToward() {
        assertTrue(isHeadingToward(Offset(60f, 15f), Offset(100f, 45f), submenu))
    }

    @Test
    fun movingStraightDownOrAwayIsNotHeadingToward() {
        assertFalse(isHeadingToward(Offset(60f, 15f), Offset(60f, 45f), submenu))
        assertFalse(isHeadingToward(Offset(60f, 15f), Offset(20f, 15f), submenu))
        assertFalse(isHeadingToward(Offset(60f, 15f), Offset(60f, -30f), submenu))
    }

    @Test
    fun endingInsideTheSubmenuCounts() {
        assertTrue(isHeadingToward(Offset(0f, 300f), Offset(150f, 50f), submenu))
    }

    @Test
    fun standingStillIsNotHeadingToward() {
        assertFalse(isHeadingToward(Offset(60f, 15f), Offset(60f, 15f), submenu))
    }

    @Test
    fun startingInsideTheTargetAndLeavingIsNotHeadingToward() {
        assertFalse(isHeadingToward(Offset(150f, 50f), Offset(300f, 50f), submenu))
    }
}
