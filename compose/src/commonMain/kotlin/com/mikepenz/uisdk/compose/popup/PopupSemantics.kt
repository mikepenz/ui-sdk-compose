package com.mikepenz.uisdk.compose.popup

import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver

/**
 * Semantics keys that carry the ARIA attributes Compose has no native property for. Triggers expose
 * [Expanded] (`aria-expanded`) and [HasPopup] (`aria-haspopup`: `"dialog"`, `"menu"`, `"tooltip"`...); popup content
 * exposes [Role] and [Modal] (`aria-modal`). Read them in tests or map them in an accessibility bridge. The standard
 * `expand`/`collapse` actions are set on triggers as well, and except on Android a `stateDescription`
 * ("Expanded"/"Collapsed").
 */
public object PopupSemantics {
    /** `aria-expanded` of a trigger, and of a `UiRole.TreeItem` that `uiRole` is given `expanded` for. */
    public val Expanded: SemanticsPropertyKey<Boolean> = SemanticsPropertyKey("UiSdkExpanded")

    /** `aria-haspopup` of a trigger: the role name of the content it opens. */
    public val HasPopup: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkHasPopup")

    /** The role of a popup's content (`"dialog"`, `"alertdialog"`, `"menu"`, `"tooltip"`). */
    public val Role: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkPopupRole")

    /** `aria-modal` of a popup's content. */
    public val Modal: SemanticsPropertyKey<Boolean> = SemanticsPropertyKey("UiSdkPopupModal")

    /** What `aria-describedby` points to on a popup's content: the text registered with [popupDescription]. */
    public val Description: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkPopupDescription")
}

/** Writes [PopupSemantics.Expanded]. */
public var SemanticsPropertyReceiver.popupExpanded: Boolean by PopupSemantics.Expanded

/** Writes [PopupSemantics.HasPopup]. */
public var SemanticsPropertyReceiver.popupHasPopup: String by PopupSemantics.HasPopup

/** Writes [PopupSemantics.Role]. */
public var SemanticsPropertyReceiver.popupRole: String by PopupSemantics.Role

/** Writes [PopupSemantics.Modal]. */
public var SemanticsPropertyReceiver.popupModal: Boolean by PopupSemantics.Modal

/** Writes [PopupSemantics.Description]. */
public var SemanticsPropertyReceiver.popupDescriptionText: String by PopupSemantics.Description

internal fun com.mikepenz.uisdk.core.popup.PopupRole.ariaName(): String = when (this) {
    com.mikepenz.uisdk.core.popup.PopupRole.Dialog -> "dialog"
    com.mikepenz.uisdk.core.popup.PopupRole.AlertDialog -> "alertdialog"
    com.mikepenz.uisdk.core.popup.PopupRole.Menu -> "menu"
    com.mikepenz.uisdk.core.popup.PopupRole.Tooltip -> "tooltip"
}
