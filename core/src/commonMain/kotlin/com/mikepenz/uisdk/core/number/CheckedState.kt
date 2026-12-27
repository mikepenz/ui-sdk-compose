package com.mikepenz.uisdk.core.number

/** Tri-state of a Checkbox/Toggle (`checked | unchecked | indeterminate`). */
public enum class CheckedState {
    Unchecked,
    Checked,
    Indeterminate,
    ;

    /** `true` only for [Checked]. */
    public val isChecked: Boolean get() = this == Checked

    /** The state after a press: indeterminate becomes checked, checked and unchecked swap. */
    public fun toggled(): CheckedState = if (this == Checked) Unchecked else Checked

    public companion object {
        /** Maps a boolean. */
        public fun of(checked: Boolean): CheckedState = if (checked) Checked else Unchecked

        /**
         * State of a parent checkbox of a group: none selected -> unchecked, all of [allValues] -> checked, else
         * indeterminate. An empty [allValues] is unchecked.
         */
        public fun parentOf(selected: Collection<*>, allValues: Collection<*>): CheckedState {
            if (allValues.isEmpty()) return Unchecked
            val count = allValues.count { it in selected }
            return when (count) {
                0 -> Unchecked
                allValues.size -> Checked
                else -> Indeterminate
            }
        }

        /** What pressing the parent checkbox selects: everything unless everything is already selected. */
        public fun <T> toggleAll(selected: Collection<T>, allValues: List<T>): List<T> =
            if (parentOf(selected, allValues) == Checked) emptyList() else allValues.toList()
    }
}
