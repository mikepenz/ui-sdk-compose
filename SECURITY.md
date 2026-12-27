# Security

Report a vulnerability through GitHub's private vulnerability reporting: open the repository's **Security** tab and choose
**Report a vulnerability**. Do not open a public issue for it.

## Agent bridge

The agent bridge (`ui-sdk-agent` and `ui-sdk-agent-host`) is a development tool for debug builds only. Whoever holds the host's
token can operate the app, so do not ship it in a release build. Design and limits: [docs/AGENT-BRIDGE.md](docs/AGENT-BRIDGE.md).
