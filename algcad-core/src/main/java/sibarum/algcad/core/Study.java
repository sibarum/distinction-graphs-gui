package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import sibarum.algcad.core.DraftMessages.Read;
import sibarum.algcad.core.DraftMessages.Studied;
import sibarum.algcad.core.lang.Extent;
import sibarum.algcad.core.lang.Reader;
import sibarum.algcad.core.lang.Reading;
import sibarum.algcad.core.lang.Reading.Note;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.HashMap;
import java.util.Map;

/** Reads the lines: the ledger and measuring take too long for the lane that listens to the person. */
@Job
public final class Study {

    public Studied run(Read r) {
        Reading reading = Reader.read(r.lines());
        Map<Integer, Note> notes = new HashMap<>(reading.notes());
        reading.volumes().forEach((line, program) -> notes.put(line, volume(Extent.of(program))));
        Reading whole = new Reading(notes, reading.kinds(), reading.drawn(), reading.program(), Map.of());
        return new Studied(r.made(), whole, reading.program().map(Extent::of).orElse(Extent.NOTHING));
    }

    /** To two digits: measured by points, it is good to about one part in 200. */
    private static Note volume(Extent e) {
        return e.endless() ? new Note("it does not end, or goes past " + (int) Extent.REACH, false)
                : new Note("≈ " + new BigDecimal(e.volume()).round(new MathContext(2)).toPlainString(), false);
    }
}
