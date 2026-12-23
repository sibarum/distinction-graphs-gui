# TODO

Work on **Distinction Graphs** that is known about and not done, most wanted first. What belongs to the framework is in
[framework-notes.md](framework-notes.md); where this is all going is in [plan.md](plan.md).

Keep an entry short enough that it does not need editing, and delete it when it is done rather than ticking it.

## P1: next (milestone 2, *Build one*)

- [ ] Open a place: from a picked place, add a distinction whose sides are two new places and whose closing is it.
- [ ] Close two places: pick two, and add the distinction they are the sides of.
- [ ] Join two places into one (drop a card on another), and part them again.
- [ ] Name a place, delete a place or a distinction.
- [ ] Undo and redo, over the explorer's steps.
- [ ] Save, open and remember the last graph. Decide the file form with `cott-ledger` and the Lean in mind.

## P2: then

- [ ] Mark what relied on a closing that does not hold, not only the closing.
- [ ] Examples with a loop (a place that is a side of what it closes to) and with a value beyond this reading.
- [ ] Play a reading move by move, from the round each `Finding` records.
- [ ] Pan and zoom the canvas on its own; the window's zoom is all there is.
- [ ] Fold part of a graph into one card.
- [ ] Say in the picture why a wire has no arrow (it only had to agree), rather than only in the key.
- [ ] Two different roots at once: a value with several roots, or a clearer way to say it is beyond this reading.

## P3: before it is shipped

- [ ] A native build, checked with `checks/explore.txt` against `distinction-graphs-debug.exe`. The version stays
      `0-SNAPSHOT` until then.
- [ ] Its own icon, in place of the framework's "new app" mark.
- [ ] `THIRD-PARTY-NOTICES.txt` (`vexelray-dist/notices/notices.py`, from the executable) and an installer.
- [ ] The look: the palette is still the template's anchors, with the gold for "either way" added.
- [ ] The status line keeps the last thing said until something else is; it should go when it is stale.
