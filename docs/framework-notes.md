# Framework notes

Findings about VexelRay, vexelray-gui, Kronometer, tactroller and atchung that came out of building
**Distinction Graphs** — things the framework does not have, does not document, or does in a way that cost time to
discover.

**Why this file exists.** An application built on a framework is the only place its gaps are visible, and they
are visible exactly once: at the moment they are worked around. A workaround with no note beside it becomes a
piece of application code nobody can tell from a design decision, and the framework never hears about it. So
the rule is to write the note *when the workaround is written*, not in a retrospective, and to write down what
was measured rather than what was assumed.

**Before writing a workaround, ask whether it is a component.** If the answer is "every project on this
framework will write these same four calls" — that is a finding, and the fix belongs upstream. Say so here
with that framing, so the [retrospective](retrospective.md) at the end of the milestone has a candidate rather than a
complaint.

## How to write one

    ## FN-1 · One line saying what is missing 🔬
    
    What was wanted, what the framework offers instead, and what was done about it.
    Then: what it costs, and what the framework could do about it.

The markers are a filter, not decoration:

| | |
| --- | --- |
| 🔬 | a framework gap — something upstream could fix |
| 💡 | an idea, not yet a finding |
| 📋 | carried over: needs re-verifying against a newer build before it is repeated |

## Findings

All of these are on one list with everything else the framework owes, in the order to do them: `vexelray-framework`'s
`docs/TODO.md`, *Found by Distinction Graphs*. A new one goes there too.


## FN-1 · A run cut by RESTART leaves its motion playing 🔬

One flow shows every change: `Flow.on(Board.class).then(Board.class, Flow.play(View.class, ...)).retrigger(RESTART)`.
A newer board should cut the glide to the one before. It cuts the run, but `Plays.play` starts the motion in a shred of
its own (`Time.spork`) and keeps no hold on it, so the old motion goes on moving the same cards the new one is moving.
This was read in the source and guarded against before it could be seen.

The canvas counts the motions it gives and has all but the newest do nothing (`Canvas.newest`). It costs a counter and
a check in each frame of each motion, and every application that plays under `RESTART` needs it, or has a
fight between two animations that shows only when somebody is quick.

Upstream: cancel the shred when its run is cut (`Superseded` is already the word for it). Until then `Flow.play`'s
javadoc should say that a cut run's motion plays to its end.

## FN-2 · A headless frame does not tick the clock, so a played step never settles 🔬

`Frames.step` runs `VexelApplication.frame`, which lays the tree out but never ticks `KronoGui`. `Flow.play` runs on
that clock, so in a test the motion never starts, the run waits out its default bound of 5 s, and the warning says to
give it a longer `within(...)`, which would not help. Four of eight tests failed here with nothing wrong in the code.

The test ticks the clock itself (`ViewTest.rolling`). That had its own trap: `KronoGui.tick(Dur elapsed)` takes the
moment to go to, not a step, so ticking by 16 each frame stops at 16 ms.

**Fixed upstream 2026-12-23**: `VexelApplication.frame` ticks the clock to now, and `ViewTest` no longer does. Left: call
that parameter `moment`.

## FN-3 · A size or a zoom set by `ottermate` becomes the person's own 🔬

`ottermate --zoom 1.4 --launch ...` left `window.main.zoom=1.4` and the window's new size in the application's settings,
so the next ordinary launch opened that way. An agent checking the smallest window changes what the person sees
tomorrow, and nothing says so. Here the settings folder was deleted by hand afterwards.

There is a way round it: `-D<name>.home=<folder>` moves everything the application keeps (`AppHome.of`), and the scripts in
`checks/` and `ViewTest` use it. The ottermate guide and the template's own test should too: the template's headless
tree reads the person's real settings, and an application that keeps anything there would write to it from a test.

Upstream: a background run, or a view set over the automation socket, reads the settings and does not write them.

## FN-4 · A drag that is followed and then kept is two flows 🔬

A drag is one interaction, and `during(...).until(...)` writes it as one run. The drop should then tell the explorer, as
that run's next link. But a flow with any `step` in it is coordinated on the logic lane, so every *move* would arrive a
frame late for the sake of the last link. So `dragging` ends at the drop, and `dropping` starts on it.

It costs a second flow and a comment, and the Inspector shows one gesture as two interactions.

Upstream: coordinate each link where its step runs, or let a `during` whose step is a `tell` stay on the view whatever
follows it.

## FN-5 · What the person does on a canvas has to be said by hand 🔬

The calculator's FN-11 says a node's own event cannot start a flow. It can be made to: a record of the application's
own that implements `Addressed` starts one, is matched by a family (`main.place.*`), and works with `keyedByAddress` and
`heardAtTrigger`, exactly as a widget's does. That is worth documenting: it was found by reading the processor's profile.

What is left is the gesture itself. `NodeEvent.DRAG` and `CLICK` both report a press that wandered, so every canvas writes
the same code to tell a tap from a drag, turn the pointer into a place, and keep it on the canvas (`Canvas.heard`, some
30 lines).

Upstream: a `Draggable` in `vexelray-gui-widget` that wraps a node and publishes `Tapped`, `Moved` and `Dropped`.

## FN-6 · Wires between nodes, a third time 💡

Cruncher, the Inspector and now this draw wires between nodes. The framework slides a node that layout moved, but wires
are a picture and stay behind, so each has to take over its children's motion (`childMotion(false)`), carry its own
positions, and trim, bow and arrow the lines. That is most of `Canvas`.

Upstream: a graph pane that owns nodes, ports and wires, and moves them together. Three applications are enough to
design it from.

## FN-7 · What the template leaves to every application 🔬

- **No licence.** It wrote no `LICENSE`, `LICENSE-docs` or `NOTICE`; they were copied from Cruncher. **Fixed upstream
  2026-12-23**: it writes all three, and `--holder` says whose they are.
- **The window calls itself by its module.** The title bar shows the pom's `<name>`, which is generated as
  `distinction-graphs-gui`, though the generator was given `--title "Distinction Graphs"`. Set by hand, as in Vexplore.
  **Fixed upstream 2026-12-23**: the `-gui` pom is named by the title.
- **An editor to remove.** Its files had to go first, 34 of them with their tests. `--modules` chooses what to add; no way was found to ask for an
  empty window with one component, one flow and one test.

## FN-8 · Undo of what a component holds has two owners 🔬

The state is the explorer's, so its past is too. But Ctrl+Z belongs to the window's `History`, and a focused field claims it
above any `GLOBAL` chord, so a component that keeps its own past is never asked while a field has the keyboard, which
here is nearly always.

`View.remember` puts an entry in the window's history for each change, which sends "undo" to the explorer when undone. To
do that from a state topic, where several changes may arrive as one, the board carries a count of changes made and an
era that changes when the past is forgotten. Some 40 lines, and easy to get subtly wrong: an entry too many is an undo
that does nothing.

Upstream: a ledger that keeps its past (`b.undoable(step)`), announced to the window's history by the framework. It knows
each commit already. Every application with a document in a component needs this.

## FN-9 · The way out that an automation error names does not work 🔬

With a question open, a click on the main window answers `answer that first (window Remove this graph?)`. That command
answers `no window 'Remove this graph?'`: the name is `Remove-this-graph?`, which only `windows` says.

Upstream: name the window in the message as `window` takes it (`Windows.java`, `blockedBy`), or have `window` take either.

## FN-10 · A flow has one address for each trigger 💡

`Flow.on(Button.Pressed.class, UNDO, REDO)` is refused: one address, or a family. Naming the two `history.undo` and
`history.redo` and starting on `main.history.*` is better anyway, and the same idea (`main.do.*`) made one flow of every
command. The message said what was wrong; it could add "or a family, `main.history.*`".

## FN-11 · Jobs run in no order, so saves are queued by hand 🔬

Two writes of one graph, asked one after the other, may finish the other way round and keep the older. `Explorer` lets one
write out at a time and holds the newest behind it (`Keeping`, `Keep`, `Kept`). It costs a state, two messages and
tests of their own, for something every application that saves as it goes needs.

Upstream: a job declared in order for each key of its request, here the file.

## FN-12 · Every application writes its own safe file write 🔬

Write beside, then swap, so that a crash leaves the old file or the new one. `WriteGraphs` does it here, the template's
`TextFile` does it for the editor, and `Settings` does it inside the runtime where nobody can call it.

Upstream: one helper beside `AppHome`, used by all three.

## FN-13 · `scrolling.md` says nothing keeps a window above its minimum, and something does 🔬

Its §2 says "Nothing stops it": `Gui.minSize` is a floor for the layout only, so a window can be dragged below it.
`Gui` now hands that minimum to the window as its own (`metrics.minWidthPx()`, beside the title bar's), so it cannot.
The page was believed, and a plan was drawn up around it. Written down late, at the end of milestone 3.

What the page should say instead: the minimum is in em, so it grows with zoom. At 64 em and three steps in it was wider
than a laptop's screen, and the whole window scrolled. Here the minimum is 53 em and zoom stops two steps in.

Upstream: correct the page, and warn when the minimum, at this zoom, is larger than the screen.

## FN-14 · A side panel that folds is written by hand 🔬

`Rail` puts a panel away, but it is for choosing between tools, and `SplitPane` does not fold. So `Side` keeps what is
in the panel at its width while the panel narrows (or its words wrap again on the way), keeps the button where the
pointer is, draws the inside at nothing for a moment before hiding it, and `Folds` says which panel gives way when there
is room for one. Every application with a list and an inspector wants the same. Written down late, as FN-13.

Upstream: the panel as a widget, and the rule for want of room with it.

## FN-15 · Nothing can see what is in a picture 🔬

A computed value is drawn (`Tube`, a `Sketch`), so no text node holds it. `Cuts` cannot say whether it changed in one
frame, and `ottermate tree` shows the card's name and not what the tube reads. `Canvas.reads()` and `written()` exist
so that `ViewTest` can ask. FN-6 had the same trouble with wires. Written down late, as FN-13.

Upstream: let a picture say in words what it shows, for the tree and for a test.

---

From here on, found by **algCAD**, which took Distinction Graphs' place on 2026-12-27.

## FN-16 · A technique's pipeline is made on the frame thread 🔬

algCAD makes a shader whenever what is typed is another shape. Its SPIR-V is made in a job, but `TechniqueView` has `realize` called at
the first draw, and there the graphics driver compiles. Measured on this machine: 197 ms for the first, then 12 to 38 ms for each new
shape, and 0 to 3 ms for one the driver has seen before. Nothing was done about it: Vulkan stays on the main thread here.

Upstream: let a view's techniques be realised off the frame thread, and show the view when they are ready.

## FN-17 · A one-line field cannot wrap 🔬

`TextField.wordWrap` does nothing unless the field is `multiline`, and then Enter is a newline and the field does not grow to fit. An
equation is one line that may be long. The left panel was made wide enough for the first drawing, and a longer line scrolls.

Upstream: a one-line field that wraps and grows, with Enter still submitting.

## FN-18 · A run cut by RESTART warns five seconds later 🔬

`TextField.Changed` and `Slider.Changed` are states, so a flow on one must be `RESTART`. After fast typing or a drag the log has a
warning per change or so: *waited PT5S at ask#1, the tick's default bound, and it ran out*. Nothing is lost. The likely cause is that a
cut run's ask is left waiting; that was not isolated.

It hides a real trap, though. A `read` step that answers null, because the change was the program's own, has by then cut the run of the
person's change before it. So `View.typed` says the last change again until the board has heard it.

Upstream: end a cut run's ask quietly, and say in `Flow.read`'s javadoc that a change ignored still cuts.

## FN-19 · `Frame.presentNanos` looks like `System.nanoTime` 🔬

A glide begun at `System.nanoTime()` and measured against `presentNanos` never ended, and the window drew for ever. The right one is
`monoNanos`. The javadoc says so, but nothing fails: the headless tests passed, and only `ottermate`'s `settle` showed it.

Upstream: give the `@View` the frame's own time where it begins a motion, or a type for each clock.

## FN-20 · A window that opens without the keyboard looks as if it had it 🔬

Seen by the person, more than once: the window opens, looks focused, and what is typed goes to the window behind it. The cause was read
in the source on 2026-12-28 and **not reproduced**.

The window is hidden until its first frame, which was 3 seconds after the start in that day's log. Then `Win32Window.show()` calls
`ShowWindow(SW_SHOW)` and does not look at what came of it. Windows does not give the foreground to a window whose person has clicked or
typed elsewhere since the launch (`background-runs.md` says so of agents' runs). The window knows it has no
keyboard and says so faintly: the focus ring is drawn at half strength (`TreeRenderer.recordRing`), and the caret does not blink. The title
bar looks the same, and a person who has not seen the full ring has nothing to compare the half one with.

To reproduce: launch, and click another window before this one shows. Launched and left alone, it should have the keyboard.

Upstream, in this order: draw the title bar quieter while the window is not in front, as other programs do; after `show()`, ask whether it is,
and flash its taskbar button if not; show the window sooner. Not: force it to the front. Windows refuses that to protect what the person is
typing.

## FN-21 · One click on a close button closed two windows: fixed, and still in older builds 📋

Seen by the person, before today. Every VexelRay process hears every click on the desktop and asks whose it is. The front window closed
before the one behind had asked, which then found itself uncovered, with the pointer over its own close button. tactroller's
`acceptButton` tells it in full: fixed in `408cb23` (2026-11-13) and `b12cfe8` (2026-11-25).

It is the window *behind* that has to have the fix, so an application built before those still does it, whatever is in front. If two built
since do it, this is open again.

## FN-22 · Key bindings, opened after more than 16 button presses, stopped the application: fixed 📋

Seen by the person, in the published `v0-snapshot`: the window opened and the application was gone. The log: `mailbox for topic
'Button.Pressed' is full at capacity 16 ... The mailbox has never been drained, in the 264.7 s since it was subscribed`.

`KeyBindings.declare` (`-shell`, line 80) hears `Button.PRESSED` with no address and looks for its Cancel button inside the handler. So
the window is sent every press in the application, and it takes none until it first opens: they are staged for a tick that is not run. The first
one hands them all to a mailbox of 16, which is the kind that fails rather than drops. `KeymapWindow` (`vexelray-gui-keymap`, line 77) is written the
same way.

To reproduce: press *Fit* 30 times, then open *Key bindings…*. With 10 it opens. Any application on the framework with more than
16 presses in it should do it.

Fixed upstream on 2026-12-29, in both: the mailbox is filtered to its own window's presses, `Set.of(g.name())`, which `Button.PRESSED` is keyed
by. Naming Cancel's address would not do: the editor already answers to it, and a second mailbox on one address is refused.
`KeyBindingsTest` holds the first.

Then for every message, on 2026-12-30 (vexelray-gui `d70e9d33`): a plain mailbox on a widget's topic is its own window's, and a closed window hears
no events, so nothing waits for one that may never open. What is sent to its own widgets still arrives. An answer that has to be heard whether or
not a window is still open is the main window's to hear.

## FN-23 · A split's minimum does not hold when the window narrows, and a percent minimum is nothing 🔬

The picture is between two panels that can be dragged wider, so two `SplitPane`s, one in the other. `minFirst` and `minSecond`
only stop a drag. Made narrower, the window took all of it from the picture, since a panel's size is fixed and the picture grows
into what is left. Vexplore has the same as its own FN-2. `Sides` hears the sizes, gives both panels a percent when they have too much, and gives
their own sizes back when there is room.

Two smaller things came with it. A minimum in `percent` is resolved with a basis of 0, so it is no minimum, and nothing says so:
a test found it. `Length.vw` works, because the split passes its own size as the viewport. And a `Resized` says nothing before the first
drag, so whether a panel was dragged is told by comparing `sizeDp()` with what it was.

Upstream: hold the minimums at layout, the sized pane giving way down to its own, and resolve a percent against the split.

## FN-24 · A widget whose node has left still answers to its name 🔬

A line taken away and undone more than about 150 ms later stopped the application: `two mailboxes answer to 'main.line.3'`. `Keyed` gives a key
its old node back while that is still leaving, and builds another once it has gone. The old `TextField` was not closed, so its name was
taken. `Keyed` says nothing when a node has gone, so `Ui.show` finds out by `NodeLayout.ABSENT` before each `reconcile`, and closes the field.

Upstream: `Keyed` tells who built a node when it has gone for good, or a widget's address ends with its node.

## FN-25 · A list of fields cannot be reordered by the stack's own parts 🔬

A line is dragged by its number to another place. `Deck.reorderable()` is the part for that, and was read in the source and not used, because a
line is a field: the deck makes each card focusable, so Tab would stop twice for each line; after a drop it gives the keyboard to the card and
not to the field in it; Alt+Up and Alt+Down are heard by a focused card only; and it scrolls by itself, so what stands under the last line
(**Add a line**) would have to leave the list. MainFrame's FN-16 is the same from the other side.

So `Ui.carry` hears `NodeEvent.DRAG` on the number and works out the place itself (`Ui.slot`), and `Keyed` slides the rows. Two things it had to
find out. `NodeLayout.rect` is where a row is drawn, so a place worked out from it chases the rows that are sliding out of the way: it goes by their
heights. And a press on a node that takes no keyboard takes it from the one that had it, so it is given back by hand. It costs some 60 lines, and
the line does not come away in the hand as a card does.

Upstream: a deck whose cards are not themselves focusable, that takes a handle, says which node in a card gets the keyboard, and can go in a scroller
of the application's. Or the place alone, worked out for any `Keyed` column.

## FN-26 · The stack writes a PNG and reads none 🔬

The styles' tiles are pictures that ship with the application. `Feed.still` takes pixels, and nothing on an application's class path makes them of
a file: `Png` (`vexelray-fields-sdg-format`) and `PngWriter` (`-gui-core`) only write, `ArtPair` reads its own format, and `vexelray-codec-image`
is a dependency made for files the person opens. The JDK's `ImageIO` brings AWT into the native image. So `Sheet` reads the one kind of PNG its
file is, in some 60 lines, and `SheetTest` holds it to what `ImageIO` says. MainFrame draws its wordmark in code for want of the same.

Upstream: a `Picture.read(anchor, name)` beside `ArtPair.read`, or the icons plugin baking a folder of pictures as it does icons.

## FN-27 · A job's answer inside a flow is not heard by `ottermate` 🔬

`bus graph` lists `Shaded` as a topic, so `hear Shaded` is taken, and `await heard Shaded` then waits its 30 s for nothing, though the job
answered and the next step ran: seen three times on 2026-12-30. The project's own `CLAUDE.md` says to wait for a job this way. Why was not looked into. The
view now names the picture for the style it is drawn in (`await picture drawn as Solid`), which a screen reader can use too.

Upstream: have a flow's answers heard by a recorder, or refuse to `hear` a topic that only flows answer on.

## FN-28 · A button cannot be a picture 🔬

A tile is a picture with a word under it, chosen among several. `Button` has words, `IconButton` a glyph, and neither takes a node, so `Tiles`
makes one of a column: the click, Enter and Space, the focus, the cursor and the colour under the pointer, each by hand, which is what `Button`'s own
javadoc says every application gets wrong.

Upstream: `Button.content(Node)`, or `IconButton.tile` with an image.
