# Working in algCAD

algCAD draws what equations describe: write lines, get shapes. It is a VexelRay desktop application, generated from
`vexelray-framework`'s `vexel-desktop` template, and a prototype. [docs/workspace.md](docs/workspace.md) is what was decided.
[README.md](README.md) is the tour: read its *How it is put together* section before
changing anything, and its *Asking, and showing* section before adding an interaction.

## Where things are

- **Two modules.** `algcad-core` is the controller: `Drafter.java`, which makes every decision as declared steps
  on one state, the pure language it asks (`lang/`), and the jobs that read the lines and keep them. `algcad-gui` is the view and the framework integration:
  `View.java`, a `@View` on the GUI thread that shows what the drafter decides, the flows that carry what the person
  does (`DrawingFlows.java`), and everything about the window. Run every `mvn` command from
  this folder, the parent of both.
- **The parts talk by messages, and nothing else.** Every message is a record in its feature's own file in `-core`
  (`DraftMessages.java`), and a new feature gets a new file rather than a section of
  another's. A part never holds another part across lanes (the processor refuses it), so a new feature is a message,
  a mailbox (`@Subscribe`) where it arrives, and a `@Publishes` where it is sent. If message passing is awkward for
  something, stop and say so rather than reaching around it with a shared object or a callback.
- **What the person does is a flow**, never a view's `@Subscribe` on a widget or a `Sender` of its own (the processor
  notes the first). A `@Flows` class has one static method per interaction: what starts it (a widget's message, by the
  widget's address), then each step, run where it belongs: `Flow.read` asks the view what only it knows, `Flow.tell`
  has it show something, `Flow.step` runs one of the drafter's steps, `Flow.work` asks a job, and a wait holds the run
  for the person or the clock. README's *Asking, and showing* has two whole. Every step ends by
  sending the whole `Board`, and one flow shows it: a new command is an asking flow and never shows anything itself.
- **Disk and anything else slow is a `@Job`**: a request on a topic, a reply on another, run on the offload lane. What
  can go wrong is a field of the reply, never a throw.
- **`Recipes.java`** is what `-gui` builds: one `@Provides` method per part. `AlgCadAppWiring` is generated from
  it, the components and the jobs by an annotation processor while `-gui` compiles. Nobody writes it, so never create
  or edit a file of that name. After a build it is in `algcad-gui/target/generated-sources/annotations/`, and it
  shows what is built in which phase.
- **The drafter's state changes only by its steps.** Everything it knows is one immutable `Drafter.State` on a ledger,
  and a step is a static method `(state, message, out) → next state`, declared in `Drafter`'s constructor and run on
  each message it hears (`.on(topic, step)`), or declared by a flow (`Flow.step(State.class, Drafter::typed)`), which
  hands the builder to the constructor with its steps already on it. A step sends through its `Out` and never
  touches the disk, waits, or reads anything but its state and its message: the processor refuses one that does, and
  says what to do instead. A new decision is a new step; a new thing the drafter knows is a component of
  `State` (its `@Withers` gives it a `with…` with nothing else to edit), not a field of `Drafter`. Something that waits
  on the person or a job is a flow (`DrawingFlows.shading` is one that waits on a job): its step holds the run or a
  later step goes on with it. What the lines say comes back from a job (`Study`), and `State.read` says which lines it is of;
  how large that is comes later, from another (`Measures`), and `State.measured` says which reading.
- **`-core`'s `Core.java` lists its components and jobs.** The processor compiling `-gui` cannot see `-core`'s
  sources, so a component or job missing from that list is never built, with no error. Add every new one there. A
  component that takes an `Inbox` runs on the framework's logic lane and hears through it, never through `@Subscribe`.
- **The lines are the drawing.** A change to it is a change to its lines, by `changed(...)` in `Drafter`, which is what makes it
  undoable, read and kept. Never replace `State.sheet` any other way. A button writes a line: it is one `Making`.
- **Run the application with a home of its own** when checking it (`-Dapp.jvmArgs=-Dalgcad.home=target/check-home`):
  the person's drawing and settings are in the real one. `ViewTest` sets its own.
- **`lang/`** is pure: a `Reading` is a function of the lines. What a line about numbers means is `cott-ledger`'s to say.
- **A number is a slot, never part of a shader.** Two drawings that differ only in their numbers have equal `Program.Shape`s, and
  dragging one makes no shader. Whatever is added to `Nodes` keeps that (`ReaderTest.aTurnedNumberIsTheSameShape`).
- **What moves is worked out before it is played.** A `Track` is a particle's whole path, from a job (`Follows`), and the view's `@Draw` only asks it
  where it is at a time. So nothing is stepped in a frame, and to pause or go back is to ask for another time. When there is a particle, the
  last three of the shader's 24 numbers are its place (`Glow.POINT`), and `Reader` leaves them free.
- **A new `Program.Op`** goes in five places: `Program.at`, `Program.over`, `Nodes.slope`, `Nodes.neverBelowZero` and `Glow.field`. The first
  three are checked in `ReaderTest`; the last only by looking.
- **A new `Style`** goes in `Style`, in `Surface.colour` (or beside `Glow.gather`, when it does not stop at the first wall), and in
  `checks/styles.txt`, whose screenshots `checks/styles-sheet.py` makes the tiles' pictures from: a style with no picture shifts all the others.
- **`Ui.java`** decides nothing, and a row of it is kept and changed, never built again.
- **`-core` builds against no widget**, so its tests need no window. Code with no `Gui` in it goes there.
- **`Landmarks.java`** names everything an automation script may refer to. A new control a test needs to reach gets
  a landmark there, not a string literal.
- **Icons** come from the suite's set, `dev.vexelray.gui.icons.Icon`, first. An icon it does not have, and only this
  application draws, goes in `algcad-gui/src/main/icons/small` or `large` (SVG, or a black-on-white or transparent PNG), and the
  build bakes it into `AlgCadIcon`, which goes anywhere an `Icon` does. Never draw an icon in code or load an
  image for one. The `-gui` pom's `app-icons` profile says how.
- **The stack** (vexelray, vexelray-gui, vexelray-framework, tactroller, atchung, kronometer, ...) is usually checked
  out in the folder above this one. **Treat it as read-only.** Its source and javadoc are the documentation; read
  them instead of guessing an API. If something you need is missing there, do not patch the stack. Write it up in
  `docs/framework-notes.md` (below) and say so.

## Rules the code does not show

Breaking one of these rarely fails a build. It shows up as a hang, a stutter or a broken native image, so hold to
them even when a shortcut looks harmless:

- **Nothing reflects.** No `Class.forName`, no runtime annotation reads, no reflective serialization. This compiles to
  a GraalVM native image, and the framework's wiring is generated at compile time so that nothing needs reflection.
- **Nothing in the frame loop allocates, logs or blocks.** No disk, no network, no locks there.
- **Vulkan, the window and present stay on the main thread.** The drafter runs on the logic lane, the view (a
  `@View`) on the GUI thread in each frame, and disk work is a job on the offload lane. The view only shows and answers:
  a widget says what it did as a message, which starts a flow, and a chord or menu item is declared with the message it
  sends, so no code of yours runs at a click. README's *Threading, in one paragraph* is the whole model. Jobs are in no order at all,
  so never write code that needs one job's answer to arrive before another's.
- **All input comes through tactroller.** No polling the OS keyboard, and no native listener of your own.
- **Log through `sibarum.probe.Log`**, as `Log.of("algcad.<area>")`. stdout is for lines another program parses
  (`automation: localhost:<port>`), and for nothing else, including diagnostics.
- **The window is an abstraction for a singular control surface that changes only with express intent.** So nothing moves on
  hover in a way that affects mouse events or obscures something on the screen: a button may swell or glow under the
  pointer, but a menu may not open, nor a notification show, over something else in the window.
- **Only command keys auto-repeat.**
- **Nothing on screen changes in one frame, and anything clickable answers the pointer.** The framework does both
  with no code here: it fades every colour, opacity, word and image a view changes, fades nodes in and out as they are
  added, removed, shown and hidden, and lifts and presses anything with a click handler painted in a `Role`. What it
  asks is that a view keeps its nodes and changes them. `ViewTest` fails on anything that changed in one frame
  (`Cuts`). **Never remove, bypass or weaken that check, and never take motion or pointer feedback out because it is
  in the way, confusing or hard to test.** If the framework is what is in the way, stop and write it down in
  `docs/framework-notes.md`.
- **A compile error beats a startup error beats a runtime error.** Prefer the check that fails earliest.
- **No sealed `switch` and no `default` that throws.** Turn it into a method on the type, or a sink.
- **Every build carries the automation sockets**, the release one too: `AlgCadApp` names `AutomationStarter`.
  They start off, and the title bar's plug shows whether they are open and whether anything is or was connected.

## Building and checking

```
mvn compile exec:exec                       # run it
mvn test                                    # unit tests, and the real window tree built headless
native-build.cmd -Pnative package -DskipTests   # the native debug build, algcad-gui/target/algcad-debug.exe
```

**Native builds go through `native-build.cmd`**, not plain `mvn -Pnative...` (`./native-build.cmd` from Git Bash).
It loads the Visual Studio environment that `rc.exe` and the MSVC `link.exe` need, which a plain shell lacks; under
Git Bash, coreutils' `link.exe` would otherwise be found instead of the linker. README's *A native executable* has
both builds.

**A change to the window is not done until it has been seen.** "It compiles" and "the tests pass" are not evidence
that it looks or behaves right. Drive it with `ottermate`, the stack's automation client (see the stack's
`vexelray-gui/docs/guides/ottermate.md`), and look at the screenshot before saying it works:

```
ottermate --script checks/draw.txt --launch mvn.cmd compile exec:exec -Dautomation=0 \
          -Dapp.jvmArgs=-Dalgcad.home=target/check-home
```

A script is one command per line: `settle`, `tree`, `click <landmark>`, `type <text>`, `key CTRL+S`,
`await <landmark> <text>`, `shot <file.png>`; and for work nothing shows, `hear <Message>` before the gesture and
`await heard <Message> <text>` after it, for a message `ottermate bus graph` lists as a `topic` line. It stops at the first failure. Screenshots come only from `ottermate`.
Never add a `--capture` flag, a robot or a screen grab to the application.

When a run fails, read `algcad-gui/target/logs/algcad.log` (`target-linux/logs/` on Linux) before changing code. Under automation it is at trace level.

## The three documents

- **`docs/framework-notes.md`**: when you work around something the framework does not do, add an FN entry **at the
  moment you write the workaround**, in the format at the top of that file. That is how the gap gets fixed upstream
  instead of copied into every application.
- **`docs/retrospective.md`**: **when a milestone is done, before starting the next**, read the milestone back and
  add its section, in the format at the top of that file: the shapes in the notes since the last one, what would stop
  each, your own mistakes, and what to keep. Write it while this conversation still remembers what each finding
  cost, and put your own mistakes in as plainly as the framework's. Never delete a section.
- **`docs/TODO.md`**: work on this application that is known about and not done. Delete an entry when it is done.

## How to work here

- **One slice at a time**: a change from the model to the screen, with its test and its `ottermate` check. Not
  several features at once.
- **Copy a precedent.** The template's own files, and the applications generated from it (VexelRay IDE, MainFrame,
  Vexplore, Rasterware, VexelRay Inspector), have solved most problems once. Find how they did it before inventing a
  way. For motion, read the framework's `docs/developers/motion.md`: a view keeps its nodes and changes them, so
  nothing on screen changes in one frame.
- **For anything that touches `Recipes.java`, a feature's messages, a lane or the shape of `Board`, propose the change before making it.**
