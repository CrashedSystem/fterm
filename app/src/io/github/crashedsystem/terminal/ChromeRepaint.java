package io.github.crashedsystem.terminal;

import android.view.View;

/**
 * Repainting the window's own surfaces for a scheme.
 *
 * <p>A profile may name a palette, and switching tabs has to repaint the bars without touching
 * the stored preference. Doing that in the activity meant four assignments in a row that all had
 * to agree on which scheme was in effect; here they take the answer as an argument.
 *
 * <p>The surfaces are the material under everything, the tab row's fill, the key bar, and the
 * pane's own layer. They move together because they are one material: a scheme that repainted
 * three of them would leave a band of the old one across the window.
 */
final class ChromeRepaint {

    private ChromeRepaint() {
    }

    /**
     * @param mica   the backdrop under everything, or null before the layout is built
     * @param topBar the tab row's fill
     * @param keys   the key bar
     * @param pane   the card the terminal sits in
     * @param scheme the scheme index to paint with; may differ from the app's
     * @param slots  that scheme's editable colours
     */
    static void paint(MicaBackdrop mica, View topBar, KeyBar keys, View pane,
                      int scheme, int[] slots) {
        boolean oled = Schemes.isOled(scheme, slots);
        if (mica != null) mica.apply(oled);
        if (topBar != null) topBar.setBackground(MicaBackdrop.commanding(oled));
        if (keys != null) keys.applyTheme(oled);
        Pane.applyScheme(pane, oled);
    }
}
