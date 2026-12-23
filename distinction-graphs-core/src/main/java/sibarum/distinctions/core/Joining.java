package sibarum.distinctions.core;

/** Half of a thing done to two places: one was picked, and the next place picked is the other. */
public record Joining(How how, int place) {

    public enum How {
        /** The two are the sides of a new distinction. */
        CLOSE("Now pick the other side, or the same place again for equal sides. Escape stops."),
        /** The two are one place. */
        JOIN("Now pick the place that is the same as this one. Escape stops.");

        private final String prompt;

        How(String prompt) {
            this.prompt = prompt;
        }

        public String prompt() {
            return prompt;
        }
    }
}
