package com.mikepenz.uisdk.agent

import androidx.compose.ui.geometry.Rect
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** The DOM mirror of the semantics tree syncs this long after a change, at most. */
private const val DOM_SYNC_MILLIS = 160L

/**
 * No public way to the semantics tree here: what ui-sdk parts and `agent*` modifiers reported, named by the accessibility
 * DOM of `ComposeViewport` (on unless the app sets `isA11YEnabled = false`).
 */
internal actual fun platformUiSource(registry: AgentRegistry): UiSource {
    val known = KnownNames()
    return MainThreadSource(DOM_SYNC_MILLIS) { registry.roots().namedBy(accessibilityTexts(), known) }
}

private fun accessibilityTexts(): List<PlatformText> = Json.parseToJsonElement(readAccessibilityDom()).jsonArray.map { row ->
    val cells = row.jsonArray
    fun number(i: Int) = cells[i].jsonPrimitive.float
    PlatformText(Rect(number(0), number(1), number(2), number(3)), cells[4].jsonPrimitive.content)
}

/**
 * `[[left, top, right, bottom, text], ...]` of every element of every `#cmp_a11y_root` (they are inside shadow roots),
 * in device px from the canvas' corner. Editable elements are left out: their content is a value.
 */
@OptIn(ExperimentalWasmJsInterop::class)
private fun readAccessibilityDom(): String = js(
    """
    (() => {
      const roots = [];
      const find = (node) => {
        for (const el of node.querySelectorAll('*')) {
          if (el.id === 'cmp_a11y_root') roots.push(el);
          if (el.shadowRoot) find(el.shadowRoot);
        }
      };
      find(document);
      const text = (el) => {
        if (el.hasAttribute('contenteditable')) return '';
        const label = el.getAttribute('aria-label');
        if (label) return label;
        const parts = [];
        for (const child of el.childNodes) {
          const part = child.nodeType === 3 ? child.textContent : child.nodeType === 1 ? text(child) : '';
          if (part && part.trim()) parts.push(part.trim());
        }
        return parts.join(' ');
      };
      const scale = window.devicePixelRatio || 1;
      const out = [];
      for (const root of roots) {
        const origin = root.getBoundingClientRect();
        for (const el of root.querySelectorAll('*')) {
          const value = text(el);
          if (!value) continue;
          const r = el.getBoundingClientRect();
          out.push([(r.left - origin.left) * scale, (r.top - origin.top) * scale,
                    (r.right - origin.left) * scale, (r.bottom - origin.top) * scale, value]);
        }
      }
      return JSON.stringify(out);
    })()
    """,
)
