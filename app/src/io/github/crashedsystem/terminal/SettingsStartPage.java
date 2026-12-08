package io.github.crashedsystem.terminal;

import android.widget.LinearLayout;

/**
 * WT's 시작 page: rows that mostly name a default and show its value on the right.
 *
 * <p>The two rows that hold a value open a one-line prompt instead of a picker, because the
 * value is a path and the path is already the thing the user thinks in. See
 * {@link SettingsUi#prompt}.
 */
final class SettingsStartPage extends SettingsPage {

    SettingsStartPage(SettingsSheet sheet) {
        super(sheet);
    }

    @Override
    void build(LinearLayout col) {
        LinearLayout card = ui.card(col);

        // The profile row was display-only: onClick was null, and valueRow makes a null row
        // unclickable. So "the default profile" was the one setting on this page that could
        // not be changed, from a page whose whole purpose is changing the defaults. It now
        // leads to the profile editor - the place a default is actually chosen.
        // A prompt that renames the default profile. It used to be a constant, so the row
        // said "bash" and every fresh tab was "bash 1" even after the shell was changed to
        // zsh - the name had nowhere to live. It is a preference now, and this is the row.
        card.addView(ui.valueRow(AppStrings.s(R.string.i18n_0308), AppStrings.s(R.string.i18n_0309),
                Profiles.defaultName(host.prefs().defaultProfileName(), host.prefs().startShell()), this::editDefaultProfileName, false));
        card.addView(ui.valueRow(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0310), io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0311),
                host.startDir().isEmpty() ? io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0312) : host.startDir(),
                this::editStartDir, false));
        card.addView(ui.valueRow(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0313), io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0314),
                host.startShell().isEmpty() ? io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0315) : host.startShell(),
                this::editStartShell, false));
        card.addView(ui.toggleCardRow(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0316), io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0317),
                host.keyboardOnStart(), host::onKeyboardOnStart, true));

        ui.hint(col, io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0318)
                + io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0319));
    }

    /** Rename the default profile; an empty name restores the built-in one. */
    private void editDefaultProfileName() {
        ui.prompt(AppStrings.s(R.string.i18n_0308),
                host.prefs().defaultProfileName(), null,
                AppStrings.s(R.string.i18n_0426),
                v -> {
                    host.onDefaultProfileName(v);
                    render();
                });
    }

    private void editStartDir() {
        ui.prompt(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0310), host.startDir(), "/data/data/com.termux/files/home",
                io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0320)
                        + io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0321),
                v -> {
                    host.onStartDir(v);
                    render();
                });
    }

    /**
     * Pick the shell from what is installed.
     *
     * <p>Not a text field: the value is an absolute path under Termux's prefix, and a user who
     * wants zsh should not have to type it. A wrong path is silent - the daemon falls back to
     * its default - which made the old field look broken rather than strict.
     */
    /**
     * The shell is typed, not picked.
     *
     * <p>The picker version asked the daemon which shells it could run, which meant a socket
     * round trip per candidate and a cached answer that went stale when a shell was installed
     * or removed. It also made the app responsible for the daemon's opinion. A field that
     * takes an absolute path is honest: the daemon falls back to its default if the path is
     * wrong, and that is the same rule it applies to any client.
     */
    private void editStartShell() {
        ui.prompt(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0313), host.startShell(), "/data/data/com.termux/files/usr/bin/bash",
                io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0322),
                v -> {
                    host.onStartShell(v);
                    render();
                });
    }
}
