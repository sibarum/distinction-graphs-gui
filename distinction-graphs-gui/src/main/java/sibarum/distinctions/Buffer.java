package sibarum.distinctions;

import sibarum.distinctions.core.Markdown;
import sibarum.distinctions.core.MarkdownMessages.Mark;
import sibarum.distinctions.core.MarkdownMessages.Marked;
import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.edit.History;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.widget.TextField;

import java.nio.file.Path;

/**
 * One open file: its {@link TextField}, its colours, and what a save needs to know. The {@link View}'s, on the GUI
 * thread, so it holds plain fields and no locks.
 *
 * <p>The text is the field's own. Whether it is saved is the field's undo history's answer ({@code History.mark()}
 * and {@code clean()}): the history already knows which state was last saved, so this keeps no flag of its own for
 * that beyond the one case the history cannot express, a save that did not land.
 *
 * <h2>It hears its field, through a flow</h2>
 *
 * <p>The field says what it did on its own topics, addressed by its name ({@code TextField.CHANGED},
 * {@code TextField.CARET}), and a flow on every document's address ({@code EditorFlows}) has the view read or tell the
 * buffer it is about. Nothing calls back into this: it is told, and it answers with what a flow goes on with.
 *
 * <h2>Colours, off the GUI thread</h2>
 *
 * <p>A Markdown file gets {@link Markdown#spans} after every edit. That is a pass over the whole text, so it is a job
 * ({@code MarkText}): {@link #changed} says what to ask it, and {@link #marked} applies the answer only if the field
 * still says the text it was computed for, because colours worked out for one text and attached to another are on the
 * wrong characters.
 */
final class Buffer implements AutoCloseable {

    /** The stem every document's field is named under: {@code buffer.<id>}, so its address is {@code main.buffer.<id>}. */
    static final String BUFFER = "buffer.";

    final long id;
    final Path path;
    final TextField field;

    /** The Markdown colours, or null for a document that is not Markdown. */
    private final Markdown.Style markup;
    /** The version of the field's last change, which a colouring has to match. */
    private long version = -1;
    /**
     * The text the colours on screen were worked out for, so a change that only moved the colours asks nothing. Set
     * when an answer is applied and not when it is asked: a newer change cuts the run that asked (RESTART), and its
     * answer never comes, so a text only asked for may still be uncoloured.
     */
    private String marked;
    /** The text last asked for, which {@link #marked} becomes when its answer is applied. */
    private String asked;
    /** A save took the bytes and then failed, so the document is unsaved whatever the history's mark says. */
    private boolean unsavedWrite;
    /** Where the caret is, 1-based, for the status line when this comes to the front. */
    private int line = 1;
    private int column = 1;

    /** @param markup the Markdown colours, or null for a document that is not Markdown */
    Buffer(Gui gui, long id, Path path, String initial, Markdown.Style markup) {
        this.id = id;
        this.path = path;
        this.markup = markup;
        // A document: its past is its own, so Ctrl+Z in one file never reaches into another, and its save mark
        // says whether this file is saved rather than whether the window is. Named under one stem, so its
        // messages say which, and one flow starts on every document's (EditorFlows, keyed by the address).
        this.field = new TextField(gui, "").name(BUFFER + id).history(new History()).multiline(true)
                .lineNumbers(true).wordWrap(true);
        field.node().width(Length.FILL).height(Length.FILL).font(Type.MONO).textSize(Type.CODE);

        // Content this field has no past with, so text() rather than replace(): the history starts here, and the
        // mark says this is what is on disk.
        field.text(initial);
        field.caret(0);
        field.history().mark();
    }

    /** The field's address, which its messages carry. */
    String address() {
        return field.address();
    }

    String name() {
        return String.valueOf(path.getFileName());
    }

    /** The field changed: what to ask {@code MarkText}, or null when the colours are current or it is not Markdown. */
    Mark changed(String now, long at) {
        version = at;
        if (markup == null || now.equals(marked)) {
            return null;
        }
        asked = now;
        return new Mark(address(), now, at, markup);
    }

    /** {@code MarkText}'s answer: applied only if the field still says the text it was worked out for. */
    void marked(Marked m) {
        if (m.version() != version) {
            return;
        }
        marked = asked;
        if (!m.spans().equals(field.spans())) {
            field.setSpans(m.spans());
        }
    }

    /** The caret moved. */
    void caret(int atLine, int atColumn) {
        line = atLine;
        column = atColumn;
    }

    /** Where the caret is, for the status line. */
    String position() {
        return "Ln " + line + ", Col " + column;
    }

    /** Whether closing this would lose work. */
    boolean dirty() {
        return unsavedWrite || !field.history().clean();
    }


    /**
     * The text to write, and the history marked clean at this point, before the write and not after it. Typing that
     * lands while the text is on its way to disk is not in it, so it has to stay unsaved, and {@code mark()} marks
     * whatever the history is when it is called. {@link #saveFailed} undoes the claim if the write does not land. The
     * line endings are the editor's to put back, since it knows how the file had them.
     */
    String takeForSave() {
        unsavedWrite = false;
        field.history().mark();
        return field.text();
    }

    /** The write {@link #takeForSave} was for did not land. */
    void saveFailed() {
        unsavedWrite = true;
    }

    @Override
    public void close() {
        field.close();
    }
}
