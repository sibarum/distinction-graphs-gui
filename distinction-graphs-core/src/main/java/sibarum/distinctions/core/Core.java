package sibarum.distinctions.core;

import dev.vexelray.runtime.api.Configuration;

/**
 * What this module is made of: the {@link Explorer} and the jobs that lay a graph out and keep the person's own.
 *
 * <p>The annotation processor sees only the sources of the module it is compiling, so when {@code -gui} compiles,
 * everything here is a class file it would never construct. This list is how it hears of them: {@code -gui}'s
 * {@code DistinctionGraphsApp} names this class among its {@code starters}, and the generated wiring builds what is
 * listed here as if it were its own. A new component or job in this module goes on this list, or nothing builds it.
 */
@Configuration(components = Explorer.class, jobs = {Arrange.class, ReadGraphs.class, WriteGraphs.class})
public final class Core {
}
