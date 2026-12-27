package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.carousel.Carousel
import com.mikepenz.uisdk.components.carousel.CarouselIndicatorGroup
import com.mikepenz.uisdk.components.carousel.CarouselNext
import com.mikepenz.uisdk.components.carousel.CarouselPrevious
import com.mikepenz.uisdk.components.carousel.rememberCarouselController
import com.mikepenz.uisdk.components.carousel.state
import com.mikepenz.uisdk.components.datepicker.DateRangePicker
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlinx.coroutines.delay
import kotlin.test.Test

// region p4-tree-async
private suspend fun fetchFiles(folder: String): List<TreeItemData> {
    delay(300) // your repository call
    return listOf(TreeItemData("$folder/readme", "readme.md"))
}

@Composable
fun P4TreeAsync() {
    // An empty children list marks a branch whose children are loaded on first expand.
    var items by remember { mutableStateOf(listOf(TreeItemData("docs", "docs", children = emptyList()))) }
    AnnouncerHost {
        Tree(
            items = items,
            loadChildren = { folder ->
                val files = fetchFiles(folder)
                items = items.map { if (it.value == folder) it.copy(children = files) else it }
            },
        ) {
            TreeItems { state ->
                TreeItemLabel {
                    val note = if (state.loading) " (loading)" else if (state.failed) " (failed, expand to retry)" else ""
                    BasicText(state.label + note)
                }
            }
        }
    }
}
// endregion p4-tree-async

// region p4-carousel-outside
@Composable
fun P4CarouselOutside() {
    val controller = rememberCarouselController()
    Column {
        Carousel(controller = controller) {
            CarouselViewport(Modifier.size(200.dp, 40.dp)) {
                CarouselContent { repeat(3) { i -> CarouselItem(Modifier.fillMaxWidth()) { BasicText("Slide ${i + 1}") } } }
            }
            // A progress bar, scaled while drawing so it follows drags without recomposing.
            Box(
                Modifier.fillMaxWidth().height(2.dp)
                    .graphicsLayer {
                        scaleX = scrollProgress()
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .background(Color.Gray),
            )
        }
        // Parts outside the carousel take its controller.
        Row {
            CarouselPrevious(controller) { BasicText("Previous ") }
            CarouselIndicatorGroup(controller) { group ->
                repeat(group.pageCount ?: 0) { i -> CarouselIndicator(page = i + 1) { BasicText(if (it.selected) "● " else "○ ") } }
            }
            CarouselNext(controller) { BasicText("Next") }
        }
        controller.state?.let { BasicText("Page ${it.page} of ${it.pageCount}") }
    }
}
// endregion p4-carousel-outside

// region p4-datepicker-text
@Composable
fun P4DatePickerText() {
    DateRangePicker(timeZone = "Europe/Vienna", required = true) { info ->
        Column {
            // Type or paste "16/10/2026", "2026-10-16", "16102026" or "16 Oct"; Enter or leaving the field commits.
            DatePickerTextInput(modifier = Modifier.size(140.dp, 20.dp))
            DatePickerTextInput(end = true, modifier = Modifier.size(140.dp, 20.dp))
            DatePickerTrigger { BasicText("Open calendar") }
            if (info.valueMissing) BasicText("Required")
        }
        DatePickerContent { CalendarMonth(cellModifier = Modifier.size(28.dp)) }
    }
}
// endregion p4-datepicker-text

// region p4-calendar-timezone
@Composable
fun P4CalendarTimeZone() {
    // Today and the month shown come from the clock of that zone.
    Calendar(timeZone = "Asia/Tokyo") {
        CalendarMonth(cellModifier = Modifier.size(28.dp))
    }
}
// endregion p4-calendar-timezone

@OptIn(ExperimentalTestApi::class)
class SnippetsP4Test {
    @Test
    fun snippetsCompose() {
        listOf<@Composable () -> Unit>({ P4CarouselOutside() }, { P4DatePickerText() }, { P4CalendarTimeZone() }).forEach { snippet ->
            runComposeUiTest {
                setContent { PopupHost(Modifier.fillMaxSize().fillMaxHeight()) { snippet() } }
                waitForIdle()
            }
        }
    }

    @Test
    fun theTreeSnippetLoadsItsChildren() = runComposeUiTest {
        setContent { P4TreeAsync() }
        onNodeWithText("docs").performMouseInput { click() }
        mainClock.advanceTimeBy(1_000)
        waitUntil { onNodeWithText("readme.md").let { runCatching { it.assertExists() }.isSuccess } }
    }
}
