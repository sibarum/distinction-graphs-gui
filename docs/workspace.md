# Scope: 1 Workspace

Scoped 2026-12-27 from the first artboard of the
[Equation CAD wireframes](https://claude.ai/artifact/SzopTq6MH5EJwCE5FPCa6q), and built as a prototype the same day. **What was decided
is at the end, and wins** where the text above it differs.

**What it is.** You write equations on the left, and the shape they describe is in the middle, live. The buttons on the right write
equations too, so everything on screen can be read, changed and undone as text.

**Done when** the nine lines of *hollow ball* can be typed from nothing, the picture follows each line, and dragging the `2/5` in line 4
widens the hole with no stutter.

## In and out

| Part of the artboard | In this scope | Later |
| --- | --- | --- |
| Equation lines | numbers, role icons, colours, results under a line, errors under a line | hover cards (artboard 3) |
| Typing symbols | a fixed table: `\|\|` → `‖`, `<=` → `≤`, `\cap` → `∩` | the Symbols popup and your own codes (2) |
| Space | `ℝ³` | every other space (5, 6) |
| Shape | fields, inequalities, `∩ ∪ ∖`, blend | shapes with a missing size, `▢` (4) |
| `∫ₛ 1` | the volume of a bounded shape, as `≈` | other integrals |
| Light | one `L = …` line, and the glow below | more lights, shadow, fog (9) |
| March | one `t′ = …` line | hit, miss and stop rules, step views (10) |
| Physics | its chip, dashed and empty | all of it (8) |
| Slot chips and *Running* | yes | the pipeline page (11) |
| Undo, redo, fit | yes | |
| Camera button | *decision 4* | |
| Tabs at top right | left out until there is a second one, which is *Display*, since 2026-12-30 | the other four |
| New shape | Box, Ball, Cylinder, Capsule, Cone, Ring, Plane, Gyroid, Equation | Pyramid, Prism, Interior, Fractal, Fluid, Helix, SDF |
| Combine | Join, Cut, Overlap, Blend | |
| Transform | Move, Turn, Scale | Boost (7) |

A control that does nothing yet is left out, not greyed. The document is kept as it changes, and is there next time.

## Rules the artboard leaves open

1. **What is drawn:** every shape that no other shape uses. So `s` is drawn, and `a` and `b` are not.
2. **A line that cannot be read** says why beneath it, and the last good picture stays.
3. **Every number is exact as typed** and can be dragged. A drag writes a table and never recompiles.
4. **Combine** takes the last two shapes drawn. **Transform** takes the shape on the current line. Both add a line.
5. **An inequality becomes a distance** by dividing by its own slope. The `4/5` in line 8 is the margin for that being only nearly right.

## What the stack has, and what it lacks

Read in the source on 2026-12-27; nothing was run.

| Need | There now | Missing |
| --- | --- | --- |
| Formula to running shader | `vexelray-surface`, `SdfComposer`: compiled inside the process | |
| A 3D box in the window | `TechniquePane`, `TechniqueView` | |
| Slopes of any formula | `Gradient`, `Normalize` | nested formulas grow very fast; sizes are capped |
| Drag a number | parameters on ball, box, move, turn, scale | **a typed formula cannot hold one** (`Surface.Implicit`) |
| Your own step rule | a fixed rule, `min(d, maxStep)` | **line 8 cannot be said** |
| Swap a shader while running | | **the pipeline is built on the frame thread**, so a swap may stutter |
| See-through glow, bloom | passes of one's own (`PassImage`, `ImagePass`) | the glow and bloom themselves |
| Text with coloured parts | `TextField` | rows between its lines, for results |
| Symbols | Noto Sans Mono, with Noto Sans Math behind it, have all 26 checked | Barlow and JetBrains Mono are not in the stack |

The first two gaps in bold have one answer: this application has **its own technique**, a fixed shader with the design's slots. It uses
the stack's compiler pieces and changes nothing in the stack. The third is measured first.

## Shape of the code

- `-core`, no window: `lang/` (text → lines → meaning, with exact numbers), `shape/` (meaning → formula, volume), and the controller:
  one immutable state, changed by steps, with undo.
- `-gui`: the equation list, the 3D pane, the button panel, and `march/` (the technique and its slots).
- **Each equation is a row of its own**, with a number, an icon, a one-line field and room for a result. One large text field cannot hold
  results between its lines. The cost: moving by arrow key and pasting several lines must be written, and selecting across lines waits.
- Messages, flows, jobs, landmarks, the native build and `CLAUDE.md`'s rules stay. So do the notes in `framework-notes.md`.

## Display options, 2026-12-30

Artboard 13, *Show the model as*, as the right panel's second tab. Seven of its twelve styles are built, those that need one march or none
more: Glow, Solid, Contours, Outline, Slopes, Depth and Steps.

- **A style is a setting and not a line.** The artboard writes each as a light equation that can be edited. Decision 2 below stands: there is no light line.
  So a style is of every drawing, is not undone, and is kept in the settings.
- **The tiles are pictures of the hollow ball**, made by algCAD, and not of the drawing: that would be a shader for each tile with every new shape.
- **Not yet**: X-ray, Slice, Cubes, Bend, Glass, and Split, which shows two at once.

## Slices

Each ends on screen, with its tests and an `ottermate` check. Sizes compare them with each other, and are not days.

| | Slice | Size | Done when |
| --- | --- | --- | --- |
| **W0** | **Prove the risky part.** *Hollow ball* written in Java, in the new technique, in a pane | medium | swap time, frame time and drag are measured, and the swap has an answer |
| **W1** | **The language.** Parse, check, lower; no window | large | all nine lines read; CPU distances match hand-written ones; bad lines say why |
| **W2** | **Type and see.** Rows on the left, picture in the middle, symbol codes, errors | large | *hollow ball* typed from nothing |
| **W3** | **Handle it.** Orbit, zoom, fit, drag a number, undo, the shape's label, saving | medium | the `2/5` drag is smooth |
| **W4** | **The look.** Glow, height colours, contour lines, floor grid, bloom, palette | medium | it stands beside the artboard's picture |
| **W5** | **Buttons.** Nine shapes, Combine, Transform | medium | a shape is made without typing |
| **W6** | **Volume, light and march lines** | medium | `∫ₛ 1` says `≈ 0.602`; editing lines 7 and 8 changes the picture |

W0 is the one to stop and look at. If a swap cannot be made smooth from here, that is a request to the framework before W2.

## Found in the artboard

- **The picture is not what lines 7 and 8 say.** They describe a solid, lit surface. The picture is see-through, coloured by height, with
  contour lines and bloom. It is nearer to line 5 of artboard 9, which adds light along the whole ray. See decision 2.
- **`≈ 0.600` should be `≈ 0.602`.** 20 million random points gave 0.6018, give or take 0.0005.

## Decided, 2026-12-27

1. **It lives in this repository.** The old application is under the tag `distinction-graphs-final`, and its code is gone from `develop`.
2. **No light line and no march line.** The glow is built in.
3. **There is no `‖ ‖`**, so a ball is `x² + y² + z² ≤ 1`, and **`cott-ledger` is in**: it reads every line about numbers.
4. **A button nobody could explain is left out**: Camera, Boost, Capsule, Plane, the slot chips. The wireframes need not be matched.
5. **It is called algCAD.**

The volume is asked as `volume(s)` and shown to two digits. W6 is done but for the lines of 2, and W4 but for bloom, which is a soft halo in the
shader.
