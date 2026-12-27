package com.mikepenz.uisdk.core.change

/** Where an interaction came from (ui-sdk `ChangeDetails.source`). */
public enum class ChangeSource { Mouse, Touch, Pen, Keyboard, Virtual, Programmatic, Agent }

/**
 * Passed as the second argument of every `onXChange(value, details)` callback (ui-sdk `ChangeDetails<Reason>`).
 * [cancel] refuses an uncontrolled change; for controlled state the caller decides by what it passes back, and canceling
 * tells the code that asked that the change was refused.
 *
 * Details created inside [withSource] report that source instead of the one they were given.
 */
public open class ChangeDetails<out R : Any>(
    public val reason: R,
    source: ChangeSource = ChangeSource.Programmatic,
    /**
     * What a closing popup hands back (ui-sdk `details.returnValue`): the value of the Close part that closed it, or the
     * one passed to `close(returnValue)`; else `null`, also for every change that is not a popup closing.
     */
    public val returnValue: Any? = null,
) {
    /** Where the change came from. The source of an enclosing [withSource] block wins. */
    public val source: ChangeSource = ChangeContext.source ?: source

    /**
     * The platform event that caused the change (a Compose `KeyEvent`, for example) when the code that made it ran inside
     * [withChangeEvent], else `null` (ui-sdk `details.event`). The bindings in `:ui-sdk-compose` that handle keys
     * themselves supply it; do not rely on it being set.
     */
    public val event: Any? = ChangeContext.event

    /** The kebab-case id of [reason], like `item-press` (see [reasonId]). */
    public val reasonId: String get() = reasonId(reason)

    public var canceled: Boolean = false
        private set

    public fun cancel() {
        canceled = true
    }

    override fun toString(): String = "ChangeDetails(reason=$reason, source=$source, canceled=$canceled)"
}
