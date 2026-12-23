package sibarum.distinctions.core;

import dev.vexelray.framework.core.CloseRequested;
import sibarum.atchung.Topic;

import java.nio.file.Path;
import java.util.List;

/**
 * What the view and the {@link Editor} say to each other about the tabs: what the person did to them, and what the
 * editor decided. What the person did has no topic: each is a flow in {@code -gui} ({@code EditorFlows}) that reads it
 * from the view and hands it to one of the editor's steps, so those records are what a step takes, not messages. The
 * editor's other conversations are in their own files, one per feature: the disk in {@link FileMessages}, the session
 * in {@link SessionMessages}, the navigator in {@link NavigatorMessages}, and Markdown's colours in
 * {@link MarkdownMessages}.
 *
 * <p>Each message sits beside its topic, and the topic is named by the record's type, so a part refers to it by the
 * type alone. Each record crosses as itself (README, <i>Messages</i>).
 */
public final class EditorMessages {

    private EditorMessages() {
    }

    /** The id of no tab: nothing is in front. */
    public static final long NO_TAB = -1;

    // ------------------------------------------------------------------ what the person did, as a flow hands it on

    /** A file was chosen in the navigator. {@code focus}: whether its tab takes the keyboard. */

    public record Open(Path path, boolean focus) {
    }

    /** A different tab is in front. */

    public record Fronted(long id) {
    }

    /** Whether a tab's text is unsaved now: told on every change, so the latest is right whichever run is cut. */

    public record Edited(long id, boolean dirty) {
    }

    /**
     * Close these tabs: one, the others, or all of them. The editor asks first if any is unsaved, and which are is
     * the view's to say, as the person asks: the editor hears of an edit a moment after it (the {@link Edited} a flow
     * steps it with), so a close right after a keystroke would otherwise find nothing unsaved and lose it.
     *
     * @param unsaved those of {@code tabs} the view holds unsaved work in
     */
    public record Close(List<Long> tabs, List<Long> unsaved) {
        public Close {
            tabs = List.copyOf(tabs);
            unsaved = List.copyOf(unsaved);
        }
    }

    /**
     * The framework asks whether a window may close ({@code request}), and these are the tabs the view holds unsaved
     * work in as it is asked: what a quit asks about, for the same reason as a {@link Close}.
     */
    public record Quit(CloseRequested request, List<Long> unsaved) {
        public Quit {
            unsaved = List.copyOf(unsaved);
        }
    }

    /**
     * A tab's text, to be written: after Ctrl+S or the tab's menu, or because the editor asked with {@link Flush}. The
     * view marked the text saved as it handed it over, so typing that lands while it is written stays unsaved.
     * {@code open} is false when the tab had gone by the time it was asked for.
     */
    public record Save(long id, String text, boolean open) {
    }

    /** The texts of the tabs a {@link Flush} asked for, read from the view in one go. */
    public record Saves(List<Save> saves) {
        public Saves {
            saves = List.copyOf(saves);
        }
    }

    // ------------------------------------------------------------------ the editor tells the view

    /** Open a tab for a file the editor has read, in front. */
    public static final Topic<AddTab> ADD_TAB_TOPIC = Topic.edge(AddTab.class);

    public record AddTab(long id, Path path, String text, boolean focus) {
    }

    /** Bring a tab that is already open to the front, and ring it so the eye finds it. */
    public static final Topic<FrontTab> FRONT_TAB_TOPIC = Topic.edge(FrontTab.class);

    public record FrontTab(long id, boolean focus) {
    }

    /**
     * Close these tabs; the editor has asked whatever had to be asked. One message for a whole closing, so closing a
     * hundred tabs is one delivery, not a hundred waiting in the view's mailbox.
     */
    public static final Topic<CloseTabs> CLOSE_TABS_TOPIC = Topic.edge(CloseTabs.class);

    public record CloseTabs(List<Long> tabs) {
        public CloseTabs {
            tabs = List.copyOf(tabs);
        }
    }

    /**
     * What a tab's header says: its file's name, with a bullet while it is unsaved. State, one per tab: only what a
     * tab says now matters, so the view is handed the last title per tab in a tick and never a backlog of them.
     */
    public static final Topic<Retitle> RETITLE_TOPIC = Topic.state(Retitle.class, Retitle::id);

    public record Retitle(long id, String title) {
    }

    /** The front tab's title, for the title bar and the status line; empty when nothing is open. */
    public static final Topic<Caption> CAPTION_TOPIC = Topic.edge(Caption.class);

    public record Caption(String file) {
    }

    /** Say something on the status line. {@code alert}: something was refused or failed, so draw the eye to it. */
    public static final Topic<Status> STATUS_TOPIC = Topic.edge(Status.class);

    public record Status(String message, boolean alert) {
    }

    /**
     * The editor is saving these tabs before closing or quitting: a flow ({@code EditorFlows.flushing}) reads their texts
     * from the view and hands them back as {@link Saves}. One message however many are unsaved.
     */
    public static final Topic<Flush> FLUSH_TOPIC = Topic.edge(Flush.class);

    public record Flush(List<Long> tabs) {
        public Flush {
            tabs = List.copyOf(tabs);
        }
    }

    /** The write a {@link Save} asked for did not land, so the tab is unsaved whatever its history says. */
    public static final Topic<SaveFailed> SAVE_FAILED_TOPIC = Topic.edge(SaveFailed.class);

    public record SaveFailed(long id) {
    }
}
