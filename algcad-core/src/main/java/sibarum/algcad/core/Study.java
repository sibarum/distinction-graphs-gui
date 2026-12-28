package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import sibarum.algcad.core.DraftMessages.Read;
import sibarum.algcad.core.DraftMessages.Studied;
import sibarum.algcad.core.lang.Reader;

/** Reads the lines: the ledger takes too long for the lane that listens to the person. */
@Job
public final class Study {

    public Studied run(Read r) {
        return new Studied(r.made(), Reader.read(r.lines()));
    }
}
