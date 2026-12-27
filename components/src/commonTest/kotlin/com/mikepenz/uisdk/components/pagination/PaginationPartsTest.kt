package com.mikepenz.uisdk.components.pagination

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
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PaginationPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<Int, PaginationReason>>()
    private var held: PaginationApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) {
            assertReplaceable(
                "pagination", "pagination-list", "pagination-item", "pagination-link", "pagination-ellipsis", "pagination-first",
                "pagination-previous", "pagination-next", "pagination-last",
            )
        }
    }

    @Test
    fun ownPartsMoveTheSamePagination() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        slot("pagination-next").performMouseInput { click() }
        slot("pagination-last").focus()
        press(Key.Enter)
        runOnIdle { val _ = held?.first() }
        assertEquals(
            listOf(2 to PaginationReason.NextPress, 9 to PaginationReason.LastPress, 1 to PaginationReason.Imperative),
            heard,
        )
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Pagination(
            parts.modifier("pagination"),
            pageCount = 9,
            onPageChange = { page, details -> heard += page to details.reason },
            render = parts.render("pagination"),
        ) {
            held = api
            Row {
                PaginationFirst(parts.modifier("pagination-first").size(20.dp), render = parts.render("pagination-first")) { BasicText("|<") }
                PaginationPrevious(parts.modifier("pagination-previous").size(20.dp), render = parts.render("pagination-previous")) {
                    BasicText("<")
                }
                PaginationList(parts.modifier("pagination-list"), render = parts.render("pagination-list")) { items ->
                    Row {
                        for (entry in items) {
                            PaginationItem(parts.modifier("pagination-item"), render = parts.render("pagination-item")) {
                                when (entry) {
                                    is PaginationEntry.Page -> PaginationLink(
                                        entry.number,
                                        parts.modifier("pagination-link").size(20.dp),
                                        render = parts.render("pagination-link"),
                                    ) { BasicText("${it.page}") }
                                    else -> PaginationEllipsis(parts.modifier("pagination-ellipsis"), render = parts.render("pagination-ellipsis")) {
                                        BasicText("...")
                                    }
                                }
                            }
                        }
                    }
                }
                PaginationNext(parts.modifier("pagination-next").size(20.dp), render = parts.render("pagination-next")) { BasicText(">") }
                PaginationLast(parts.modifier("pagination-last").size(20.dp), render = parts.render("pagination-last")) { BasicText(">|") }
            }
        }
    }
}
