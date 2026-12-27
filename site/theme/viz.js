/* Interactive explanations. Each mirrors the rules of the class it names; no dependencies. */
(function () {
  "use strict";
  var doc = document;
  var reduced = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  function all(sel, el) { return Array.prototype.slice.call((el || doc).querySelectorAll(sel)); }
  function one(sel, el) { return (el || doc).querySelector(sel); }
  function on(el, type, fn) { el.addEventListener(type, fn); }
  function each(name, fn) { all('[data-viz="' + name + '"]').forEach(fn); }
  /* Lights the nodes of a flow one after the other; all at once with reduced motion. */
  function sequence(steps, apply) {
    var timers = sequence.timers.get(apply) || [];
    timers.forEach(clearTimeout);
    if (reduced) { steps.forEach(apply); return; }
    sequence.timers.set(apply, steps.map(function (s, i) { return setTimeout(function () { apply(s, i); }, i * 700); }));
  }
  sequence.timers = new Map();

  each("chain", function (v) {
    if (!("IntersectionObserver" in window) || reduced) return;
    var io = new IntersectionObserver(function (es) { if (es[0].isIntersecting) { v.classList.add("play"); io.disconnect(); } }, { threshold: 0.5 });
    io.observe(v);
  });

  each("roving", function (v) {
    var items = all(".item", v), log = one(".viz-log", v), loop = one("[data-loop]", v), stop = 0;
    function setStop(i, focus, why) {
      stop = i;
      items.forEach(function (b, k) { b.tabIndex = k === i ? 0 : -1; });
      if (focus) items[i].focus();
      log.textContent = why + " " + items[i].textContent + " is focused and is now the Tab stop.";
    }
    function press(key) {
      var n = items.length, next = null;
      if (key === "Home") next = 0;
      else if (key === "End") next = n - 1;
      else if (key === "ArrowRight") next = stop + 1 < n ? stop + 1 : loop.checked ? 0 : stop;
      else if (key === "ArrowLeft") next = stop > 0 ? stop - 1 : loop.checked ? n - 1 : stop;
      if (next === null) return false;
      setStop(next, true, key + ":");
      return true;
    }
    items.forEach(function (b, i) {
      on(b, "focus", function () { if (i !== stop) setStop(i, false, "Focus:"); });
      on(b, "click", function () { setStop(i, true, "Press:"); });
      on(b, "keydown", function (e) { if (!e.altKey && !e.ctrlKey && !e.metaKey && press(e.key)) e.preventDefault(); });
    });
    all("[data-key]", v).forEach(function (b) { on(b, "click", function () { press(b.getAttribute("data-key")); }); });
  });

  /* SelectionState: press, keydown, extend and navigate (multiple). */
  each("selection", function (v) {
    var rows = all('[role="option"]', v), log = one(".viz-log", v);
    var selected = [], anchor = null, base = [], result = [], focused = 0, touch = false;
    var same = function (a, b) { return a.length === b.length && a.every(function (x, i) { return x === b[i]; }); };
    function setAnchor(k) { anchor = k; base = selected.slice(); result = base; }
    function choose(k) { selected = [k]; anchor = k; base = selected; result = selected; }
    function toggle(k) {
      selected = selected.indexOf(k) >= 0 ? selected.filter(function (x) { return x !== k; }) : selected.concat(k);
      anchor = k; base = selected; result = selected;
    }
    function extend(k, from) {
      if (anchor === null || !same(selected, result)) { if (anchor === null) anchor = from === null ? k : from; base = selected.slice(); }
      var lo = Math.min(anchor, k), hi = Math.max(anchor, k), next = base.slice();
      for (var i = lo; i <= hi; i++) if (base.indexOf(i) < 0) next.push(i);
      selected = next; result = next;
    }
    function render(rule, text) {
      rows.forEach(function (r, i) {
        r.setAttribute("aria-selected", selected.indexOf(i) >= 0);
        r.classList.toggle("anchor-row", anchor === i);
        r.tabIndex = i === focused ? 0 : -1;
      });
      all("[data-rule]", v).forEach(function (d) { d.classList.toggle("on", d.getAttribute("data-rule") === rule); });
      var names = selected.slice().sort().map(function (i) { return rows[i].textContent; });
      log.textContent = text + " Selected: " + (names.join(", ") || "nothing") + ".";
    }
    rows.forEach(function (r, i) {
      on(r, "pointerdown", function (e) { touch = e.pointerType === "touch"; if (e.shiftKey) e.preventDefault(); });
      on(r, "click", function (e) {
        var rule = "click";
        if (touch) { toggle(i); rule = "primary"; }
        else if (e.shiftKey) { extend(i, null); rule = "shift"; }
        else if (e.ctrlKey || e.metaKey) { toggle(i); rule = "primary"; }
        else choose(i);
        focused = i; r.focus(); render(rule, "");
      });
      on(r, "keydown", function (e) {
        var k = e.key;
        if (e.altKey) return;
        if (k === "ArrowDown" || k === "ArrowUp") {
          var from = focused, to = Math.max(0, Math.min(rows.length - 1, focused + (k === "ArrowDown" ? 1 : -1)));
          focused = to;
          if (e.shiftKey) { extend(to, from); render("shift", ""); } else { setAnchor(to); render("", "Focus moved, anchor too."); }
          rows[to].focus();
        } else if (k === " ") { toggle(i); render("space", ""); }
        else if ((e.ctrlKey || e.metaKey) && k.toLowerCase() === "a") {
          selected = selected.length === rows.length ? [] : rows.map(function (_, n) { return n; }); render("all", "");
        } else if (k === "Escape" && selected.length) { selected = []; anchor = null; base = []; result = []; render("esc", ""); }
        else return;
        e.preventDefault();
      });
    });
  });

  /* Typeahead.type: 500 ms buffer, repeated letter cycles. */
  each("typeahead", function (v) {
    var list = one(".list", v), rows = all('[role="option"]', v), out = one("output", v), timer = one(".timer", v), log = one(".viz-log", v);
    var buffer = "", lastAt = 0, current = -1, DELAY = 500;
    var slow = 1;
    function type(c, now) {
      if (buffer === "" || now - lastAt >= DELAY) buffer = "";
      if (c === " " && buffer === "") return false;
      buffer += c; lastAt = now;
      var q = buffer.toLowerCase(), first = q.charAt(0);
      var repeated = q.length > 1 && q.split("").every(function (x) { return x === first; });
      var cycling = repeated || q.length === 1;
      var needle = repeated ? first : q, start = cycling ? current + 1 : Math.max(current, 0), hit = -1;
      for (var s = 0; s < rows.length && hit < 0; s++) {
        var i = (start + s) % rows.length;
        if (rows[i].textContent.toLowerCase().indexOf(needle) === 0) hit = i;
      }
      if (hit >= 0) current = hit;
      rows.forEach(function (r, i) { r.classList.toggle("on", i === current); r.setAttribute("aria-selected", i === current); });
      out.textContent = buffer;
      log.textContent = hit < 0 ? "“" + buffer + "”: no match, highlight stays." : "“" + buffer + "” → " + rows[hit].textContent + (repeated ? " (same letter again: cycle)" : "");
      if (timer.animate && !reduced) timer.animate([{ transform: "scaleX(1)" }, { transform: "scaleX(0)" }], { duration: DELAY * slow });
      return true;
    }
    on(list, "keydown", function (e) {
      if (e.key.length !== 1 || e.ctrlKey || e.metaKey || e.altKey) return;
      slow = 1;
      if (type(e.key, Date.now())) { e.preventDefault(); e.stopPropagation(); }
    });
    all("[data-type]", v).forEach(function (b) {
      on(b, "click", function () {
        buffer = ""; current = -1;
        var chars = b.getAttribute("data-type").split(""), fake = Date.now();
        chars.forEach(function (c, i) { setTimeout(function () { type(c, fake + i * 100); }, i * 450); });
      });
    });
  });

  /* LayerStack: escape() and pointerDown() ask the top layer only. */
  each("popups", function (v) {
    var stage = one(".stack-stage", v), layers = all(".layer", v), log = one(".viz-log", v), page = one(".page-btn", v);
    var modal = [true, false, false], size = 0, count = 0;
    function render(text) {
      layers.forEach(function (l, i) { l.hidden = i >= size; l.classList.toggle("top", i === size - 1); });
      if (text) log.textContent = text + " Stack: " + size + ".";
    }
    function escape() { if (!size) { render("No layer: Escape is not consumed."); return false; } var n = size--; render("Escape → layer " + n + " is asked to close, reason escape-key."); return true; }
    on(one("[data-open]", v), "click", function () { if (size < 3) { size++; render("Opened layer " + size + "."); } });
    on(one("[data-escape]", v), "click", escape);
    on(one("[data-clear]", v), "click", function () { size = 0; count = 0; one("b", page).textContent = 0; render("Reset."); });
    on(v, "keydown", function (e) { if (e.key === "Escape" && escape()) e.preventDefault(); });
    on(stage, "click", function (e) {
      var hit = e.target.closest(".layer"), onPage = !!e.target.closest(".page-btn");
      if (hit && Number(hit.getAttribute("data-layer")) === size - 1) { render("Inside the top layer: nothing closes."); return; }
      var text = "", consumed = false;
      if (size) { consumed = modal[size - 1]; text = "Outside press → layer " + size + " is asked to close, reason outside-press" + (consumed ? "; it is modal, so the press is consumed." : "."); size--; }
      if (onPage) {
        var inert = consumed || modal.slice(0, size).some(Boolean);
        if (!inert) one("b", page).textContent = ++count;
        text += inert ? " The page button does not react." : " The page button got the press.";
      }
      render(text || "Nothing open.");
    });
  });

  /* Controllable.request: same value → nothing; callback; canceled → nothing; uncontrolled → write. */
  each("controlled", function (v) {
    var sw = one(".switch", v), ctl = one("[data-controlled]", v), store = one("[data-store]", v), cancel = one("[data-cancel]", v), log = one(".viz-log", v), value = false;
    var apply = function (s) { if (s.id) one('[data-n="' + s.id + '"]', v).classList.add(s.cls || "on"); if (s.text) log.textContent = s.text; if (s.set !== undefined) sw.setAttribute("aria-checked", s.set); };
    var clear = function () { all(".node", v).forEach(function (n) { n.classList.remove("on", "bad"); }); };
    function modes() { store.disabled = !ctl.checked; one("[data-writer]", v).textContent = ctl.checked ? "you pass the value back" : "the component's own state"; clear(); }
    on(ctl, "change", modes);
    on(sw, "click", function () {
      var next = !value, steps = [{ id: "input" }, { id: "callback", text: "onCheckedChange(" + next + ", details)" }];
      clear();
      if (cancel.checked) steps.push({ id: "cancel", cls: "bad", text: "details.cancel(): refused. The switch stays " + value + "." });
      else if (ctl.checked && !store.checked) steps.push({ id: "cancel" }, { id: "write", cls: "bad", text: "Controlled and you did not store it: the switch stays " + value + "." });
      else { value = next; steps.push({ id: "cancel" }, { id: "write", set: next, text: (ctl.checked ? "You pass checked = " : "The component writes ") + next + "." }); }
      sequence(steps, apply);
    });
    modes();
  });

  /* FormState.submit: every required or invalid control first, then data. */
  each("form", function (v) {
    var inputs = all("input", v), log = one(".viz-log", v), out = one("[data-out]", v);
    var apply = function (s) { one('[data-n="' + s.id + '"]', v).classList.add(s.cls || "on"); if (s.run) s.run(); if (s.text) log.textContent = s.text; };
    function clear() { all(".node", v).forEach(function (n) { n.classList.remove("on", "bad"); }); inputs.forEach(function (i) { i.removeAttribute("aria-invalid"); i.nextElementSibling.textContent = ""; }); out.textContent = "values by name"; }
    function error(i) {
      var name = i.getAttribute("data-name");
      if (name === "name") return i.value ? "" : "required";
      return !i.value || /^[^\s@]+@[^\s@]+$/.test(i.value) ? "" : "not an email address";
    }
    function submit() {
      clear();
      var bad = inputs.filter(error), steps = [{ id: "submit" }, { id: "check" }];
      if (bad.length) steps.push({ id: "invalid", cls: "bad", text: "onInvalid([" + bad.map(function (i) { return i.getAttribute("data-name"); }).join(", ") + "]); onSubmit is not called.", run: function () {
        bad.forEach(function (i) { i.setAttribute("aria-invalid", "true"); i.nextElementSibling.textContent = error(i); }); bad[0].focus();
      } });
      else steps.push({ id: "data", text: "Submitted.", run: function () { out.textContent = inputs.map(function (i) { return i.getAttribute("data-name") + " = \"" + i.value + "\""; }).join(", "); } });
      sequence(steps, apply);
    }
    on(one("[data-submit]", v), "click", submit);
    inputs.forEach(function (i) { on(i, "keydown", function (e) { if (e.key === "Enter") { e.preventDefault(); submit(); } }); });
    on(one("[data-reset]", v), "click", function () { clear(); inputs.forEach(function (i) { i.value = i.defaultValue; }); log.textContent = "Reset: every control is back at its default value, errors hidden."; });
  });

  each("agent", function (v) {
    var log = one(".viz-log", v), sw = one("[data-sw]", v), refuse = one("[data-refuse]", v);
    var apply = function (s) {
      all(".on", v).forEach(function (n) { if (n !== sw) n.classList.remove("on"); });
      if (s.at) one(s.at, v).classList.add("on");
      if (s.run) s.run();
      log.textContent = s.text;
    };
    on(one("[data-play]", v), "click", function () {
      sw.classList.remove("on");
      var steps = [
        { at: '[data-l="socket"]', text: "The debug app has dialled in to the host; both sides proved the token." },
        { at: '[data-n="agent"]', text: 'ui_act {"steps":[{"on":"Urgent","do":"set","value":true}]}' },
        { at: '[data-l="mcp"]', text: "The host receives the MCP call." },
        { at: '[data-n="host"]', text: "…and forwards it over the app's connection." },
        { at: '[data-n="app"]', text: "UiAgent finds “Urgent” and asks AgentPolicy." }
      ];
      steps.push(refuse.checked
        ? { at: '[data-n="app"]', text: "Refused: nothing runs, the reply says so." }
        : { at: '[data-n="app"]', text: 'ok 1/1\nchanged: e29 "Urgent" off -> on', run: function () { sw.classList.add("on"); } });
      sequence(steps, apply);
    });
  });

  each("one-element", function (v) {
    var boxes = one(".boxes", v), log = one(".viz-log", v);
    all("button[data-mode]", v).forEach(function (b) {
      on(b, "click", function () {
        var mode = b.getAttribute("data-mode");
        boxes.setAttribute("data-mode", mode);
        all("button[data-mode]", v).forEach(function (x) { x.setAttribute("aria-pressed", x === b); });
        log.textContent = mode === "render"
          ? "Your element replaces the library's. Put the wiring modifier on exactly one element; your part modifier stays on a box around it."
          : "One element carries both modifiers: Box(modifier.then(wiring)).";
      });
    });
  });

  /* Walkthrough: a chain of steps, one panel at a time. Without this script every panel shows. */
  all(".walkthrough").forEach(function (w, wn) {
    var steps = all(".wt-step", w), nav = doc.createElement("div");
    nav.className = "wt-nav"; nav.setAttribute("role", "tablist");
    var tabs = steps.map(function (s, i) {
      var t = doc.createElement("button");
      t.type = "button"; t.setAttribute("role", "tab"); t.id = "wt-" + wn + "-" + i; t.textContent = s.getAttribute("data-step");
      s.setAttribute("role", "tabpanel"); s.setAttribute("aria-labelledby", t.id);
      on(t, "click", function () { show(i); });
      on(t, "keydown", function (e) {
        var n = e.key === "ArrowRight" ? i + 1 : e.key === "ArrowLeft" ? i - 1 : e.key === "Home" ? 0 : e.key === "End" ? steps.length - 1 : null;
        if (n === null) return;
        n = (n + steps.length) % steps.length; show(n); tabs[n].focus(); e.preventDefault();
      });
      nav.appendChild(t);
      return t;
    });
    function show(n) {
      steps.forEach(function (s, i) { s.classList.toggle("on", i === n); tabs[i].setAttribute("aria-selected", i === n); tabs[i].tabIndex = i === n ? 0 : -1; });
    }
    w.insertBefore(nav, w.firstChild); w.classList.add("ready"); show(0);
  });

  /* Keyboard maps: a cap or a real key lights the rows that use it. */
  var ALIAS = { Escape: "esc", Tab: "tab", Shift: "shift", Control: "ctrl", Meta: "ctrl", Alt: "alt", " ": "space", Enter: "enter", Backspace: "bksp", Delete: "bksp", Home: "home", End: "end", PageUp: "pg", PageDown: "pg", ArrowLeft: "left", ArrowUp: "up", ArrowDown: "down", ArrowRight: "right" };
  all("[data-keymap]").forEach(function (m) {
    var caps = all("button.cap", m), rows = all("tr[data-keys]", m), hint = one("[data-keytry]", m);
    function light(id) {
      caps.forEach(function (c) { c.setAttribute("aria-pressed", c.getAttribute("data-cap") === id); });
      var n = 0;
      rows.forEach(function (r) { var hit = id !== null && r.getAttribute("data-keys").split(" ").indexOf(id) >= 0; r.classList.toggle("hit", hit); if (hit) n++; });
      return n;
    }
    caps.forEach(function (c) { on(c, "click", function () { light(c.getAttribute("aria-pressed") === "true" ? null : c.getAttribute("data-cap")); }); });
    on(hint, "keydown", function (e) {
      var id = ALIAS[e.key] || (e.key.length === 1 && /[a-z0-9]/i.test(e.key) ? "az" : null);
      if (id === null || (e.key.length === 1 && (e.ctrlKey || e.metaKey))) return;
      var n = light(id);
      hint.textContent = (e.key === " " ? "Space" : e.key) + ": " + (n ? n + " row" + (n > 1 ? "s" : "") + " below." : "not used here.");
      if (e.key !== "Tab") e.preventDefault();
    });
  });

  /* The live demo loads only on request: it is several megabytes. */
  all("[data-demo]").forEach(function (d) {
    var stage = one(".demo-stage", d);
    on(one("button", stage), "click", function () {
      var f = doc.createElement("iframe");
      f.src = d.getAttribute("data-demo") + "&embed=1" + (doc.documentElement.getAttribute("data-theme") === "dark" ? "&dark=1" : "");
      f.title = "Live sample app";
      stage.textContent = ""; stage.classList.add("live"); stage.appendChild(f);
    });
  });

  /* A link into a collapsed block opens it. */
  function reveal() {
    var t = location.hash && doc.getElementById(decodeURIComponent(location.hash.slice(1)));
    if (!t) return;
    for (var d = t.closest("details"); d; d = d.parentElement.closest("details")) d.open = true;
    var step = t.closest(".wt-step");
    if (step && !step.classList.contains("on")) { var tab = doc.getElementById(step.getAttribute("aria-labelledby")); if (tab) tab.click(); }
    t.scrollIntoView();
  }
  on(window, "hashchange", reveal);
  reveal();
})();
