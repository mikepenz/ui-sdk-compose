@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.compose.semantics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.motion.PanelHandle
import com.mikepenz.uisdk.compose.motion.panelPresence
import com.mikepenz.uisdk.compose.motion.rememberPanel
import com.mikepenz.uisdk.compose.move.SwipeHandle
import com.mikepenz.uisdk.compose.move.rememberSwipeActions
import com.mikepenz.uisdk.compose.move.swipeActions
import com.mikepenz.uisdk.compose.move.swipeRow
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.move.SwipeSide
import com.mikepenz.uisdk.core.popup.dialogPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.fail
import kotlin.time.Duration.Companion.milliseconds

private fun mountPoint(): org.w3c.dom.Element = js(
    """{
      const div = document.createElement('div');
      div.id = 'hidden-content-test';
      div.style.width = '800px';
      div.style.height = '600px';
      document.body.appendChild(div);
      return div;
    }""",
)

private fun removeMountPoint(): Unit = js("document.getElementById('hidden-content-test')?.remove()")

/** The text of the accessibility DOM of the viewport, one element's own text per line. */
private fun domText(): String = js(
    """(() => {
      const roots = [];
      const find = (node) => {
        for (const el of node.querySelectorAll('*')) {
          if (el.id === 'cmp_a11y_root') roots.push(el);
          if (el.shadowRoot) find(el.shadowRoot);
        }
      };
      const mount = document.getElementById('hidden-content-test');
      find(mount);
      if (mount.shadowRoot) find(mount.shadowRoot);
      const out = [];
      const walk = (el) => {
        const own = Array.from(el.childNodes).filter(n => n.nodeType === 3).map(n => n.textContent).join('');
        if (own) out.push(own);
        for (const child of el.children) walk(child);
      };
      for (const root of roots) walk(root);
      return out.join('\n');
    })()""",
)

/** What a browser's screen reader is given of containers the library hides. */
@OptIn(ExperimentalComposeUiApi::class)
class HiddenContentDomTest {
    /** The DOM syncs a while after a change. */
    private suspend fun awaitDom(what: String, condition: (List<String>) -> Boolean) {
        repeat(200) {
            if (condition(domText().lines())) return
            withContext(Dispatchers.Default) { delay(50.milliseconds) }
        }
        fail("$what; the DOM's text is:\n${domText()}")
    }

    @Test
    fun aClosingPanelAndClosedSwipeActionsAreNotInTheDom() = runTest {
        var panel: PanelHandle<String>? = null
        var swipe: SwipeHandle? = null
        ComposeViewport(viewportContainer = mountPoint()) {
            val p = rememberPanel(initialOpen = listOf("a"), animate = true)
            panel = p
            PopupHost(Modifier.fillMaxSize()) {
                val b = rememberSwipeActions()
                swipe = b
                Column {
                    BasicText("Page")
                    if (p.isPresent("a")) Box(Modifier.panelPresence(p, "a")) { BasicText("In the panel") }
                    Box(Modifier.size(300.dp, 50.dp).swipeRow(b, "r")) {
                        Box(Modifier.align(Alignment.CenterEnd).size(80.dp, 50.dp).swipeActions(b, "r", SwipeSide.End)) {
                            BasicText("Delete")
                        }
                    }
                }
            }
        }
        try {
            awaitDom("the open panel, without the closed actions") { "In the panel" in it && "Delete" !in it }
            val _ = swipe?.show("r", SwipeSide.End)
            awaitDom("the open actions") { "Delete" in it }
            val _ = panel?.close("a")
            val _ = swipe?.close()
            awaitDom("neither the closing panel nor the closed actions") { "Page" in it && "In the panel" !in it && "Delete" !in it }
        } finally {
            removeMountPoint()
        }
    }

    @Test
    fun aDialogUnderASecondOneIsNotInTheDom() = runTest {
        var second by mutableStateOf(false)
        ComposeViewport(viewportContainer = mountPoint()) {
            PopupHost(Modifier.fillMaxSize()) {
                PopupContent(rememberPopup(dialogPreset, open = true)) { BasicText("First dialog") }
                PopupContent(rememberPopup(dialogPreset, open = second)) { BasicText("Second dialog") }
            }
        }
        try {
            awaitDom("the first dialog") { "First dialog" in it }
            second = true
            awaitDom("only the second dialog") { "Second dialog" in it && "First dialog" !in it }
            second = false
            awaitDom("the first dialog again") { "First dialog" in it && "Second dialog" !in it }
        } finally {
            removeMountPoint()
        }
    }
}
