package com.mikepenz.uisdk.testing

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction

/** The accessibility patterns [checkPattern] knows, after the WAI-ARIA Authoring Practices. */
public enum class UiPattern {
    /** Options that say whether they are selected, arrows, Home and End, selection by Space and click. */
    Listbox,

    /** An open menu: focus inside, arrows, Home and End, Escape and focus back to the trigger, Enter activates. */
    Menu,

    /** A menu bar: one Tab stop, arrows, Home and End, Enter opens a menu and Escape closes it. */
    Menubar,

    /** `Role.Tab`: a named list, one selected, one Tab stop, arrows, Home and End, activation. */
    Tabs,

    /** `Role.RadioButton`: one selected at most, one Tab stop, arrows move and select. */
    RadioGroup,

    /** One Tab stop, arrows, Home and End over everything that takes focus. */
    Toolbar,

    /** A tree: one Tab stop, arrows, Home and End, expanding and collapsing branches. */
    Tree,

    /** An open modal dialog: a title, focus inside, Tab wraps, Escape and focus return. */
    Dialog,

    /** An open alert dialog: a [Dialog] that says it is one and describes its message. */
    AlertDialog,

    /** Buttons that say whether they are expanded: Enter, Space and click show and hide something. */
    Disclosure,

    /** A [Disclosure] whose buttons sit in headings. */
    Accordion,

    /** A text field with a list: ArrowDown opens, the arrows move an announced highlight, Escape closes. */
    Combobox,

    /** Every element with a range: arrows, Page keys, Home, End, `SetProgress` and a text reading. */
    Slider,

    /** `Role.Switch`: Space and click toggle, Enter does not. */
    Switch,

    /** `Role.Checkbox`: Space and click toggle, Enter does not. */
    Checkbox,
}

/**
 * Checks the widget at [root] against [pattern] the way a keyboard user and a screen reader meet it: its semantics
 * first, then the pattern's keys pressed on whatever has focus, and clicks. It throws one [AssertionError] that lists
 * every problem, each naming its element, or returns when there are none.
 *
 * [root] is the widget's element or one around it, so `onSlot("tabs")` or a `testTag` on a wrapper. Open a menu,
 * dialog or popup list before checking it, and have a `PopupHost` around the content.
 *
 * Widgets are found by their semantics: what `uiRole` says they are where an element under [root] says so, else the
 * platform roles, `selected`, ranges, expanded state and what the popup modifiers write. A hand-written widget without
 * any of them is reported as missing.
 *
 * **It really presses things**: use callbacks that are harmless to run. It puts focus, values, selection and open
 * popups back where the widget's own keys can do that.
 *
 * Check an enabled, editable instance: semantics cannot tell a read-only control from a broken one. Run it as a desktop
 * (JVM) test: on iOS and Android, touch input mode keeps a `clickable` from taking focus, which is reported as a problem.
 *
 * What it cannot see: what a screen reader actually says, reading order, relations between elements (controls,
 * labelled by), the visual focus ring, contrast, target size and input methods.
 */
@OptIn(ExperimentalTestApi::class)
public fun ComposeUiTest.checkPattern(root: SemanticsNodeInteraction, pattern: UiPattern) {
    PatternCheck(this, root, "checkPattern(${pattern.name})").run {
        when (pattern) {
            UiPattern.Listbox -> listbox()
            UiPattern.Menu -> menu()
            UiPattern.Menubar -> menubar()
            UiPattern.Tabs -> tabs()
            UiPattern.RadioGroup -> radioGroup()
            UiPattern.Toolbar -> toolbar()
            UiPattern.Tree -> treeView()
            UiPattern.Dialog -> dialog()
            UiPattern.AlertDialog -> alertDialog()
            UiPattern.Disclosure -> disclosure()
            UiPattern.Accordion -> accordion()
            UiPattern.Combobox -> combobox()
            UiPattern.Slider -> sliders()
            UiPattern.Switch -> switches()
            UiPattern.Checkbox -> checkboxes()
        }
    }
}
