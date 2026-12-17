<div align="center">

# Console

**A gesture-triggered in-app devtool for Kotlin Multiplatform apps.**  
Drop it in, swipe to open, and inspect logs, HTTP traffic, and session state — without touching production code.  
Your AI coding agent sees the same over MCP: logs, requests, crashes, state and the UI tree, live from the device.

[![Maven Central](https://img.shields.io/maven-central/v/io.github.thernal/console-ui?label=Maven%20Central&color=4CAF50)](https://central.sonatype.com/artifact/io.github.thernal/console-ui)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](https://opensource.org/licenses/MIT)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.x-4285F4)](https://www.jetbrains.com/compose-multiplatform/)
[![Platform](https://img.shields.io/badge/Platform-Android%20%7C%20iOS%20%7C%20JVM-orange)](#)

<!-- 📸 SCREENSHOT: Full-screen shot of the Console overlay open on a phone, showing the log list with colorful level indicators. Ideal width: ~360px, centered. -->

</div>

---

## Features at a glance

| | |
|---|---|
| 📋 **Log viewer** | Filterable log list — levels, tags, full-text search |
| 🎨 **Custom log types** | Define your own `Log` subtypes with their own UI renderers |
| 🔍 **Search & filter** | Real-time full-text search across message, tag, and level |
| 🔗 **Log grouping** | Link related logs with a shared `groupId` |
| 🌐 **Network inspector** | OkHttp + Ktor interceptors with headers, body, duration, status |
| 🗂️ **Details panel** | Live key/value sidebar for session info, flags, build metadata |
| ⏸️ **Stepper** | Pause log processing and replay events one-by-one |
| 🔬 **UI inspector** | Composable tree, bounds, recomposition counts, heatmap, quick controls, font and RTL overrides |
| 🤖 **AI agents (MCP)** | Claude Code and other MCP clients read the app's logs, network, crashes, details, settings and UI tree, and step through flows |
| 🖥️ **Custom tabs** | Add your own full screens to the Console navigation bar |
| 👆 **Custom triggers** | Swap the default swipe for any gesture — double-tap, shake, etc. |
| 🚫 **Zero prod cost** | Noop stubs with identical APIs — no UI, no overhead in release builds |

---

## Quick start

### 1. Apply the settings plugin

Adds the JetBrains Compose repository required to resolve Compose Multiplatform artifacts.

```kotlin
// settings.gradle.kts
plugins {
    id("io.github.thernal.console") version "<version>"
}
```

### 2. Add dependencies

```kotlin
// build.gradle.kts
dependencies {
    debugImplementation("io.github.thernal:console-bundle-ui:<version>")
    releaseImplementation("io.github.thernal:console-ui-noop:<version>")
}
```

`console-bundle-ui` brings in every console module and addon at once. Prefer
hand-picking? Depend on the individual artifacts instead (see
[Modules](#modules)):

```kotlin
dependencies {
    debugImplementation("io.github.thernal:console-ui:<version>")
    debugImplementation("io.github.thernal:console-logging-ui:<version>")
    releaseImplementation("io.github.thernal:console-ui-noop:<version>")
}
```

### 3. Wrap your root composable

```kotlin
@Composable
fun App() {
    ConsoleProvider {
        YourAppContent()
    }
}
```

### 4. Open the console

Swipe **↑ ↓ ← →** anywhere on screen (default gesture).

### 5. Connect your AI coding agent

`console-bundle-ui` includes the agent bridge, so a debug build already looks for the `console-mcp` hub on your
machine. Download the hub from the release of your Console version (it needs Java 17 or newer) and register it with
your agent:

```bash
v=<version>
curl -fsSL -o /tmp/console-mcp.zip "https://github.com/Thernal/console/releases/download/release/v$v/console-mcp.zip"
unzip -o -q /tmp/console-mcp.zip -d ~/.console-mcp
claude mcp add console -- ~/.console-mcp/console-mcp/bin/console-mcp
adb reverse tcp:47474 tcp:47474   # Android device or emulator; the iOS simulator and desktop need nothing
```

Ask the agent to call `devices`: it lists the running app and what it shares. When you update Console, download the
hub of the new version the same way. See [AI agents (MCP)](#ai-agents-mcp) and the [hub](console-mcp/README.md).

---

## Logging

### Basic logs

```kotlin
// Fire-and-forget — thread-safe, non-blocking
Console.notify {
    Log(message = "Payment initiated", tag = "Payments", level = LogLevel.Info)
}

// Suspending — preserves ordering when called sequentially inside a coroutine
Console.asyncNotify {
    Log(message = "Token refreshed", tag = "Auth", level = LogLevel.Success)
}
```

### Log levels

| Level | Typical use |
|-------|-------------|
| `None` | No level indicator |
| `Verbose` | Trace-level detail |
| `Debug` | Development information |
| `Info` | General flow events |
| `Success` | Completed operations |
| `Warning` | Recoverable issues |
| `Error` | Failures that were handled |
| `Fatal` | Unrecoverable crashes |

<!-- 📸 SCREENSHOT: Log list showing one entry per level — each with its distinct color chip/indicator. Arrange them vertically: Verbose (grey), Debug (blue), Info (teal), Success (green), Warning (amber), Error (red), Fatal (dark red). -->

### Log grouping

Logs with the same `groupId` are visually linked — useful for correlating events like a network request and its response.

```kotlin
val id = Uuid.random().toString()

Console.notify {
    Log(message = "→ POST /auth/login", tag = "Network", level = LogLevel.Debug, groupId = id)
}

// ... later ...

Console.notify {
    Log(message = "← 200 OK (143ms)", tag = "Network", level = LogLevel.Success, groupId = id)
}
```

<!-- 📸 SCREENSHOT: Log list showing two grouped entries visually connected (indented or with a vertical bar on the left), representing a request and its response from the same call. -->

---

## Custom log types

Implement `Log` to carry structured data through the pipeline.

```kotlin
data class AnalyticsLog(
    override val message: String,
    override val level: LogLevel = LogLevel.Debug,
    val eventName: String,
    val params: Map<String, Any> = emptyMap(),
    override val id: String = Uuid.random().toString(),
    override val tag: String? = "Analytics",
    override val groupId: String? = null,
    override val timestamp: Instant = Clock.System.now(),
) : Log
```

Send it like any other log:

```kotlin
Console.notify {
    AnalyticsLog(
        message = "screen_view",
        eventName = "screen_view",
        params = mapOf("screen_name" to "Checkout"),
    )
}
```

### Custom log renderer

Implement `LogRenderer` so `AnalyticsLog` entries have their own item and detail screens, then register it for the type:

```kotlin
@file:OptIn(ConsoleInternalApi::class)  // LogRendererRegistry.register is a first-party API

object AnalyticsLogRenderer : LogRenderer {
    @Composable
    override fun Item(log: Log, modifier: Modifier) {
        if (log !is AnalyticsLog) return
        AnalyticsLogItem(log, modifier)
    }

    @Composable
    override fun Detail(log: Log) {
        if (log !is AnalyticsLog) return
        AnalyticsLogDetail(log)
    }
}

object AnalyticsAddon : ConsoleAddon {
    override fun onInstall() {
        LogRendererRegistry.register<AnalyticsLog>(AnalyticsLogRenderer)
    }
}

// Call once at startup
AnalyticsAddon.install()
```

<!-- 📸 SCREENSHOT: Log list showing a custom log entry with a visually distinct style (different background, icon, or color chip) compared to surrounding standard log entries. -->

<!-- 📸 SCREENSHOT: Custom log detail screen — full-screen view of the custom log entry with its structured fields rendered (e.g. event name, params as a key/value table). -->

---

## Search & filter

The log list filters in real time as you type. The query matches the log **message**; tags and levels are chip filters
above the list (an empty selection means all). See [`addons/logging-ui`](addons/logging-ui/README.md) for the buffer
size and capture settings.

<!-- 📸 SCREENSHOT: Log list with the search bar expanded and a query entered (e.g. "auth"), showing only matching entries with the query term highlighted. -->

---

## Triggers

### Default trigger

The built-in gesture is a swipe sequence: **↑ ↓ ← →**

```kotlin
ConsoleProvider { YourAppContent() }  // default trigger, no configuration needed
```

### Custom swipe sequence

```kotlin
ConsoleProvider(
    trigger = ConsoleTrigger.swipeSequence(Swipe.UP, Swipe.DOWN)
) {
    YourAppContent()
}
```

### Fully custom trigger

`ConsoleTrigger` is a `fun interface` — any `Modifier` extension that calls `onDetected()` qualifies:

```kotlin
// Double-tap anywhere on screen
val doubleTapTrigger = ConsoleTrigger { onDetected ->
    pointerInput(Unit) {
        detectTapGestures(onDoubleTap = { onDetected() })
    }
}

ConsoleProvider(trigger = doubleTapTrigger) {
    YourAppContent()
}
```

```kotlin
// Long-press trigger
val longPressTrigger = ConsoleTrigger { onDetected ->
    pointerInput(Unit) {
        detectTapGestures(onLongPress = { onDetected() })
    }
}
```

---

## Network inspector

Captures HTTP traffic and renders it in the log list with method, status code, URL, headers, body, and round-trip duration. Tap any entry to see the full request/response detail.

<!-- 📸 SCREENSHOT: Log list showing several network log entries — each showing method badge (GET/POST), status code chip (200 green, 401 orange, 500 red), URL snippet, and duration in ms. -->

<!-- 📸 SCREENSHOT: Network log detail screen — expanded view showing request URL, method, headers table (with masked Authorization header), request body, response status, response headers, and response body. -->

### OkHttp

```kotlin
// build.gradle.kts
dependencies {
    debugImplementation("io.github.thernal:console-network-core:<version>")
    debugImplementation("io.github.thernal:console-network-okhttp:<version>")
    debugImplementation("io.github.thernal:console-network-ui:<version>")
}
```

```kotlin
val client = OkHttpClient.Builder()
    .addInterceptor(ConsoleNetworkOkHttpInterceptor())
    .build()
```

### Ktor

```kotlin
// build.gradle.kts
dependencies {
    debugImplementation("io.github.thernal:console-network-core:<version>")
    debugImplementation("io.github.thernal:console-network-ktor:<version>")
    debugImplementation("io.github.thernal:console-network-ui:<version>")
}
```

```kotlin
val client = HttpClient {
    install(ConsoleNetworkKtorPlugin)
}
```

### Sensitive headers

`Authorization`, `Cookie`, `Set-Cookie`, `X-Api-Key`, and `Proxy-Authorization` are masked with `***` by default (`SensitiveHeaders.DEFAULT`).

```kotlin
// Custom names
ConsoleNetworkOkHttpInterceptor(
    sensitiveHeaders = SensitiveHeaders(names = setOf("authorization", "x-session-token"))
)

// Disable masking entirely
ConsoleNetworkOkHttpInterceptor(sensitiveHeaders = SensitiveHeaders.NONE)

// Same API for Ktor
HttpClient {
    install(ConsoleNetworkKtorPlugin) {
        sensitiveHeaders = SensitiveHeaders.NONE
    }
}
```

The names can also be changed at runtime from the *Network* settings section. Masked values always read `***`; a
custom `mask` is currently not applied. See [`addons/network-ui`](addons/network-ui/README.md) for the capture flow and
body handling.

---

## Details panel

A live key/value sidebar for session info, feature flags, user context, or any ambient state — visible at a glance without scrolling through logs.

```kotlin
// build.gradle.kts
dependencies {
    debugImplementation("io.github.thernal:console-details-ui:<version>")
    releaseImplementation("io.github.thernal:console-details-core-noop:<version>")
}
```

```kotlin
// Upsert — updates in place if the key already exists
ConsoleDetails.put("User" to "alice@example.com")
ConsoleDetails.put("Environment" to "staging")
ConsoleDetails.put("Feature:NewCheckout" to "enabled")

// Remove
ConsoleDetails.remove("Environment")
```

`ConsoleKey` declares reusable keys, and `ConsoleDetails.clear()` empties the panel; see
[`addons/details-ui`](addons/details-ui/README.md).

<!-- 📸 SCREENSHOT: Console open on the Details tab showing a clean key/value list — e.g. User, Environment, App Version, Feature flags with their current values. -->

---

## Stepper

Pauses log processing and lets you replay events one-by-one — useful for stepping through complex async flows that would otherwise scroll past instantly.

```kotlin
// build.gradle.kts
dependencies {
    debugImplementation("io.github.thernal:console-stepper-ui:<version>")
}
```

No code required. Once the module is on the classpath, the stepper control appears automatically in the floating dock. Tap **Pause** to freeze the pipeline, **Step** to advance one event at a time, and **Resume** to return to live mode. While the pipeline is paused the widget stays on screen even if floating widgets are hidden.

A held event holds the whole pipeline, including callers that wait for it (`asyncNotify`, `blockingNotify`, the network
integrations). On the main thread `blockingNotify` does not wait: the event queues like `notify`, so the app and the
**Step** button keep working. See [`addons/stepper-ui`](addons/stepper-ui/README.md) for the pause filter and
auto-resume.

<!-- 📸 SCREENSHOT: Console with the Stepper overlay visible — showing the Pause / Step / Resume floating controls over the log list. Ideally captured with the pipeline paused and a queued-events badge showing a count. -->

---

## UI inspector

Inspects the running Compose UI from inside the console: the composable tree, design-tool style picking, frame,
padding and margin, a two-point ruler, and recomposition counts with flashes and a heatmap, plus font scale and RTL
overrides for the app content.

```kotlin
// build.gradle.kts
dependencies {
    debugImplementation("io.github.thernal:console-inspector-ui:<version>")
    releaseImplementation("io.github.thernal:console-inspector-core-noop:<version>")
}
```

No code required: the **Inspector** tab and the dock widget appear automatically. On JVM desktop call
`enableInspectorSourceInformation()` before creating the window. In a build minified by R8, which deletes composable
names, the inspector shows the layouts without them; the addon's README says how to keep the names. See
[`addons/inspector-ui`](addons/inspector-ui/README.md) for every feature, the settings and the architecture.

---

## Crash reports

Streams every log to disk as it happens and captures uncaught exceptions, so after a crash you can relaunch the app and inspect the session locally — the fatal stack trace plus the logs that led up to it — without waiting for a remote crash-reporting round-trip.

```kotlin
// build.gradle.kts
dependencies {
    debugImplementation("io.github.thernal:console-crash-report-ui:<version>")
}
```

No code required. Past sessions appear in the **Crashes** tab, classified as **Confirmed** (trace captured), **Probable** (died in the foreground — native crash/OOM/ANR), or **Safe** (killed in the background; hidden by default, toggleable from the in-console settings screen). Opening a session shows its logs — network logs render with their full detail, the fatal stack trace arrives as the final Fatal-level entry — and each log opens its own detail screen. Sessions are deleted with a swipe, and persistence is tunable from the settings screen or in code:

```kotlin
CrashReports.updateConfig {
    copy(bodyPolicy = CrashBodyPolicy.None, maxSessions = 5)
}
```

See [`addons/crash-report-ui`](addons/crash-report-ui/README.md) for the save-filter, redactor, and custom log codec details.

<!-- 📸 SCREENSHOT: Console open on the Crashes tab — a session list with Confirmed/Probable badges, then a detail screen showing the session's logs ending with the Fatal-level crash entry. -->

---

## Custom tabs

Add your own full-screen view to the Console navigation bar by implementing `ConsoleAddon`.

```kotlin
// 1. Define the tab
object MetricsTab : ConsoleTab {
    override val title = "Metrics"
    override val icon = Icons.Default.BarChart
    override val order = 10  // lower = further left in the nav bar

    @Composable
    override fun Content() {
        MetricsScreen()
    }
}

// 2. Expose it via an addon
object MetricsAddon : ConsoleAddon {
    override fun tab(): ConsoleTab = MetricsTab
}

// 3. Install once at app startup
MetricsAddon.install()
```

## Floating dock and overlays

Interactive floating controls live in one shared **dock**: a compact, opaque container that owns position and
stacking, so addons never fight over screen corners. Resting, it is one round button that snaps to a screen edge.
Tapping it opens a card with a tab per widget (sorted by title, so no addon looks more important than another); the
selected widget's live summary and controls fill the card, and switching tabs slides between them. The card is the
only place controls live, so each control is always under the addon it belongs to. The button shows a dot while a
widget is running. When a widget needs the user (an inspect pick, a paused stepper) the border turns amber, and
when the dock is folded it grows a pill with just that widget's quick actions. The dock never folds by itself, so you
can toggle several controls in a row, and it cannot be hidden while a widget needs attention.

Add a widget from your addon:

```kotlin
object MetricsWidget : ConsoleDockWidget {
    override val id = "metrics"
    override val title = "Metrics"
    override val icon = Icons.Default.BarChart

    @Composable override fun status() = ConsoleDockStatus.Idle   // Active shows a dot, Attention grows a pill, pins it
    @Composable override fun summary(): String? = "3 tracked"    // live line under the title
    @Composable override fun QuickAction() { /* what to do right now, beside the folded dock; only shown while status is Attention */ }
    @Composable override fun Panel() {
        DsChipGroup(title = "Metrics") {
            DsActionChip(label = "Chart", icon = Icons.Default.BarChart, onClick = { /* ... */ })
        }
    }
}

object MetricsAddon : ConsoleAddon {
    override fun dockWidget(): ConsoleDockWidget = MetricsWidget
}
```

Full-screen decoration goes through layered overlays instead, ordered and hidden together with the widget they name:

```kotlin
override fun overlays() = listOf(
    ConsoleOverlay(layer = ConsoleOverlayLayer.Backdrop, widgetId = "metrics") { /* draws, no touches */ },
    ConsoleOverlay(layer = ConsoleOverlayLayer.Capture, widgetId = "metrics") { /* may take over touches */ },
)
```

Stacking, bottom to top: app, `Backdrop`, `Capture`, legacy `overlay()`, the dock, the console itself.

Build the panel from the design system's `DsChipGroup` and `DsActionChip` (a labelled wrap of icon-only buttons, tinted
when on) and the quick action from `DsQuickAction`.

**Hiding:** Settings → *Floating widgets* has a switch that hides every widget and overlay, and a list of widget ids
to hide individually. Widgets that need attention (a paused stepper, an active inspector pick) stay visible. The same
config is available in code: `ConsoleDock.updateConfig { copy(isVisible = false) }`.

Beyond tabs, `ConsoleAddon` also supports:

- **`navGraph()`** — register a full navigation sub-graph behind your tab
- **`overlay()`** — inject a free-form composable over the app (prefer `dockWidget()` and `overlays()` above)

<!-- 📸 SCREENSHOT: Console open showing the bottom navigation bar with a custom tab selected (e.g. "Metrics" with a bar-chart icon) alongside the default Logs tab. The custom tab's content screen is visible. -->

---

## AI agents (MCP)

Console shares what its addons see with an AI coding agent, so the agent can check its own changes in the running
app: read the logs and requests a tap produced, see the crash and its source lines after the app died, wait for a
detail to change, step an async flow through the stepper, and read the composable tree with source files and bounds.

```
App (debug build)                           Developer machine
console-agent-ui ── TCP 127.0.0.1:47474 ──► console-mcp hub ── MCP (stdio) ──► Claude Code, Cursor, …
  each addon's agentEntries                  keeps every feed record, so they outlive a crash
```

| Addon | What the agent gets |
|-------|---------------------|
| Logs | `logs` feed, `logs_summary`, action `logs_write` |
| Network | `network` feed (one record per call), `network_hosts` |
| Crash reports | `crashes` feed, `crash_sessions`, `crash_session`, actions `crash_delete`, `crash_clear` |
| Details | `details`, `details_changes` feed |
| Settings | `settings`, actions `settings_set`, `settings_reset` |
| Stepper | `stepper_state`, `stepper_events` feed, actions `stepper_pause`, `stepper_next`, `stepper_resume` |
| UI inspector | `ui_tree`, `ui_node`, `ui_find`, `ui_snapshot`, `recompositions`, actions `ui_font_scale`, `ui_layout_direction`, `recompositions_reset` |
| Floating dock | `dock_state`, actions `dock_move`, `dock_minimize`, `dock_select` |

Each feed also gives `<feed>_get` (one record in full) and `<feed>_wait` (waits for a matching record). Actions change
the app, so they are offered only after you turn on Settings → *Agent* → *Allow actions*. Everything is redacted in the
app before it leaves (authorization headers, cookies, tokens, passwords and any key an addon adds), and the hub only
listens on the loopback interface.

Your own code can share more with the same DSL ([`console-agent-api`](addons/agent-api/README.md)):

```kotlin
AgentRegistry.register(
    agentEntries(id = "cart", title = "Cart", about = "The shopping cart") {
        tool(name = "cart_items", description = "Items in the cart") { run { cart.items.joinToString("\n") } }
    },
)
```

**Leaving it out.** Turn off Settings → *Agent* → *Share with AI agents*, or drop the bridge from the bundle:

```kotlin
debugImplementation("io.github.thernal:console-bundle-ui:<version>") {
    exclude(group = "io.github.thernal", module = "console-agent-ui")
}
```

Release builds take `console-ui-noop`, which carries no bridge. If your own code calls `agentEntries`, add
`releaseImplementation("io.github.thernal:console-agent-api-noop:<version>")` so it compiles and registers nothing.
Details: [agent bridge](addons/agent-ui/README.md), [hub](console-mcp/README.md).

---

## Modules

### Bundles

One-dependency aggregators. Both exclude the design system (add
`console-components` yourself if you want the `Ds*` primitives) and the HTTP
interceptors (add the `console-network-ktor` / `console-network-okhttp` module
matching your client).

| Artifact | Description |
|----------|-------------|
| `io.github.thernal:console-bundle-core:<version>` | Everything a plain JVM/domain module can depend on — `console-core`/`io`/`runtime`, every addon `-core` module and `console-agent-api` (no Compose) |
| `io.github.thernal:console-bundle-ui:<version>` | The full console — `console-bundle-core` + the UI shell, every addon and the agent bridge |

### Core

| Artifact | Description |
|----------|-------------|
| `io.github.thernal:console-core:<version>` | Foundation — `Log`, `LogLevel`, `LogObserver`, `LogProcessor`, `ConsoleScope` (no UI, no pipeline) |
| `io.github.thernal:console-io:<version>` | Shared file-system infrastructure — `ConsoleFileSystem`, `AppendSink` (no UI, no pipeline) |
| `io.github.thernal:console-runtime:<version>` | `Console` singleton + log pipeline (depends on `console-core`) |
| `io.github.thernal:console-api:<version>` | Addon contracts — `ConsoleAddon`, `ConsoleTab`, `LogRenderer`, `LogRendererRegistry` (depends on `console-core`, not runtime) |
| `io.github.thernal:console-ui:<version>` | Compose UI shell — `ConsoleProvider`, navigation, overlay |
| `io.github.thernal:console-ui-noop:<version>` | No-op stub for production builds |

### Addons

Each addon has its own README with setup, settings and architecture; start from the
[addon index](addons/README.md).

| Artifact | Description |
|----------|-------------|
| `io.github.thernal:console-logging-ui:<version>` | Log list, log detail screen, `BasicLog` renderer |
| `io.github.thernal:console-details-ui:<version>` | Live key/value Details panel |
| `io.github.thernal:console-details-core-noop:<version>` | No-op stub for production builds |
| `io.github.thernal:console-network-core:<version>` | Shared network log types |
| `io.github.thernal:console-network-okhttp:<version>` | OkHttp interceptor |
| `io.github.thernal:console-network-ktor:<version>` | Ktor plugin |
| `io.github.thernal:console-network-ui:<version>` | Network log UI renderer |
| `io.github.thernal:console-stepper-ui:<version>` | Pause-and-step log replay |
| `io.github.thernal:console-inspector-core:<version>` | UI inspector config and facade |
| `io.github.thernal:console-inspector-core-noop:<version>` | No-op stub for production builds |
| `io.github.thernal:console-inspector-ui:<version>` | UI inspector — tree, overlay, recomposition tracking, display overrides |
| `io.github.thernal:console-crash-report-core:<version>` | Crash session serialization + `LogCodec` registry |
| `io.github.thernal:console-crash-report-ui:<version>` | Crashes tab — streaming persistence, crash capture, session list/detail |
| `io.github.thernal:console-settings-api:<version>` | Settings registration contract — `SettingsSection`, entry DSL, `SettingsRegistry` |
| `io.github.thernal:console-settings-api-noop:<version>` | No-op stub for production builds |
| `io.github.thernal:console-settings-ui:<version>` | Settings tab — persisted per-addon overrides, entry renderers, General section |
| `io.github.thernal:console-agent-api:<version>` | Agent sharing contract — `agentEntries` DSL (tools, actions, feeds, redaction), `AgentRegistry`, `ConsoleAgent` |
| `io.github.thernal:console-agent-api-noop:<version>` | No-op stub for production builds |
| `io.github.thernal:console-agent-ui:<version>` | Agent bridge — streams the registry to the `console-mcp` hub for AI coding agents (debug only; in `console-bundle-ui`) |

---

## Releases

What is new in each release: [CHANGELOG.md](CHANGELOG.md).

<details>
<summary><b>Cutting a release (for maintainers)</b></summary>

A change worth telling goes under `## Unreleased` in `CHANGELOG.md` with the change itself. To release, one commit,
`chore(release): <version>`, sets `VERSION` in `gradle.properties` and `console` in `gradle/libs.versions.toml`, and
renames `## Unreleased` to `## <version> — <date>`. Then push the tag `release/v<version>`: `release.yml` checks that
the tag, both versions and the changelog section agree, publishes the libraries and the settings plugin to Maven
Central, builds `console-mcp` beside them, and makes the GitHub release, its notes the changelog section and then the
commits since the release before (`.github/release-notes.sh`), with `console-mcp.zip` attached. A version with a
suffix (`1.0.0-rc.1`) is a pre-release. `release-notes.yml`, run by hand, writes the notes of releases already made
again after their section changed.

CI (`ci.yml`) runs Detekt, the builds and the tests on every pull request, and checks the public API: every published
module keeps it in `api/`, and after an intended change `./gradlew updateKotlinAbi` writes it again.

</details>

## License

MIT — see [LICENSE](LICENSE).
