package sibarum.algcad;

import dev.vexelray.framework.shell.Appearance;
import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.widget.TitleBar;
import dev.vexelray.runtime.api.Configuration;
import dev.vexelray.runtime.api.Provides;
import dev.vexelray.runtime.home.Settings;

/** What this module builds, a method for each part. The generated wiring calls each once, when what it takes is there. */
@Configuration
final class Recipes {

    @Provides
    Appearance look() {
        return Appearance.of(Look.DARK, Length.rem(AlgCad.MIN_W_EM), Length.rem(AlgCad.MIN_H_EM))
                .zoom(AlgCad.ZOOM_MIN, AlgCad.ZOOM_MAX, AlgCad.ZOOM_STEP);
    }

    @Provides
    Ui ui(Gui gui, TitleBar titleBar, Settings settings) {
        return new Ui(gui, titleBar, settings);
    }
}
