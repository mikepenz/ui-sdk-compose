package com.mikepenz.uisdk.components.common

import com.mikepenz.uisdk.core.change.ChangeSource

/**
 * The event passed to the `onSelect` of a menu item or a command: call [preventDefault] to skip what would follow (a menu
 * stays open and skips `onAction`; a command skips `onAction` and any page change). A suspending `onSelect` calls it
 * before its first suspension. An autocomplete's `onSubmit` gets one too, to keep the surrounding form from submitting.
 */
public class SelectEvent(
    /** What selected the item (pointer type, keyboard, virtual). */
    public val source: ChangeSource,
) {
    /** Whether [preventDefault] was called. */
    public var defaultPrevented: Boolean = false
        private set

    /** Skips the default action. */
    public fun preventDefault() {
        defaultPrevented = true
    }
}
