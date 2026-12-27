package com.mikepenz.uisdk.components.rating

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.core.rating.RatingReason
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RatingPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<Double?, RatingReason>>()
    private var held: RatingApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("rating", "rating-item") }
    }

    @Test
    fun ownPartsScoreTheSameRating() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        onAllNodes(hasSlot("rating-item"), useUnmergedTree = true)[2].performMouseInput { click() }
        press(Key.DirectionRight)
        runOnIdle { val _ = held?.setValue(1.0) }
        assertEquals(listOf<Pair<Double?, RatingReason>>(3.0 to RatingReason.ItemPress, 4.0 to RatingReason.ListNavigation, 1.0 to RatingReason.Imperative), heard)
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Rating(
            parts.modifier("rating"),
            onValueChange = { value, details -> heard += value to details.reason },
            render = parts.render("rating"),
        ) {
            held = api
            Row {
                for (index in 0..4) {
                    RatingItem(index, parts.modifier("rating-item").size(20.dp), render = parts.render("rating-item")) { BasicText("*") }
                }
            }
        }
    }
}
