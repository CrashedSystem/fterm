package io.github.crashedsystem.terminal;

import android.app.Dialog;
import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

/**
 * How big a floating surface may get, and what shape it takes.
 *
 * <p>The settings surface is the Windows 11 one: a window that fills most of the screen and
 * splits into a navigation column and a content pane once there is room for both. A phone has
 * room for neither - 360dp of width shared between a sidebar and a page leaves two columns of
 * unusable text - so the same surface is one column there, and Back steps between the levels
 * the sidebar would have shown.
 *
 * <p>The split is decided here rather than in the sheet because it is a question about the
 * window, and the sheet is rebuilt on every render: a threshold read from the sheet would be
 * re-decided on every keystroke in a text field.
 */
final class DialogSize {

    /** The widest the settings window grows; a page, not a 12" expanse. */
    private static final int SHEET_MAX_DP = 960;
    /** The palette is a list of short labels, so it caps narrower. */
    private static final int PALETTE_MAX_DP = 560;

    /**
     * Below this width the sheet is one column.
     *
     * <p>600dp is Android's own tablet threshold and is enough for a 200dp sidebar plus a
     * readable page. Under it, a split would put a label and its value forty characters apart
     * in a 240dp pane, which is worse than pushing a page over the list.
     */
    static final int SPLIT_MIN_DP = 600;

    private DialogSize() {
    }

    /**
     * Whether this window is wide enough for the sidebar and the content side by side.
     *
     * <p>Read from the screen, not from the dialog: the dialog's own width is what this file
     * sets, so asking it would be circular.
     */
    static boolean sideBySide(Context context) {
        int widthPx = context.getResources().getDisplayMetrics().widthPixels;
        return widthPx >= dp(context, SPLIT_MIN_DP);
    }

    /** Settings: near full height, as wide as the split needs or a column if it cannot. */
    static void sheet(Dialog dialog, Context context) {
        int height = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.94f);
        width(dialog, context, SHEET_MAX_DP, height);
    }

    /** The command palette: the same treatment, at a height that keeps the list usable. */
    static void palette(Dialog dialog, Context context) {
        width(dialog, context, PALETTE_MAX_DP,
                (int) (context.getResources().getDisplayMetrics().heightPixels * 0.72f));
    }

    private static void width(Dialog dialog, Context context, int maxDp, int heightPx) {
        Window window = dialog.getWindow();
        if (window == null) return;
        int available = context.getResources().getDisplayMetrics().widthPixels;
        window.setLayout(Math.min(available, dp(context, maxDp)), heightPx);
        // setLayout does not move a window that was laid out at the screen edge; saying the
        // gravity out loud is what actually centres the capped column.
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.gravity = Gravity.CENTER;
        window.setAttributes(lp);
    }

    private static int dp(Context context, float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, context.getResources().getDisplayMetrics()));
    }
}
