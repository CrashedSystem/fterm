package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The rows of a profile's appearance editor.
 *
 * <p>Each row names a setting, shows its current value - "follow the app" when the profile
 * does not override it - and opens a picker. Ten of them written out inline, as the first two
 * were, is four hundred lines of the same eleven lines; this is that shape once.
 *
 * <p>The value column always says what will happen, never just "unset". A profile row that
 * reads "font size: -1" is a leak of the encoding; "follow the app (12dp)" is the answer to
 * the question the user is asking.
 */
final class LookRows {

    /** What a row's value text says when the profile does not override the setting. */
    static String follow(String appValue) {
        return AppStrings.s(R.string.i18n_0423) + "  ·  " + appValue;
    }

    private LookRows() {
    }

    /** The row itself: a title, a value under it, and a tap target across the width. */
    static LinearLayout row(Activity activity, SettingsUi ui, String title,
                            final TextView[] out) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ui.dp(Theme.S3), 0, ui.dp(Theme.S3));
        row.setClickable(true);
        row.setBackground(ui.touchable());

        LinearLayout text = new LinearLayout(activity);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(activity);
        t.setText(title);
        t.setTextColor(ui.TEXT);
        t.setTextSize(Theme.T_BODY);
        text.addView(t);

        TextView value = new TextView(activity);
        value.setTextColor(ui.HINT);
        value.setTextSize(Theme.T_SUB);
        text.addView(value);
        row.addView(text);

        if (out != null && out.length > 0) out[0] = value;
        return row;
    }

    /**
     * A list picker: a title, a "follow" entry, then the given choices.
     *
     * <p>The follow entry is first and its value is the sentinel, so "follow the app" is one
     * tap away from anywhere - which is what makes these settings safe to experiment with.
     *
     * @param labels   the choices, in display order
     * @param values   the sentinel each choice stores; must be the same length
     * @param current  the value in effect, matched against {@code values}
     */
    static void pick(final Activity activity, final SettingsUi ui, String title,
                     final java.util.List<String> labels, final java.util.List<Integer> values,
                     int current, final java.util.function.IntConsumer onPick) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        final android.app.Dialog[] dialog = new android.app.Dialog[1];

        int checked = Math.max(0, values.indexOf(current));
        for (int i = 0; i < labels.size(); i++) {
            final int value = values.get(i);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ui.dp(Theme.S3), ui.dp(Theme.S4), ui.dp(Theme.S3), ui.dp(Theme.S4));
            row.setBackground(i == checked ? ui.selectedItem() : ui.touchable());
            row.setClickable(true);

            TextView t = new TextView(activity);
            t.setText(labels.get(i));
            t.setTextColor(ui.TEXT);
            t.setTextSize(Theme.T_TITLE);
            t.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(t);
            if (i == checked) row.addView(Chrome.icon(activity, "check", 16, false, null));

            row.setOnClickListener(v -> {
                if (dialog[0] != null) dialog[0].dismiss();
                onPick.accept(value);
            });
            box.addView(row);
        }

        android.widget.ScrollView sv = new android.widget.ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);

        dialog[0] = Dialog.sheet(activity, title, sv, true);
        dialog[0].show();
        Dialog.fitHeight(activity, dialog[0], 0.7f);
    }

    /**
     * The same picker for a setting whose choices are strings, such as a colour.
     *
     * <p>Kept separate rather than boxing every string: a colour is read and written as a
     * hex string in the editor, and converting it to an int and back only to satisfy one
     * signature would be a place for a bug.
     */
    static void pickStrings(final Activity activity, final SettingsUi ui, String title,
                            final java.util.List<String> labels,
                            final java.util.List<String> values, String current,
                            final java.util.function.Consumer<String> onPick) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        final android.app.Dialog[] dialog = new android.app.Dialog[1];

        int checked = Math.max(0, values.indexOf(current));
        for (int i = 0; i < labels.size(); i++) {
            final String value = values.get(i);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ui.dp(Theme.S3), ui.dp(Theme.S4), ui.dp(Theme.S3), ui.dp(Theme.S4));
            row.setBackground(i == checked ? ui.selectedItem() : ui.touchable());
            row.setClickable(true);

            TextView t = new TextView(activity);
            t.setText(labels.get(i));
            t.setTextColor(ui.TEXT);
            t.setTextSize(Theme.T_TITLE);
            t.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(t);
            if (i == checked) row.addView(Chrome.icon(activity, "check", 16, false, null));

            row.setOnClickListener(v -> {
                if (dialog[0] != null) dialog[0].dismiss();
                onPick.accept(value);
            });
            box.addView(row);
        }

        android.widget.ScrollView sv = new android.widget.ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);

        dialog[0] = Dialog.sheet(activity, title, sv, true);
        dialog[0].show();
        Dialog.fitHeight(activity, dialog[0], 0.7f);
    }
}
