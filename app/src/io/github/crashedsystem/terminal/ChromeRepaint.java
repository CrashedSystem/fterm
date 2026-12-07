package io.github.crashedsystem.terminal;

import android.view.View;
import java.util.List;

/**
 * Repaint every surface after the major colour changed.
 *
 * <p>The chrome's colours are derived ({@link Theme} reads {@link Palette}, which reads the
 * chosen colour), so changing it invalidates all of them at once - and none of the views
 * redraw themselves, because nothing in this app observes that value. Something has to walk the
 * surfaces and hand each one its new colour, and that walk is this.
 *
 * <p>It is not {@link MainActivity#applyScheme(int)}: that one also writes the scheme
 * preference and pushes a palette into the emulator, because it is the terminal's colour
 * changing. This is the window's colour changing, and the shell does not care.
 *
 * <p>Its own file because the activity is at the line budget the structure test enforces, and
 * because "which surfaces carry the accent" is a question worth being able to answer in one
 * place when a new surface is added.
 */
final class ChromeRepaint {

    private ChromeRepaint() {
    }

    /**
     * Paint the window chrome for a scheme.
     *
     * <p>Separate from the activity's scheme setter because the chrome follows whichever
     * scheme the active tab is using, and that is not always the app's: switching tabs has to
     * repaint the bars without touching the stored preference.
     *
     * @param scheme the scheme to paint with; may differ from the app's
     */
    static void paint(MainActivity activity, int scheme, int appScheme, int[] appSlots,
                      CustomSchemes customs) {
        int[] slots = TabScheme.slots(scheme, appScheme, appSlots, customs);
        boolean oled = Schemes.isOled(scheme, slots);
        if (activity.mMica != null) activity.mMica.apply(oled);
        if (activity.mTopBar != null) activity.mTopBar.setBackground(MicaBackdrop.commanding(oled));
        if (activity.mTabStrip != null) activity.mTabStrip.setBackground(null);
        if (activity.mKeyBar != null) activity.mKeyBar.applyTheme(oled);
        if (activity.mTabScroll != null) activity.mTabScroll.setBackground(null);
        Pane.applyScheme(activity.mPane, oled);
        activity.mTermView.setTerminalBackgroundAlpha(1f);
        activity.mTermView.setTerminalTexture(Grain.tile(Theme.PANE_GRAIN));
    }

    /**
     * @param mica   the backdrop under everything, or null before the layout is built
     * @param chip   called per tab with its own chip, since each derives its fill separately
     */
    static void run(MicaBackdrop mica, View topBar, KeyBar keys, View pane, View root,
                    List<Tab> tabs, boolean oled, java.util.function.Consumer<Tab> chip) {
        if (mica != null) mica.apply(oled);
        if (topBar != null) topBar.setBackground(MicaBackdrop.commanding(oled));
        if (keys != null) keys.applyTheme(oled);
        Pane.applyScheme(pane, oled);
        if (tabs != null) for (Tab t : tabs) chip.accept(t);
        if (root != null) root.invalidate();
    }
}
