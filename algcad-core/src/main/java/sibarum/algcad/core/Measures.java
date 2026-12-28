package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import sibarum.algcad.core.DraftMessages.Measure;
import sibarum.algcad.core.DraftMessages.Measured;
import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Program;
import sibarum.algcad.core.lang.Reading.Note;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.HashMap;
import java.util.Map;

/** Measures what the lines say. It takes far longer than reading them, so a number that is dragged does not wait for it. */
@Job
public final class Measures {

    public Measured run(Measure m) {
        // What is drawn is most often what is asked about, and need not be measured twice.
        Map<Program, Extent> extents = new HashMap<>();
        Map<Integer, Note> notes = new HashMap<>();
        m.volumes().forEach((line, program) -> notes.put(line, volume(extents.computeIfAbsent(program, Extent::of))));
        return new Measured(m, m.program().map(p -> extents.computeIfAbsent(p, Extent::of)).orElse(Extent.NOTHING), notes);
    }

    /** To two digits: measured by points, it is good to about one part in 200. */
    private static Note volume(Extent e) {
        return e.endless() ? new Note("it does not end, or goes past " + (int) Extent.REACH, false)
                : new Note("≈ " + new BigDecimal(e.volume()).round(new MathContext(2)).toPlainString(), false);
    }
}
