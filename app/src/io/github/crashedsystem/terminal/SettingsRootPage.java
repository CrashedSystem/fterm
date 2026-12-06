package io.github.crashedsystem.terminal;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The navigation column: WinUI's NavigationView, as a list of glyph + label + hint.
 *
 * <p>In Windows 11's settings the sidebar is always on screen and the current page is marked
 * by a filled item with an accent bar down its left edge. On a phone there is no room for that
 * column, so the same rows become the root page and a tap pushes a page over them. One list,
 * two behaviours - the wide window marks the selection, the narrow one navigates away from it.
 */
final class SettingsRootPage extends SettingsPage {

    SettingsRootPage(SettingsSheet sheet) {
        super(sheet);
    }

    @Override
    void build(LinearLayout col) {
        col.addView(navRow("terminal", AppStrings.s(R.string.i18n_0241), AppStrings.s(R.string.i18n_0242), "start", null));
        col.addView(navRow("ssh", AppStrings.s(R.string.i18n_0240), AppStrings.s(R.string.i18n_0243), "profiles", null));
        col.addView(navRow("pencil", AppStrings.s(R.string.i18n_0244), AppStrings.s(R.string.i18n_0245), "appearance", null));
        col.addView(navRow("palette", AppStrings.s(R.string.i18n_0128), AppStrings.s(R.string.i18n_0246), "schemes", null));
        col.addView(navRow("keyboard", AppStrings.s(R.string.i18n_0247), AppStrings.s(R.string.i18n_0248), "interaction", null));
        col.addView(navRow("gear", AppStrings.s(R.string.i18n_0388), AppStrings.s(R.string.i18n_0391), "language", null));
        col.addView(navRow("info", AppStrings.s(R.string.i18n_0024), AppStrings.s(R.string.i18n_0249), "about", null));
    }

    /**
     * The same rows, drawn as a sidebar.
     *
     * @param current the page on screen, which gets the selection and the accent bar
     */
    void buildSidebar(LinearLayout col, String current) {
        String[][] pages = {
                {"terminal", "0241", "0242", "start"},
                {"ssh", "0240", "0243", "profiles"},
                {"pencil", "0244", "0245", "appearance"},
                {"palette", "0128", "0246", "schemes"},
                {"keyboard", "0247", "0248", "interaction"},
                {"gear", "0388", "0391", "language"},
                {"info", "0024", "0249", "about"},
        };
        for (String[] p : pages) {
            boolean selected = p[3].equals(current);
            col.addView(navRow(p[0], AppStrings.s(res(p[1])), AppStrings.s(res(p[2])),
                    p[3], selected ? Boolean.TRUE : null));
        }
    }

    /** A row, in the selected state WinUI gives a NavigationView item or in its resting one. */
    private View navRow(String glyph, String label, String hint, final String page,
                        Boolean selected) {
        final boolean on = Boolean.TRUE.equals(selected);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(ui.dp(Theme.S4), ui.dp(Theme.S4), ui.dp(Theme.S3), ui.dp(Theme.S4));
        row.setBackground(on ? ui.selectedItem() : ui.touchable());
        row.setClickable(true);
        row.setOnClickListener(v -> open(page));

        View ic = Chrome.icon(activity, glyph, 18, !on, null);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ui.dp(18), ui.dp(18));
        ilp.rightMargin = ui.dp(Theme.S5);
        ic.setLayoutParams(ilp);
        row.addView(ic);

        LinearLayout text = new LinearLayout(activity);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(activity);
        t.setText(label);
        t.setTextColor(ui.TEXT);
        t.setTextSize(Theme.T_TITLE);
        UiFont.apply(t, on);
        text.addView(t);
        // The hint is the phone's replacement for the desktop's second column: it says what
        // the page is for, which a 208dp sidebar row has no other place to say.
        if (hint != null && !hint.isEmpty()) {
            TextView h = new TextView(activity);
            h.setText(hint);
            h.setTextColor(ui.HINT);
            h.setTextSize(Theme.T_CAPTION);
            h.setMaxLines(1);
            h.setEllipsize(android.text.TextUtils.TruncateAt.END);
            text.addView(h);
        }
        row.addView(text);

        // Only the narrow layout navigates away from this list, so only it needs a chevron.
        if (!on) row.addView(Chrome.icon(activity, "right", 14, true, null));
        return row;
    }

    /** Resolve a key by name; the ids are static, so a table of them beats a second switch. */
    private static int res(String key) {
        switch (key) {
            case "0241": return R.string.i18n_0241;
            case "0242": return R.string.i18n_0242;
            case "0240": return R.string.i18n_0240;
            case "0243": return R.string.i18n_0243;
            case "0244": return R.string.i18n_0244;
            case "0245": return R.string.i18n_0245;
            case "0128": return R.string.i18n_0128;
            case "0246": return R.string.i18n_0246;
            case "0247": return R.string.i18n_0247;
            case "0248": return R.string.i18n_0248;
            case "0388": return R.string.i18n_0388;
            case "0391": return R.string.i18n_0391;
            case "0024": return R.string.i18n_0024;
            default: return R.string.i18n_0249;
        }
    }
}
