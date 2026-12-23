package sibarum.distinctions;

import sibarum.distinctions.core.Editor;
import sibarum.distinctions.core.Editor.State;
import sibarum.distinctions.core.EditorMessages.Open;
import sibarum.distinctions.core.ListFolder;
import sibarum.distinctions.core.NavigatorMessages.Go;
import sibarum.distinctions.core.NavigatorMessages.Listed;
import sibarum.distinctions.core.NavigatorMessages.Listing;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.gui.widget.TreeView;
import dev.vexelray.runtime.api.Flow;
import dev.vexelray.runtime.api.Flows;
import dev.vexelray.runtime.api.Retrigger;

import java.nio.file.Path;

/**
 * The navigator's interactions, each a flow: the path bar and the folder's tree. As {@link EditorFlows}: each starts on
 * its widget by its address, names every step, and says what a second trigger does.
 */
@Flows
final class NavigatorFlows {

    /** The path bar. */
    static final String PATH = EditorFlows.MAIN + Navigator.PATH;
    /** The folder's tree. */
    static final String TREE = EditorFlows.MAIN + Navigator.TREE;

    private NavigatorFlows() {
    }

    /** What a row's Copy path asks: told on the view, which has the clipboard. */
    record CopyPath(Path path) {
    }

    /** <b>A path typed in the path bar</b>: a folder to show, a file to open, or a name to create. */
    static Flow goingTo() {
        return Flow.on(TextField.Submitted.class, PATH)
                .then(TextField.Submitted.class, Flow.decide(NavigatorFlows::pathOf))
                .then(Go.class, Flow.step(State.class, Editor::go))
                .retrigger(Retrigger.MANY);
    }

    /**
     * <b>The tree wants a level</b>: the view says what to list, {@link ListFolder} lists it on its own lane, and the
     * view gives it to the tree. Before a folder is shown there is nothing to list, and the tree is given an empty top.
     * Every level is its own run, and a big folder may take as long as it takes.
     */
    static Flow listing() {
        return Flow.on(TreeView.ChildrenWanted.class, TREE)
                .then(TreeView.ChildrenWanted.class, Flow.read(View.class, NavigatorFlows::wanted))
                .then(TreeView.Children.class, Flow.tell(View.class, NavigatorFlows::given))
                .or(Listing.class, Flow.work(ListFolder.class)).forever()
                .then(Listed.class, Flow.tell(View.class, NavigatorFlows::listed))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A file selected in the tree</b> opens, and the keyboard stays in the tree, so walking it keeps walking. */
    static Flow selecting() {
        return Flow.on(TreeView.Selected.class, TREE)
                .then(TreeView.Selected.class, Flow.read(View.class, NavigatorFlows::selected))
                .then(Open.class, Flow.step(State.class, Editor::open))
                .retrigger(Retrigger.RESTART);
    }

    /** <b>Enter on a folder</b> opens it in place. */
    static Flow activating() {
        return Flow.on(TreeView.Activated.class, TREE)
                .then(TreeView.Activated.class, Flow.tell(View.class, NavigatorFlows::activated))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A row's menu</b>: open the file with the keyboard in it, show the folder, or copy the path. */
    static Flow rowMenu() {
        return Flow.on(TreeView.Chosen.class, TREE)
                .then(TreeView.Chosen.class, Flow.decide(NavigatorFlows::chosen))
                .then(Open.class, Flow.step(State.class, Editor::open))
                .or(Go.class, Flow.step(State.class, Editor::go))
                .or(CopyPath.class, Flow.tell(View.class, NavigatorFlows::copy))
                .retrigger(Retrigger.MANY);
    }

    /** <b>A reveal's walk ended</b>: the row it reached is rung, so the eye finds it. */
    static Flow revealing() {
        return Flow.on(TreeView.Revealed.class, TREE)
                .then(TreeView.Revealed.class, Flow.tell(View.class, NavigatorFlows::revealed))
                .retrigger(Retrigger.MANY);
    }

    // ------------------------------------------------------------------ the steps: decided

    static Go pathOf(TextField.Submitted m) {
        return new Go(m.text().strip());
    }

    static Object chosen(TreeView.Chosen m) {
        if (!(m.item() instanceof Path p)) {
            return null;
        }
        if (m.action().equals(Navigator.OPEN)) {
            return new Open(p, true);
        }
        if (m.action().equals(Navigator.SHOW)) {
            return new Go(p.toString());
        }
        return m.action().equals(Navigator.COPY_PATH) ? new CopyPath(p) : null;
    }

    // ------------------------------------------------------------------ the steps: read from the view

    static Object wanted(View view, TreeView.ChildrenWanted m) {
        return view.wanted(m.parent());
    }

    static Open selected(View view, TreeView.Selected m) {
        return view.selected(m.item());
    }

    // ------------------------------------------------------------------ the steps: told on the view

    static void given(View view, TreeView.Children level) {
        view.given(level);
    }

    static void listed(View view, Listed m) {
        view.listed(m);
    }

    static void activated(View view, TreeView.Activated m) {
        view.activated(m.item());
    }

    static void copy(View view, CopyPath c) {
        view.copy(c.path());
    }

    static void revealed(View view, TreeView.Revealed m) {
        view.revealed(m.item(), m.reached());
    }
}
