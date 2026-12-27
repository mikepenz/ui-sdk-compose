package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.calendar.CalendarDateKey
import com.mikepenz.uisdk.components.calendar.CalendarScope
import com.mikepenz.uisdk.components.calendar.WeekdayFormat
import com.mikepenz.uisdk.components.calendar.rememberCalendarController
import com.mikepenz.uisdk.components.carousel.Carousel
import com.mikepenz.uisdk.components.carousel.rememberCarouselController
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.colorpicker.rememberColorPickerController
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.dateinput.DateTimeInput
import com.mikepenz.uisdk.components.dateinput.format
import com.mikepenz.uisdk.components.dateinput.rememberDateInputController
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.datepicker.DateRangePicker
import com.mikepenz.uisdk.components.datepicker.rememberDatePickerController
import com.mikepenz.uisdk.components.imagecropper.FlipDirection
import com.mikepenz.uisdk.components.imagecropper.HandlePosition
import com.mikepenz.uisdk.components.imagecropper.ImageCrop
import com.mikepenz.uisdk.components.imagecropper.ImageCropper
import com.mikepenz.uisdk.components.imagecropper.ImageCropperMode
import com.mikepenz.uisdk.components.imagecropper.ImageCropperShape
import com.mikepenz.uisdk.components.imagecropper.ImageSize
import com.mikepenz.uisdk.components.imagecropper.cropImage
import com.mikepenz.uisdk.components.imagecropper.encodeImage
import com.mikepenz.uisdk.components.imagecropper.rememberImageCropperController
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenu
import com.mikepenz.uisdk.components.navigationmenu.rememberNavigationMenuController
import com.mikepenz.uisdk.components.preferences.ColorSchemePreference
import com.mikepenz.uisdk.components.preferences.FollowSystemColorScheme
import com.mikepenz.uisdk.components.preferences.InMemoryPreferenceStorage
import com.mikepenz.uisdk.components.preferences.KeyValuePreferenceStorage
import com.mikepenz.uisdk.components.preferences.LocalPreferenceValues
import com.mikepenz.uisdk.components.preferences.Preference
import com.mikepenz.uisdk.components.preferences.PreferenceReason
import com.mikepenz.uisdk.components.preferences.Preferences
import com.mikepenz.uisdk.components.preferences.preferenceValue
import com.mikepenz.uisdk.components.preferences.rememberPreference
import com.mikepenz.uisdk.components.resizable.InMemoryResizableStorage
import com.mikepenz.uisdk.components.resizable.Resizable
import com.mikepenz.uisdk.components.resizable.ResizableStorage
import com.mikepenz.uisdk.components.resizable.rememberResizableController
import com.mikepenz.uisdk.components.resizable.resizableStorageKey
import com.mikepenz.uisdk.components.timeinput.TimeGranularity
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.components.timeinput.rememberTimeInputController
import com.mikepenz.uisdk.components.tree.MultiTree
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.components.tree.rememberTreeController
import com.mikepenz.uisdk.components.waterfall.Waterfall
import com.mikepenz.uisdk.components.waterfall.WaterfallItem
import com.mikepenz.uisdk.components.waterfall.WaterfallRange
import com.mikepenz.uisdk.components.waterfall.rememberWaterfallController
import com.mikepenz.uisdk.components.waterfall.waterfallSpan
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.interaction.InputModalityProvider
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.platform.ProvideIsApple
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.core.color.ColorChannel
import com.mikepenz.uisdk.core.color.ColorFormat
import com.mikepenz.uisdk.core.color.ColorSpace
import com.mikepenz.uisdk.core.color.Gamut
import com.mikepenz.uisdk.core.color.convertColor
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateGranularity
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateTimeValue
import com.mikepenz.uisdk.core.date.HourCycle
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.PageBy
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListSeparator
import com.mikepenz.uisdk.core.list.options
import com.mikepenz.uisdk.core.tree.TreeActivation
import com.mikepenz.uisdk.core.tree.TreeCheckStrategy
import com.mikepenz.uisdk.core.tree.TreeCheckedState
import com.mikepenz.uisdk.core.tree.TreeItemData
import com.mikepenz.uisdk.core.tree.treeFromPaths
import com.mikepenz.uisdk.sample.allNodes
import com.mikepenz.uisdk.sample.allTexts
import com.mikepenz.uisdk.sample.clickText
import com.mikepenz.uisdk.sample.description
import com.mikepenz.uisdk.sample.focusedNode
import com.mikepenz.uisdk.sample.performClickIt
import com.mikepenz.uisdk.sample.press
import com.mikepenz.uisdk.sample.replaceText
import com.mikepenz.uisdk.sample.slot
import com.mikepenz.uisdk.sample.slotAt
import com.mikepenz.uisdk.sample.slotName
import com.mikepenz.uisdk.sample.slots
import com.mikepenz.uisdk.sample.textExists
import com.mikepenz.uisdk.sample.texts
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.ui.graphics.Color as ComposeColor
import com.mikepenz.uisdk.core.color.Color as CoreColor

// ---------------------------------------------------------------------------------------------------------------
// Every Kotlin example of the "Data display", "Navigation" (navigation-menu), "Date and color" and "Utilities"
// (image-cropper, preferences) component pages in site/content/components lives here as a real composable, driven by
// real input in the tests below. When you change an example on a page, change it here (and the other way round).
// ---------------------------------------------------------------------------------------------------------------

/** The standard root providers of the quick start (ProvideIsApple, InputModalityProvider, PopupHost). */
@Composable
private fun DataRoot(content: @Composable () -> Unit) {
    ProvideIsApple(false) { InputModalityProvider { PopupHost(Modifier.fillMaxSize()) { content() } } }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.dataSelected(slot: String, index: Int): Boolean? =
    slots(slot)[index].config.getOrNull(SemanticsProperties.Selected)

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.dataDay(iso: String): SemanticsNodeInteraction =
    onAllNodes(SemanticsMatcher.expectValue(CalendarDateKey, iso), useUnmergedTree = true)[0]

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.dataFocusedDate(): String? = focusedNode()?.config?.getOrNull(CalendarDateKey)

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.dataSegmentTexts(slot: String): List<String> = slots(slot).map { it.allTexts().lastOrNull().orEmpty() }

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.dataContains(part: String): Boolean = allNodes().any { n -> n.texts().any { part in it } }

// region carousel-basic
@Composable
fun DataCarouselBasic() {
    Carousel { state ->
        Column {
            CarouselViewport(Modifier.size(200.dp, 40.dp)) {
                CarouselContent {
                    repeat(3) { i ->
                        CarouselItem { Box(Modifier.fillMaxSize()) { BasicText("Slide ${i + 1}") } }
                    }
                }
            }
            Row {
                CarouselPrevious { BasicText("Prev ") }
                CarouselNext { BasicText("Next ") }
                CarouselIndicatorGroup {
                    Row {
                        repeat(3) { CarouselIndicator { indicator -> BasicText(if (indicator.selected) "(${indicator.page}) " else "${indicator.page} ") } }
                    }
                }
            }
            BasicText("Page ${state.page} of ${state.pageCount}")
        }
    }
}
// endregion carousel-basic

// region carousel-controlled
@Composable
fun DataCarouselControlled() {
    var page by remember { mutableStateOf(1) }
    var why by remember { mutableStateOf("-") }
    Column {
        Carousel(
            page = page,
            loop = true,
            onPageChange = { next, details ->
                page = next
                why = details.reason.name
            },
        ) {
            Column {
                CarouselViewport(Modifier.size(120.dp, 30.dp)) {
                    CarouselContent {
                        listOf("A", "B", "C").forEach { name -> CarouselItem(Modifier.fillMaxWidth()) { BasicText("Slide $name") } }
                    }
                }
                Row {
                    CarouselPrevious { BasicText("Prev ") }
                    CarouselNext { BasicText("Next ") }
                }
            }
        }
        Button(onClick = { page = 3 }) { BasicText("Jump to 3") }
        BasicText("Page $page via $why")
    }
}
// endregion carousel-controlled

// region carousel-slides-per-page
@Composable
fun DataCarouselSlidesPerPage() {
    Carousel(slidesPerPage = 2, orientation = Orientation.Horizontal) { state ->
        Column {
            CarouselViewport(Modifier.size(200.dp, 30.dp)) {
                CarouselContent {
                    repeat(5) { i -> CarouselItem(Modifier.fillMaxWidth(0.5f)) { BasicText("Slide ${i + 1}") } }
                }
            }
            CarouselIndicatorGroup {
                Row { repeat(5) { CarouselIndicator { BasicText("o") } } }
            }
            BasicText("Pages: ${state.pageCount}, current ${state.page}")
        }
    }
}
// endregion carousel-slides-per-page

// region carousel-autoplay
@Composable
fun DataCarouselAutoplay() {
    var stopped by remember { mutableStateOf("-") }
    Carousel(
        defaultPlaying = true,
        interval = 2000.milliseconds,
        loop = true,
        onPlayingChange = { playing, details -> if (!playing) stopped = details.reason.name },
    ) { state ->
        Column {
            CarouselViewport(Modifier.size(120.dp, 30.dp)) {
                CarouselContent { repeat(3) { i -> CarouselItem(Modifier.fillMaxWidth()) { BasicText("Slide ${i + 1}") } } }
            }
            CarouselPlayToggle { toggle -> BasicText(if (toggle.playing) "Pause" else "Play") }
            BasicText("Page ${state.page}, stopped by: $stopped")
        }
    }
}
// endregion carousel-autoplay

// region carousel-controller
@Composable
fun DataCarouselController() {
    val controller = rememberCarouselController()
    var report by remember { mutableStateOf("-") }
    Column {
        Carousel(controller = controller, onPageChangeComplete = { report = "settled on $it" }) {
            CarouselViewport(Modifier.size(120.dp, 30.dp)) {
                CarouselContent { repeat(4) { i -> CarouselItem(Modifier.fillMaxWidth()) { BasicText("Slide ${i + 1}") } } }
            }
        }
        Button(onClick = { controller.target?.setPage(3) }) { BasicText("Go to 3 ") }
        Button(onClick = { controller.target?.next() }) { BasicText("Next page") }
        BasicText("Carousel: $report")
    }
}
// endregion carousel-controller

// region option-list
@Composable
fun DataOptionList() {
    val fruit = listOf(
        ListOption("apple", "Apple"),
        ListOption("banana", "Banana", disabled = true),
        ListOption("cherry", "Cherry"),
    )
    val selection = rememberSelection(fruit.map { it.value }, defaultValue = listOf("apple"), selectable = { it != "banana" })
    val list = rememberOptionList(fruit, selection = selection)
    LazyColumn(Modifier.heightIn(max = 240.dp).optionList(list), list.listState) {
        optionListItems(list) { option ->
            BasicText(
                if (list.isSelected(option.value)) "✓ ${option.label}" else option.label,
                Modifier.optionListItem(list, option.value),
            )
        }
    }
}
// endregion option-list

// region option-list-multiple
@Composable
fun DataOptionListMultiple() {
    var value by remember { mutableStateOf(listOf("apple")) }
    val entries = listOf(
        ListGroup("Fruit", listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana"), ListOption("cherry", "Cherry"))),
        ListSeparator,
        ListOption("date", "Date"),
    )
    val selection = rememberSelection(
        entries.options().map { it.value },
        multiple = true,
        value = value,
        onValueChange = { next, _ -> value = next },
    )
    val list = rememberOptionList(entries, selection = selection)
    Column {
        LazyColumn(Modifier.heightIn(max = 240.dp).optionList(list), list.listState) {
            optionListItems(
                list,
                header = { group -> BasicText(group.label) },
                separator = { BasicText("----") },
            ) { option ->
                BasicText(
                    if (list.isSelected(option.value)) "* ${option.label}" else option.label,
                    Modifier.optionListItem(list, option.value),
                )
            }
        }
        BasicText("Selected: ${value.joinToString()}")
    }
}

// endregion option-list-multiple
// region tree-basic
@Composable
fun DataTreeBasic() {
    val items = listOf(
        TreeItemData(
            "src", "src",
            children = listOf(
                TreeItemData("app", "app", children = listOf(TreeItemData("main", "main.kt"), TreeItemData("util", "util.kt"))),
                TreeItemData("readme", "readme.md"),
            ),
        ),
        TreeItemData("docs", "docs", children = listOf(TreeItemData("guide", "guide.md"))),
        TreeItemData("license", "LICENSE"),
        TreeItemData("locked", "locked", disabled = true),
    )
    Tree(items) {
        TreeItems { state ->
            TreeItemLabel(Modifier.padding(start = (12 * (state.level - 1)).dp)) {
                Row {
                    TreeItemIndicator { BasicText(if (state.expanded) "v " else "> ") }
                    BasicText(state.label)
                }
            }
        }
    }
}
// endregion tree-basic

// region tree-controlled
@Composable
fun DataTreeControlled() {
    val items = listOf(
        TreeItemData("docs", "docs", children = listOf(TreeItemData("guide", "guide.md"), TreeItemData("faq", "faq.md"))),
        TreeItemData("license", "LICENSE"),
    )
    var expanded by remember { mutableStateOf(setOf("docs")) }
    var selected by remember { mutableStateOf<String?>(null) }
    var opened by remember { mutableStateOf("-") }
    Column {
        Tree(
            items = items,
            expanded = expanded,
            onExpandedChange = { next, _ -> expanded = next },
            value = Controlled(selected),
            onValueChange = { next, _ -> selected = next },
            activation = TreeActivation.Manual,
            onAction = { opened = it },
        ) {
            TreeItems { state ->
                TreeItemLabel { BasicText((if (state.selected) "* " else "") + state.label) }
            }
        }
        BasicText("Expanded: ${expanded.joinToString()}")
        BasicText("Selected: ${selected.orEmpty()}")
        BasicText("Opened: $opened")
    }
}
// endregion tree-controlled

// region tree-checkable
@Composable
fun DataTreeCheckable() {
    val items = listOf(
        TreeItemData(
            "fruit", "Fruit",
            children = listOf(TreeItemData("apple", "Apple"), TreeItemData("pear", "Pear")),
        ),
        TreeItemData("bread", "Bread"),
    )
    var checked by remember { mutableStateOf(setOf<String>()) }
    Column {
        Tree(
            items = items,
            defaultExpanded = setOf("fruit"),
            checkable = true,
            checkStrategy = TreeCheckStrategy.Leaf,
            checked = checked,
            onCheckedChange = { next, _ -> checked = next },
        ) {
            TreeItems { state ->
                TreeItemLabel {
                    Row {
                        TreeItemCheckbox {
                            BasicText(
                                when (state.checked) {
                                    TreeCheckedState.Checked -> "[x] "
                                    TreeCheckedState.Indeterminate -> "[-] "
                                    TreeCheckedState.Unchecked -> "[ ] "
                                },
                            )
                        }
                        BasicText(state.label)
                    }
                }
            }
        }
        BasicText("Checked: ${checked.joinToString()}")
    }
}
// endregion tree-checkable

// region tree-multiple
@Composable
fun DataTreeMultiple() {
    var selected by remember { mutableStateOf(setOf<String>()) }
    Column {
        MultiTree(
            items = listOf("a", "b", "c", "d").map { TreeItemData(it, it.uppercase()) },
            onValueChange = { next, _ -> selected = next },
        ) {
            TreeItems { state ->
                TreeItemLabel { BasicText((if (state.selected) "* " else "  ") + state.label) }
            }
        }
        BasicText("Selected: ${selected.joinToString()}")
    }
}
// endregion tree-multiple

// region tree-paths
@Composable
fun DataTreePaths() {
    val items = treeFromPaths(listOf("src/main.kt", "src/util/strings.kt", "README.md"))
    Tree(items) {
        TreeItems { state ->
            TreeItemLabel { BasicText((if (state.branch) "[dir] " else "") + state.label) }
        }
    }
}
// endregion tree-paths

// region tree-controller
@Composable
fun DataTreeController() {
    val controller = rememberTreeController()
    val items = listOf(
        TreeItemData("src", "src", children = listOf(TreeItemData("app", "app", children = listOf(TreeItemData("main", "main.kt"))))),
        TreeItemData("docs", "docs", children = listOf(TreeItemData("guide", "guide.md"))),
    )
    Column {
        Row {
            Button(onClick = { controller.target?.expandAll() }) { BasicText("Expand all ") }
            Button(onClick = { controller.target?.collapseAll() }) { BasicText("Collapse all ") }
            Button(onClick = { controller.target?.reveal("main") }) { BasicText("Reveal main.kt") }
        }
        Tree(items, controller = controller) {
            TreeItems { state -> TreeItemLabel { BasicText(state.label) } }
        }
    }
}
// endregion tree-controller

// region resizable-basic
@Composable
fun DataResizableBasic() {
    var layout by remember { mutableStateOf("-") }
    Column {
        Resizable(
            Modifier.size(300.dp, 40.dp),
            onLayoutChange = { next, details ->
                layout = next.joinToString("/") { it.roundToInt().toString() } + " (${details.reason})"
            },
        ) {
            ResizablePanel(defaultSize = UiSize.Fraction(0.3), minSize = UiSize.Fraction(0.1)) {
                BasicText("Sidebar")
            }
            ResizableHandle(Modifier.width(6.dp).fillMaxHeight().background(Color.Gray), label = "Resize sidebar")
            ResizablePanel(minSize = UiSize.Fraction(0.1)) { BasicText("Content") }
        }
        BasicText("Layout: $layout")
    }
}
// endregion resizable-basic

// region resizable-collapsible
@Composable
fun DataResizableCollapsible() {
    Resizable(Modifier.size(300.dp, 40.dp)) {
        ResizablePanel(
            id = "nav",
            defaultSize = UiSize.Fraction(0.3),
            minSize = UiSize.Fraction(0.15),
            collapsible = true,
        ) { state ->
            BasicText(if (state.collapsed) "Nav (collapsed)" else "Nav ${state.size.roundToInt()}%")
        }
        ResizableHandle(Modifier.width(6.dp).fillMaxHeight().background(Color.Gray), label = "Resize navigation")
        ResizablePanel(id = "main") { BasicText("Main") }
    }
}
// endregion resizable-collapsible

// region resizable-controlled
@Composable
fun DataResizableControlled() {
    var layout by remember { mutableStateOf(listOf(25.0, 75.0)) }
    val controller = rememberResizableController()
    Column {
        Row {
            Button(onClick = { controller.target?.resize("top", UiSize.Fraction(0.5)) }) { BasicText("Half ") }
            Button(onClick = { layout = listOf(25.0, 75.0) }) { BasicText("Reset") }
        }
        Resizable(
            Modifier.size(100.dp, 120.dp),
            orientation = Orientation.Vertical,
            layout = layout,
            onLayoutChange = { next, _ -> layout = next },
            controller = controller,
        ) {
            ResizablePanel(id = "top") { BasicText("Top") }
            ResizableHandle(Modifier.height(6.dp).fillMaxWidth().background(Color.Gray), label = "Resize top")
            ResizablePanel(id = "bottom") { BasicText("Bottom") }
        }
        BasicText("Layout: ${layout.joinToString { it.roundToInt().toString() }}")
    }
}
// endregion resizable-controlled

// region resizable-width
@Composable
fun DataResizableWidth() {
    var sidebar by remember { mutableStateOf(80.dp) }
    Column {
        Resizable(Modifier.size(300.dp, 40.dp), keyStep = UiSize.Dp(16.dp)) {
            ResizablePanel(
                minSize = UiSize.Dp(64.dp),
                maxSize = UiSize.Dp(200.dp),
                size = sidebar,
                onSizeChange = { width, _ -> sidebar = width },
            ) { BasicText("Sidebar") }
            ResizableHandle(Modifier.width(6.dp).fillMaxHeight().background(Color.Gray), label = "Resize sidebar")
            ResizablePanel { BasicText("Content") }
        }
        BasicText("Sidebar: ${sidebar.value.roundToInt()} dp")
    }
}
// endregion resizable-width

// region resizable-auto-save
@Composable
fun DataResizableAutoSave(storage: ResizableStorage) {
    Resizable(Modifier.size(300.dp, 40.dp), autoSaveId = "workspace", storage = storage) {
        ResizablePanel(defaultSize = UiSize.Fraction(0.5)) { state -> BasicText("Left ${state.size.roundToInt()}%") }
        ResizableHandle(Modifier.width(6.dp).fillMaxHeight().background(Color.Gray), label = "Resize")
        ResizablePanel { BasicText("Right") }
    }
}
// endregion resizable-auto-save

// region waterfall-basic
@Composable
fun DataWaterfallBasic() {
    val trace = listOf(
        WaterfallItem(
            "req", "request", 0.0, 1000.0,
            children = listOf(
                WaterfallItem("dns", "dns lookup", 0.0, 100.0),
                WaterfallItem("conn", "connect", 100.0, 200.0, children = listOf(WaterfallItem("tls", "tls", 150.0, 100.0))),
                WaterfallItem("resp", "response", 300.0, 600.0),
            ),
        ),
        WaterfallItem("late", "late work", 950.0, 250.0),
    )
    var selected by remember { mutableStateOf<String?>(null) }
    Column {
        Waterfall(trace, onValueChange = { next, _ -> selected = next }) {
            WaterfallHeaderRow {
                WaterfallColumnHeader(Modifier.width(120.dp)) { BasicText("Span") }
                WaterfallAxis(Modifier.width(200.dp)) { ticks ->
                    Row { ticks.forEach { BasicText("${it.label} ") } }
                }
            }
            WaterfallRows { row ->
                WaterfallRowHeader(Modifier.width(120.dp)) {
                    Row {
                        Spacer(Modifier.width((10 * (row.level - 1)).dp))
                        WaterfallIndicator { BasicText(if (!row.branch) "  " else if (row.expanded) "v " else "> ") }
                        BasicText(row.label)
                    }
                }
                WaterfallBar(Modifier.width(200.dp)) { bar ->
                    Box(Modifier.waterfallSpan(bar.bar.start, bar.bar.size).height(6.dp).background(Color.Blue))
                }
            }
        }
        BasicText("Selected: ${selected ?: "-"}")
    }
}
// endregion waterfall-basic

// region waterfall-controlled
@Composable
fun DataWaterfallControlled() {
    val trace = listOf(
        WaterfallItem(
            "req", "request", 0.0, 1000.0,
            children = listOf(
                WaterfallItem("dns", "dns lookup", 0.0, 100.0),
                WaterfallItem("conn", "connect", 100.0, 200.0, children = listOf(WaterfallItem("tls", "tls", 150.0, 100.0))),
            ),
        ),
    )
    val controller = rememberWaterfallController()
    var expanded by remember { mutableStateOf(setOf("req")) }
    var selected by remember { mutableStateOf<String?>("dns") }
    Column {
        Row {
            Button(onClick = { controller.target?.expandAll() }) { BasicText("Expand all ") }
            Button(onClick = { controller.target?.collapseAll() }) { BasicText("Collapse all ") }
        }
        Waterfall(
            items = trace,
            range = WaterfallRange(0.0, 600.0),
            value = Controlled(selected),
            onValueChange = { next, _ -> selected = next },
            expanded = expanded,
            onExpandedChange = { next, _ -> expanded = next },
            format = { ms -> "${ms.roundToInt()}ms" },
            getBarLabel = { item, start, duration -> "${item.label}: ${start.roundToInt()}ms for ${duration.roundToInt()}ms" },
            cells = 2,
            controller = controller,
        ) { state ->
            WaterfallRows { row ->
                WaterfallRowHeader(Modifier.width(110.dp)) { BasicText(row.label + if (row.selected) " (selected)" else "") }
                WaterfallCell(Modifier.width(20.dp)) { BasicText("${row.level}") }
                WaterfallBar(Modifier.width(200.dp)) { bar ->
                    Box(Modifier.waterfallSpan(bar.bar.start, bar.bar.size).height(6.dp).background(Color.Green))
                }
            }
            BasicText("Window: ${state.range.start.roundToInt()}..${state.range.end.roundToInt()}ms")
        }
    }
}
// endregion waterfall-controlled

// region navigation-menu-basic
@Composable
fun DataNavigationMenuBasic() {
    var clicked by remember { mutableStateOf("-") }
    NavigationMenu { state ->
        Column {
            NavigationMenuList {
                Row {
                    NavigationMenuItem("products") {
                        Column {
                            NavigationMenuTrigger { BasicText("Products  ") }
                            NavigationMenuContent {
                                Column {
                                    NavigationMenuLink(onClick = { clicked = "Analytics" }) { BasicText("Analytics") }
                                    NavigationMenuLink(onClick = { clicked = "Reports" }) { BasicText("Reports") }
                                }
                            }
                        }
                    }
                    NavigationMenuItem("docs") {
                        Column {
                            NavigationMenuTrigger { BasicText("Docs  ") }
                            NavigationMenuContent {
                                NavigationMenuLink(onClick = { clicked = "Guides" }) { BasicText("Guides") }
                            }
                        }
                    }
                    NavigationMenuItem("blog") {
                        NavigationMenuLink(onClick = { clicked = "Blog" }, current = true) { BasicText("Blog") }
                    }
                }
            }
            BasicText("Open: ${state.value ?: "none"}")
            BasicText("Clicked: $clicked")
        }
    }
}
// endregion navigation-menu-basic

// region navigation-menu-hover
@Composable
fun DataNavigationMenuHover() {
    var log by remember { mutableStateOf("-") }
    NavigationMenu(
        delay = 100.milliseconds,
        closeDelay = 300.milliseconds,
        onValueChange = { next, details -> log = "${next ?: "closed"} (${details.reason})" },
    ) {
        Column {
            NavigationMenuList {
                NavigationMenuItem("docs") {
                    Column {
                        NavigationMenuTrigger { BasicText("Docs") }
                        NavigationMenuContent { BasicText("Panel") }
                    }
                }
            }
            BasicText("Last change: $log")
        }
    }
}
// endregion navigation-menu-hover

// region navigation-menu-controlled
@Composable
fun DataNavigationMenuControlled() {
    val controller = rememberNavigationMenuController()
    var open by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("-") }
    Column {
        Row {
            Button(onClick = { controller.target?.setValue("docs") }) { BasicText("Open docs ") }
            Button(onClick = { controller.target?.close() }) { BasicText("Close") }
        }
        NavigationMenu(
            value = Controlled(open),
            onValueChange = { next, details ->
                open = next
                reason = details.reason.name
            },
            orientation = Orientation.Vertical,
            openOnHover = false,
            closeOnSelect = false,
            controller = controller,
        ) {
            NavigationMenuList {
                Column {
                    NavigationMenuItem("products") {
                        Column {
                            NavigationMenuTrigger { BasicText("Products") }
                            NavigationMenuContent {
                                NavigationMenuLink(onClick = {}) { BasicText("Analytics") }
                            }
                        }
                    }
                    NavigationMenuItem("docs") {
                        Column {
                            NavigationMenuTrigger { BasicText("Docs") }
                            NavigationMenuContent {
                                NavigationMenuLink(onClick = {}) { BasicText("Guides") }
                            }
                        }
                    }
                    NavigationMenuItem("pricing") {
                        NavigationMenuTrigger(disabled = true) { BasicText("Pricing") }
                    }
                }
            }
        }
        BasicText("Open: ${open ?: "none"} ($reason)")
    }
}
// endregion navigation-menu-controlled

// region calendar-parts
/** One line for any selection shape (used by the examples to print the value). */
fun DateSelection.describe(): String = when (this) {
    DateSelection.Empty -> "none"
    is DateSelection.Single -> date.toString()
    is DateSelection.Multiple -> dates.joinToString()
    is DateSelection.Span -> "${range.start} to ${range.end}"
}

/** The usual structure: previous, heading, next, then one `CalendarMonth` block per shown month. */
@Composable
fun CalendarScope.DataCalendarParts(months: Int = 1) {
    Row {
        CalendarPrevious { BasicText("< ") }
        CalendarHeading { heading -> BasicText(heading.label) }
        CalendarNext { BasicText(" >") }
    }
    Row {
        repeat(months) { offset ->
            CalendarMonth(offset = offset, cellModifier = Modifier.size(28.dp)) { day ->
                BasicText(if (day.selected) "[${day.label}]" else day.label)
            }
        }
    }
}
// endregion calendar-parts

// region calendar-basic
@Composable
fun DataCalendarBasic() {
    Calendar(
        defaultMonth = IsoDate(2026, 11, 1),
        today = IsoDate(2026, 11, 7), // fixed for the example; without it, the clock's date
    ) { info ->
        Column {
            DataCalendarParts()
            BasicText("Selected: ${info.selection.describe()}")
        }
    }
}
// endregion calendar-basic

// region calendar-multiple
@Composable
fun DataCalendarMultiple() {
    Calendar(
        mode = CalendarMode.Multiple,
        defaultMonth = IsoDate(2026, 11, 1),
        today = IsoDate(2026, 11, 7),
        min = IsoDate(2026, 11, 3),
        unavailable = DateMatcher.Weekdays(setOf(0, 6)), // weekends are visible but cannot be picked
        deselectable = true,
    ) { info ->
        Column {
            DataCalendarParts()
            BasicText("Selected: ${info.selection.describe()}")
        }
    }
}
// endregion calendar-multiple

// region calendar-range
@Composable
fun DataCalendarRange() {
    var anchor by remember { mutableStateOf("-") }
    Calendar(
        mode = CalendarMode.Range,
        defaultMonth = IsoDate(2026, 11, 1),
        today = IsoDate(2026, 11, 7),
        minDays = 3,
        maxDays = 5,
        onAnchorChange = { date, details -> anchor = "${date ?: "none"} (${details.reason})" },
    ) { info ->
        Column {
            DataCalendarParts()
            BasicText("Range: ${info.selection.describe()}")
            BasicText("Anchor: $anchor")
        }
    }
}
// endregion calendar-range

// region calendar-locale
@Composable
fun DataCalendarLocale() {
    val german = DateNames(
        months = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"),
        monthsShort = listOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"),
        weekdays = listOf("Sonntag", "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag"),
        weekdaysShort = listOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa"),
        weekdaysNarrow = listOf("S", "M", "D", "M", "D", "F", "S"),
    )
    Calendar(
        defaultMonth = IsoDate(2026, 11, 1),
        today = IsoDate(2026, 11, 7),
        locale = "de-DE", // first weekday: Monday
        names = german,
        weekdayFormat = WeekdayFormat.TwoLetter,
        months = 2,
        pageBy = PageBy.Page,
    ) {
        DataCalendarParts(months = 2)
    }
}
// endregion calendar-locale

// region calendar-words
private val dataGermanNames = DateNames(
    months = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"),
    monthsShort = listOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"),
    weekdays = listOf("Sonntag", "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag"),
    weekdaysShort = listOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa"),
    weekdaysNarrow = listOf("S", "M", "D", "M", "D", "F", "S"),
)

// One instance for the app: the words a screen reader hears that are not your own text.
private val dataGermanWords = ScreenReaderStrings(
    calendarDay = { date, names -> "${names.weekdays[date.weekday]}, ${date.day}. ${names.months[date.month - 1]} ${date.year}" },
    today = "Heute",
)

@Composable
fun DataCalendarWords() {
    CompositionLocalProvider(LocalScreenReaderStrings provides dataGermanWords) {
        Calendar(defaultMonth = IsoDate(2026, 11, 1), today = IsoDate(2026, 11, 7), locale = "de-DE", names = dataGermanNames) {
            DataCalendarParts()
        }
    }
}
// endregion calendar-words

// region calendar-press
@Composable
fun DataCalendarPress(open: (IsoDate) -> Unit) {
    Calendar(defaultMonth = IsoDate(2026, 11, 1), today = IsoDate(2026, 11, 7)) {
        CalendarGrid {
            CalendarWeeks { cell ->
                // Every press is heard, also on the selected day, which changes no value.
                CalendarDay(cell.date, Modifier.size(28.dp), onPress = { open(cell.date) }) { BasicText(it.label) }
            }
        }
    }
}
// endregion calendar-press

// region calendar-controlled
@Composable
fun DataCalendarControlled() {
    var value by remember { mutableStateOf<DateSelection>(DateSelection.Single(IsoDate(2026, 11, 12))) }
    var reason by remember { mutableStateOf("-") }
    var month by remember { mutableStateOf(IsoDate(2026, 11, 1)) }
    val controller = rememberCalendarController()
    Column {
        Row {
            Button(onClick = { controller.target?.setValue(DateSelection.Single(IsoDate(2026, 12, 25))) }) { BasicText("Christmas ") }
            Button(onClick = { controller.target?.setMonth(IsoDate(2027, 1, 1)) }) { BasicText("January ") }
        }
        Calendar(
            value = value,
            onValueChange = { next, details ->
                value = next
                reason = details.reason.name
            },
            month = month,
            onMonthChange = { next, _ -> month = next },
            controller = controller,
            today = IsoDate(2026, 11, 7),
        ) {
            Column {
                CalendarMonthSelect { select ->
                    Button(onClick = { val _ = select.select(6) }) { BasicText("Month: ${select.options.first { it.selected }.label} ") }
                }
                DataCalendarParts()
            }
        }
        BasicText("Value: ${value.describe()} via $reason")
    }
}
// endregion calendar-controlled

// region date-input-basic
@Composable
fun DataDateInputBasic() {
    var reported by remember { mutableStateOf("-") }
    Column {
        DateInput(
            today = IsoDate(2026, 6, 15), // seeds a stepped empty segment; the clock's date without it
            onValueChange = { value, details -> reported = "${value ?: "incomplete"} (${details.reason})" },
        ) { info ->
            Column {
                DateInputSegments()
                BasicText("Value: ${info.value ?: "-"}")
            }
        }
        BasicText("Reported: $reported")
    }
}
// endregion date-input-basic

// region date-input-locale
@Composable
fun DataDateInputLocale() {
    DateTimeInput(
        locale = "de-DE", // day.month.year order
        granularity = DateGranularity.Minute,
        hourCycle = HourCycle.H12,
        min = DateTimeValue(IsoDate(2026, 1, 1)),
        max = DateTimeValue(IsoDate(2026, 12, 31), 23, 59),
        unavailable = DateMatcher.Weekdays(setOf(0)),
        defaultValue = DateTimeValue(IsoDate(2026, 6, 15), 14, 30),
    ) { info ->
        Column {
            DateInputSegments()
            BasicText(if (info.invalid) "Invalid" else "Value: ${info.dateTime?.format(DateGranularity.Minute)}")
        }
    }
}
// endregion date-input-locale

// region date-input-controller
@Composable
fun DataDateInputController() {
    val controller = rememberDateInputController()
    var value by remember { mutableStateOf<IsoDate?>(IsoDate(2026, 6, 15)) }
    Column {
        Row {
            Button(onClick = { controller.target?.setValue(IsoDate(2027, 1, 31)) }) { BasicText("Set ") }
            Button(onClick = { controller.target?.paste("12/25/2027") }) { BasicText("Paste ") }
            Button(onClick = { controller.target?.clear() }) { BasicText("Clear ") }
            Button(onClick = { controller.target?.focus(DateSegmentType.Year) }) { BasicText("Focus year") }
        }
        DateInput(
            value = Controlled(value),
            onValueChange = { next, _ -> value = next },
            controller = controller,
        ) { info ->
            DateInputSegments()
        }
        BasicText("Value: ${value ?: "-"}")
    }
}
// endregion date-input-controller

// region time-input-basic
@Composable
fun DataTimeInputBasic() {
    var reported by remember { mutableStateOf("-") }
    Column {
        TimeInput(onValueChange = { value, details -> reported = "${value ?: "incomplete"} (${details.reason})" }) { info ->
            Column {
                TimeInputSegments()
                BasicText("Value: ${info.value ?: "-"}")
            }
        }
        BasicText("Reported: $reported")
    }
}
// endregion time-input-basic

// region time-input-options
@Composable
fun DataTimeInputOptions() {
    TimeInput(
        defaultValue = "14:05:09",
        granularity = TimeGranularity.Second,
        hourCycle = HourCycle.H12, // shown with AM/PM, the value stays 24-hour
        min = "09:00",
        max = "17:00",
    ) { info ->
        Column {
            TimeInputSegments()
            BasicText(if (info.invalid) "Outside 09:00-17:00" else "Value: ${info.value}")
        }
    }
}
// endregion time-input-options

// region time-input-controller
@Composable
fun DataTimeInputController() {
    val controller = rememberTimeInputController()
    var value by remember { mutableStateOf<String?>(null) }
    Column {
        Row {
            Button(onClick = { controller.target?.setValue("08:15") }) { BasicText("Morning ") }
            Button(onClick = { controller.target?.clear() }) { BasicText("Clear ") }
            Button(onClick = { controller.target?.focus(DateSegmentType.Minute) }) { BasicText("Focus minutes") }
        }
        TimeInput(
            value = Controlled(value),
            onValueChange = { next, _ -> value = next },
            controller = controller,
        ) { info ->
            TimeInputSegments()
        }
        BasicText("Value: ${value ?: "-"}")
    }
}
// endregion time-input-controller

// region date-picker-basic
@Composable
fun DataDatePickerBasic() {
    DatePicker(
        defaultMonth = IsoDate(2026, 11, 1),
        today = IsoDate(2026, 11, 7),
    ) { info ->
        Column {
            Row {
                DatePickerInput { DateInputSegments() }
                DatePickerTrigger { BasicText(" [calendar] ") }
                DatePickerClear { BasicText("x") }
            }
            DatePickerHint { hint -> BasicText("Format ${hint.placeholder}, for example ${hint.example}") }
            DatePickerContent { DataCalendarParts() }
            BasicText("Value: ${info.selection.describe()}")
        }
    }
}
// endregion date-picker-basic

// region date-picker-range
@Composable
fun DataDatePickerRange() {
    var open by remember { mutableStateOf(false) }
    var why by remember { mutableStateOf("-") }
    DateRangePicker(
        today = IsoDate(2026, 11, 7),
        defaultMonth = IsoDate(2026, 11, 1),
        locale = "en-GB", // day/month/year, weeks start on Monday
        open = open,
        onOpenChange = { next, details ->
            open = next
            why = details.reason.name
        },
    ) { info ->
        Column {
            Row {
                DatePickerInput { DateInputSegments() }
                BasicText(" - ")
                DatePickerInput(end = true) { DateInputSegments() }
                DatePickerTrigger { BasicText(" [calendar] ") }
            }
            DatePickerPreset(DateSelection.Span(DateRange(IsoDate(2026, 11, 2), IsoDate(2026, 11, 8)))) { preset ->
                BasicText(if (preset.selected) "[This week]" else "This week")
            }
            DatePickerContent { DataCalendarParts() }
            BasicText("Value: ${info.selection.describe()}")
            BasicText("Open: $open ($why)")
        }
    }
}
// endregion date-picker-range

// region date-picker-controller
@Composable
fun DataDatePickerController() {
    val controller = rememberDatePickerController()
    var value by remember { mutableStateOf<IsoDate?>(null) }
    Column {
        Row {
            Button(onClick = { controller.target?.open() }) { BasicText("Open ") }
            Button(onClick = { controller.target?.setValue(DateSelection.Single(IsoDate(2026, 12, 24))) }) { BasicText("Christmas Eve ") }
            Button(onClick = { controller.target?.clear() }) { BasicText("Clear") }
        }
        DatePicker(
            value = Controlled(value),
            onValueChange = { next, _ -> value = next },
            closeOnSelect = false,
            min = IsoDate(2026, 11, 5),
            max = IsoDate(2026, 12, 31),
            today = IsoDate(2026, 11, 7),
            controller = controller,
        ) { info ->
            Column {
                DatePickerTrigger { BasicText("Pick") }
                DatePickerContent { DataCalendarParts() }
                BasicText("Open: ${info.open}, value: ${value ?: "none"}")
            }
        }
    }
}
// endregion date-picker-controller

// region color-picker-paint
/** Converts a picker color to a Compose color (the picker's own color type lives in `:ui-sdk-core`). */
fun CoreColor.toCompose(): ComposeColor {
    val rgb = convertColor(this, ColorSpace.Srgb)
    return ComposeColor(
        rgb[0].toFloat().coerceIn(0f, 1f),
        rgb[1].toFloat().coerceIn(0f, 1f),
        rgb[2].toFloat().coerceIn(0f, 1f),
        alpha.toFloat().coerceIn(0f, 1f),
    )
}
// endregion color-picker-paint

// region color-picker-basic
@Composable
fun DataColorPickerBasic() {
    var changed by remember { mutableStateOf("-") }
    var committed by remember { mutableStateOf("-") }
    ColorPicker(
        defaultValue = "#ff0000",
        label = "Fill color",
        onValueChange = { value, details -> changed = "$value (${details.reason})" }, // every drag step and key press
        onValueCommit = { value, details -> committed = "$value (${details.reason})" },
    ) { info ->
        Column {
            ColorPickerArea(modifier = Modifier.size(160.dp, 80.dp)) { area ->
                ColorPickerAreaCanvas(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().background(area.colorAt(1.0, 0.0).toCompose())) // the pure hue
                }
                ColorPickerAreaThumb(Modifier.size(12.dp).background(ComposeColor.White))
            }
            ColorPickerSlider(modifier = Modifier.size(160.dp, 16.dp)) { // hue by default
                ColorPickerSliderThumb(Modifier.size(12.dp).background(ComposeColor.White))
            }
            ColorPickerSlider(channel = ColorChannel.Alpha, modifier = Modifier.size(160.dp, 16.dp)) {
                ColorPickerSliderThumb(Modifier.size(12.dp).background(ComposeColor.White))
            }
            Row {
                ColorPickerSwatch(Modifier.size(20.dp)) { swatch ->
                    Box(Modifier.fillMaxSize().background(swatch.info.color.toCompose()))
                }
                ColorPickerInput(Modifier.width(90.dp), label = "Color")
                ColorPickerChannelInput(modifier = Modifier.width(40.dp)) // the first channel of the space: hue
            }
            BasicText("Value: ${info.value}")
            BasicText("Changed: $changed")
            BasicText("Committed: $committed") // once when an interaction ends
        }
    }
}
// endregion color-picker-basic

// region color-picker-controlled
@Composable
fun DataColorPickerControlled() {
    var value by remember { mutableStateOf("#336699") }
    var reason by remember { mutableStateOf("-") }
    val controller = rememberColorPickerController()
    Column {
        Button(onClick = { controller.target?.setValue("teal") }) { BasicText("Teal") }
        ColorPicker(
            value = value,
            onValueChange = { next, details ->
                value = next
                reason = details.reason.name
            },
            space = ColorSpace.Hsl,
            format = ColorFormat.Hex, // an HSL space writes hsl() without it
            controller = controller,
            onRequestEyedropper = { CoreColor.rgb(0, 0, 255) }, // the host samples the screen; here it always answers blue
        ) {
            Column {
                ColorPickerSlider(modifier = Modifier.size(160.dp, 16.dp)) {
                    ColorPickerSliderThumb(Modifier.size(12.dp).background(ComposeColor.White))
                }
                ColorPickerSwatches(label = "Presets") {
                    Row {
                        ColorPickerSwatchItem("#ff0000") { item -> BasicText(if (item.selected) "[red] " else "red ") }
                        ColorPickerSwatchItem("rgb(0 255 0)") { item -> BasicText(if (item.selected) "[green] " else "green ") }
                    }
                }
                ColorPickerEyeDropper { dropper -> BasicText(if (dropper.supported) "Pick from screen" else "No eye dropper") }
            }
        }
        BasicText("Value: $value via $reason")
    }
}
// endregion color-picker-controlled

// region color-picker-oklch
@Composable
fun DataColorPickerOklch() {
    ColorPicker(
        defaultValue = "oklch(0.7 0.1 150)",
        space = ColorSpace.Oklch, // chroma/lightness area, hue slider; the value is written as oklch(...)
        gamut = Gamut.Srgb,
    ) { info ->
        Column {
            ColorPickerArea(modifier = Modifier.size(160.dp, 80.dp)) {
                ColorPickerAreaThumb(Modifier.size(12.dp).background(ComposeColor.White))
            }
            ColorPickerSlider(modifier = Modifier.size(160.dp, 16.dp)) {
                ColorPickerSliderThumb(Modifier.size(12.dp).background(ComposeColor.White))
            }
            BasicText("Value: ${info.value}")
            BasicText("Out of gamut: ${info.outOfGamut}")
        }
    }
}
// endregion color-picker-oklch

// region image-cropper-basic
@Composable
fun DataImageCropperBasic() {
    var committed by remember { mutableStateOf("-") }
    ImageCropper(
        imageSize = ImageSize(400, 200), // the host decoded the image; common Compose has no image decoding
        onCropCommit = { crop, details -> committed = "${crop.x.roundToInt()},${crop.y.roundToInt()} (${details.reason})" },
    ) { state ->
        Column {
            ImageCropperViewport(Modifier.size(400.dp, 200.dp)) {
                ImageCropperImage { Box(Modifier.fillMaxSize().background(ComposeColor.Gray)) } // draw your decoded image here
                ImageCropperSelection {
                    ImageCropperGrid()
                    HandlePosition.entries.forEach { ImageCropperHandle(it, Modifier.size(10.dp).background(ComposeColor.White)) }
                }
            }
            Row {
                ImageCropperZoom(Modifier.size(120.dp, 16.dp).background(ComposeColor.LightGray))
                ImageCropperRotate { BasicText("Rotate ") }
                ImageCropperFlip(direction = FlipDirection.Horizontal) { BasicText("Flip") }
            }
            state.crop?.let { crop ->
                BasicText("Crop ${crop.x.roundToInt()},${crop.y.roundToInt()} ${crop.width.roundToInt()}x${crop.height.roundToInt()} rotation ${crop.rotation} flipX ${crop.flipX}")
            }
            BasicText("Committed: $committed")
        }
    }
}
// endregion image-cropper-basic

// region image-cropper-frame
@Composable
fun DataImageCropperAvatar() {
    val controller = rememberImageCropperController()
    ImageCropper(
        imageSize = ImageSize(400, 200),
        mode = ImageCropperMode.Frame, // the selection is fixed; dragging pans the image, zoom scales it
        aspectRatio = 1.0,
        shape = ImageCropperShape.Circle,
        maxZoom = 4.0,
        controller = controller,
    ) { state ->
        Column {
            ImageCropperViewport(Modifier.size(120.dp, 120.dp)) {
                ImageCropperImage { Box(Modifier.fillMaxSize().background(ComposeColor.Gray)) }
                ImageCropperSelection(label = "Avatar crop")
            }
            Row {
                Button(onClick = { controller.target?.setZoom(2.0) }) { BasicText("Zoom 2x ") }
                Button(onClick = { controller.target?.setZoom(1.0) }) { BasicText("Zoom 1x") }
            }
            state.crop?.let { BasicText("Crop width ${it.width.roundToInt()}, zoom ${(state.zoom * 10).roundToInt() / 10.0}") }
        }
    }
}
// endregion image-cropper-frame

// region image-cropper-controlled
@Composable
fun DataImageCropperControlled() {
    val controller = rememberImageCropperController()
    var crop by remember { mutableStateOf<ImageCrop?>(ImageCrop(40.0, 20.0, 160.0, 100.0)) }
    var reason by remember { mutableStateOf("-") }
    ImageCropper(
        imageSize = ImageSize(400, 200),
        crop = crop,
        onCropChange = { next, details ->
            crop = next
            reason = details.reason.name
        },
        minWidth = 50.0,
        minHeight = 50.0,
        controller = controller,
    ) {
        Column {
            ImageCropperViewport(Modifier.size(400.dp, 200.dp)) {
                ImageCropperImage { Box(Modifier.fillMaxSize().background(ComposeColor.Gray)) }
                ImageCropperSelection {
                    ImageCropperHandle(HandlePosition.SE, Modifier.size(10.dp).background(ComposeColor.White))
                }
            }
            Row {
                Button(onClick = { controller.target?.setCrop(ImageCrop(0.0, 0.0, 200.0, 100.0)) }) { BasicText("Top left ") }
                Button(onClick = { controller.target?.rotate(-1) }) { BasicText("Rotate left") }
            }
            crop?.let { BasicText("Crop ${it.x.roundToInt()},${it.y.roundToInt()} ${it.width.roundToInt()}x${it.height.roundToInt()} rotation ${it.rotation} via $reason") }
        }
    }
}
// endregion image-cropper-controlled

// region image-cropper-ratio
@Composable
fun DataImageCropperRatio() {
    var ratio by remember { mutableStateOf<Double?>(null) }
    var last by remember { mutableStateOf("-") }
    ImageCropper(
        imageSize = ImageSize(400, 200),
        aspectRatio = ratio, // null: free; changing it refits the crop about its middle
        onCropChange = { crop, details -> last = "${crop.width.roundToInt()}x${crop.height.roundToInt()} (${details.reason})" },
    ) {
        Column {
            ImageCropperViewport(Modifier.size(400.dp, 200.dp)) {
                ImageCropperImage { Box(Modifier.fillMaxSize().background(ComposeColor.Gray)) }
                ImageCropperSelection {
                    HandlePosition.entries.forEach { ImageCropperHandle(it, Modifier.size(10.dp).background(ComposeColor.White)) }
                }
            }
            Row {
                Button(onClick = { ratio = 1.0 }) { BasicText("Square ") }
                Button(onClick = { ratio = 16.0 / 9.0 }) { BasicText("16:9 ") }
                Button(onClick = { ratio = null }) { BasicText("Free") }
            }
            BasicText("Last change: $last")
        }
    }
}
// endregion image-cropper-ratio

// region preferences-basic
@Composable
fun DataPreferencesBasic() {
    val storage = remember { InMemoryPreferenceStorage() }
    val view = remember { Preference(listOf("list", "grid"), "list", "view", storage = storage) }
    val density = remember { Preference(listOf("comfortable", "compact"), "comfortable", "density") }
    Preferences(listOf(density)) {
        Preferences(listOf(view)) { // nested preferences inherit the outer values
            Column {
                Row {
                    Button(onClick = { view.set("grid", PreferenceReason.Press) }) { BasicText("Grid ") }
                    Button(onClick = { view.set("list", PreferenceReason.Press) }) { BasicText("List ") }
                }
                BasicText("View: ${preferenceValue("view")}")
                BasicText("Density: ${preferenceValue("density")}")
                BasicText("Preferences: ${LocalPreferenceValues.current.all.keys.joinToString()}")
                BasicText("Saved: ${storage.read() ?: "nothing"}")
            }
        }
    }
}
// endregion preferences-basic

// region preferences-restore
@Composable
fun DataPreferencesRestore(storage: InMemoryPreferenceStorage) {
    var log by remember { mutableStateOf("-") }
    val view = remember {
        Preference(
            values = listOf("list", "grid"),
            defaultValue = "list",
            name = "view",
            storage = storage,
            onValueChange = { next, details ->
                log = "$next (${details.reason})"
                if (next == "forbidden") details.cancel()
            },
        )
    }
    Preferences(listOf(view)) {
        Column {
            BasicText("View: ${rememberPreference(view).value}")
            BasicText("Last change: $log")
            Button(onClick = { view.set("grid", PreferenceReason.Press) }) { BasicText("Grid") }
        }
    }
}
// endregion preferences-restore

// region preferences-color-scheme
@Composable
fun DataPreferencesColorScheme() {
    val saved = remember { mutableMapOf<String, String>() }
    val scheme = remember {
        ColorSchemePreference(
            storage = KeyValuePreferenceStorage("color-scheme", { saved[it] }, { key, value -> saved[key] = value }),
        )
    }
    var systemDark by remember { mutableStateOf(false) }
    FollowSystemColorScheme(scheme, isDark = systemDark) // feed the platform's dark mode into the preference
    Preferences(listOf(scheme)) {
        val state = rememberPreference(scheme)
        Column {
            Row {
                scheme.values.forEach { choice ->
                    Button(onClick = { scheme.set(choice, PreferenceReason.ItemPress) }) { BasicText("$choice ") }
                }
                Button(onClick = { systemDark = !systemDark }) { BasicText("Toggle OS") }
            }
            BasicText("Choice: ${state.value}, system: ${state.system?.id}, resolved: ${state.resolved?.id}")
            BasicText("Value: ${preferenceValue("color-scheme")}")
            BasicText("Stored: ${saved["color-scheme"] ?: "nothing"}")
        }
    }
}
// endregion preferences-color-scheme

@OptIn(ExperimentalTestApi::class)
class SnippetsDataTest {
    @Test
    fun imageCropperCrop() {
        val png = croppedAvatar(ImageBitmap(400, 300), ImageCrop(50.0, 0.0, 300.0, 300.0))
        assertEquals(listOf<Byte>(-119, 80, 78, 71), png.take(4))
    }

    // ---- Option list ----

    @Test
    fun dataOptionList() = runComposeUiTest {
        setContent { DataRoot { DataOptionList() } }
        waitForIdle()
        assertTrue(textExists("✓ Apple"), "defaultValue selects Apple")
        press(Key.Tab)
        press(Key.DirectionDown)
        assertEquals("Cherry", focusedNode()!!.allTexts().last(), "Down skips disabled Banana")
        press(Key.Spacebar)
        assertTrue(textExists("✓ Cherry") && textExists("Apple"))
    }

    @Test
    fun dataOptionListMultiple() = runComposeUiTest {
        setContent { DataRoot { DataOptionListMultiple() } }
        waitForIdle()
        assertTrue(textExists("Selected: apple"))
        press(Key.Tab)
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertTrue(textExists("Selected: apple, banana") || textExists("Selected: banana"))
        assertTrue(textExists("Fruit") && textExists("----"), "group header and separator render")
        clickText("Date")
        assertTrue(textExists("Selected: date"), "a plain click replaces the selection")
    }

    // ---- Tree ----

    @Test
    fun dataTreeBasic() = runComposeUiTest {
        setContent { DataRoot { DataTreeBasic() } }
        waitForIdle()
        assertFalse(textExists("app"), "collapsed branches are not composed")
        press(Key.Tab)
        assertEquals("src", focusedNode()!!.allTexts().last())
        press(Key.DirectionRight)
        assertTrue(textExists("app") && textExists("readme.md"), "Right expands")
        press(Key.DirectionRight)
        assertEquals("app", focusedNode()!!.allTexts().last(), "Right on an open branch enters its first child")
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        assertFalse(textExists("app"), "Left on the open branch collapses it")
        press(Key.MoveEnd)
        assertEquals("locked", focusedNode()!!.allTexts().last(), "disabled items stay focusable")
        press(Key.Enter)
        assertEquals(false, slots("tree-item-label").last().config.getOrNull(SemanticsProperties.Selected) ?: false, "but cannot be selected")
        clickText("docs")
        assertTrue(textExists("guide.md"), "pressing a branch expands it (expandOnPress)")
    }

    @Test
    fun dataTreeControlled() = runComposeUiTest {
        setContent { DataRoot { DataTreeControlled() } }
        waitForIdle()
        assertTrue(textExists("Expanded: docs") && textExists("guide.md"))
        press(Key.Tab)
        press(Key.DirectionDown)
        assertTrue(textExists("Selected: "), "manual activation: moving does not select")
        press(Key.Enter)
        assertTrue(textExists("Selected: guide") && textExists("Opened: guide"), "Enter selects and runs onAction")
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        assertTrue(textExists("Expanded: "), "Left to the parent, Left again collapses: the callback received []")
        assertFalse(textExists("guide.md"))
    }

    @Test
    fun dataTreeCheckable() = runComposeUiTest {
        setContent { DataRoot { DataTreeCheckable() } }
        waitForIdle()
        slotAt("tree-item-checkbox", 1).performClickIt()
        waitForIdle()
        assertTrue(textExists("Checked: apple"))
        assertTrue(textExists("[-] "), "the parent shows the indeterminate state")
        slotAt("tree-item-checkbox", 2).performClickIt()
        waitForIdle()
        assertTrue(textExists("Checked: apple, pear"))
        slotAt("tree-item-checkbox", 0).performClickIt()
        waitForIdle()
        assertTrue(textExists("Checked: "), "checking a checked parent clears its leaves")
        assertFalse(textExists("[-] "))
        press(Key.Tab)
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertTrue(textExists("Checked: apple"), "Space checks the focused item")
    }

    @Test
    fun dataTreeMultiple() = runComposeUiTest {
        setContent { DataRoot { DataTreeMultiple() } }
        waitForIdle()
        press(Key.Tab)
        press(Key.Spacebar)
        assertTrue(textExists("Selected: a"))
        press(Key.DirectionDown, shift = true)
        press(Key.DirectionDown, shift = true)
        assertTrue(textExists("Selected: a, b, c"), "Shift+Down extends")
        press(Key.A, ctrl = true)
        assertTrue(textExists("Selected: a, b, c, d"), "Ctrl+A selects all visible")
        clickText("* B")
        assertTrue(textExists("Selected: b"), "plain click replaces")
    }

    @Test
    fun dataTreePaths() = runComposeUiTest {
        setContent { DataRoot { DataTreePaths() } }
        waitForIdle()
        assertEquals(listOf("[dir] src", "README.md"), slots("tree-item-label").map { it.allTexts().last() }, "folders first, then files")
        press(Key.Tab)
        press(Key.DirectionRight)
        assertEquals(listOf("[dir] src", "[dir] util", "main.kt", "README.md"), slots("tree-item-label").map { it.allTexts().last() })
    }

    @Test
    fun dataTreeController() = runComposeUiTest {
        setContent { DataRoot { DataTreeController() } }
        waitForIdle()
        clickText("Expand all ")
        assertTrue(textExists("main.kt") && textExists("guide.md"))
        clickText("Collapse all ")
        assertFalse(textExists("main.kt") || textExists("guide.md"))
        clickText("Reveal main.kt")
        assertTrue(textExists("main.kt"), "reveal expands the ancestors")
        assertEquals("main.kt", focusedNode()!!.allTexts().last(), "and focuses the item")
    }

    // ---- Carousel ----

    @Test
    fun dataCarouselBasic() = runComposeUiTest {
        setContent { DataRoot { DataCarouselBasic() } }
        waitForIdle()
        assertTrue(textExists("Page 1 of 3"))
        clickText("Next ")
        assertTrue(textExists("Page 2 of 3"))
        clickText("Prev ")
        assertTrue(textExists("Page 1 of 3"))
        clickText("3 ")
        assertTrue(textExists("Page 3 of 3"), "an indicator shows its page")
        slot("carousel-viewport").requestFocus()
        press(Key.MoveHome)
        assertTrue(textExists("Page 1 of 3"), "Home in the viewport shows the first page")
        press(Key.DirectionRight)
        assertTrue(textExists("Page 2 of 3"), "Right shows the next page")
        press(Key.DirectionDown)
        assertTrue(textExists("Page 2 of 3"), "cross-axis arrows are ignored")
        assertEquals("1 of 3", slots("carousel-item")[0].description())
    }

    @Test
    fun dataCarouselControlled() = runComposeUiTest {
        setContent { DataRoot { DataCarouselControlled() } }
        waitForIdle()
        clickText("Prev ")
        assertTrue(textExists("Page 3 via PreviousPress"), "loop wraps to the last page")
        clickText("Next ")
        assertTrue(textExists("Page 1 via NextPress"))
        clickText("Jump to 3")
        waitForIdle()
        assertTrue(textExists("Page 3 via NextPress"), "a value set by the caller is not reported back")
    }

    @Test
    fun dataCarouselSlidesPerPage() = runComposeUiTest {
        setContent { DataRoot { DataCarouselSlidesPerPage() } }
        waitForIdle()
        assertTrue(textExists("Pages: 3, current 1"), "five slides, two per page")
        assertEquals(3, slots("carousel-indicator").size, "surplus indicators are not composed")
        slotAt("carousel-indicator", 1).performClickIt()
        waitForIdle()
        assertTrue(textExists("Pages: 3, current 2"), "an indicator shows its page")
        slotAt("carousel-indicator", 2).performClickIt()
        waitForIdle()
        assertTrue(textExists("Pages: 3, current 3"))
    }

    @Test
    fun dataCarouselAutoplay() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { DataRoot { DataCarouselAutoplay() } }
        mainClock.advanceTimeBy(100)
        assertTrue(textExists("Pause"), "playing")
        assertTrue(textExists("Page 1, stopped by: -"))
        mainClock.advanceTimeBy(2000)
        assertTrue(textExists("Page 2, stopped by: -"), "the interval moves to the next page")
        slot("carousel-viewport").requestFocus()
        mainClock.advanceTimeBy(100)
        assertTrue(textExists("Play") && textExists("Page 2, stopped by: FocusIn"), "focus entering stops rotation")
        mainClock.advanceTimeBy(10_000)
        assertTrue(textExists("Page 2, stopped by: FocusIn"))
    }

    @Test
    fun dataCarouselController() = runComposeUiTest {
        setContent { DataRoot { DataCarouselController() } }
        waitForIdle()
        clickText("Go to 3 ")
        waitForIdle()
        assertTrue(textExists("Carousel: settled on 3"), "onPageChangeComplete reports after the scroll settled")
        clickText("Next page")
        waitForIdle()
        assertTrue(textExists("Carousel: settled on 4"))
    }

    // ---- Waterfall ----

    @Test
    fun dataWaterfallBasic() = runComposeUiTest {
        setContent { DataRoot { DataWaterfallBasic() } }
        waitForIdle()
        assertTrue(textExists("request") && textExists("late work") && !textExists("dns lookup"), "spans start collapsed")
        assertTrue(textExists("0 ms ") && textExists("500 ms ") && textExists("1 s "), "axis ticks over the 0..1200 ms window")
        press(Key.Tab)
        assertEquals("waterfall-row", focusedNode()!!.slotName())
        press(Key.DirectionRight)
        assertTrue(textExists("dns lookup"), "Right expands")
        press(Key.DirectionRight)
        assertEquals("waterfall-bar", focusedNode()!!.slotName(), "Right on an open span enters the cells (the bar is the last cell)")
        press(Key.DirectionDown)
        assertEquals("Starts at 0 ms, lasts 100 ms", focusedNode()!!.description(), "the bar describes start and duration")
        press(Key.DirectionLeft)
        assertEquals("waterfall-row", focusedNode()!!.slotName(), "Left moves back from the cell to the row")
        press(Key.Enter)
        assertTrue(textExists("Selected: dns"), "Enter selects the row")
        press(Key.DirectionLeft)
        assertTrue(textExists("dns lookup"), "Left on a leaf goes to the parent, it does not collapse")
        press(Key.DirectionLeft)
        assertFalse(textExists("dns lookup"), "Left on an open span collapses it")
        clickText("late work")
        assertTrue(textExists("Selected: late"), "a press selects")
        slotAt("waterfall-indicator", 0).performClickIt()
        waitForIdle()
        assertTrue(textExists("dns lookup") && textExists("Selected: late"), "the indicator toggles without selecting")
    }

    @Test
    fun dataWaterfallControlled() = runComposeUiTest {
        setContent { DataRoot { DataWaterfallControlled() } }
        waitForIdle()
        assertTrue(textExists("dns lookup (selected)") && textExists("Window: 0..600ms"))
        assertFalse(textExists("tls"))
        clickText("Expand all ")
        assertTrue(textExists("tls"), "the controller expands every span with children")
        clickText("Collapse all ")
        assertFalse(textExists("dns lookup (selected)"))
        clickText("Expand all ")
        slotAt("waterfall-row", 0).requestFocus()
        press(Key.DirectionRight)
        assertEquals("waterfall-cell", focusedNode()!!.slotName(), "with cells = 2 the first Right enters the extra cell")
        press(Key.DirectionRight)
        assertEquals("request: 0ms for 1000ms", focusedNode()!!.description(), "getBarLabel and format are used")
    }

    // ---- Resizable ----

    @Test
    fun dataResizableBasic() = runComposeUiTest {
        setContent { DataRoot { DataResizableBasic() } }
        waitForIdle()
        slot("resizable-handle").requestFocus()
        press(Key.DirectionRight)
        assertTrue(textExists("Layout: 31/69 (StepKey)"), "an arrow key moves by step = 1%")
        press(Key.DirectionRight, shift = true)
        assertTrue(textExists("Layout: 41/59 (StepKey)"), "Shift moves by largeStep = 10%")
        press(Key.MoveEnd)
        assertTrue(textExists("Layout: 90/10 (StepKey)"), "End goes as far as the minimum of the neighbour allows")
        press(Key.MoveHome)
        assertTrue(textExists("Layout: 10/90 (StepKey)"))
        val range = slot("resizable-handle").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!!
        assertEquals(10f, range.current, "the handle is a slider whose value is the panel size")
        slot("resizable-handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(29.4f, 0f))
            release()
        }
        waitForIdle()
        assertTrue(textExists("Layout: 20/80 (Drag)"), "dragging reports reason Drag")
    }

    @Test
    fun dataResizableCollapsible() = runComposeUiTest {
        setContent { DataRoot { DataResizableCollapsible() } }
        waitForIdle()
        assertTrue(textExists("Nav 30%"))
        slot("resizable-handle").requestFocus()
        press(Key.Enter)
        assertTrue(textExists("Nav (collapsed)"), "Enter collapses a collapsible neighbour")
        press(Key.Enter)
        assertTrue(textExists("Nav 30%"), "and restores the previous size")
        press(Key.DirectionLeft, shift = true)
        press(Key.DirectionLeft, shift = true)
        assertTrue(textExists("Nav 15%"), "minSize stops the keys at 15%")
        press(Key.MoveHome)
        assertTrue(textExists("Nav (collapsed)"), "Home collapses a collapsible panel")
    }

    @Test
    fun dataResizableControlled() = runComposeUiTest {
        setContent { DataRoot { DataResizableControlled() } }
        waitForIdle()
        assertTrue(textExists("Layout: 25, 75"))
        clickText("Half ")
        assertTrue(textExists("Layout: 50, 50"), "the controller resize is reported (and applied by the owner)")
        slot("resizable-handle").requestFocus()
        press(Key.DirectionDown)
        assertTrue(textExists("Layout: 51, 49"), "vertical groups use Down/Up")
        clickText("Reset")
        assertTrue(textExists("Layout: 25, 75"), "the owner can set the layout")
    }

    @Test
    fun dataResizableWidth() = runComposeUiTest {
        setContent { DataRoot { DataResizableWidth() } }
        waitForIdle()
        assertTrue(textExists("Sidebar: 80 dp"))
        slot("resizable-handle").requestFocus()
        press(Key.DirectionRight)
        assertTrue(textExists("Sidebar: 96 dp"), "an arrow key moves by keyStep")
    }

    @Test
    fun dataResizableAutoSave() = runComposeUiTest {
        val storage = InMemoryResizableStorage()
        var shown by mutableStateOf(true)
        setContent { DataRoot { if (shown) DataResizableAutoSave(storage) } }
        waitForIdle()
        assertTrue(textExists("Left 50%"))
        slot("resizable-handle").requestFocus()
        repeat(5) { press(Key.DirectionRight) }
        assertEquals("[55,45]", storage.getItem(resizableStorageKey("workspace")), "each key press is an interaction that commits")
        shown = false
        waitForIdle()
        shown = true
        waitForIdle()
        assertTrue(textExists("Left 55%"), "a new group with the same autoSaveId restores the layout")
    }

    // ---- Navigation Menu ----

    @Test
    fun dataNavigationMenuBasic() = runComposeUiTest {
        setContent { DataRoot { DataNavigationMenuBasic() } }
        waitForIdle()
        press(Key.Tab)
        assertEquals("navigation-menu-trigger", focusedNode()!!.slotName())
        press(Key.DirectionRight)
        assertEquals("Docs  ", focusedNode()!!.allTexts().last(), "Right moves to the next top-level item")
        press(Key.MoveHome)
        press(Key.DirectionDown)
        waitForIdle()
        assertTrue(textExists("Open: products"), "Down opens the panel")
        assertEquals("Analytics", focusedNode()!!.allTexts().last(), "and moves into its first link")
        press(Key.DirectionDown)
        assertEquals("Reports", focusedNode()!!.allTexts().last())
        press(Key.Escape)
        waitForIdle()
        assertTrue(textExists("Open: none"), "Escape closes")
        assertEquals("Products  ", focusedNode()!!.allTexts().last(), "and returns focus to the trigger")
        press(Key.Enter)
        assertTrue(textExists("Open: products"), "Enter toggles and keeps focus on the trigger")
        assertEquals("Products  ", focusedNode()!!.allTexts().last())
        press(Key.Spacebar)
        assertTrue(textExists("Open: none"))
        press(Key.DirectionDown)
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertTrue(textExists("Clicked: Reports") && textExists("Open: none"), "Enter on a link activates it and closes the menu")
        slotAt("navigation-menu-trigger", 0).requestFocus()
        press(Key.Tab)
        assertEquals("Docs  ", focusedNode()!!.allTexts().last(), "Tab walks the top-level items")
        press(Key.MoveEnd)
        assertEquals("Blog", focusedNode()!!.allTexts().last())
        assertEquals("current page", focusedNode()!!.config.getOrNull(SemanticsProperties.StateDescription), "current is exposed")
        press(Key.DirectionRight)
        assertEquals("Blog", focusedNode()!!.allTexts().last(), "arrows do not wrap")
    }

    @Test
    fun dataNavigationMenuHover() = runComposeUiTest {
        setContent { DataRoot { DataNavigationMenuHover() } }
        waitForIdle()
        slot("navigation-menu-trigger").performMouseInput { moveTo(center) }
        waitForIdle()
        assertTrue(textExists("Last change: -") && !textExists("Panel"), "nothing before the delay")
        mainClock.advanceTimeBy(300)
        waitForIdle()
        assertTrue(textExists("Last change: docs (TriggerHover)") && textExists("Panel"), "hover opens after delay")
        slot("navigation-menu-trigger").performMouseInput { moveTo(Offset(-500f, -500f)) }
        waitForIdle()
        mainClock.advanceTimeBy(100)
        waitForIdle()
        assertTrue(textExists("Panel"), "leaving closes only after closeDelay")
        mainClock.advanceTimeBy(500)
        waitForIdle()
        assertTrue(textExists("Last change: closed (TriggerHover)") && !textExists("Panel"))
    }

    @Test
    fun dataNavigationMenuControlled() = runComposeUiTest {
        setContent { DataRoot { DataNavigationMenuControlled() } }
        waitForIdle()
        assertTrue(textExists("Open: none (-)"))
        clickText("Open docs ")
        assertTrue(textExists("Open: docs (Imperative)") && textExists("Guides"), "the controller opens an item")
        clickText("Close")
        assertTrue(textExists("Open: none (Imperative)"))
        clickText("Products")
        assertTrue(textExists("Open: products (TriggerPress)"), "a press toggles; hover is off")
        clickText("Analytics")
        assertTrue(textExists("Open: products (TriggerPress)"), "closeOnSelect = false keeps the panel open")
        clickText("Pricing")
        assertTrue(textExists("Open: products (TriggerPress)"), "a disabled trigger does nothing")
        assertTrue(slots("navigation-menu-trigger")[2].config.contains(SemanticsProperties.Disabled))
        clickText("Products")
        assertTrue(textExists("Open: none (TriggerPress)"))
        slotAt("navigation-menu-trigger", 0).requestFocus()
        press(Key.DirectionDown)
        assertEquals("Docs", focusedNode()!!.allTexts().last(), "vertical menus use Up/Down between items")
        press(Key.DirectionRight)
        waitForIdle()
        assertTrue(textExists("Open: docs (TriggerPress)"), "and Right opens a panel")
    }

    // ---- Calendar ----

    @Test
    fun dataCalendarBasic() = runComposeUiTest {
        setContent { DataRoot { DataCalendarBasic() } }
        waitForIdle()
        assertTrue(textExists("November 2026") && textExists("Selected: none"))
        dataDay("2026-11-12").performClickIt()
        waitForIdle()
        assertTrue(textExists("Selected: 2026-11-12"))
        assertEquals(true, dataDay("2026-11-12").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
        assertEquals("Today", dataDay("2026-11-07").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        assertEquals("2026-11-12", dataFocusedDate(), "pressing a day focuses it")
        press(Key.DirectionRight)
        assertEquals("2026-11-13", dataFocusedDate())
        press(Key.DirectionDown)
        assertEquals("2026-11-20", dataFocusedDate(), "Down moves a week")
        press(Key.PageDown)
        assertEquals("2026-12-20", dataFocusedDate(), "Page Down moves a month and turns the page")
        assertTrue(textExists("December 2026"))
        press(Key.Enter)
        assertTrue(textExists("Selected: 2026-12-20"), "Enter selects the focused day")
        press(Key.MoveEnd)
        assertEquals("2026-12-26", dataFocusedDate(), "End goes to the end of the week (weeks start on Sunday by default)")
        press(Key.PageUp, shift = true)
        assertEquals("2025-12-26", dataFocusedDate(), "Shift+Page Up moves a year")
        clickText(" >")
        assertTrue(textExists("January 2026"), "next turns the month")
    }

    @Test
    fun dataCalendarMultiple() = runComposeUiTest {
        setContent { DataRoot { DataCalendarMultiple() } }
        waitForIdle()
        dataDay("2026-11-10").performClickIt()
        dataDay("2026-11-12").performClickIt()
        waitForIdle()
        assertTrue(textExists("Selected: 2026-11-10, 2026-11-12"))
        dataDay("2026-11-14").performClickIt() // a Saturday
        waitForIdle()
        assertEquals("Unavailable", dataDay("2026-11-14").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        assertTrue(textExists("Selected: 2026-11-10, 2026-11-12"), "unavailable dates cannot be picked")
        dataDay("2026-11-02").performClickIt() // before min
        waitForIdle()
        assertTrue(dataDay("2026-11-02").fetchSemanticsNode().config.contains(SemanticsProperties.Disabled), "dates before min are disabled")
        assertTrue(textExists("Selected: 2026-11-10, 2026-11-12"))
        dataDay("2026-11-10").performClickIt()
        waitForIdle()
        assertTrue(textExists("Selected: 2026-11-12"), "pressing a selected date removes it")
    }

    @Test
    fun dataCalendarRange() = runComposeUiTest {
        setContent { DataRoot { DataCalendarRange() } }
        waitForIdle()
        dataDay("2026-11-10").performClickIt()
        waitForIdle()
        assertTrue(textExists("Anchor: 2026-11-10 (ItemPress)") && textExists("Range: none"))
        dataDay("2026-11-11").performClickIt() // 2 days: below minDays
        dataDay("2026-11-20").performClickIt() // 11 days: above maxDays
        waitForIdle()
        assertTrue(textExists("Range: none"))
        dataDay("2026-11-12").performClickIt()
        waitForIdle()
        assertTrue(textExists("Range: 2026-11-10 to 2026-11-12") && textExists("Anchor: none (ItemPress)"))
        assertEquals(true, dataDay("2026-11-11").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected), "days inside the range are selected")
        assertEquals("Range start", dataDay("2026-11-10").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        dataDay("2026-11-20").performClickIt()
        waitForIdle()
        assertTrue(textExists("Anchor: 2026-11-20 (ItemPress)"))
        press(Key.Escape)
        assertTrue(textExists("Anchor: none (EscapeKey)"), "Escape cancels an unfinished range")
    }

    @Test
    fun dataCalendarLocale() = runComposeUiTest {
        setContent { DataRoot { DataCalendarLocale() } }
        waitForIdle()
        assertTrue(textExists("November – Dezember 2026"), "two months, German names")
        val weekdays = slots("calendar-weekday").take(7).map { it.allTexts().last() }
        assertEquals(listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"), weekdays, "locale de-DE starts on Monday; TwoLetter labels")
        assertEquals(2, slots("calendar-grid").size)
        clickText(" >")
        assertTrue(textExists("Januar – Februar 2027"), "pageBy = Page turns two months at once")
    }

    @Test
    fun dataCalendarWords() = runComposeUiTest {
        setContent { DataRoot { DataCalendarWords() } }
        waitForIdle()
        val today = onNode(SemanticsMatcher.expectValue(CalendarDateKey, "2026-11-07")).fetchSemanticsNode().config
        assertEquals(listOf("Samstag, 7. November 2026"), today[SemanticsProperties.ContentDescription])
        assertEquals("Heute", today[SemanticsProperties.StateDescription])
    }

    @Test
    fun dataCalendarPress() = runComposeUiTest {
        val opened = mutableListOf<IsoDate>()
        setContent { DataRoot { DataCalendarPress { opened += it } } }
        waitForIdle()
        val day = onNode(SemanticsMatcher.expectValue(CalendarDateKey, "2026-11-10"))
        repeat(2) { day.performClick() }
        waitForIdle()
        assertEquals(List(2) { IsoDate(2026, 11, 10) }, opened)
    }

    @Test
    fun dataCalendarControlled() = runComposeUiTest {
        setContent { DataRoot { DataCalendarControlled() } }
        waitForIdle()
        assertTrue(textExists("Value: 2026-11-12 via -"))
        clickText("Christmas ")
        assertTrue(textExists("Value: 2026-12-25 via Imperative"), "the controller sets the value, the owner stores it")
        clickText("January ")
        assertTrue(textExists("January 2027"), "setMonth turns the controlled month")
        clickText("Month: January ")
        assertTrue(textExists("June 2027"), "the month select changes the first shown month")
        dataDay("2027-06-10").performClickIt()
        waitForIdle()
        assertTrue(textExists("Value: 2027-06-10 via ItemPress"))
    }

    // ---- Date Input ----

    @Test
    fun dataDateInputBasic() = runComposeUiTest {
        setContent { DataRoot { DataDateInputBasic() } }
        waitForIdle()
        assertEquals(listOf("mm", "/", "dd", "/", "yyyy"), dataSegmentTexts("date-input-segment"), "empty segments show placeholders")
        slotAt("date-input-segment", 0).requestFocus()
        press(Key.DirectionUp)
        assertEquals("06", dataSegmentTexts("date-input-segment")[0], "an empty segment steps from today")
        press(Key.Delete)
        assertEquals("mm", dataSegmentTexts("date-input-segment")[0])
        listOf(Key.One, Key.Zero, Key.Two, Key.One, Key.Two, Key.Zero, Key.Two, Key.Six).forEach { press(it) }
        assertTrue(textExists("Value: 2026-10-21") && textExists("Reported: 2026-10-21 (InputChange)"), "typing fills and advances")
        slotAt("date-input-segment", 0).requestFocus()
        press(Key.DirectionDown)
        assertTrue(textExists("Reported: 2026-09-21 (StepKey)"), "arrows step with wrap")
        press(Key.DirectionRight)
        assertEquals("21", focusedNode()!!.allTexts().last(), "Right moves to the next editable segment")
        press(Key.Backspace)
        assertTrue(textExists("Value: -") && textExists("Reported: incomplete (InputChange)"), "erasing a segment makes the value incomplete")
    }

    @Test
    fun dataDateInputLocale() = runComposeUiTest {
        setContent { DataRoot { DataDateInputLocale() } }
        waitForIdle()
        val texts = dataSegmentTexts("date-input-segment")
        assertEquals(listOf("15", ".", "06", ".", "2026"), texts.take(5), "de-DE: day.month.year")
        assertTrue("PM" in texts && "02" in texts, "12-hour clock: 14:30 shows as 02 PM")
        assertTrue(textExists("Value: 2026-06-15T14:30"), "the value stays 24-hour ISO")
        slotAt("date-input-segment", 0).requestFocus()
        press(Key.DirectionDown) // 14 June 2026 is a Sunday: unavailable
        assertTrue(textExists("Invalid"), "unavailable dates are flagged invalid")
        press(Key.DirectionUp)
        assertTrue(textExists("Value: 2026-06-15T14:30"))
    }

    @Test
    fun dataDateInputController() = runComposeUiTest {
        setContent { DataRoot { DataDateInputController() } }
        waitForIdle()
        assertTrue(textExists("Value: 2026-06-15"))
        clickText("Set ")
        assertTrue(textExists("Value: 2027-01-31"))
        clickText("Clear ")
        assertTrue(textExists("Value: -"))
        clickText("Paste ")
        assertTrue(textExists("Value: 2027-12-25"), "paste reads the field's pattern (MM/DD/YYYY)")
        clickText("Focus year")
        assertEquals("2027", focusedNode()!!.allTexts().last())
    }

    // ---- Time Input ----

    @Test
    fun dataTimeInputBasic() = runComposeUiTest {
        setContent { DataRoot { DataTimeInputBasic() } }
        waitForIdle()
        assertEquals(listOf("––", ":", "––"), dataSegmentTexts("time-input-segment"))
        slotAt("time-input-segment", 0).requestFocus()
        listOf(Key.Zero, Key.Nine, Key.Four, Key.Five).forEach { press(it) }
        assertTrue(textExists("Value: 09:45") && textExists("Reported: 09:45 (InputChange)"))
        slotAt("time-input-segment", 0).requestFocus()
        press(Key.DirectionUp)
        assertTrue(textExists("Value: 10:45") && textExists("Reported: 10:45 (StepKey)"))
        slotAt("time-input-segment", 2).requestFocus()
        press(Key.MoveEnd)
        assertTrue(textExists("Value: 10:59"), "End jumps to the maximum")
    }

    @Test
    fun dataTimeInputOptions() = runComposeUiTest {
        setContent { DataRoot { DataTimeInputOptions() } }
        waitForIdle()
        assertEquals(listOf("02", ":", "05", ":", "09", "PM"), dataSegmentTexts("time-input-segment").filter { it.isNotBlank() })
        assertTrue(textExists("Value: 14:05:09"))
        val period = dataSegmentTexts("time-input-segment").indexOf("PM")
        slotAt("time-input-segment", period).requestFocus()
        press(Key.A)
        assertTrue(textExists("Outside 09:00-17:00"), "02:05:09 is before min")
        press(Key.P)
        assertTrue(textExists("Value: 14:05:09"))
    }

    @Test
    fun dataTimeInputController() = runComposeUiTest {
        setContent { DataRoot { DataTimeInputController() } }
        waitForIdle()
        clickText("Morning ")
        assertTrue(textExists("Value: 08:15"))
        clickText("Focus minutes")
        assertEquals("15", focusedNode()!!.allTexts().last())
        clickText("Clear ")
        assertTrue(textExists("Value: -"))
    }

    // ---- Date Picker ----

    @Test
    fun dataDatePickerBasic() = runComposeUiTest {
        setContent { DataRoot { DataDatePickerBasic() } }
        waitForIdle()
        assertTrue(textExists("Format MM/DD/YYYY, for example 12/31/2026") && textExists("Value: none"))
        assertTrue(slots("date-picker-content").isEmpty(), "the calendar is composed while open only")
        slot("date-picker-trigger").performClickIt()
        waitForIdle()
        assertEquals(1, slots("date-picker-content").size)
        assertEquals("2026-11-07", dataFocusedDate(), "on open focus goes to today when nothing is selected")
        dataDay("2026-11-12").performClickIt()
        waitForIdle()
        assertTrue(slots("date-picker-content").isEmpty(), "selecting closes the popup")
        assertTrue(textExists("Value: 2026-11-12"))
        assertEquals(listOf("11", "/", "12", "/", "2026"), dataSegmentTexts("date-input-segment"), "and fills the input")
        clickText("x")
        assertTrue(textExists("Value: none"), "clear empties the value")
        slotAt("date-input-segment", 0).requestFocus()
        listOf(Key.Zero, Key.Three, Key.One, Key.Five, Key.Two, Key.Zero, Key.Two, Key.Seven).forEach { press(it) }
        assertTrue(textExists("Value: 2027-03-15"), "a typed date is committed")
        press(Key.DirectionDown, alt = true)
        waitForIdle()
        assertEquals(1, slots("date-picker-content").size, "Alt+Down opens the calendar")
        assertTrue(textExists("March 2027"))
        press(Key.Escape)
        waitForIdle()
        assertTrue(slots("date-picker-content").isEmpty(), "Escape closes it")
    }

    @Test
    fun dataDatePickerRange() = runComposeUiTest {
        setContent { DataRoot { DataDatePickerRange() } }
        waitForIdle()
        clickText(" [calendar] ")
        waitForIdle()
        assertTrue(textExists("Open: true (TriggerPress)"))
        assertEquals("Mon", slots("calendar-weekday").first().allTexts().last(), "en-GB starts weeks on Monday")
        dataDay("2026-11-10").performClickIt()
        waitForIdle()
        assertTrue(textExists("Open: true (TriggerPress)"), "a range closes after its second date only")
        dataDay("2026-11-12").performClickIt()
        waitForIdle()
        assertTrue(textExists("Value: 2026-11-10 to 2026-11-12") && textExists("Open: false (SelectionComplete)"))
        assertEquals(listOf("10", "/", "11", "/", "2026"), dataSegmentTexts("date-input-segment").take(5), "en-GB: day/month/year; the first input holds the start")
        clickText("This week")
        waitForIdle()
        assertTrue(textExists("Value: 2026-11-02 to 2026-11-08") && textExists("[This week]"))
    }

    @Test
    fun dataDatePickerController() = runComposeUiTest {
        setContent { DataRoot { DataDatePickerController() } }
        waitForIdle()
        clickText("Open ")
        waitForIdle()
        assertTrue(textExists("Open: true, value: none"))
        dataDay("2026-11-12").performClickIt()
        waitForIdle()
        assertTrue(textExists("Open: true, value: 2026-11-12"), "closeOnSelect = false keeps the popup open")
        dataDay("2026-11-02").performClickIt()
        waitForIdle()
        assertTrue(dataDay("2026-11-02").fetchSemanticsNode().config.contains(SemanticsProperties.Disabled), "min disables earlier dates")
        assertTrue(textExists("Open: true, value: 2026-11-12"), "and pressing one changes nothing")
        clickText("Christmas Eve ")
        assertTrue(textExists("Open: false, value: 2026-12-24"), "the press outside closed the popup; the controller still set the value")
        clickText("Clear")
        assertTrue(textExists("Open: false, value: none"))
    }

    // ---- Color Picker ----

    private fun ComposeUiTest.dataText(prefix: String): String =
        allNodes().flatMap { it.texts() }.single { it.startsWith(prefix) }

    @Test
    fun dataColorPickerBasic() = runComposeUiTest {
        setContent { DataRoot { DataColorPickerBasic() } }
        waitForIdle()
        assertEquals("Value: #ff0000", dataText("Value:"))
        assertEquals(listOf("Fill color"), slot("color-picker").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        slot("color-picker-area").performMouseInput {
            moveTo(Offset(width * 0.5f, height * 0.25f))
            press()
            release()
        }
        waitForIdle()
        assertTrue(dataText("Changed:").endsWith("(TrackPress)"), "a press in the area jumps the thumb: ${dataText("Changed:")}")
        assertTrue(dataText("Committed:").startsWith("Committed: #"), "and the interaction ends with a commit")
        assertNotEquals("Value: #ff0000", dataText("Value:"))
        assertEquals("color-picker-area-thumb", focusedNode()!!.slotName(), "and focuses the thumb")
        press(Key.DirectionRight)
        assertTrue(dataText("Changed:").endsWith("(StepKey)") && dataText("Committed:").endsWith("(StepKey)"), "arrow keys step a channel and commit every press")
        slotAt("color-picker-slider-thumb", 0).requestFocus()
        press(Key.MoveEnd)
        assertEquals(360f, slotAt("color-picker-slider-thumb", 0).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!!.current, "End: hue maximum")
        slot("color-picker-input").requestFocus()
        replaceText("rebeccapurple")
        press(Key.Enter)
        assertEquals("Value: #663399", dataText("Value:"), "the input reads any CSS color")
        assertEquals("Committed: #663399 (InputCommit)", dataText("Committed:"))
        slotAt("color-picker-slider-thumb", 1).requestFocus()
        press(Key.MoveHome)
        assertEquals("Value: #66339900", dataText("Value:"), "the alpha slider edits transparency")
        slot("color-picker-input").requestFocus()
        replaceText("not a color")
        press(Key.Enter)
        assertEquals("Value: #66339900", dataText("Value:"), "text that is not a color is put back")
    }

    @Test
    fun dataColorPickerControlled() = runComposeUiTest {
        setContent { DataRoot { DataColorPickerControlled() } }
        waitForIdle()
        assertEquals("Value: #336699 via -", dataText("Value:"))
        slot("color-picker-slider-thumb").requestFocus()
        press(Key.DirectionRight)
        assertTrue(dataText("Value:").endsWith("via StepKey") && !dataText("Value:").startsWith("Value: #336699"), "the owner stores the reported value")
        clickText("red ")
        assertEquals("Value: #ff0000 via ItemPress", dataText("Value:"))
        assertTrue(textExists("[red] "), "the matching swatch is selected")
        clickText("Pick from screen")
        waitForIdle()
        assertEquals("Value: #0000ff via EyeDropperPick", dataText("Value:"), "onRequestEyedropper supplies the color")
        clickText("Teal")
        assertEquals("Value: #008080 via Imperative", dataText("Value:"))
        slotAt("color-picker-swatch-item", 0).requestFocus()
        press(Key.DirectionRight)
        assertEquals("color-picker-swatch-item", focusedNode()!!.slotName(), "swatches are one tab stop moved by arrows")
        press(Key.Enter)
        assertEquals("Value: #00ff00 via ItemPress", dataText("Value:"), "Enter picks the focused swatch")
        press(Key.MoveHome)
        press(Key.Spacebar)
        assertEquals("Value: #ff0000 via ItemPress", dataText("Value:"))
    }

    @Test
    fun dataColorPickerOklch() = runComposeUiTest {
        setContent { DataRoot { DataColorPickerOklch() } }
        waitForIdle()
        assertTrue(textExists("Value: oklch(0.7 0.1 150)") && textExists("Out of gamut: false"))
        slot("color-picker-area-thumb").requestFocus()
        press(Key.DirectionRight)
        assertFalse(textExists("Value: oklch(0.7 0.1 150)"), "the area edits chroma (x) and lightness (y)")
        slot("color-picker-slider-thumb").requestFocus()
        assertEquals(150f, slot("color-picker-slider-thumb").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!!.current, "the slider is the hue")
    }

    // ---- Image Cropper ----

    @Test
    fun dataImageCropperBasic() = runComposeUiTest {
        setContent { DataRoot { DataImageCropperBasic() } }
        waitForIdle()
        assertTrue(textExists("Crop 40,20 320x160 rotation 0 flipX false"), "the first crop is four fifths of the largest one")
        slot("image-cropper-selection").requestFocus()
        press(Key.DirectionRight)
        assertTrue(textExists("Crop 41,20 320x160 rotation 0 flipX false") && textExists("Committed: 41,20 (StepKey)"), "arrows move by one image pixel and commit")
        press(Key.DirectionDown, shift = true)
        assertTrue(textExists("Crop 41,30 320x160 rotation 0 flipX false"), "Shift moves by ten")
        press(Key.R)
        assertTrue(textExists("Crop 41,30 320x160 rotation 90 flipX false") || allNodes().flatMap { it.texts() }.any { it.contains("rotation 90") }, "R rotates ${allNodes().flatMap { it.texts() }} ${focusedNode()?.slotName()}")
        press(Key.R, shift = true)
        assertTrue(allNodes().flatMap { it.texts() }.any { it.contains("rotation 0") || it.contains("rotation -0") }, "Shift+R counterclockwise ${allNodes().flatMap { it.texts() }}")
        slot("image-cropper-selection").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(-30f, 0f))
            release()
        }
        waitForIdle()
        assertTrue(textExists("Committed: 11,30 (Drag)"), "dragging moves the selection; one commit on release")
        clickText("Flip")
        assertTrue(dataContains("flipX true"))
        clickText("Rotate ")
        assertTrue(dataContains("rotation 90"))
        assertEquals(8, slots("image-cropper-handle").size)
        slot("image-cropper-zoom").requestFocus()
        press(Key.MoveEnd)
        assertEquals("400%", slot("image-cropper-zoom").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription), "the zoom slider ends at maxZoom")
    }

    @Test
    fun dataImageCropperAvatar() = runComposeUiTest {
        setContent { DataRoot { DataImageCropperAvatar() } }
        waitForIdle()
        assertEquals(0, slots("image-cropper-handle").size, "frame mode has no handles")
        val before = allNodes().flatMap { it.texts() }.single { it.startsWith("Crop width") }
        clickText("Zoom 2x ")
        val after = allNodes().flatMap { it.texts() }.single { it.startsWith("Crop width") }
        assertNotEquals(before, after, "zooming changes the crop")
        assertTrue(after.endsWith("zoom 2.0"), after)
        clickText("Zoom 1x")
        assertTrue(allNodes().flatMap { it.texts() }.single { it.startsWith("Crop width") }.endsWith("zoom 1.0"))
        assertTrue(slot("image-cropper-selection").fetchSemanticsNode().config.contains(SemanticsProperties.ProgressBarRangeInfo), "the selection is a slider")
    }

    @Test
    fun dataImageCropperControlled() = runComposeUiTest {
        setContent { DataRoot { DataImageCropperControlled() } }
        waitForIdle()
        assertTrue(textExists("Crop 40,20 160x100 rotation 0 via -"), "the controlled crop is used as is")
        clickText("Top left ")
        assertTrue(textExists("Crop 0,0 200x100 rotation 0 via Imperative"), "setCrop reports Imperative and the owner stores it")
        slot("image-cropper-handle").requestFocus()
        press(Key.DirectionLeft, shift = true)
        assertTrue(textExists("Crop 0,0 190x100 rotation 0 via StepKey"), "the SE handle resizes by ten image pixels with Shift+arrow")
        press(Key.DirectionLeft, shift = true)
        repeat(20) { press(Key.DirectionLeft, shift = true) }
        assertTrue(textExists("Crop 0,0 50x100 rotation 0 via StepKey"), "minWidth stops the resize")
        clickText("Rotate left")
        assertTrue(allNodes().flatMap { it.texts() }.any { it.contains("rotation 270") && it.endsWith("via Imperative") }, "rotate(-1) turns counterclockwise")
    }

    @Test
    fun dataImageCropperRatio() = runComposeUiTest {
        setContent { DataRoot { DataImageCropperRatio() } }
        waitForIdle()
        assertTrue(textExists("Last change: 320x160 (ImageLoad)"))
        clickText("Square ")
        waitForIdle()
        val squared = allNodes().flatMap { it.texts() }.single { it.startsWith("Last change:") }
        assertTrue(squared.endsWith("(AspectRatioChange)"), squared)
        val dims = Regex("(\\d+)x(\\d+)").find(squared)!!.destructured
        assertEquals(dims.component1(), dims.component2(), "a square after refitting")
        clickText("16:9 ")
        waitForIdle()
        assertTrue(allNodes().flatMap { it.texts() }.single { it.startsWith("Last change:") }.endsWith("(AspectRatioChange)"))
        clickText("Free")
        waitForIdle()
        slotAt("image-cropper-handle", 0).requestFocus() // free again: a handle can change one side only
        press(Key.DirectionUp)
        assertTrue(allNodes().flatMap { it.texts() }.single { it.startsWith("Last change:") }.endsWith("(StepKey)"))
    }

    // ---- Preferences ----

    @Test
    fun dataPreferencesBasic() = runComposeUiTest {
        setContent { DataRoot { DataPreferencesBasic() } }
        waitForIdle()
        assertTrue(textExists("View: list") && textExists("Density: comfortable") && textExists("Saved: nothing"))
        assertTrue(textExists("Preferences: density, view"), "nested preferences inherit the outer values")
        clickText("Grid ")
        assertTrue(textExists("View: grid") && textExists("Saved: grid"), "set updates the value and writes the storage")
        clickText("List ")
        assertTrue(textExists("View: list") && textExists("Saved: list"))
    }

    @Test
    fun dataPreferencesRestore() = runComposeUiTest {
        val storage = InMemoryPreferenceStorage("grid")
        setContent { DataRoot { DataPreferencesRestore(storage) } }
        waitForIdle()
        assertTrue(textExists("View: grid") && textExists("Last change: grid (Restore)"), "the saved value is read back with Restore")
        runOnIdle { storage.external("list") }
        waitForIdle()
        assertTrue(textExists("View: list") && textExists("Last change: list (StorageSync)"), "changes made elsewhere arrive as StorageSync")
        runOnIdle { storage.external("unknown") }
        waitForIdle()
        assertTrue(textExists("View: list"), "a saved value outside values is ignored")
        clickText("Grid")
        assertTrue(textExists("View: grid") && textExists("Last change: grid (Press)") && storage.read() == "grid")
    }

    @Test
    fun dataPreferencesColorScheme() = runComposeUiTest {
        setContent { DataRoot { DataPreferencesColorScheme() } }
        waitForIdle()
        assertTrue(textExists("Choice: system, system: light, resolved: light") && textExists("Value: system"))
        clickText("Toggle OS")
        assertTrue(textExists("Choice: system, system: dark, resolved: dark"), "the system scheme follows the host")
        clickText("light ")
        assertTrue(textExists("Choice: light, system: dark, resolved: light") && textExists("Stored: light"), "an explicit choice wins and is stored")
        clickText("system ")
        assertTrue(textExists("Choice: system, system: dark, resolved: dark") && textExists("Stored: system"))
    }
}

// region image-cropper-crop
fun croppedAvatar(photo: ImageBitmap, crop: ImageCrop): ByteArray =
    encodeImage(cropImage(photo, crop, width = 128, shape = ImageCropperShape.Circle)).bytes
// endregion image-cropper-crop
