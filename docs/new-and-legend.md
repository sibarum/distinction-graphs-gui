# Scope: the New button, and the controls legend

Scoped 2026-12-28 from artboards 12 (*New scene*) and 13 (*Display options*) of the
[Equation CAD wireframes](https://claude.ai/artifact/SzopTq6MH5EJwCE5FPCa6q). **New is built, 2026-12-28. The legend is on
hold: proposed, not agreed, and nothing of it is built.** It changes a feature's messages, so it needs a yes first.

Two slices, New first. Neither needs the other.

## 1. New

**What it is.** A header row at the top of the lines column: the drawing's name on the left, **New** (a file with a plus) on the right.

- New replaces the lines with one empty line. The name is then *untitled*. The name is the first `#` line, as in the title bar now.
- It goes through `changed(...)` in `Drafter`, so it is one undo.
- While the new drawing is still empty, **Bring back hollow ball** (with the old drawing's name) is under the lines, and the status says
  *Nothing to draw yet*.
- **The old drawing is kept on disk**, as `previous.txt` beside `drawing.txt`. There is one drawing, it is written over as it changes,
  and undo ends with the application: without this, New and then quitting loses the old one.

**Left out:** *Where will it live?*, the choice of eight spaces. Only `ℝ³` exists, and a control that does nothing is left out.

**What changes**

| Where | What |
| --- | --- |
| `DraftMessages` | `New` and `BringBack` |
| `Drafter` | a step for each; `State` knows the drawing that can be brought back |
| `Board` | the name of that drawing, or nothing |
| `Keeps`, `Recalls` | write and read `previous.txt` |
| `DrawingFlows`, `Ui`, `Landmarks` | the two buttons, the header row and their names |

**Done when** New, quit, start again and Bring back gives the old lines, and New then Undo does too.

**Built with it:** *Add a line* under the lines, and a bin at the end of each. Enter and Ctrl+D did both already, and nothing on screen
said so. New was a word with no icon until 2026-12-30, when the buttons got theirs.

## 2. The controls legend

**What it is.** A button in the picture's tool row, after Undo, Redo and Fit, opens a panel at the bottom right of the picture. It is closed
at first. It shows what moves the view, and a tap on a control that feels backwards flips it.

| Column | Controls | Flips |
| --- | --- | --- |
| Strafe | W A S D, Space for up, Shift for down | none |
| Pan | drag with the middle button in the artboard; **Ctrl+drag** here, see below | Side, Up |
| Turn | left-drag for pitch and yaw, Q and E for roll | Pitch, Yaw, Roll |

A flipped button is filled with its colour, with black text, and its arrow in the drawing is mirrored: yaw `#4c8dff`, pitch `#00e0b0`,
roll `#ff4fa8`, pan `#dcd6f2`.

**Most of what it describes does not exist yet.** Only left-drag to turn, and zoom, do. So the slice is the movement and the legend
together, since a legend for keys that do nothing would be wrong.

- **The movement keys work only when the picture has the keyboard**, which a click on it gives. In a line, W is a letter.
- **They are holds** (`Keymap.hold`), moved by time and not by key repeat. `Screen.java` in `vexelray-game-demo` is the precedent.
- **Pan is Ctrl+drag**, because `NodeEvent.DRAG` is the left button only: `vexelray-gui` drops a drag by the middle one. The legend says
  Ctrl+drag. It gets an FN entry in `framework-notes.md` when it is written. Shift is not free: it is *down*.
- **Roll is one more number for the shader**: `Glow.EYE` goes from 8 to 9, the program's values move up by one in `View` and
  `GlowTechnique`, and `right` and `up` are turned by it.
  **It does not fit as things are.** What is pushed is 32 floats, 8 for the eye and 24 for the program, which is the 128 bytes Vulkan
  promises before 1.4. So `Program.SLOTS` goes from 24 to 23 with it, and the README and `TODO.md` say so.
- **The eye stays the view's alone.** The drafter knows nothing of it and none of this is undone. Fit puts pan and roll back.
- **`View.show` moves the eye's middle back to the drawing on every `Board`**, so the distance panned or strafed is kept apart from it.
  Otherwise each edit would undo the pan.
- **The flips are kept in the settings.**

**Done when** each control in the panel does what it says, each flip reverses it and is there next time, and typing `wasd` in a line only types.

## To check before slice 2

- Whether Shift alone can be the key of a hold.
- How a hold on a bare letter ranks against a field that has the keyboard. Limiting it to the picture should settle it.
