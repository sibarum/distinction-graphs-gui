# Development plan

**What it is for.** To see a distinction graph: its structure, what connects to what, and which values are given and
which are computed. Everything below is judged by whether it makes that plainer.

**What it draws.** `cott-lean`'s `Distinctions`: a distinction is a relation between a pair of sides and what they close
to by + and by ×. Three moves make places known: *close* (both sides, so the closing), *complete* (a closing and a
side, so the other side), *open* (both closings, so the pair, but not which side is which).

## Principles

1. **Nothing is an input or an output.** Which places are given decides which way each distinction is read, and the
   picture turns round when that changes. The application must never imply a direction the relation does not have.
2. **Exact, or open.** A value is exact, or the graph says it is open or beyond this reading. Nothing is rounded.
3. **Every computed value can say why.** Where it came from is part of the answer, never worked out afterwards.
4. **Told apart without colour.** Given, computed, either way, open and "does not hold" differ by fill and by word too.
5. **What the person does is a flow, and one flow shows.** This application is the proof of the Flow API; where it does
   not carry something, that is a [framework note](framework-notes.md), not a workaround kept quiet.

## Milestones

**Next is the redesign**, in which values erase and residues remember: [redesign.md](redesign.md) has its milestones, R0 to R6. Milestones 4
and 5 below are done as part of it (R5 and R6).

**1. See one.** *Done.* Examples, exact solving with reasons, the canvas, giving and letting go, exchanging sides,
picking to see what a value rests on, dragging, laying out.

**2. Build one.** *Done.* Open a place into a pair, close two places, join two into
one and part them, name, remove, undo. Kept as they change, and there next time.

**3. Use one.** *Done.* Careless clicks do no harm: it tidies itself, and loose ends go in one step. Given stands out from
computed. The panels fold, and it fits a laptop. The solver follows loops.

**4. See a large one.** Pan and zoom the canvas, fold a part of a graph into one card (a perspective: only its open
places show), find a place by name. A layout that keeps wires from crossing.

**5. Watch it happen.** Play a reading move by move, a value travelling along its wire, forwards and back. This is
where the round of each move, which the solver already records, becomes visible.

**6. Bring real ones in.** Read graphs from `cott-ledger` or from what the Lean checks, so what is drawn is what was
proved. First settle a file form both can write.

**7. Ship it.** A native image, its own icon, an installer, third-party notices, and the version leaves `0-SNAPSHOT`.

## Questions this should help answer

They are `cott-lean`'s (`Distinctions/docs/hypotheses.md`), and each is a reason for a view:

- Does a contradiction reach only what relied on it? Mark everything resting on a closing that does not hold.
- What survives an exchange of sides? Already shown: gold is what does not.
- What does a loop, a place closing onto itself, do? The solver follows one now (`x + x = x` is 0), and *The liar* is an example of one.
