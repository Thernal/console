# Changelog

What is new in each release of Console. A release's notes on GitHub are its section here, then its commits
(`.github/release-notes.sh`); a release tag whose version has no section here publishes nothing. Write what changed
for someone using Console, not for someone reading the code; the commits follow anyway. Releases before 1.0.0-rc.1
have their notes on their GitHub releases only.

## 1.0.0-rc.5 — 2026-12-17

- **The UI inspector works in a build minified by R8.** R8 deletes the composable names the inspector read the screen
  by, so in such a build the tree was empty and bounds, labels, the heatmap, counters, picking and measuring drew
  nothing, without a word of why. Now every layout on screen is shown, named `None` or, on Android, after the text it
  shows (`"Pay now"`), and all of these work: sizes, padding and distances are the same as with names. Names, source
  files, parameters and the framework filter are still missing there, and so are composables without a layout of their
  own; the Inspector tab and the agent's tools say so. Builds that have their names are unchanged.
- **The same on desktop** when `enableInspectorSourceInformation()` did not run before the window: the screen shows as
  layouts instead of being left out of the tree.
- **How to keep the names in a minified build**, for a QA build with Console: one line in the app's build type, in the
  inspector's README → Builds without names.

## 1.0.0-rc.4 — 2026-11-28

- **The agent addon no longer crashes iOS apps on a long token.** Since the agent addon came in 1.0.0-rc.1, an iOS
  app with `console-agent-ui` could stop with `EXC_BAD_ACCESS` once a log held a long secret in JSON — the `idToken`
  sent at the end of a sign-in, the `accessToken` of a token refresh: masking it overflowed the stack. On desktop a
  long enough one stopped that log's feed from reaching the agent; Android apps were not affected. Secrets are masked
  as before, however long.

## 1.0.0-rc.3 — 2026-11-15

- **An agent can show you the layout problem it found.** The UI inspector's new agent tool `ui_snapshot` takes a PNG
  of the app's screen with the Inspector tab's overlay drawn on the nodes the agent names: frame, padding and margin,
  sizes in dp and the name, and on request the recomposition heatmap and ×N counters. The agent sees the image, and
  console-mcp saves it on your computer and gives its path, so `open <path>` shows it to you. Android, iOS and
  desktop; the overlay is drawn on the image only, never on the screen.
- **Your own agent tools can answer with images.** In a tool's `run`, `call.attach(AgentImage(bytes = png, name =
  "…"))` adds an image beside the text; the agent gets it as MCP image content and console-mcp saves it as a file.
- **Update console-mcp along with Console.** The messages between the app and console-mcp changed (protocol 3), so
  an app with this release is listed as `not usable` by an older console-mcp; take the `console-mcp.zip` of this
  release. It still reads apps of 1.0.0-rc.1 and rc.2.

## 1.0.0-rc.2 — 2026-11-13

- **The UI inspector no longer crashes iOS apps.** Since the inspector came in 0.2.9, an iOS app with it on could
  stop with `IllegalStateException: … Have object hashCodes changed?` once a lazy list or another sub-composition had
  composed a few items. Android and desktop apps did not crash.

## 1.0.0-rc.1 — 2026-11-13

- **AI coding agents read the running app.** The agent addon (`console-agent-api`, `console-agent-ui`, both in
  `console-bundle-ui`) shares what each addon sees with Claude Code or any MCP client, through `console-mcp`, a hub on
  your machine: logs, HTTP calls, crash sessions, details, settings, the floating dock, the stepper and the composable
  tree. An agent waits for a log after a code change and reads what the app wrote before it crashed; it changes the
  app (settings, the stepper, the dock, a log) only while *Allow actions* is on. Your own code shares more with
  `agentEntries`. README → AI agents (MCP).
- **console-mcp comes with every release.** Download `console-mcp.zip` from the release, unzip it and register
  `console-mcp/bin/console-mcp` with your agent; it needs Java 17 or newer, and `console-mcp --version` names its
  release. An app whose Console speaks another version of the hub's messages is listed in `devices` with what to
  update, instead of being misread.
- **`blockingNotify` no longer freezes the app while the stepper is paused.** On the main thread it queues the log as
  `notify` does and returns at once; on other threads it still waits for the observers.
- **Navigation3 is stable: 1.1.1.** Console's navigation API (`ConsoleNavigator`, `ConsoleNavGraph`, `ConsoleRoute`)
  is built on it, so your app resolves Navigation3 1.1.1 or newer; Compose Multiplatform 1.10 is still enough. iOS
  simulators on Intel Macs (`iosX64`) are no longer a target: stable Navigation3 is not published for them.
- **The public API is checked.** Every published module keeps the API it publishes in `api/`; a change to it shows in
  the diff and fails the build until it is written there on purpose.
