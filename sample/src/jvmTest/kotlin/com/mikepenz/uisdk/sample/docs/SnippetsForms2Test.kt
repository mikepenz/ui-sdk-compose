package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.accordion.AccordionReason
import com.mikepenz.uisdk.components.accordion.MultiAccordion
import com.mikepenz.uisdk.components.accordion.rememberMultiAccordionController
import com.mikepenz.uisdk.components.avatar.Avatar
import com.mikepenz.uisdk.components.avatar.AvatarLoadingStatus
import com.mikepenz.uisdk.components.avatar.AvatarReason
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.collapsible.CollapsibleReason
import com.mikepenz.uisdk.components.collapsible.rememberCollapsibleController
import com.mikepenz.uisdk.components.common.StepStatus
import com.mikepenz.uisdk.components.fileinput.FileEntry
import com.mikepenz.uisdk.components.fileinput.FileInput
import com.mikepenz.uisdk.components.fileinput.FileInputApi
import com.mikepenz.uisdk.components.fileinput.FileInputReason
import com.mikepenz.uisdk.components.fileinput.FileRejectionReason
import com.mikepenz.uisdk.components.fileinput.FileRequest
import com.mikepenz.uisdk.components.fileinput.rememberFileInputController
import com.mikepenz.uisdk.components.meter.Meter
import com.mikepenz.uisdk.components.pagination.Pagination
import com.mikepenz.uisdk.components.pagination.PaginationEntry
import com.mikepenz.uisdk.components.pagination.PaginationReason
import com.mikepenz.uisdk.components.pagination.paginationRange
import com.mikepenz.uisdk.components.pagination.rememberPaginationController
import com.mikepenz.uisdk.components.progress.Progress
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.rating.rememberRatingController
import com.mikepenz.uisdk.components.separator.Separator
import com.mikepenz.uisdk.components.stepper.Stepper
import com.mikepenz.uisdk.components.stepper.StepperReason
import com.mikepenz.uisdk.components.stepper.rememberStepperController
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.tabs.TabsActivation
import com.mikepenz.uisdk.components.tabs.TabsReason
import com.mikepenz.uisdk.components.tabs.rememberTabsController
import com.mikepenz.uisdk.components.timeline.Timeline
import com.mikepenz.uisdk.components.timeline.rememberTimelineController
import com.mikepenz.uisdk.components.toggle.MultiToggleGroup
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.components.tokeninput.rememberTokenInputController
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.components.toolbar.rememberToolbarController
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.interaction.InputModalityProvider
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.ProvideIsApple
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberStyle
import com.mikepenz.uisdk.core.number.NumberSymbols
import com.mikepenz.uisdk.core.number.ProgressStatus
import com.mikepenz.uisdk.core.rating.RatingReason
import com.mikepenz.uisdk.core.token.SubmitShortcut
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenDeletion
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputReason
import com.mikepenz.uisdk.core.token.TokenInputValue
import com.mikepenz.uisdk.core.token.TokenStatus
import com.mikepenz.uisdk.core.token.toText
import com.mikepenz.uisdk.sample.allTexts
import com.mikepenz.uisdk.sample.focusedNode
import com.mikepenz.uisdk.sample.press
import com.mikepenz.uisdk.sample.slot
import com.mikepenz.uisdk.sample.slotAt
import com.mikepenz.uisdk.sample.slotName
import com.mikepenz.uisdk.sample.slots
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

// ---------------------------------------------------------------------------------------------------------------
// Compiled examples of the component pages Progress, Meter, Separator, Avatar and Timeline (site/content/components).
// ---------------------------------------------------------------------------------------------------------------

/** The root providers of the quick start (a popup host is not needed by these components, it is harmless). */
@Composable
private fun Forms2Root(content: @Composable () -> Unit) {
    ProvideIsApple(false) { InputModalityProvider { PopupHost(Modifier.fillMaxSize()) { content() } } }
}

// region progress-basic
@Composable
private fun Forms2ProgressBasic() {
    Progress(60.0, Modifier.width(200.dp)) {
        Column {
            ProgressLabel { BasicText("Exporting video") }
            ProgressValue { info -> BasicText(info.text) }
            ProgressTrack(Modifier.fillMaxWidth().height(8.dp).background(Color.LightGray)) {
                ProgressIndicator(Modifier.fillMaxHeight().background(Color.Blue))
            }
        }
    }
}
// endregion progress-basic

// region progress-indeterminate
@Composable
private fun Forms2ProgressIndeterminate() {
    Progress(value = null, Modifier.width(200.dp)) { info ->
        Column {
            ProgressLabel { BasicText("Connecting to server") }
            ProgressTrack(Modifier.fillMaxWidth().height(8.dp).background(Color.LightGray)) {
                // No width while indeterminate: draw your own animation, keyed on info.indeterminate.
                ProgressIndicator(Modifier.fillMaxHeight().background(if (info.indeterminate) Color.Gray else Color.Blue))
            }
        }
    }
}
// endregion progress-indeterminate

// region progress-controlled
@Composable
private fun Forms2ProgressControlled() {
    val total = 5
    var uploaded by remember { mutableIntStateOf(1) }
    Column(Modifier.width(200.dp)) {
        Row {
            BasicText("Upload next", Modifier.clickable { if (uploaded < total) uploaded++ })
            BasicText("Reset", Modifier.clickable { uploaded = 0 })
        }
        Progress(uploaded * 100.0 / total) {
            ProgressLabel { BasicText("Uploading photos") }
            ProgressValue { info ->
                BasicText(if (info.status == ProgressStatus.Complete) "Done" else info.text)
            }
            ProgressTrack(Modifier.fillMaxWidth().height(8.dp).background(Color.LightGray)) {
                ProgressIndicator(Modifier.fillMaxHeight().background(Color.Blue))
            }
        }
    }
}
// endregion progress-controlled

// region progress-bounds
@Composable
private fun Forms2ProgressBounds() {
    Progress(value = 3.0, Modifier.width(200.dp), min = 1.0, max = 5.0) {
        Column {
            ProgressLabel { BasicText("Account setup, step 3 of 5") }
            ProgressValue { info -> BasicText(info.text) }
            ProgressTrack(Modifier.fillMaxWidth().height(8.dp).background(Color.LightGray)) {
                ProgressIndicator(Modifier.fillMaxHeight().background(Color.Blue))
            }
        }
    }
}
// endregion progress-bounds

// region progress-format
@Composable
private fun Forms2ProgressFormat() {
    Column(Modifier.width(200.dp)) {
        // A unit format applies to the value itself.
        Progress(120.0, max = 250.0, format = NumberFormatOptions(style = NumberStyle.Unit, unit = "GB")) {
            ProgressValue { BasicText(it.text) }
        }
        // Locale: pass the symbols (here a decimal comma) together with the digits you want.
        Progress(87.5, symbols = NumberSymbols.CommaDecimal, format = NumberFormatOptions(maximumFractionDigits = 1)) {
            ProgressValue { BasicText(it.text) }
        }
    }
}
// endregion progress-format

// region progress-value-label
@Composable
private fun Forms2ProgressValueLabel() {
    Progress(
        value = 3.0,
        Modifier.width(200.dp),
        max = 12.0,
        // Read by assistive technology only; `info.text` and what you draw stay as they are.
        getValueLabel = { value, context -> "${value?.toInt()} of ${context.max.toInt()} files, ${context.formatted}" },
    ) {
        Column {
            ProgressLabel { BasicText("Copying files") }
            ProgressValue { BasicText("3 of 12") }
            ProgressTrack(Modifier.fillMaxWidth().height(8.dp).background(Color.LightGray)) {
                ProgressIndicator(Modifier.fillMaxHeight().background(Color.Blue))
            }
        }
    }
}
// endregion progress-value-label

// region meter-basic
@Composable
private fun Forms2MeterBasic() {
    Meter(68.0, Modifier.width(200.dp)) {
        Column {
            MeterLabel { BasicText("Storage used") }
            MeterValue { info -> BasicText(info.text) }
            MeterTrack(Modifier.fillMaxWidth().height(8.dp).background(Color.LightGray)) {
                MeterIndicator(Modifier.fillMaxHeight().background(Color.Green))
            }
        }
    }
}
// endregion meter-basic

// region meter-bounds
@Composable
private fun Forms2MeterBounds() {
    Meter(
        value = 720.0,
        Modifier.width(200.dp),
        min = 300.0,
        max = 850.0,
        format = NumberFormatOptions(style = NumberStyle.Decimal), // shows 720, the fill shows the position in 300..850
    ) {
        Column {
            MeterLabel { BasicText("Credit score") }
            MeterValue { info -> BasicText(info.text) }
            MeterTrack(Modifier.fillMaxWidth().height(8.dp).background(Color.LightGray)) {
                MeterIndicator(Modifier.fillMaxHeight().background(Color.Green))
            }
        }
    }
}
// endregion meter-bounds

// region meter-format
@Composable
private fun Forms2MeterFormat() {
    Column(Modifier.width(200.dp)) {
        Meter(120.0, max = 250.0, format = NumberFormatOptions(style = NumberStyle.Unit, unit = "GB")) {
            MeterValue { BasicText(it.text) }
        }
        Meter(
            18.0,
            max = 25.0,
            getValueLabel = { value, context -> "${value.toInt()} of ${context.max.toInt()} seats" },
        ) {
            MeterValue { BasicText(it.text) }
        }
    }
}
// endregion meter-format

// region separator-basic
@Composable
private fun Forms2SeparatorBasic() {
    Column(Modifier.width(160.dp)) {
        BasicText("Hollis Grant")
        BasicText("hollis@example.com")
        Separator(Modifier.fillMaxWidth().height(1.dp).background(Color.Gray))
        BasicText("Designs the billing and onboarding flows.")
    }
}
// endregion separator-basic

// region separator-vertical
@Composable
private fun Forms2SeparatorVertical() {
    Row(Modifier.height(24.dp)) {
        BasicText("Privacy")
        Separator(Modifier.fillMaxHeight().width(1.dp).background(Color.Gray), orientation = Orientation.Vertical)
        BasicText("Terms")
        Separator(Modifier.fillMaxHeight().width(1.dp).background(Color.Gray), orientation = Orientation.Vertical)
        BasicText("Cookies")
    }
}
// endregion separator-vertical

// region separator-decorative
@Composable
private fun Forms2SeparatorDecorative() {
    Column(Modifier.width(160.dp)) {
        BasicText("Plan: Pro")
        // Purely visual: hidden from assistive technology.
        Separator(Modifier.fillMaxWidth().height(1.dp).background(Color.Gray), decorative = true)
        BasicText("Seats: 8 of 10")
    }
}
// endregion separator-decorative

// region separator-state
@Composable
private fun Forms2SeparatorState() {
    Separator(Modifier.width(80.dp).height(2.dp)) { state ->
        // The content receives SeparatorState(orientation, decorative): draw the line yourself.
        Box(Modifier.fillMaxSize().background(if (state.decorative) Color.LightGray else Color.DarkGray))
    }
}
// endregion separator-state

// region avatar-basic
@Composable
private fun Forms2AvatarBasic(
    source: String?,
    load: suspend (String) -> Boolean,
    onStatus: (AvatarLoadingStatus, ChangeDetails<AvatarReason>) -> Unit,
) {
    Avatar(Modifier.size(40.dp), onLoadingStatusChange = onStatus) {
        AvatarImage(source) { state ->
            // Your image loader goes here. Report the outcome so the fallback and the status follow it.
            LaunchedEffect(source) {
                if (source != null) if (load(source)) onLoad() else onError()
            }
            Box(Modifier.fillMaxSize().background(if (state.visible) Color.Blue else Color.Transparent))
        }
        AvatarFallback { BasicText("AL") }
    }
}
// endregion avatar-basic

// region avatar-delay
@Composable
private fun Forms2AvatarDelay() {
    Avatar(Modifier.size(40.dp)) {
        AvatarImage("slow.png") {
            LaunchedEffect(Unit) { awaitCancellation() } // an image that never finishes loading
            Box(Modifier.fillMaxSize())
        }
        // Wait 600 ms before the initials appear, so a quick image does not flash them.
        AvatarFallback(delay = 600.milliseconds) { BasicText("CN") }
    }
}
// endregion avatar-delay

// region timeline-basic
private data class Forms2Step(val id: String, val time: String, val title: String, val status: StepStatus)

@Composable
private fun Forms2TimelineBasic(steps: List<Forms2Step>) {
    Timeline(Modifier.width(240.dp)) {
        steps.forEach { step ->
            TimelineItem(Modifier.fillMaxWidth(), value = step.id, status = step.status) { state ->
                Column {
                    Row {
                        TimelineMarker(Modifier.size(12.dp).background(if (state.status == StepStatus.Upcoming) Color.Gray else Color.Blue))
                        Column {
                            TimelineTime { BasicText(step.time) }
                            TimelineTitle { BasicText(step.title) }
                            TimelineDescription { BasicText(if (state.last) "Last event" else "Event ${state.index + 1} of ${state.count}") }
                        }
                    }
                    if (!state.last) TimelineConnector(Modifier.width(1.dp).height(8.dp).background(Color.Gray))
                }
            }
        }
    }
}
// endregion timeline-basic

// region timeline-horizontal
@Composable
private fun Forms2TimelineHorizontal() {
    // Left/Right move between events (swapped in right-to-left layouts); without `loop = false` the ends wrap.
    Timeline(orientation = Orientation.Horizontal, loop = false) {
        listOf("Ordered", "Shipped", "Delivered").forEach { title ->
            TimelineItem(Modifier.size(80.dp, 24.dp), value = title) { TimelineTitle { BasicText(title) } }
        }
    }
}
// endregion timeline-horizontal

// region timeline-feed
@Composable
private fun Forms2TimelineFeed(posts: List<String>, loading: Boolean) {
    // feed = true: PageDown / PageUp jump between articles, also from controls inside one. busy marks a loading feed.
    Timeline(feed = true, busy = loading) {
        posts.forEach { post ->
            TimelineItem(Modifier.size(160.dp, 40.dp), value = post) {
                TimelineTitle { BasicText(post) }
            }
        }
    }
}
// endregion timeline-feed

// region timeline-controller
@Composable
private fun Forms2TimelineController() {
    val controller = rememberTimelineController()
    Column {
        BasicText("Jump to deploy", Modifier.clickable { controller.call { it.focus("deploy") } })
        Timeline(controller = controller) {
            listOf("build", "test", "deploy").forEach { id ->
                TimelineItem(Modifier.size(120.dp, 24.dp), value = id) { TimelineTitle { BasicText(id) } }
            }
        }
    }
}
// endregion timeline-controller

@OptIn(ExperimentalTestApi::class)
class SnippetsForms2DataTest {
    private fun androidx.compose.ui.test.SemanticsNodeInteraction.range(): ProgressBarRangeInfo? =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.stateText(): String? =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.widthDp(density: Float): Float =
        fetchSemanticsNode().size.width / density

    @Test
    fun progressBasicShowsLabelValueAndFillsSixtyPercentOfTheTrack() = runComposeUiTest {
        setContent { Forms2Root { Forms2ProgressBasic() } }
        waitForIdle()
        assertEquals(60f, slot("progress").range()!!.current)
        assertEquals(0f..100f, slot("progress").range()!!.range)
        assertEquals("60%", slot("progress").stateText())
        onNodeWithText("Exporting video", useUnmergedTree = true).assertExists()
        onNodeWithText("60%", useUnmergedTree = true).assertExists()
        assertEquals(200f, slot("progress-track").widthDp(density.density))
        assertEquals(120f, slot("progress-indicator").widthDp(density.density), "60% of the 200dp track")
    }

    @Test
    fun progressIndeterminateHasNoValueAndAnUnsizedIndicator() = runComposeUiTest {
        setContent { Forms2Root { Forms2ProgressIndeterminate() } }
        waitForIdle()
        assertEquals(ProgressBarRangeInfo.Indeterminate, slot("progress").range())
        assertNull(slot("progress").stateText(), "no percentage is announced")
        assertEquals(0f, slot("progress-indicator").widthDp(density.density), "the indicator has no width of its own")
    }

    @Test
    fun progressControlledFollowsYourStateAndReportsCompletion() = runComposeUiTest {
        setContent { Forms2Root { Forms2ProgressControlled() } }
        waitForIdle()
        assertEquals("20%", slot("progress").stateText())
        onNodeWithText("Upload next").performClick()
        onNodeWithText("Upload next").performClick()
        waitForIdle()
        assertEquals("60%", slot("progress").stateText())
        assertEquals(120f, slot("progress-indicator").widthDp(density.density), "60% of the track")
        repeat(4) { onNodeWithText("Upload next").performClick() }
        waitForIdle()
        assertEquals(100f, slot("progress").range()!!.current, "the sample stops at the total")
        onNodeWithText("Done", useUnmergedTree = true).assertExists()
        onNodeWithText("Reset").performClick()
        waitForIdle()
        assertEquals("0%", slot("progress").stateText())
        assertEquals(0f, slot("progress").range()!!.current)
    }

    @Test
    fun progressBoundsMapTheValueToItsPositionInTheRange() = runComposeUiTest {
        setContent { Forms2Root { Forms2ProgressBounds() } }
        waitForIdle()
        assertEquals(3f, slot("progress").range()!!.current)
        assertEquals(1f..5f, slot("progress").range()!!.range)
        assertEquals("50%", slot("progress").stateText(), "halfway through 1..5")
        assertEquals(100f, slot("progress-indicator").widthDp(density.density), "half of the 200dp track")
    }

    @Test
    fun progressFormatAppliesUnitsAndLocaleSymbols() = runComposeUiTest {
        setContent { Forms2Root { Forms2ProgressFormat() } }
        waitForIdle()
        onNodeWithText("120 GB", useUnmergedTree = true).assertExists()
        onNodeWithText("87,5", useUnmergedTree = true).assertExists()
        val states = slots("progress").map { it.config.getOrNull(SemanticsProperties.StateDescription) }
        assertEquals(listOf("120 GB", "87,5"), states, "the same text is the root's state description")
    }

    @Test
    fun progressValueLabelReplacesWhatAssistiveTechnologyReads() = runComposeUiTest {
        setContent { Forms2Root { Forms2ProgressValueLabel() } }
        waitForIdle()
        assertEquals("3 of 12 files, 25%", slot("progress").stateText())
        onNodeWithText("3 of 12", useUnmergedTree = true).assertExists()
    }

    @Test
    fun meterBasicIsABoundedNonInteractiveReading() = runComposeUiTest {
        setContent { Forms2Root { Forms2MeterBasic() } }
        waitForIdle()
        assertEquals(68f, slot("meter").range()!!.current)
        assertEquals("68%", slot("meter").stateText())
        assertEquals(136f, slot("meter-indicator").widthDp(density.density), "68% of 200dp")
        onNodeWithText("Storage used", useUnmergedTree = true).assertExists()
    }

    @Test
    fun meterBoundsShowTheValueButFillByPosition() = runComposeUiTest {
        setContent { Forms2Root { Forms2MeterBounds() } }
        waitForIdle()
        assertEquals("720", slot("meter").stateText())
        assertEquals(300f..850f, slot("meter").range()!!.range)
        val fill = slot("meter-indicator").widthDp(density.density)
        assertEquals((720.0 - 300.0) / 550.0 * 200.0, fill.toDouble(), 1.0, "about 76% of the track")
    }

    @Test
    fun meterFormatAndValueLabelShapeTheText() = runComposeUiTest {
        setContent { Forms2Root { Forms2MeterFormat() } }
        waitForIdle()
        assertEquals(listOf("120 GB", "18 of 25 seats"), slots("meter").map { it.config.getOrNull(SemanticsProperties.StateDescription) })
    }

    @Test
    fun separatorExposesItsOrientationUnlessDecorative() = runComposeUiTest {
        setContent { Forms2Root { Forms2SeparatorBasic() } }
        waitForIdle()
        assertEquals("horizontal", slot("separator").stateText())
        val bounds = slot("separator").fetchSemanticsNode().size
        assertEquals(160f, bounds.width / density.density)
        assertEquals(1f, bounds.height / density.density)
    }

    @Test
    fun separatorVerticalSitsBetweenItemsOfARow() = runComposeUiTest {
        setContent { Forms2Root { Forms2SeparatorVertical() } }
        waitForIdle()
        assertEquals(listOf("vertical", "vertical"), slots("separator").map { it.config.getOrNull(SemanticsProperties.StateDescription) })
        assertEquals(24f, slotAt("separator", 0).fetchSemanticsNode().size.height / density.density, "it takes the row's height")
    }

    @Test
    fun separatorDecorativeIsHiddenFromAssistiveTechnology() = runComposeUiTest {
        setContent { Forms2Root { Forms2SeparatorDecorative() } }
        waitForIdle()
        assertNull(slot("separator").stateText(), "no orientation description")
        assertFalse(slot("separator").fetchSemanticsNode().config.contains(SemanticsProperties.StateDescription))
        assertTrue(slot("separator").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role) == null)
    }

    @Test
    fun separatorStateReachesTheContent() = runComposeUiTest {
        setContent { Forms2Root { Forms2SeparatorState() } }
        waitForIdle()
        assertEquals("horizontal", slot("separator").stateText())
        assertEquals(80f, slot("separator").widthDp(density.density))
    }

    private fun events() = mutableListOf<String>()

    @Test
    fun avatarShowsTheImageOnceLoadedAndHidesTheFallback() = runComposeUiTest {
        val log = events()
        setContent {
            Forms2Root { Forms2AvatarBasic("ada.png", { true }) { status, details -> log += "$status ${details.reason}" } }
        }
        waitForIdle()
        assertEquals(listOf("Loading SrcChange", "Loaded ImageLoad"), log)
        assertTrue(slots("avatar-fallback").isEmpty(), "the loaded image replaces the fallback")
        assertEquals("loaded", slot("avatar-image").stateText())
    }

    @Test
    fun avatarKeepsTheFallbackWhenTheImageFailsOrThereIsNoSource() = runComposeUiTest {
        val log = events()
        var source by mutableStateOf<String?>("broken.png")
        setContent {
            Forms2Root { Forms2AvatarBasic(source, { false }) { status, details -> log += "$status ${details.reason}" } }
        }
        waitForIdle()
        assertEquals(listOf("Loading SrcChange", "Error ImageError"), log)
        assertEquals(1, slots("avatar-fallback").size)
        onNodeWithText("AL", useUnmergedTree = true).assertExists()
        source = null
        waitForIdle()
        assertTrue(slots("avatar-image").isEmpty(), "no source: no image part")
        assertEquals(1, slots("avatar-fallback").size)
    }

    @Test
    fun avatarNewSourceRestartsLoadingButAloadedImageStaysVisible() = runComposeUiTest {
        val log = events()
        var source by mutableStateOf("a.png")
        setContent {
            Forms2Root {
                Forms2AvatarBasic(
                    source,
                    { if (it == "a.png") true else awaitCancellation() },
                ) { status, details -> log += "$status ${details.reason}" }
            }
        }
        waitForIdle()
        assertEquals(listOf("Loading SrcChange", "Loaded ImageLoad"), log)
        source = "b.png"
        waitForIdle()
        assertEquals("Loading SrcChange", log.last())
        assertTrue(slots("avatar-fallback").isEmpty(), "the previous image stays until the replacement has loaded")
        assertEquals("loading", slot("avatar-image").stateText())
    }

    @Test
    fun avatarFallbackDelayHoldsTheInitialsBack() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Forms2Root { Forms2AvatarDelay() } }
        mainClock.advanceTimeBy(300)
        assertTrue(slots("avatar-fallback").isEmpty(), "300 ms: still waiting")
        mainClock.advanceTimeBy(400)
        assertEquals(1, slots("avatar-fallback").size, "after 600 ms the fallback shows")
    }

    private val steps = listOf(
        Forms2Step("order", "09:00", "Order placed", StepStatus.Complete),
        Forms2Step("ship", "11:30", "Shipped", StepStatus.Current),
        Forms2Step("deliver", "Tomorrow", "Delivered", StepStatus.Upcoming),
    )

    private fun androidx.compose.ui.test.ComposeUiTest.focusedItem(): Int =
        slots("timeline-item").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true }

    @Test
    fun timelineBasicEntersOnTheCurrentEventAndArrowsLoop() = runComposeUiTest {
        setContent { Forms2Root { Forms2TimelineBasic(steps) } }
        waitForIdle()
        assertEquals(3, slots("timeline-item").size)
        assertEquals("current step", slotAt("timeline-item", 1).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        press(Key.Tab)
        assertEquals(1, focusedItem(), "Tab lands on the Current event")
        press(Key.DirectionDown)
        assertEquals(2, focusedItem())
        press(Key.DirectionDown)
        assertEquals(0, focusedItem(), "loop wraps by default")
        press(Key.MoveEnd)
        assertEquals(2, focusedItem())
        press(Key.MoveHome)
        assertEquals(0, focusedItem())
        assertEquals(2, slots("timeline-connector").size, "no connector after the last event (state.last)")
        onNodeWithText("Event 1 of 3", useUnmergedTree = true).assertExists()
        onNodeWithText("Last event", useUnmergedTree = true).assertExists()
    }

    @Test
    fun timelineHorizontalUsesLeftRightAndStopsAtTheEnds() = runComposeUiTest {
        setContent { Forms2Root { Forms2TimelineHorizontal() } }
        waitForIdle()
        press(Key.Tab)
        assertEquals(0, focusedItem())
        press(Key.DirectionRight)
        assertEquals(1, focusedItem())
        press(Key.DirectionDown)
        assertEquals(1, focusedItem(), "the wrong axis does nothing")
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        assertEquals(2, focusedItem(), "loop = false stops at the end")
        press(Key.DirectionLeft)
        assertEquals(1, focusedItem())
    }

    @Test
    fun timelineFeedPageKeysJumpBetweenArticlesAndBusyIsAnnounced() = runComposeUiTest {
        var loading by mutableStateOf(true)
        setContent { Forms2Root { Forms2TimelineFeed(listOf("One", "Two", "Three"), loading) } }
        waitForIdle()
        assertEquals("busy", slot("timeline").stateText())
        press(Key.Tab)
        assertEquals(0, focusedItem())
        press(Key.PageDown)
        assertEquals(1, focusedItem())
        press(Key.PageDown)
        press(Key.PageDown)
        assertEquals(2, focusedItem(), "no wrap past the last article")
        press(Key.PageUp)
        assertEquals(1, focusedItem())
        loading = false
        waitForIdle()
        assertNull(slot("timeline").stateText())
    }

    @Test
    fun timelineControllerFocusesAnEventByValue() = runComposeUiTest {
        setContent { Forms2Root { Forms2TimelineController() } }
        waitForIdle()
        onNodeWithText("Jump to deploy").performClick()
        waitForIdle()
        assertEquals(2, focusedItem())
        assertNotNull(slot("timeline").fetchSemanticsNode().config.getOrNull(SemanticsProperties.CollectionInfo))
    }

    /** Backs the pages' claim: a Percent-style `format` shows the position of the value in the range, on Progress and Meter. */
    @Test
    fun percentStyleFormatsThePositionInTheRange() = runComposeUiTest {
        val percent = NumberFormatOptions(style = NumberStyle.Percent)
        setContent {
            Forms2Root {
                Column {
                    Progress(30.0, min = 10.0, max = 50.0, format = percent) { ProgressValue { BasicText(it.text) } }
                    Meter(40.0, format = percent) { MeterValue { BasicText(it.text) } }
                }
            }
        }
        waitForIdle()
        assertEquals("50%", slot("progress").stateText())
        assertEquals("40%", slot("meter").stateText())
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Compiled examples of the component pages Token Input, File Input and Rating.
// ---------------------------------------------------------------------------------------------------------------

// region token-input-basic
@Composable
private fun Forms2TokenInputBasic(onChange: (TokenInputValue, TokenInputReason) -> Unit) {
    TokenInput(
        Modifier.width(240.dp),
        defaultValue = listOf(TokenInputItem.Text("Ping "), TokenInputItem.Chip(Token(type = "mention", value = "u1", label = "Ada"))),
        onValueChange = { value, details -> onChange(value, details.reason) },
    ) {
        TokenInputEditor(
            Modifier.fillMaxWidth().heightIn(min = 24.dp),
            placeholder = "Message...",
            renderText = { run ->
                // Draw each run of plain text; run.caret is the caret offset in the run (null elsewhere).
                Row {
                    if (run.editorEmpty && run.placeholder != null) BasicText(run.placeholder!!)
                    BasicText(run.text)
                    if (run.caret != null) Box(Modifier.width(1.dp).height(16.dp).background(Color.Black))
                }
            },
            renderToken = { info ->
                TokenInputToken(Modifier.background(Color.LightGray)) {
                    Row {
                        BasicText("@${info.token.label}")
                        TokenInputTokenRemove(Modifier.padding(start = 4.dp)) { BasicText("x") }
                    }
                }
            },
        )
    }
}
// endregion token-input-basic

// region token-input-submit
@Composable
private fun Forms2TokenInputSubmit(onSubmit: (String) -> Unit) {
    var draft by remember { mutableStateOf<TokenInputValue>(emptyList()) }
    TokenInput(
        Modifier.width(240.dp),
        value = draft, // controlled: store what the editor reports
        onValueChange = { value, _ -> draft = value },
        onSubmit = { value ->
            onSubmit(toText(value)) // codec text: tokens survive as [@label](type:value)
            draft = emptyList()
        },
        submitShortcut = SubmitShortcut.Enter, // Shift+Enter inserts a newline; SubmitShortcut.ModEnter swaps the two
    ) { info ->
        Column {
            TokenInputEditor(
                Modifier.fillMaxWidth().heightIn(min = 24.dp),
                renderText = { run -> BasicText(run.text) },
                renderToken = { token -> TokenInputToken { BasicText("@${token.token.label}") } },
            )
            BasicText(if (info.empty) "empty" else "typed: ${info.text}")
        }
    }
}
// endregion token-input-submit

// region token-input-deletion
@Composable
private fun Forms2TokenInputDeletion() {
    TokenInput(
        Modifier.width(240.dp),
        defaultValue = listOf(TokenInputItem.Text("a"), TokenInputItem.Chip(Token("file", "f1", "main.kt"))),
        tokenDeletion = TokenDeletion.Select, // Backspace selects the token first, a second press removes it
    ) {
        TokenInputEditor(
            Modifier.fillMaxWidth().heightIn(min = 24.dp),
            renderText = { run -> BasicText(run.text) },
            renderToken = { token ->
                TokenInputToken { BasicText(if (token.selected) "[${token.token.label}]" else token.token.label) }
            },
        )
    }
}
// endregion token-input-deletion

// region token-input-controller
@Composable
private fun Forms2TokenInputController() {
    val controller = rememberTokenInputController()
    Column(Modifier.width(240.dp)) {
        Row {
            BasicText("Mention Bob", Modifier.clickable { controller.call { it.insertToken(Token("mention", "u2", "Bob")) } })
            BasicText("Resolve", Modifier.clickable { controller.call { it.resolveToken("pending-1", Token("file", "f9", "report.pdf")) } })
            BasicText("Undo", Modifier.clickable { controller.call { it.undo() } })
        }
        TokenInput(
            defaultValue = listOf(TokenInputItem.Chip(Token("file", "f9", "report", key = "pending-1", status = TokenStatus.Pending))),
            controller = controller,
        ) {
            TokenInputEditor(
                Modifier.fillMaxWidth().heightIn(min = 24.dp),
                renderText = { run -> BasicText(run.text) },
                renderToken = { token ->
                    TokenInputToken { BasicText(if (token.pending) "${token.token.label} (loading)" else token.token.label) }
                },
            )
        }
    }
}
// endregion token-input-controller

// region token-input-read-only
@Composable
private fun Forms2TokenInputReadOnly() {
    // readOnly keeps caret movement and selection but refuses edits; disabled = true takes the editor out of the focus order.
    TokenInput(Modifier.width(240.dp), defaultValue = listOf(TokenInputItem.Text("fixed text")), readOnly = true) {
        TokenInputEditor(
            Modifier.fillMaxWidth().heightIn(min = 24.dp),
            renderText = { run -> BasicText(run.text) },
            renderToken = { token -> TokenInputToken { BasicText(token.token.label) } },
        )
    }
}
// endregion token-input-read-only

// region file-input-basic
@Composable
private fun Forms2FileInputBasic(picker: (FileRequest) -> List<FileEntry>, onChange: (List<FileEntry>, FileInputReason) -> Unit) {
    val controller = rememberFileInputController()
    FileInput(
        Modifier.width(240.dp),
        // The SDK has no native picker: open yours here and hand the result back with addFiles.
        onRequestFiles = { request -> controller.call { it.addFiles(picker(request), FileInputReason.Picker) } },
        onValueChange = { files, details -> onChange(files, details.reason) },
        accept = "image/*",
        multiple = true,
        controller = controller,
    ) {
        Column {
            FileInputTrigger(Modifier.padding(4.dp)) { BasicText("Choose files") }
            FileInputList { files ->
                files.forEachIndexed { index, file ->
                    FileInputItem(file, index) { item ->
                        Row {
                            BasicText("${item.index + 1}. ${file.name}")
                            FileInputItemRemove(Modifier.padding(start = 4.dp)) { BasicText("remove") }
                        }
                    }
                }
            }
        }
    }
}
// endregion file-input-basic

// region file-input-validation
@Composable
private fun Forms2FileInputValidation(controller: Controller<FileInputApi>, onReject: (List<String>) -> Unit) {
    FileInput(
        Modifier.width(240.dp),
        accept = ".png,application/pdf", // MIME types, type/* wildcards and .extensions
        multiple = true,
        maxFiles = 2,
        maxSize = 1_000_000L,
        validate = { file, _ -> if (file.name.contains(' ')) listOf("no spaces in names") else emptyList() },
        onReject = { rejected, _ ->
            onReject(rejected.map { r -> "${r.file.name}: " + r.reasons.joinToString { it.toString() } })
        },
        controller = controller,
    ) { info ->
        Column {
            FileInputList { files -> files.forEachIndexed { i, file -> FileInputItem(file, i) { BasicText(file.name) } } }
            BasicText("${info.value.size} of 2")
        }
    }
}
// endregion file-input-validation

// region file-input-dropzone
@Composable
private fun Forms2FileInputDropzone(controller: Controller<FileInputApi>) {
    FileInput(Modifier.width(240.dp), accept = "image/*", multiple = true, controller = controller) {
        // The host wires its platform drag/drop events to controller.call { it.drag(files) } and it.drop(files).
        FileInputDropzone(Modifier.size(160.dp, 40.dp)) { zone ->
            BasicText(
                when {
                    zone.dragAccept -> "Drop to add"
                    zone.dragReject -> "Not accepted"
                    else -> "Drop files here"
                },
            )
        }
    }
}
// endregion file-input-dropzone

// region file-input-controlled
@Composable
private fun Forms2FileInputControlled(initial: List<FileEntry>, controller: Controller<FileInputApi>) {
    var files by remember { mutableStateOf(initial) }
    // Not `multiple`: a new file replaces the current one.
    FileInput(
        Modifier.width(240.dp),
        value = files,
        onValueChange = { next, details -> if (details.change.rejected.isEmpty()) files = next },
        controller = controller,
    ) {
        FileInputList { list -> list.forEachIndexed { i, file -> FileInputItem(file, i) { BasicText(file.name) } } }
    }
}
// endregion file-input-controlled

// region rating-basic
@Composable
private fun Forms2RatingBasic(onChange: (Double?, RatingReason) -> Unit) {
    Rating(onValueChange = { score, details -> onChange(score, details.reason) }) { info ->
        Row {
            for (index in 0 until info.max) {
                RatingItem(index, Modifier.size(24.dp).background(Color.LightGray)) { item ->
                    // item.fill is 0..1: how much of this star the shown score (or the hover preview) covers.
                    Box(Modifier.fillMaxHeight().fillMaxWidth(item.fill.toFloat()).background(Color(0xFFFFC107)))
                }
            }
        }
    }
}
// endregion rating-basic

// region rating-half-steps
@Composable
private fun Forms2RatingHalfSteps(onChange: (Double?) -> Unit) {
    Rating(step = 0.5, deselectable = true, onValueChange = { score, _ -> onChange(score) }) { info ->
        Row {
            for (index in 0 until info.max) {
                RatingItem(index, Modifier.size(24.dp).background(Color.LightGray)) { item ->
                    Box(Modifier.fillMaxHeight().fillMaxWidth(item.fill.toFloat()).background(Color(0xFFFFC107)))
                }
            }
        }
    }
}
// endregion rating-half-steps

// region rating-read-only
@Composable
private fun Forms2RatingReadOnly() {
    // An average such as 4.2 is shown as one image named "4.2 stars"; nothing can be pressed.
    Rating(value = Controlled(4.2), readOnly = true) { info ->
        Row {
            for (index in 0 until info.max) {
                RatingItem(index, Modifier.size(width = 40.dp, height = 16.dp)) { item ->
                    // item.filled / item.partial / item.fill describe the shown score; here as text.
                    BasicText(if (item.filled) "full" else if (item.partial) "partial" else "empty")
                }
            }
        }
    }
}
// endregion rating-read-only

// region rating-controlled
@Composable
private fun Forms2RatingControlled() {
    var score by remember { mutableStateOf<Double?>(null) }
    Column {
        // `Controlled(null)` is an empty rating you own.
        Rating(
            value = Controlled(score),
            deselectable = true,
            getValueLabel = { value, max -> "${value.toInt()} out of $max" },
            onValueChange = { next, _ -> score = next },
        ) { info ->
            Row {
                for (index in 0 until info.max) {
                    RatingItem(index, Modifier.size(24.dp).background(Color.LightGray)) { item ->
                        Box(Modifier.fillMaxHeight().fillMaxWidth(item.fill.toFloat()).background(Color(0xFFFFC107)))
                    }
                }
            }
        }
        BasicText(if (score == null) "No rating" else "Rated $score")
    }
}
// endregion rating-controlled

// region rating-controller
@Composable
private fun Forms2RatingController() {
    val controller = rememberRatingController()
    Column {
        BasicText("Give 4", Modifier.clickable { controller.call { it.setValue(4.0) } })
        Rating(controller = controller, disabled = false) { info ->
            Row {
                for (index in 0 until info.max) {
                    RatingItem(index, Modifier.size(24.dp)) { item -> BasicText(if (item.filled) "*" else "-") }
                }
            }
        }
    }
}
// endregion rating-controller

@OptIn(ExperimentalTestApi::class)
class SnippetsForms2FormsTest {
    private fun androidx.compose.ui.test.ComposeUiTest.typeKeys(text: String) {
        text.forEach { ch ->
            val key = if (ch == ' ') Key.Spacebar else Key(java.awt.event.KeyEvent.getExtendedKeyCodeForChar(ch.code))
            press(key)
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.ctrl(key: Key) = press(key, ctrl = true)

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.editable(): String? =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    @Test
    fun tokenInputBasicTypesAtTheCaretAndRemovesTokensWithTheirButton() = runComposeUiTest {
        val log = mutableListOf<Pair<TokenInputValue, TokenInputReason>>()
        setContent { Forms2Root { Forms2TokenInputBasic { v, r -> log += v to r } } }
        waitForIdle()
        assertEquals("Ping Ada", slot("token-input-editor").editable(), "the editable text is the label text")
        slot("token-input-editor").requestFocus()
        waitForIdle()
        press(Key.MoveEnd)
        typeKeys("hi")
        assertEquals("Ping Adahi", slot("token-input-editor").editable())
        assertTrue(log.isNotEmpty() && log.all { it.second == TokenInputReason.InputChange })
        press(Key.Backspace)
        assertEquals("Ping Adah", slot("token-input-editor").editable())
        // Ctrl+Z undoes: the Backspace is its own step, the typed "hi" (fast typing) is one more.
        press(Key.Z, ctrl = true)
        assertEquals("Ping Adahi", slot("token-input-editor").editable())
        press(Key.Z, ctrl = true)
        assertEquals("Ping Ada", slot("token-input-editor").editable())
        press(Key.Y, ctrl = true) // redo
        // The remove button of the token removes it (reason RemovePress) and keeps focus in the editor.
        assertEquals("Ping Adahi", slot("token-input-editor").editable())
        slot("token-input-token-remove").performMouseInput { click() }
        waitForIdle()
        assertEquals("Ping hi", slot("token-input-editor").editable())
        assertEquals(TokenInputReason.RemovePress, log.last().second)
    }

    @Test
    fun tokenInputSubmitReportsCodecTextAndShiftEnterInsertsANewline() = runComposeUiTest {
        val sent = mutableListOf<String>()
        setContent { Forms2Root { Forms2TokenInputSubmit { sent += it } } }
        waitForIdle()
        onNodeWithText("empty", useUnmergedTree = true).assertExists()
        slot("token-input-editor").requestFocus()
        waitForIdle()
        typeKeys("go")
        onNodeWithText("typed: go", useUnmergedTree = true).assertExists()
        press(Key.Enter, shift = true)
        assertEquals("go\n", slot("token-input-editor").editable())
        press(Key.Backspace)
        press(Key.Enter)
        assertEquals(listOf("go"), sent)
        onNodeWithText("empty", useUnmergedTree = true).assertExists()
    }

    @Test
    fun tokenInputSelectDeletionNeedsTwoBackspaces() = runComposeUiTest {
        setContent { Forms2Root { Forms2TokenInputDeletion() } }
        waitForIdle()
        slot("token-input-editor").requestFocus()
        waitForIdle()
        press(Key.MoveEnd)
        onNodeWithText("main.kt", useUnmergedTree = true).assertExists()
        press(Key.Backspace)
        onNodeWithText("[main.kt]", useUnmergedTree = true).assertExists()
        press(Key.Backspace)
        assertTrue(slots("token-input-token").isEmpty(), "the second press removes the token")
        assertEquals("a", slot("token-input-editor").editable())
    }

    @Test
    fun tokenInputControllerInsertsResolvesAndUndoes() = runComposeUiTest {
        setContent { Forms2Root { Forms2TokenInputController() } }
        waitForIdle()
        onNodeWithText("report (loading)", useUnmergedTree = true).assertExists()
        onNodeWithText("Resolve").performClick()
        waitForIdle()
        assertEquals("report.pdf", slot("token-input-editor").editable(), "the pending token was replaced by the resolved one")
        assertEquals(0, onAllNodesWithText("report (loading)", useUnmergedTree = true).fetchSemanticsNodes().size)
        onNodeWithText("Mention Bob").performClick()
        waitForIdle()
        assertEquals(2, slots("token-input-token").size)
        onNodeWithText("Undo").performClick()
        waitForIdle()
        assertEquals(1, slots("token-input-token").size)
    }

    @Test
    fun tokenInputReadOnlyKeepsTheTextAndIgnoresTyping() = runComposeUiTest {
        setContent { Forms2Root { Forms2TokenInputReadOnly() } }
        waitForIdle()
        slot("token-input-editor").requestFocus()
        waitForIdle()
        typeKeys("zz")
        press(Key.Backspace)
        assertEquals("fixed text", slot("token-input-editor").editable())
    }

    private val photo = FileEntry("photo.png", 2048, "image/png", lastModified = 1)
    private val notes = FileEntry("notes.txt", 100, "text/plain", lastModified = 2)

    @Test
    fun fileInputBasicAsksTheHostForFilesAndListsThem() = runComposeUiTest {
        val requests = mutableListOf<FileRequest>()
        val changes = mutableListOf<Pair<List<String>, FileInputReason>>()
        setContent {
            Forms2Root {
                Forms2FileInputBasic({ req -> requests += req; listOf(photo, notes) }) { files, reason -> changes += files.map { it.name } to reason }
            }
        }
        waitForIdle()
        onNodeWithText("Choose files").performClick()
        waitForIdle()
        assertEquals(listOf(FileRequest("image/*", multiple = true, directory = false, capture = null)), requests)
        assertEquals(listOf(listOf("photo.png") to FileInputReason.Picker), changes, "notes.txt does not match accept=image/*")
        onNodeWithText("1. photo.png", useUnmergedTree = true).assertExists()
        assertEquals(1, slot("file-input-list").fetchSemanticsNode().config[SemanticsProperties.CollectionInfo].rowCount)
        assertEquals("photo.png, 2 KB", slot("file-input-item").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString())
        assertEquals("Remove photo.png", slot("file-input-item-remove").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString())
        onNodeWithText("remove", useUnmergedTree = true).performClick()
        waitForIdle()
        assertTrue(slots("file-input-item").isEmpty())
        assertEquals(FileInputReason.RemovePress, changes.last().second)
    }

    @Test
    fun fileInputDeleteKeyRemovesTheFocusedItemAndMovesFocusOn() = runComposeUiTest {
        setContent {
            Forms2Root {
                Forms2FileInputBasic({ listOf(photo, FileEntry("b.png", 5, "image/png"), FileEntry("c.png", 6, "image/png")) }) { _, _ -> }
            }
        }
        waitForIdle()
        onNodeWithText("Choose files").performClick()
        waitForIdle()
        assertEquals(3, slots("file-input-item").size)
        slotAt("file-input-item", 0).requestFocus()
        waitForIdle()
        press(Key.DirectionDown)
        slotAt("file-input-item", 1).assertIsFocused()
        press(Key.Backspace)
        assertEquals(2, slots("file-input-item").size)
        slotAt("file-input-item", 1).assertIsFocused() // focus moved to the next item (c.png)
    }

    @Test
    fun fileInputValidationRejectsByTypeSizeValidateAndMaxFiles() = runComposeUiTest {
        val controller = Controller<FileInputApi>()
        val rejects = mutableListOf<List<String>>()
        setContent { Forms2Root { Forms2FileInputValidation(controller) { rejects.add(it) } } }
        waitForIdle()
        val exe = FileEntry("tool.exe", 10, "application/octet-stream")
        val huge = FileEntry("big.png", 2_000_000, "image/png")
        val spaced = FileEntry("my file.png", 10, "image/png")
        val ok1 = FileEntry("a.png", 10, "image/png")
        val ok2 = FileEntry("doc.pdf", 10, "application/pdf")
        val ok3 = FileEntry("c.png", 10, "image/png")
        val rejected = controller.call { it.addFiles(listOf(exe, huge, spaced, ok1, ok2, ok3)) }!!
        waitForIdle()
        assertEquals(listOf("tool.exe", "big.png", "my file.png", "c.png"), rejected.map { it.file.name })
        assertEquals(listOf(FileRejectionReason.FileType), rejected[0].reasons)
        assertEquals(listOf(FileRejectionReason.FileTooLarge), rejected[1].reasons)
        assertEquals(listOf<FileRejectionReason>(FileRejectionReason.Custom("no spaces in names")), rejected[2].reasons)
        assertEquals(listOf<FileRejectionReason>(FileRejectionReason.TooManyFiles), rejected[3].reasons)
        assertEquals(1, rejects.size, "one onReject call with the whole batch")
        assertEquals(4, rejects.single().size)
        assertTrue(rejects.single()[0].startsWith("tool.exe: "), rejects.single()[0])
        assertEquals(listOf("a.png", "doc.pdf"), slots("file-input-item").map { it.allTexts().single() })
        onNodeWithText("2 of 2", useUnmergedTree = true).assertExists()
    }

    @Test
    fun fileInputDropzoneReportsWhetherTheDraggedFilesWouldBeAccepted() = runComposeUiTest {
        val controller = Controller<FileInputApi>()
        setContent { Forms2Root { Forms2FileInputDropzone(controller) } }
        waitForIdle()
        onNodeWithText("Drop files here", useUnmergedTree = true).assertExists()
        controller.call { it.drag(listOf(photo)) }
        waitForIdle()
        onNodeWithText("Drop to add", useUnmergedTree = true).assertExists()
        controller.call { it.drag(listOf(notes)) }
        waitForIdle()
        onNodeWithText("Not accepted", useUnmergedTree = true).assertExists()
        controller.call { it.drag(null) }
        waitForIdle()
        onNodeWithText("Drop files here", useUnmergedTree = true).assertExists()
        assertEquals(listOf(notes.name), controller.call { it.drop(listOf(photo, notes)) }!!.map { it.file.name })
        assertEquals(listOf(photo), controller.call { it.value })
    }

    @Test
    fun fileInputControlledSingleFileIsReplacedByTheNextOne() = runComposeUiTest {
        val controller = Controller<FileInputApi>()
        setContent { Forms2Root { Forms2FileInputControlled(listOf(notes), controller) } }
        waitForIdle()
        onNodeWithText("notes.txt", useUnmergedTree = true).assertExists()
        controller.call { it.addFiles(listOf(photo)) }
        waitForIdle()
        assertTrue(!textExists("notes.txt") && textExists("photo.png"), "a new file replaces the current one without `multiple`")
    }

    private fun androidx.compose.ui.test.ComposeUiTest.textExists(text: String): Boolean =
        onAllNodes(androidx.compose.ui.test.hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun ratingBasicScoresByPointerAndByKeyboardWithReasons() = runComposeUiTest {
        val log = mutableListOf<Pair<Double?, RatingReason>>()
        setContent { Forms2Root { Forms2RatingBasic { s, r -> log += s to r } } }
        waitForIdle()
        assertEquals(5, slots("rating-item").size)
        slotAt("rating-item", 2).performClick()
        waitForIdle()
        assertEquals(listOf<Pair<Double?, RatingReason>>(3.0 to RatingReason.ItemPress), log)
        // `selected` marks only the star the score ends in.
        assertEquals(listOf(false, false, true, false, false), slots("rating-item").map { it.config.getOrNull(SemanticsProperties.Selected) })
        press(Key.DirectionRight)
        assertEquals(4.0 to RatingReason.ListNavigation, log.last())
        press(Key.MoveHome)
        assertEquals(1.0 to RatingReason.ListNavigation, log.last())
        press(Key.DirectionLeft) // stops at the ends without `loop`
        assertEquals(3, log.size, "no change at the first score without loop")
    }

    @Test
    fun ratingHalfStepsScoreTheHalfThatWasPressedAndSpaceClearsWhenDeselectable() = runComposeUiTest {
        val log = mutableListOf<Double?>()
        setContent { Forms2Root { Forms2RatingHalfSteps { log += it } } }
        waitForIdle()
        slotAt("rating-item", 2).performMouseInput { click(Offset(2f, 10f)) } // left half of the third star
        waitForIdle()
        assertEquals(listOf<Double?>(2.5), log)
        slotAt("rating-item", 2).performMouseInput { click(Offset(20f, 10f)) } // right half
        waitForIdle()
        assertEquals(3.0, log.last())
        press(Key.Spacebar) // Space on the checked score clears a deselectable rating
        assertEquals(null, log.last())
    }

    @Test
    fun ratingReadOnlyIsOneNamedImageNotAControl() = runComposeUiTest {
        setContent { Forms2Root { Forms2RatingReadOnly() } }
        waitForIdle()
        val root = slot("rating").fetchSemanticsNode().config
        assertEquals(Role.Image, root.getOrNull(SemanticsProperties.Role))
        assertEquals("4.2 stars", root.getOrNull(SemanticsProperties.ContentDescription)?.joinToString())
        assertFalse(root.contains(SemanticsProperties.Focused), "not focusable")
        onAllNodesWithText("full", useUnmergedTree = true).assertCountEquals(4)
        onAllNodesWithText("partial", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun ratingControlledEchoesYourStateAndNamesTheScore() = runComposeUiTest {
        setContent { Forms2Root { Forms2RatingControlled() } }
        waitForIdle()
        onNodeWithText("No rating", useUnmergedTree = true).assertExists()
        slotAt("rating-item", 3).performClick()
        waitForIdle()
        onNodeWithText("Rated 4.0", useUnmergedTree = true).assertExists()
        assertEquals("4 out of 5", slot("rating").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        slotAt("rating-item", 3).performClick() // pressing the checked score clears a deselectable rating
        waitForIdle()
        onNodeWithText("No rating", useUnmergedTree = true).assertExists()
    }

    @Test
    fun ratingControllerSetsTheScoreWithoutUserInput() = runComposeUiTest {
        setContent { Forms2Root { Forms2RatingController() } }
        waitForIdle()
        onNodeWithText("Give 4").performClick()
        waitForIdle()
        assertEquals(4, slots("rating-item").count { it.allTexts().contains("*") })
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Compiled examples of the component pages Stepper and Pagination.
// ---------------------------------------------------------------------------------------------------------------

// region stepper-basic
@Composable
private fun Forms2StepperBasic(onChange: (String?, StepperReason) -> Unit) {
    val steps = listOf("account" to "Account", "plan" to "Plan", "review" to "Review")
    Stepper(onValueChange = { value, details -> onChange(value, details.reason) }) { state ->
        Column {
            StepperList {
                Row {
                    steps.forEachIndexed { number, (id, title) ->
                        StepperItem(id) { item ->
                            StepperTrigger(Modifier.padding(4.dp)) {
                                Row {
                                    StepperIndicator { BasicText(if (item.status == StepStatus.Complete) "done" else "${number + 1}") }
                                    StepperTitle { BasicText(title) }
                                }
                            }
                            if (number < steps.lastIndex) StepperSeparator(Modifier.size(16.dp, 1.dp).background(Color.Gray))
                        }
                    }
                }
            }
            steps.forEach { (id, title) -> StepperPanel(id) { BasicText("Panel: $title") } }
            Row {
                StepperPrevious(Modifier.padding(4.dp)) { BasicText("Back") }
                StepperNext(Modifier.padding(4.dp)) { BasicText(if (state.hasNext) "Next" else "Finish") }
            }
        }
    }
}
// endregion stepper-basic

// region stepper-linear
@Composable
private fun Forms2StepperLinear(completed: Set<String>) {
    // linear = true (default): only the previous and the next step are reachable, unless the steps in between are `completed`.
    Stepper {
        Column {
            StepperList {
                Row {
                    listOf("a", "b", "c").forEach { id ->
                        StepperItem(id, completed = id in completed) {
                            StepperTrigger(Modifier.padding(4.dp)) { StepperTitle { BasicText("Step ${id.uppercase()}") } }
                        }
                    }
                }
            }
        }
    }
}
// endregion stepper-linear

// region stepper-free
@Composable
private fun Forms2StepperFree(onChange: (String?, StepperReason) -> Unit) {
    Stepper(defaultValue = "plan", linear = false, onValueChange = { value, details -> onChange(value, details.reason) }) { state ->
        Column {
            StepperList {
                Row {
                    listOf("account", "plan", "review").forEach { id ->
                        // A disabled step is never reachable, by pointer, keyboard or the Next/Previous parts.
                        StepperItem(id, disabled = id == "review") {
                            StepperTrigger(Modifier.padding(4.dp)) { StepperTitle { BasicText(id) } }
                        }
                    }
                }
            }
            StepperNext { BasicText(if (state.hasNext) "Next" else "No next step") }
        }
    }
}
// endregion stepper-free

// region stepper-controlled
@Composable
private fun Forms2StepperControlled() {
    var step by remember { mutableStateOf("account") }
    var agreed by remember { mutableStateOf(false) }
    Column {
        BasicText(if (agreed) "Terms accepted" else "Accept terms", Modifier.clickable { agreed = true })
        Stepper(
            value = Controlled(step),
            onValueChange = { next, details ->
                // Callback first: cancel() refuses the change; otherwise store it (you own the state).
                if (step == "account" && !agreed) details.cancel() else if (next != null) step = next
            },
        ) {
            StepperList {
                Row {
                    listOf("account", "plan").forEach { id ->
                        StepperItem(id) { StepperTrigger(Modifier.padding(4.dp)) { StepperTitle { BasicText(id) } } }
                    }
                }
            }
            StepperNext { BasicText("Next") }
        }
        BasicText("Current: $step")
    }
}
// endregion stepper-controlled

// region stepper-vertical
@Composable
private fun Forms2StepperVertical() {
    Stepper(orientation = Orientation.Vertical, loop = true) {
        StepperList {
            Column {
                listOf("a", "b", "c").forEach { id ->
                    StepperItem(id) { StepperTrigger(Modifier.size(60.dp, 20.dp)) { StepperTitle { BasicText("Step $id") } } }
                }
            }
        }
    }
}
// endregion stepper-vertical

// region stepper-controller
@Composable
private fun Forms2StepperController(results: MutableList<Boolean?>) {
    val controller = rememberStepperController()
    Column {
        BasicText("Skip to c", Modifier.clickable { results += controller.call { it.setValue("c") } })
        BasicText("Advance", Modifier.clickable { results += controller.call { it.next() } })
        Stepper(controller = controller) { state ->
            StepperList {
                Row {
                    listOf("a", "b", "c").forEach { id ->
                        StepperItem(id) { StepperTrigger(Modifier.padding(4.dp)) { StepperTitle { BasicText(id) } } }
                    }
                }
            }
            BasicText("Now: ${state.value}")
        }
    }
}
// endregion stepper-controller

// region stepper-keep-mounted
@Composable
private fun Forms2StepperKeepMounted() {
    Stepper {
        Column {
            StepperList {
                Row {
                    listOf("a", "b").forEach { id ->
                        StepperItem(id) { StepperTrigger { StepperTitle { BasicText("Open $id") } } }
                    }
                }
            }
            // Composed only while current; with keepMounted it stays composed (state survives) but takes no space and is hidden.
            StepperPanel("a") { BasicText("Panel a") }
            StepperPanel("b", keepMounted = true) { BasicText("Panel b") }
        }
    }
}
// endregion stepper-keep-mounted

// region pagination-basic
@Composable
private fun Forms2PaginationBasic(onChange: (Int, PaginationReason) -> Unit) {
    Pagination(pageCount = 10, onPageChange = { page, details -> onChange(page, details.reason) }) {
        Row {
            PaginationFirst(Modifier.padding(2.dp)) { BasicText("First") }
            PaginationPrevious(Modifier.padding(2.dp)) { BasicText("Prev") }
            PaginationList { entries ->
                Row {
                    entries.forEach { entry ->
                        PaginationItem {
                            when (entry) {
                                is PaginationEntry.Page -> PaginationLink(entry.number, Modifier.padding(2.dp)) { link ->
                                    BasicText(if (link.current) "[${link.page}]" else "${link.page}")
                                }
                                PaginationEntry.EllipsisStart, PaginationEntry.EllipsisEnd -> PaginationEllipsis { BasicText("...") }
                            }
                        }
                    }
                }
            }
            PaginationNext(Modifier.padding(2.dp)) { BasicText("Next") }
            PaginationLast(Modifier.padding(2.dp)) { BasicText("Last") }
        }
    }
}
// endregion pagination-basic

// region pagination-controlled
@Composable
private fun Forms2PaginationControlled() {
    var page by remember { mutableIntStateOf(1) }
    Pagination(
        page = page,
        onPageChange = { next, _ -> page = next },
        total = 95, // 95 items in pages of 10: 10 pages
        pageSize = 10,
        getHref = { "/items?page=$it" }, // exposed as link.href in the part state
    ) { state ->
        Column {
            Row {
                PaginationPrevious { BasicText("Prev") }
                PaginationList { entries ->
                    Row {
                        entries.filterIsInstance<PaginationEntry.Page>().forEach { entry ->
                            PaginationLink(entry.number) { link ->
                                BasicText("${link.page}", Modifier.semantics { link.href?.let { contentDescription = it } })
                            }
                        }
                    }
                }
                PaginationNext { BasicText("Next") }
            }
            BasicText("Page ${state.page} of ${state.pageCount}")
        }
    }
}
// endregion pagination-controlled

// region pagination-window
private fun Forms2PaginationWindow(): List<PaginationEntry> =
    // boundaries = 1 page at each end, siblings = 1 page on each side of the current one: 1 ... 5 6 7 ... 20
    paginationRange(page = 6, pageCount = 20, siblings = 1, boundaries = 1)
// endregion pagination-window

// region pagination-controller
@Composable
private fun Forms2PaginationController(results: MutableList<Boolean?>) {
    val controller = rememberPaginationController()
    Column {
        BasicText("Go to 4", Modifier.clickable { results += controller.call { it.setPage(4) } })
        BasicText("Go to last", Modifier.clickable { results += controller.call { it.last() } })
        Pagination(pageCount = 5, disabled = false, controller = controller) { state ->
            BasicText("Page ${state.page}/${state.pageCount}")
        }
    }
}
// endregion pagination-controller

@OptIn(ExperimentalTestApi::class)
class SnippetsForms2Nav1Test {
    private fun androidx.compose.ui.test.ComposeUiTest.stepStates(): List<String?> =
        slots("stepper-trigger").map { it.config.getOrNull(SemanticsProperties.StateDescription) }

    private fun androidx.compose.ui.test.ComposeUiTest.focusedIndex(slot: String): Int =
        slots(slot).indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true }

    @Test
    fun stepperBasicWalksThroughTheStepsAndShowsOnlyTheCurrentPanel() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, StepperReason>>()
        setContent { Forms2Root { Forms2StepperBasic { v, r -> log += v to r } } }
        waitForIdle()
        assertEquals(listOf("current step", "upcoming", "upcoming"), stepStates())
        onNodeWithText("Panel: Account", useUnmergedTree = true).assertExists()
        assertEquals(0, onAllNodesWithText("Panel: Plan", useUnmergedTree = true).fetchSemanticsNodes().size)
        onNodeWithText("Next").performClick()
        waitForIdle()
        assertEquals(listOf("completed", "current step", "upcoming"), stepStates())
        onNodeWithText("Panel: Plan", useUnmergedTree = true).assertExists()
        onNodeWithText("done", useUnmergedTree = true).assertExists()
        onNodeWithText("Review").performClick() // the trigger of the next step
        waitForIdle()
        onNodeWithText("Finish", useUnmergedTree = true).assertExists()
        onNodeWithText("Back").performClick()
        waitForIdle()
        assertEquals(
            listOf<Pair<String?, StepperReason>>("plan" to StepperReason.NextPress, "review" to StepperReason.ItemPress, "plan" to StepperReason.PreviousPress),
            log,
        )
        assertEquals(2, slots("stepper-separator").size)
    }

    @Test
    fun stepperLinearOnlyAllowsNeighboursUnlessStepsAreCompleted() = runComposeUiTest {
        var completed by mutableStateOf(emptySet<String>())
        setContent { Forms2Root { Forms2StepperLinear(completed) } }
        waitForIdle()
        onNodeWithText("Step C").performClick()
        waitForIdle()
        assertEquals(listOf("current step", "upcoming", "upcoming"), stepStates(), "C is two steps ahead of A and B is not completed")
        assertTrue(slotAt("stepper-trigger", 2).fetchSemanticsNode().config.contains(SemanticsProperties.Disabled), "exposed as disabled")
        completed = setOf("b")
        waitForIdle()
        onNodeWithText("Step C").performClick()
        waitForIdle()
        assertEquals(listOf("completed", "completed", "current step"), stepStates())
    }

    @Test
    fun stepperFreeNavigationReachesAnyEnabledStepButNeverADisabledOne() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, StepperReason>>()
        setContent { Forms2Root { Forms2StepperFree { v, r -> log += v to r } } }
        waitForIdle()
        onNodeWithText("No next step", useUnmergedTree = true).assertExists()
        onNodeWithText("account").performClick()
        waitForIdle()
        assertEquals(listOf<Pair<String?, StepperReason>>("account" to StepperReason.ItemPress), log)
        assertEquals(listOf("current step", "upcoming", "upcoming"), stepStates())
        onNodeWithText("review").performClick()
        waitForIdle()
        assertEquals(1, log.size, "a disabled step cannot be reached")
        onNodeWithText("Next", useUnmergedTree = true).assertExists() // from "account" the enabled "plan" is next
    }

    @Test
    fun stepperControlledCanCancelAChange() = runComposeUiTest {
        setContent { Forms2Root { Forms2StepperControlled() } }
        waitForIdle()
        onNodeWithText("Next").performClick()
        waitForIdle()
        onNodeWithText("Current: account", useUnmergedTree = true).assertExists()
        onNodeWithText("Accept terms").performClick()
        onNodeWithText("Next").performClick()
        waitForIdle()
        onNodeWithText("Current: plan", useUnmergedTree = true).assertExists()
    }

    @Test
    fun stepperVerticalUsesUpDownHomeEndAndLoops() = runComposeUiTest {
        setContent { Forms2Root { Forms2StepperVertical() } }
        waitForIdle()
        press(Key.Tab)
        assertEquals(0, focusedIndex("stepper-trigger"), "Tab lands on the current step")
        press(Key.DirectionDown)
        assertEquals(1, focusedIndex("stepper-trigger"))
        press(Key.DirectionRight)
        assertEquals(1, focusedIndex("stepper-trigger"), "the wrong axis does nothing")
        press(Key.MoveEnd)
        assertEquals(2, focusedIndex("stepper-trigger"))
        press(Key.DirectionDown)
        assertEquals(0, focusedIndex("stepper-trigger"), "loop = true wraps")
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf("completed", "current step", "upcoming"), stepStates(), "Enter makes the focused (reachable) step current")
    }

    @Test
    fun stepperControllerReportsWhetherTheMoveWasAllowed() = runComposeUiTest {
        val results = mutableListOf<Boolean?>()
        setContent { Forms2Root { Forms2StepperController(results) } }
        waitForIdle()
        onNodeWithText("Skip to c").performClick()
        onNodeWithText("Advance").performClick()
        waitForIdle()
        assertEquals(listOf<Boolean?>(false, true), results, "c is not reachable from a in linear mode; next() works")
        onNodeWithText("Now: b", useUnmergedTree = true).assertExists()
    }

    @Test
    fun stepperKeepMountedPanelsStayComposedButTakeNoSpace() = runComposeUiTest {
        setContent { Forms2Root { Forms2StepperKeepMounted() } }
        waitForIdle()
        assertEquals(2, slots("stepper-panel").size)
        assertEquals(0, slotAt("stepper-panel", 1).fetchSemanticsNode().size.width)
        assertTrue(slotAt("stepper-panel", 0).fetchSemanticsNode().size.width > 0)
        onNodeWithText("Open b").performClick()
        waitForIdle()
        assertEquals(1, slots("stepper-panel").size.coerceAtLeast(1))
        assertTrue(slotAt("stepper-panel", slots("stepper-panel").lastIndex).fetchSemanticsNode().size.width > 0)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.selectedPage(): String? =
        slots("pagination-link").firstOrNull { it.config.getOrNull(SemanticsProperties.Selected) == true }?.allTexts()?.singleOrNull()

    @Test
    fun paginationBasicSlidesTheWindowAndReportsReasons() = runComposeUiTest {
        val log = mutableListOf<Pair<Int, PaginationReason>>()
        setContent { Forms2Root { Forms2PaginationBasic { p, r -> log += p to r } } }
        waitForIdle()
        assertEquals("[1]", selectedPage())
        assertEquals(listOf("1", "2", "3", "4", "5", "10").size + 1, slots("pagination-link").size + slots("pagination-ellipsis").size)
        assertEquals("current page", slotAt("pagination-link", 0).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        onNodeWithText("Next").performClick()
        onNodeWithText("Last").performClick()
        onNodeWithText("Prev").performClick()
        onNodeWithText("First").performClick()
        waitForIdle()
        assertEquals(
            listOf(
                2 to PaginationReason.NextPress,
                10 to PaginationReason.LastPress,
                9 to PaginationReason.PreviousPress,
                1 to PaginationReason.FirstPress,
            ),
            log,
        )
        onNodeWithText("4").performClick()
        waitForIdle()
        assertEquals(4 to PaginationReason.ItemPress, log.last())
        assertEquals("[4]", selectedPage())
        // Previous is disabled at the first page but stays focusable.
        onNodeWithText("First").performClick()
        waitForIdle()
        assertTrue(slot("pagination-previous").fetchSemanticsNode().config.contains(SemanticsProperties.Disabled))
        slot("pagination-previous").requestFocus()
        slot("pagination-previous").assertIsFocused()
    }

    @Test
    fun paginationKeyboardEnterAndSpaceOnALink() = runComposeUiTest {
        val log = mutableListOf<Pair<Int, PaginationReason>>()
        setContent { Forms2Root { Forms2PaginationBasic { p, r -> log += p to r } } }
        waitForIdle()
        slotAt("pagination-link", 2).requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertEquals(listOf(3 to PaginationReason.ItemPress), log)
        slotAt("pagination-link", 3).requestFocus()
        waitForIdle()
        press(Key.Spacebar)
        assertEquals(4 to PaginationReason.ItemPress, log.last())
    }

    @Test
    fun paginationControlledComputesPagesFromTotalAndExposesTheHref() = runComposeUiTest {
        setContent { Forms2Root { Forms2PaginationControlled() } }
        waitForIdle()
        onNodeWithText("Page 1 of 10", useUnmergedTree = true).assertExists()
        val hrefs = slots("pagination-link").map { it.children.single().config.getOrNull(SemanticsProperties.ContentDescription)?.single() }
        assertEquals(listOf("/items?page=1", "/items?page=2", "/items?page=3", "/items?page=4", "/items?page=5", "/items?page=10"), hrefs)
        onNodeWithText("Next").performClick()
        waitForIdle()
        onNodeWithText("Page 2 of 10", useUnmergedTree = true).assertExists()
    }

    @Test
    fun paginationWindowIsAPureFunction() {
        assertEquals(
            listOf(
                PaginationEntry.Page(1),
                PaginationEntry.EllipsisStart,
                PaginationEntry.Page(5),
                PaginationEntry.Page(6),
                PaginationEntry.Page(7),
                PaginationEntry.EllipsisEnd,
                PaginationEntry.Page(20),
            ),
            Forms2PaginationWindow(),
        )
    }

    @Test
    fun paginationControllerClampsAndReportsNoOps() = runComposeUiTest {
        val results = mutableListOf<Boolean?>()
        setContent { Forms2Root { Forms2PaginationController(results) } }
        waitForIdle()
        onNodeWithText("Go to 4").performClick()
        onNodeWithText("Go to 4").performClick() // already there
        onNodeWithText("Go to last").performClick()
        waitForIdle()
        assertEquals(listOf<Boolean?>(true, false, true), results)
        onNodeWithText("Page 5/5", useUnmergedTree = true).assertExists()
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Compiled examples of the component pages Tabs and Toolbar.
// ---------------------------------------------------------------------------------------------------------------

// region tabs-basic
@Composable
private fun Forms2TabsBasic(onChange: (String?, TabsReason) -> Unit) {
    Tabs<String>(onValueChange = { value, details -> onChange(value, details.reason) }) {
        TabsList {
            Row {
                TabsTab("account", Modifier.padding(8.dp)) { state -> BasicText(if (state.selected) "Account (selected)" else "Account") }
                TabsTab("billing", Modifier.padding(8.dp)) { BasicText("Billing") }
                TabsTab("team", Modifier.padding(8.dp), disabled = true) { BasicText("Team") }
            }
            // An overlay placed over the selected tab; it takes no layout space. Style it like any Box.
            TabsIndicator { Box(Modifier.fillMaxSize().background(Color(0x332196F3))) }
        }
        TabsPanel("account") { BasicText("Account settings") }
        TabsPanel("billing") { BasicText("Billing details") }
        TabsPanel("team") { BasicText("Team members") }
    }
}
// endregion tabs-basic

// region tabs-manual
@Composable
private fun Forms2TabsManual(onChange: (String?, TabsReason) -> Unit) {
    // Manual: arrows only move focus; Enter or Space (or a click) select.
    Tabs<String>(activation = TabsActivation.Manual, onValueChange = { value, details -> onChange(value, details.reason) }) {
        TabsList {
            Row {
                listOf("one", "two", "three").forEach { id -> TabsTab(id, Modifier.padding(8.dp)) { BasicText("Tab $id") } }
            }
        }
        listOf("one", "two", "three").forEach { id -> TabsPanel(id) { BasicText("Panel $id") } }
    }
}
// endregion tabs-manual

// region tabs-vertical
@Composable
private fun Forms2TabsVertical() {
    // orientation = Vertical lays the root out as a Row (list, then panel) and moves with Up/Down.
    Tabs<String>(orientation = Orientation.Vertical, loop = false) {
        TabsList {
            Column {
                listOf("one", "two", "three").forEach { id -> TabsTab(id, Modifier.size(80.dp, 24.dp)) { BasicText("Tab $id") } }
            }
        }
        TabsPanel("one") { BasicText("Panel one") }
    }
}
// endregion tabs-vertical

// region tabs-controlled
private enum class Forms2Section { Profile, Security }

@Composable
private fun Forms2TabsControlled() {
    // Tabs is generic: any non-null type works as the tab value.
    var section by remember { mutableStateOf(Forms2Section.Profile) }
    Column {
        Tabs(
            value = Controlled(section),
            onValueChange = { next, details ->
                // ItemPress, ListNavigation, ItemRemoved or Imperative; cancel() refuses the change.
                if (next != null) section = next
            },
        ) {
            TabsList {
                Row {
                    Forms2Section.entries.forEach { s -> TabsTab(s, Modifier.padding(8.dp)) { BasicText(s.name) } }
                }
            }
            TabsPanel(Forms2Section.Profile) { BasicText("Profile form") }
            TabsPanel(Forms2Section.Security) { BasicText("Security form") }
        }
        BasicText("Selected: $section")
    }
}
// endregion tabs-controlled

// region tabs-keep-mounted
@Composable
private fun Forms2TabsKeepMounted() {
    Tabs<String> {
        TabsList {
            Row {
                TabsTab("a", Modifier.padding(8.dp)) { BasicText("Tab a") }
                TabsTab("b", Modifier.padding(8.dp)) { BasicText("Tab b") }
            }
        }
        // keepMounted: the panel stays composed while another tab is selected (zero size, hidden from accessibility).
        TabsPanel("a", keepMounted = true) {
            var clicks by remember { mutableStateOf(0) } // survives switching to another tab and back
            BasicText("Clicked $clicks times", Modifier.clickable { clicks++ })
        }
        TabsPanel("b") { BasicText("Panel b") }
    }
}
// endregion tabs-keep-mounted

// region tabs-controller
@Composable
private fun Forms2TabsController(results: MutableList<Boolean>) {
    val controller = rememberTabsController<String>()
    Column {
        BasicText("Select b", Modifier.clickable { results += controller.call { it.setValue("b") } == true })
        BasicText("Select disabled", Modifier.clickable { results += controller.call { it.setValue("c") } == true })
        Tabs(controller = controller) {
            TabsList {
                Row {
                    TabsTab("a", Modifier.padding(8.dp)) { BasicText("Tab a") }
                    TabsTab("b", Modifier.padding(8.dp)) { BasicText("Tab b") }
                    TabsTab("c", Modifier.padding(8.dp), disabled = true) { BasicText("Tab c") }
                }
            }
            TabsPanel("a") { BasicText("Panel a") }
            TabsPanel("b") { BasicText("Panel b") }
        }
    }
}
// endregion tabs-controller

// region toolbar-basic
@Composable
private fun Forms2ToolbarBasic(clicks: MutableList<String>, field: TextFieldState) {
    Toolbar(Modifier.padding(4.dp)) {
        ToolbarButton(onClick = { clicks += "save" }, Modifier.padding(4.dp)) { BasicText("Save") }
        // A disabled button stays in the focus order unless focusableWhenDisabled = false.
        ToolbarButton(onClick = { clicks += "undo" }, Modifier.padding(4.dp), disabled = true) { BasicText("Undo") }
        ToolbarSeparator(Modifier.size(1.dp, 16.dp).background(Color.Gray))
        ToolbarGroup {
            MultiToggleGroup<String> {
                Toggle("bold", Modifier.padding(4.dp)) { state -> BasicText(if (state.pressed) "B*" else "B") }
                Toggle("italic", Modifier.padding(4.dp)) { state -> BasicText(if (state.pressed) "I*" else "I") }
            }
        }
        ToolbarInput(field, Modifier.width(80.dp))
        ToolbarLink(onClick = { clicks += "help" }, Modifier.padding(4.dp)) { BasicText("Help") }
    }
}
// endregion toolbar-basic

// region toolbar-disabled-group
@Composable
private fun Forms2ToolbarDisabledGroup(clicks: MutableList<String>) {
    Toolbar {
        ToolbarButton(onClick = { clicks += "open" }, Modifier.padding(4.dp)) { BasicText("Open") }
        // Every item inside is disabled but remains focusable.
        ToolbarGroup(disabled = true) {
            ToolbarButton(onClick = { clicks += "cut" }, Modifier.padding(4.dp)) { BasicText("Cut") }
            ToolbarButton(onClick = { clicks += "copy" }, Modifier.padding(4.dp)) { BasicText("Copy") }
        }
    }
}
// endregion toolbar-disabled-group

// region toolbar-vertical
@Composable
private fun Forms2ToolbarVertical() {
    Toolbar(orientation = Orientation.Vertical, loop = false) {
        listOf("Pen", "Eraser", "Fill").forEach { tool ->
            ToolbarButton(onClick = {}, Modifier.size(60.dp, 20.dp)) { BasicText(tool) }
        }
    }
}
// endregion toolbar-vertical

// region toolbar-custom-item
@Composable
private fun Forms2ToolbarCustomItem() {
    var volume by remember { mutableIntStateOf(5) }
    Toolbar {
        ToolbarButton(onClick = {}, Modifier.padding(4.dp)) { BasicText("Mute") }
        // The control keeps Left/Right for itself (keepKey); Home/End and Tab still belong to the toolbar.
        ToolbarItem(
            keepKey = { event -> event.key == NavKey.ArrowLeft || event.key == NavKey.ArrowRight },
        ) { modifier, _ ->
            Box(
                modifier
                    .padding(4.dp)
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) {
                            false
                        } else if (e.key == Key.DirectionRight) {
                            volume++
                            true
                        } else if (e.key == Key.DirectionLeft) {
                            volume--
                            true
                        } else {
                            false
                        }
                    },
            ) { BasicText("Volume $volume") }
        }
    }
}
// endregion toolbar-custom-item

// region toolbar-controller
@Composable
private fun Forms2ToolbarController() {
    val controller = rememberToolbarController()
    Column {
        BasicText("Focus toolbar", Modifier.clickable { controller.call { it.focus() } })
        Toolbar(controller = controller) {
            ToolbarButton(onClick = {}, Modifier.padding(4.dp)) { BasicText("First") }
            ToolbarButton(onClick = {}, Modifier.padding(4.dp)) { BasicText("Second") }
        }
    }
}
// endregion toolbar-controller

// region toolbar-weight
/** The scope of the toolbar's row, for what wants `Modifier.weight` in it. */
private val LocalForms2ToolbarRow = compositionLocalOf<RowScope?> { null }

@Composable
private fun Forms2ToolbarWeight() {
    Toolbar(
        // The parts have no RowScope: draw the row yourself and hand its scope down.
        render = { modifier, _, content ->
            Row(modifier.fillMaxWidth()) { CompositionLocalProvider(LocalForms2ToolbarRow provides this) { content() } }
        },
    ) {
        val row = checkNotNull(LocalForms2ToolbarRow.current)
        ToolbarButton(onClick = {}) { BasicText("Open") }
        with(row) { Spacer(Modifier.weight(1f)) }
        ToolbarButton(onClick = {}) { BasicText("Help") }
    }
}
// endregion toolbar-weight

@OptIn(ExperimentalTestApi::class)
class SnippetsForms2Nav2Test {
    private fun androidx.compose.ui.test.ComposeUiTest.focusedTab(): Int =
        slots("tabs-tab").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true }

    private fun androidx.compose.ui.test.ComposeUiTest.selectedTab(): Int =
        slots("tabs-tab").indexOfFirst { it.config.getOrNull(SemanticsProperties.Selected) == true }

    @Test
    fun tabsBasicSelectsTheFirstEnabledTabAndArrowsSelectWithAutomaticActivation() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, TabsReason>>()
        setContent { Forms2Root { Forms2TabsBasic { v, r -> log += v to r } } }
        waitForIdle()
        assertEquals(0, selectedTab())
        assertTrue(log.isEmpty(), "the default selection does not call onValueChange")
        onNodeWithText("Account settings", useUnmergedTree = true).assertExists()
        onNodeWithText("Account (selected)", useUnmergedTree = true).assertExists()
        assertTrue(slotAt("tabs-tab", 0).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role) == Role.Tab)
        press(Key.Tab)
        assertEquals(0, focusedTab(), "Tab enters the list on the selected tab")
        press(Key.DirectionRight)
        assertEquals(1, selectedTab())
        assertEquals("Billing details", slot("tabs-panel").fetchSemanticsNode().allTexts().single())
        press(Key.DirectionRight) // the disabled tab takes focus but is never selected
        assertEquals(2, focusedTab())
        assertEquals(1, selectedTab())
        press(Key.DirectionRight) // wraps
        assertEquals(0, focusedTab())
        assertEquals(listOf<Pair<String?, TabsReason>>("billing" to TabsReason.ListNavigation, "account" to TabsReason.ListNavigation), log)
        // The indicator follows the selected tab.
        val tab = slotAt("tabs-tab", 0).fetchSemanticsNode()
        val indicator = slot("tabs-indicator").fetchSemanticsNode()
        assertEquals(tab.size.width, indicator.size.width)
        assertEquals(tab.boundsInRoot.left, indicator.boundsInRoot.left, 1f)
    }

    @Test
    fun tabsManualMovesFocusOnlyAndEnterOrSpaceSelect() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, TabsReason>>()
        setContent { Forms2Root { Forms2TabsManual { v, r -> log += v to r } } }
        waitForIdle()
        press(Key.Tab)
        press(Key.DirectionRight)
        assertEquals(1, focusedTab())
        assertEquals(0, selectedTab())
        assertTrue(log.isEmpty())
        press(Key.Enter)
        assertEquals(1, selectedTab())
        press(Key.DirectionRight)
        press(Key.Spacebar)
        assertEquals(2, selectedTab())
        assertEquals(listOf<Pair<String?, TabsReason>>("two" to TabsReason.ItemPress, "three" to TabsReason.ItemPress), log)
    }

    @Test
    fun tabsVerticalUsesUpDownAndStopsWithoutLoop() = runComposeUiTest {
        setContent { Forms2Root { Forms2TabsVertical() } }
        waitForIdle()
        press(Key.Tab)
        press(Key.DirectionRight)
        assertEquals(0, focusedTab(), "the wrong axis does nothing")
        press(Key.DirectionDown)
        assertEquals(1, selectedTab())
        press(Key.MoveEnd)
        assertEquals(2, selectedTab())
        press(Key.DirectionDown)
        assertEquals(2, focusedTab(), "loop = false stops at the end")
        press(Key.MoveHome)
        assertEquals(0, selectedTab())
    }

    @Test
    fun tabsControlledWorksWithAnyValueType() = runComposeUiTest {
        setContent { Forms2Root { Forms2TabsControlled() } }
        waitForIdle()
        onNodeWithText("Selected: Profile", useUnmergedTree = true).assertExists()
        onNodeWithText("Security").performClick()
        waitForIdle()
        onNodeWithText("Selected: Security", useUnmergedTree = true).assertExists()
        onNodeWithText("Security form", useUnmergedTree = true).assertExists()
    }

    @Test
    fun tabsKeepMountedPanelStaysComposedButHidden() = runComposeUiTest {
        setContent { Forms2Root { Forms2TabsKeepMounted() } }
        waitForIdle()
        assertEquals(1, slots("tabs-panel").size)
        assertTrue(slotAt("tabs-panel", 0).fetchSemanticsNode().size.width > 0)
        onNodeWithText("Tab b").performClick()
        waitForIdle()
        assertEquals(2, slots("tabs-panel").size, "panel a is still composed")
        val hidden = slotAt("tabs-panel", 0).fetchSemanticsNode()
        assertEquals(0, hidden.size.width, "and takes no space")
        assertTrue(hidden.config.contains(SemanticsProperties.HideFromAccessibility), "and is hidden from accessibility")
        onNodeWithText("Panel b", useUnmergedTree = true).assertExists()
    }

    @Test
    fun tabsKeepMountedPanelKeepsItsRememberedState() = runComposeUiTest {
        setContent { Forms2Root { Forms2TabsKeepMounted() } }
        waitForIdle()
        onNodeWithText("Clicked 0 times").performClick()
        onNodeWithText("Tab b").performClick()
        waitForIdle()
        onNodeWithText("Tab a").performClick()
        waitForIdle()
        onNodeWithText("Clicked 1 times").assertExists()
    }

    @Test
    fun tabsControllerRefusesDisabledTabs() = runComposeUiTest {
        val results = mutableListOf<Boolean>()
        setContent { Forms2Root { Forms2TabsController(results) } }
        waitForIdle()
        onNodeWithText("Select b").performClick()
        onNodeWithText("Select disabled").performClick()
        waitForIdle()
        assertEquals(listOf(true, false), results)
        assertEquals(1, selectedTab())
    }

    private fun androidx.compose.ui.test.ComposeUiTest.focusedSlot(): String? = focusedNode()?.slotName()

    @Test
    fun toolbarWithItsOwnRowPushesTheLastItemToTheEnd() = runComposeUiTest {
        setContent { Forms2Root { Box(Modifier.width(400.dp)) { Forms2ToolbarWeight() } } }
        waitForIdle()
        val bar = slot("toolbar").fetchSemanticsNode().boundsInRoot
        val help = slotAt("toolbar-button", 1).fetchSemanticsNode().boundsInRoot
        assertEquals(bar.right, help.right, 1f)
        assertEquals(400f * density.density, bar.width, 1f)
        press(Key.Tab)
        press(Key.DirectionRight)
        assertEquals("toolbar-button", focusedSlot())
    }

    @Test
    fun toolbarIsOneTabStopAndArrowsWalkMixedItemsWithoutPressing() = runComposeUiTest {
        val clicks = mutableListOf<String>()
        val field = TextFieldState("hi")
        setContent { Forms2Root { Column { Forms2ToolbarBasic(clicks, field); Box(Modifier.size(10.dp).focusable()) } } }
        waitForIdle()
        press(Key.Tab)
        assertEquals("toolbar-button", focusedSlot())
        press(Key.Enter)
        assertEquals(listOf("save"), clicks)
        val order = mutableListOf<String?>()
        repeat(5) {
            press(Key.DirectionRight)
            order += focusedSlot()
        }
        assertEquals(listOf<String?>("toolbar-button", "toggle", "toggle", "toolbar-input", "toolbar-link"), order)
        assertEquals(listOf("save"), clicks, "arrows only move focus: the disabled Undo and the toggles were not pressed")
        press(Key.Enter) // Enter follows the focused link
        assertEquals(listOf("save", "help"), clicks)
        press(Key.Spacebar) // Space does not follow a link
        assertEquals(2, clicks.size)
        press(Key.Tab)
        assertEquals(null, focusedSlot()?.takeIf { it.startsWith("toolbar") }, "Tab leaves the toolbar")
        press(Key.Tab, shift = true)
        assertEquals("toolbar-link", focusedSlot(), "Shift+Tab returns to the last focused item")
    }

    @Test
    fun toolbarToggleInsideAGroupIsPressedWithSpace() = runComposeUiTest {
        setContent { Forms2Root { Forms2ToolbarBasic(mutableListOf(), TextFieldState("")) } }
        waitForIdle()
        press(Key.Tab)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        assertEquals("toggle", focusedSlot())
        onNodeWithText("B", useUnmergedTree = true).assertExists()
        press(Key.Spacebar)
        onNodeWithText("B*", useUnmergedTree = true).assertExists()
    }

    @Test
    fun toolbarInputKeepsHomeEndAndCaretArrowsUntilTheEdge() = runComposeUiTest {
        val field = TextFieldState("ab")
        setContent { Forms2Root { Forms2ToolbarBasic(mutableListOf(), field) } }
        waitForIdle()
        press(Key.Tab)
        repeat(4) { press(Key.DirectionRight) }
        assertEquals("toolbar-input", focusedSlot())
        press(Key.MoveHome) // stays with the caret
        assertEquals("toolbar-input", focusedSlot())
        press(Key.DirectionRight) // caret moves inside the text
        assertEquals("toolbar-input", focusedSlot())
        press(Key.DirectionRight)
        assertEquals("toolbar-input", focusedSlot())
        press(Key.DirectionRight) // collapsed caret at the end: the arrow leaves the field
        assertEquals("toolbar-link", focusedSlot())
        press(Key.DirectionLeft)
        assertEquals("toolbar-input", focusedSlot())
    }

    @Test
    fun toolbarDisabledGroupKeepsItsItemsFocusableButInert() = runComposeUiTest {
        val clicks = mutableListOf<String>()
        setContent { Forms2Root { Forms2ToolbarDisabledGroup(clicks) } }
        waitForIdle()
        press(Key.Tab)
        press(Key.DirectionRight)
        assertEquals("toolbar-button", focusedSlot())
        assertEquals(true, focusedNode()!!.config.contains(SemanticsProperties.Disabled))
        press(Key.Enter)
        assertTrue(clicks.isEmpty())
        press(Key.DirectionLeft)
        press(Key.Enter)
        assertEquals(listOf("open"), clicks)
    }

    @Test
    fun toolbarVerticalUsesUpDownAndStopsWithoutLoop() = runComposeUiTest {
        setContent { Forms2Root { Forms2ToolbarVertical() } }
        waitForIdle()
        press(Key.Tab)
        press(Key.DirectionRight)
        assertEquals(0, slots("toolbar-button").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true })
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        assertEquals(2, slots("toolbar-button").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true })
        press(Key.MoveHome)
        assertEquals(0, slots("toolbar-button").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true })
    }

    @Test
    fun toolbarCustomItemKeepsItsOwnKeys() = runComposeUiTest {
        setContent { Forms2Root { Forms2ToolbarCustomItem() } }
        waitForIdle()
        press(Key.Tab)
        press(Key.DirectionRight)
        assertEquals("toolbar-item", focusedSlot())
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        onNodeWithText("Volume 7", useUnmergedTree = true).assertExists()
        assertEquals("toolbar-item", focusedSlot(), "Left/Right are kept by the control")
        press(Key.MoveHome)
        assertEquals("toolbar-button", focusedSlot())
    }

    @Test
    fun toolbarControllerFocusesTheTabStop() = runComposeUiTest {
        setContent { Forms2Root { Forms2ToolbarController() } }
        waitForIdle()
        onNodeWithText("Focus toolbar").performClick()
        waitForIdle()
        assertEquals("toolbar-button", focusedSlot())
        assertEquals(0, slots("toolbar-button").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true })
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Compiled examples of the component pages Collapsible and Accordion.
// ---------------------------------------------------------------------------------------------------------------

// region collapsible-basic
@Composable
private fun Forms2CollapsibleBasic(onChange: (Boolean, CollapsibleReason) -> Unit) {
    Collapsible(onOpenChange = { open, details -> onChange(open, details.reason) }) {
        // The root is a Box: stack the trigger and the panel yourself.
        Column {
            CollapsibleTrigger(Modifier.padding(4.dp)) { state -> BasicText(if (state.open) "Hide details" else "Show details") }
            CollapsiblePanel { BasicText("The panel content") }
        }
    }
}
// endregion collapsible-basic

// region collapsible-controlled
@Composable
private fun Forms2CollapsibleControlled(completed: MutableList<Boolean>) {
    var open by remember { mutableStateOf(false) }
    Column {
        BasicText(if (open) "Close from outside" else "Open from outside", Modifier.clickable { open = !open })
        Collapsible(
            open = open,
            onOpenChange = { next, _ -> open = next },
            onOpenChangeComplete = { completed += it }, // after the change was applied
        ) {
            Column {
                CollapsibleTrigger { BasicText("Trigger") }
                CollapsiblePanel { BasicText("Controlled panel") }
            }
        }
    }
}
// endregion collapsible-controlled

// region collapsible-disabled
@Composable
private fun Forms2CollapsibleDisabled() {
    Collapsible(disabled = true, defaultOpen = false) {
        Column {
            // A disabled trigger ignores clicks and Enter/Space and is exposed as disabled.
            CollapsibleTrigger { BasicText("Locked") }
            CollapsiblePanel { BasicText("Hidden content") }
        }
    }
}
// endregion collapsible-disabled

// region collapsible-focus
@Composable
private fun Forms2CollapsibleFocus() {
    var open by remember { mutableStateOf(true) }
    Collapsible(open = open, onOpenChange = { next, _ -> open = next }) {
        Column {
            CollapsibleTrigger { BasicText("Toggle") }
            CollapsiblePanel {
                // Closing while focus is inside the panel returns focus to the trigger.
                BasicText("Close panel", Modifier.clickable { open = false })
            }
        }
    }
}
// endregion collapsible-focus

// region collapsible-keep-mounted
@Composable
private fun Forms2CollapsibleKeepMounted() {
    Collapsible {
        Column {
            CollapsibleTrigger { BasicText("Toggle counter") }
            // keepMounted: composed while closed too (state survives); read state.open to hide it yourself.
            CollapsiblePanel(keepMounted = true) { state ->
                var count by remember { mutableIntStateOf(0) }
                if (state.open) BasicText("Count $count", Modifier.clickable { count++ })
            }
        }
    }
}
// endregion collapsible-keep-mounted

// region collapsible-controller
@Composable
private fun Forms2CollapsibleController(results: MutableList<Boolean?>) {
    val controller = rememberCollapsibleController()
    Column {
        BasicText("Open", Modifier.clickable { results += controller.call { it.open() } })
        BasicText("Toggle", Modifier.clickable { results += controller.call { it.toggle() } })
        Collapsible(controller = controller) {
            Column {
                CollapsibleTrigger { BasicText("Trigger") }
                CollapsiblePanel { BasicText("Panel") }
            }
        }
    }
}
// endregion collapsible-controller

// region accordion-basic
@Composable
private fun Forms2AccordionBasic(onChange: (String?, AccordionReason) -> Unit) {
    val questions = listOf("one" to "What is ui-sdk?", "two" to "Is it styled?", "three" to "Does it run on desktop?")
    // Single mode (default): opening an item closes the others; collapsible = true lets the open one close.
    Accordion<String>(defaultValue = "one", onValueChange = { value, details -> onChange(value, details.reason) }) {
        questions.forEach { (id, question) ->
            AccordionItem(id) {
                AccordionHeader { AccordionTrigger(Modifier.padding(4.dp)) { BasicText(question) } }
                AccordionPanel { BasicText("Answer $id") }
            }
        }
    }
}
// endregion accordion-basic

// region accordion-multiple
@Composable
private fun Forms2AccordionMultiple() {
    MultiAccordion<String> { state ->
        listOf("a", "b", "c").forEach { id ->
            AccordionItem(id, disabled = id == "c") { item ->
                AccordionHeader { AccordionTrigger { BasicText("Section $id${if (item.open) " (open)" else ""}") } }
                AccordionPanel { BasicText("Body $id") }
            }
        }
        BasicText("Open: ${state.value.joinToString()}")
    }
}
// endregion accordion-multiple

// region accordion-not-collapsible
@Composable
private fun Forms2AccordionNotCollapsible() {
    // collapsible = false: exactly one item stays open; the open item's trigger is exposed as disabled.
    Accordion<String>(defaultValue = "a", collapsible = false) {
        listOf("a", "b").forEach { id ->
            AccordionItem(id) {
                AccordionHeader { AccordionTrigger { BasicText("Item $id") } }
                AccordionPanel { BasicText("Body $id") }
            }
        }
    }
}
// endregion accordion-not-collapsible

// region accordion-controlled
@Composable
private fun Forms2AccordionControlled(onItem: (String, Boolean) -> Unit) {
    var open by remember { mutableStateOf<String?>(null) }
    Accordion<String>(
        value = Controlled(open),
        onValueChange = { next, details ->
            // Runs after the item's own onOpenChange; cancel() in either refuses the change.
            if (next == "locked") details.cancel() else open = next
        },
    ) {
        listOf("free", "locked").forEach { id ->
            AccordionItem(id, onOpenChange = { isOpen, _ -> onItem(id, isOpen) }) {
                AccordionHeader { AccordionTrigger { BasicText("Item $id") } }
                AccordionPanel { BasicText("Body $id") }
            }
        }
    }
}
// endregion accordion-controlled

// region accordion-keep-mounted
@Composable
private fun Forms2AccordionKeepMounted() {
    // keepMounted keeps closed panels composed (zero size, hidden from accessibility). It can be set per panel as well.
    Accordion<String>(keepMounted = true) {
        listOf("a", "b").forEach { id ->
            AccordionItem(id) {
                AccordionHeader { AccordionTrigger { BasicText("Item $id") } }
                AccordionPanel {
                    var clicks by remember { mutableStateOf(0) } // survives closing and reopening
                    BasicText("$id clicked $clicks times", Modifier.clickable { clicks++ })
                }
            }
        }
    }
}
// endregion accordion-keep-mounted

// region accordion-controller
@Composable
private fun Forms2AccordionController(results: MutableList<Boolean>) {
    val controller = rememberMultiAccordionController<String>()
    Column {
        BasicText("Open all", Modifier.clickable { results += controller.call { it.openAll() } == true })
        BasicText("Close all", Modifier.clickable { results += controller.call { it.closeAll() } == true })
        BasicText("Toggle b", Modifier.clickable { results += controller.call { it.toggle("b") } == true })
        MultiAccordion(controller = controller) {
            listOf("a", "b").forEach { id ->
                AccordionItem(id) {
                    AccordionHeader { AccordionTrigger { BasicText("Item $id") } }
                    AccordionPanel { BasicText("Body $id") }
                }
            }
        }
    }
}
// endregion accordion-controller

@OptIn(ExperimentalTestApi::class)
class SnippetsForms2LayoutTest {
    private fun androidx.compose.ui.test.ComposeUiTest.panelTexts(): List<String> = slots("accordion-panel").flatMap { it.allTexts() }

    private fun androidx.compose.ui.test.ComposeUiTest.panelExists(text: String): Boolean =
        onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun collapsibleBasicTogglesWithClickEnterAndSpaceAndReportsReasons() = runComposeUiTest {
        val log = mutableListOf<Pair<Boolean, CollapsibleReason>>()
        setContent { Forms2Root { Forms2CollapsibleBasic { o, r -> log += o to r } } }
        waitForIdle()
        assertTrue(!panelExists("The panel content"))
        assertEquals("Collapsed", slot("collapsible-trigger").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        onNodeWithText("Show details").performClick()
        waitForIdle()
        assertTrue(panelExists("The panel content"))
        assertEquals("Expanded", slot("collapsible-trigger").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        press(Key.Tab)
        slot("collapsible-trigger").assertIsFocused()
        press(Key.Enter)
        assertTrue(!panelExists("The panel content"))
        press(Key.Spacebar)
        assertTrue(panelExists("The panel content"))
        assertEquals(listOf(true, false, true), log.map { it.first })
        assertTrue(log.all { it.second == CollapsibleReason.TriggerPress })
    }

    @Test
    fun collapsibleControlledFollowsYourStateAndCompletesAfterTheChange() = runComposeUiTest {
        val completed = mutableListOf<Boolean>()
        setContent { Forms2Root { Forms2CollapsibleControlled(completed) } }
        waitForIdle()
        assertTrue(completed.isEmpty(), "no completion callback on mount")
        onNodeWithText("Open from outside").performClick()
        waitForIdle()
        assertTrue(panelExists("Controlled panel"))
        onNodeWithText("Trigger").performClick() // closes through onOpenChange
        waitForIdle()
        assertTrue(!panelExists("Controlled panel"))
        assertEquals(listOf(true, false), completed)
    }

    @Test
    fun collapsibleDisabledIgnoresPressAndIsExposedAsDisabled() = runComposeUiTest {
        setContent { Forms2Root { Forms2CollapsibleDisabled() } }
        waitForIdle()
        assertTrue(slot("collapsible-trigger").fetchSemanticsNode().config.contains(SemanticsProperties.Disabled))
        onNodeWithText("Locked").performClick()
        waitForIdle()
        assertTrue(!panelExists("Hidden content"))
    }

    @Test
    fun collapsibleClosingWithFocusInsideReturnsFocusToTheTrigger() = runComposeUiTest {
        setContent { Forms2Root { Forms2CollapsibleFocus() } }
        waitForIdle()
        onNodeWithText("Close panel", useUnmergedTree = true).requestFocus()
        waitForIdle()
        onNodeWithText("Close panel", useUnmergedTree = true).assertIsFocused()
        press(Key.Enter)
        waitForIdle()
        assertTrue(!panelExists("Close panel"))
        slot("collapsible-trigger").assertIsFocused()
    }

    @Test
    fun collapsibleKeepMountedKeepsTheStateWhileClosed() = runComposeUiTest {
        setContent { Forms2Root { Forms2CollapsibleKeepMounted() } }
        waitForIdle()
        assertEquals(1, slots("collapsible-panel").size, "composed while closed")
        onNodeWithText("Toggle counter").performClick()
        waitForIdle()
        onNodeWithText("Count 0", useUnmergedTree = true).performClick()
        waitForIdle()
        onNodeWithText("Count 1", useUnmergedTree = true).assertExists()
        onNodeWithText("Toggle counter").performClick()
        waitForIdle()
        onNodeWithText("Toggle counter").performClick()
        waitForIdle()
        onNodeWithText("Count 1", useUnmergedTree = true).assertExists()
    }

    @Test
    fun collapsibleControllerReturnsWhetherTheChangeWasApplied() = runComposeUiTest {
        val results = mutableListOf<Boolean?>()
        setContent { Forms2Root { Forms2CollapsibleController(results) } }
        waitForIdle()
        onNodeWithText("Open").performClick()
        waitForIdle()
        assertTrue(panelExists("Panel"))
        onNodeWithText("Toggle").performClick()
        waitForIdle()
        assertTrue(!panelExists("Panel"))
        assertEquals(listOf<Boolean?>(true, true), results)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.triggerStates(): List<String?> =
        slots("accordion-trigger").map { it.config.getOrNull(SemanticsProperties.StateDescription) }

    @Test
    fun accordionSingleModeClosesTheOthersAndEnterSpaceToggle() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, AccordionReason>>()
        setContent { Forms2Root { Forms2AccordionBasic { v, r -> log += v to r } } }
        waitForIdle()
        assertEquals(listOf("expanded", "collapsed", "collapsed"), triggerStates())
        assertEquals(listOf("Answer one"), panelTexts())
        assertTrue(slotAt("accordion-header", 0).fetchSemanticsNode().config.contains(SemanticsProperties.Heading))
        onNodeWithText("Is it styled?").performClick()
        waitForIdle()
        assertEquals(listOf("collapsed", "expanded", "collapsed"), triggerStates())
        assertEquals(listOf("Answer two"), panelTexts())
        press(Key.Tab)
        slotAt("accordion-trigger", 0).assertIsFocused()
        press(Key.Tab) // arrows do nothing; Tab visits every trigger
        slotAt("accordion-trigger", 1).assertIsFocused()
        press(Key.DirectionDown)
        slotAt("accordion-trigger", 1).assertIsFocused()
        press(Key.Enter) // closes the open item (collapsible by default)
        assertEquals(emptyList(), panelTexts())
        press(Key.Tab)
        press(Key.Spacebar)
        assertEquals(listOf("Answer three"), panelTexts())
        assertEquals(
            listOf(
                "two" to AccordionReason.TriggerPress,
                null to AccordionReason.TriggerPress,
                "three" to AccordionReason.TriggerPress,
            ),
            log,
        )
    }

    @Test
    fun accordionMultipleKeepsSeveralOpenAndDisabledItemsStayClosed() = runComposeUiTest {
        setContent { Forms2Root { Forms2AccordionMultiple() } }
        waitForIdle()
        onNodeWithText("Section a").performClick()
        onNodeWithText("Section b").performClick()
        onNodeWithText("Section c").performClick()
        waitForIdle()
        assertEquals(listOf("Body a", "Body b"), panelTexts())
        onNodeWithText("Open: a, b", useUnmergedTree = true).assertExists()
        assertTrue(slotAt("accordion-trigger", 2).fetchSemanticsNode().config.contains(SemanticsProperties.Disabled))
    }

    @Test
    fun accordionNotCollapsibleKeepsOneItemOpen() = runComposeUiTest {
        setContent { Forms2Root { Forms2AccordionNotCollapsible() } }
        waitForIdle()
        assertTrue(slotAt("accordion-trigger", 0).fetchSemanticsNode().config.contains(SemanticsProperties.Disabled), "the open item's trigger is disabled")
        onNodeWithText("Item a").performClick()
        waitForIdle()
        assertEquals(listOf("Body a"), panelTexts())
        onNodeWithText("Item b").performClick()
        waitForIdle()
        assertEquals(listOf("Body b"), panelTexts())
    }

    @Test
    fun accordionControlledCanCancelAndItemCallbackRunsFirst() = runComposeUiTest {
        val items = mutableListOf<Pair<String, Boolean>>()
        setContent { Forms2Root { Forms2AccordionControlled { id, open -> items += id to open } } }
        waitForIdle()
        onNodeWithText("Item free").performClick()
        waitForIdle()
        assertEquals(listOf("Body free"), panelTexts())
        onNodeWithText("Item locked").performClick()
        waitForIdle()
        assertEquals(listOf("Body free"), panelTexts(), "onValueChange canceled the change")
        assertEquals(listOf("free" to true, "free" to false, "locked" to true), items, "the closing sibling hears it too")
    }

    @Test
    fun accordionKeepMountedKeepsClosedPanelsComposedButHidden() = runComposeUiTest {
        setContent { Forms2Root { Forms2AccordionKeepMounted() } }
        waitForIdle()
        assertEquals(2, slots("accordion-panel").size)
        val hidden = slotAt("accordion-panel", 0).fetchSemanticsNode()
        assertEquals(0, hidden.size.width)
        assertTrue(hidden.config.contains(SemanticsProperties.HideFromAccessibility))
    }

    @Test
    fun accordionKeepMountedPanelKeepsItsRememberedState() = runComposeUiTest {
        setContent { Forms2Root { Forms2AccordionKeepMounted() } }
        waitForIdle()
        onNodeWithText("Item a").performClick()
        waitForIdle()
        onNodeWithText("a clicked 0 times").performClick()
        onNodeWithText("Item a").performClick()
        waitForIdle()
        onNodeWithText("Item a").performClick()
        waitForIdle()
        onNodeWithText("a clicked 1 times").assertExists()
    }

    @Test
    fun accordionControllerOpensAndClosesItems() = runComposeUiTest {
        val results = mutableListOf<Boolean>()
        setContent { Forms2Root { Forms2AccordionController(results) } }
        waitForIdle()
        onNodeWithText("Open all").performClick()
        waitForIdle()
        assertEquals(listOf("Body a", "Body b"), panelTexts())
        onNodeWithText("Toggle b").performClick()
        waitForIdle()
        assertEquals(listOf("Body a"), panelTexts())
        onNodeWithText("Close all").performClick()
        waitForIdle()
        assertEquals(emptyList(), panelTexts())
        onNodeWithText("Close all").performClick() // nothing left to close
        waitForIdle()
        assertEquals(listOf(true, true, true, false), results)
    }
}

/** Backs claims of the pages that no example shows directly (limits, RTL, disabled controller). */
@OptIn(ExperimentalTestApi::class)
class SnippetsForms2ExtraTest {
    @Test
    fun paginationDisabledStillLetsTheControllerPage() = runComposeUiTest {
        val controller = Controller<com.mikepenz.uisdk.components.pagination.PaginationApi>()
        setContent { Forms2Root { Pagination(pageCount = 5, disabled = true, controller = controller) { BasicText("x") } } }
        waitForIdle()
        assertEquals(true, controller.call { it.setPage(3) })
        waitForIdle()
        assertEquals(3, controller.call { it.page })
    }

    @Test
    fun stepperSwapsLeftAndRightInRtl() = runComposeUiTest {
        setContent {
            Forms2Root {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl,
                ) { Forms2StepperLinear(emptySet()) }
            }
        }
        waitForIdle()
        press(Key.Tab)
        val focused = { slots("stepper-trigger").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true } }
        assertEquals(0, focused())
        press(Key.DirectionLeft)
        assertEquals(1, focused(), "Left moves forward in a right-to-left layout")
        press(Key.DirectionRight)
        assertEquals(0, focused())
    }

    @Test
    fun fileInputListKeysMoveWithArrowsHomeAndEnd() = runComposeUiTest {
        setContent {
            Forms2Root {
                Forms2FileInputBasic({ listOf("a", "b", "c").map { FileEntry("$it.png", 5, "image/png") } }) { _, _ -> }
            }
        }
        waitForIdle()
        onNodeWithText("Choose files").performClick()
        waitForIdle()
        slotAt("file-input-item", 0).requestFocus()
        waitForIdle()
        val focused = { slots("file-input-item").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true } }
        press(Key.MoveEnd)
        assertEquals(2, focused())
        press(Key.DirectionUp)
        assertEquals(1, focused())
        press(Key.MoveHome)
        assertEquals(0, focused())
        press(Key.Delete)
        assertEquals(2, slots("file-input-item").size)
    }
}
