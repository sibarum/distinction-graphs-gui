# TODO

Work on **Distinction Graphs** that is known about and not done, most wanted first. What belongs to the framework is in
[framework-notes.md](framework-notes.md); where this is all going is in [plan.md](plan.md).

Keep an entry short enough that it does not need editing, and delete it when it is done rather than ticking it.

## P1: next (milestone 4, *See a large one*)

- [ ] Pan and zoom the canvas on its own; the window's zoom is all there is, and some 15 places fill it.
- [ ] Fold part of a graph into one card, showing only its open places (a perspective).
- [ ] Past some 16 places the canvas is full: wires cross whatever `Clear` does, and it moves much for little. Room comes first.
- [ ] Agree the file form with `cott-ledger` and the Lean, before many graphs are kept in this one (`GraphFile`).

## P2: then

- [ ] Drop a card on another to join them, once it cannot happen by accident.
- [ ] Say in the middle of the canvas that another place is wanted, not only at the right and in the status line.
- [ ] Export a graph and import one; a second window of it. Today a file is copied into the `graphs` folder by hand.
- [ ] A graph with nothing kept of its past: undo starts afresh when it is opened again.
- [ ] `Spots` and `Clear` are worked out in the explorer's step: 0.2 s at 46 places, `Clear` capped, `Spots` growing. A job, if graphs get larger.
- [ ] Values can grow without limit along a chain of products, and are worked out in the explorer's step. Say so past a size.

- [ ] Mark what relied on a closing that does not hold, not only the closing.
- [ ] Give each graph the controls it asks for (`Controls`): a switch, a slider, a dial. Then a floor of values to stand on.
- [ ] Show what `Reveal` draws in the window, told apart from what the person drew, and let them choose the door.
- [ ] Follow a loop with two unknowns (`x + y = x × y`), and one that needs a cube root.
- [ ] Examples with a loop (a place that is a side of what it closes to) and with a value beyond this reading.
- [ ] Remember which side panels the person folded, from one run to the next.
- [ ] The canvas's own zoom and pan: at the smallest window the cards nearly touch.
- [ ] Type a value on the card itself, rather than in the panel.
- [ ] Play a reading move by move, from the round each `Finding` records.
- [ ] Say in the picture why a wire has no arrow (it only had to agree), rather than only in the key.
- [ ] Two different roots at once: a value with several roots, or a clearer way to say it is beyond this reading.

## P3: before it is shipped

- [ ] A native build, checked with `checks/explore.txt` against `distinction-graphs-debug.exe`. The version stays
      `0-SNAPSHOT` until then.
- [ ] Its own icon, in place of the framework's "new app" mark.
- [ ] `THIRD-PARTY-NOTICES.txt` (`vexelray-dist/notices/notices.py`, from the executable) and an installer.
- [ ] The look: the palette is still the template's anchors, with the gold for "either way" added.
- [ ] The status line keeps the last thing said until something else is; it should go when it is stale.
