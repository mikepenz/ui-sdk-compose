#!/usr/bin/env python3
"""Runs compiled Kotlin/Wasm test executables in headless Chrome, without npm, karma or mocha.

Used by scripts/wasm-tests.sh, which compiles them. For each module it serves the test modules, the Skiko runtime and a
page that provides the `describe`/`it` functions kotlin-test looks for, runs the tests one after another and collects
the results over HTTP.
"""

import json
import os
import pathlib
import queue
import shutil
import subprocess
import sys
import tempfile
import threading
import urllib.parse
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer

# Seconds without any report from the page before the run counts as hung.
IDLE_LIMIT = 180

PAGE = """<!doctype html>
<meta charset="utf-8">
<body>
<script>
  const tests = [], path = [];
  const group = (name, fn, skip) => { path.push({ name, skip }); try { fn(); } finally { path.pop(); } };
  const add = (name, fn, skip) => tests.push({
    name: [...path.map(p => p.name), name].join(' > '), fn, skip: skip || path.some(p => p.skip),
  });
  globalThis.kotlinTest = {};  // karma's kotlin-test namespace; no adapterTransformer
  globalThis.describe = (name, fn) => group(name, fn, false);
  globalThis.xdescribe = (name, fn) => group(name, fn, true);
  globalThis.it = (name, fn) => add(name, fn, false);
  globalThis.xit = (name, fn) => add(name, fn, true);
  const post = body => fetch('/result', { method: 'POST', body: JSON.stringify(body) });
  const print = console.log.bind(console);
  let lines = 0;  // requests can overtake each other, so log lines are numbered
  console.log = (...args) => { post({ log: args.join(' '), line: lines++ }); print(...args); };
  addEventListener('error', e => post({ log: 'error: ' + e.message }));
  addEventListener('unhandledrejection', e => post({ log: 'unhandled rejection: ' + (e.reason?.message ?? e.reason) }));
</script>
<script type="module">
  try {
    const module = await import('./ENTRY');
    module.startUnitTests();
    const filter = new URLSearchParams(location.search).get('filter') ?? '';
    const selected = tests.filter(test => test.name.includes(filter));
    await post({ total: selected.length });
    for (const test of selected) {
      if (test.skip) { await post({ name: test.name, status: 'skipped' }); continue; }
      await post({ start: test.name });
      try {
        await test.fn();
        await post({ name: test.name, status: 'passed' });
      } catch (e) {
        await post({ name: test.name, status: 'failed', message: String(e?.message ?? e), stack: String(e?.stack ?? '') });
      }
    }
    await post({ done: true });
  } catch (e) {
    await post({ fatal: String(e?.stack ?? e) });
  }
</script>
"""


def chrome():
    candidates = [
        os.environ.get("CHROME"),
        "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
        shutil.which("google-chrome"),
        shutil.which("chromium"),
        shutil.which("chromium-browser"),
    ]
    for candidate in candidates:
        if candidate and os.path.exists(candidate):
            return candidate
    sys.exit("No Chrome or Chromium found; set CHROME to its executable.")


def run(root, module, selection):
    build = root / module / "build"
    compiled = build / "compileSync/wasmJs/test/testDevelopmentExecutable/kotlin"
    entries = [p for p in compiled.glob("*-test.mjs")]
    if len(entries) != 1:
        sys.exit(f"{module}: no compiled test executable in {compiled}")
    report = build / "reports/wasmJsChromeTest"
    report.mkdir(parents=True, exist_ok=True)
    reports = queue.Queue()

    with tempfile.TemporaryDirectory(prefix="uisdk-wasm-") as temp:
        site = pathlib.Path(temp, "site")
        shutil.copytree(compiled, site)
        for extra in [build / "compose/skiko-wasmJs-test-runtime", build / "processedResources/wasmJs/test"]:
            if extra.is_dir():
                shutil.copytree(extra, site, dirs_exist_ok=True)
        (site / "index.html").write_text(PAGE.replace("ENTRY", entries[0].name))

        class Handler(SimpleHTTPRequestHandler):
            extensions_map = {**SimpleHTTPRequestHandler.extensions_map, ".mjs": "text/javascript", ".wasm": "application/wasm"}

            def __init__(self, *args, **kwargs):
                super().__init__(*args, directory=str(site), **kwargs)

            def do_POST(self):
                reports.put(json.loads(self.rfile.read(int(self.headers["Content-Length"]))))
                self.send_response(204)
                self.end_headers()

            def log_message(self, *args):
                pass

        server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        with open(report / "chrome.log", "w") as log:
            browser = subprocess.Popen(
                [
                    chrome(), "--headless=new", "--no-first-run", "--no-default-browser-check",
                    "--disable-background-timer-throttling", "--disable-renderer-backgrounding",
                    f"--user-data-dir={temp}/profile",
                    f"http://127.0.0.1:{server.server_port}/index.html?{urllib.parse.urlencode({'filter': selection})}",
                ],
                stdout=log, stderr=log,
            )
            results, logs, total, running, problem = [], [], None, None, None
            try:
                while True:
                    try:
                        message = reports.get(timeout=IDLE_LIMIT)
                    except queue.Empty:
                        problem = f"no report for {IDLE_LIMIT}s while running {running}"
                        break
                    if "done" in message:
                        break
                    if "fatal" in message:
                        problem = message["fatal"]
                        break
                    if "total" in message:
                        total = message["total"]
                    elif "start" in message:
                        running = message["start"]
                    elif "log" in message:
                        logs.append((message.get("line", 0), message["log"]))
                    else:
                        results.append(message)
            finally:
                browser.terminate()
                try:
                    browser.wait(timeout=20)
                except subprocess.TimeoutExpired:
                    browser.kill()
                    browser.wait()
                server.shutdown()

    logs = [text for _, text in sorted(logs, key=lambda entry: entry[0])]
    (report / "results.json").write_text(json.dumps({"results": results, "logs": logs, "problem": problem}, indent=1))
    count = {status: sum(r["status"] == status for r in results) for status in ("passed", "failed", "skipped")}
    print(f"{module}: {count['passed']} passed, {count['failed']} failed, {count['skipped']} skipped (of {total})")
    for result in results:
        if result["status"] == "failed":
            print(f"  FAILED {result['name']}: {result['message'][:300]}")
    if problem:
        print(f"  {problem}")
    ok = not problem and not count["failed"] and total == len(results) and count["passed"] > 0
    if not ok:
        print(f"  see {report}/results.json")
    return ok


if __name__ == "__main__":
    repository = pathlib.Path(__file__).resolve().parent.parent
    # FILTER narrows the run to tests whose "package > Class > method" name contains it.
    outcomes = [run(repository, name, os.environ.get("FILTER", "")) for name in sys.argv[1:]]
    sys.exit(0 if all(outcomes) else 1)
