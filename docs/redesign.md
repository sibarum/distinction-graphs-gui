# Redesign: values erase, residues remember

Agreed 2026-12-23. **R0 and R1 are done; R2 is next.** [plan.md](plan.md) points here until it is all built.

**The behaviour.** In a value, `x - x` erases: it is `0`, and an ordinary number. Beside the value stands a **residue**, which
remembers what was erased: the `x`, and how many zeros were multiplied into it. So the graph reads as ordinary arithmetic,
and nothing done in it is lost.

**What it is for.** Today a card shows what a place *is*. After this it also shows what the place *remembers*, and the person can
use that to come back.

## One case, start to finish

`7` and `7`, the second completed away: `7 - 7`. Then times `3`. Then divided by `7 - 7` again.

| step | today | after |
| --- | --- | --- |
| `7 - 7` | `0` | `0`, and it remembers `7` on one zero |
| `× 3` | `0` | `0`, remembering `21` on one zero |
| `÷ (7 - 7)` | open: `0/0` | still open as a value, and it remembers `3` |

On the canvas:

```
 ┌─────────┐      ┌─────────┐      ┌─────────┐
 │    0    │      │    0    │      │  open   │
 │  ○ 7    │      │  ○ 21   │      │  was 3  │
 └─────────┘      └─────────┘      └─────────┘
```

One ring for each zero multiplied in: `○ 7` is one, `○○ 21` is two. It is told apart by shape and word, as principle 4 asks. A
place with nothing to remember looks exactly as it does now.

## The four rules

1. **A residue never changes a value.** `Solver` stays as it is, and what it says stays what `cott-lean` proves. Residues are
   worked out afterwards from the route each value came by, which `Finding` already records.
2. **An erasing happens where amounts cancel**, at the + that makes them, and not later. What cancelled goes up one level, with one zero
   more: `7 - 7` leaves `7` on one zero, and `7` less `7` on one zero each leaves `7` on two. Amounts *below* zero only cancel.
3. **Two routes to one place may remember different things, and that is not a clash.** Only values clash. The card shows the route
   that was taken, and the panel can show the others.
4. **What a residue suggests is offered and not claimed.** `0 × y = 0` fits every `y`. If the residues say `y` was `3`, the card says *was
   3*, in its own style, and the person may give it that value. It is never shown as computed.

## What changes, and what does not

| | Today | After |
| --- | --- | --- |
| `Value`, `Solver`, `Loops` | exact values with reasons | **unchanged** |
| A place | a value, or open | a value or open, and a residue, often empty |
| `Reveal`, `Controls` | built, not in the window | in the window |
| Join, then part | both places end up given 3 | the 3 goes back where it came from |
| Folding part of a graph | not there | a card that keeps the whole graph inside it |
| A sum that does not hold | marked | shows how much is owed, and at which door |
| `Board`, the file form | values only | one more part each |

## Milestones

Each is built one slice at a time, from the model to the screen, with its test and its `ottermate` check. Sizes compare them with
each other, and are not days.

### R0. Settle the rules · *done* · in `cott-lean`

`Memory.lean` has fractions, with zeros above or below, under + and × together. What it settled:

- A residue never changes a value (`close_value`, `mul_value`). Any closing can be undone from one side (`close_undo`), and so can any
  product with something remembered (`mul_undo`).
- **With no zeros below, a closing never leaves nothing** (`close_ne_nothing`). That needs cancelling to go up at every level and not
  only from the value, which is why rule 2 changed. With a typed `0` counting as one zero, nothing is then ever forgotten.
- **An unordered pair** `{7, -7}` keeps `7` or `-7`, by which side is first (`erase_other_way`). Its × closing, `-49`, says exactly as much
  (`pair_remembers`). *Completing* `7 - 7` has no such doubt: the closing is one thing and the side another.
- **Below zero nothing may go up.** Otherwise `(5/0 + 3) - 5/0` would come back as `8` (`past_a_pole`). So `5/0 - 5/0` does forget
  (`below_forgets`), and that is a limit.
- **There and back by +** gives the value back and, when `0` was passed on the way, a mark of it (`plus_and_back`).
- Grouping changes what is remembered and not the value (`grouping_matters`), as rule 3 says.

### R1. Editing loses nothing · *done*

- A joined place remembers what it took in, where that was named, and what each was given. Parting gives back the last one joined.
- Joined and parted is the same graph again, for every pair of places in 40 random graphs, and so is any row of joins parted in turn.
- A value given, or let go, while two places are one stays with the one, and the other comes back open.
- It is kept in the file, which then begins `distinction-graph 2`. One with nothing joined is still written as `1`.

### R2. Remember · large · the heart of it

- `graph/Residue.java`: `Mem` in `Memory.lean`: amounts by number of zeros, with `close` and ×.
- `graph/Memory.java`: a pure function from a `Graph` and its `Solution` to a residue for each place, by the four rules.
- `Board` gains `kept`, the residue at each place. `Explain` gains the words for it.
- The card's second line, and *What was erased* in the panel on the right, with where each part came from.
- Three examples: *Erased* (`7 - 7`), *And five* (`(x - x) + 5`), *Two zeros* (`(x - x)(y - y)` beside `2xy - 2xy`: the same value,
  different memories).

**Tests:** every example and a few thousand random graphs give the same `Solution` as before; residues of whole numbers agree with
what `Erasing.lean` proves; adding and then completing gives back the side's value, and its
residue too unless something cancelled on the way.

**Done when** the three examples are read rightly by someone who has not been told what the rings mean.

### R3. Come back · medium

- **Below zero.** `5 / (7 - 7)` has no value, and remembers `5/7` under one zero, drawn with the ring below the amount. Times
  `7 - 7`, it is `5` again.
- **Zeros over zeros** suggest what was there (*was 3*), with one command to give it.
- An example, *There and back*.

**Done when** a person can take a value to `0`, go on, and bring it back with nothing typed twice.

### R4. A paradox shows what it is missing · medium

- What `Reveal` draws appears in the window, dashed, unlike anything the person drew. The amount owed stands beside the closing.
- The person chooses the door it is put at, and can keep it, which makes it part of the graph.
- `2 + 2 = 5 = 3 + 3`: move the middle, and the gap stays.

**Done when** no example or edge case in [edge-cases.md](edge-cases.md) ends at "does not hold" with nothing more to say.

### R5. Fold · large · takes in milestone 4, *See a large one*

- Pan and zoom first: a fold needs room.
- Fold what is picked into one card that shows its open places. **The card keeps the graph inside it.** A residue alone cannot
  bring a graph back: `3 + 5` and `4 + 4` are both `8` and erase nothing.
- *Clear loose ends* offers to fold rather than remove.

**Done when** folding and unfolding gives the same graph, down to where each card stood.

### R6. Turn it, and watch · large · takes in milestone 5, *Watch it happen*

- Each graph shows the controls it asks for (`Controls`): a switch, a slider, a dial.
- Play a reading move by move, with erased amounts dropping into the second line as they go.
- Debts passing round a loop, a round at a time, with the count of rounds kept (`Debts` and `DebtGraph` in `cott-ledger`).
- Ask for a guess before each play. A finished picture explained nothing.

### Later

A `^` node; one file form with `cott-ledger` and the Lean (milestone 6); shipping (milestone 7).

**Order:** R0 and R1, then R2, then R3 and R4 either way round, then R5, then R6. R2 is the one to stop and look at: if the second line on a
card does not make a graph plainer, the rest should change.

## Decisions, taken as suggested

1. **What does a typed `0` remember?** Nothing, and then `7 × 0` really forgets the 7. Or it counts as one zero, `1 - 1`, and then nothing in the
   application ever forgets, but adding `0` leaves a mark. *Suggested:* one zero, checked on the examples in R2 for clutter.
2. **Does `5 - 3` remember the 3?** `Residue.lean` can keep it. *Suggested:* no, only where the value becomes `0`. Otherwise nearly
   every card has a second line, and complex numbers have no "smaller side" to keep.
3. **What does a pair `{7, -7}` show?** *Suggested:* `±7` in amber, as other values that depend on which side is which.
4. **May a residue be thrown away?** *Suggested:* yes, by one command, *Forget*, which can be undone like any other.

## Known limits

- **Dividing by something with several parts** (`5 + 7○` below) has no short answer: it goes on for ever. The value is shown, and
  the residue is said to be beyond this reading.
- **Zeros below that cancel are forgotten**: `5/0 - 5/0` keeps nothing.
- **Opened pairs and loops start with an empty residue.** What the root of a residue would be is not worked out.
- **Residues are not saved.** They are worked out from the graph, like values. Only folds and what a joined place remembers go in
  the file, as `distinction-graph 2`, which still reads `1`.

## Risks

| Risk | Watch for | Then |
| --- | --- | --- |
| Clutter | most cards have a second line | show it only on the pick, and a ring alone elsewhere |
| The residue taken for the value | someone reads `0 ○ 7` as 7 | smaller, below, never in the value's style |
| `Board` grows too large to follow | R2 | one record for a place's whole state, in place of more maps |
| Two sessions in one checkout | changes nobody here made | one session at a time in this folder, or a worktree each |

## What this asks leave for

`CLAUDE.md` wants these agreed before they are made: `kept` on `Board` (R2); messages for *Give what it was*, *Forget*, *Keep what is
missing*, *Fold* and *Unfold* (R3 to R5); and the second file form (R1, R5). No new lane, and nothing in `Recipes` before R6.
