package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.button.ButtonType
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.field.FieldSet
import com.mikepenz.uisdk.components.fileinput.FileInput
import com.mikepenz.uisdk.components.fileinput.FileInputTrigger
import com.mikepenz.uisdk.components.fileinput.LocalFilePlatform
import com.mikepenz.uisdk.components.fileinput.fileDropTarget
import com.mikepenz.uisdk.components.fileinput.filePasteTarget
import com.mikepenz.uisdk.components.fileinput.rememberFileInputController
import com.mikepenz.uisdk.components.fileinput.rememberFilePlatform
import com.mikepenz.uisdk.components.form.Form
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.rememberForm
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.numberinput.NumberInputScrubArea
import com.mikepenz.uisdk.components.numberinput.rememberNumberInputController
import com.mikepenz.uisdk.components.passwordinput.PasswordAutoComplete
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.progress.Progress
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.switch.SwitchReason
import com.mikepenz.uisdk.components.switch.rememberSwitchController
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.components.tokeninput.TokenPosition
import com.mikepenz.uisdk.components.tokeninput.rememberTokenInputController
import com.mikepenz.uisdk.components.tokeninput.rememberTokenInputEditorAdapter
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenCodec
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.sample.description
import com.mikepenz.uisdk.sample.hasSlot
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals

// region p3-form-basic
@Composable
fun P3FormBasic() {
    var submitted by remember { mutableStateOf("") }
    Form(onSubmit = { data -> submitted = "Signed up ${data["email"]}" }) {
        Column {
            Field(name = "email") {
                Column {
                    FieldLabel(text = "Email")
                    Input(Modifier.size(200.dp, 24.dp), required = true)
                    FieldError(message = "Enter your email") { BasicText("Enter your email") }
                }
            }
            Checkbox(Modifier.size(20.dp).background(Color.LightGray), name = "news") { CheckboxIndicator {} }
            Row {
                Button(onClick = null, type = ButtonType.Submit) { BasicText("Sign up") }
                Button(onClick = null, type = ButtonType.Reset) { BasicText("Reset") }
            }
            BasicText(submitted)
        }
    }
}
// endregion p3-form-basic

// region p3-form-restore
@Composable
fun P3FormRestore() {
    val form = rememberForm()
    var draft by remember { mutableStateOf(emptyMap<String, Any?>()) }
    Form(state = form) {
        Column {
            Input(Modifier.size(200.dp, 24.dp), name = "title")
            Button(onClick = { draft = form.data().entries.associate { it.name to it.value } }) { BasicText("Save draft") }
            Button(onClick = { form.restore(draft) }) { BasicText("Restore draft") }
        }
    }
}
// endregion p3-form-restore

// region p3-form-custom-control
@Composable
fun P3FormCustomControl() {
    var color by remember { mutableStateOf("red") }
    var sent by remember { mutableStateOf("") }
    Form(onSubmit = { sent = "Sent ${it["color"]}" }) {
        Column {
            // Submits, resets and restores a control of your own.
            FormControlEffect(
                values = { listOf(color) },
                name = "color",
                onReset = { color = "red" },
                onRestore = { color = it.firstOrNull() as? String ?: "red" },
            )
            Button(onClick = { color = "blue" }) { BasicText(color) }
            Button(onClick = null, type = ButtonType.Submit) { BasicText("Send") }
            BasicText(sent)
        }
    }
}
// endregion p3-form-custom-control

// region p3-field-groups
@Composable
fun P3FieldGroups() {
    Column {
        // The field names the group, describes it and passes it its disabled and invalid state.
        Field(name = "plan") {
            Column {
                FieldLabel(text = "Plan")
                RadioGroup<String>(defaultValue = "free") {
                    Column {
                        Radio("free", Modifier.size(20.dp).background(Color.LightGray)) {}
                        Radio("pro", Modifier.size(20.dp).background(Color.LightGray)) {}
                    }
                }
            }
        }
        // In a FieldSet the legend names the group.
        FieldSet {
            FieldLegend(text = "Toppings")
            CheckboxGroup<String>(name = "toppings") {
                Column {
                    Checkbox(Modifier.size(20.dp).background(Color.LightGray), value = "cheese") {}
                    Checkbox(Modifier.size(20.dp).background(Color.LightGray), value = "basil") {}
                }
            }
        }
    }
}
// endregion p3-field-groups

// region p3-progress-format
@Composable
fun P3ProgressFormat() {
    Progress(value = 3.0, max = 8.0, formatValue = { "${it.toInt()} of 8 files" }) { info ->
        Column {
            ProgressLabel(text = "Upload")
            BasicText(info.text)
            ProgressTrack(Modifier.size(200.dp, 8.dp)) { ProgressIndicator(Modifier.background(Color.Gray)) }
        }
    }
}
// endregion p3-progress-format

// region p3-slider-format
@Composable
fun P3SliderFormat() {
    Slider(defaultValue = 90.0, max = 240.0, formatValue = { "${it.toInt() / 60} h ${it.toInt() % 60} min" }) {
        Column {
            SliderValue { BasicText(it.text) }
            SliderControl(Modifier.size(200.dp, 24.dp)) {
                SliderTrack(Modifier.size(200.dp, 4.dp)) { SliderThumb(modifier = Modifier.size(16.dp).background(Color.Gray)) }
            }
        }
    }
}
// endregion p3-slider-format

// region p3-password-options
@Composable
fun P3PasswordOptions() {
    PasswordInput(autoComplete = PasswordAutoComplete.NewPassword, name = "password") { state ->
        Column {
            PasswordInputControl(Modifier.size(200.dp, 24.dp))
            PasswordInputToggle { BasicText(if (it.visible) "Hide" else "Show") }
            if (state.capsLock) BasicText("Caps Lock is on")
        }
    }
}
// endregion p3-password-options

// region p3-number-scrub-outside
@Composable
fun P3NumberScrubOutside() {
    val controller = rememberNumberInputController()
    Column {
        NumberInputScrubArea(controller) { BasicText("Width") }
        NumberInput(defaultValue = 100.0, min = 0.0, controller = controller) {
            Row {
                NumberInputDecrement(disabled = false) { BasicText("-") }
                NumberInputControl(Modifier.size(80.dp, 24.dp))
                NumberInputIncrement { BasicText(if (it.canStep) "+" else "max") }
            }
        }
    }
}
// endregion p3-number-scrub-outside

// region p3-file-platform
@Composable
fun P3FilePlatform() {
    val platform = rememberFilePlatform()
    CompositionLocalProvider(LocalFilePlatform provides platform) {
        val files = rememberFileInputController()
        // Files dropped anywhere in this column go to the input.
        Column(Modifier.fileDropTarget(files)) {
            FileInputTrigger(files) { BasicText("Attach") }
            // Pasting a copied file here attaches it; pasted text goes to the field.
            Input(Modifier.size(200.dp, 24.dp).filePasteTarget(files))
            FileInput(controller = files, multiple = true) { info ->
                Column {
                    FileInputDropzone(Modifier.size(200.dp, 80.dp)) {
                        BasicText(if (it.dragging) "Drop to attach" else "Drop files here")
                    }
                    BasicText("${info.value.size} files")
                }
            }
        }
    }
}
// endregion p3-file-platform

// region p3-token-insert
@Composable
fun P3TokenInsert() {
    val controller = rememberTokenInputController()
    Column {
        TokenInput(controller = controller, ime = true) {
            TokenInputEditor(
                Modifier.size(300.dp, 40.dp),
                renderText = { run -> BasicText(run.text + run.composing.orEmpty()) },
                renderToken = { TokenInputToken { info -> BasicText(if (info.pending) "…" else info.token.label) } },
            )
        }
        Button(onClick = {
            controller.call { api ->
                // Pending until the lambda returns; removed if it throws.
                api.insertToken(Token("file", "readme", "README.md"), TokenPosition.End) { token ->
                    delay(800)
                    token
                }
            }
        }) { BasicText("Attach README") }
    }
}
// endregion p3-token-insert

// region p3-token-menu
@Composable
fun P3TokenMenu() {
    val editor = rememberTokenInputEditorAdapter()
    val mention = TriggerDefinition(
        char = "@",
        items = listOf(TriggerItem("ada", "Ada"), TriggerItem("grace", "Grace")),
        // Codec text becomes a token.
        insert = { item, _ -> TokenCodec.Default.format(Token("mention", item.value, item.label)) + " " },
    )
    TriggerMenu(listOf(mention), editor = editor) {
        Column {
            TokenInput(
                modifier = keys(),
                editorAdapter = editor,
                defaultValue = listOf(TokenInputItem.Text("Hi ")),
            ) {
                TokenInputEditor(
                    Modifier.size(300.dp, 40.dp),
                    renderText = { BasicText(it.text) },
                    renderToken = { TokenInputToken { info -> BasicText(info.token.label) } },
                )
            }
            TriggerMenuContent { TriggerMenuList { item -> TriggerMenuItem(item.value) { TriggerMenuItemText() } } }
        }
    }
}
// endregion p3-token-menu

// region p3-controller-reason
@Composable
fun P3ControllerReason(onReason: (ChangeDetails<SwitchReason>) -> Unit) {
    val controller = rememberSwitchController()
    Column {
        Switch(
            Modifier.size(40.dp, 24.dp).background(Color.LightGray),
            controller = controller,
            onCheckedChange = { _, details -> onReason(details) },
        ) {}
        Button(onClick = { controller.call { it.toggle(SwitchReason.Restore) } }) { BasicText("Restore") }
    }
}
// endregion p3-controller-reason

@OptIn(ExperimentalTestApi::class)
class SnippetsP3Test {
    private fun ComposeUiTest.slot(name: String) = onNode(hasSlot(name))

    private fun ComposeUiTest.root(content: @Composable () -> Unit) {
        setContent { PopupHost(Modifier.fillMaxSize()) { content() } }
        waitForIdle()
    }

    private fun ComposeUiTest.clickText(text: String) {
        onNodeWithText(text).performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun formBasicBlocksThenSubmits() = runComposeUiTest {
        root { P3FormBasic() }
        clickText("Sign up")
        onNodeWithText("Enter your email").assertExists()
        slot("input").performTextInput("a@b.c")
        clickText("Sign up")
        onNodeWithText("Signed up a@b.c").assertExists()
    }

    @Test
    fun formRestoreBringsTheDraftBack() = runComposeUiTest {
        root { P3FormRestore() }
        slot("input").performTextInput("Hello")
        clickText("Save draft")
        slot("input").performTextInput(" world")
        clickText("Restore draft")
        assertEquals("Hello", slot("input").fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text)
    }

    @Test
    fun formCustomControlSubmits() = runComposeUiTest {
        root { P3FormCustomControl() }
        clickText("red")
        clickText("Send")
        onNodeWithText("Sent blue").assertExists()
    }

    @Test
    fun fieldGroupsAreNamed() = runComposeUiTest {
        root { P3FieldGroups() }
        assertEquals("Plan", slot("radio-group").fetchSemanticsNode().description())
        assertEquals("Toppings", slot("checkbox-group").fetchSemanticsNode().description())
    }

    @Test
    fun formattedValuesShow() = runComposeUiTest {
        root {
            Column {
                P3ProgressFormat()
                P3SliderFormat()
            }
        }
        onNodeWithText("3 of 8 files").assertExists()
        onNodeWithText("1 h 30 min").assertExists()
    }

    @Test
    fun passwordNumberAndFileSnippetsRender() = runComposeUiTest {
        root {
            Column {
                P3PasswordOptions()
                P3NumberScrubOutside()
                P3FilePlatform()
            }
        }
        onNodeWithText("Show").assertExists()
        onNodeWithText("Width").assertExists()
        onNodeWithText("0 files").assertExists()
    }

    @Test
    fun tokenSnippetsRender() = runComposeUiTest {
        root {
            Column {
                P3TokenInsert()
                Box(Modifier.size(10.dp).focusable())
                P3TokenMenu()
            }
        }
        clickText("Attach README")
        mainClock.advanceTimeBy(1000)
        waitForIdle()
        onNodeWithText("README.md").assertExists()
    }

    @Test
    fun controllerReasonIsReported() = runComposeUiTest {
        var reason: SwitchReason? = null
        root { P3ControllerReason { reason = it.reason } }
        clickText("Restore")
        assertEquals(SwitchReason.Restore, reason)
    }
}
