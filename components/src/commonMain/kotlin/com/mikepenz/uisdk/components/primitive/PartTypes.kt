package com.mikepenz.uisdk.components.primitive

import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** How a part of a custom component takes focus; declared with [PrimitiveBuilder.part]. */
public sealed interface PartFocus {
    /**
     * The one Tab stop of the instance; no second part can declare it. Where several parts are Tab stops, declare the
     * others, or all of them, [TabStopEach].
     */
    public data object TabStop : PartFocus

    /**
     * Every use of the part is a Tab stop of its own, next to the component's others: the cancel and confirm buttons of a
     * dialog, or a repeated part such as the two thumbs of a range.
     */
    public data object TabStopEach : PartFocus

    /** An item of a roving group: pass `partRoving(...)` to [uiPart]. */
    public data object Roving : PartFocus

    /** Highlighted while focus stays elsewhere (an option of a combobox). */
    public data object ActiveDescendant : PartFocus

    /** The part's content takes focus itself (a text field). */
    public data object Native : PartFocus

    /** Takes no focus: the declared keys of [part] do its job (the step buttons of a spin box). */
    public class Owner(public val part: UiPart) : PartFocus

    /** Takes no focus, for the reason [why]. */
    public class None(public val why: String) : PartFocus
}

/** What a press on a part does; declared with [PrimitiveBuilder.part]. */
public sealed interface PartPress {
    /** A button press: once per click, Enter or Space. */
    public data object Press : PartPress

    /** A press that flips a checked state. On a checkbox or switch only Space presses, as in a form. */
    public data object Toggle : PartPress

    /** Steps as the press starts, then every [intervalMillis] once it has been held for [delayMillis]. */
    public class Repeat(public val delay: Duration = 400.milliseconds, public val interval: Duration = 60.milliseconds) : PartPress

    /** Fires once the press has been held for [delayMillis]; a click does nothing. */
    public class Hold(public val delay: Duration = 500.milliseconds) : PartPress

    /** Cannot be pressed, for the reason [why]. */
    public class None(public val why: String) : PartPress
}

/** The keys a part handles; declared with [PrimitiveBuilder.part]. */
public sealed interface PartKeys {
    /** The part handles [keys]; [NavKey.Character] is typeahead. */
    public class Handled(public val keys: Set<NavKey>) : PartKeys

    /** Handles no key, for the reason [why]. */
    public class None(public val why: String) : PartKeys
}

/** What a screen reader and a check read from a slider or spin button. */
public enum class PartReading {
    /** A number within a range, as [PartValue.Range]. */
    Range,

    /** A text, as [PartValue.Text] or the text of a [PartValue.Range]. */
    Text,
}

/** The value of one use of a part, for screen readers and agents. */
public sealed interface PartValue {
    /**
     * A number in a range. [text] is what is read instead of the number (`"22:30"`). [onSet] sets the value directly, for
     * screen readers and agents, and returns `false` when the value was refused; without it the value is read only.
     */
    public class Range(
        public val current: Float,
        public val range: ClosedFloatingPointRange<Float>,
        public val steps: Int = 0,
        public val text: String? = null,
        public val onSet: ((Float) -> Boolean)? = null,
    ) : PartValue

    /** A value without a range. [onSet] sets it from an agent and returns why it refused, or `null`. */
    public class Text(public val text: String, public val onSet: ((String) -> String?)? = null) : PartValue
}
