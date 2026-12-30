package sibarum.algcad.core;

import sibarum.atchung.Topic;

/** What the person asks about files of their own, and what the {@link Drafter} asks of the jobs that read and write them. */
public final class FileMessages {

    /** Ask which file to open, and open it. */
    public record OpenFile() {
    }

    /** Save the drawing in its file. @param as whether to ask where even when it has one */
    public record SaveFile(boolean as) {
    }

    /** Read this file ({@link Fetches}). */
    public record Fetch(String path) {
    }

    public static final Topic<Fetch> FETCH_TOPIC = Topic.edge(Fetch.class);

    /** @param lines what is in it, @param problem why it could not be read, or empty */
    public record Fetched(String path, String lines, String problem) {
    }

    public static final Topic<Fetched> FETCHED_TOPIC = Topic.edge(Fetched.class);

    /** Write a drawing in a file ({@link Writes}). @param drawing which one, as the drafter counts them */
    public record Write(int drawing, String path, String lines) {
    }

    public static final Topic<Write> WRITE_TOPIC = Topic.edge(Write.class);

    /** @param problem what went wrong, or empty */
    public record Written(int drawing, String path, String problem) {
    }

    public static final Topic<Written> WRITTEN_TOPIC = Topic.edge(Written.class);

    private FileMessages() {
    }
}
