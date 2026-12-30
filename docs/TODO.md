# To do

- **A line longer than its field scrolls** instead of wrapping: `TextField` wraps only when it holds several lines (FN-17).
- **Pasting several lines** puts them in one. Selecting across lines is not possible.
- **A long list does not scroll while a line is dragged** to its edge, and Escape does not give the drag up: Ctrl+Z does, after it.
- **At most 24 numbers** in what is drawn can be turned with no new shader. More work, but each turn makes one.
- **A shape is looked for within 6 of the middle.** One further out is not found, and one that goes past it says so.
  `Program.over` would find one further out. What an endless shape is then cut off at has to be decided first.
- **The first new shape can hold a frame** while the graphics driver compiles it (FN-16).
- **The icon's drawings** are only here, in `algcad-gui/src/main/rc`: not on the suite's canvas or in `vexelray-icons`, and
  there is no light version. The folder and the repository still have Distinction Graphs' name.
- **The legend of what moves the view**: proposed, on hold, nothing built. [new-and-legend.md](new-and-legend.md).
- **Five more styles and Split** (artboard 13): X-ray, Slice, Cubes, Bend and Glass each need a march of their own, and Split two shaders in one picture.
- **Specks in the solid styles** where the distance is far from exact, as deep in the Klein bottle: a step goes through a thin wall there. Shorter
  steps cost every shape. The shadows in Solid show faint steps for the same reason.
- **Later artboards**, and what was left out of the first: [workspace.md](workspace.md).
- **The window can open without the keyboard** and hardly show it (FN-20). To be reproduced, then fixed in the stack.
- **No video recording**: the camera takes screenshots only. `vexelray-codec-record` adds it, and needs the `ffmpeg-record` folder
  shipped beside the executable, so it waits for an installer; Vexplore's pom and `installer.json` do both.
- **Particles**: one, with a place, and only `+ …`. Not yet: several, clouds, a particle that makes a field, contact, turning and other kinds
  of value, `… ·`, a drawn shape that moves, lines moved by dragging. Its steps are all of one size, so a very steep field throws it off.
  A path is a minute long. One that could not be followed that far just ends, and nothing says why.
- **Letters typed faster than a person types** land in the wrong place: after Enter they go into the old line until the new one is there, and
  after a code such as `\sqrt` some go in where its sign was put. Seen only from a script (`checks/play.txt` waits for each line).
- **Undo pressed in the same frame or two as a change** can be ignored, lose the redo, or leave one undo that does nothing: the window's history
  hears of a change only when the board comes back (FN-8). Seen only from a test with no frame between them.
- **Which file a drawing is saved in** is forgotten when the application ends, so Save asks again.
