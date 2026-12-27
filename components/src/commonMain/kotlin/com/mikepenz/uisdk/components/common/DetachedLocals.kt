package com.mikepenz.uisdk.components.common

import androidx.compose.runtime.ProvidedValue
import com.mikepenz.uisdk.components.input.LocalInputGroup
import com.mikepenz.uisdk.components.menubar.LocalMenubar
import com.mikepenz.uisdk.components.toolbar.LocalToolbar

/**
 * Popup content sees the composition locals of its call site. These describe the row the trigger sits in (a `Toolbar`,
 * an `InputGroup`, a `Menubar`), which the content is not part of: a toggle inside a popover must not become an item of
 * the toolbar around the popover's trigger. Pass them as `providers` to every `PopupContent` of a component of your own:
 * `PopupContent(handle, providers = detachedLocals()) { ... }`, adding your own values with `arrayOf(*detachedLocals(), ...)`.
 */
public fun detachedLocals(): Array<ProvidedValue<*>> = arrayOf(
    LocalToolbar provides null,
    LocalInputGroup provides null,
    LocalMenubar provides null,
)
