# algCAD

Write equations, get shapes. Each line on the left is an equation, and what they describe is drawn in the middle as you type.
The buttons on the right write lines too, so everything on screen can be read, changed and undone as text.

![algCAD with the hollow ball: its lines on the left, one of them with a slider for each number, and the shape in the middle](docs/gallery/hollow-ball.png)

```
g(x, y, z): sin x cos y + sin y cos z + sin z cos x
k = 26/5
a: x² + y² + z² ≤ 1 ∩ -7/25 ≤ g(k x, k y, k z) ≤ 7/25
r + 3/5 = 1
b: x² + y² ≤ r²
s = a ∖ b
volume(s)
```

This is a prototype of the first artboard of its wireframes; [docs/workspace.md](docs/workspace.md) says what was decided, and
[docs/TODO.md](docs/TODO.md) what is not done. It took the place of *Distinction Graphs*, which is under the tag
`distinction-graphs-final`.

## Gallery

Each picture is the application's own window, and all that is drawn is the lines on its left. They are in
[docs/gallery](docs/gallery), one text file for each drawing. To open one, put it in a home of its own as `drawing.txt`, so that your
own drawing is left alone:

```
mkdir -p algcad-gui/target/look && cp docs/gallery/trefoil.txt algcad-gui/target/look/drawing.txt
mvn compile exec:exec -Dapp.jvmArgs=-Dalgcad.home=target/look
```

### Electron clouds

A wave function is one line, and the cloud is where it is strong enough: `abs(f(x, y, z)) ≥ 20`. Drag that number and the cloud
swells or shrinks. Walls are see-through here, so what is usually hidden inside can be seen.

**Hydrogen 4d (z²)** · [lines](docs/gallery/orbital-4d.txt). Two lobes and a ring, as in every chemistry book, and inside them a
smaller copy of the same thing. The wave changes sign 12 Bohr radii out, and the copy is what lies within. The walls hold about
half of the electron.

![Two glowing lobes, one above and one below a ring, with a smaller set of lobes and ring inside](docs/gallery/orbital-4d.png)

**Hydrogen 4f (xyz)** · [lines](docs/gallery/orbital-4f.txt). Eight lobes toward the corners of a cube, from `x y z` and a fading
`exp`. The wave is zero on all three planes between them. This too is about half of the electron.

![Eight egg-shaped lobes at the corners of a cube](docs/gallery/orbital-4f.png)

**Benzene** · [lines](docs/gallery/benzene.txt). Six carbon atoms in a ring, 1.39 Å apart, each with one p orbital, added up. They run
together into two rings, above and below the atoms: the lowest of the molecule's π orbitals, in the simplest model of it.

![Two six-lobed rings, one floating above the other](docs/gallery/benzene.png)

### Tessarines

A tessarine is `a + b i + c j + d k` with `i² = -1`, `j² = 1` and `k = i j`, and the order of multiplying does not matter. Each is
really two complex numbers side by side, `p = (a + c) + (b + d) i` and `m = (a - c) + (b - d) i`, and multiplying multiplies each on
its own. Four numbers are one too many to draw. So, but for the Mandelbrot set, these take the tessarines of length one, which are a
sphere in four dimensions, and flatten it into space as a map flattens the globe (stereographic projection).

**Where tessarines cannot divide** · [lines](docs/gallery/hopf-link.txt). Some tessarines that are not zero still cannot be divided by:
those with `p = 0` or `m = 0`. Among those of length one, each kind is a circle, and **the two circles are linked**. The tubes
are the tessarines that come close to it. Drag `1/8` up toward `1` and they swell until they meet, on a torus. If one shape should
stand for the tessarines, we suggest this one: the link is a famous one (Hopf's), but we have not found it drawn as this.

![Two linked glowing tubes](docs/gallery/hopf-link.png)

**The powers of one tessarine** · [lines](docs/gallery/trefoil.txt). Take the tessarine with `p = e³ⁱ` and `m = e²ⁱ`, and raise it to every
power, fractions too. The path goes round one way three times while it goes round the other way twice, and closes as a trefoil knot.
Its equation is only `p² = m³`.

![A trefoil knot seen from above](docs/gallery/trefoil.png)

**The 25 fifth roots of one** · [lines](docs/gallery/roots-of-one.txt), [joined](docs/gallery/roots-joined.txt). One has five fifth roots
among the complex numbers. Among the tessarines it has 25, five choices for `p` times five for `m`, and they lie in a grid on a torus.
Those far from the middle look larger only because of the flattening. Make the `2` a little more than `4` and the beads join into a net with
25 holes.

| `≤ 2` | `≤ 22/5` |
| --- | --- |
| ![Separate beads arranged round a torus](docs/gallery/roots-of-one.png) | ![The beads grown together into a net with holes](docs/gallery/roots-joined.png) |

**The tessarine Mandelbrot set** · [lines](docs/gallery/mandelbrot.txt). `z² + c`, repeated, with tessarines for `z` and `c`, five
steps in, where `c = x + y i + z j`. It is two Mandelbrot sets, each stretched into a long bar, where the bars cross. The
picture looks along one bar, so its outline is the usual set standing on end. Those who study it call this slice the
*Arrowheadbrot* ([Vallières and Rochon](https://arxiv.org/abs/2107.04016)).

![An arrowhead shape whose outline is the early Mandelbrot set](docs/gallery/mandelbrot.png)

**A Klein bottle** · [lines](docs/gallery/klein-bottle.txt). Where `p² m` has no real part. This surface has one side only, and passes
through itself. It is one of a family of soap-film surfaces that Blaine Lawson found in the four-dimensional sphere in 1970.

![A see-through surface of two bulbs that passes through itself](docs/gallery/klein-bottle.png)

## Run it

From this folder, the parent of the two modules:

```
mvn compile exec:exec
```

`exec:exec` rather than `exec:java`, so native access can be enabled for Panama FFM. The window comes up where you
last left it, at 1440x900 the first time.

```
mvn compile exec:exec -Dapp.args=120                      # 120 frames and quit
mvn compile exec:exec -Dautomation=0                      # a driving socket on a free port (see Taking a screenshot)
mvn test                                                  # the language, the volumes, the real tree headless
# the main paths, in the real window: checks/draw.txt and checks/touch.txt say how to run them
```

## A native executable

Two builds, made with GraalVM native-image (a GraalVM JDK as `JAVA_HOME`, and Visual Studio with the "Desktop
development with C++" workload):

```
native-build.cmd -Pnative-release package -DskipTests   # algcad-gui/target/algcad.exe        what ships: no console
native-build.cmd -Pnative package -DskipTests           # algcad-gui/target/algcad-debug.exe  a console: prints the automation port line
```

Both carry the automation sockets, off until asked for ([Automation](#automation)), so ottermate can drive either.

On Linux there is one build, with no console subsystem or icon step to choose, and plain `mvn`:

```
mvn -Pnative-linux package -DskipTests                  # algcad-gui/target-linux/algcad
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
`algcad-gui/src/main/resources/META-INF/native-image/sibarum.algcad/algcad/reachability-metadata.json`. An
entry naming a library belongs in that library's jar; write it up in `docs/framework-notes.md` instead.

## The icon

`algcad-gui/src/main/rc/algcad.ico` is the application's mark, and it is one file read three ways: the window and its
taskbar button wear it (`@VexelApp(icon = AlgCad.ICON)`; the pom puts it on the class path), and so does the
title bar the framework draws; the `.exe` links it (`src/main/rc/algcad.rc`), and so Explorer, a shortcut and a
pinned button show it too. It is a glowing ball in bands, open at the top, and its
source is `algcad.svg` beside it.

A second window — a viewer, a settings window — wears the window mark, on the taskbar and in its title bar, with
nothing to write: declare it in a recipe with `windows.named(...)`, and the framework builds its tree and claims it
wearing `shell.windowMark()`. That is `algcad-window.ico`, found by its name beside the mark: a band of the
application's colour over its glyph, so a second window reads as its own and is still told apart from the main one.
While nothing of the application is on screen (a hidden window, or a background run's icon in the notification area)
it wears `algcad-background.ico`, the mark dimmed in a dashed rim. Both have their drawings beside them, and the pom
puts both on the class path. When the mark changes, change them too.

To change it, edit the 64x64 SVG and render it at every size Windows asks for, 16 to 256 px, into that `.ico` —
`vex-suite-common`'s `tools/Ico.java` does exactly this, from each size's own rasterisation rather than shrinking the
largest. Replace the file, and the window and the executable change together. An `.ico` or `.png` that is missing is
a compile error; one that does not decode costs the window its mark, logged, and nothing else.

Run from `mvn exec:exec`, the process is `java.exe`, so the window and its taskbar button wear the mark but Windows
groups the button with other Java programs, and pinning it pins Java. The native executable has neither problem.

## Using it

| Line | Says |
| --- | --- |
| `a: x² + y² ≤ r²` | a shape: where that is so. `≤` and `≥` can be chained. With no name, `x² + y² ≤ 1` is one too |
| `s = a ∖ b` | a shape made of others: `∪` join, `∩` overlap, `∖` cut. `∩` goes first |
| `blend(a, b, 1/4)`, `move(a, 1/2, 0, 0)`, `turn(a, x, 1/8)`, `scale(a, 3/4)` | a soft join; and a shape moved, turned (in whole turns), sized |
| `g(x, y): sin x cos y` | a function. There are `sin cos exp abs sqrt` and `√`. Where a root has no value, an inequality with it is not so |
| `f = x² + y²` | a field: a number at every point. `a: f ≤ 1` is its wall. One no shape uses is not seen, and can still be felt |
| `q.x = (1, 0, 0), q.x' = (0, 1, 0), at t = 0` | a particle: where it starts, and how fast it goes then |
| `q.x'' = -∇f(q.x) + …` | what changes that: here the slope of `f` where it is. `-1/10 q.x' + …` is drag. A page has one particle so far |
| `r + 3/5 = 1` | about numbers. `cott-ledger` reads these, and says beneath what follows: `r = 2/5` |
| `volume(s)`, `r^2` | a question |
| `# a note` | nothing. The first one is the drawing's name |

- **What is drawn** is every shape no other shape uses.
- **A line that cannot be read** says why beneath it. The others go on, and the last picture stays while a shape is half typed.
- **Drag a number**: the line you are on has a slider for each number in it.
- **Turn the picture** by dragging it, and use the wheel to go nearer. **Fit** goes back.
- **Drag the bar beside a panel** to make it wider or narrower. The picture always keeps a quarter of the width. The next run opens with
  them as they were.
- **Display**, the right panel's second tab, shows the drawing another way: **Glow**, where nothing hides what is behind it; **Solid**; **Contours**, a
  line at each height; **Outline**; **Slopes**, coloured by the way the surface faces; **Depth**, by distance; and **Steps**, how hard each ray
  worked. It changes nothing in the drawing, so it is not undone. It is for every drawing, and the next run opens with it.
- **Combine** takes the last two shapes drawn, and **Transform** the one on your line, or else the last. Each writes a line.
- **`…`** in a field or a particle's rule is what the other lines about it come to, so each `+ …` line adds its part. A line without it gives
  all of it, and then there can be no other.
- **Play** is there when a page has a particle. Its whole path, a minute of it, is worked out first, so the time can be dragged anywhere; and a
  number turned while it plays gives another path from the same moment.
- **Signs**: type `\grad` ∇, `...` …, `\in` ∈, `\R` ℝ, `\cap` ∩, `\cup` ∪, `\cut` ∖, `\sqrt` √, `<=` ≤, `>=` ≥, `^2` ², `^3` ³.

- **Add a line** puts one under the last, and the **bin** at the end of a line takes that line away.
- **Drag a line by its number** to put it somewhere else: the others make room as it goes. The order changes nothing about what a name
  means, but the first note is the drawing's name, and **Combine** takes the last two shapes.
- **New** begins another drawing. While that one is empty, **Bring back** returns to the one before, as Undo does.
- **File**, in the title bar, has **New**, **Open…**, **Save** and **Save as…**. A file is the drawing's lines as text, so those in
  `docs/gallery` open too. Save asks where the first time, and again in the next run. Opening is one step to undo, and each drawing is
  saved in its own file. Where the picture is seen from is not saved.

The drawing is kept as you go, as its own text, in `~/.algcad/drawing.txt`. The one before it is in `previous.txt` beside it, so it can
be brought back in a later run too. There is only the one: the next **New** writes over it, unless what it puts away is empty.

| Keys | Does |
| --- | --- |
| Enter | a new line |
| Up / Down | the line above or below |
| Alt+Up / Alt+Down | move the line up or down |
| Ctrl+D | remove the line |
| Ctrl+N / Ctrl+O | new / open |
| Ctrl+S / Ctrl+Shift+S | save / save as |
| Ctrl+Z / Ctrl+Y | undo / redo: typing on one line, or one drag of a number or a line, is one step |
| Ctrl+F | fit |
| Ctrl+Space | play / pause |
| Ctrl+= / Ctrl+- / Ctrl+0 | zoom the window |

Limits: a shape is looked for within 6 of the middle. A power is a whole number up to 12. The volume is measured, to two digits.

## How it is put together

Two modules, and parts that never hold each other: a **component** (logic, on the framework's logic lane), a **view** (on the GUI
thread in each frame), **jobs** (slow work on the offload lane), and **recipes** (a part built once). They talk by messages, and what
the person does is a **flow**. Read these in this order.

**`algcad-core`, the controller.** It builds against no widget, so its tests need no window.

| File | What belongs in it |
| --- | --- |
| `lang/Reader.java` | **what the lines say**: it sorts them, reads each, and gives a `Reading`: notes, what is drawn, and its program. |
| `lang/Lexer.java`, `lang/Parser.java` | a line's tokens; and those as a value or a shape. |
| `lang/Numbers.java` | the only place that talks to `cott-ledger`. |
| `lang/Nodes.java`, `lang/Program.java` | **a shape as a distance**, worked out in steps. An inequality is divided by its own slope. A number typed is a slot in a table, so turning it leaves the `Shape` equal, and an equal `Shape` needs no new shader. |
| `lang/Extent.java` | where a shape is, by what its distance can be over whole boxes (`Program.over`), so that a small sharp one is not missed; and its volume, by asking many points. |
| `lang/Turnable.java`, `lang/Signs.java` | a number that can be turned; what is typed for a sign. |
| `lang/Motion.java`, `lang/Track.java`, `lang/Open.java` | a particle's start and what pulls it; where it is at every moment, worked out ahead; and the `…` in a line. |
| `Drafter.java` | **the controller**: the lines, which one the person is on, and the past, as declared steps on one immutable state. |
| `Board.java`, `DraftMessages.java`, `FileMessages.java`, `MotionMessages.java`, `PanelMessages.java`, `DisplayMessages.java` | what the view shows; what is asked of the drafter and the jobs. |
| `Making.java` | what each button writes. |
| `Style.java` | the ways to show a drawing, in the order of their tiles. |
| `Study.java`, `Measures.java`, `Follows.java`, `Recalls.java`, `Keeps.java`, `Fetches.java`, `Writes.java`, `Widths.java`, `Styles.java` | the jobs: reading the lines, measuring what they say, following what moves, reading and writing what is kept, and the files the person chooses, and keeping how wide the panels are and which style was chosen. |
| `Core.java` | the list of this module's component and jobs. A new one goes on it, or nothing builds it. |

**`algcad-gui`, the view and the framework integration.**

| File | What belongs in it |
| --- | --- |
| `DrawingFlows.java` | **the interactions**, one flow each. Start here. `PanelFlows.java` and `DisplayFlows.java` have those that change nothing in the drawing. |
| `march/Glow.java` | **the shader**: a ray goes all the way through and gathers light near each wall. Only the distance changes, and the style. |
| `march/Surface.java` | the other styles: a ray stops at the first wall, and each colours that its own way. |
| `march/GlowTechnique.java`, `march/Shades.java` | that shader on the graphics card; and the job that makes it. |
| `Tiles.java`, `Sheet.java` | the styles' tiles, and their pictures, which are one PNG. `checks/styles-sheet.py` makes it from screenshots. |
| `Ui.java`, `View.java` | the window, and the `@View` the flows' steps call. The view alone knows where the eye is, and what time it is on the page (`Play.java`). |
| `Recipes.java` | what this module builds. `AlgCadAppWiring` is generated from it. |
| `Intent.java`, `LineMessages.java` | what a chord asks; what is done to the list of lines. |
| `Look.java`, `Landmarks.java` | colours; the names a script may depend on. |

### Asking, and showing

**Asking** starts on what the person did and ends in one of the drafter's steps:

```java
return Flow.on(TextField.Submitted.class, LINES)                                  // Enter in a line
        .then(TextField.Submitted.class, Flow.decide(DrawingFlows::after))        // what that asks
        .then(After.class, Flow.step(State.class, Drafter::after))                // the drafter decides
        .retrigger(Retrigger.MANY);                                               // no press is lost to the next
```

**Showing** is one flow, whatever was asked: it starts on the `Board` every step sends. A second one starts each time
what is drawn has been measured, and has a shader made when that has another `Shape`. The last picture stays until it is ready.

A field's or a slider's change is a *state*: only its latest is sure to be heard, and a newer one cuts the run before it. So the view
counts what was typed, the board says which it has heard, and the view never writes a field it is behind on.

### Undo

The drafter keeps the past, as whole lists of lines. Ctrl+Z is the window's, so each change also has an entry in the window's history
(`View.remember`), which holds nothing and, undone, asks the drafter.

### Threading, in one paragraph

The GUI loop runs on the main thread, which owns Vulkan, the window and present. The drafter runs on the logic lane and the view on
the GUI thread; each handles one message at a time and owns its state outright, so there is no lock here. Reading, the shader's
code and the disk are jobs on the offload lane. Jobs are in no order, so one reading, one measuring and one write are out at a time.
Measuring takes far longer than reading, so a reading is shown at once and its volumes and extent follow: a dragged number waits for neither.

### Motion

The framework fades every colour and word that changes. The picture's eye glides in the view's `@Draw`, which only sets numbers.

## The stack

Everything below is installed locally rather than downloaded, so `mvn install` in each of those projects has to have
happened at least once. If the build cannot resolve them, that is why.

No dependency here names a version. The parent pom imports `vexelray-bom`, which fixes the version of every library
in the stack, the ones this project reaches through others included, so the whole stack moves together: to build
against a newer one, change `vexelray-bom.version`. Only the stack's two build plugins (vexelray-build's and the icons
plugin) name a version of their own, because a BOM cannot manage a plugin.

| what | why it is here |
| --- | --- |
| `cott-ledger` | reads the lines about numbers |
| `vexelray-framework-api`, `vexelray-gui-core` | all `-core` builds against: the annotations (the window's, and the runtime's generic ones, `dev.vexelray.runtime.api`, which `-api` brings), and the values (a span, a colour, the settings store) and the bus that are safe from any thread |
| `vexelray-framework-shell`, `-automation`, `-processor` | the application edge, the driving socket, and the processor that checks both modules and writes the wiring (`vexelray-runtime`'s, with the framework's GUI profile) |
| `vexelray-gui-widget` | the widgets: `Button`, `TextField`, `StatusBar`, `Cues` |
| `vexelray-gui-krono` | the clock: every transition and cue |
| `vexelray-gui-automation` | driving the running app the way a person does — a debugging instrument |
| `tactroller-atchung` | keyboard and pointer input onto an atchung bus (brings `atchung-core`) |
| `tactroller-clipboard` | the OS clipboard, with no input-subsystem coupling |
| `vexelray-os-*`, `tactroller-*` | picked by an OS-activated profile; exactly one activates |

## Automation

algCAD can be driven and read from outside, by a script, a macro or an agent, through the framework's two loopback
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
ottermate --size 74emx34em shot smallest.png --launch ...                # the minimum, in em
```

The landmarks in `Landmarks.java` are the names a script uses: `click line.5` goes to the fifth line, and
`await note.5 <text>` waits for what is said beneath it. Work that shows nothing is waited on as the
message that says it is done: `hear Studied` before typing, then `await heard Studied` (any topic line of
`ottermate bus graph`). `ottermate help` lists every verb.

## Logging

The framework configures logging for you, before anything else runs, and the defaults follow what kind of run it is:

| Run | Console | File |
| --- | --- | --- |
| a test | warnings | none |
| from your checkout (`mvn exec:exec`) | info | `algcad-gui/target/logs/algcad.log`, debug |
| driven by `ottermate` or `-Dautomation` | debug | `…/algcad.log`, **trace**, with a probe trace beside it |
| a native image | warnings | `~/.algcad/logs/algcad.log`, info |

Write to it with a logger, not `System.out`:

```java
private static final Log LOG = Log.of("algcad.march");   // sibarum.probe.Log
LOG.warn("could not draw {}", shape, exception);               // the exception goes last; its stack reaches the file
```

`--log=debug` (or `off`) changes the level for one launch, and `-Dlog.level.algcad.march=trace` raises one
logger. Levels, settings and the rules for what belongs at which level are in `atchung/docs/logging.md`.

## The three documents

`docs/framework-notes.md` is what the framework lacked and `docs/TODO.md` what this application does. See the note
at the top of the first one — it is the more important of the two. `docs/retrospective.md` is filled in at the end of
each milestone: the pass over the notes that looks for what they have in common, and the one the framework reads
first.

## Licence

The code is under the Apache License 2.0 ([LICENSE](LICENSE)), and the documentation under CC BY 4.0
([LICENSE-docs](LICENSE-docs)). [NOTICE](NOTICE) says who holds it.
