package sibarum.distinctions.core;

import sibarum.atchung.Topic;

import java.nio.file.Path;

/**
 * The disk's jobs, each a request and its reply: {@link ReadFile}, {@link WriteFile}, {@link FindPath} and
 * {@link CreateFile}. The {@link Editor} asks them; they answer on the offload lane, and what went wrong is a field of
 * the reply, never a throw.
 *
 * <p>Each record sits beside its topic, and the topic is named by the record's type, so a part refers to it by the
 * type alone. Each record crosses as itself (README, <i>Messages</i>).
 */
public final class FileMessages {

    private FileMessages() {
    }

    /**
     * Why a file is being read or a path looked at. The jobs never look at it: it is the asker's, carried through so
     * the answer can be acted on without the asker keeping a table of what it asked.
     */
    public enum Why {
        /** Chosen in the navigator, or found already open. */
        OPEN,
        /** Typed into the path bar. */
        GO,
        /** The folder the last session showed. */
        RESTORE_FOLDER,
        /** A file the last session had open, or one the command line named: one at a time, in order. */
        RESTORE_FILE,
        /** A path on the command line, which may be a folder or a file. */
        ARGUMENT
    }

    /** Read a file and decide whether it can be opened ({@link ReadFile}). */
    public static final Topic<Read> READ_TOPIC = Topic.edge(Read.class);

    public record Read(Path path, Why why, boolean focus) {
    }

    /** What {@link Read} found: the text, or why not ({@code problem}, empty when there is none). */
    public static final Topic<FileRead> FILE_READ_TOPIC = Topic.edge(FileRead.class);

    public record FileRead(Path path, Why why, boolean focus, String text, boolean crlf, String notes, String problem) {
    }

    /** Write a file, with its own line endings ({@link WriteFile}). */
    public static final Topic<Write> WRITE_TOPIC = Topic.edge(Write.class);

    public record Write(long id, Path path, String text, boolean crlf) {
    }

    /** What {@link Write} did: {@code problem} is empty when it landed. */
    public static final Topic<Written> WRITTEN_TOPIC = Topic.edge(Written.class);

    public record Written(long id, Path path, String problem) {
    }

    /** What is at a path, as far as opening it goes ({@link FindPath}). */
    public enum Kind {
        FOLDER, FILE,
        /** Nothing, in a folder that is there: a name a file can be created under. */
        NEW,
        /** Nothing, and no folder to make it in. */
        NOWHERE
    }

    /** Look at what is at a path. */
    public static final Topic<Find> FIND_TOPIC = Topic.edge(Find.class);

    public record Find(Path path, Why why) {
    }

    public static final Topic<Found> FOUND_TOPIC = Topic.edge(Found.class);

    public record Found(Path path, Why why, Kind kind) {
    }

    /** Make an empty file ({@link CreateFile}). */
    public static final Topic<Create> CREATE_TOPIC = Topic.edge(Create.class);

    public record Create(Path path) {
    }

    /** What {@link Create} did, and the line endings a new file gets here. */
    public static final Topic<Created> CREATED_TOPIC = Topic.edge(Created.class);

    public record Created(Path path, boolean crlf, String problem) {
    }
}
