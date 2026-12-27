@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.components.a11y

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeViewport
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.Announcer
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.compose.platform.rememberAnnouncer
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
      div.id = 'a11y-test';
      div.style.width = '800px';
      div.style.height = '600px';
      document.body.appendChild(div);
      return div;
    }""",
)

private fun removeMountPoint(): Unit = js("document.getElementById('a11y-test')?.remove()")

/** The accessibility DOM of the viewport, one element per line with its attributes, own text. */
private fun dom(): String = js(
    """(() => {
      const roots = [];
      const find = (node) => {
        for (const el of node.querySelectorAll('*')) {
          if (el.id === 'cmp_a11y_root') roots.push(el);
          if (el.shadowRoot) find(el.shadowRoot);
        }
      };
      const mount = document.getElementById('a11y-test');
      find(mount);
      if (mount.shadowRoot) find(mount.shadowRoot);
      const out = [];
      const walk = (el) => {
        const attrs = Array.from(el.attributes).filter(a => a.name !== 'style').map(a => a.name + '=' + a.value);
        const own = Array.from(el.childNodes).filter(n => n.nodeType === 3).map(n => n.textContent).join('');
        out.push(attrs.join(' ') + (own ? ' text="' + own + '"' : ''));
        for (const child of el.children) walk(child);
      };
      for (const root of roots) walk(root);
      return out.join('\n');
    })()""",
)

/** What a browser's screen reader is given: the DOM that `ComposeViewport` mirrors the semantics tree into. */
@OptIn(ExperimentalComposeUiApi::class)
class AccessibilityDomTest {
    /** The DOM syncs a while after a change. */
    private suspend fun awaitDom(what: String, condition: (List<String>) -> Boolean) {
        repeat(200) {
            if (condition(dom().lines())) return
            withContext(Dispatchers.Default) { delay(50.milliseconds) }
        }
        fail("$what; the DOM is:\n${dom()}")
    }

    private fun List<String>.shows(text: String): Boolean = any { "text=\"$text\"" in it }

    // A browser reads a live region of any size.
    private fun List<String>.region(text: String): Boolean = any { "aria-live=polite" in it && "text=\"$text\"" in it }

    @Test
    fun liveRegionsAndTheInertPage() = runTest {
        var open by mutableStateOf(false)
        var announcer: Announcer? = null
        ComposeViewport(viewportContainer = mountPoint()) {
            val own = rememberAnnouncer()
            announcer = own
            PopupHost(Modifier.fillMaxSize()) {
                AnnouncerHost(own) {
                    BasicText("Behind the dialog")
                    Dialog(open = open) { DialogContent { BasicText("Inside the dialog") } }
                }
            }
        }
        try {
            awaitDom("the page") { it.shows("Behind the dialog") }
            val _ = announcer?.announce("Saved")
            awaitDom("the announcement") { it.region("Saved") }
            open = true
            awaitDom("the dialog, without the page") { it.shows("Inside the dialog") && !it.shows("Behind the dialog") }
            awaitDom("a modal dialog") { lines -> lines.any { "role=dialog" in it && "aria-modal=true" in it } }
            val _ = announcer?.announce("Saved in the dialog")
            awaitDom("the announcement over a modal") { it.region("Saved in the dialog") }
            open = false
            awaitDom("the page again") { it.shows("Behind the dialog") && !it.shows("Inside the dialog") }
        } finally {
            removeMountPoint()
        }
    }
}
