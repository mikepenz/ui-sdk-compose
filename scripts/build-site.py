#!/usr/bin/env python3
"""Static site generator for the ui-sdk-compose documentation (Python 3 standard library only).

    python3 scripts/build-site.py [--out site/dist] [--base /ui-sdk-compose] [--site-url https://owner.github.io/repo]
                                  [--github https://github.com/owner/repo] [--demo DIR]
                                  [--check] [--strict]

Reads ``site/content/**/*.md`` (flat ``key: value`` front matter between ``---`` lines, GitHub-flavoured markdown),
expands compiled snippets (a fenced ``kotlin src="path#region"`` block with an empty body; ``json src="path"`` takes a whole
file), publishes the agent skills (``skills/``) and tool schemas (``docs/agent-tools.json``), and writes a self-contained
static site (HTML, CSS, JS, search index, per-page ``.md``, ``llms.txt`` files) that works from any sub-path.

``--demo DIR`` copies the browser demo (built by ``./gradlew :sample:wasmDemo`` into ``sample/build/wasmDemo``) to
``<out>/demo/``. Without it ``<out>/demo/`` is a placeholder page, so links to the demo never break.

``--check`` builds in memory, validates everything (includes, internal links, front matter, unique slugs, component page
sections, skill code blocks marked ``<!-- snippet: path#region -->`` against their region) and writes nothing. Exit status is 1 when there are errors (or warnings with ``--strict``).

Markdown notes (beyond plain GFM): ``::: name`` ... ``:::`` wraps rendered markdown in ``<div class="name">`` (use more
colons for the outer container when nesting); ``[x](github:path/in/repo)`` links to the repository's ``main`` branch;
``> [!NOTE]`` / ``[!TIP]`` / ``[!WARNING]`` blockquotes become callouts; raw HTML is passed through only for blocks whose
first line starts with ``<``.

Visuals: a fence ```` ```viz name ```` inserts ``site/theme/viz/name.html`` in the HTML; its body is the text equivalent,
which is what the Markdown outputs carry. ``::: walkthrough`` with ``::: step <title>`` blocks inside becomes a clickable
chain, ``::: details <summary>`` a collapsible block, and ``mark="regex"`` on a fence highlights the matching lines.
Component pages get an anatomy diagram (from ``## Composition``), a keyboard map (from the ``### Keyboard`` table) and,
where the sample app shows the component (``DEMOS``), a live embed of the browser demo.
"""
from __future__ import annotations

import argparse
import hashlib
import html
import json
import os
import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SITE = ROOT / "site"
CONTENT = SITE / "content"
THEME = SITE / "theme"
ASSETS = SITE / "assets"
VIZ = THEME / "viz"
SKILLS = ROOT / "skills"
AGENT_TOOLS = ROOT / "docs" / "agent-tools.json"

SITE_NAME = "ui-sdk-compose"
SITE_TAGLINE = "Headless behaviors and unstyled components for Compose Multiplatform"
SITE_SUMMARY = (
    "ui-sdk-compose is a Kotlin Compose Multiplatform port of ui-sdk (Vercel Labs): headless behaviors, unstyled parts and "
    "52 components with the focus, keyboard, selection, popup and accessibility behavior built in. It depends on Compose "
    "runtime, foundation and ui only (no Material) and leaves every color, size, shape and animation to your design system. "
    "An agent bridge (MCP tools ui_act, ui_snapshot, ui_query) lets coding agents operate running debug builds."
)
VERSION = "0.5.1"
DEMO_FILES = ["index.html", "demo.mjs", "demo.wasm", "skiko.mjs", "skiko.wasm"]

SECTIONS = ["start", "components", "agents", "guides"]
SECTION_TITLES = {"start": "Start", "components": "Components", "agents": "Agents", "guides": "Guides"}
NAV_LABELS = {"start": "Docs", "components": "Components", "agents": "Agents", "guides": "Guides"}
SECTION_DESCRIPTIONS = {
    "start": "Set up ui-sdk-compose and render your first component.",
    "components": "{n} unstyled components: parts, state objects, slots, keyboard behavior and accessibility.",
    "agents": "How coding agents should discover, use and extend ui-sdk-compose.",
    "guides": "Concepts and step-by-step guides: styling, controlled state, popups, keyboard, testing, building components.",
}
COMPONENT_GROUPS = [
    "Forms", "Selection", "Overlays", "Navigation", "Data display", "Layout and feedback", "Date and color", "Utilities",
]
COMPONENT_REQUIRED_SECTIONS = [
    "Installation", "Composition", "Usage", "Styling", "API Reference", "Accessibility", "Differences from ui-sdk React",
]
# Component slug -> query of the browser demo that shows it (sample/.../DeepLink.kt). Only what the sample app uses.
DEMOS = {
    "accordion": "screen=settings", "alert-dialog": "open=delete", "button": "screen=tasks", "checkbox": "task=1",
    "combobox": "task=1", "command": "open=palette", "date-input": "task=1", "dialog": "open=palette",
    "field": "screen=settings", "input": "task=1", "menu": "screen=tasks",
    "number-input": "task=1", "progress": "screen=projects", "select": "screen=settings", "slider": "screen=settings",
    "switch": "screen=settings", "tabs": "screen=tasks", "toolbar": "screen=tasks",
    "tooltip": "screen=tasks", "tree": "screen=projects",
}
ALERTS = {"NOTE": "Note", "TIP": "Tip", "IMPORTANT": "Important", "WARNING": "Warning", "CAUTION": "Caution"}


def esc(s: str) -> str:
    return html.escape(s, quote=True)


def esc_text(s: str) -> str:
    return html.escape(s, quote=False)


# ---------------------------------------------------------------------------------------------------------------------
# Diagnostics
# ---------------------------------------------------------------------------------------------------------------------

class Report:
    def __init__(self) -> None:
        self.errors: list[str] = []
        self.warnings: list[str] = []

    def error(self, msg: str) -> None:
        self.errors.append(msg)

    def warn(self, msg: str) -> None:
        self.warnings.append(msg)


REPORT = Report()


# ---------------------------------------------------------------------------------------------------------------------
# Page model
# ---------------------------------------------------------------------------------------------------------------------

class Page:
    def __init__(self, rel: str, section: str, slug: str, meta: dict[str, str], body: str, body_offset: int) -> None:
        self.rel = rel  # path under site/content, e.g. components/switch.md
        self.section = section
        self.slug = slug  # e.g. switch ; "" for section index ; "" + section "" for landing
        self.meta = meta
        self.body = body
        self.body_offset = body_offset  # line number (1-based) of the first body line in the file
        self.title = meta.get("title", slug or section)
        self.description = meta.get("description", "")
        self.group = meta.get("group", "")
        self.react = meta.get("react", "")
        try:
            self.order = int(meta.get("order", "1000"))
        except ValueError:
            self.order = 1000
        self.is_landing = section == "" and slug == ""
        self.is_index = slug == "" and section != ""
        self.generated = False
        if self.is_landing:
            self.url = "/"
        elif self.is_index:
            self.url = f"/{section}/"
        else:
            self.url = f"/{section}/{slug}/"
        self.key = self.url.rstrip("/") or "/"  # canonical page key used by links: /components/switch
        self.md_path = "/index.md" if self.is_landing else (f"/{section}/index.md" if self.is_index else f"/{section}/{slug}.md")
        self.expanded = ""  # include-expanded markdown body
        self.html = ""
        self.headings: list[tuple[int, str, str]] = []
        self.links: list[tuple[str, str]] = []
        self.sections: list[dict] = []  # search sections


def parse_front_matter(text: str, rel: str) -> tuple[dict[str, str], str, int]:
    lines = text.split("\n")
    if not lines or lines[0].strip() != "---":
        REPORT.error(f"{rel}: missing front matter (expected a leading '---' line)")
        return {}, text, 1
    meta: dict[str, str] = {}
    end = None
    for i in range(1, len(lines)):
        ln = lines[i]
        if ln.strip() == "---":
            end = i
            break
        if not ln.strip():
            continue
        m = re.match(r"^([A-Za-z_][\w-]*)\s*:\s*(.*)$", ln)
        if not m:
            REPORT.error(f"{rel}:{i + 1}: bad front matter line {ln!r} (expected 'key: value')")
            continue
        val = re.sub(r"\s+#\s.*$", "", m.group(2)).strip()
        if len(val) >= 2 and val[0] == val[-1] and val[0] in "\"'":
            val = val[1:-1]
        meta[m.group(1)] = val
    if end is None:
        REPORT.error(f"{rel}: front matter is not closed with '---'")
        return meta, "", 1
    return meta, "\n".join(lines[end + 1:]), end + 2


def load_pages() -> list[Page]:
    pages: list[Page] = []
    if not CONTENT.is_dir():
        REPORT.error(f"content directory {CONTENT} does not exist")
        return pages
    for path in sorted(CONTENT.rglob("*.md")):
        rel = path.relative_to(CONTENT).as_posix()
        meta, body, offset = parse_front_matter(path.read_text(encoding="utf-8"), rel)
        parts = rel[:-3].split("/")
        if len(parts) == 1:
            if parts[0] == "index":
                section, slug = "", ""
            else:
                REPORT.error(f"{rel}: top-level pages other than index.md are not supported (put it in a section directory)")
                continue
        elif len(parts) == 2:
            section, slug = parts[0], ("" if parts[1] == "index" else parts[1])
            if section not in SECTIONS:
                REPORT.error(f"{rel}: unknown section directory {section!r} (expected one of {', '.join(SECTIONS)})")
                continue
        else:
            REPORT.error(f"{rel}: nested directories below a section are not supported")
            continue
        declared = meta.get("section")
        if declared is not None and section and declared != section:
            REPORT.error(f"{rel}: front matter says section: {declared} but the file lives in {section}/")
        for key in ("title", "description"):
            if not meta.get(key):
                REPORT.error(f"{rel}: front matter is missing '{key}'")
        if section == "components" and slug:
            if not meta.get("group"):
                REPORT.error(f"{rel}: component page is missing 'group'")
            elif meta["group"] not in COMPONENT_GROUPS:
                REPORT.warn(f"{rel}: unknown component group {meta['group']!r} (known: {', '.join(COMPONENT_GROUPS)})")
            if not meta.get("react"):
                REPORT.warn(f"{rel}: component page has no 'react' URL")
        if "order" in meta and not re.fullmatch(r"-?\d+", meta["order"]):
            REPORT.error(f"{rel}: 'order' must be an integer, got {meta['order']!r}")
        pages.append(Page(rel, section, slug, meta, body, offset))
    seen: dict[str, str] = {}
    for p in pages:
        if p.key in seen:
            REPORT.error(f"{p.rel}: duplicate page URL {p.key} (also {seen[p.key]})")
        seen[p.key] = p.rel
    return pages


# ---------------------------------------------------------------------------------------------------------------------
# Compiled snippet includes
# ---------------------------------------------------------------------------------------------------------------------

FENCE_RE = re.compile(r"^(\s*)(`{3,}|~{3,})(.*)$")
SRC_RE = re.compile(r'\bsrc="([^"]*)"')
_snippet_cache: dict[str, list[str]] = {}


def read_region(src: str, where: str) -> str | None:
    if "#" not in src:
        REPORT.error(f"{where}: include src {src!r} needs '#region'")
        return None
    rel, region = src.split("#", 1)
    path = (ROOT / rel).resolve()
    try:
        path.relative_to(ROOT)
    except ValueError:
        REPORT.error(f"{where}: include path {rel!r} escapes the repository")
        return None
    if not path.is_file():
        REPORT.error(f"{where}: include file {rel!r} does not exist")
        return None
    lines = _snippet_cache.get(rel)
    if lines is None:
        lines = path.read_text(encoding="utf-8").split("\n")
        _snippet_cache[rel] = lines
    start = end = None
    for i, ln in enumerate(lines):
        s = ln.strip()
        if s == f"// region {region}" and start is None:
            start = i
        elif s == f"// endregion {region}" and start is not None:
            end = i
            break
    if start is None:
        REPORT.error(f"{where}: region {region!r} not found in {rel} (expected a '// region {region}' line)")
        return None
    if end is None:
        REPORT.error(f"{where}: region {region!r} in {rel} has no '// endregion {region}' line")
        return None
    body = [ln for ln in lines[start + 1:end] if not re.match(r"^\s*//\s*(end)?region\b", ln)]
    while body and not body[0].strip():
        body.pop(0)
    while body and not body[-1].strip():
        body.pop()
    if not body:
        REPORT.error(f"{where}: region {region!r} in {rel} is empty")
        return None
    indent = min(len(ln) - len(ln.lstrip()) for ln in body if ln.strip())
    return "\n".join(ln[indent:] if ln.strip() else "" for ln in body).replace("\t", "    ")


def expand_includes(page: Page) -> str:
    lines = page.body.split("\n")
    out: list[str] = []
    i = 0
    while i < len(lines):
        m = FENCE_RE.match(lines[i])
        if not m:
            out.append(lines[i])
            i += 1
            continue
        indent, fence, info = m.groups()
        char = fence[0]
        # find the closing fence
        j = i + 1
        while j < len(lines):
            c = re.match(r"^\s*(" + re.escape(char) + r"{" + str(len(fence)) + r",})\s*$", lines[j])
            if c:
                break
            j += 1
        closed = j < len(lines)
        info_s = info.strip()
        sm = SRC_RE.search(info_s)
        lang = info_s.split()[0:1]
        if sm and (lang in (["kotlin"], ["kts"]) or (lang == ["json"] and "#" not in sm.group(1))):
            where = f"{page.rel}:{page.body_offset + i}"
            inner = lines[i + 1:j]
            if any(x.strip() for x in inner):
                REPORT.warn(f"{where}: include block has a body; it is replaced by the region")
            code = read_file(sm.group(1), where) if lang == ["json"] else read_region(sm.group(1), where)
            out.append(lines[i])
            if code is None:
                out.append("// (missing include)")
            else:
                out.extend((indent + ln) if ln else "" for ln in code.split("\n"))
            out.append(lines[j] if closed else indent + fence)
            i = j + 1
            continue
        if not closed:
            REPORT.error(f"{page.rel}:{page.body_offset + i}: code fence is never closed")
        out.extend(lines[i:j + 1] if closed else lines[i:])
        i = j + 1 if closed else len(lines)
    return "\n".join(out)


def read_file(src: str, where: str) -> str | None:
    path = (ROOT / src).resolve()
    if not path.is_relative_to(ROOT) or not path.is_file():
        REPORT.error(f"{where}: include file {src!r} does not exist in the repository")
        return None
    return path.read_text(encoding="utf-8").rstrip("\n")


# ---------------------------------------------------------------------------------------------------------------------
# Agent skills and tool definitions, published beside the pages
# ---------------------------------------------------------------------------------------------------------------------

MARKED_SNIPPET_RE = re.compile(r"^<!-- snippet: (\S+) -->\n```kotlin\n(.*?)^```$", re.M | re.S)


def load_agent_files() -> dict[str, str]:
    """Output path -> text: every markdown file of ``skills/`` and the tool schemas."""
    files: dict[str, str] = {}
    index = SKILLS / "ui-sdk-compose" / "references" / "api-index.md"
    if not index.exists() or index.read_text(encoding="utf-8") != (ROOT / "docs" / "API-INDEX.md").read_text(encoding="utf-8"):
        REPORT.error(f"{index.relative_to(ROOT)}: stale copy, run: cp docs/API-INDEX.md {index.relative_to(ROOT)}")
    for path in sorted(SKILLS.rglob("*.md")):
        rel = path.relative_to(ROOT).as_posix()
        text = path.read_text(encoding="utf-8")
        marked = MARKED_SNIPPET_RE.findall(text)
        if len(marked) != len(re.findall(r"^<!-- snippet:", text, re.M)):
            REPORT.error(f"{rel}: every '<!-- snippet: path#region -->' line needs a ```kotlin block right below it")
        for src, code in marked:
            want = read_region(src, rel)
            if want is not None and code.rstrip("\n") != want:
                REPORT.error(f"{rel}: the block marked {src!r} differs from the region; copy the region into it")
        files[rel] = text
    if not AGENT_TOOLS.is_file():
        REPORT.error(f"{AGENT_TOOLS.relative_to(ROOT)} is missing")
    else:
        files["agent-tools.json"] = AGENT_TOOLS.read_text(encoding="utf-8")
        try:
            json.loads(files["agent-tools.json"])
        except ValueError as e:
            REPORT.error(f"docs/agent-tools.json: not JSON: {e}")
    return files


def clean_for_markdown_output(md: str, site: "Site | None" = None) -> str:
    """Exported markdown: plain ```kotlin fences, and root-relative page links turned into links to the ``.md`` files."""
    out = []
    fence: str | None = None
    for ln in md.split("\n"):
        m = FENCE_RE.match(ln)
        if m:
            marker = m.group(2)
            if fence is None:
                fence = marker
                info = m.group(3).strip()
                if info.startswith("viz "):
                    info = "text"
                ln = f"{m.group(1)}{m.group(2)}{MARK_RE.sub('', SRC_RE.sub('', info)).strip()}"
            elif marker[0] == fence[0] and len(marker) >= len(fence) and not m.group(3).strip():
                fence = None
        elif fence is None and (cm := CONTAINER_RE.match(ln)):
            kind, _, arg = (cm.group(2) or "").partition(" ")
            if kind in ("step", "details"):
                ln = f"**{arg.strip()}**"
            else:
                ln = ""
        elif fence is None and site is not None:
            ln = re.sub(r"\]\(((?:/|github:)[^)\s]*)\)", lambda mm: "](" + site.md_link(mm.group(1)) + ")", ln)
        out.append(ln)
    return "\n".join(out)


# ---------------------------------------------------------------------------------------------------------------------
# Syntax highlighting (tiny, regex based, no dependencies)
# ---------------------------------------------------------------------------------------------------------------------

KOTLIN_KEYWORDS = (
    "as break by catch class companion const constructor continue crossinline data do else enum expect actual external false "
    "final finally for fun get if import in infix init inline inner interface internal is it lateinit noinline null object "
    "open operator out override package private protected public reified return sealed set super suspend this throw true try "
    "typealias typeof val value var vararg when where while abstract annotation fun"
).split()
KOTLIN_RE = re.compile(
    r"(?P<com>//[^\n]*|/\*.*?\*/)"
    r'|(?P<str>"""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])\')'
    r"|(?P<ann>@[A-Za-z_][\w.]*)"
    r"|(?P<num>\b0[xX][0-9a-fA-F_]+\b|\b\d[\d_]*(?:\.\d+)?(?:[eE][+-]?\d+)?[fFLuU]*\b)"
    r"|(?P<kw>\b(?:" + "|".join(sorted(set(KOTLIN_KEYWORDS), key=len, reverse=True)) + r")\b)"
    r"|(?P<typ>\b[A-Z][A-Za-z0-9_]*\b)",
    re.S,
)
BASH_RE = re.compile(
    r"(?P<com>(?:^|(?<=\s))#[^\n]*)"
    r'|(?P<str>"(?:\\.|[^"\\])*"|\'[^\']*\')'
    r"|(?P<kw>(?:^|(?<=[\s;&|(]))(?:\./gradlew|gradlew|git|python3|python|container|brew|cd|cp|mv|rm|mkdir|echo|curl|npm|npx|export|ls|cat|rsync)(?=\s|$))"
    r"|(?P<num>(?<=\s)--?[A-Za-z][\w-]*(?==|\s|$))",
    re.M,
)
YAML_RE = re.compile(r"(?P<com>(?:^|(?<=\s))#[^\n]*)|(?P<str>\"(?:\\.|[^\"\\])*\"|'[^']*')|(?P<kw>^\s*-?\s*[\w.-]+(?=:))", re.M)
JSON_RE = re.compile(r'(?P<kw>"(?:\\.|[^"\\])*"(?=\s*:))|(?P<str>"(?:\\.|[^"\\])*")|(?P<num>-?\b\d+(?:\.\d+)?\b)|(?P<ann>\b(?:true|false|null)\b)')


def highlight(code: str, lang: str) -> str:
    lang = lang.lower()
    if lang in ("kotlin", "kt", "kts", "java", "swift"):
        rx = KOTLIN_RE
    elif lang in ("bash", "sh", "shell", "zsh", "console"):
        rx = BASH_RE
    elif lang in ("yaml", "yml", "toml", "properties"):
        rx = YAML_RE
    elif lang == "json":
        rx = JSON_RE
    elif lang == "diff":
        out = []
        for ln in code.split("\n"):
            cls = "dadd" if ln.startswith("+") and not ln.startswith("+++") else "ddel" if ln.startswith("-") and not ln.startswith("---") else ""
            out.append(f'<span class="{cls}">{esc_text(ln)}</span>' if cls else esc_text(ln))
        return "\n".join(out)
    else:
        return esc_text(code)
    out = []
    pos = 0
    for m in rx.finditer(code):
        if m.start() < pos:
            continue
        out.append(esc_text(code[pos:m.start()]))
        kind = m.lastgroup or ""
        out.append(f'<span class="t-{kind}">{esc_text(m.group(0))}</span>')
        pos = m.end()
    out.append(esc_text(code[pos:]))
    return "".join(out)


# ---------------------------------------------------------------------------------------------------------------------
# Markdown renderer
# ---------------------------------------------------------------------------------------------------------------------

class Ctx:
    """Rendering context for one page."""

    def __init__(self, page: Page | None, base: str, github: str) -> None:
        self.page = page
        self.base = base
        self.github = github
        self.slugs: dict[str, int] = {}
        self.headings: list[tuple[int, str, str]] = []
        self.links: list[tuple[str, str]] = []

    def slug(self, text: str) -> str:
        s = re.sub(r"[^\w\s-]", "", text.lower(), flags=re.U).strip()
        s = re.sub(r"[\s_]+", "-", s) or "section"
        n = self.slugs.get(s, 0)
        self.slugs[s] = n + 1
        return s if n == 0 else f"{s}-{n}"


SCHEME_RE = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*:")


def resolve_url(url: str, ctx: Ctx) -> tuple[str, bool]:
    """Returns (href, external)."""
    url = html.unescape(url.strip())
    if url.startswith("<") and url.endswith(">"):
        url = url[1:-1]
    if url.startswith("github:"):
        return f"{ctx.github}/blob/main/{url[7:].lstrip('/')}", True
    if SCHEME_RE.match(url):
        return url, True
    if url.startswith("#") or url == "":
        return url, False
    if url.startswith("//"):
        return url, True
    if url.startswith("/"):
        path, _, frag = url.partition("#")
        path, _, query = path.partition("?")
        last = path.rsplit("/", 1)[-1]
        if path.endswith("/") or "." not in last:
            key = path.rstrip("/") or "/"
            ctx.links.append((key, frag))
            href = ctx.base + (key + "/" if key != "/" else "/")
        else:
            ctx.links.append((path, frag))
            href = ctx.base + path
        if query:
            href += "?" + query
        if frag:
            href += "#" + frag
        return href, False
    where = ctx.page.rel if ctx.page else "?"
    REPORT.warn(f"{where}: relative link {url!r} (use a root-relative '/section/page' path or a github: link)")
    return url, False


def strip_tags(s: str) -> str:
    return html.unescape(re.sub(r"<[^>]+>", "", s))


INLINE_HTML_RE = re.compile(r"<(/?)(kbd|br|sup|sub|em|strong|b|i|mark)\s*/?>", re.I)


def inline(text: str, ctx: Ctx) -> str:
    stash: list[str] = []

    def put(h: str) -> str:
        stash.append(h)
        return f"\x00{len(stash) - 1}\x00"

    def restore(s: str) -> str:
        while "\x00" in s:
            s = re.sub(r"\x00(\d+)\x00", lambda m: stash[int(m.group(1))], s)
        return s

    def run(t: str) -> str:
        t = t.replace("\x00", "")

        def code_sub(m: re.Match) -> str:
            inner = m.group(2).replace("\n", " ")
            if len(inner) > 2 and inner[0] == " " and inner[-1] == " " and inner.strip():
                inner = inner[1:-1]
            return put(f"<code>{esc_text(inner)}</code>")

        t = re.sub(r"(?<!`)(`+)(?!`)(.+?)(?<!`)\1(?!`)", code_sub, t, flags=re.S)
        t = re.sub(r"\\\n", lambda m: put("<br>\n"), t)
        t = re.sub(r"\\([\\`*_{}\[\]()#+\-.!|<>~\"'/:$])", lambda m: put(esc_text(m.group(1))), t)
        t = INLINE_HTML_RE.sub(lambda m: put(m.group(0).lower()), t)
        t = re.sub(r"<(https?://[^>\s]+)>", lambda m: put(f'<a href="{esc(m.group(1))}">{esc_text(m.group(1))}</a>'), t)
        t = esc_text(t)

        def image(m: re.Match) -> str:
            alt = esc(strip_tags(restore(m.group(1))))
            href, _ = resolve_url(m.group(2), ctx)
            title = f' title="{esc(m.group(3))}"' if m.group(3) else ""
            return put(f'<img src="{esc(href)}" alt="{alt}"{title} loading="lazy">')

        t = re.sub(r'!\[([^\]]*)\]\(\s*(<[^>]+>|(?:[^()\s]|\([^()\s]*\))*)(?:\s+"([^"]*)")?\s*\)', image, t)

        def link(m: re.Match) -> str:
            href, external = resolve_url(m.group(2), ctx)
            label = run(m.group(1))
            title = f' title="{esc(m.group(3))}"' if m.group(3) else ""
            ext = ' class="ext" rel="noopener"' if external else ""
            return put(f'<a href="{esc(href)}"{title}{ext}>{label}</a>')

        t = re.sub(
            r'\[((?:[^\[\]]|\[[^\]]*\])*)\]\(\s*(<[^>]+>|(?:[^()\s]|\([^()\s]*\))*)(?:\s+"([^"]*)")?\s*\)', link, t
        )
        t = re.sub(
            r"(?<![\w\"=/>@])(https?://[^\s<\x00]+[^\s<.,;:!?)\]'\"\x00])",
            lambda m: put(f'<a class="ext" rel="noopener" href="{esc(html.unescape(m.group(1)))}">{m.group(1)}</a>'),
            t,
        )
        t = re.sub(r"\*\*\*(?=\S)(.+?)(?<=\S)\*\*\*", r"<strong><em>\1</em></strong>", t, flags=re.S)
        t = re.sub(r"\*\*(?=\S)(.+?)(?<=\S)\*\*", r"<strong>\1</strong>", t, flags=re.S)
        t = re.sub(r"(?<!\*)\*(?=[^\s*])(.+?)(?<=[^\s*])\*(?!\*)", r"<em>\1</em>", t, flags=re.S)
        t = re.sub(r"(?<![\w])__(?=\S)(.+?)(?<=\S)__(?![\w])", r"<strong>\1</strong>", t, flags=re.S)
        t = re.sub(r"(?<![\w])_(?=[^\s_])(.+?)(?<=[^\s_])_(?![\w])", r"<em>\1</em>", t, flags=re.S)
        t = re.sub(r"~~(?=\S)(.+?)(?<=\S)~~", r"<del>\1</del>", t, flags=re.S)
        t = re.sub(r" {2,}\n", "<br>\n", t)
        return t

    return restore(run(text))


class Block:
    def __init__(self, kind: str, html_: str, text: str = "", level: int = 0, hid: str = "", heading: str = "") -> None:
        self.kind = kind
        self.html = html_
        self.text = text
        self.level = level
        self.hid = hid
        self.heading = heading


HEADING_RE = re.compile(r"^ {0,3}(#{1,6})[ \t]+(.*?)(?:[ \t]+#+)?[ \t]*$")
HR_RE = re.compile(r"^ {0,3}([-*_])(?:[ \t]*\1){2,}[ \t]*$")
LIST_RE = re.compile(r"^( {0,3})([-*+]|\d{1,9}[.)])([ \t]+|$)(.*)$")
QUOTE_RE = re.compile(r"^ {0,3}>")
CONTAINER_RE = re.compile(r"^(:{3,})[ \t]*([A-Za-z][\w-]*(?:[ \t]+\S.*?)?)?[ \t]*$")
MARK_RE = re.compile(r'\bmark="([^"]*)"')
TABLE_DELIM_RE = re.compile(r"^\s*\|?\s*:?-{1,}:?\s*(\|\s*:?-{1,}:?\s*)*\|?\s*$")
HTML_START_RE = re.compile(r"^<(?:[A-Za-z][\w-]*[\s/>]|[A-Za-z][\w-]*$|/[A-Za-z]|!--)")
HTML_CONTAINERS = ("div", "section", "figure", "ul", "ol", "nav", "header", "footer", "article", "table", "details", "pre", "p", "a", "li", "figcaption", "span", "aside", "main", "blockquote")


def split_cells(line: str) -> list[str]:
    s = line.strip()
    if s.startswith("|"):
        s = s[1:]
    if s.endswith("|") and not s.endswith("\\|"):
        s = s[:-1]
    cells, cur, i = [], [], 0
    while i < len(s):
        ch = s[i]
        if ch == "\\" and i + 1 < len(s) and s[i + 1] == "|":
            cur.append("|")
            i += 2
            continue
        if ch == "`":  # keep pipes inside code spans out of the split? GFM does not; follow GFM (pipes must be escaped)
            pass
        if ch == "|":
            cells.append("".join(cur).strip())
            cur = []
        else:
            cur.append(ch)
        i += 1
    cells.append("".join(cur).strip())
    return cells


def is_table_start(lines: list[str], i: int) -> bool:
    if i + 1 >= len(lines) or "|" not in lines[i]:
        return False
    if not TABLE_DELIM_RE.match(lines[i + 1]) or "-" not in lines[i + 1]:
        return False
    return len(split_cells(lines[i])) == len(split_cells(lines[i + 1]))


def html_balance(line: str) -> int:
    bal = 0
    for m in re.finditer(r"<(/?)([A-Za-z][\w-]*)\b[^>]*?(/?)>", line):
        name = m.group(2).lower()
        if name not in HTML_CONTAINERS or m.group(3):
            continue
        bal += -1 if m.group(1) else 1
    return bal


def render_code_block(code: str, info: str, ctx: Ctx) -> Block:
    info = info.strip()
    lang = info.split()[0] if info else ""
    sm = SRC_RE.search(info)
    mm = MARK_RE.search(info)
    tm = re.search(r'\btitle="([^"]*)"', info)
    if lang == "viz":
        name = info.split()[1] if len(info.split()) > 1 else ""
        path = VIZ / f"{name}.html"
        if not re.fullmatch(r"[\w-]+", name) or not path.is_file():
            REPORT.error(f"{ctx.page.rel if ctx.page else '?'}: unknown visual {name!r} (site/theme/viz/<name>.html)")
            return Block("html", "")
        return Block("html", path.read_text(encoding="utf-8").replace("{{base}}", ctx.base), text=code)
    label = lang or "text"
    head_extra = ""
    if sm:
        src = sm.group(1)
        path = src.split("#", 1)[0]
        head_extra = (
            f'<a class="code-src" href="{esc(ctx.github)}/blob/main/{esc(path)}" title="Compiled and tested: {esc(src)}">'
            f"{esc(path.rsplit('/', 1)[-1])}</a>"
        )
    elif tm:
        head_extra = f'<span class="code-src">{esc(tm.group(1))}</span>'
    body = highlight(code, lang)
    if mm:
        try:
            body = mark_lines(code, body, mm.group(1))
        except re.error as e:
            REPORT.error(f"{ctx.page.rel if ctx.page else '?'}: bad mark regex {mm.group(1)!r}: {e}")
    h = (
        f'<div class="code" data-lang="{esc(label)}"><div class="code-head"><span class="code-lang">{esc(label)}</span>'
        f'{head_extra}<button class="copy" type="button" aria-label="Copy code">Copy</button></div>'
        f'<pre><code class="language-{esc(label)}">{body}</code></pre></div>'
    )
    return Block("code", h, text=code)


def mark_lines(code: str, body: str, pattern: str) -> str:
    """Wraps the lines of highlighted ``body`` whose source line matches ``pattern``."""
    out = []
    for raw, ln in zip(code.split("\n"), body.split("\n")):
        if re.search(pattern, raw) and ln.count("<span") == ln.count("</span>"):
            ln = f'<span class="hl">{ln}</span>'
        out.append(ln)
    return "\n".join(out)


def parse_blocks(lines: list[str], ctx: Ctx, tight: bool = False) -> list[Block]:
    blocks: list[Block] = []
    i, n = 0, len(lines)

    def starts_block(idx: int) -> bool:
        ln = lines[idx]
        if FENCE_RE.match(ln) and ln.lstrip().startswith(("```", "~~~")):
            return True
        if HEADING_RE.match(ln) or HR_RE.match(ln) or QUOTE_RE.match(ln) or CONTAINER_RE.match(ln):
            return True
        m = LIST_RE.match(ln)
        if m and (m.group(2)[0] in "-*+" or m.group(2).rstrip(".)") == "1") and m.group(4).strip():
            return True
        return is_table_start(lines, idx)

    while i < n:
        ln = lines[i]
        if not ln.strip():
            i += 1
            continue

        fm = FENCE_RE.match(ln)
        if fm and fm.group(2)[0] in "`~" and not (fm.group(2)[0] == "`" and "`" in fm.group(3)):
            indent, fence, info = fm.groups()
            j = i + 1
            code: list[str] = []
            while j < n:
                if re.match(r"^\s*" + re.escape(fence[0]) + "{" + str(len(fence)) + r",}\s*$", lines[j]):
                    break
                code.append(lines[j])
                j += 1
            strip = len(indent)
            code = [c[strip:] if c[:strip].strip() == "" else c for c in code]
            blocks.append(render_code_block("\n".join(code), info, ctx))
            i = j + 1
            continue

        cm = CONTAINER_RE.match(ln)
        if cm:
            colons = len(cm.group(1))
            j = i + 1
            while j < n:
                c2 = re.match(r"^(:{3,})[ \t]*$", lines[j])
                if c2 and len(c2.group(1)) >= colons:
                    break
                j += 1
            inner = parse_blocks(lines[i + 1:j], ctx)
            cls = (cm.group(2) or "block").strip()
            kind, _, arg = cls.partition(" ")
            body = "\n".join(b.html for b in inner)
            if kind == "details":
                h = f'<details class="more"><summary>{inline(arg.strip(), ctx)}</summary>\n{body}\n</details>'
            elif kind == "step":
                h = f'<section class="wt-step" data-step="{esc(arg.strip())}"><h4 class="wt-title">{inline(arg.strip(), ctx)}</h4>\n{body}\n</section>'
            else:
                h = f'<div class="{esc(cls)}">\n{body}\n</div>'
            blocks.append(Block("container", h, text=" ".join(b.text for b in inner)))
            for b in inner:
                if b.kind == "heading":
                    blocks.append(Block("hidden-heading", "", level=b.level, hid=b.hid, heading=b.heading))
            i = j + 1
            continue

        hm = HEADING_RE.match(ln)
        if hm:
            level = len(hm.group(1))
            raw = hm.group(2).strip()
            htext = strip_tags(inline(raw, ctx))
            hid = ctx.slug(htext)
            ctx.headings.append((level, htext, hid))
            blocks.append(Block(
                "heading",
                f'<h{level} id="{esc(hid)}">{inline(raw, ctx)}<a class="anchor" href="#{esc(hid)}" aria-label="Link to this section">#</a></h{level}>',
                text=htext, level=level, hid=hid, heading=htext,
            ))
            i += 1
            continue

        if HR_RE.match(ln):
            blocks.append(Block("hr", "<hr>"))
            i += 1
            continue

        if QUOTE_RE.match(ln):
            j = i
            q: list[str] = []
            while j < n and QUOTE_RE.match(lines[j]):
                q.append(re.sub(r"^ {0,3}> ?", "", lines[j]))
                j += 1
            alert = None
            am = re.match(r"^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\][ \t]*$", q[0].strip()) if q else None
            if am:
                alert = am.group(1)
                q = q[1:]
            inner = parse_blocks(q, ctx)
            body = "\n".join(b.html for b in inner)
            text = " ".join(b.text for b in inner)
            if alert:
                blocks.append(Block("callout", f'<div class="callout callout-{alert.lower()}"><p class="callout-title">{ALERTS[alert]}</p>\n{body}\n</div>', text=text))
            else:
                blocks.append(Block("quote", f"<blockquote>\n{body}\n</blockquote>", text=text))
            i = j
            continue

        lm = LIST_RE.match(ln)
        if lm and not HR_RE.match(ln):
            i, block = parse_list(lines, i, ctx)
            blocks.append(block)
            continue

        if is_table_start(lines, i):
            header = split_cells(lines[i])
            aligns = []
            for c in split_cells(lines[i + 1]):
                aligns.append("center" if c.startswith(":") and c.endswith(":") else "right" if c.endswith(":") else "left" if c.startswith(":") else "")
            j = i + 2
            rows = []
            while j < n and lines[j].strip() and "|" in lines[j]:
                rows.append(split_cells(lines[j]))
                j += 1

            def cell(tag: str, txt: str, k: int) -> str:
                al = f' style="text-align:{aligns[k]}"' if k < len(aligns) and aligns[k] else ""
                return f"<{tag}{al}>{inline(txt, ctx)}</{tag}>"

            thead = "<tr>" + "".join(cell("th", c, k) for k, c in enumerate(header)) + "</tr>"
            tbody = "\n".join("<tr>" + "".join(cell("td", c, k) for k, c in enumerate(r[:len(header)] + [""] * (len(header) - len(r)))) + "</tr>" for r in rows)
            text = " ".join(header) + " " + " ".join(" ".join(r) for r in rows)
            blocks.append(Block("table", f'<div class="table-wrap"><table><thead>{thead}</thead><tbody>\n{tbody}\n</tbody></table></div>', text=strip_tags(inline(text, ctx))))
            i = j
            continue

        if HTML_START_RE.match(ln):
            j = i
            buf: list[str] = []
            bal = 0
            while j < n:
                buf.append(lines[j])
                bal += html_balance(lines[j])
                j += 1
                if bal <= 0 and (j >= n or not lines[j].strip()):
                    break
            raw = "\n".join(buf)
            raw = re.sub(
                r'\b(href|src|srcset|poster)="([^"]*)"',
                lambda m: f'{m.group(1)}="{esc(resolve_url(m.group(2), ctx)[0])}"' if m.group(2).startswith(("/", "github:")) and not m.group(2).startswith("//") else m.group(0),
                raw,
            )
            raw = raw.replace("{{base}}", ctx.base)
            blocks.append(Block("html", raw, text=strip_tags(raw)))
            i = j
            continue

        # paragraph
        para = [ln]
        j = i + 1
        while j < n and lines[j].strip() and not starts_block(j):
            para.append(lines[j])
            j += 1
        txt = "\n".join(p.strip() for p in para)
        h = inline(txt, ctx)
        blocks.append(Block("para", h if tight else f"<p>{h}</p>", text=strip_tags(h)))
        i = j
    return blocks


def parse_list(lines: list[str], i: int, ctx: Ctx) -> tuple[int, Block]:
    n = len(lines)
    first = LIST_RE.match(lines[i])
    assert first
    ordered = first.group(2)[0].isdigit()
    start_num = int(re.match(r"\d+", first.group(2)).group(0)) if ordered else 1
    items: list[list[str]] = []
    loose = False
    j = i
    while j < n:
        m = LIST_RE.match(lines[j])
        if not m or HR_RE.match(lines[j]) or (m.group(2)[0].isdigit() != ordered):
            break
        marker_w = len(m.group(1)) + len(m.group(2))
        spaces = len(m.group(3)) if m.group(4).strip() else 1
        if spaces > 4:
            spaces = 1
        offset = marker_w + spaces
        item = [m.group(4)] if m.group(4).strip() else [""]
        j += 1
        in_fence = None
        trailing_blank = False
        while j < n:
            cur = lines[j]
            if in_fence:
                item.append(cur[offset:] if cur[:offset].strip() == "" else cur.lstrip())
                if re.match(r"^\s*" + re.escape(in_fence[0]) + "{" + str(len(in_fence)) + r",}\s*$", cur):
                    in_fence = None
                j += 1
                continue
            if not cur.strip():
                # blank: continues the item only when the next non-blank line is indented enough
                k = j + 1
                while k < n and not lines[k].strip():
                    k += 1
                if k < n and len(lines[k]) - len(lines[k].lstrip()) >= offset:
                    item.append("")
                    j += 1
                    continue
                trailing_blank = True
                break
            indent = len(cur) - len(cur.lstrip())
            if indent >= offset:
                body = cur[offset:]
                fm = FENCE_RE.match(body)
                if fm and fm.group(2)[0] in "`~":
                    in_fence = fm.group(2)
                item.append(body)
                j += 1
                continue
            # lazy continuation of a paragraph line
            nm = LIST_RE.match(cur)
            if item and item[-1].strip() and not nm and not HEADING_RE.match(cur) and not QUOTE_RE.match(cur) and not FENCE_RE.match(cur) and not CONTAINER_RE.match(cur):
                item.append(cur.strip())
                j += 1
                continue
            break
        items.append(item)
        if trailing_blank:
            # the list goes on only if the next non-blank line is another item of this list
            k = j
            while k < n and not lines[k].strip():
                k += 1
            nm = LIST_RE.match(lines[k]) if k < n else None
            if nm and not HR_RE.match(lines[k]) and nm.group(2)[0].isdigit() == ordered and len(nm.group(1)) < offset:
                loose = True
                j = k
                continue
            break
    # a list is loose when any item holds blank-separated blocks
    for it in items:
        txt = "\n".join(it).strip("\n")
        if re.search(r"\n\s*\n", txt) and not re.search(r"^\s*(```|~~~)", txt, re.M):
            loose = True
    parts = []
    texts = []
    for it in items:
        task = ""
        if it and it[0].startswith(("[ ] ", "[x] ", "[X] ")):
            done = it[0][1] in "xX"
            task = f'<input type="checkbox" disabled{" checked" if done else ""}> '
            it = [it[0][4:]] + it[1:]
        inner = parse_blocks(it, ctx, tight=not loose)
        body = "\n".join(b.html for b in inner)
        texts.append(" ".join(b.text for b in inner))
        parts.append(f"<li>{task}{body}</li>")
    tag = "ol" if ordered else "ul"
    startattr = f' start="{start_num}"' if ordered and start_num != 1 else ""
    return j, Block("list", f"<{tag}{startattr}>\n" + "\n".join(parts) + f"\n</{tag}>", text=" ".join(texts))


def render_markdown(md: str, ctx: Ctx) -> list[Block]:
    return parse_blocks(md.replace("\r\n", "\n").replace("\t", "    ").split("\n"), ctx)


# ---------------------------------------------------------------------------------------------------------------------
# Component pages: anatomy, keyboard map, live demo, collapsed API reference
# ---------------------------------------------------------------------------------------------------------------------

SLOT_RE = re.compile(r'\bslot "?([a-z0-9-]+)"?')


def parse_anatomy(tree: str, slug: str) -> list[dict]:
    """The nodes of a ``## Composition`` text tree: ``{name, slot, note, children}``."""
    roots: list[dict] = []
    stack: list[tuple[int, dict]] = []
    last: dict | None = None
    for line in tree.split("\n"):
        if not line.strip():
            continue
        prefix = re.match(r"^[\s│├└─|`+\\-]*", line).group(0)
        rest = line[len(prefix):]
        if not (("├" in prefix or "└" in prefix or rest[:1].isupper()) and rest):
            if last is not None:
                last["note"] = f"{last['note']} {rest}".strip()
            continue
        # A line such as "(the Calendar parts)" or "<control>" names no part: it is shown as text.
        nm = re.match(r"^[A-Za-z_][\w.]*(?:<[^>]*>)?(?:\([\w]{0,12}\))?", rest)
        name = nm.group(0) if nm else ""
        rest = rest[len(name):].strip()
        slot = ""
        sm = SLOT_RE.search(rest)
        if sm:
            slot, rest = sm.group(1), (rest[:sm.start()] + rest[sm.end():]).strip()
        else:
            first = rest.split()[0] if rest else ""
            if re.fullmatch(r"[a-z0-9]+(-[a-z0-9]+)*", first) and ("-" in first or first == slug):
                slot, rest = first, rest[len(first):].strip()
        node = {"name": name, "slot": slot, "note": re.sub(r"\s{2,}", "  ", rest), "children": []}
        while stack and stack[-1][0] >= len(prefix):
            stack.pop()
        (stack[-1][1]["children"] if stack else roots).append(node)
        stack.append((len(prefix), node))
        last = node
    return roots


def anatomy_html(nodes: list[dict]) -> str:
    out = []
    for n in nodes:
        slot = f'<span class="slot">{esc_text(n["slot"])}</span>' if n["slot"] else ""
        note = f'<span class="pnote">{esc_text(n["note"])}</span>' if n["note"] else ""
        kids = anatomy_html(n["children"]) if n["children"] else ""
        leaf = "" if kids else " leaf"
        name = f'<code>{esc_text(n["name"])}</code>' if n["name"] else ""
        out.append(f'<li class="part{leaf}"><div class="part-head">{name}{slot}{note}</div>{kids}</li>')
    return "<ul>" + "".join(out) + "</ul>"


KEY_NAMES = (
    "Arrow keys|arrows|Arrows|arrow|ArrowUp|ArrowDown|ArrowLeft|ArrowRight|Page keys|PageUp|PageDown|Shift|Ctrl/Cmd|Ctrl|Cmd|Alt|Enter|"
    "Space|Escape|Tab|Home|End|Backspace|Delete|F6|F10|Menu key|Letters|letters|Characters|characters|Typing|typing|Digits"
)
KEY_RE = re.compile(r"(?<![\w-])(" + KEY_NAMES + r"|Up|Down|Left|Right|[A-Z](?=$|\+| /|`)|\*)(?![\w-])")
# Keys of the drawn keyboard: (id, cap, words of a row that light it)
CAPS = [
    ("esc", "Esc", r"Escape"), ("tab", "Tab", r"\bTab\b"), ("shift", "Shift", r"Shift"), ("ctrl", "Ctrl / ⌘", r"Ctrl|Cmd"),
    ("alt", "Alt", r"Alt\b"), ("space", "Space", r"Space"), ("enter", "Enter", r"Enter"), ("bksp", "⌫ / Del", r"Backspace|Delete\b"),
    ("home", "Home", r"Home"), ("end", "End", r"\bEnd\b"), ("pg", "PgUp / PgDn", r"Page"),
    ("left", "←", r"ArrowLeft|\bLeft\b|[Aa]rrow(s| keys)?\b"), ("up", "↑", r"ArrowUp|\bUp\b|[Aa]rrow(s| keys)?\b"),
    ("down", "↓", r"ArrowDown|\bDown\b|[Aa]rrow(s| keys)?\b"), ("right", "→", r"ArrowRight|\bRight\b|[Aa]rrow(s| keys)?\b"),
    ("az", "A … Z", r"[Ll]etters|[Cc]haracters|[Tt]yping|Digits|(?<![\w/])[A-Z](?=$|\+| /)"),
]


def keycaps(cell: str) -> str:
    """Draws the key names in the text of a table cell as keycaps (tags and their attributes are left alone)."""
    cell = cell.replace("<code>", "").replace("</code>", "")
    parts = re.split(r"(<[^>]+>)", cell)
    return "".join(x if x.startswith("<") else KEY_RE.sub(r"<kbd>\1</kbd>", x) for x in parts)


def keyboard_html(table: str) -> str:
    used: set[str] = set()

    def row(m: re.Match) -> str:
        cells = m.group(1)
        first = re.match(r"<td[^>]*>(.*?)</td>", cells, re.S)
        if not first:
            return m.group(0)
        plain = strip_tags(first.group(1))
        ids = [cid for cid, _, rx in CAPS if re.search(rx, plain)]
        used.update(ids)
        cells = f"<td>{keycaps(first.group(1))}</td>" + cells[first.end():]
        return f'<tr data-keys="{" ".join(ids)}">{cells}</tr>'

    body = re.sub(r"<tr>(.*?)</tr>", row, table, flags=re.S)
    if not used:
        return table
    board = "".join(
        f'<button type="button" class="cap cap-{cid}" data-cap="{cid}" aria-pressed="false">{cap}</button>'
        if cid in used else f'<span class="cap cap-{cid} off" aria-hidden="true">{cap}</span>'
        for cid, cap, _ in CAPS
    )
    return (
        f'<div class="keymap" data-keymap><div class="board" role="group" aria-label="Keys this component uses: choose one to find its rows">{board}</div>'
        f'<p class="keytry" tabindex="0" data-keytry>Focus here and press a key to find what it does.</p>{body}</div>'
    )


def demo_html(slug: str, base: str) -> str:
    query = DEMOS[slug]
    url = f"{base}/demo/?{query}"
    return (
        f'<div class="demo-embed" data-demo="{esc(url)}"><div class="demo-stage"><button type="button" class="btn btn-primary">Run it here</button>'
        f'<p>The sample app, built on this component, in WebAssembly (needs WasmGC).</p></div>'
        f'<p class="demo-foot"><a href="{esc(url)}">Open the demo full screen</a></p></div>'
    )


def component_visuals(page: "Page", blocks: list[Block], base: str) -> str:
    out: list[str] = []
    h2 = h3 = ""
    api_open = False
    demo_done = page.slug not in DEMOS
    for b in blocks:
        h = b.html
        if b.kind == "heading" and b.level == 1 and b.heading == page.title:
            continue  # the template already has the title
        if b.kind == "heading" and b.level == 2:
            h2, h3 = b.heading, ""
            if api_open:
                out.append("</details>")
                api_open = False
            if not demo_done:
                out.append(demo_html(page.slug, base))
                demo_done = True
        elif b.kind == "heading" and b.level == 3:
            h3 = b.heading
        elif b.kind == "code" and h2 == "Composition" and "language-text" in h:
            nodes = parse_anatomy(b.text, page.slug)
            if nodes:
                h = f'<div class="anatomy">{anatomy_html(nodes)}</div><details class="more"><summary>Anatomy as text</summary>{h}</details>'
        elif b.kind == "table" and h3 == "Keyboard":
            h = keyboard_html(h)
        out.append(h)
        if b.kind == "heading" and b.level == 2 and b.heading == "API Reference":
            out.append('<details class="more api"><summary>Parameters, parts, reasons and controller</summary>')
            api_open = True
    if api_open:
        out.append("</details>")
    return "\n".join(out)


# ---------------------------------------------------------------------------------------------------------------------
# Templates
# ---------------------------------------------------------------------------------------------------------------------

def read_template(name: str) -> str:
    p = THEME / name
    if not p.is_file():
        REPORT.error(f"theme file {p} is missing")
        return ""
    return p.read_text(encoding="utf-8")


def fill(tpl: str, vars_: dict[str, str], where: str) -> str:
    def partial(m: re.Match) -> str:
        return fill(read_template(m.group(1).strip()), vars_, where)

    tpl = re.sub(r"\{\{>\s*([\w./-]+)\s*\}\}", partial, tpl)

    def sub(m: re.Match) -> str:
        key = m.group(1)
        if key not in vars_:
            REPORT.error(f"{where}: template variable {{{{{key}}}}} is not defined")
            return ""
        return vars_[key]

    return re.sub(r"\{\{\s*([\w]+)\s*\}\}", sub, tpl)


# ---------------------------------------------------------------------------------------------------------------------
# Site assembly
# ---------------------------------------------------------------------------------------------------------------------

class Site:
    def __init__(self, pages: list[Page], base: str, github: str, site_url: str) -> None:
        self.agent_files = load_agent_files()
        self.pages = pages
        self.base = base
        self.github = github
        self.site_url = site_url.rstrip("/")
        self.by_key = {p.key: p for p in pages}
        self.add_generated_indexes()
        self.by_key = {p.key: p for p in self.pages}

    def section_pages(self, section: str) -> list[Page]:
        return [p for p in self.pages if p.section == section and not p.is_index]

    def ordered(self, section: str) -> list[Page]:
        """Sidebar order: the index (if hand written), then pages (components by group order, then order, then title)."""
        index = [p for p in self.pages if p.section == section and p.is_index]
        items = self.section_pages(section)
        if section == "components":
            def gk(p: Page) -> tuple:
                g = COMPONENT_GROUPS.index(p.group) if p.group in COMPONENT_GROUPS else len(COMPONENT_GROUPS)
                return (g, p.group, p.order, p.title.lower())
            items = sorted(items, key=gk)
        else:
            items = sorted(items, key=lambda p: (p.order, p.title.lower()))
        return index + items

    def add_generated_indexes(self) -> None:
        for sec in SECTIONS:
            members = self.section_pages(sec)
            if not members or any(p.section == sec and p.is_index for p in self.pages):
                continue
            desc = SECTION_DESCRIPTIONS[sec].format(n=len(members))
            page = Page(f"{sec}/index.md", sec, "", {"title": SECTION_TITLES[sec], "description": desc, "order": "-1"}, "", 1)
            page.generated = True
            self.pages.append(page)

    def generated_index_body(self, page: Page) -> str:
        lines = []
        members = self.ordered(page.section)
        members = [m for m in members if not m.is_index]
        if page.section == "components":
            groups: dict[str, list[Page]] = {}
            for m in members:
                groups.setdefault(m.group or "Other", []).append(m)
            for g, items in groups.items():
                lines.append(f"## {g}\n")
                lines.extend(f"- [{m.title}]({m.key}): {m.description}" for m in items)
                lines.append("")
        else:
            lines.extend(f"- [{m.title}]({m.key}): {m.description}" for m in members)
        return "\n".join(lines)

    # -- building ----------------------------------------------------------------------------------------------------

    def render_all(self) -> None:
        for p in self.pages:
            body = p.body
            if p.generated:
                p.body = body = self.generated_index_body(p)
            p.expanded = expand_includes(p) if not p.generated else body
            ctx = Ctx(p, self.base, self.github)
            blocks = render_markdown(p.expanded, ctx)
            p.blocks = blocks  # type: ignore[attr-defined]
            if p.section == "components" and not p.is_index:
                p.html = component_visuals(p, blocks, self.base)
            else:
                p.html = "\n".join(b.html for b in blocks)
            p.headings = ctx.headings
            p.links = ctx.links
            p.sections = self.search_sections(p, blocks)
        self.validate()

    def search_sections(self, page: Page, blocks: list[Block]) -> list[dict]:
        sections: list[dict] = []
        cur = {"h": "", "id": "", "text": [], "code": []}

        def flush() -> None:
            text = re.sub(r"\s+", " ", " ".join(cur["text"])).strip()
            code = " ".join(cur["code"])
            idents = list(dict.fromkeys(re.findall(r"[A-Za-z_][A-Za-z0-9_]{3,}", code)))[:60]
            if text or cur["h"] or idents:
                sections.append({"h": cur["h"], "id": cur["id"], "x": text[:420], "k": " ".join(idents)})

        for b in blocks:
            if b.kind == "heading" and b.level in (2, 3):
                flush()
                cur = {"h": b.heading, "id": b.hid, "text": [], "code": []}
            elif b.kind == "code":
                cur["code"].append(b.text)
            elif b.kind in ("heading", "hidden-heading"):
                continue
            else:
                cur["text"].append(b.text)
        flush()
        return sections

    def validate(self) -> None:
        paths = {p.key for p in self.pages}
        static = {"/demo", "/llms.txt", "/llms-full.txt", "/search-index.json", "/sitemap.xml", "/404.html"}
        static |= {f"/{s}/llms.txt" for s in SECTIONS}
        static |= {p.md_path for p in self.pages if not p.is_landing}
        static |= {f"/{rel}" for rel in self.agent_files}
        for p in self.pages:
            for target, frag in p.links:
                if target.startswith("/assets/"):
                    if not (ASSETS / target[len("/assets/"):]).is_file() and not (THEME / target[len("/assets/"):]).is_file():
                        REPORT.error(f"{p.rel}: link to missing asset {target}")
                    continue
                if target in static:
                    continue
                if target not in paths:
                    REPORT.error(f"{p.rel}: broken internal link {target}" + (f"#{frag}" if frag else ""))
                    continue
                if frag:
                    tp = self.by_key[target]
                    ids = {h[2] for h in tp.headings}
                    if frag not in ids and not re.search(r'\bid="' + re.escape(frag) + '"', tp.html):
                        REPORT.warn(f"{p.rel}: link {target}#{frag}: no such heading id on the target page")
            if p.section == "components" and not p.is_index:
                have = {h[1].strip().lower() for h in p.headings if h[0] == 2}
                for need in COMPONENT_REQUIRED_SECTIONS:
                    if need.lower() not in have:
                        REPORT.warn(f"{p.rel}: component page is missing the '## {need}' section")
                if p.react and f"ui-sdk React reference" not in p.expanded:
                    REPORT.warn(f"{p.rel}: component page does not end with the 'ui-sdk React reference: <url>' line")

    # -- chrome --------------------------------------------------------------------------------------------------------

    def href(self, key: str) -> str:
        return self.base + (key.rstrip("/") + "/" if key != "/" else "/")

    def nav_html(self, current: Page) -> str:
        items = []
        for sec in SECTIONS:
            if not any(p.section == sec for p in self.pages):
                continue
            target = self.href(f"/{sec}")
            if sec == "start":
                first = self.ordered("start")
                landing = next((p for p in first if p.slug == "getting-started"), first[0] if first else None)
                if landing:
                    target = self.href(landing.key)
            active = ' aria-current="page"' if current.section == sec else ""
            items.append(f'<a href="{esc(target)}"{active}>{NAV_LABELS[sec]}</a>')
        items.append(f'<a href="{esc(self.href("/demo"))}">Demo</a>')
        return "\n".join(items)

    def sidebar_html(self, current: Page) -> str:
        sec = current.section
        items = self.ordered(sec)
        out = [f'<p class="side-title"><a href="{esc(self.href("/" + sec))}">{SECTION_TITLES[sec]}</a></p>']

        def link(p: Page) -> str:
            cur = ' aria-current="page"' if p is current else ""
            return f'<li><a href="{esc(self.href(p.key))}"{cur}>{esc_text(p.title)}</a></li>'

        members = [p for p in items if not p.is_index]
        if sec == "components":
            groups: dict[str, list[Page]] = {}
            for p in members:
                groups.setdefault(p.group or "Other", []).append(p)
            for g, ps in groups.items():
                out.append(f'<p class="side-group">{esc_text(g)}</p>\n<ul>' + "".join(link(p) for p in ps) + "</ul>")
        else:
            idx = [p for p in items if p.is_index]
            out.append("<ul>" + "".join(link(p) for p in idx + members) + "</ul>")
        return "\n".join(out)

    def toc_html(self, page: Page) -> str:
        hs = [h for h in page.headings if h[0] in (2, 3)]
        if len(hs) < 2:
            return ""
        li = "".join(
            f'<li class="toc-l{lvl}"><a href="#{esc(hid)}">{esc_text(text)}</a></li>' for lvl, text, hid in hs
        )
        return f'<nav class="toc" aria-label="On this page"><p class="toc-title">On this page</p><ul>{li}</ul></nav>'

    def pager_html(self, page: Page) -> str:
        seq = [p for p in self.ordered(page.section) if True]
        if page not in seq:
            return ""
        i = seq.index(page)
        prev = seq[i - 1] if i > 0 else None
        nxt = seq[i + 1] if i + 1 < len(seq) else None
        out = []
        if prev:
            out.append(f'<a class="pager-prev" href="{esc(self.href(prev.key))}"><span>Previous</span>{esc_text(prev.title)}</a>')
        else:
            out.append("<span></span>")
        if nxt:
            out.append(f'<a class="pager-next" href="{esc(self.href(nxt.key))}"><span>Next</span>{esc_text(nxt.title)}</a>')
        return f'<nav class="pager" aria-label="Pagination">{"".join(out)}</nav>'

    def page_html(self, page: Page, css_v: str, js_v: str) -> str:
        where = page.rel
        abs_url = f"{self.site_url}{page.url if page.url != '/' else '/'}" if self.site_url else ""
        canonical = f'<link rel="canonical" href="{esc(abs_url)}">' if abs_url else ""
        alt_md = "" if page.is_landing else f'<link rel="alternate" type="text/markdown" href="{esc(self.base + page.md_path)}">'
        title = SITE_NAME + " — " + SITE_TAGLINE if page.is_landing else f"{page.title} · {SITE_NAME}"
        common = {
            "base": self.base, "title": esc(title), "description": esc(page.description or SITE_SUMMARY),
            "canonical": canonical, "alt_md": alt_md, "css_v": css_v, "js_v": js_v, "github": esc(self.github),
            "version": VERSION, "site_name": SITE_NAME, "nav": self.nav_html(page), "site_tagline": esc(SITE_TAGLINE),
            "body_class": "landing" if page.is_landing else "doc",
        }
        if page.is_landing:
            content = fill(read_template("landing.html"), {**common, "content": page.html}, where)
        else:
            meta_links = [f'<a href="{esc(self.base + page.md_path)}">Open as Markdown</a>']
            if page.react:
                meta_links.append(f'<a class="ext" rel="noopener" href="{esc(page.react)}">ui-sdk React reference</a>')
            if not page.generated:
                meta_links.append(f'<a class="ext" rel="noopener" href="{esc(self.github)}/edit/main/site/content/{esc(page.rel)}">Edit page</a>')
            eyebrow = SECTION_TITLES[page.section] + (f" · {page.group}" if page.group else "")
            content = fill(read_template("doc.html"), {
                **common,
                "sidebar": self.sidebar_html(page), "toc": self.toc_html(page), "pager": self.pager_html(page),
                "eyebrow": esc_text(eyebrow), "page_title": esc_text(page.title), "page_description": esc_text(page.description),
                "meta_links": "".join(f"<li>{x}</li>" for x in meta_links), "content": page.html,
                "section_url": esc(self.href("/" + page.section)), "section_title": esc_text(SECTION_TITLES[page.section]),
            }, where)
        return fill(read_template("base.html"), {**common, "content": content}, where)

    def demo_placeholder_html(self) -> str:
        """Stands in for the demo in builds without ``--demo``."""
        return (
            '<!doctype html>\n<html lang="en"><head><meta charset="utf-8">'
            '<meta name="viewport" content="width=device-width, initial-scale=1"><meta name="robots" content="noindex">'
            f"<title>Demo not built · {SITE_NAME}</title></head><body>"
            "<p>The live demo is not part of this build. Run <code>./gradlew :sample:wasmDemo</code> and pass "
            "<code>--demo sample/build/wasmDemo</code> to <code>scripts/build-site.py</code>.</p>"
            f'<p><a href="{esc(self.href("/"))}">Back to the documentation</a></p></body></html>\n'
        )

    def not_found_html(self, css_v: str, js_v: str) -> str:
        fake = Page("404.md", "", "404", {"title": "Page not found"}, "", 1)
        common = {
            "base": self.base, "title": esc("Page not found · " + SITE_NAME), "description": "Page not found",
            "canonical": "", "alt_md": "", "css_v": css_v, "js_v": js_v, "github": esc(self.github), "version": VERSION,
            "site_name": SITE_NAME, "nav": self.nav_html(fake), "site_tagline": esc(SITE_TAGLINE), "body_class": "doc notfound",
        }
        content = fill(read_template("404.html"), common, "404")
        return fill(read_template("base.html"), {**common, "content": content}, "404")

    # -- outputs -----------------------------------------------------------------------------------------------------

    def md_link(self, url: str) -> str:
        if url.startswith("github:"):
            return f"{self.github}/blob/main/{url[7:].lstrip('/')}"
        path, hash_, frag = url.partition("#")
        key = path.rstrip("/") or "/"
        if key in self.by_key and key != "/":
            page = self.by_key[key]
            return self.abs(page.md_path) + (hash_ + frag if hash_ else "")
        return self.abs(path) + (hash_ + frag if hash_ else "")

    def md_document(self, p: Page) -> str:
        body = clean_for_markdown_output(p.expanded, self).strip()
        head = f"# {p.title}\n\n"
        if p.description:
            head += f"> {p.description}\n\n"
        return head + body + "\n"

    def abs(self, path: str) -> str:
        return (self.site_url or self.base) + path

    def llms_page_line(self, p: Page) -> str:
        return f"- [{p.title}]({self.abs(p.md_path)}): {p.description}".rstrip()

    def llms_root(self) -> str:
        out = [f"# {SITE_NAME}", "", f"> {SITE_SUMMARY}", ""]
        out += [
            "To build something ui-sdk-compose does not ship, read the guide on building your own component, compose the behaviors "
            "from `ui-sdk-compose`, then verify with keyboard-level tests. Every page is available as Markdown (append `.md` to a "
            "page path); all pages in one file: " + f"[llms-full.txt]({self.abs('/llms-full.txt')}).",
            "",
            "## Sections",
            "",
        ]
        for sec in SECTIONS:
            if self.section_pages(sec):
                out.append(f"- [{SECTION_TITLES[sec]}]({self.abs(f'/{sec}/llms.txt')}): "
                           + SECTION_DESCRIPTIONS[sec].format(n=len(self.section_pages(sec))))
        for heading, secs in (("Start, Guides, Agents", ["start", "guides", "agents"]), ("Components", ["components"])):
            pages = [p for s in secs for p in self.ordered(s) if not p.generated]
            if not pages:
                continue
            out += ["", f"## {heading}", ""]
            for s in secs:
                for p in self.ordered(s):
                    if p.generated:
                        continue
                    out.append(self.llms_page_line(p))
        out += ["", "## Agent skills and tool definitions", ""]
        for rel, text in self.agent_files.items():
            if rel.endswith("/SKILL.md"):
                name, description = rel.split("/")[1], re.search(r"^description: (.*)$", text, re.M)
                out.append(f"- [Skill {name}]({self.abs('/' + rel)}): {description.group(1) if description else ''}".rstrip())
        if "agent-tools.json" in self.agent_files:
            out.append(f"- [Agent bridge tools]({self.abs('/agent-tools.json')}): JSON schemas of ui_act, ui_snapshot and ui_query, "
                       "as the MCP host lists them.")
        return "\n".join(out) + "\n"

    def llms_section(self, sec: str) -> str:
        out = [f"# {SITE_NAME}: {SECTION_TITLES[sec]}", "", f"> {SECTION_DESCRIPTIONS[sec].format(n=len(self.section_pages(sec)))}", ""]
        if sec == "components":
            groups: dict[str, list[Page]] = {}
            for p in self.ordered(sec):
                if p.generated:
                    continue
                groups.setdefault(p.group or "Overview", []).append(p)
            for g, ps in groups.items():
                out += [f"## {g}", ""] + [self.llms_page_line(p) for p in ps] + [""]
        else:
            out += ["## Pages", ""] + [self.llms_page_line(p) for p in self.ordered(sec) if not p.generated]
        out += ["", f"All pages: [{SITE_NAME} llms.txt]({self.abs('/llms.txt')})"]
        return "\n".join(out).rstrip() + "\n"

    def llms_full(self) -> str:
        out = [f"# {SITE_NAME}", "", f"> {SITE_SUMMARY}", ""]
        for sec in SECTIONS:
            for p in self.ordered(sec):
                if p.generated:
                    continue
                out += ["", "---", "", f"<!-- page: {p.key} ({self.abs(p.md_path)}) -->", "", self.md_document(p).rstrip(), ""]
        for rel, text in self.agent_files.items():  # the tool definitions are already in the bridge page
            if rel.endswith(".md"):
                out += ["", "---", "", f"<!-- file: {rel} ({self.abs('/' + rel)}) -->", "", text.rstrip(), ""]
        return "\n".join(out).rstrip() + "\n"

    def search_index(self) -> str:
        entries = []
        for p in self.pages:
            if p.generated and not p.is_index:
                continue
            entries.append({
                "t": p.title, "u": self.href(p.key), "s": SECTION_TITLES.get(p.section, "Home") if not p.is_landing else "Home",
                "g": p.group, "d": p.description,
                "x": [{"h": s["h"], "i": s["id"], "x": s["x"], "k": s["k"]} for s in p.sections],
            })
        return json.dumps(entries, ensure_ascii=False, separators=(",", ":"))

    def sitemap(self) -> str:
        urls = "".join(f"<url><loc>{esc(self.site_url + p.url)}</loc></url>" for p in self.pages)
        return f'<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">{urls}</urlset>\n'


def file_hash(*paths: Path) -> str:
    h = hashlib.sha1()
    for p in paths:
        if p.is_file():
            h.update(p.read_bytes())
    return h.hexdigest()[:8]


def write(path: Path, data: str | bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(data, str):
        path.write_text(data, encoding="utf-8")
    else:
        path.write_bytes(data)


def build(args: argparse.Namespace) -> int:
    global CONTENT
    if args.content:
        CONTENT = Path(args.content).resolve()
    base = "/" + args.base.strip("/") if args.base.strip("/") else ""
    github = args.github.rstrip("/")
    pages = load_pages()
    site = Site(pages, base, github, args.site_url)
    site.render_all()

    css_v = file_hash(THEME / "site.css", THEME / "viz.css")
    js_v = file_hash(THEME / "site.js", THEME / "viz.js")
    if not (THEME / "site.css").is_file() or not (THEME / "site.js").is_file():
        REPORT.error("theme/site.css or theme/site.js is missing")

    demo: Path | None = None
    if args.demo:
        demo = Path(args.demo)
        if not demo.is_absolute():
            demo = ROOT / demo
        missing = [f for f in DEMO_FILES if not (demo / f).is_file()]
        if missing:
            REPORT.error(f"demo directory {demo} is missing {', '.join(missing)} (run ./gradlew :sample:wasmDemo)")

    outputs: dict[str, str | bytes] = {}
    for p in site.pages:
        out_rel = "index.html" if p.is_landing else f"{p.url.strip('/')}/index.html"
        outputs[out_rel] = site.page_html(p, css_v, js_v)
        if not p.is_landing:
            outputs[p.md_path.lstrip("/")] = site.md_document(p)
    outputs.update(site.agent_files)
    outputs["404.html"] = site.not_found_html(css_v, js_v)
    outputs[".nojekyll"] = ""
    outputs["llms.txt"] = site.llms_root()
    outputs["llms-full.txt"] = site.llms_full()
    for sec in SECTIONS:
        if site.section_pages(sec):
            outputs[f"{sec}/llms.txt"] = site.llms_section(sec)
    outputs["search-index.json"] = site.search_index()
    if demo is None:
        outputs["demo/index.html"] = site.demo_placeholder_html()
    if site.site_url:
        outputs["sitemap.xml"] = site.sitemap()

    for w in REPORT.warnings:
        print(f"warning: {w}", file=sys.stderr)
    for e in REPORT.errors:
        print(f"error: {e}", file=sys.stderr)
    failed = bool(REPORT.errors) or (args.strict and bool(REPORT.warnings))
    summary = f"{len(site.pages)} pages, {len(REPORT.errors)} errors, {len(REPORT.warnings)} warnings"
    if args.check:
        print(("check failed: " if failed else "check ok: ") + summary)
        return 1 if failed else 0
    if failed:
        print("build failed: " + summary, file=sys.stderr)
        return 1

    out = Path(args.out)
    if not out.is_absolute():
        out = ROOT / out
    if out.exists():
        # Only an empty directory or an earlier build of this site is replaced.
        previous = all((out / f).is_file() for f in (".nojekyll", "llms.txt", "search-index.json"))
        if not out.is_dir() or (any(out.iterdir()) and not previous):
            print(f"error: --out {out} exists and is not an empty directory or a previous site build", file=sys.stderr)
            return 1
        shutil.rmtree(out)
    out.mkdir(parents=True)
    for rel, data in outputs.items():
        write(out / rel, data)
    (out / "assets").mkdir(exist_ok=True)
    shutil.copy2(THEME / "site.css", out / "assets" / "site.css")
    shutil.copy2(THEME / "site.js", out / "assets" / "site.js")
    shutil.copy2(THEME / "viz.css", out / "assets" / "viz.css")
    shutil.copy2(THEME / "viz.js", out / "assets" / "viz.js")
    if ASSETS.is_dir():
        shutil.copytree(ASSETS, out / "assets", dirs_exist_ok=True)
    if demo is not None:
        shutil.copytree(demo, out / "demo")
    print(f"built {summary} -> {out} (base={base or '/'})")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description="Build the ui-sdk-compose documentation site.")
    ap.add_argument("--out", default="site/dist", help="output directory (default: site/dist)")
    ap.add_argument("--base", default=os.environ.get("SITE_BASE", ""), help="URL prefix the site is served under, e.g. /ui-sdk-compose (default: none)")
    ap.add_argument("--site-url", default=os.environ.get("SITE_URL", ""), help="absolute site URL (enables absolute links in llms.txt, canonical links, sitemap.xml)")
    ap.add_argument("--github", default=os.environ.get("SITE_GITHUB", "https://github.com/mikepenz/ui-sdk-compose"), help="repository URL used for the GitHub link and github: links")
    ap.add_argument("--demo", default=None, help="directory of the built browser demo, copied to <out>/demo/ (see ./gradlew :sample:wasmDemo)")
    ap.add_argument("--content", default=None, help="content directory (default: site/content); for tests and previews of drafts")
    ap.add_argument("--check", action="store_true", help="validate only (includes, links, front matter, sections); write nothing")
    ap.add_argument("--strict", action="store_true", help="treat warnings as errors")
    return build(ap.parse_args())


if __name__ == "__main__":
    sys.exit(main())
