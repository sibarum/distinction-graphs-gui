# Retrospective

What each milestone of **Distinction Graphs** showed when it was read back: the shapes in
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
