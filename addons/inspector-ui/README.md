# console-inspector

Inspects the running Compose UI from inside the console: the composable tree, bounds, sizes, padding and modifiers,
design-tool style picking and measuring on the app, and recomposition tracking with counters, flashes and a heatmap.
Works on Android, iOS and JVM; everything is read through Compose's tooling APIs, so there is no per-platform code.

| Module | What it is |
|--------|------------|
| `console-inspector-core` | The `ConsoleInspector` facade, `InspectorConfig`, `InspectorCommand`, `InspectorFontScale`, `InspectorLayoutDirection`. No Compose. |
| `console-inspector-ui` | The addon: engine, overlay, **Inspector** tab, dock widget and settings section. Auto-installs. |
| `console-inspector-core-noop` | Release stub: the same facade, nothing stored or executed. |

## Install

```kotlin
debugImplementation("io.github.thernal:console-inspector-ui:<version>")
releaseImplementation("io.github.thernal:console-inspector-core-noop:<version>")
```

No code required: the **Inspector** tab appears and the overlay is installed automatically. On JVM desktop, call
`enableInspectorSourceInformation()` (`io.thernal.console.inspector.ui`) before creating the window, otherwise
composable names are missing for the root composition (see [Builds without names](#builds-without-names)).

```kotlin
// Programmatic control, same API in the no-op artifact
ConsoleInspector.updateConfig { copy(showBounds = true, showRecompositionCounters = true) }
ConsoleInspector.dispatch(InspectorCommand.ResetStats)   // also Refresh, ClearSelection
```

---

## Features

- **Inspect mode** closes the console; tap or drag over the app to pick a component. The overlay shows its frame,
  size, padding and margin and the distance to its parent; **Details** reopens the tab.
- **Picking, step by step.** Like a design tool, a tap picks the outermost component under the finger (screen-filling
  roots and same-sized wrappers are skipped), and tapping inside the selection again steps one level in, down to
  `Text`, `Icon` and `Box`. Tapping beside the selection picks on its level. Dragging picks the smallest component
  under the finger right away. A mouse picks by clicking; hovering picks nothing. *Details* has *Select parent* to go
  back up.
- **Framework components.** Picking reaches every component; with the *framework filter* on, the steps skip hidden
  framework wrappers but still end on the `Text` or `Icon` under the finger. The filter only thins out the tree,
  bounds and labels. Plain `Layout` calls are named after the composable that uses them (`BasicText`, `Box`).
- **Frame, padding and margin.** A component's box is its frame, the edge you see: the first background, border,
  shadow or clip in its modifier chain. Padding after that is *inside* the frame and padding before it is margin, so
  `Modifier.background(...).padding(16.dp)` is framed at the background and gaps between cards are measured border to
  border. With nothing drawn, every padding counts as inside. The selected component's padding is drawn as an amber
  band inside its frame and its margin as a fainter one outside, with sizes in dp, and *Details* lists both
  (`top 18 · left 18 · right 18 · bottom 18 dp`). They are read from where each padding modifier sits in the chain, so
  stacked paddings and RTL are right. Tapping a margin still picks that component, not its parent.
- **Measure.** The ruler in the dock turns inspect mode into a two-point ruler. The first tap sets a green anchor and
  tapping inside it steps the anchor in; tapping another item then picks the second one on the anchor's level (tap
  again to step in, or drag) and draws the distance in dp, repeated in the dock row (`↔ 24 · ↕ 12 dp`). Side by side
  or stacked items show the gap between their facing edges, diagonal ones an L of two gaps, and an item inside the
  other its four insets. Items that share an edge read `Touching · 0 dp`. Turn the ruler off and on to choose a new
  anchor. In the tab, *Measure from here* in *Details* makes the selected composable the anchor; select another one in
  the tree and *Details* shows the distance (the overlay draws it too). *Clear anchor* removes it.
- **Tab** (order 40): *Tree* (search, collapse), *Details* (source, size in dp and px, parent, padding, margin,
  modifiers, parameters, recomposition count and last reason, distance from the anchor) and *Recompositions*
  (ranking, composition timing, reset). Actions: inspect, freeze, refresh, copy the tree as text.
- **Dock widget** (`id = "inspector"`): icon-only chips (long press shows the name) grouped as *Actions* (inspect,
  measure, freeze, tree), *Overlay* (bounds, labels, counters, heatmap, flash on recomposition, reset) and
  *Environment* (font scale cycle, RTL). While you pick, the dock turns amber; folded, it shows a pill with two
  buttons, open *Details* and exit, that stays on screen even when floating widgets are hidden. Turn off *Show quick controls*
  to remove the widget when not picking.
- **Environment overrides**: font scale (×0.85 to ×2 on top of the system scale) and layout direction, applied to the
  app content only.

### Recomposition counts

A scope's first pass is its initial composition and is not counted. Scopes without a group identity (most of them)
are matched to their composable through the scope object in the slot table, so they are counted too.

A pass where the parent recomposed but the composable's parameters had not changed is a **skip**: the function did not
run. Skips are not recompositions (they never flash or heat the heatmap) and are listed separately as *Skipped* in
*Details*, the same split Android Studio makes. *Details* shows the composable's own count, and
`20 own · 40 with framework below` when hidden framework components under it (a `Text`) recomposed as well; the
heatmap and the ×N tags use the larger number so lambda-driven updates are not lost. Checked against a `SideEffect`
counter on Android and the iOS simulator (20 recompositions counted as 20, 20 skips as 20 skips, on both).

A scope that recomposes before the first tree read counts as its first pass. The skip flag is a Compose internal: if
a Compose version changes it, the read switches itself off and every pass counts, so the numbers include skips again.
Composition timings only count passes that ran app composables, so the inspector's own UI never inflates them.

### Builds without names

Compose ships R8 rules that delete every composable's name and source file, so an app minified by R8 has none. The
inspector then works from the layouts alone: every layout on screen is a node, named `None` or, on Android, after the
text or content description it shows (`"Pay now"`). The tab and the agent tools say that the names are missing.

| Works as usual | Missing |
|----------------|---------|
| Bounds, labels, picking, measuring, frame, size, padding and margin, modifiers | Composable names, source files and parameters |
| Recomposition counts, flashes and the heatmap, on the first layout of the composable that recomposed | Composables without a layout of their own, such as a theme or an effect |
| Copying the tree, search by the text shown, the agent's tools | The framework filter and `appSourceTags`: every layout of the app is shown |

Names are looked for in each composition on its own. On a desktop app that calls `enableInspectorSourceInformation()`
too late, the root composition shows layouts and the lists inside it, composed later, show names.

To keep the names in a minified build that carries Console, such as a QA build, leave out the R8 rules of Compose's
runtime in that build type (Android Gradle plugin 9):

```kotlin
// build.gradle.kts of the app
buildTypes {
    getByName("qa") {
        isMinifyEnabled = true
        optimization.keepRules { ignoreFrom("androidx.compose.runtime:runtime-android") }
    }
}
```

The app is still shrunk and obfuscated, only a little larger (about 130 KB of dex in the sample), and the tree is the
one of a debug build. `-dontobfuscate`, `-dontoptimize` or a `-keep` on `ComposerKt.sourceInformation*` are not enough:
the rule that deletes the names stays in force. The names and file names of your composables are then readable in the
APK, so leave the build for the store as it is.

## Settings

Section **Inspector** (`id = "inspector"`), bound to `ConsoleInspector.config`:

| Key | Meaning | Default |
|-----|---------|---------|
| `enabled` | The whole inspector; the app UI is unaffected either way | `true` |
| `showQuickControls` | Keep the inspector in the floating dock | `true` |
| `trackRecompositions` | Count recompositions and record their reason | `true` |
| `highlightRecompositions` / `highlightDurationMillis` | Flash a composable when it recomposes, for 100–5000 ms | `false` / `600` |
| `showHeatmap` / `heatmapThreshold` | Tint by count, blue to red; the count that is fully hot (1–1000) | `false` / `30` |
| `showRecompositionCounters` | ×N tags | `false` |
| `showBounds` / `showLabels` | Frames and names of every component | `false` |
| `showMeasurements` | Distances to the parent around the selection | `true` |
| `hideFrameworkNodes` | Framework filter for the tree, overlay and ranking | `true` |
| `appSourceTags` | File or function name fragments that mark app code; everything else counts as framework | empty |
| `autoRefreshSeconds` | Rebuild the tree periodically (0–60, 0 = manual) | `0` |
| `fontScale` / `layoutDirection` | Environment overrides | follow system / app |

Without `appSourceTags`, framework composables are recognised by a built-in list of Compose file names (a platform
variant such as `BasicText.android.kt` counts as `BasicText.kt`) and by lower-case names (`remember*`,
`collectAsState`). Library composables on iOS have no parameter names.

## Agent

With [`console-agent-ui`](../agent-ui/README.md) installed, the addon shares the screen's composable tree with an AI
coding agent (section `inspector`), so it can check a layout after a code change without a screenshot, try RTL and
large fonts, and find recomposition hot spots; and when it finds a problem, show it in a snapshot of the screen.

| Tool | Kind | What it does |
|------|------|--------------|
| `ui_tree(query, depth, framework, limit)` | Tool | One line per node: `#12 CartRow (Cart.kt) @16,320 360×56 "Total" ×3`, i.e. id, composable, source file, bounds (`x,y w×h` in dp), texts and recompositions, indented by depth. Framework nodes are hidden as in the tab unless `framework = true`; `query` keeps the nodes whose name or file contains it with everything inside them; at most `limit` lines (150 by default). |
| `ui_node(id)` | Tool | One node in full, as the tab's details show it: size, position and pixel bounds, padding, margin, modifiers, parameters, slot values, recompositions and the last reason, plus its texts, test tags, the nodes it sits in and its children. |
| `ui_find(text, limit)` | Tool | Nodes whose name, source file, text or `testTag` contains the text, each with the nodes it sits in. |
| `ui_snapshot(nodes, heatmap, counters, scale)` | Tool | A PNG of the app's screen as it is now, with the overlay the tab draws on the nodes named (ids from `ui_tree` or `ui_find`, comma-separated; none for a plain screenshot): frame, padding and margin with their sizes, the size in dp and the name, and with one node its distances to its parent. `heatmap` and `counters` add the recomposition heatmap and the ×N tags. `scale` is a percent of the screen's pixels; by default the long side is about 1600 px. |
| `recompositions(limit)` | Tool | The most recomposed nodes since the last reset, with the last reason, and the composition timings. |
| `ui_font_scale(scale)` | Action | Scales the app's fonts over the system's (`Small` … `Huge`), or `default`. |
| `ui_layout_direction(direction)` | Action | Forces `ltr` or `rtl`, or `system`. |
| `recompositions_reset` | Action | Resets the counts and timings. |

Every read rebuilds the tree on the main thread first, so it shows the screen as it is now. Ids are kept per node, so
a node keeps its id across calls while its composable stays on screen; `ui_tree`, `ui_find` and `ui_node` share them.
Texts come from the slot table (values that can change, such as a price) and, on Android, from the semantics tree, so
a literal `Text("Total")` shows there too; on iOS and desktop the semantics tree is internal to Compose and literals
do not show. In a [build without names](#builds-without-names) the nodes are layouts named `None`, and the answers say
so; `ui_find` still finds them by text and test tag. Overrides from the actions are not saved. While the inspector is off (`enabled`), lists, dialogs and
other sub-compositions are missing from the tree, and the answers say so.

After changing a padding in `CartRow.kt`, for example: `ui_find("Total")` → `ui_node(id)` shows the new padding;
`ui_layout_direction("rtl")` → `ui_tree(query = "CartRow")` shows mirrored bounds.

`ui_snapshot` gives the agent an image to look at and to show the person: the agent reads it as MCP image content, and
the hub saves it on the computer (`console-mcp/images` in the temporary directory) and names the file in the answer,
so `open <path>` shows it. The overlay is drawn on the captured image, never on the screen, and the app draws as usual
in between. The image is the app content only: Console's own UI, dialogs and popups are drawn outside it, so nodes in
them are named in the answer instead of marked, as are ids that are no longer on screen. An app that draws no frame
within 3 seconds (in the background, on Android or desktop) gets an answer that says so, without an image; a PNG over
2.5 MB is drawn again smaller. Checked on the iOS simulator: a plain screenshot, marked nodes with padding and
distances, several nodes, the heatmap and counters, 20 %, and RTL.

## Architecture

```
                     ┌──────────── ConsoleInspector (config StateFlow, commands) ◄── settings, dock, your code
                     ▼
App content ─► InspectorHost ─ LocalInspectionTables ─► slot tables ─► TreeBuilder ─► InspectorSnapshot
                 (density, RTL)                                                         │
Recomposer ─► RecompositionObserver ─Channel─► InspectorEngine (main thread, StateFlows) ◄┘
                                                   │            ▲
             ┌─────────────────────────────────────┼────────────┼──────────────────┐
             ▼                                     ▼            │                  ▼
   InspectorDrawLayer (Backdrop)       InspectorViewModel (tab) │      InspectorDockWidget
                                                                │
   InspectorPickLayer (Capture) ──► InspectorPicker ── PickChain / InspectorMeasure
```

The addon plugs into Console through four `ConsoleAddon` hooks (`addon/InspectorAddon`): a **content wrapper**
(`InspectorHost`), two **layered overlays** (`Backdrop` draws, `Capture` takes touches; both follow the dock widget's
visibility), the **tab** and the **dock widget**. `onInstall` switches on slot-table source information and registers
the settings section and the agent entries.

### Packages (`io.thernal.console.inspector.ui`)

| Package | Pieces |
|---------|--------|
| `host` | `InspectorHost` wraps the app content. Provides `LocalInspectionTables` so Compose hands every sub-composition's slot table to the engine, hands the root composition data over, starts `InspectorEngine.run()` and applies the font scale and layout direction overrides. Its structure never changes with the config, so toggling settings never resets app state. The content sits in a plain `Layout` placed like the `Box` around it, whose draw records one frame into a `GraphicsLayer` when `ContentCapture` asks for it (`ui_snapshot`); `CapturedFrame` scales it and draws the overlay on it. |
| `engine` | `InspectorEngine`, the single owner of runtime state (snapshot, selection, inspect mode, freeze, counts, flashes, timing) as `StateFlow`s. `run()` launches five loops: observer tracking, event consumption, command consumption, auto-refresh and a 250 ms stats loop that publishes counts and rebuilds the tree when new structure appeared. `InspectorPicker` turns touches into a selection, `PickChain` implements the step-in picking, `InspectorMeasure` holds the ruler state, `InspectorQueries` and `NodeDetailsReader` build what the tab shows. |
| `engine/tree` | `TreeBuilder` walks the slot tables: every group whose source information names a call becomes an `InspectorNode`, layout nodes attach to their nearest named owner, and recompose scopes are indexed to nodes. In a table without names every layout node becomes an `InspectorNode`, and a scope goes to the first layout inside it. `InspectorSnapshot` is the immutable result; `liveBounds()` reads every node's frame from live coordinates, so the overlay follows scrolling and animation without a rebuild. `SourceNaming` decides what is framework, generic or the inspector's own UI. |
| `engine/geometry` | `ModifierKind` classifies modifiers (padding, visual, other); `NodeBox` splits a node into frame, margin and padding; `PickRect` lets a touch on a margin pick that node; `NodeDistance` measures gaps and insets. |
| `engine/recomposition` | `RecompositionObserver` observes every running `Recomposer` and only enqueues events, since callbacks arrive on composition threads. `ScopeSkip` reads the runtime's internal skip flag; `RecompositionCounts` keeps per-scope counts, moves the counts of scopes that left the tree onto their node, and credits hidden framework nodes to the app composable above them. |
| `overlay` | `InspectorBackdrop` / `InspectorDrawLayer` / `DrawInspectorScene` draw on one `Canvas`, redrawn every frame (`FrameTick`) only while there is something live to draw, capped at 600 nodes and 150 labels. `InspectorCapture` / `InspectorPickLayer` swallow pointer input while inspecting. |
| `dock` | The widget (status *Attention* while picking), its chip panel, the folded-dock quick action and the summary line. |
| `agent` | The agent entries (`InspectorAgentEntries`), the reads they run on the main thread (`InspectorAgentReads`, `UiTreeReader`), ids kept per node key (`InspectorAgentIds`), the text of the answers, `PlatformSemantics`, which reads the semantics tree's texts where the platform shares it (Android), and `encodePng`, the snapshot's PNG (Android's `Bitmap`, Skia on iOS and desktop). |
| `view/inspector`, `navigation` | The tab: `InspectorViewModel` combines the engine flows into tree rows, details and ranking; `TreeExporter` produces the copied text. |

### Keeping the numbers honest

- The engine ignores scopes that belong to the inspector's own overlay files, and does not count composition time for
  passes that ran no app scope, so its own redraws never feed back into the statistics. Without names the overlay
  cannot be told from the rest of Console's UI, so there it ignores everything outside the app.
- While the tab is open, unknown scopes do not mark the tree dirty: the tab's own lists would otherwise trigger
  rebuilds in a loop.
- Automatic rebuilds keep a gap of at least 500 ms, or eight times the last build's duration if that is longer.
  *Freeze* stops them; an explicit refresh or a pick still rebuilds.
