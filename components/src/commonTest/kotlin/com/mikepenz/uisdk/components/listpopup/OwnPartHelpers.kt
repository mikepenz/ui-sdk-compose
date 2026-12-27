package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.compose.semantics.AgentConfirmKey
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey

/** Inside a node an agent may not read. */
internal val withheld: SemanticsMatcher = hasAnyAncestor(SemanticsMatcher.keyIsDefined(AgentSecretKey))

/** Inside a node an agent needs a confirmation for. */
internal val gated: SemanticsMatcher = hasAnyAncestor(SemanticsMatcher.keyIsDefined(AgentConfirmKey))

/**
 * An element of the app that keeps the wiring: tagged [tag], drawing the content it is given. The tag goes first: the
 * semantics that follow a part's `clearAndSetSemantics` on the same node are dropped.
 */
internal fun <S> ownElement(tag: String): PartRender<S> = { wiring, _, content -> Box(Modifier.testTag(tag).then(wiring), propagateMinConstraints = true) { content() } }

/** An element of the app that drops the wiring and draws its own, tagged [tag]. */
internal fun <S> strayElement(tag: String): PartRender<S> = { _, _, _ -> Stray(tag) }

/** A text field of the app over the field of the part, tagged [tag]. */
internal fun ownField(tag: String): TextPartRender = { wiring, field ->
    BasicTextField(
        state = field.state,
        modifier = wiring.testTag(tag),
        enabled = !field.disabled,
        readOnly = field.readOnly,
        inputTransformation = field.inputTransformation,
        outputTransformation = field.outputTransformation,
        keyboardOptions = field.keyboardOptions,
        onKeyboardAction = field.onKeyboardAction,
        lineLimits = field.lineLimits,
    )
}

@Composable
private fun Stray(tag: String) {
    Box(Modifier.testTag(tag)) { BasicText(tag) }
}
