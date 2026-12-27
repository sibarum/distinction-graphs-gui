# Distinction Graphs

Explore distinction graphs: what connects to what, and which values are given and which are computed.

A distinction is a pair of sides that closes two ways, by + and by ×. It has no inputs and no outputs: give any places
that settle it and it says the rest. Graphs of them, with places shared, are the subject of `cott-lean`'s
`Distinctions`, and this application draws them. A bright, filled card is a value you gave, and it is what stands out; one written in dim green on dark glass is
computed, amber is computed but depends on which side of an opened pair is which, and dark glass with nothing on it is open; an arrow is the way each value went. Pick anything to see
only what it rests on, and how it was reached. Every value is exact.

[docs/plan.md](docs/plan.md) is where it is going, [docs/TODO.md](docs/TODO.md) what is next, and
[docs/edge-cases.md](docs/edge-cases.md) the graphs meant to break it.

## Run it

From this folder, the parent of the two modules:

```
mvn compile exec:exec
```

`exec:exec` rather than `exec:java`, so native access can be enabled for Panama FFM. The window comes up where you
last left it, at 1360x860 the first time.

```
mvn compile exec:exec -Dapp.args=120                      # 120 frames and quit
mvn compile exec:exec -Dautomation=0                      # a driving socket on a free port (see Taking a screenshot)
mvn test                                                  # the values, the solver, the explorer, the real tree headless
# the main paths, in the real window: checks/explore.txt and checks/build.txt each say how to run them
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

- **Open an example** on the left. Each shows one thing about distinctions.
- **Pick** a place or a distinction: click it, or Tab to it and press Enter. The rest fades to what it rests on, and the
  right says how it was reached.
- **Give** the picked place a value: type it and press Enter. `3`, `-2/3`, `0.5`, `i`, `3√5/2` and `sqrt(2)` all read.
  Enter with nothing typed, or **Let go**, leaves the place for the graph to say.
- **Exchange sides** when both ways round hold (⇄). When only one fits the rest of the graph, there is nothing to choose.
- **Point at** an amber value, or at the ⇄ it hangs on, and it and everything that goes with it shake loose and snap to the
  other way, and back. Nothing is changed by looking. It may answer the pointer
  for the reasons the framework's `Unclip` may: both values are the card's already, so pointing only chooses which is seen,
  and nothing moves that can be pressed.
- **Drag** a place to move it, and it stays there: as the graph changes, whatever is in the way moves over, but never what
  you placed. **Tidy** lays it all out afresh, what you placed included.

And to build one:

- **New graph** starts one of your own, with one place. Until you do something to it, the canvas offers the first
  moves. **Add a place** puts another in the open graph.
- **Open by +** or **by ×** makes the picked place a closing: a new pair that closes to it that way, and a new place for
  the other closing. Once each way: again changes nothing, says what it is open into, and lights that pair.
- **Close with…**, then pick another place: the two are the sides of a new distinction. The same place again makes the
  sides equal.
- **Join with…**, then pick another place: the two are one. **Part** gives the other one back as it was, the last
  joined first, with what each had been given. A place that is shared and was never joined comes apart into one for each use.
- **Remove** takes away the picked place or distinction, or, with nothing picked, the graph, which it asks about first.
- **Clear loose ends** takes away, in one step, every pair in which nothing has a value or a name you gave it, and every
  such place on its own. A single letter, as in `a` or `b2`, counts as no name.
- **Call it** renames the picked place, or, with nothing picked, the graph.

An example never changes: the first change to what is *in* one makes a copy that is yours. Yours are saved as you go, a
readable file each in `~/.distinction-graphs/graphs`, and the one open last is there next time. Undo goes back through
everything done since a graph was opened.

| Keys | Does |
| --- | --- |
| Escape | pick nothing, or stop picking the other of two |
| Ctrl+E | exchange the sides of the opened pair the pick is about |
| Ctrl+Z / Ctrl+Y | undo / redo, what is being typed first |
| Ctrl+N, Ctrl+P | a new graph; a new place |
| Ctrl+O / Ctrl+Shift+O | open the picked place by + / by × |
| Ctrl+K, Ctrl+J | close it with another; join it with another |
| Ctrl+D | remove what is picked |
| Ctrl+L | clear loose ends |
| Ctrl+= / Ctrl+- / Ctrl+0 | zoom: two steps in, one out, and back |
| Ctrl+1, Ctrl+2 | fold or open the left panel; the right |

Those are the defaults. **Key bindings** in the application's menu lists every command and lets you give each one other
keys. A new command goes in `View`'s constructor, under an id that stays the same once it has shipped.

What it does not do: a value that needs two different roots at once (`√2 + √3`) is left open and said to be beyond this
reading, never rounded. And a loop is followed with one unknown, so what needs two at once (`x + y = x × y`)
is left open too.

## How it is put together

Two modules, and parts that never hold each other: **components** (logic, on the framework's logic lane), **views**
(presentation, on the GUI thread in each frame), **jobs** (slow work on the offload lane), and **recipes** (a part built
once). They talk by messages, and what the person does is a **flow**. Read these in this order.

**`distinction-graphs-core`, the controller.** It builds against no widget, so its tests need no window.

| File | What belongs in it |
| --- | --- |
| `graph/Value.java` | an exact value, `(a + b√d)/c`. |
| `graph/Graph.java`, `Place.java`, `Distinction.java`, `Op.java` | the graph: places, and the distinctions that name them. Two distinctions are connected exactly when they name one place. |
| `graph/Build.java`, `graph/Spots.java`, `graph/Clear.java` | **changing a graph**: open, close, join, part, remove, each a function from one graph to the next; and where what is new goes, and what makes way for it. |
| `graph/Solver.java` | **what a graph says**: closing, completing and opening until nothing more follows, trying both ways round for each opened pair. A pure function, giving a `Solution`: each value with its reason (`Finding`), the choices, the clashes. |
| `graph/Loops.java`, `graph/Ratio.java` | **what no single move reaches**: one open place is carried round as an unknown, and where it comes home says what it is, or that nothing fits. |
| `graph/Reveal.java` | **what a paradox is missing**: where two values meet at one place, the distinction between them, drawn and completed, until every closing holds. Not shown in the window yet. |
| `graph/Controls.java` | **what a graph leaves to turn**: the places that can be moved, what follows each, and how each one steps. Found by asking the solver. Not shown in the window yet. |
| `world/` | **a prototype, not in the window**: a character on a lattice of distinctions, and the parts to define others with. [docs/lattice.md](docs/lattice.md) says what they are. |
| `Board.java`, `Explain.java` | what the view shows, and the questions it asks of it: how a place stands, which way a wire goes, what the pick rests on, and the words for it. |
| `Explorer.java` | **the controller**: what is open, given, exchanged and picked, as declared steps on one immutable state. Every step ends by sending the whole `Board`. |
| `BoardMessages.java` | the messages: what a flow asks of the explorer, and the layout job's request and reply. |
| `EditMessages.java`, `Joining.java` | what the person asks of the graph itself, and a thing half done to two places. |
| `Sheet.java`, `GraphFile.java` | a graph with its name, and the same as text: the file it is kept in. |
| `KeepMessages.java`, `ReadGraphs.java`, `WriteGraphs.java` | keeping the person's own between runs. Jobs have no order, so one write is out at a time. |
| `Arrange.java` | the job that lays a graph out. |
| `Examples.java` | the graphs on the left. |
| `Core.java` | the list of this module's component and jobs. A new one goes on it, or nothing builds it. |

**`distinction-graphs-gui`, the view and the framework integration.**

| File | What belongs in it |
| --- | --- |
| `ExplorerFlows.java` | **the interactions**, one flow each. Start here. |
| `Canvas.java` | the graph drawn: cards and joints as nodes, the wires as one picture under them, and the one motion that moves them together. |
| `Tube.java`, `-core`'s `Strokes.java` | a computed value, written by a beam in strokes; and what the strokes of each character are. Only what a value can be written with has any. |
| `Side.java`, `-core`'s `Folds.java` | a side panel that folds to a strip, by its button or because the window has no room for both; and which are open when. |
| `CanvasMessages.java` | what is done to the canvas (tapped, dragged, dropped), addressed as a widget's messages are, so that flows start on them. |
| `Ui.java`, `View.java` | the window around the canvas, and the `@View` the flows' steps call. |
| `Recipes.java` | what this module builds. `DistinctionGraphsAppWiring` is generated from it. |
| `Intent.java` | what a key chord asks. |
| `Look.java`, `Type.java`, `Motion.java`, `Landmarks.java` | the vocabularies: colour, size, tempo, and the names a script may depend on. |

### Asking, and showing

Every interaction is a flow, and they come in two halves. **Asking** starts on what the person did and ends in one of
the explorer's steps:

```java
return Flow.on(TextField.Submitted.class, VALUE)                                  // Enter in the value field
        .then(TextField.Submitted.class, Flow.decide(ExplorerFlows::give))        // what that asks
        .then(Give.class, Flow.step(State.class, Explorer::give))                 // the explorer decides
        .retrigger(Retrigger.MANY);                                               // no press is lost to the next
```

**Showing** is one flow, whatever was asked: it starts on the `Board` the step sent, and plays the view to it.

```java
return Flow.on(Board.class)
        .then(Board.class, Flow.play(View.class, ExplorerFlows::show))
        .retrigger(Retrigger.RESTART);                                            // a newer board cuts the glide
```

So the view has no `@Subscribe` and hears no widget, a new command never thinks about animation, and pressing faster
than things glide ends at the last thing pressed. Dragging is a flow on the view alone (`during` the moves, `until` the
drop), so a card is under the pointer in the frame it moved; the explorer hears once, at the drop.

### Undo

The explorer keeps every past, as whole graphs, and nothing else could undo rightly. But Ctrl+Z is the window's, and a
field that has the keyboard hears it before any chord of the application's. So each change also has an entry in the
window's own history (`View.remember`), which holds nothing and, undone, asks the explorer. Typing and graph changes are
then one past, in the order they were made.

### Threading, in one paragraph

The GUI loop runs on the main thread, which owns Vulkan, the window and present. The explorer runs on the framework's
logic lane and the view on the GUI thread, in each frame; each handles one message at a time and owns its state
outright, so there is no lock anywhere here. The explorer's state is changed only by its declared steps, which the
processor reads: one that waits or reaches outside itself does not compile. The layout is a job on the offload lane.
Jobs are in no order, so a layout names the example it was for, and one that comes back late is dropped.

### Motion

The framework fades every colour and word that changes. Positions are the canvas's: a card that slid by itself would
leave its wires behind, since they are a picture. So everything drawn has numbers it is at and numbers it is going to,
and one played motion takes them all across together, from wherever the last one had got to.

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
| `vexelray-gui-widget` | the widgets: `Button`, `TextField`, `StatusBar`, `Cues` |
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
ottermate --size 53emx30em shot smallest.png --launch ...                # the minimum, in em
```

The landmarks in `Landmarks.java` are the names a script uses: `click place.golden-0` picks a place, and
`await picked.steps <text>` waits for how it was reached. Work that shows nothing is waited on as the
message that says it is done: `hear Dropped` before a drag, then `await heard Dropped golden-2` (any topic line of
`ottermate bus graph`). `ottermate help` lists every verb.

## Logging

The framework configures logging for you, before anything else runs, and the defaults follow what kind of run it is:

| Run | Console | File |
| --- | --- | --- |
| a test | warnings | none |
| from your checkout (`mvn exec:exec`) | info | `distinction-graphs-gui/target/logs/distinction-graphs.log`, debug |
| driven by `ottermate` or `-Dautomation` | debug | `…/distinction-graphs.log`, **trace**, with a probe trace beside it |
| a native image | warnings | `~/.distinction-graphs/logs/distinction-graphs.log`, info |

Write to it with a logger, not `System.out`:

```java
private static final Log LOG = Log.of("distinction-graphs.canvas");   // sibarum.probe.Log
LOG.warn("could not draw {}", place, exception);               // the exception goes last; its stack reaches the file
```

`--log=debug` (or `off`) changes the level for one launch, and `-Dlog.level.distinction-graphs.canvas=trace` raises one
logger. Levels, settings and the rules for what belongs at which level are in `atchung/docs/logging.md`.

## The three documents

`docs/framework-notes.md` is what the framework lacked and `docs/TODO.md` what this application does. See the note
at the top of the first one — it is the more important of the two. `docs/retrospective.md` is filled in at the end of
each milestone: the pass over the notes that looks for what they have in common, and the one the framework reads
first.

## Licence

The code is under the Apache License 2.0 ([LICENSE](LICENSE)), and the documentation under CC BY 4.0
([LICENSE-docs](LICENSE-docs)). [NOTICE](NOTICE) says who holds it.
