#!/usr/bin/env python3
"""Drives the running sample app through the agent host, as an MCP client does (JSON-RPC 2.0 on stdio).

    ./gradlew -Pdev :ui-sdk-agent-host:hostJar
    python3 scripts/agent-e2e.py [--port 47817] [--launch CMD] [--restart [--reconnect CMD]] [--screenshot CMD --out DIR]

The script starts the host, waits for the sample to connect and runs one task: create a task through the "New task"
dialog, edit it (select, switch, text), open the delete confirmation, be refused its confirm-marked Delete and cancel it,
find an item of a closed menu, open and close the command palette, and change the settings. Every step addresses controls
by their label. It fails on the first reply that does not say what it should, and prints the size and
latency of every call.

The token is the host's own, new on every run, in ``~/.ui-sdk-agent/token`` (``token-<port>`` with another ``--port``);
``$UI_SDK_AGENT_TOKEN`` is ignored, so that the run goes the way an agent client's does. ``--launch`` is a shell command that
starts the app once the host is up; in it ``{token_file}``, ``{token}`` and ``{port}`` are replaced, and ``UI_SDK_AGENT_PORT``
is in its environment. A desktop app reads the file itself. Prefer ``{token_file}`` elsewhere: a replaced ``{token}`` shows in
the process list. Without ``--launch``, start the app yourself.
``--restart`` then restarts the host and expects the app, left running, to connect again with the new token. A desktop app
reads it from the file. An app that was told its token has to be told the new one: ``--reconnect`` is a shell command that
does that once the new host is up, with the same replacements as ``--launch`` (Android; a web page needs something that can
change its address; an iOS app gets its token at launch, so it cannot reconnect).
``--screenshot`` is a shell command run at two points, with ``{path}`` replaced by ``DIR/<name>.png``.

See docs/AGENT-BRIDGE.md for the command of each platform. Python 3.9+, standard library only.
"""

from __future__ import annotations

import argparse
import json
import os
import shlex
import signal
import socket
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TITLE = "Ship agent bridge"
DEFAULT_PORT = 47817
TOKEN_VARIABLE = "UI_SDK_AGENT_TOKEN"


def token_file(port: int) -> Path:
    """Where the host writes the token of its run."""
    name = "token" if port == DEFAULT_PORT else f"token-{port}"
    return Path.home() / ".ui-sdk-agent" / name


def port_is_free(port: int) -> bool:
    with socket.socket() as probe:
        probe.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        try:
            probe.bind(("127.0.0.1", port))
        except OSError:
            return False
    return True


def environment() -> dict[str, str]:
    """This process's, without a token: the host makes its own, and the app must not be given another."""
    return {name: value for name, value in os.environ.items() if name != TOKEN_VARIABLE}


class Host:
    """The agent host as a child process, spoken to in MCP."""

    def __init__(self, jar: Path, port: int, wait: int):
        self.process = subprocess.Popen(
            ["java", "-jar", str(jar), "--port", str(port), "--wait", str(wait)],
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            env=environment(),
            text=True,
        )
        self.next_id = 0
        self.calls: list[tuple[str, int, int, float]] = []

    def request(self, method: str, params: dict | None = None) -> tuple[dict, int]:
        self.next_id += 1
        message = {"jsonrpc": "2.0", "id": self.next_id, "method": method, "params": params or {}}
        self.process.stdin.write(json.dumps(message) + "\n")
        self.process.stdin.flush()
        line = self.process.stdout.readline()
        if not line:
            sys.exit("the host ended without answering")
        return json.loads(line), len(line.encode())

    def tool(self, label: str, name: str, arguments: dict, *expect: str, error: bool = False) -> str:
        started = time.monotonic()
        response, size = self.request("tools/call", {"name": name, "arguments": arguments})
        millis = (time.monotonic() - started) * 1000
        if "result" not in response:
            sys.exit(f"{label}: {response}")
        text = response["result"]["content"][0]["text"]
        self.calls.append((label, len(text), size, millis))
        print(f"\n--- {label}: {name} {json.dumps(arguments)}\n{text}\n    [{len(text)} chars, {size} bytes, {millis:.0f} ms]", flush=True)
        if response["result"].get("isError", False) != error:
            sys.exit(f"{label}: unexpected {'success' if error else 'error'}")
        missing = [part for part in expect if part not in text]
        if missing:
            sys.exit(f"{label}: the reply lacks {missing}")
        return text

    def act(self, label: str, *steps: tuple, expect: tuple = ()) -> str:
        listed = [dict(zip(("on", "do", "value"), step)) for step in steps]
        return self.tool(label, "ui_act", {"steps": listed}, f"ok {len(listed)}/{len(listed)}", *expect)

    def initialize(self) -> None:
        """The MCP greeting. The host has bound the port and written its token by the time it answers."""
        initialize, _ = self.request("initialize", {"protocolVersion": "2025-06-18", "capabilities": {}})
        tools, tools_size = self.request("tools/list")
        names = [tool["name"] for tool in tools["result"]["tools"]]
        print(f"host {initialize['result']['serverInfo']}, tools {names} ({tools_size} bytes)", flush=True)

    def close(self) -> None:
        self.process.stdin.close()
        try:
            self.process.wait(timeout=10)
        except subprocess.TimeoutExpired:
            self.process.kill()


def screenshot(command: str | None, out: Path, name: str) -> None:
    if command:
        out.mkdir(parents=True, exist_ok=True)
        time.sleep(1)  # the frame after the last change, and the platform's own animations
        subprocess.run(command.replace("{path}", str(out / f"{name}.png")), shell=True, check=True)


def fill(command: str, file: Path, port: int) -> str:
    """``--launch`` or ``--reconnect`` with its placeholders replaced, the token being that of the running host."""
    command = command.replace("{token_file}", shlex.quote(str(file))).replace("{token}", file.read_text().strip())
    return command.replace("{port}", str(port))


def scenario(host: Host, shoot: str | None, out: Path) -> None:
    host.tool("first snapshot", "ui_snapshot", {}, 'button "New task"')
    host.act(
        "create through the dialog",
        ("New task", "click"),
        ("New task > Title", "set", TITLE),
        ("Create", "click"),
        expect=(TITLE,),
    )
    host.act(
        "edit the new task",
        ("Priority", "set", "High"),
        ("Urgent", "set", True),
        ("Notes", "set", "Created by an agent"),
        expect=("High", "Created by an agent"),
    )
    host.act("open the select", ("Priority", "open"), expect=("open",))
    host.tool("options of the open select", "ui_query", {"within": "Priority"}, "High", "Critical")
    host.act("close the select", ("Priority", "close"))
    host.act(
        "open the delete confirmation",
        (f"Actions for {TITLE} > Delete…", "click"),
        expect=("alertdialog", "Delete 1 task?", "Cancel"),
    )
    screenshot(shoot, out, "dialog")
    # Delete is marked with agentConfirm, and the sample has no policy that could approve it.
    host.tool(
        "delete is left to a person",
        "ui_act",
        {"steps": [{"on": "Delete", "do": "click"}]},
        'needs a person: "Deletes the selected tasks"',
        error=True,
    )
    host.act("cancel it", ("Cancel", "click"), expect=("gone",))
    host.tool("query a closed menu", "ui_query", {"text": "Edit details"}, f"Actions for {TITLE} > Edit details")
    host.act("open the command palette", ("Command palette", "click"), expect=("appeared", "Command palette"))
    host.act("close the command palette", ("Command palette", "close"), expect=("gone",))
    host.act(
        "change the settings",
        ("Settings", "click"),
        ("Dark theme", "toggle"),
        ("Density", "set", "Compact"),
        expect=("Compact",),
    )
    host.tool("settings snapshot", "ui_snapshot", {}, 'switch "Dark theme" on', "Compact")
    host.tool("unknown name", "ui_act", {"steps": [{"on": "Launch rockets", "do": "click"}]}, "nothing is called", error=True)
    screenshot(shoot, out, "settings")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--jar", type=Path, default=ROOT / "agent-host/build/libs/ui-sdk-agent-host.jar")
    parser.add_argument("--port", type=int, default=DEFAULT_PORT)
    parser.add_argument("--launch", help="shell command that starts the app; {token_file}, {token} and {port} are replaced")
    parser.add_argument("--restart", action="store_true", help="restart the host afterwards: the app has to reconnect")
    parser.add_argument("--reconnect", help="with --restart: shell command that gives the running app the new token")
    parser.add_argument("--screenshot", help="shell command that writes a screenshot to {path}")
    parser.add_argument("--out", type=Path, default=ROOT / "build/agent-e2e", help="where screenshots go")
    parser.add_argument("--wait", type=int, default=120, help="seconds a call waits for the app")
    arguments = parser.parse_args()
    if arguments.reconnect and not arguments.restart:
        sys.exit("--reconnect goes with --restart")
    if not arguments.jar.is_file():
        sys.exit(f"{arguments.jar} is missing: ./gradlew -Pdev :ui-sdk-agent-host:hostJar")
    if not port_is_free(arguments.port):
        sys.exit(f"127.0.0.1:{arguments.port} is taken, probably by another host: stop it, or pass --port")

    file = token_file(arguments.port)
    host = Host(arguments.jar, arguments.port, arguments.wait)
    app = None
    try:
        host.initialize()
        token = file.read_text().strip()
        if arguments.launch:
            command = fill(arguments.launch, file, arguments.port)
            variables = {**environment(), "UI_SDK_AGENT_PORT": str(arguments.port)}
            app = subprocess.Popen(command, shell=True, env=variables, start_new_session=True)
        scenario(host, arguments.screenshot, arguments.out)
        if arguments.restart:
            calls = host.calls
            host.close()
            host = Host(arguments.jar, arguments.port, arguments.wait)
            host.calls = calls
            host.initialize()
            if file.read_text().strip() == token:
                sys.exit("the restarted host kept its token")
            if arguments.reconnect:
                command = fill(arguments.reconnect, file, arguments.port)
                subprocess.run(command, shell=True, env=environment(), check=True)
            host.tool("snapshot after a host restart", "ui_snapshot", {}, 'switch "Dark theme" on')
        print("\n| call | reply chars | reply bytes | ms |\n|---|---:|---:|---:|")
        for label, chars, size, millis in host.calls:
            print(f"| {label} | {chars} | {size} | {millis:.0f} |")
        print("\nPASS")
    finally:
        host.close()
        # Only what this script started: the launch command and its children.
        if app is not None and app.poll() is None:
            os.killpg(app.pid, signal.SIGTERM)


if __name__ == "__main__":
    main()
