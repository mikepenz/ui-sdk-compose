package com.mikepenz.uisdk.components.contract

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.accordion.AccordionApi
import com.mikepenz.uisdk.components.accordion.AccordionReason
import com.mikepenz.uisdk.components.accordion.rememberAccordionController
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.collapsible.CollapsibleApi
import com.mikepenz.uisdk.components.collapsible.CollapsibleReason
import com.mikepenz.uisdk.components.collapsible.rememberCollapsibleController
import com.mikepenz.uisdk.components.pagination.Pagination
import com.mikepenz.uisdk.components.pagination.PaginationApi
import com.mikepenz.uisdk.components.pagination.PaginationReason
import com.mikepenz.uisdk.components.pagination.rememberPaginationController
import com.mikepenz.uisdk.components.stepper.Stepper
import com.mikepenz.uisdk.components.stepper.StepperApi
import com.mikepenz.uisdk.components.stepper.StepperReason
import com.mikepenz.uisdk.components.stepper.rememberStepperController
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.tabs.TabsApi
import com.mikepenz.uisdk.components.tabs.TabsReason
import com.mikepenz.uisdk.components.tabs.rememberTabsController
import com.mikepenz.uisdk.core.change.Controller
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ControllerReasonsTest {
    @Test
    fun writesReportTheReasonTheyAreGiven() = runComposeUiTest {
        lateinit var collapsible: Controller<CollapsibleApi>
        lateinit var stepper: Controller<StepperApi>
        lateinit var pagination: Controller<PaginationApi>
        lateinit var tabs: Controller<TabsApi<String>>
        lateinit var accordion: Controller<AccordionApi<String>>
        val reasons = mutableListOf<Any>()
        setContent {
            collapsible = rememberCollapsibleController()
            stepper = rememberStepperController()
            pagination = rememberPaginationController()
            tabs = rememberTabsController()
            accordion = rememberAccordionController()
            Column {
                Collapsible(controller = collapsible, onOpenChange = { _, d -> reasons += d.reason }) {}
                Stepper(defaultValue = "a", linear = false, controller = stepper, onValueChange = { _, d -> reasons += d.reason }) {
                    StepperList {
                        StepperItem("a") {}
                        StepperItem("b") {}
                    }
                }
                Pagination(pageCount = 3, controller = pagination, onPageChange = { _, d -> reasons += d.reason }) {}
                Tabs(defaultValue = "a", controller = tabs, onValueChange = { _, d -> reasons += d.reason }) {
                    TabsList {
                        TabsTab("a") {}
                        TabsTab("b") {}
                    }
                }
                Accordion(controller = accordion, onValueChange = { _, d -> reasons += d.reason }) {
                    AccordionItem("a") {}
                }
            }
        }
        waitForIdle()
        collapsible.target!!.open(CollapsibleReason.TriggerPress)
        stepper.target!!.next(StepperReason.NextPress)
        pagination.target!!.next(PaginationReason.NextPress)
        tabs.target!!.setValue("b", TabsReason.ItemPress)
        accordion.target!!.open("a", AccordionReason.TriggerPress)
        waitForIdle()
        assertEquals(
            listOf<Any>(
                CollapsibleReason.TriggerPress,
                StepperReason.NextPress,
                PaginationReason.NextPress,
                TabsReason.ItemPress,
                AccordionReason.TriggerPress,
            ),
            reasons,
        )
    }

    @Test
    fun disabledTriggersCanStayInTheTabOrder() = runComposeUiTest {
        setContent {
            Column {
                Collapsible(disabled = true) {
                    CollapsibleTrigger(Modifier.testTag("trigger"), focusableWhenDisabled = true) { Box(Modifier.size(10.dp)) }
                }
                Stepper(defaultValue = "a") {
                    StepperList {
                        StepperItem("a") {}
                    }
                    StepperPrevious(Modifier.testTag("previous"), focusableWhenDisabled = true) { Box(Modifier.size(10.dp)) }
                }
            }
        }
        onNodeWithTag("trigger").performSemanticsAction(SemanticsActions.RequestFocus).assertIsFocused()
        onNodeWithTag("previous").performSemanticsAction(SemanticsActions.RequestFocus).assertIsFocused()
    }
}
