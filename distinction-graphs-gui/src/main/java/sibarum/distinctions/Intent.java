package sibarum.distinctions;

import sibarum.atchung.Topic;
import sibarum.distinctions.core.BoardMessages.Exchange;
import sibarum.distinctions.core.BoardMessages.LetGo;
import sibarum.distinctions.core.BoardMessages.Pick;
import sibarum.distinctions.core.EditMessages.AddPlace;
import sibarum.distinctions.core.EditMessages.ClearLoose;
import sibarum.distinctions.core.EditMessages.NewGraph;
import sibarum.distinctions.core.EditMessages.OpenPair;
import sibarum.distinctions.core.EditMessages.Part;
import sibarum.distinctions.core.EditMessages.Redo;
import sibarum.distinctions.core.EditMessages.Remove;
import sibarum.distinctions.core.EditMessages.Undo;
import sibarum.distinctions.core.EditMessages.With;
import sibarum.distinctions.core.Joining;
import sibarum.distinctions.core.Picked;
import sibarum.distinctions.core.graph.Op;

/**
 * What a command asks: the message a chord was declared to send, and what a command's button stands for. Two flows take
 * it from there ({@link ExplorerFlows#commanding}, {@link ExplorerFlows#zooming}). Which chords those are is the
 * person's to change.
 */
record Intent(Command command) {

    static final Topic<Intent> INTENTS = Topic.edge(Intent.class);

    /** Each command says what it asks of the explorer, or how it zooms, so there is no switch to keep in step. */
    enum Command {
        PICK_NOTHING(new Pick(Picked.NOTHING), null),
        LET_GO(new LetGo(), null),
        EXCHANGE(new Exchange(), null),
        NEW_GRAPH(new NewGraph(), null),
        ADD_PLACE(new AddPlace(), null),
        OPEN_PLUS(new OpenPair(Op.PLUS), null),
        OPEN_TIMES(new OpenPair(Op.TIMES), null),
        CLOSE_WITH(new With(Joining.How.CLOSE), null),
        JOIN_WITH(new With(Joining.How.JOIN), null),
        PART(new Part(), null),
        REMOVE(new Remove(), null),
        CLEAR_LOOSE(new ClearLoose(), null),
        /** Sent by the window's history, as it undoes ({@link View}), and by nothing else. */
        UNDO(new Undo(), null),
        REDO(new Redo(), null),
        ZOOM_IN(null, 1),
        ZOOM_OUT(null, -1),
        ZOOM_RESET(null, 0),
        FOLD_LEFT(null, null),
        FOLD_RIGHT(null, null);

        /** What this asks of the explorer; null for none. */
        final Object asks;
        /** In, out, or back to where it started; null when this is not about zoom. */
        final Integer zoom;

        Command(Object asks, Integer zoom) {
            this.asks = asks;
            this.zoom = zoom;
        }

        /** What its button is called: {@code do.open-plus}. */
        String landmark() {
            return Landmarks.DO + name().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
        }

        /** The command whose button is called {@code landmark}. */
        static Command of(String landmark) {
            return valueOf(landmark.substring(Landmarks.DO.length()).toUpperCase(java.util.Locale.ROOT).replace('-', '_'));
        }
    }
}
