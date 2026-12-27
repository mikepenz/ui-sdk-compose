/* ui-sdk-compose docs: theme toggle, copy buttons, mobile menu, TOC scroll-spy, client-side search. No dependencies. */
(function () {
  "use strict";
  var doc = document;
  var root = doc.documentElement;
  var base = (doc.body && doc.body.getAttribute("data-base")) || "";

  /* ---- theme ---- */
  function setTheme(t) {
    root.setAttribute("data-theme", t);
    try { localStorage.setItem("uisdk-theme", t); } catch (e) { /* private mode */ }
  }
  var mq = window.matchMedia ? window.matchMedia("(prefers-color-scheme: dark)") : null;
  if (mq && mq.addEventListener) {
    mq.addEventListener("change", function (e) {
      var stored = null;
      try { stored = localStorage.getItem("uisdk-theme"); } catch (err) { /* ignore */ }
      if (stored !== "light" && stored !== "dark") root.setAttribute("data-theme", e.matches ? "dark" : "light");
    });
  }
  doc.addEventListener("click", function (e) {
    var t = e.target.closest ? e.target.closest("[data-theme-toggle]") : null;
    if (t) { setTheme(root.getAttribute("data-theme") === "dark" ? "light" : "dark"); }
  });

  /* ---- copy buttons ---- */
  function copyText(text) {
    if (navigator.clipboard && navigator.clipboard.writeText) return navigator.clipboard.writeText(text);
    return new Promise(function (resolve, reject) {
      var ta = doc.createElement("textarea");
      ta.value = text; ta.setAttribute("readonly", ""); ta.style.position = "fixed"; ta.style.opacity = "0";
      doc.body.appendChild(ta); ta.select();
      try { doc.execCommand("copy") ? resolve() : reject(); } catch (err) { reject(err); }
      doc.body.removeChild(ta);
    });
  }
  doc.addEventListener("click", function (e) {
    var btn = e.target.closest ? e.target.closest(".copy") : null;
    if (!btn) return;
    var code = btn.closest(".code");
    var el = code && code.querySelector("pre code");
    if (!el) return;
    copyText(el.textContent.replace(/\n$/, "")).then(function () {
      btn.textContent = "Copied"; btn.classList.add("copied");
      setTimeout(function () { btn.textContent = "Copy"; btn.classList.remove("copied"); }, 1600);
    }, function () { btn.textContent = "Press Ctrl/Cmd+C"; });
  });

  /* ---- mobile menu ---- */
  var menuBtn = doc.querySelector("[data-menu]");
  var scrim = doc.querySelector("[data-scrim]");
  // The header links are hidden on small screens, so the drawer carries a copy of them. Pages without a sidebar
  // (landing, 404) get a drawer and scrim of their own.
  var mainNav = doc.querySelector(".main-nav");
  if (menuBtn && mainNav) {
    var drawer = doc.querySelector("[data-sidebar]");
    if (!drawer) {
      drawer = doc.createElement("aside");
      drawer.className = "sidebar sidebar-standalone";
      drawer.setAttribute("data-sidebar", "");
      drawer.setAttribute("aria-label", "Site navigation");
      doc.body.appendChild(drawer);
    }
    var mobileNav = doc.createElement("nav");
    mobileNav.className = "mobile-nav";
    mobileNav.setAttribute("aria-label", "Sections");
    mobileNav.innerHTML = mainNav.innerHTML;
    drawer.insertBefore(mobileNav, drawer.firstChild);
    if (!scrim) {
      scrim = doc.createElement("div");
      scrim.className = "scrim";
      scrim.hidden = true;
      doc.body.appendChild(scrim);
    }
  }
  function setMenu(open) {
    doc.body.classList.toggle("menu-open", open);
    if (menuBtn) menuBtn.setAttribute("aria-expanded", open ? "true" : "false");
    if (scrim) scrim.hidden = !open;
  }
  if (menuBtn) menuBtn.addEventListener("click", function () { setMenu(!doc.body.classList.contains("menu-open")); });
  if (scrim) scrim.addEventListener("click", function () { setMenu(false); });
  var current = doc.querySelector(".sidebar a[aria-current='page']");
  if (current && current.scrollIntoView) {
    var sb = doc.querySelector("[data-sidebar]");
    if (sb) sb.scrollTop = Math.max(0, current.offsetTop - sb.clientHeight / 3);
  }

  /* ---- TOC scroll-spy ---- */
  var tocLinks = [].slice.call(doc.querySelectorAll(".toc a"));
  if (tocLinks.length && "IntersectionObserver" in window) {
    var map = {};
    tocLinks.forEach(function (a) { map[decodeURIComponent(a.getAttribute("href").slice(1))] = a; });
    var heads = Object.keys(map).map(function (id) { return doc.getElementById(id); }).filter(Boolean);
    var visible = {};
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (en) { visible[en.target.id] = en.isIntersecting; });
      var first = heads.filter(function (h) { return visible[h.id]; })[0];
      if (!first) return;
      tocLinks.forEach(function (a) { a.classList.remove("active"); });
      map[first.id].classList.add("active");
    }, { rootMargin: "-70px 0px -65% 0px" });
    heads.forEach(function (h) { io.observe(h); });
  }

  /* ---- search ---- */
  var modal = doc.querySelector("[data-search-modal]");
  var input = doc.querySelector("[data-search-input]");
  var list = doc.querySelector("[data-search-results]");
  var index = null, loading = null, selected = 0, shown = [];

  function loadIndex() {
    if (index) return Promise.resolve(index);
    if (!loading) {
      loading = fetch(base + "/search-index.json").then(function (r) { return r.json(); }).then(function (j) { index = j; return j; })
        .catch(function () { index = []; return index; });
    }
    return loading;
  }
  function escapeHtml(s) { return s.replace(/[&<>"]/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]; }); }
  function highlight(text, terms) {
    var out = escapeHtml(text);
    terms.forEach(function (t) {
      if (!t) return;
      var re = new RegExp("(" + t.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") + ")", "ig");
      out = out.replace(re, "<mark>$1</mark>");
    });
    return out;
  }
  function snippet(text, terms) {
    if (!text) return "";
    var lower = text.toLowerCase(), at = -1;
    for (var i = 0; i < terms.length; i++) { at = lower.indexOf(terms[i]); if (at >= 0) break; }
    var start = Math.max(0, at - 40);
    return (start > 0 ? "…" : "") + text.slice(start, start + 150) + (text.length > start + 150 ? "…" : "");
  }
  function search(q) {
    var terms = q.toLowerCase().split(/[\s,]+/).filter(Boolean);
    if (!terms.length) return { terms: [], items: [] };
    var results = [];
    (index || []).forEach(function (p) {
      var title = p.t.toLowerCase(), desc = (p.d || "").toLowerCase(), grp = (p.g || "").toLowerCase();
      var pageHit = terms.every(function (t) { return title.indexOf(t) >= 0 || desc.indexOf(t) >= 0 || grp.indexOf(t) >= 0; });
      var perPage = [];
      if (pageHit) {
        var ps = 50 + (title === terms.join(" ") ? 100 : 0) + terms.reduce(function (a, t) { return a + (title.indexOf(t) === 0 ? 30 : title.indexOf(t) >= 0 ? 20 : 4); }, 0);
        perPage.push({ page: p, head: null, score: ps, text: p.d });
      }
      (p.x || []).forEach(function (s) {
        var h = (s.h || "").toLowerCase(), x = (s.x || "").toLowerCase(), k = (s.k || "").toLowerCase();
        var ok = terms.every(function (t) { return title.indexOf(t) >= 0 || h.indexOf(t) >= 0 || x.indexOf(t) >= 0 || k.indexOf(t) >= 0; });
        if (!ok || !s.h) return;
        var sc = terms.reduce(function (a, t) {
          return a + (h.indexOf(t) >= 0 ? 12 : 0) + (title.indexOf(t) >= 0 ? 6 : 0) + (x.indexOf(t) >= 0 ? 3 : 0) + (k.indexOf(t) >= 0 ? 2 : 0);
        }, 0);
        perPage.push({ page: p, head: s, score: sc, text: s.x });
      });
      if (!pageHit) {
        // body-only match: the page itself is a weaker hit through its intro section
        (p.x || []).forEach(function (s) {
          if (s.h) return;
          var x = (s.x || "").toLowerCase(), k = (s.k || "").toLowerCase();
          if (terms.every(function (t) { return title.indexOf(t) >= 0 || x.indexOf(t) >= 0 || k.indexOf(t) >= 0; })) perPage.push({ page: p, head: null, score: 8, text: s.x });
        });
      }
      perPage.sort(function (a, b) { return b.score - a.score; });
      results = results.concat(perPage.slice(0, 2));
    });
    results.sort(function (a, b) { return b.score - a.score; });
    return { terms: terms, items: results.slice(0, 14) };
  }
  function render(q) {
    var res = search(q);
    if (!q.trim()) { list.innerHTML = ""; shown = []; return; }
    shown = res.items;
    selected = 0;
    if (!shown.length) { list.innerHTML = '<li class="search-empty">No results for “' + escapeHtml(q) + '”.</li>'; return; }
    list.innerHTML = shown.map(function (r, i) {
      var href = r.page.u + (r.head && r.head.i ? "#" + r.head.i : "");
      return '<li><a href="' + escapeHtml(href) + '" role="option" aria-selected="' + (i === 0) + '" data-i="' + i + '">' +
        '<div class="sr-top"><span class="sr-title">' + highlight(r.page.t, res.terms) + "</span>" +
        (r.head && r.head.h ? '<span class="sr-head">› ' + highlight(r.head.h, res.terms) + "</span>" : "") +
        '<span class="sr-tag">' + escapeHtml(r.page.g || r.page.s || "") + "</span></div>" +
        '<div class="sr-snip">' + highlight(snippet(r.text || "", res.terms), res.terms) + "</div></a></li>";
    }).join("");
  }
  function select(i) {
    var links = list.querySelectorAll("a");
    if (!links.length) return;
    selected = (i + links.length) % links.length;
    links.forEach(function (a, n) { a.setAttribute("aria-selected", n === selected ? "true" : "false"); });
    links[selected].scrollIntoView({ block: "nearest" });
  }
  function openSearch() {
    if (!modal) return;
    modal.hidden = false;
    input.value = "";
    list.innerHTML = "";
    input.focus();
    loadIndex();
  }
  function closeSearch() { if (modal) { modal.hidden = true; } }
  if (modal) {
    doc.addEventListener("click", function (e) {
      var t = e.target.closest ? e.target.closest("[data-search-open]") : null;
      if (t) { e.preventDefault(); openSearch(); }
      if (e.target.closest && e.target.closest("[data-search-close]")) closeSearch();
      if (e.target.closest && e.target.closest(".search-results a")) closeSearch();
    });
    input.addEventListener("input", function () { loadIndex().then(function () { render(input.value); }); });
    input.addEventListener("keydown", function (e) {
      if (e.key === "ArrowDown") { e.preventDefault(); select(selected + 1); }
      else if (e.key === "ArrowUp") { e.preventDefault(); select(selected - 1); }
      else if (e.key === "Enter") {
        var a = list.querySelectorAll("a")[selected];
        if (a) { e.preventDefault(); window.location.href = a.getAttribute("href"); }
      }
    });
  }
  doc.addEventListener("keydown", function (e) {
    if (!modal) return;
    var tag = (e.target && e.target.tagName || "").toLowerCase();
    var typing = tag === "input" || tag === "textarea" || tag === "select" || (e.target && e.target.isContentEditable);
    if ((e.key === "k" || e.key === "K") && (e.metaKey || e.ctrlKey)) { e.preventDefault(); modal.hidden ? openSearch() : closeSearch(); }
    else if (e.key === "/" && !typing && !e.metaKey && !e.ctrlKey && !e.altKey) { e.preventDefault(); openSearch(); }
    else if (e.key === "Escape" && !modal.hidden) { e.preventDefault(); closeSearch(); }
    else if (e.key === "Escape" && doc.body.classList.contains("menu-open")) { setMenu(false); }
  });
})();
