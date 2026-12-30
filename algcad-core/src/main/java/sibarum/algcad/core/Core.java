package sibarum.algcad.core;

import dev.vexelray.runtime.api.Configuration;

/**
 * What this module is made of. The processor compiling {@code -gui} sees only class files here, so a component or job that
 * is not on this list is never built, with no error.
 */
@Configuration(components = Drafter.class, jobs = {Study.class, Measures.class, Recalls.class, Keeps.class, Follows.class, Widths.class,
        Fetches.class, Writes.class, Styles.class})
public final class Core {
}
