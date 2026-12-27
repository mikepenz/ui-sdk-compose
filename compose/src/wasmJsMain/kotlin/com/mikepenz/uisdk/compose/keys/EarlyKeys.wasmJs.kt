@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.compose.keys

/**
 * Listens on the window in the capture phase, ahead of the canvas and the hidden text input Compose listens on: a key
 * pressed while neither has focus would otherwise be lost. Input method composition is left alone.
 */
private fun listen(press: (String, Boolean, Boolean, Boolean) -> Boolean): JsAny = js(
    """{
      const kept = new Set();
      const stop = (e) => { e.preventDefault(); e.stopPropagation(); };
      const down = (e) => {
        if (!e.isComposing && press(e.key, e.ctrlKey, e.metaKey, e.altKey)) { kept.add(e.code); stop(e); }
      };
      const up = (e) => { if (kept.delete(e.code)) stop(e); };
      window.addEventListener('keydown', down, true);
      window.addEventListener('keyup', up, true);
      return () => { window.removeEventListener('keydown', down, true); window.removeEventListener('keyup', up, true); };
    }""",
)

private fun call(stop: JsAny): Unit = js("stop()")

internal actual fun captureEarlyKeys(press: (name: String, ctrl: Boolean, meta: Boolean, alt: Boolean) -> Boolean): (() -> Unit)? {
    val stop = listen(press)
    return { call(stop) }
}
