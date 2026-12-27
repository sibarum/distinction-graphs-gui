# A lattice to walk

A prototype beside the application: a character on a lattice of distinctions, where what is unknown is what makes it a world. It is in
`distinction-graphs-core`, package `world/`, and is pure: nothing in the window uses it yet, and it changes nothing in `graph/`
or in the [redesign](redesign.md).

## The grid first

Decided 2026-12-23: get the grid right, and then the character. `Tiling` is a flat grid that is one `Graph`, which the application's own
`Solver` reads. **A tile is a distinction**, and its four edges are the places it names: two sides, + and ×. **An edge is a place** shared by
two tiles. No value is given anywhere; all a tile has of its own is which way it is turned, one of 12.

- One value gives nothing more. Two of a tile's places give that tile, and nothing past its edges (`TilingTest`).
- `R` rows by `C` columns has `2RC + R + C` places and two closings for each tile, so `R + C` values should fill it.

`TilingStudy` gives small whole numbers to open places at random, 100 grids of each size, until the grid is full or stops:

| Grid | Values given | Full | A clash | Needs two roots |
| --- | --- | --- | --- | --- |
| 2 × 2 | 4.0 | 92 | 0 | 8 |
| 3 × 3 | 5.9 | 51 | 4 | 45 |
| 4 × 4 | 7.7 | 19 | 7 | 74 |
| 6 × 6 | 11.4 | 1 | 14 | 85 |

Runs that stopped early gave fewer. What stops it is **opening**: a pair opens into a square root, the next tile into another, and `Value` can
write only one. The slowest single read at 6 × 6 took 2.3 s, so a larger grid cannot be read whole at each turn.

The rest of this page is the earlier prototype, which began with the character. `Axes` has its own kind of node, and `Solver` cannot read it.

## The parts

| Part | What it is | To change it |
| --- | --- | --- |
| `Lattice`, `Grid` | where the nodes are, and which are beside which. A grid of any dimension | another `Lattice` |
| `Law` | a tile constraint, over one node, an edge, a ring, or any set of nodes. It has no direction | another predicate |
| `Known` | what each node could still be. Learning one thing rules others out, as far as the laws carry it | |
| `World` | a lattice, its kinds of tile, its laws, and a tile at each node, grown from a seed | other kinds and laws |
| `Meeting` | what a turn does between the character and its node, and what an edge shows | another `Meeting` |
| `Walk` | a character after some turns: what it is, what it left where, what it sees and what can be known | |
| `Axes` | **the first world**, made of the above | copy it |
| `Being` | the character of the first world: a life and a phase | |
| `Quaternion`, `Pair` | exact directions, and a distinction between them by its sides | |

A new world is one file like `Axes`: a list of kinds, a predicate for each law, and a `Meeting`.

## The first world

- **A node** is the pair `{B, -B}`, closing to 0 by + and to 1 by ×: the foundation pair. Every direction in space answers it,
  and which one is unspecified. The kinds are the 24 directions `(±1, ±2, ±2)/3`, with the 1 in any position.
- **An edge** is the pair `{BB', B'B}`. It closes to 1 by ×, and by + to what the two have in common.
- **The law**: neighbours have the 1 in different positions, called their *colour*.
- **A turn** mixes the character's *life* `C` with its node `B`. The node keeps the anti-commutator, `C·B`. The life becomes the
  commutator, `C × B`, and rests at 0. Waiting is a turn too.
- **The phase** is the character's time. It takes the whole product, `phase × (1 + B)`, so it rests at 1 and loses nothing. The 1 is a
  setting of `Axes`. A commutator cannot see it, so the life is the same whatever it is.
- **An edge shows** the character what it would share with the node there: how much landing would cost.
- **The end** is the life reaching 0, absorbed by a node it was wholly aligned with. The phase is still there.

`WorldTest` checks, exactly:

- What the character lost is what the nodes kept: the squares add up to 1, always.
- Waiting costs nothing. It is a quarter turn, two turn the sign, and four come home.
- Landing settles a node. Looking once does not, and looking from two angles leaves at most two answers.
- One neighbour's colour leaves a node two colours, and two different ones leave it one. Nothing limits sight but this.
- Two characters on one path never grow further apart.
- The phase forgets nothing: however alike two are, any landings they then share leave that exactly as it was. Four turns of waiting turn its
  sign, and its length counts the turns.

## What was measured

`WalkStudy`, 400 worlds of 15 × 15. A walk goes only to new nodes, and ends absorbed, under 1% of its squared length, or with no new node
beside it.

| Walker | New nodes, median | Left after ten | Absorbed | Faded | Boxed in |
| --- | --- | --- | --- | --- | --- |
| goes anywhere | 8 | 1.1% | 153 | 245 | 2 |
| looks, takes the safest | 20 | 17.9% | 23 | 341 | 36 |
| waits for a second view as well | 37 | 69.8% | 0 | 35 | 365 |

*Left after ten* counts a walk that ended sooner as 0.

**The life forgets.** Alike is the squared cosine between two characters' directions, in random landings with no colour law: 1 is the
same, 1/3 is chance.

| Landings in common, after ten that differ | 0 | 1 | 2 | 4 | 8 |
| --- | --- | --- | --- | --- | --- |
| alike | 0.33 | 0.50 | 0.65 | 0.82 | 0.95 |

So unrelated histories are as unlike as chance allows, but only the last few landings count. What came before is in what the nodes kept, and in how
little of the character is left, and not in which way it points.

**The phase does not**, and what a node rests at says how much one landing matters. Here alike is over four numbers, so chance is 1/4.

| A node rests at | Ten landings, all different | One different, just now | One different, 30 turns ago |
| --- | --- | --- | --- |
| 0 | 0.24 | 0.33 | 0.33 |
| 1 (as built) | 0.25 | 0.33 | 0.33 |
| 2 | 0.26 | 0.65 | 0.65 |
| 4 | 0.39 | 0.89 | 0.89 |

At 2, histories that differ once are plainly alike and unrelated ones are still at chance. At 1 the first is hardly so, and at 4 ten landings are too
few for the second.

## Open

- **What the phase does.** Nothing in the world answers to it yet. It could decide what a node shows on a second visit.
- **What a node rests at.** 1 as built; 2 measures better.
- **Whether anything is given back** when a node is visited again. Now a second visit takes, as the first did.
- **What a second visit finds.** Each meeting's share is kept in a list; the first is the one fixed by landing, and nothing uses it yet.
- `Known` follows one law at a time, so it can miss what several say together. It is never wrong.
