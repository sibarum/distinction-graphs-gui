# Edge cases

Graphs meant to break the reading. The aim: every one can still be worked with. A paradox gets a **code** that says what
shape it is, and undoing the graph undoes the code.

**A paradox is an undrawn distinction.** Where two different values meet at one place, the first is a side of a distinction
that closes to the second, and completing it says what is missing: `2 + 2 = 5` is `{4, 1}` closing to 5. `Reveal` draws
it, and then every closing holds. It covers 12, 13, 15 to 17, 19 and 20 below. The rule that follows is in
`Loops`: `x + 1` and `x` differ by 1 whatever `x` is, so 4 and 5 are missing a distinction too, and once it is drawn `x` can
be anything.

*Today* is what `Solver` did on 2026-12-23, before either was written. Since then 1, 2, 6, 9, 10, 18 and 25 are settled, and so is
19 while `x`, `y` and `w` are open: no signs fit, and `i, -i, i` does. 4 and 5 say what they are off by. 11 is still open. `Reveal` is not shown in the window.

## A candidate rule

Follow a loop once round, from `x` back to `x`. If each step adds, takes from, multiplies or divides by something known,
the whole trip is `x → (a·x + b) / (c·x + d)`, and coming home means

> `c·x² + (d - a)·x - b = 0`

**The code is those three numbers, `[c, d - a, -b]`, not divided out.** When `c` is not 0 it is an opened pair: the sides
add to `(a - d)/c` and multiply to `-b/c`. So a loop is a distinction that nobody drew, and paradoxes are what is left as
its numbers go to 0:

| Code | What it says |
| --- | --- |
| `[c, ·, ·]` | two sides, as from any opened pair |
| `[0, n, ·]`, `n` not 0 | one side is a number; the other is gone |
| `[0, 0, n]`, `n` not 0 | no number fits: each trip round is off by `n`. A **drift** |
| `[0, 0, 0]` | anything fits |

Every sign of a code turns when it is followed the other way, so a code and its opposite are one loop.

**Proved** in `cott-lean` (`Distinctions/Loops.lean`), with one correction. An answer to the code counts only if the loop can be
followed from it: `1/(1/x + 1) = x` has the code `[1, 0, 0]`, which `0` answers, but the way there divides by 0. `Loops`
refuses it, and gives the code with what cannot be 0 divided out. So the code can look different from elsewhere on the loop,
and what comes home cannot.

## Loops

| | Graph | Today | Code | Meaning |
| --- | --- | --- | --- | --- |
| 1 | `x + x = x` | open | `[0, -1, 0]` | 0 |
| 2 | `x × 2 = x` | open | `[0, -1, 0]` | 0, by another road: should these two be told apart? |
| 3 | `x + 0 = x` | open | `[0, 0, 0]` | anything |
| 4 | `x + 1 = x` | open | `[0, 0, -1]` | drift by 1 |
| 5 | `x + 2 = x` | open | `[0, 0, -2]` | drift by 2, not the same paradox as 4 |
| 6 | `1 - x = x`, through two places | open | `[0, 2, -1]` | 1/2. The liar, and it is not a paradox here |
| 7 | `1/x = x` | 1, either way | `[1, 0, -1]` | 1 and -1 |
| 8 | `-1/x = x` | i, either way | `[1, 0, 1]` | i and -i, the foundation |
| 9 | `x × (x + 1) = 1` | open | `[1, 1, -1]` | the golden pair with its signs turned |
| 10 | `x × x = x` | open | `[1, -1, 0]` | 0 and 1. `x` is used twice, so the rule only happens to cover it |
| 11 | `x + y = z`, `x × y = z` | open | none | a whole curve of answers: more than one loop |

## Nothing, as a divisor

| | Graph | Today | Code |
| --- | --- | --- | --- |
| 12 | `0 × y = 1` | does not hold | `[0, 0, -1]`, the same as 4 |
| 13 | `0 × y = 2` | does not hold, just as 12 | `[0, 0, -2]`, the same as 5 |
| 14 | `0 × y = 0` | open | `[0, 0, 0]`, the same as 3 |

Dividing by nothing and drifting for ever get one code. That is the first structure in the errors.

## Too much given

| | Graph | Today | What to ask |
| --- | --- | --- | --- |
| 15 | `2 + 2 = 5` | does not hold | off by 1. Which of the three places holds the 1? |
| 16 | `2 × 2 = 5` | does not hold | off by 1 by +, or by 5/4 by ×. Is that one code or two? |
| 17 | `x + x = 2`, `x × x = 9` | `x = 1`, and × does not hold | why was + believed first? |

## Fits everywhere except as a whole

| | Graph | Today | What to ask |
| --- | --- | --- | --- |
| 18 | `x+y=5`, `x+z=3`, `y+z=4` | open | 2, 3, 1, needing all three at once |
| 19 | signs `x, y, w` with `xy = 1`, `yw = 1`, `xw = -1` | one closing does not hold, **and "both ways round hold"** | no signs fit. The -1 can be moved to any of the three and never removed |
| 20 | the magic square, nine signs | the same | the same -1, over six lines |

## Can it be undone

| | Do | Today | What to ask |
| --- | --- | --- | --- |
| 21 | join an open place with one given 3, then part them | the 3 goes back where it came from | fixed: a joined place remembers what it took in |
| 22 | `x + 1 = x`, then `y = x + 3`, then `y - 3` | open | is it the code of 4 again? |
| 23 | `x + 1 = x` and `x + 2 = x`, one `x` | open | two codes at one place. Adding them as fractions, `1/0 + 2/0`, gives `0/0`, and both are lost |
| 24 | a drift by 1, times 5, divided by 5 | not run | as fractions not divided out it comes back as a drift by 5 |

## One pair, said twice

| | Graph | Today | What to ask |
| --- | --- | --- | --- |
| 25 | `a + b = 1` and `a × b = -1` as two distinctions | open | as one distinction it opens. Same sides, so the same answer is wanted |
| 26 | `√2 + √3` | beyond this reading | not a paradox: a value with no way to write it yet. It must never get a paradox's code |

## What the codes cannot be

**They are not numbers.** If `x + 1 = x` were a value with all the usual rules, taking `x` from both sides would give
`1 = 0`, and everything would be equal. Case 23 is the same trouble from the other end. So a code belongs to the *loop*,
and the graph is kept beside it. Undoing is then exact because nothing was ever folded away.

**What comes home is safe; the size of a drift may not be.** Starting elsewhere on a loop, or passing through ×, can change how large a drift
is. Which part of the size means something is open.

## Bugs found on the way

- **19, 20**: when neither way round fits, the pair is still reported as a free choice. Once `Reveal` has drawn what is
  missing, that is true.
- **21**: parting copied a given value to every place it made. Fixed: joined and parted is the same graph again. A place that is shared and was
  never joined still comes apart with its value at each use, since that value was said of all of them.
- **25**: a pair was only opened when one distinction had both closings. Fixed: its loop is followed.
