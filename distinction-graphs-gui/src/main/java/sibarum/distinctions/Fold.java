package sibarum.distinctions;

import sibarum.atchung.Topic;

/** What happened to the side panels: a panel's button or chord, or the window coming to have room for both, or not. */
enum Fold {
    LEFT, RIGHT, ROOM, NO_ROOM;

    /** The window's own doing: {@link #ROOM} and {@link #NO_ROOM}. */
    static final Topic<Fold> TOPIC = Topic.edge(Fold.class);
}
