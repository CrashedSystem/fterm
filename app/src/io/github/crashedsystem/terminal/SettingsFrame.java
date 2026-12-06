package io.github.crashedsystem.terminal;

import android.app.Dialog;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * The settings window's frame: header, sidebar, page, and the Mica surface under all of it.
 *
 * <p>Windows 11's settings window has two shapes and this builds both from one set of pages:
 *
 * <ul>
 *   <li><b>Wide</b> - a navigation column on the left and the page on the right, both always
 *       visible, with the current page marked in the sidebar.</li>
 *   <li><b>Narrow</b> - one column, the page list as the root, a tap pushing a page over it
 *       and Back stepping out.</li>
 * </ul>
 *
 * <p>The split is a property of the window, not of the sheet: it is decided here, once per
 * render, from the screen's own width. Putting it in the sheet would make it depend on the
 * sheet's state, and the sheet is rebuilt on every keystroke in a text field.
 *
 * <p>The frame owns no state. It is handed the page, the current key and the host, and it is
 * rebuilt each time - which is what lets the split change on a rotation without any code
 * noticing.
 */
final class SettingsFrame {

    /** WinUI's compact navigation column is 200dp at its narrowest. */
    private static final int SIDEBAR_DP = 208;

    private final SettingsSheet mSheet;

    SettingsFrame(SettingsSheet sheet) {
        mSheet = sheet;
    }

    /**
     * Build the window contents and put them in the dialog.
     *
     * @param page    the page to draw
     * @param current its key, or null at the root - the sidebar marks it and Back needs it
     */
    void render(Dialog dialog, SettingsPage page, String current, SettingsSheet.Host host) {
        SettingsUi ui = mSheet.ui();
        android.app.Activity activity = mSheet.activity();
        boolean split = DialogSize.sideBySide(activity);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ui.dp(Theme.S6), ui.dp(2), ui.dp(Theme.S6), 0);
        root.addView(SettingsHeader.build(activity, ui, current,
                mSheet::openRoot, mSheet::dismiss));

        if (split) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(sidebar(page, current), new LinearLayout.LayoutParams(
                    ui.dp(SIDEBAR_DP), ViewGroup.LayoutParams.MATCH_PARENT));
            row.addView(scrolling(body(page)), new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            root.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            root.addView(scrolling(body(page)), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        // Mica under the sheet, as under the terminal. A flat card here replaced the material
        // with a slab at the exact moment the user was looking at the app's most "app-like"
        // surface.
        root.setBackgroundColor(0x00000000);
        MicaBackdrop shell = MicaBackdrop.wrap(activity, root);
        shell.apply(Schemes.isOled(host.scheme(), host.customSlots()));

        dialog.setContentView(shell);
        if (!dialog.isShowing()) {
            dialog.show();
            Window w = dialog.getWindow();
            if (w != null) {
                // The platform's card behind the surface showed as a light rim on OneUI.
                w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            }
        }
    }

    /** Wrap a column in the sheet's scroll view. */
    private View scrolling(View col) {
        ScrollView sv = new ScrollView(mSheet.activity());
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        sv.addView(col);
        return sv;
    }

    private View sidebar(SettingsPage ignored, String current) {
        android.app.Activity activity = mSheet.activity();
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, mSheet.ui().dp(Theme.S4), mSheet.ui().dp(Theme.S4), 0);
        new SettingsRootPage(mSheet).buildSidebar(col, current);
        return col;
    }

    private View body(SettingsPage page) {
        android.app.Activity activity = mSheet.activity();
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, mSheet.ui().dp(2), 0, mSheet.ui().dp(24));
        page.build(col);
        return col;
    }
}
