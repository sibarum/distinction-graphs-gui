# Distinction Graphs

Explore distinction graphs: what connects to what, and which values are given and which are computed.

A VexelRay desktop application, generated from the `vexel-desktop` template: a small text editor with tabs, a file
navigator and Markdown in colour. It is the reference implementation of this stack, so every seam the framework
offers is wired in the tree you are reading — and it is a working editor, so it is also something to change into
whatever you are actually building.

## Run it

From this folder, the parent of the two modules:

```
mvn compile exec:exec
```

`exec:exec` rather than `exec:java`, so native access can be enabled for Panama FFM. The window comes up where you
last left it, at 1360x860 the first time, with the folder and the files you last had open. The first time,
the navigator shows the working directory.

```
mvn compile exec:exec "-Dapp.args=C:/notes"               # open a folder (or files) named on the command line
mvn compile exec:exec -Dapp.args=120                      # 120 frames and quit
mvn compile exec:exec -Dautomation=0                      # a driving socket on a free port (see Taking a screenshot)
mvn test                                                  # the editor, the jobs, Markdown, the real tree headless
```

## A native executable

Two builds, made with GraalVM native-image (a GraalVM JDK as `JAVA_HOME`, and Visual Studio with the "Desktop
development with C++" workload):

```
native-build.cmd -Pnative-release package -DskipTests   # distinction-graphs-gui/target/distinction-graphs.exe        what ships: no console
native-build.cmd -Pnative package -DskipTests           # distinction-graphs-gui/target/distinction-graphs-debug.exe  a console: prints the automation port line
```

Both carry the automation sockets, off until asked for ([Automation](#automation)), so ottermate can drive either.

On Linux there is one build, with no console subsystem or icon step to choose, and plain `mvn`:

```
mvn -Pnative-linux package -DskipTests                  # distinction-graphs-gui/target-linux/distinction-graphs
```

`native-build.cmd` is `mvn` inside a Visual Studio developer environment: native-image needs the MSVC `link.exe` and
the icon step needs `rc.exe`, and neither is on `PATH` in a plain shell. Under Git Bash it is worse, since coreutils'
own `link.exe` comes first. The script finds `vcvars64.bat` with `vswhere`, loads it, and runs `mvn` with the
arguments it was given (`./native-build.cmd ...` from Git Bash). Plain `mvn` works too from a developer prompt; from
anywhere else the icon step stops and says to use the script.

This program has no native-image metadata and no `-H` flags of its own, and needs none. Each library carries what it
needs in its own jar (`META-INF/native-image/<groupId>/<artifactId>/`): its downcalls, its resources, and the FFM flags
(`-H:+ForeignAPISupport`, shared arenas, `--enable-native-access`), which native-image merges from every jar on the
class path. The processor registers the icon. So depending on a library is all it takes, on any OS.

What is still this program's to register is what only it reads: a resource it opens by a name built at run time, or
a class it reaches by reflection, which it should not. If a native run fails on something the JVM run did not (a
`Missing...RegistrationError`), run it on a JVM under `-agentlib:native-image-agent=config-output-dir=...`, do the
thing that failed, and put only the entries that name this program in
`distinction-graphs-gui/src/main/resources/META-INF/native-image/sibarum.cott/distinction-graphs/reachability-metadata.json`. An
entry naming a library belongs in that library's jar; write it up in `docs/framework-notes.md` instead.

## The icon

`distinction-graphs-gui/src/main/rc/distinction-graphs.ico` is the application's mark, and it is one file read three ways: the window and its
taskbar button wear it (`@VexelApp(icon = DistinctionGraphs.ICON)`; the pom puts it on the class path), and so does the
title bar the framework draws; the `.exe` links it (`src/main/rc/distinction-graphs.rc`), and so Explorer, a shortcut and a
pinned button show it too. It starts as the framework's "new app" mark, whose source is `distinction-graphs.svg` beside it.

A second window — a viewer, a settings window — wears the window mark, on the taskbar and in its title bar, with
nothing to write: declare it in a recipe with `windows.named(...)`, and the framework builds its tree and claims it
wearing `shell.windowMark()`. That mark is this same one unless
a `distinction-graphs-window.ico` sits beside it, which is then found by name and registered for the native image with
the mark. The VexelRay suite's applications ship one: a band of the application's colour over its glyph, so a
second window reads as its own and is still told apart from the main one.

To make it yours, draw a 64x64 SVG and render it at every size Windows asks for, 16 to 256 px, into that `.ico` —
`vex-suite-common`'s `tools/Ico.java` does exactly this, from each size's own rasterisation rather than shrinking the
largest. Replace the file, and the window and the executable change together. An `.ico` or `.png` that is missing is
a compile error; one that does not decode costs the window its mark, logged, and nothing else.

Run from `mvn exec:exec`, the process is `java.exe`, so the window and its taskbar button wear the mark but Windows
groups the button with other Java programs, and pinning it pins Java. The native executable has neither problem.

## Using it

| Keys | Does |
| --- | --- |
| Ctrl+L | the path bar: type a folder to show it, a file to open it, a new name to create it; Enter goes |
| Ctrl+S | save |
| Ctrl+W | close the tab (asks if it is unsaved) |
| Ctrl+Tab, Ctrl+PageDown / Ctrl+Shift+Tab, Ctrl+PageUp | next / previous tab |
| Ctrl+Shift+E | put the keyboard in the navigator |
| Ctrl+F | find in the file (Enter / Shift+Enter step, Escape closes) |
| Ctrl+Z / Ctrl+Y | undo / redo |
| Ctrl+= / Ctrl+- / Ctrl+0 | zoom |

Those are the defaults. The keyboard button in the title bar lists every command and lets you give each one other
keys; what you change is kept in `keys.properties` in the application's home folder. Find, undo and redo belong to
the text field and are not on the list. A new command goes in `View.commands`, under an id that stays the same once
it has shipped, because the id is what someone's changes are stored under.

Selecting a file in the navigator opens it — a click, or walking the tree with the arrow keys, which keep the
keyboard in the tree. A tab's menu has Save, Close, Close others, Close all and Reveal in navigator. A bullet in
front of a tab's name means unsaved changes; closing anything unsaved asks first, and so does quitting.

There is no file dialog, by choice: the path bar is the whole of "open", and it works the same in a test as in use. The
framework brings native pickers (a `PickFile` message, answered by `Picked`) for a project that wants them, and hands
a file to the desktop's own program with `Open`, answered by `Opened`.

## How it is put together

Two modules under this folder, split where the dependency edge falls, and four kinds of part that never hold each
other: **components** (logic, reached only by messages: the editor runs on the framework's logic lane), **views**
(presentation, run on the GUI thread in each frame, `@View`), **jobs** (slow work on the offload lane, a request in
and a reply out), and **recipes** (a part built once and handed to whoever takes it). The parts talk by messages, each feature's in a file of its own
([Messages](#messages)), and what the person does is a **flow**: one place that says what starts an interaction and
every step it takes, in whichever part that step belongs to ([Flows](#flows)). Read these in this order.

**`distinction-graphs-core`, the controller.** It builds against no widget, so its tests need no window.

| File | What belongs in it |
| --- | --- |
| `EditorMessages.java`, `FileMessages.java`, `SessionMessages.java`, `NavigatorMessages.java`, `MarkdownMessages.java` | **the messages, one file per feature**: what the view and the editor say about the tabs, the disk's jobs, the session kept between runs, the navigator, and Markdown's colours. A record that travels on a topic of its own sits beside it; one a flow hands from step to step has none. |
| `Editor.java` | **the controller**: every decision (what a typed path names, whether a file is already open, when closing needs a question, what the status line says, what comes back next time) as a declared step on one immutable state, held by a ledger. What the person does reaches it as a flow's step (`Flow.step(State.class, Editor::open)`), and each reply of a job it asked runs one of its own; closing tabs is a flow of its steps, and quitting a chain, each waiting on the person and the disk without anything waiting on a thread. It needs no lock, because only its steps change its state and they run one at a time. |
| `Doc.java` | the shape of the session (which files, which in front, which unsaved, which folder) as one immutable value, part of the editor's state. |
| `ReadFile.java`, `WriteFile.java`, `FindPath.java`, `CreateFile.java`, `ReadSession.java`, `WriteSession.java`, `ListFolder.java`, `MarkText.java` | the jobs: every touch of the disk, on the offload lane. What can go wrong is part of the reply. |
| `TextFile.java`, `Markdown.java` | the policy between bytes and text, and Markdown as spans: pure functions. |
| `Core.java` | the list of this module's component and jobs. The processor compiling `-gui` sees only `-gui`'s sources, so this list, named among `DistinctionGraphsApp`'s starters, is how the wiring hears of them. A new component or job goes on it. |

**`distinction-graphs-gui`, the view and the framework integration.**

| File | What belongs in it |
| --- | --- |
| `Recipes.java` | **what this module builds.** One `@Provides` method per part; `DistinctionGraphsAppWiring`, which builds them and the components and jobs in order, is generated while it compiles. A part's phase is the latest phase of anything it takes, so there is none to declare. |
| `View.java` | **the view**, a `@View`: run on the GUI thread in each frame. It shows what the editor says (`AddTab` is a tab), and a flow reads it (which tab, what text to save) or tells it what to show. It hears no widget and decides nothing. |
| `EditorFlows.java`, `NavigatorFlows.java` | **the interactions**, one flow each: what the person does to the tabs, the documents, the keys, the path bar and the tree, each started on its widget's address, with every step named and run where it belongs: a read of the view, a step of the editor, a job, a tell. |
| `Intent.java` | what a key chord asks: the message the gesture was declared to send, which starts the `commands` flows. |
| `Ui.java` | the window. Holds no state; it shows what the view hands it. |
| `Workspace.java`, `Buffer.java` | the tab bar and one `Buffer` per tab: a `TextField`, its spans, its save bookkeeping. |
| `Navigator.java` | the path bar and the file tree. The tree asks for each level by message, and the `listing` flow has `ListFolder` read it, so the disk is read off the frame. |
| `Motion.java` | the one tempo every widget moves at, on the framework's clock. |

`DistinctionGraphs.java` is the entry point and the constants, and nothing else. The application edge — input, the
clipboard, window memory, the clock, the frame loop with its wakes and its pacing, the dialogs, the command line and
the shutdown order — is `vexelray-framework`'s. `Look.java`, `Type.java` and `Landmarks.java` are the three
vocabularies: colour, size, and the names an automation script is allowed to depend on.

### Messages

Every message is a record, and the topic it travels on is declared beside it and named by its type
(`Topic.edge(Write.class)`). A part refers to a message by the type alone: a `@Subscribe` method's parameter, a
`Sender<Write>`, a job's `run`, a class literal in `@Hears`, a flow's `.then(Open.class, ...)`. There is no topic name to misspell, and a record with no
topic is a compile error wherever it is heard or sent.

**One file per feature, never one file for all of them.** The records a feature's parts say to each other live in
that feature's own `…Messages` file: `FileMessages` holds the disk's jobs and nothing else, and the worked examples
keep theirs in their own package (`LaterMessages`). A new feature gets a new file rather than a section of an existing
one, so adding it touches nothing shared, and taking it out is deleting its files. A message goes with the feature
whose meaning it carries, whoever sends it: a job's request and reply with the job, what the person did to a tab with
the editor's tabs.

**A record crosses as itself.** The processor refuses a payload that is not deeply immutable (T2.4). A list may cross
when what it holds may, and the list itself must not change after it is sent, which no type can show: so a record
that holds one copies it in its constructor, and no sender can get that wrong.

**To follow the messages**, read what the program declared rather than searching for it: `ottermate bus graph` lists
every part, what it hears and what it publishes, and the Inspector draws the same graph from a running application,
lighting each arrow as a message crosses it.

### Flows

**An interaction is a flow**, written in one place: a `@Flows` class's static methods, one per interaction. It says
what starts it (a widget's message, by the widget's address), every step after, where each runs, and what a second
start does to a run still open. `EditorFlows.fronting`, whole:

```java
return Flow.on(Tabs.Selected.class, DOCUMENTS)                           // a tab chosen in the tab bar
        .then(Tabs.Selected.class, Flow.read(View.class, EditorFlows::frontOf))   // which document that is
        .then(Fronted.class, Flow.tell(View.class, EditorFlows::position))        // its caret on the status line
        .then(Fronted.class, Flow.step(State.class, Editor::fronted))             // the editor puts it in front
        .retrigger(Retrigger.RESTART);                                    // a newer choice cuts this one
```

No view hears a widget, and no part holds a `Sender` for what the person did: the processor writes the wiring each
step needs. A step is one of a few kinds: `read` asks the view something only it knows (the text to save), `tell` has
it show something, `step` runs one of the editor's steps, `work` asks a job, `decide` is a pure function, and a wait
(`any`, `none`, `during`) holds the run for the person or the clock. A step that finds nothing (a read of a tab that
is gone) ends the run quietly. The worked examples have a recipe for each kind of interaction: the `interact` one
writes them on the view alone, and the `later` one waits in a flow and decides in `-core`.

The Inspector shows each run of a flow as one interaction, with every message it caused inside it.

### Phases

A phase is a **correctness** constraint rather than a scheduling detail, and having them as a type is what makes the
constraints structural instead of remembered:

| phase | what exists by then |
| --- | --- |
| `CONFIG` | the settings store and the look — values, before there is a `Gui` to apply them to |
| `MODEL` | what the application knows, before there is anything to draw it with |
| `GUI` | the `Gui` and the clock; the theme applied and the zoom range set, before the first widget |
| `TREE` | the widgets: the first phase a part is handed the `Gui`, so anything taking it lands here. Buildable with no window, which is what lets a test build it with no GPU |
| `WINDOW` | the device and the window handle. Main-thread from here on |
| `ATTACH` | anything that needed the handle: chrome controls, the close gate, the driving socket |

Open `distinction-graphs-gui/target/generated-sources/annotations/.../DistinctionGraphsAppWiring.java` after a build to see which part landed where.

### Threading, in one paragraph

The GUI loop runs on the main thread, which owns Vulkan, the window and present, and nothing of this application's
runs there but the view, which is presentation and nothing else (threading.md, T7.4). The editor runs on the
framework's logic lane and the view on the GUI thread, in each frame's widget tick; each handles one message at a
time and owns its state outright, so there is no lock anywhere in the application. The editor's state is changed only
by its declared steps, which the processor reads: a step that touches the disk, waits or reaches outside itself does
not compile. A widget says what it did as a message, which starts a flow in the frame the input arrived, and a key
chord or a menu item is declared with the message it sends, so nothing of the application's runs at the click. Every
read and write of a file is a job on the offload lane, so a slow disk is a slow reply and never a frozen window (the
lanes are named in the framework's `docs/threading.md`).

Two things follow from messages, and both are written where they bite. **One run's steps keep their order, and
runs of different flows keep none**: the editor hears that a document went unsaved a moment after the keystroke, by
the `editing` flow, so whatever must be exact at the moment it is asked reads the view, which knows first (Save and
Close take the tabs' text and state from the view as they ask). **Jobs are in no order at all**: so the restored session asks for one file at a time. The processor
checks every message it can see: a mailbox's payload is deeply immutable, a topic carries one type, and no cycle of
sends can block.

### Spans

`Markdown.spans` is a pure function from text to `Span`s (foreground, background, underline). After each edit
the `colouring` flow asks `MarkText` for them on the offload lane, and the view applies the answer only if the field
still says the text it was computed for. The text is never changed; the field draws the colours and moves each span with its text as you type. A `.txt` file gets none.

### Motion

The widgets animate only when handed a ramp, and without one they cut — so leaving the clock out costs no error,
only a stiffer window. `Motion` makes the ramps from the framework's clock: the tabs slide, folders open, and a cue
rings a tab you asked to open that was already open, or the status line when something was refused.

## The stack

Everything below is installed locally rather than downloaded, so `mvn install` in each of those projects has to have
happened at least once. If the build cannot resolve them, that is why.

No dependency here names a version. The parent pom imports `vexelray-bom`, which fixes the version of every library
in the stack, the ones this project reaches through others included, so the whole stack moves together: to build
against a newer one, change `vexelray-bom.version`. Only the stack's two build plugins (vexelray-build's and the icons
plugin) name a version of their own, because a BOM cannot manage a plugin.

| what | why it is here |
| --- | --- |
| `vexelray-framework-api`, `vexelray-gui-core` | all `-core` builds against: the annotations (the window's, and the runtime's generic ones, `dev.vexelray.runtime.api`, which `-api` brings), and the values (a span, a colour, the settings store) and the bus that are safe from any thread |
| `vexelray-framework-shell`, `-automation`, `-processor` | the application edge, the driving socket, and the processor that checks both modules and writes the wiring (`vexelray-runtime`'s, with the framework's GUI profile) |
| `vexelray-gui-widget` | the widgets: `Tabs`, `TreeView`, `TextField`, `SplitPane`, `StatusBar`, `Cues` |
| `vexelray-gui-krono` | the clock: every transition and cue |
| `vexelray-gui-automation` | driving the running app the way a person does — a debugging instrument |
| `tactroller-atchung` | keyboard and pointer input onto an atchung bus (brings `atchung-core`) |
| `tactroller-clipboard` | the OS clipboard, with no input-subsystem coupling |
| `vexelray-os-*`, `tactroller-*` | picked by an OS-activated profile; exactly one activates |

## Automation

Distinction Graphs can be driven and read from outside, by a script, a macro or an agent, through the framework's two loopback
sockets: **remote control** (the keys, clicks and reads a person has) and **diagnostics** (the flight recorder, the
log, the Inspector). Both are in every build, the release one too, and both start off.

- **Switched on by hand**: the plug in the title bar opens the switches, one per socket, each with a port (blank for
  a free one).
- **Switched on at launch**, for an agent that means to: `--automation=0` (both, on a free port),
  `--automation.control=<port>`, `--automation.diagnostics=<port>`, or `VEXELRAY_AUTOMATION=0` in the environment.
  **The diagnostics socket is all the Inspector needs**: a run that opens it at launch records everything the
  Inspector reads, whatever `-Dprobe` says, so there is nothing else to set.
- **Not there at all**: `--automation.available=none` (or `control`, or `diagnostics`), or
  `VEXELRAY_AUTOMATION_AVAILABLE` in the environment. A socket that is not available cannot be switched on by
  anything, and with neither available the plug is gone.

Whatever turned it on, **the plug's lamps say what each socket is doing**, remote control's (red) left of the plug and
diagnostics' (blue) right:

| Lamp | Means |
| --- | --- |
| none | off, and nothing has connected to it this session |
| ring | open, and nothing has connected yet |
| filled ring | open, and something is connected now |
| ring with a grey dot | open; something was connected and has gone |
| grey dot | off, after something had connected to it this session |

The plug's tooltip and the switches' window say the same in words, with the port and how many are connected.

## Taking a screenshot

Screenshots are `ottermate`'s, and only its: it photographs the running window on the application's own device, so
the picture is right about content as well as chrome. There is no `--capture` flag in this project on purpose.

```
ottermate shot out.png --launch mvn compile exec:exec -Dautomation=0
```

Say what the picture is *of* with options, and `ottermate` sets it first and stops if it cannot. Everything before
`--launch` is ottermate's; everything after it is the application's command line (on Windows, `mvn.cmd`):

```
ottermate --zoom 1.5 --dpi 2 --size 1600x900 shot big.png --launch ...   # pixels
ottermate --size 36emx20em shot smallest.png --launch ...                # the minimum, in em
```

The landmarks in `Landmarks.java` are the names a script uses: `await status.file notes.md` waits for a file to be in
front, and `await path <folder>` for the navigator to be showing one. Work that shows nothing is waited on as the
message that says it is done: `hear Written` before the save, then `await heard Written notes.md` (any topic line of
`ottermate bus graph`). `ottermate help` lists every verb.

## Logging

The framework configures logging for you, before anything else runs, and the defaults follow what kind of run it is:

| Run | Console | File |
| --- | --- | --- |
| a test | warnings | none |
| from your checkout (`mvn exec:exec`) | info | `distinction-graphs-gui/target/logs/distinction-graphs.log`, debug |
| driven by `ottermate` or `-Dautomation` | debug | `…/distinction-graphs.log`, **trace**, with a probe trace beside it |
| a native image | warnings | `~/.distinction-graphs/logs/distinction-graphs.log`, info |

Write to it with a logger, not `System.out` — the jobs do, as `distinction-graphs.files`:

```java
private static final Log LOG = Log.of("distinction-graphs.files");   // sibarum.probe.Log
LOG.warn("could not save {}", path, exception);               // the exception goes last; its stack reaches the file
```

`--log=debug` (or `off`) changes the level for one launch, and `-Dlog.level.distinction-graphs.files=trace` raises one
logger. Levels, settings and the rules for what belongs at which level are in `atchung/docs/logging.md`.

## The three documents

`docs/framework-notes.md` and `docs/TODO.md` start nearly empty and are meant to be filled in as you go. See the note
at the top of the first one — it is the more important of the two. `docs/retrospective.md` is filled in at the end of
each milestone: the pass over the notes that looks for what they have in common, and the one the framework reads
first.
