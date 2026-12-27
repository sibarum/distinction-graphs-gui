package sibarum.algcad;

import dev.vexelray.framework.api.VexelApp;
import dev.vexelray.framework.automation.AutomationStarter;
import sibarum.algcad.core.Core;

/** The application's declaration: {@link AlgCad}'s facts, {@code -core}'s parts, and the automation sockets. */
@VexelApp(name = AlgCad.APP, title = AlgCad.TITLE, width = AlgCad.W, height = AlgCad.H, icon = AlgCad.ICON,
        starters = {AutomationStarter.class, Core.class})
final class AlgCadApp {

    private AlgCadApp() {
    }
}
