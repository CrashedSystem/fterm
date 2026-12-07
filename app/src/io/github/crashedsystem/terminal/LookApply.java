package io.github.crashedsystem.terminal;

import com.termux.view.TerminalView;

/**
 * Push a tab's look into the views that show it.
 *
 * <p>Font size, cursor shape and blinking, and the terminal palette were the activity's own
 * fields, written once at launch from preferences. A profile could not change any of them, and
 * switching tabs did not either - the second half is the bug that outlived the first, because
 * a tab opened from a profile with a light palette still showed the previous tab's colours.
 *
 * <p>Two things are not done here: the font faces, because changing them means reloading the
 * typefaces and recomputing the cell grid, which {@link MainActivity#loadFonts} owns; and the
 * retro overlay, because the activity keeps the object for the renderer. What is here is what
 * can be handed to a view and takes effect on the next frame.
 */
final class LookApply {

    private LookApply() {
    }

    /**
     * @param sizePx the terminal's text size, already converted from the tab's dp
     */
    static void apply(Tab tab, Prefs prefs, TerminalView view, int sizePx) {
        if (view == null) return;
        view.setTextSize(sizePx);

        int rate = TabLook.cursorBlink(tab, prefs) ? TabLook.cursorBlinkMs(tab, prefs) : 0;
        view.setTerminalCursorBlinkerRate(rate);
        view.setTerminalCursorBlinkerState(true, true);

        if (tab != null && tab.session != null && tab.session.getEmulator() != null) {
            // The emulator owns the shape, and setCursorStyle() reads it back through the
            // client - so the tab's value has to be in place before this call, which is why
            // the client's getTerminalCursorStyle asks TabLook rather than a field.
            tab.session.getEmulator().setCursorStyle();
        }
    }
}
