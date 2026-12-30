package sibarum.algcad;

import sibarum.atchung.Topic;

/** What a chord asks, or a button that does something other than write. */
record Intent(Command command) {

    static final Topic<Intent> INTENTS = Topic.edge(Intent.class);

    enum Command {
        /** The first two are sent by the window's history as it undoes, and by nothing else. */
        UNDO, REDO, NEW, OPEN, SAVE, SAVE_AS, REMOVE, FIT, ZOOM_IN, ZOOM_OUT, ZOOM_RESET, PLAY, START;

        String landmark() {
            return Landmarks.DO + name().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
        }
    }
}
