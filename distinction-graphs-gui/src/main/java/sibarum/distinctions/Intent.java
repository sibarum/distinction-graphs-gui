package sibarum.distinctions;

import sibarum.atchung.Topic;

/**
 * What a key chord asks: the message the gesture was declared to send.
 *
 * <p>A chord is a declaration (a keymap action's {@code sends(sender, message)}, threading.md T7.5): the dispatcher
 * sends this when one of the action's chords is pressed and runs nothing of the application's, and two flows take it
 * from there ({@link EditorFlows#closing}, {@link EditorFlows#viewCommands}). Which chords those are is the person's to
 * change.
 */
record Intent(Command command) {

    static final Topic<Intent> INTENTS = Topic.edge(Intent.class);

    /**
     * Each command says what it asks of the editor, read from the view ({@link #asks}), or what it does to the view
     * alone ({@link #on}), so there is no switch to keep in step with this list.
     */
    enum Command {
        SAVE_FRONT {
            @Override
            Object asks(View view) {
                return view.saveFront();
            }
        },
        CLOSE_FRONT {
            @Override
            Object asks(View view) {
                return view.closeFront();
            }
        },
        NEXT_TAB {
            @Override
            void on(View view) {
                view.cycle(1);
            }
        },
        PREVIOUS_TAB {
            @Override
            void on(View view) {
                view.cycle(-1);
            }
        },
        FOCUS_PATH {
            @Override
            void on(View view) {
                view.focusPath();
            }
        },
        FOCUS_TREE {
            @Override
            void on(View view) {
                view.focusTree();
            }
        },
        ZOOM_IN {
            @Override
            void on(View view) {
                view.zoom(1);
            }
        },
        ZOOM_OUT {
            @Override
            void on(View view) {
                view.zoom(-1);
            }
        },
        ZOOM_RESET {
            @Override
            void on(View view) {
                view.zoom(0);
            }
        };

        /** What this asks of the editor, read from the view: a {@code Save} or a {@code Close}; null for none. */
        Object asks(View view) {
            return null;
        }

        /** What this does to the view alone; nothing for a command that asks the editor. */
        void on(View view) {
        }
    }
}
