package sibarum.algcad.core.lang;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What some lines say.
 *
 * @param notes   what there is to say under a line, by the line's id
 * @param kinds   what each line is about, by its id
 * @param drawn   the shapes no other shape uses, as they are called
 * @param program all of those at once, or empty when there are none
 * @param volumes the shapes whose volume is asked, by the id of the line that asks
 * @param motion  the particle, or empty when there is none
 */
public record Reading(Map<Integer, Note> notes, Map<Integer, Kind> kinds, List<String> drawn, Optional<Program> program,
                      Map<Integer, Program> volumes, Optional<Motion> motion) {

    public static final Reading NOTHING = new Reading(Map.of(), Map.of(), List.of(), Optional.empty(), Map.of(), Optional.empty());

    /** @param alert whether the line could not be taken */
    public record Note(String text, boolean alert) {
    }

    public enum Kind { SHAPE, FUNCTION, FIELD, PARTICLE, NUMBER, QUESTION, REMARK }

    public Reading {
        notes = Map.copyOf(notes);
        kinds = Map.copyOf(kinds);
        drawn = List.copyOf(drawn);
        volumes = Map.copyOf(volumes);
    }
}
