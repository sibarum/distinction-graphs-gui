# Retrospective

What each milestone of **Distinction Graphs**, and now **algCAD**, showed when it was read back: the shapes in
[framework-notes.md](framework-notes.md) since the last one, what would stop each, what went wrong in how the work
was done, and what to keep. The notes are written one at a time, as each workaround is written. This file is the pass
over them, and it is where the framework takes its proposals from.

**When.** At the end of every milestone, before the next one starts, and always before a rebuild or an archive. A
milestone with no new findings gets one line saying so. The framework's `docs/developers/retrospective.md` has the
reasons and the full method.

**Never delete a section.** Newest milestone first. A rebuild carries this file over.

## How to write one

    ## Milestone name · 2026-10-22
    
    The count: N findings (FN-a to FN-b), how many of them architectural.
    
    ### The shapes
    | | The promise | What happened | How it looked |
    
    ### What would stop each
    1. One structural change per shape, numbered so a plan can cite it.
    
    ### My own mistakes
    What was trusted, what it turned out to be, and the rule that covers it.
    
    ### What to keep exactly as it is
    What carried the milestone, and why.

## Milestones

## algCAD, *write equations, get shapes* · 2026-12-28

6 findings (FN-16 to FN-21), none of them architectural here. FN-20 and FN-21 are the person's, from using it; FN-21 was fixed upstream in
November. FN-18 was met again in the scripts that type the most. A note on what this was written from: the second day was read back by the one who
did it, and the first (the prototype, New, the gallery) only from its commits and notes.

A new application in the old one's place, in two days. The second went to a review that found five things wrong. All five were real: three
were fixed, measuring became a job of its own, and a plan that could not have worked was corrected before anybody built it.

### The shapes

| | The promise | What happened | How it looked |
| --- | --- | --- | --- |
| **The frame thread never waits** | slow work is a job | a pipeline is made at its first draw (FN-16) | a held frame, only for a shape never seen before |
| **A flow owns what it started** | RESTART cuts the run before it (FN-18) | its ask waits out its five seconds | a warning per keystroke, which teaches everybody not to read warnings |
| **The type says what is meant** | the compiler finds the mistake | two clocks are both a `long` (FN-19) | a window that never settles, and tests that pass |
| **The window says what it is** | what is on screen is so | one without the keyboard hardly says so (FN-20) | typing into the program behind |
| **The part is in the box** | widgets for what every application has | a one-line field cannot wrap (FN-17) | a long equation that scrolls |

### What would stop each

1. **A technique realised off the frame thread**, and shown when it is ready.
2. **A cut run ends everything it was waiting for**, quietly. This is milestone 1's number 1 again, for a fourth reason.
3. **A type for each clock.**
4. **A window that is not in front looks it**, title bar included, and one that opens so flashes its taskbar button.
5. **A one-line field that wraps and grows.**

### The Flow API, a fourth time

Measuring was split from reading with one message, one job and one step. The flow that makes shaders starts on the measuring and not on
the reading, which was one line. Nothing about threads was written, and no other flow was touched.

What it did not say was what comes sooner now. The first reading arrives before the window has settled, and two tests that had leaned on
the wait failed. They were made to wait again, and what they had found was a real fault: a focus the drafter asked for was heard as the
person's, so two quick clicks on two lines sent them from one to the other without end. The tests are as they were, and `Ui` asks.

### My own mistakes

- **Told the person two things about the framework that were not so.** That nothing draws a window without the keyboard differently: the
  ring is at half strength. And, as a finding, that a focus does not say who moved it: `FocusCause` does, and it was this application that
  did not ask. A search that found nothing was taken for there being nothing. Both came out while they were being written down, by reading
  the type. Rule: before saying the framework lacks something, open the type it would be in.
- **The same scripted edit went wrong twice.** An unescaped `|` put a method at the top of `View.java`, later the same day as it had put half a table
  row at the top of the README. Milestone 3 has the rule, *read the diff before believing a run*, and it caught both. It did not stop the
  second. Rule: edit with the editor; a script is for the same change in many places.
- **Leaned on a test that passed by luck.** The volume of a box was right to a part in 200 because of where the grid fell. Moving the search
  moved the grid, and it was out by one in 50. Rule: measure against what is known, for several shapes, before and after.
- **Wrote a bound that said too much.** Two drawings of the gallery "did not end", since what a box may hold is more than what it does. The
  gallery found it; the tests would not have. It is a test now.
- **Turned a number to what it was already.** A new test dragged 3/5 to 3/5 and waited ten seconds for something to change.
- **Made two tests wait when they had found something.** Called it the test's timing, and it was the focus loop above. Rule: a test that
  fails because something came sooner is asked what a quick person would see.
- **Explained a failure before looking at it.** The test of two clicks failed after half the fix, a reason was found and the other half
  written. The reason was true and was not why: the test clicked lines that had not opened yet. Rule: print what happened first, and take each
  half of a fix out to see the test fail.

### What to keep exactly as it is

- **The gallery.** Ten drawings nobody made as tests, and the best test there is: every change to measuring was held against all of them.
- **A picture taken before the fix.** The review expected blank pixels where a root has no value. There were none: the picture drew half a
  ball that is not there.
- **A number is a slot.** It is why a drag could be let go ahead of its measuring: the shape is the same, so only the numbers move.
- **One script for every build.** The same five ran on the JVM and on both native executables, and the pictures differed by a caret.
- **The person using it while it is built.** A drawing they had not been able to be rid of for quite a while went with the first New.

## Redesign R0 and R1, *the rules* and *editing loses nothing* · 2026-12-23

No findings: nothing here met the framework but messages it already had.

### My own mistakes

- **Planned a rule that forgets.** "What cancels in the value is remembered" lets the memory itself cancel to nothing one level up. Proving it before
  drawing it found that, and the rule now holds at every level.
- **A test that laid out what it did not test.** Joining and parting every pair took four minutes, nearly all of it moving cards. With every
  card placed by hand it takes four seconds, and checks where they stand as well.

### What to keep exactly as it is

- **`Graph`'s constructor is where a joined place forgets what was removed.** Every change goes through it, so none can leave a
  memory of a distinction that is gone, or give it to a new one with the same number.

## Milestone 3, *Use one* · 2026-12-23

5 findings (FN-11 to FN-15), three of them written down only now (FN-13 to FN-15). One is architectural (FN-11). FN-1 was
met once more. FN-2 and most of FN-7 were fixed upstream, and FN-2's workaround here is gone.

It was not planned. The person used what milestone 2 had made, clicked a few things to see what they did, and had a
mess. So: careless clicks do no harm, what is given looks different from what is computed, and it all fits a laptop.
Beside it, in a session of its own, the solver learned to follow loops. `Reveal` and `Controls` came with that; both are
tested, and neither is in the window yet.

### The shapes

| | The promise | What happened | How it looked |
| --- | --- | --- | --- |
| **A flow owns what it started** | RESTART cuts the run before it (FN-1) | the glimpse numbers its motions too | the same guard, now in two places |
| **What is slow is a job** | a job answers when it is done (FN-11) | two saves may land the wrong way round | nothing, until the older graph is what was kept |
| **What is on screen can be asked about** | the tree and `Cuts` see the window (FN-15) | they see nodes, not what a picture shows | a value nobody can read but the person |
| **The part is in the box** | widgets for what every application has (FN-12, FN-14) | a safe write and a folding panel, each by hand | code here that says nothing about graphs |
| **The documents are the documentation** | read them instead of guessing (FN-13) | the code moved on, and the page did not | a confident wrong answer |

### What would stop each

1. **A run holds its steps' work** (milestone 1, number 1). Folding wants the same guard for its own reason: it is `MANY`,
   so two runs may move one panel.
2. **Jobs in order for each key.** `Keeping`, `Keep` and `Kept` then go.
3. **A picture that says what it shows**, to the tree and to a test.
4. **A side panel that folds, and one safe write**, beside `Rail` and `AppHome`.
5. **A page that states a limit names the test that holds it.** Then the code cannot change without the page.

### The Flow API, a third time

Five flows were added: the first moves on a new graph, giving a value there, the glimpse of the other way, folding, and
fitting the window. None needed one of the others changed, and showing is still one flow. The hover was the hard one: it
starts, stops and starts again as the pointer crosses cards, and `RESTART` said all of that but FN-1.

### My own mistakes

- **Had the emphasis backwards, and photographed it many times.** Computed cards glowed; given ones, the person's own,
  looked disabled. Every contrast test passed, since each colour was readable. I had checked that the two could be told
  apart, never which of them looked alive. The person saw it at once. Rule: of any two states, say which one should be
  looked at first, then look. `LookTest` now holds a computed card's edge to be quieter than a given card.
- **Believed tests that had run on the old code.** A scripted edit went nowhere, because the tool it needed is not on this
  machine, and the tests passed. Later scripts skipped blocks without a word, or dropped a line. Rule: read the diff
  before believing a run.
- **Told the person a window can be dragged below its minimum.** The page said so and the code did not. Rule: for what the
  framework refuses or allows, the source is the answer and the page is a hint.
- **Offered an exception where the rule already had its answer.** The hover looked forbidden, so I proposed a line to allow
  it. The person saw that `Unclip`'s reasons covered it, and then found the better rule: the window changes only with
  express intent. Rule: ask what a rule protects before asking to be let off it.
- **Did not write findings down when I met them.** FN-13 to FN-15 are from memory, checked against the source afterwards.
  That is the one thing the top of that file asks for.
- **Wrote a check that ran ahead of the application.** `checks/build.txt` clicked before a dialog was there. Rule: `await`
  what the next line needs.

### What to keep exactly as it is

- **Somebody using it, between milestones.** Most of this came from a few minutes of careless clicking and two remarks
  about colour. No test was going to say any of it.
- **What was placed by hand stays there.** Tidying moves everything else. It is why a graph that arranges itself does not
  feel as if it is being taken away.
- **The warnings that say no early.** The layout warning named a row 3 pixels too narrow. The stack check would not start an
  application whose two modules were built from different sources, which is what running without `compile` does.
- **`Strokes`, `Folds` and `Clear` in `-core`.** The digits, the folding rule and the tidying are functions, tested with no
  window. What was left for the window was motion and looks, which is where the pictures were needed.

## Milestone 2, *Build one* · 2026-12-23

3 findings (FN-8 to FN-10), and FN-3 found to have a way round it. One is architectural (FN-8).

### The shapes

| | The promise | What happened | How it looked |
| --- | --- | --- | --- |
| **State in a component, undo in the window** | the logic lane owns what is true (FN-8) | the window owns Ctrl+Z | an application with two pasts, kept in step by counting |
| **A test touches nothing of the person's** | the tree is built headless and whole (FN-3) | whole includes their home folder | nothing at all, until an application keeps something there |

### What would stop each

1. **A ledger that can be undone**, and a window history that knows of it.
2. **A headless tree with a home of its own**, unless a test asks for the real one.

### The Flow API, again

Twelve things a person can now ask of a graph, each a button and most a chord, are one flow of thirteen branches. A
new one is an `Intent.Command`, a step and a line in the flow; forgetting the line is the one mistake left, since a decided
message no branch takes ends the run without a word. The question before a graph is lost is the same flow, held
for the person: `holdForPerson` in the step that asks, `resume` when the answer comes. Starting is a flow too, so the
explorer no longer hears the window open.

What was missing in milestone 1 was not missed here: nothing new had to be split or worked around for latency.

### My own mistakes

- **Put what is new in the nearest gap, and tested that no card covers another.** It passed, and the first picture had
  the joint on top of a card: the test asked about what I had thought of. Placement now counts joints, wires and
  crossings, and the test asks whether what is built can be seen.
- **Let a copy keep its example's description.** "Both sides are given, so both closings follow" over a graph where
  they do not. Words that describe a thing go stale when the thing can change.
- **Waited for "four cards" when four were on their way out.** The test then said the app did not animate, and it did.
  Wait for the thing itself, by its name.

### What to keep exactly as it is

- **`@Withers` and declared steps.** The explorer went from 8 steps to 19 and from 6 things known to 13, and no step
  that existed had to be rewritten for its state's new shape alone.
- **`-D<name>.home`.** One property, and every check has a world of its own. It also let two run side by side.
- **`Settings`, `AppHome` and jobs with failures in the reply.** Saving took thought about order, and no debugging.

## Milestone 1, *See one* · 2026-12-23

7 findings (FN-1 to FN-7), two of them architectural (FN-1, FN-4), both about where a flow's steps run.

### The shapes

| | The promise | What happened | How it looked |
| --- | --- | --- | --- |
| **A flow owns what it started** | RESTART cuts the run before it (FN-1) | the run is cut, its motion is not | two animations moving one card, only when somebody is quick |
| **A flow is one interaction** | a drag, from press to what it changed (FN-4) | one link's lane decides every link's | one gesture written, and shown, as two |
| **A headless tree is the real one** | tests run the application whole (FN-2) | all but its clock | a timeout that advises a longer timeout |
| **Looking changes nothing** | automation observes (FN-3) | what it set is saved | the person's next launch opens at 140% |

### What would stop each

1. **A run holds its steps' work, and cutting it cuts that.** A played motion, a job, a wait: one rule.
2. **A lane for each link, not for each flow.** Then a flow is never split for latency.
3. **`Frames` ticks the clock.** Every played step becomes testable with no code in the test.
4. **An automated run does not write settings.**

### The Flow API, proved

What it was asked to carry, it did, with the two exceptions above. Ten flows are the whole of what the person can do.
They use `decide`, `read`, `tell`, `step`, `work` and `play`, `during`/`until`, several triggers for one flow, families
of addresses, `keyedByAddress`, and three of the retrigger policies between them. The view has no `@Subscribe` and hears no
widget.

The shape worth passing on is **asking and showing**: every command is a short `MANY` flow that ends in a step, every
step sends the whole state on a state topic, and one `RESTART` flow plays the view to it. A new command never thinks
about animation, and a hurried person ends at the last thing they asked. The template could be built this way.

### My own mistakes

- **Read `tick(Dur elapsed)` by its parameter's name** instead of its javadoc, which says "an explicit logical moment".
  Two test runs that waited out every timeout. Rule: a failure that costs a timeout is read about before it is rerun.
- **Said the installed stack was current, and it moved.** `vexelray-runtime` was being committed to while this was
  built, and by the end the application warned that its stack was not the one it was built against. The warning is
  exactly right. A check of versions is true for the moment it was made.
- **Drew a sign on a crossing.** The golden pair's + landed where two wires met and could be read as either's. No test
  would have said so; the first screenshot did.
- **Dimmed the reason.** Picking a closing that did not hold faded the pair that contradicted it, since the value did
  not *rest* on them. True, and useless. What a view is about is wider than what a value depends on.

### What to keep exactly as it is

- **The processor's messages.** The one compile error in the wiring said what was wrong and where to put it. The first
  build of ten flows and their view then compiled as written.
- **`Cuts`.** It watched every test and found nothing to say about the window around the canvas. The canvas moves its own
  children, which `Cuts` leaves out, so there it proves nothing: the pictures did that.
- **`ottermate --launch`.** The whole main path in the real window, launched, driven and stopped, in about 11 seconds.
  That is fast enough to look after every change, so it was.
- **Roles.** The light look was never thought about until it was photographed, and it was right.
