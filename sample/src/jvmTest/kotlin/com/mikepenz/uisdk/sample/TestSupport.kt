package com.mikepenz.uisdk.sample

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeysDown
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.sample.design.DsPaintKey
import com.mikepenz.uisdk.sample.design.DsThemeKey
import com.mikepenz.uisdk.sample.design.DsVisualStateKey

/** Presses [key] on the focused element (real key events dispatched through the focus owner) while holding modifiers. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.press(key: Key, shift: Boolean = false, ctrl: Boolean = false, meta: Boolean = false, alt: Boolean = false) {
    val mods = buildList {
        if (shift) add(Key.ShiftLeft)
        if (ctrl) add(Key.CtrlLeft)
        if (meta) add(Key.MetaLeft)
        if (alt) add(Key.AltLeft)
    }
    onRoot().performKeyInput { withKeysDown(mods) { pressKey(key) } }
    waitForIdle()
}

/**
 * Types [text] into the focused text field the way an input method does: through the platform text-input service
 * (`performTextInput`). Plain key events never insert characters on desktop (there is no KEY_TYPED), so this is how
 * text reaches a field; navigation, selection and every other key still use [press].
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.typeText(text: String) {
    val focused = onNode(SemanticsMatcher.expectValue(SemanticsProperties.Focused, true), useUnmergedTree = true)
    focused.performTextInput(text)
    waitForIdle()
}

/** Replaces the text of the focused field (what select-all + typing does through an input method). */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.replaceText(text: String) {
    val focused = onNode(SemanticsMatcher.expectValue(SemanticsProperties.Focused, true), useUnmergedTree = true)
    focused.performTextReplacement(text)
    waitForIdle()
}

/** The node carrying the ui-sdk slot [name]. */
fun hasSlot(name: String): SemanticsMatcher = SemanticsMatcher.expectValue(UiSlotKey, name)

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.slot(name: String, useUnmergedTree: Boolean = true): SemanticsNodeInteraction = onNode(hasSlot(name), useUnmergedTree)

/** Test tag lookup on the unmerged tree (the SDK parts are separate nodes). */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.byTag(tag: String): SemanticsNodeInteraction = onNodeWithTag(tag, useUnmergedTree = true)

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.exists(tag: String): Boolean = onAllNodes(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.TestTag, tag), true).fetchSemanticsNodes().isNotEmpty()

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.textExists(text: String): Boolean = allNodes().any { n -> n.texts().any { it == text } }

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.allNodes(): List<SemanticsNode> {
    val out = ArrayList<SemanticsNode>()
    fun walk(n: SemanticsNode) {
        out += n
        n.children.forEach(::walk)
    }
    walk(onRoot(useUnmergedTree = true).fetchSemanticsNode())
    return out
}

fun SemanticsNode.texts(): List<String> =
    config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

fun SemanticsNode.description(): String? = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(", ")

fun SemanticsNode.slotName(): String? = config.getOrNull(UiSlotKey)

fun SemanticsNode.role(): Role? = config.getOrNull(SemanticsProperties.Role)

fun SemanticsNode.visualState(): String? = config.getOrNull(DsVisualStateKey)

fun SemanticsNode.paint(): Long? = config.getOrNull(DsPaintKey)

fun SemanticsNode.theme(): String? = config.getOrNull(DsThemeKey)

/** One line per node: slot, role, text, description, tag, selected/focused/disabled, action flags. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.dump(maxDepth: Int = 80): String {
    val sb = StringBuilder()
    fun walk(n: SemanticsNode, depth: Int) {
        if (depth > maxDepth) return
        val c = n.config
        val bits = buildList {
            n.slotName()?.let { add("slot=$it") }
            n.role()?.let { add("role=$it") }
            n.texts().takeIf { it.isNotEmpty() }?.let { add("text=$it") }
            c.getOrNull(SemanticsProperties.EditableText)?.let { add("edit=\"${it.text}\"") }
            n.description()?.let { add("desc=$it") }
            c.getOrNull(SemanticsProperties.TestTag)?.let { add("tag=$it") }
            c.getOrNull(SemanticsProperties.Selected)?.let { add("selected=$it") }
            c.getOrNull(SemanticsProperties.Focused)?.let { if (it) add("FOCUSED") }
            c.getOrNull(SemanticsProperties.ToggleableState)?.let { add("toggle=$it") }
            c.getOrNull(SemanticsProperties.StateDescription)?.let { add("state=$it") }
            if (c.contains(SemanticsProperties.Disabled)) add("disabled")
            if (c.contains(SemanticsActions.OnClick)) add("onClick")
            n.visualState()?.let { add("vs=$it") }
        }
        if (bits.isNotEmpty()) sb.append("  ".repeat(depth)).append(bits.joinToString(" ")).append('\n')
        n.children.forEach { walk(it, depth + 1) }
    }
    walk(onRoot(useUnmergedTree = true).fetchSemanticsNode(), 0)
    return sb.toString()
}

/** Launches the real [SampleApp] (Ctrl as the primary modifier) around [vm]. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.launch(vm: TasksViewModel = TasksViewModel(undoClock = { 0L })): TasksViewModel {
    setContent { SampleApp(vm, isApple = false) }
    waitForIdle()
    return vm
}

/** Titles of the tasks the list currently renders, top to bottom. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.listedIds(): List<String> =
    allNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }
        .filter { it.matches(Regex("task-[tn]\\d+")) }
        .distinct()
        .map { it.removePrefix("task-") }

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.isFocused(tag: String): Boolean =
    byTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.focusedNode(): SemanticsNode? = allNodes().firstOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true }

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.clickTag(tag: String) {
    byTag(tag).performMouseInput { click() }
    waitForIdle()
}

/** Mouse-clicks the node showing exactly [text] (also inside popups). */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.clickText(text: String) {
    onNodeWithText(text, useUnmergedTree = true).performMouseInput { click() }
    waitForIdle()
}

/** All nodes whose slot is [name], in tree order (unmerged tree). */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.slots(name: String): List<SemanticsNode> = allNodes().filter { it.slotName() == name }

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.slotAt(name: String, index: Int): SemanticsNodeInteraction =
    onAllNodes(hasSlot(name), useUnmergedTree = true)[index]

/** Whether [this] or any ancestor carries slot [name]. */
fun SemanticsNode.insideSlot(name: String): Boolean {
    var n: SemanticsNode? = this
    while (n != null) {
        if (n.slotName() == name) return true
        n = n.parent
    }
    return false
}

/** Texts of this node and all its descendants, in tree order. */
fun SemanticsNode.allTexts(): List<String> = texts() + children.flatMap { it.allTexts() }

/** The painted background colours (ARGB) of this node and its descendants, in tree order. */
fun SemanticsNode.allPaints(): List<Long> = listOfNotNull(paint()) + children.flatMap { it.allPaints() }

@OptIn(ExperimentalTestApi::class)
fun SemanticsNodeInteraction.performClickIt(): SemanticsNodeInteraction = performMouseInput { click() }

// ---- semantics audit (used by A11yAuditTest) ----

/** Outcome of auditing the screen [label]: how many interactive nodes were checked and what was wrong. */
class AuditResult(val label: String, val checked: Int, val problems: List<String>)

fun SemanticsNode.interactiveForA11y(): Boolean {
        val c = config
        if (c.contains(SemanticsProperties.HideFromAccessibility)) return false
        if (c.getOrNull(SemanticsProperties.TestTag) == "app-root") return false // the shortcut host, not a control
        if (c.getOrNull(SemanticsProperties.TestTag)?.startsWith("uisdk-live") == true) return false
        return c.contains(SemanticsActions.OnClick) ||
            c.contains(SemanticsActions.SetText) ||
            c.contains(SemanticsActions.SetProgress) ||
            c.contains(SemanticsProperties.ToggleableState) ||
            c.contains(SemanticsActions.RequestFocus)
    }

fun SemanticsNode.accessibleName(): String {
        val own = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty() +
            config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
        if (own.isNotBlank()) return own
        val texts = allTexts().filter { it.isNotBlank() }
        if (texts.isNotEmpty()) return texts.joinToString(" ")
        // A part named by its group (slider thumb inside a labelled slider, chip remove inside a chip...).
        var p = parent
        var depth = 0
        while (p != null && depth < 4) {
            val d = p.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty()
            if (d.isNotBlank()) return d
            p = p.parent
            depth++
        }
        return ""
    }

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.audit(label: String): AuditResult {
        val problems = ArrayList<String>()
        var checked = 0
        fun walk(n: SemanticsNode) {
            if (n.interactiveForA11y()) {
                checked++
                val slot = n.slotName()
                val c = n.config
                // LiveRegion is how Compose expresses the ARIA status/alert roles (no Compose Role exists for them).
                val hasRole = n.role() != null ||
                    c.contains(SemanticsProperties.CollectionItemInfo) ||
                    c.contains(SemanticsProperties.CollectionInfo) ||
                    c.contains(SemanticsProperties.ProgressBarRangeInfo) ||
                    c.contains(SemanticsProperties.LiveRegion) ||
                    c.contains(SemanticsProperties.EditableText) ||
                    c.contains(SemanticsActions.SetText)
                val where = "$label: <${slot ?: n.role() ?: "?"}> at ${n.boundsInRoot.topLeft}"
                if (!hasRole) problems += "$where has no role"
                if (n.accessibleName().isBlank()) problems += "$where has no accessible name"
            }
            n.children.forEach(::walk)
        }
        walk(onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return AuditResult(label, checked, problems)
    }

fun SemanticsNode.allVs(): List<String> = listOfNotNull(visualState()) + children.flatMap { it.allVs() }
