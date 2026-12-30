package sibarum.algcad;

/** What an automation script calls things. A control a script needs to reach gets its name here. */
final class Landmarks {

    /** A line's field, and its id after this. */
    static final String LINE = "line.";
    /** What is said under a line, and its id. */
    static final String NOTE = "note.";
    /** A number's slider: the line's id, a dot, and which number. */
    static final String NUMBER = "number.";
    /** A button that writes, and what: {@code make.ball}. */
    static final String MAKE = "make.";
    /** A button that does: {@code do.undo}. */
    static final String DO = "do.";
    /** A button about all the lines: {@code sheet.new}, {@code sheet.bring-back}, {@code sheet.add}. */
    static final String SHEET = "sheet.";
    static final String SHEET_NEW = SHEET + "new";
    static final String SHEET_BRING_BACK = SHEET + "bring-back";
    static final String SHEET_ADD = SHEET + "add";
    /** The File menu, which the title bar puts after its own word: {@code titlebar-menu.file}. */
    static final String FILE = "file";
    /** What the drawing is called, over its lines. */
    static final String NAME = "name";
    /** The button that takes a line away, and the line's id. */
    static final String REMOVE = "remove.";
    /** A line's number, which is what it is dragged by, and the line's id. */
    static final String MOVE = "move.";
    static final String PICTURE = "picture";
    /** The panels on either side of it. */
    /** What drags one of them: {@code panel.left}, {@code panel.right}. Its width is kept under this name. */
    static final String PANEL = "panel.";
    static final String PANEL_LEFT = PANEL + "left";
    static final String PANEL_RIGHT = PANEL + "right";
    static final String LINES = "lines";
    static final String TOOLS = "tools";
    /** The tabs over the right panel's pages, and the header of each after this: {@code pages.shapes}, {@code pages.display}. */
    static final String PAGES = "pages";
    static final String PAGE_SHAPES = PAGES + ".shapes";
    static final String PAGE_DISPLAY = PAGES + ".display";
    /** A tile that shows the drawing in a style, and which: {@code style.solid}. */
    static final String STYLE = "style.";
    /** What is said about the style chosen: its name, and what it is good for. */
    static final String STYLE_NAME = "style-name";
    static final String STYLE_SAYS = "style-says";
    /** What plays a particle: its buttons, a slider for the time, and the time in words. */
    static final String PLAYER = "player";
    static final String TIME = "time";
    static final String TIME_SAID = "time.said";
    static final String STATUS = "status";
    static final String STATUS_DRAWN = "status.drawn";
    static final String STATUS_MESSAGE = "status.message";

    private Landmarks() {
    }
}
