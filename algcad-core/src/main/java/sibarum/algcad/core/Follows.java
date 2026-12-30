package sibarum.algcad.core;

import dev.vexelray.runtime.api.Job;
import sibarum.algcad.core.MotionMessages.Follow;
import sibarum.algcad.core.MotionMessages.Followed;
import sibarum.algcad.core.lang.Track;

/** Works out where a particle goes, all of it, before it is played. */
@Job
public final class Follows {

    public Followed run(Follow f) {
        return new Followed(f, Track.of(f.motion()));
    }
}
