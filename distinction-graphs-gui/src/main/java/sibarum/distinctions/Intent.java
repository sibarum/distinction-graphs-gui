package sibarum.distinctions;

import sibarum.atchung.Topic;
import sibarum.distinctions.core.BoardMessages.Exchange;
import sibarum.distinctions.core.BoardMessages.Pick;
import sibarum.distinctions.core.Picked;

/**
 * What a key chord asks: the message the gesture was declared to send. Two flows take it from there
 * ({@link ExplorerFlows#commanding}, {@link ExplorerFlows#zooming}). Which chords those are is the person's to change.
 */
record Intent(Command command) {

    static final Topic<Intent> INTENTS = Topic.edge(Intent.class);

    /** Each command says what it asks of the explorer, or how it zooms, so there is no switch to keep in step. */
    enum Command {
        PICK_NOTHING(new Pick(Picked.NOTHING), null),
        EXCHANGE(new Exchange(), null),
        ZOOM_IN(null, 1),
        ZOOM_OUT(null, -1),
        ZOOM_RESET(null, 0);

        /** What this asks of the explorer; null for none. */
        final Object asks;
        /** In, out, or back to where it started; null when this is not about zoom. */
        final Integer zoom;

        Command(Object asks, Integer zoom) {
            this.asks = asks;
            this.zoom = zoom;
        }
    }
}
