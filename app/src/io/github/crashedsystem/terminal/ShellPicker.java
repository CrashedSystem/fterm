package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Picking a shell, from the ones this device can actually run.
 *
 * <p>Three ways to answer "is zsh installed" were available and none worked by itself:
 *
 * <ul>
 *   <li><b>The filesystem.</b> Termux's prefix is {@code 0700} and owned by Termux, so from
 *       this app's sandbox {@code File.canExecute()} is false for bash itself. The first
 *       version filtered candidates this way and the list came out empty.</li>
 *   <li><b>The daemon.</b> It knows, but only by being asked to open a session, and the
 *       protocol has no "list shells" frame. Adding one means every user must update
 *       {@code ftermd} before the picker works.</li>
 *   <li><b>Asking.</b> The daemon answers {@code E_SPAWN} when it cannot run a shell, which is
 *       an answer the app can already read. One probe per candidate on first use, cached.</li>
 * </ul>
 *
 * <p>The third is what this uses. The list therefore begins with only the daemon's default,
 * fills in after the first probe, and a shell installed later appears on the next probe - which
 * the refresh row at the bottom triggers, because a picker that can only ever shrink is worse
 * than no picker.
 */
final class ShellPicker {

    private ShellPicker() {
    }

    /**
     * Show the picker.
     *
     * @param host   the daemon, so the probe can run without the activity being involved
     * @param prefs  where the probe result is remembered
     * @param current the stored path, or empty for the daemon's own default
     * @param onPick called with the chosen path, or "" for the default
     */
    static void pick(final Activity activity, final SettingsUi ui, final Prefs prefs,
                     final SettingsSheet.Host host, String current,
                     final java.util.function.Consumer<String> onPick) {
        final List<String> paths = new ArrayList<>();
        final List<String> names = new ArrayList<>();

        names.add(AppStrings.s(R.string.i18n_0315));
        paths.add("");
        for (String name : Shells.known(prefs)) {
            names.add(name);
            paths.add(Shells.BIN + name);
        }

        // The stored value may be a shell the probe has not seen - a custom build, or one
        // installed after the last probe. It is shown at the top so the current choice is
        // never invisible.
        if (!current.isEmpty() && !paths.contains(current)) {
            names.add(new File(current).getName());
            paths.add(current);
        }

        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        final android.app.Dialog[] dialog = new android.app.Dialog[1];
        int checked = Math.max(0, paths.indexOf(current));
        for (int i = 0; i < names.size(); i++) {
            col.addView(row(activity, ui, names.get(i), paths.get(i), i == checked,
                    paths.get(i), value -> {
                        if (dialog[0] != null) dialog[0].dismiss();
                        onPick.accept(value);
                    }));
        }

        // Re-probe. This is the only way a newly installed shell appears, since nothing on the
        // device can tell the app that a package was installed.
        col.addView(refreshRow(activity, ui, prefs, host, dialog));

        ScrollView sv = new ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(col, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog[0] = Dialog.sheet(activity, AppStrings.s(R.string.i18n_0313), sv, true);
        dialog[0].show();
        Dialog.fitHeight(activity, dialog[0], 0.7f);
    }

    /** Run the probe again, then reopen the list with whatever it found. */
    private static View refreshRow(final Activity activity, final SettingsUi ui,
                                   final Prefs prefs, final SettingsSheet.Host host,
                                   final android.app.Dialog[] dialog) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(ui.dp(Theme.S3), ui.dp(Theme.S4), ui.dp(Theme.S3), ui.dp(Theme.S4));
        row.setBackground(ui.touchable());
        row.setClickable(true);

        final TextView label = new TextView(activity);
        label.setText(AppStrings.s(R.string.i18n_0417));
        label.setTextColor(ui.accent());
        label.setTextSize(Theme.T_BODY_SMALL);
        label.setPadding(ui.dp(4), 0, 0, 0);
        row.addView(label);

        row.setOnClickListener(v -> {
            label.setText(AppStrings.s(R.string.i18n_0418));
            row.setEnabled(false);
            ShellProbe.run(new ShellProbe.Target(host.daemonHost(), host.daemonPort(),
                    host.daemonToken()), Shells.emptyResult(), usable -> {
                Shells.remember(prefs, usable);
                activity.runOnUiThread(() -> {
                    if (dialog[0] != null) dialog[0].dismiss();
                    // Reopening is the honest redraw: the list is built from the store, so
                    // there is nothing to patch in place.
                    pick(activity, ui, prefs, host, prefs.startShell(), v2 -> { });
                });
            });
        });
        return row;
    }

    /** One shell: its name, its path, and a mark on the current one. */
    private static View row(final Activity activity, final SettingsUi ui, final String name,
                            final String path, boolean selected, final String value,
                            final java.util.function.Consumer<String> onPick) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(ui.dp(Theme.S3), ui.dp(Theme.S4), ui.dp(Theme.S3), ui.dp(Theme.S4));
        row.setBackground(selected ? ui.selectedItem() : ui.touchable());
        row.setClickable(true);

        LinearLayout text = new LinearLayout(activity);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(activity);
        t.setText(name);
        t.setTextColor(ui.TEXT);
        t.setTextSize(Theme.T_TITLE);
        UiFont.apply(t, selected);
        text.addView(t);

        TextView sub = new TextView(activity);
        sub.setText(path.isEmpty() ? AppStrings.s(R.string.i18n_0416) : path);
        sub.setTextColor(ui.HINT);
        sub.setTextSize(Theme.T_CAPTION);
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        text.addView(sub);
        row.addView(text);

        row.setOnClickListener(v -> onPick.accept(value));
        return row;
    }
}
