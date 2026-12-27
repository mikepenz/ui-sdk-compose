package com.mikepenz.uisdk.components.primitive

import androidx.compose.ui.semantics.SemanticsPropertyKey
import com.mikepenz.uisdk.core.focus.NavKey

/** What checks and tools read back from an element with [uiPart] or [uiPartDeclared]. */
public class UiPartInfo(
    /** The part as declared. */
    public val part: UiPart,
    /** The same object for every part of one [UiPrimitive]. */
    public val instance: Any,
    /** The key of this use of a repeated part. */
    public val key: Any?,
    /** The keys this use handles. */
    public val keys: Set<NavKey>,
    /** Whether a behavior modifier drives the element ([uiPartDeclared]). */
    public val declaredOnly: Boolean,
    /** Whether the use is highlighted. */
    public val highlighted: Boolean,
    /** How often the press has fired; `null` when nothing counts it. */
    public val pressCount: (() -> Int)?,
    /** Whether the part is pressed now; always `false` for a declared part, whose behavior knows. */
    public val pressed: () -> Boolean,
) {
    override fun toString(): String = if (key == null) "$part" else "$part[$key]"
}

/** The [UiPartInfo] of a part's element. */
public val UiPartKey: SemanticsPropertyKey<UiPartInfo> = SemanticsPropertyKey("UiSdkPart")
