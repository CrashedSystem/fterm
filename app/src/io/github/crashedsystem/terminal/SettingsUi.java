package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The palette and the row shapes every settings page is built from.
 *
 * <p>WT's settings are cards of labelled rows: the value sits at the right of its own row, and
 * the row itself is the control. That shape is the same on every page, so it is written
 * once here instead of being copied into each page file. Nothing in this class knows what a
 * setting is - it draws, it measures, and it asks the activity for the platform's ripple.
 *
 * <p>The colours are WT's settings window: a dark surface, cards a step lighter, one accent.
 * They are instance fields rather than constants of the sheet because a page reaches them
 * through the one {@code ui} it was handed, and a colour change should be one edit in one file.
 */
final class SettingsUi {

    // The scale lives in Theme; these are the names a page reads through its one `ui`.
    /** Transparent: the sheet sits on Mica now, and a fill here would cover the material. */
    final int WINDOW = 0x00000000;
    final int CARD = Theme.CARD;
    final int CARD_HI = Theme.CARD_HI;
    final int TEXT = Theme.TEXT;
    final int HINT = Theme.TEXT_DIM;
    final int HAIRLINE = Theme.HAIRLINE;
    /** Read on every use: the accent follows the major colour, so a cached field would
     *  keep the colour the sheet was opened with. */
    int accent() { return Theme.accent(); }

    private final Activity mActivity;

    SettingsUi(Activity activity) {
        mActivity = activity;
    }

    // ------------------------------------------------------------------ cards

    /** A WT card: rounded, one step lighter than the window, with a small inset. */
    LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(mActivity);
        c.setOrientation(LinearLayout.VERTICAL);
        // A card on Mica needs an edge as well as a fill: a translucent white plate over a
        // translucent white layer is a difference of a few values, which at this size reads as
        // nothing. WinUI's card pattern pairs the fill with CardStrokeColorDefault for exactly
        // that reason.
        android.graphics.drawable.GradientDrawable plate =
                new android.graphics.drawable.GradientDrawable();
        plate.setColor(CARD);
        plate.setCornerRadius(dp(Theme.R_MD));
        plate.setStroke(Math.max(1, dp(0.6f)), Theme.CARD_EDGE);
        c.setBackground(plate);
        // 14dp of side padding, not 12: a card's text has to clear the radius or the first
        // and last characters sit in the curve. The card title carries the top gap instead,
        // so the padding here is only horizontal plus a hair at the bottom.
        c.setPadding(dp(14), 0, dp(14), dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(Theme.S5);
        parent.addView(c, lp);
        return c;
    }

    View cardTitle(String title) {
        TextView t = new TextView(mActivity);
        t.setText(title);
        // A card heading is a section marker, not a caption: accent-neutral but bright enough
        // to read as a title, and given enough air above it that the gap belongs to the
        // heading rather than to the row underneath.
        t.setTextColor(TEXT);
        t.setTextSize(Theme.T_SUB);
        t.setLetterSpacing(0.04f);
        t.setPadding(0, dp(Theme.S4 + 2), 0, dp(Theme.S1));
        UiFont.apply(t, true);
        return t;
    }

    /** Appends a row plus its hairline; the last row of a card has no trailing rule. */
    View cardRow(View row, boolean last) {
        LinearLayout wrap = new LinearLayout(mActivity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (!last) wrap.addView(hairline(0, 0));
        return wrap;
    }

    // ------------------------------------------------------------------ rows

    /**
     * A row that names a value: title and hint on the left, the value on the right.
     *
     * <p>This is the shape of every row on WT's 시작 page, and the reason it does not read as
     * a form: the value carries its own affordance (a chevron or a toggle) instead of sitting
     * in a separate button column.
     */
    View valueRow(String name, String sub, String value, Runnable onClick, boolean last) {
        LinearLayout row = new LinearLayout(mActivity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(48));
        row.setPadding(0, dp(Theme.S4), 0, dp(Theme.S4));
        if (onClick != null) {
            row.setClickable(true);
            row.setBackground(touchable());
            row.setOnClickListener(v -> onClick.run());
        }

        LinearLayout text = new LinearLayout(mActivity);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(mActivity);
        t.setText(name);
        t.setTextColor(TEXT);
        t.setTextSize(Theme.T_TITLE);
        UiFont.apply(t, false);
        text.addView(t);

        if (sub != null) {
            TextView h = new TextView(mActivity);
            h.setText(sub);
            h.setTextColor(HINT);
            h.setTextSize(Theme.T_SUB);
            h.setLineSpacing(dp(1), 1f);
            text.addView(h);
        }
        row.addView(text);

        if (value != null) {
            TextView v = new TextView(mActivity);
            v.setText(value);
            v.setTextColor(onClick == null ? HINT : TEXT);
            v.setTextSize(Theme.T_BODY);
            v.setSingleLine(true);
            v.setGravity(Gravity.END);
            v.setPadding(dp(10), 0, 0, 0);
            UiFont.apply(v, false);
            row.addView(v);
        }
        if (onClick != null) {
            View more = Chrome.icon(mActivity, "right", 15, true, null);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    dp(15), dp(15));
            mlp.leftMargin = dp(Theme.S1);
            more.setLayoutParams(mlp);
            row.addView(more);
        }
        return cardRow(row, last);
    }

    /** A card row whose control is the sheet's own toggle, right-aligned. */
    View toggleCardRow(String name, String sub, boolean checked, Chrome.OnToggle on,
                       boolean last) {
        LinearLayout row = new LinearLayout(mActivity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(Theme.S4), 0, dp(Theme.S4));

        LinearLayout text = new LinearLayout(mActivity);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(mActivity);
        t.setText(name);
        t.setTextColor(TEXT);
        t.setTextSize(Theme.T_TITLE);
        UiFont.apply(t, false);
        text.addView(t);
        if (sub != null) {
            TextView h = new TextView(mActivity);
            h.setText(sub);
            h.setTextColor(HINT);
            h.setTextSize(Theme.T_SUB);
            text.addView(h);
        }
        row.addView(text);
        row.addView(Chrome.toggle(mActivity, checked, on));
        return cardRow(row, last);
    }

    /** A paragraph of gray text under the cards, where WT puts its explanatory notes. */
    void hint(LinearLayout parent, String text) {
        TextView t = new TextView(mActivity);
        t.setText(text);
        t.setTextColor(Theme.TEXT_FAINT);
        t.setTextSize(Theme.T_CAPTION);
        // 1.45 line spacing: a four-line note set solid reads as a wall, and these notes are
        // the only explanation the settings give for anything.
        t.setLineSpacing(dp(2.5f), 1.45f);
        t.setPadding(dp(4), dp(Theme.S2), dp(4), dp(Theme.S5));
        parent.addView(t);
    }

    TextView label(String text) {
        TextView t = new TextView(mActivity);
        t.setText(text);
        t.setTextColor(HINT);
        t.setTextSize(Theme.T_CAPTION);
        t.setPadding(0, dp(Theme.S3), 0, dp(2));
        return t;
    }

    EditText field(String value, String placeholder) {
        EditText f = new EditText(mActivity);
        f.setText(value);
        f.setSingleLine(true);
        f.setTextSize(Theme.T_BODY);
        f.setTypeface(UiFont.get(mActivity));
        f.setTextColor(TEXT);
        f.setHintTextColor(HINT);
        f.setHint(placeholder);
        return f;
    }

    // ------------------------------------------------------------------ dialogs

    /**
     * A one-line text prompt, used by the rows that hold a path or an address.
     *
     * <p>WT opens a file picker for the directory; a phone has no such picker that reaches
     * the Termux home, and the path is already the thing the user thinks in, so the field is
     * the path itself. Empty means "the daemon's default", which is why the hint says so.
     */
    void prompt(String title, String value, String placeholder, String noteText,
                java.util.function.Consumer<String> onOk) {
        // One prompt implementation for the whole app; see Dialog.prompt for the layout and
        // why the buttons are weighted.
        Dialog.prompt(mActivity, title, value, placeholder, true, noteText,
                AppStrings.s(R.string.i18n_0057), AppStrings.s(R.string.i18n_0323), onOk);
    }

    /** A dialog action: a label, a ripple, an accent fill for the default one. */
    View button(String label, boolean accent, final Runnable action) {
        TextView b = new TextView(mActivity);
        b.setText(label);
        b.setTextSize(Theme.T_TITLE);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(Theme.S4), dp(Theme.S4), dp(Theme.S4), dp(Theme.S4));
        UiFont.apply(b, accent);
        b.setTextColor(accent ? 0xffffffff : TEXT);
        b.setClickable(true);
        // The same minimums as Dialog's buttons: a settings prompt and a confirmation should
        // not be two different button systems.
        b.setMinWidth(dp(72));
        b.setMinHeight(dp(40));
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(accent ? accent() : CARD_HI);
        fill.setCornerRadius(dp(Theme.R_SM));
        b.setBackground(fill);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    // ------------------------------------------------------------------ helpers

    /** Accepts "#rrggbb", "rrggbb" and "#rgb"; returns null when it is not a colour. */
    static Integer parseHex(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() == 3) {
            t = "" + t.charAt(0) + t.charAt(0) + t.charAt(1) + t.charAt(1)
                    + t.charAt(2) + t.charAt(2);
        }
        if (t.length() != 6) return null;
        try {
            return 0xff000000 | Integer.parseInt(t, 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    View hairline(int leftInset, int rightInset) {
        View line = new View(mActivity);
        line.setBackgroundColor(HAIRLINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.7f)));
        lp.leftMargin = leftInset;
        lp.rightMargin = rightInset;
        line.setLayoutParams(lp);
        return line;
    }

    /** The platform ripple, so a tap is acknowledged without repainting the card. */
    Drawable touchable() {
        TypedValue tv = new TypedValue();
        if (mActivity.getTheme().resolveAttribute(
                android.R.attr.selectableItemBackground, tv, true)) {
            return mActivity.getDrawable(tv.resourceId);
        }
        return null;
    }

    /**
     * A NavigationView item in its selected state.
     *
     * <p>WinUI marks the current page with a filled plate, a 3dp accent bar down the left edge
     * and a subtle lift; the ripple is kept underneath so a tap still answers. The bar is the
     * part that matters - it is what makes "you are here" readable at the edge of vision, where
     * a fill difference alone is not.
     */
    Drawable selectedItem() {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(0x1AFFFFFF);
        fill.setCornerRadius(dp(Theme.R_SM));

        GradientDrawable bar = new GradientDrawable();
        bar.setColor(accent());
        bar.setCornerRadius(dp(1.5f));

        LayerDrawable layers = new LayerDrawable(new Drawable[]{fill, bar});
        layers.setLayerGravity(1, Gravity.START);
        layers.setLayerWidth(1, Math.max(2, dp(3)));

        Drawable ripple = touchable();
        if (ripple == null) return layers;
        return new LayerDrawable(new Drawable[]{layers, ripple});
    }

    /** The ripple, plus a quiet fill so the chosen cell is visible before it is touched. */
    Drawable touchableSelected() {
        Drawable base = touchable();
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(Theme.accentSoft(0x1f));
        fill.setCornerRadius(dp(Theme.R_SM));
        if (base == null) return fill;
        return new LayerDrawable(new Drawable[]{fill, base});
    }

    int dp(float v) {
        Resources r = mActivity.getResources();
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, r.getDisplayMetrics()));
    }

    /**
     * A list height that fits the screen it is on.
     *
     * <p>A fixed 340dp is right on a phone held upright and wrong twice elsewhere: on a tablet
     * it leaves two thirds of the dialog empty, and in landscape - where the window is often
     * half the height - it runs past the bottom and the buttons are off screen. The cap is the
     * smaller of the preferred height and most of what is actually available.
     */
    int listHeight(float preferredDp, float fraction) {
        int available = mActivity.getResources().getDisplayMetrics().heightPixels;
        return Math.min(dp(preferredDp), Math.round(available * fraction));
    }
}
