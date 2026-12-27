@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.carousel.Carousel
import com.mikepenz.uisdk.components.meter.Meter
import com.mikepenz.uisdk.components.progress.Progress
import com.mikepenz.uisdk.components.resizable.Resizable
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.waterfall.Waterfall
import com.mikepenz.uisdk.components.waterfall.WaterfallItem
import com.mikepenz.uisdk.core.date.IsoDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.fail
import kotlin.time.Duration.Companion.milliseconds

private fun mountPoint(): org.w3c.dom.Element = js(
    """{
      const div = document.createElement('div');
      div.id = 'hidden-component-test';
      div.style.width = '800px';
      div.style.height = '600px';
      document.body.appendChild(div);
      return div;
    }""",
)

private fun removeMountPoint(): Unit = js("document.getElementById('hidden-component-test')?.remove()")

/** The text of the accessibility DOM of the viewport, one element's own text per line. */
private fun domText(): String = js(
    """(() => {
      const roots = [];
      const find = (node) => {
        for (const el of node.querySelectorAll('*')) {
          if (el.id === 'cmp_a11y_root') roots.push(el);
          if (el.shadowRoot) find(el.shadowRoot);
        }
      };
      const mount = document.getElementById('hidden-component-test');
      find(mount);
      if (mount.shadowRoot) find(mount.shadowRoot);
      const out = [];
      const walk = (el) => {
        const own = Array.from(el.childNodes).filter(n => n.nodeType === 3).map(n => n.textContent).join('');
        if (own) out.push(own);
        for (const child of el.children) walk(child);
      };
      for (const root of roots) walk(root);
      return out.join('\n');
    })()""",
)

/** What a browser's screen reader is given of content a component keeps composed but hides. */
@OptIn(ExperimentalComposeUiApi::class)
class HiddenContentDomTest {
    /** Waits for [shown] (the DOM syncs a while after a change), then expects none of [hidden]. */
    private suspend fun assertDom(shown: List<String>, hidden: List<String>, content: @androidx.compose.runtime.Composable () -> Unit) {
        ComposeViewport(viewportContainer = mountPoint()) { content() }
        try {
            var lines = emptyList<String>()
            repeat(200) {
                lines = domText().lines()
                if (shown.all { it in lines } && hidden.none { it in lines }) return
                withContext(Dispatchers.Default) { delay(50.milliseconds) }
            }
            fail("missing ${shown.filter { it !in lines }}, not hidden ${hidden.filter { it in lines }}; the DOM's text is:\n${domText()}")
        } finally {
            removeMountPoint()
        }
    }

    @Test
    fun keptPanelsOfAccordionAndTabsAreNotInTheDom() = runTest {
        assertDom(shown = listOf("Open section", "First tab"), hidden = listOf("Closed section", "Second tab")) {
            Column {
                Accordion<String>(defaultValue = "a", keepMounted = true) {
                    AccordionItem("a") { AccordionPanel { BasicText("Open section") } }
                    AccordionItem("b") { AccordionPanel { BasicText("Closed section") } }
                }
                Tabs(defaultValue = "a") {
                    TabsPanel("a", keepMounted = true) { BasicText("First tab") }
                    TabsPanel("b", keepMounted = true) { BasicText("Second tab") }
                }
            }
        }
    }

    @Test
    fun aCollapsedPanelAndASlideOutOfViewAreNotInTheDom() = runTest {
        assertDom(shown = listOf("Wide panel", "Slide 1"), hidden = listOf("Collapsed panel", "Slide 2")) {
            Column {
                Resizable(Modifier.size(404.dp, 50.dp), defaultLayout = listOf(0.0, 100.0)) {
                    ResizablePanel(id = "a", collapsible = true) { BasicText("Collapsed panel") }
                    ResizableHandle(Modifier.size(4.dp, 50.dp))
                    ResizablePanel(id = "b") { BasicText("Wide panel") }
                }
                Carousel {
                    CarouselViewport(Modifier.size(100.dp, 50.dp)) {
                        CarouselContent {
                            CarouselItem(Modifier.size(100.dp, 50.dp)) { BasicText("Slide 1") }
                            CarouselItem(Modifier.size(100.dp, 50.dp)) { BasicText("Slide 2") }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun decorationRepeatingWhatIsSaidElsewhereIsNotInTheDom() = runTest {
        assertDom(
            shown = listOf("Meter label", "Progress label", "Row header",),
            hidden = listOf("Meter value", "Progress value", "Axis",),
        ) {
            Column {
                Meter(value = 30.0) {
                    MeterLabel { BasicText("Meter label") }
                    MeterValue { BasicText("Meter value") }
                }
                Progress(value = 40.0) {
                    ProgressLabel { BasicText("Progress label") }
                    ProgressValue { BasicText("Progress value") }
                }
                Waterfall(items = listOf(WaterfallItem("a", "a", 0.0, 1.0))) {
                    WaterfallHeaderRow { WaterfallAxis(Modifier.size(100.dp, 20.dp)) { BasicText("Axis") } }
                    WaterfallRows { WaterfallRowHeader { BasicText("Row header") } }
                }
            }
        }
    }

    @Test
    fun aHiddenDayOfTheCalendarIsNotInTheDom() = runTest {
        // November 2026 starts on a Sunday and December 1st, in the last week, is outside it.
        assertDom(shown = listOf("day 2026-11-30"), hidden = listOf("day 2026-12-01")) {
            Calendar(defaultMonth = IsoDate(2026, 11, 1), showOutsideDays = false) {
                CalendarGrid {
                    Column { CalendarWeeks { cell -> CalendarDay(cell.date, Modifier.size(100.dp, 20.dp)) { BasicText("day ${it.date}") } } }
                }
            }
        }
    }
}
