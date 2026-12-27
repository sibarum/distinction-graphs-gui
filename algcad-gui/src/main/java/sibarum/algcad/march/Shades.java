package sibarum.algcad.march;

import dev.vexelray.runtime.api.Job;

/** Makes a shape's shader away from the frames. Only handing it to the graphics card is left for them. */
@Job
public final class Shades {

    public Shaded run(Shade s) {
        return Shaded.of(s.shape(), Glow.fragment(s.shape()));
    }
}
