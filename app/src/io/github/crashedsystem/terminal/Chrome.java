package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Windows Terminal-shaped chrome: the command palette, the icon strip, and the row/plate
 * primitives the settings sheet shares.
 *
 * <p>Windows Terminal is the reference not because of its colours but because of three
 * decisions it makes that a phone terminal usually gets wrong: commands are a searchable list
 * rather than a nest of menus, chrome is monochrome line art rather than coloured emoji, and
 * settings are a flat sheet of labelled rows rather than a second app.
 *
 * <p>Extracted from MainActivity for the same reason KeyBar and SettingsSheet were: the
 * activity is a coordinator and this is presentation.
 */
final class Chrome {

    /** What a palette entry does. Kept out of the palette so the list stays data. */
    interface Commands {
        void newTab();
        void closeTab();
        void renameTab();
        void nextTab();
        void paste();
        void copy();
        void biggerFont();
        void smallerFont();
        void settings();
        void toggleKeyboard();
        void palette();
        void about();

        /** The user's profiles, in menu order. Never null. */
        java.util.List<Profiles.Profile> profiles();

        /** Open a tab from a profile. */
        void openProfile(Profiles.Profile profile);

        /** The settings page that edits profiles. */
        void manageProfiles();

        /** Open the find bar over the terminal. */
        void find();

        /** The activity's store, for the default profile's name. */
        Prefs prefs();
    }

    /** One palette entry: the label shown, and the action it carries. */
    private static final class Entry {
        final String label;
        final Runnable action;
        Entry(String label, Runnable action) { this.label = label; this.action = action; }
        @Override public String toString() { return label; }
    }

    private final Activity mActivity;
    private final Commands mCommands;

    /** The palette while it is on screen, so a rotation can re-size it; null when closed. */
    private android.app.Dialog mPalette;

    Chrome(Activity activity, Commands commands) {
        mActivity = activity;
        mCommands = commands;
    }

    /** What a rename dialog hands back once the user accepts a name. */
    interface NameInput {
        void onName(String name);
    }

    /**
     * WT's "Rename tab" dialog.
     *
     * <p>A dialog rather than an in-place editor because a tab's title is the shell's until
     * the user overrides it, and an inline field would have to fight the OSC title for the
     * same row. What the new name means to the tab is the caller's business.
     */
    static void renameTab(Activity activity, String current, final NameInput apply) {
        // The app's own prompt, not an AlertDialog: this was the last platform dialog in the
        // chrome, and over Mica its OneUI card read as a prompt from another app.
        Dialog.prompt(activity, AppStrings.s(R.string.i18n_0056), current, null, false, null,
                AppStrings.s(R.string.i18n_0424), null, apply::onName);
    }

    /** Re-apply the palette's window size after the window changed (rotation, DeX resize). */
    void relayout() {
        if (mPalette != null && mPalette.isShowing()) DialogSize.palette(mPalette, mActivity);
    }

    /**
     * The command palette.
     *
     * <p>Usable with no keyboard at all, which is the only state a phone terminal spends most of
     * its time in: one full-height list of tall rows, always visible, and the search box is
     * optional - it does not take focus when the palette opens, so ignoring it runs the whole
     * palette by thumb. The earlier version put a focused {@link EditText} on top, so opening
     * the palette always raised the IME over the list it was meant to filter.
     */
    void palette() {
        final Entry[] entries = {
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0059), mCommands::newTab),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0060), mCommands::closeTab),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0061), mCommands::renameTab),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0062), mCommands::nextTab),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0032), mCommands::paste),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0031), mCommands::copy),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0063), mCommands::find),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0064), mCommands::biggerFont),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0065), mCommands::smallerFont),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0066), mCommands::settings),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0067), mCommands::toggleKeyboard),
                new Entry(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0024), mCommands::about),
        };

        final android.widget.ArrayAdapter<Entry> adapter =
                new android.widget.ArrayAdapter<Entry>(mActivity,
                        android.R.layout.simple_list_item_1, entries) {
                    @Override
                    public View getView(int position, View convertView, ViewGroup parent) {
                        TextView row = (TextView) super.getView(position, convertView, parent);
                        // The platform's simple_list_item_1 is the theme's face, size and ink.
                        // Inside this plate that is a second visual language, so the three are
                        // set here: the same face the menus use, a row height that gives the
                        // list air, and the sheet's own text colour.
                        row.setTextSize(Theme.T_TITLE);
                        row.setTextColor(TEXT);
                        row.setPadding(dp(mActivity, Theme.S5 + 2), dp(mActivity, Theme.S5),
                                dp(mActivity, Theme.S5 + 2), dp(mActivity, Theme.S5));
                        row.setSingleLine(true);
                        row.setEllipsize(android.text.TextUtils.TruncateAt.END);
                        UiFont.apply(row, false);
                        return row;
                    }
                };
        final android.widget.ListView list = new android.widget.ListView(mActivity);
        list.setAdapter(adapter);
        list.setDividerHeight(0);
        list.setPadding(0, dp(mActivity, 2), 0, dp(mActivity, 2));

        final EditText filter = new EditText(mActivity);
        filter.setHint(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0068));
        filter.setSingleLine(true);
        filter.setTextSize(Theme.T_BODY);
        filter.setTextColor(TEXT);
        filter.setHintTextColor(HINT);
        filter.setBackground(null);
        filter.setPadding(dp(mActivity, Theme.S5 + 2), dp(mActivity, Theme.S4), dp(mActivity, Theme.S5 + 2),
                dp(mActivity, Theme.S4));
        // Focusable by touch, not by default: the list is the primary surface. WT's palette
        // does focus its box, but WT always has a keyboard; here focusing it would raise the
        // IME over the list.
        filter.setFocusableInTouchMode(true);
        filter.setFocusable(false);
        filter.addTextChangedListener(new android.text.TextWatcher() {
            public void afterTextChanged(android.text.Editable e) {
                adapter.getFilter().filter(e.toString());
            }
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
        });

        LinearLayout box = new LinearLayout(mActivity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(plate(mActivity, SHEET_BG, Theme.R_LG));
        box.setPadding(0, dp(mActivity, Theme.S2), 0, 0);
        box.addView(filter, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View filterRule = new View(mActivity);
        filterRule.setBackgroundColor(HAIRLINE);
        box.addView(filterRule, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(mActivity, 0.8f))));

        box.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final android.app.Dialog dialog = new android.app.Dialog(mActivity);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(box);
        dialog.setCanceledOnTouchOutside(true);

        list.setOnItemClickListener((parent, view, position, id) -> {
            Entry e = adapter.getItem(position);
            dialog.dismiss();
            if (e != null) e.action.run();
        });

        dialog.show();
        mPalette = dialog;
        // The window is what gives the list its height; without this it collapses to a stub in
        // the middle of the screen and the rows at the bottom are unreachable. The width is
        // capped as well, so a 12" screen gets a column of commands instead of a list whose
        // labels sit at the far left of a metre of empty space.
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            // Translucent, so the palette's own rounded plate is the surface on screen.
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
        }
        DialogSize.palette(dialog, mActivity);
    }

    // ------------------------------------------------------------------ dropdown

    /**
     * One row of the dropdown: glyph, name, and the shortcut right-aligned.
     *
     * <p>This is the piece of Windows Terminal the app was imitating badly. The old menu was a
     * platform {@link android.widget.PopupMenu} filled with strings that padded the shortcut
     * into the label with spaces - so the "column" was however many spaces happened to fit,
     * nothing was aligned, the glyphs were missing, and the section separators were dropped
     * outright (they appeared in the array and were skipped when building the menu). What makes
     * the WT menu read as one surface is exactly the three things that were lost: a glyph per
     * row, a shortcut column that really lines up, and hairlines between groups.
     */
    static final class Row {
        final String glyph;
        final String label;
        final String shortcut;
        final Runnable action;
        /** A rule instead of a row: the divider between groups. */
        final boolean divider;

        Row(String glyph, String label, String shortcut, Runnable action, boolean divider) {
            this.glyph = glyph;
            this.label = label;
            this.shortcut = shortcut;
            this.action = action;
            this.divider = divider;
        }

        static Row of(String glyph, String label, String shortcut, Runnable action) {
            return new Row(glyph, label, shortcut, action, false);
        }

        static Row rule() {
            return new Row(null, null, null, null, true);
        }
    }

    /**
     * The tab bar's dropdown, shaped like WT's: a profile block, then commands, then settings.
     *
     * <p>Shortcut labels are shown even though a phone has no control key for most of them, and
     * that is deliberate - they are the vocabulary of the desktop terminal, and a phone terminal
     * that never mentions them cannot teach its own gestures. Tapping a row is the primary path;
     * the hints are secondary.
     */
    /**
     * The menu a long-pressed tab opens.
     *
     * <p>Drawn with the same rows, plate and divider as {@link #menu(View)}: a tab menu that
     * used the platform's AlertDialog list was a second visual language in the same app, and
     * the one thing a menu must not do is look like it came from somewhere else.
     *
     * @param title  the tab's own title, used as the plate's heading
     * @param rows   the entries, already filtered by the caller to those that apply
     */
    void tabMenu(String title, final Row[] rows) {
        LinearLayout list = new LinearLayout(mActivity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(mActivity, Theme.S1), 0, dp(mActivity, Theme.S1));
        list.setBackground(plate(mActivity, SHEET_BG, Theme.R_LG));

        final android.app.Dialog dialog = new android.app.Dialog(mActivity);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        TextView heading = new TextView(mActivity);
        heading.setText(title);
        heading.setTextSize(Theme.T_CAPTION);
        heading.setTextColor(HINT);
        heading.setSingleLine(true);
        heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.setPadding(dp(mActivity, 12), dp(mActivity, 8), dp(mActivity, 12),
                dp(mActivity, 6));
        UiFont.apply(heading, true);
        list.addView(heading);
        list.addView(rule());

        for (Row r : rows) list.addView(menuRow(r, dialog));

        dialog.setContentView(list);
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();

        // Centred, not hung off the tab: the tab is somewhere along a scrolling strip, and a
        // dropdown anchored to it would open off-screen for the first and last tabs.
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            w.setLayout(dp(mActivity, 240), ViewGroup.LayoutParams.WRAP_CONTENT);
            android.view.WindowManager.LayoutParams lp = w.getAttributes();
            lp.gravity = Gravity.CENTER;
            w.setAttributes(lp);
        }
    }

    /** A divider, the same one the dropdown uses between groups. */
    private View rule() {
        View line = new View(mActivity);
        line.setBackgroundColor(HAIRLINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(mActivity, 0.8f)));
        lp.leftMargin = dp(mActivity, 10);
        lp.rightMargin = dp(mActivity, 10);
        lp.topMargin = dp(mActivity, 4);
        lp.bottomMargin = dp(mActivity, 4);
        line.setLayoutParams(lp);
        return line;
    }

    void menu(View anchor) {
        final Row[] rows = {
                Row.of("terminal", AppStrings.s(R.string.menu_new_tab), "Ctrl+Shift+T", mCommands::newTab),
                Row.of("pencil", AppStrings.s(R.string.menu_rename_tab), null, mCommands::renameTab),
                Row.of("close", AppStrings.s(R.string.menu_close_tab), "Ctrl+Shift+W", mCommands::closeTab),
                Row.rule(),
                Row.of("clipboard", AppStrings.s(R.string.menu_paste), "Ctrl+Shift+V", mCommands::paste),
                Row.of("copy", AppStrings.s(R.string.menu_copy), "Ctrl+Shift+C", mCommands::copy),
                Row.of("search", AppStrings.s(R.string.menu_find), "Ctrl+Shift+F", mCommands::find),
                Row.rule(),
                Row.of("gear", AppStrings.s(R.string.menu_settings), "Ctrl+,", mCommands::settings),
                Row.of("terminal", AppStrings.s(R.string.menu_palette), "Ctrl+Shift+P", mCommands::palette),
                Row.of("info", AppStrings.s(R.string.menu_about), null, mCommands::about),
        };

        LinearLayout list = new LinearLayout(mActivity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(mActivity, Theme.S1), 0, dp(mActivity, Theme.S1));
        list.setBackground(plate(mActivity, SHEET_BG, Theme.R_LG));

        final android.app.Dialog dialog = new android.app.Dialog(mActivity);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        // WT's dropdown starts with the profile, not with commands: the first thing under the
        // tab bar is the thing a tab IS. The default profile is always first; the user's own
        // follow, which is what makes an ssh profile one tap from the tab bar.
        list.addView(profileRow(dialog, null));
        java.util.List<Profiles.Profile> profiles = mCommands.profiles();
        for (Profiles.Profile p : profiles) list.addView(profileRow(dialog, p));
        list.addView(profileRow(dialog, MANAGE));

        View firstRule = new View(mActivity);
        firstRule.setBackgroundColor(HAIRLINE);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(mActivity, 0.8f)));
        flp.topMargin = dp(mActivity, 3);
        flp.bottomMargin = dp(mActivity, 3);
        firstRule.setLayoutParams(flp);
        list.addView(firstRule);

        for (Row r : rows) {
            if (r.divider) {
                View line = new View(mActivity);
                line.setBackgroundColor(HAIRLINE);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(mActivity, 0.8f)));
                lp.leftMargin = dp(mActivity, 10);
                lp.rightMargin = dp(mActivity, 10);
                lp.topMargin = dp(mActivity, 4);
                lp.bottomMargin = dp(mActivity, 4);
                line.setLayoutParams(lp);
                list.addView(line);
                continue;
            }
            list.addView(menuRow(r, dialog));
        }

        dialog.setContentView(list);
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();

        android.view.Window w = dialog.getWindow();
        if (w != null) {
            // Translucent so the sheet's own rounded plate is the visible surface, and the
            // terminal stays readable behind it.
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            w.setLayout(dp(mActivity, 260), ViewGroup.LayoutParams.WRAP_CONTENT);
            // Just under the chevron that opened it, right-aligned like a dropdown hangs off
            // its button. WT's flyout opens below the split button's arrow, not at the screen
            // edge, so the sheet stays where the finger already is.
            android.view.WindowManager.LayoutParams lp = w.getAttributes();
            lp.gravity = Gravity.TOP | Gravity.END;
            lp.x = dp(mActivity, 4);
            lp.y = dp(mActivity, 42);
            w.setAttributes(lp);
        }
    }

    /**
     * WT's profile block: a glyph plate, the profile's name, and the shell it runs.
     *
     * <p>It is not a command. It is the header of the dropdown - the answer to "which profile am
     * I tabbing into" - so it is drawn with a filled plate rather than a row ripple, and it
     * closes the menu without doing anything.
     */
    /**
     * A sentinel profile that opens the editor instead of a tab.
     *
     * <p>Its name is deliberately blank: this is a static field, so anything translated here
     * would be captured when the class is first loaded, and the row would keep the language
     * the app started in after the user changed it. The label is looked up at draw time in
     * {@link #profileRow}.
     */
    private static final Profiles.Profile MANAGE =
            new Profiles.Profile("", "", "", "");

    private View profileRow(final android.app.Dialog dialog, final Profiles.Profile profile) {
        LinearLayout row = new LinearLayout(mActivity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        // The same 12dp gutter and 44dp height as a command row, so the profile block and
        // the commands below it line up on the icon column instead of being two lists that
        // happen to share a dialog.
        row.setPadding(dp(mActivity, Theme.S5), 0, dp(mActivity, Theme.S5), 0);
        row.setMinimumHeight(dp(mActivity, 52));
        row.setClickable(true);
        android.util.TypedValue rtv = new android.util.TypedValue();
        if (mActivity.getTheme().resolveAttribute(
                android.R.attr.selectableItemBackground, rtv, true)) {
            row.setBackgroundResource(rtv.resourceId);
        }
        row.setOnClickListener(v -> {
            dialog.dismiss();
            if (profile == MANAGE) mCommands.manageProfiles();
            else mCommands.openProfile(profile);
        });

        android.widget.ImageView plate = new android.widget.ImageView(mActivity);
        // The profile's own mark when it has one: a profile is exactly the thing worth
        // marking, and an ssh glyph on an opencode profile is the wrong signal. "프로필 관리"
        // and the default profile have no stored icon, so they keep their glyphs.
        String mark = profile == null ? "terminal"
                : profile == MANAGE ? "pencil"
                : profile.icon == null || profile.icon.isEmpty() ? "ssh" : profile.icon;
        plate.setImageDrawable(TabIcons.isGlyph(mark) ? new Glyph(mark, ICON)
                : new Glyph("terminal", ICON));
        plate.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        plate.setBackground(plate(mActivity, CARD_HI, 9));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                dp(mActivity, 34), dp(mActivity, 34));
        plp.rightMargin = dp(mActivity, Theme.S3 + 4);
        // 8dp of inset in a 34dp plate leaves an 18dp glyph: at 6dp in 28dp the mark was
        // 16dp inside a box only slightly larger, which is why the icons looked blurred
        // into their squares rather than sitting on them.
        plate.setPadding(dp(mActivity, 8), dp(mActivity, 8), dp(mActivity, 8),
                dp(mActivity, 8));
        plate.setLayoutParams(plp);
        row.addView(plate);

        LinearLayout text = new LinearLayout(mActivity);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView name = new TextView(mActivity);
        name.setText(profile == null ? Profiles.defaultName(mCommands.prefs().defaultProfileName(),
                mCommands.prefs().startShell())
                : profile == MANAGE ? AppStrings.s(R.string.profiles_manage)
                : profile.name.isEmpty() ? AppStrings.s(R.string.profile_unnamed) : profile.name);
        name.setTextColor(TEXT);
        name.setTextSize(Theme.T_TITLE);
        UiFont.apply(name, true);
        text.addView(name);
        TextView sub = new TextView(mActivity);
        // The default row's second line is what "+" will actually do: the configured shell and
        // directory, or the daemon's own when neither is set. It was the literal "Termux ·
        // bash -l", so the row kept saying bash after the shell had been changed to zsh - the
        // one row whose job is to answer "what does + open" answered with a constant.
        sub.setText(profile == null ? defaultProfileLine()
                : profile == MANAGE ? AppStrings.s(R.string.profile_edit_used_by_tabs)
                : profile.subtitle().isEmpty() ? AppStrings.s(R.string.profile_default_shell) : profile.subtitle());
        sub.setTextColor(HINT);
        sub.setTextSize(Theme.T_CAPTION);
        text.addView(sub);
        row.addView(text);

        return row;
    }

    /**
     * What the default profile will open: the shell, and the directory if one is set.
     *
     * <p>Built from the same preferences {@link MainActivity#openSession} reads, so the row
     * cannot describe something the tab will not do.
     */
    private String defaultProfileLine() {
        Prefs prefs = mCommands.prefs();
        String shell = prefs.startShell();
        String dir = prefs.startDir();
        String base = shell.isEmpty()
                ? AppStrings.s(R.string.i18n_0315)
                : new java.io.File(shell).getName();
        if (dir.isEmpty()) return base;
        String home = "/data/data/com.termux/files/home";
        return base + "  \u00b7  " + (dir.startsWith(home) ? "~" + dir.substring(home.length()) : dir);
    }

    /** Glyph, name, and the shortcut in its own right-aligned column. */
    private View menuRow(Row r, android.app.Dialog dialog) {
        LinearLayout row = new LinearLayout(mActivity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(mActivity, Theme.S5), 0, dp(mActivity, Theme.S5), 0);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(mActivity, 44)));
        // Platform ripple, so a tap is acknowledged; the sheet keeps its own surface colour.
        android.util.TypedValue tv = new android.util.TypedValue();
        if (mActivity.getTheme().resolveAttribute(
                android.R.attr.selectableItemBackground, tv, true)) {
            row.setBackgroundResource(tv.resourceId);
        }
        row.setClickable(true);
        row.setOnClickListener(v -> {
            dialog.dismiss();
            r.action.run();
        });

        // A fixed 24dp slot for every row, so the labels form one column whatever glyph is
        // in front of them. The previous version added each glyph at its own size and let the
        // label margin do the aligning, which left a ragged edge down the list.
        FrameLayout slot = new FrameLayout(mActivity);
        slot.setLayoutParams(new LinearLayout.LayoutParams(dp(mActivity, 24), dp(mActivity, 24)));
        View glyph = icon(mActivity, r.glyph, 19, true, null);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(dp(mActivity, 19), dp(mActivity, 19));
        glp.gravity = Gravity.CENTER;
        slot.addView(glyph, glp);
        row.addView(slot);

        TextView label = new TextView(mActivity);
        label.setText(r.label);
        label.setTextSize(Theme.T_TITLE);
        label.setTextColor(TEXT);
        label.setSingleLine(true);
        UiFont.apply(label, false);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelLp.leftMargin = dp(mActivity, Theme.S4 + 4);
        label.setLayoutParams(labelLp);
        row.addView(label);

        TextView hint = new TextView(mActivity);
        hint.setText(r.shortcut == null ? "" : r.shortcut);
        hint.setTextSize(Theme.T_SUB);
        hint.setTextColor(Theme.TEXT_FAINT);
        hint.setSingleLine(true);
        UiFont.apply(hint, false);
        hint.setGravity(Gravity.END);
        row.addView(hint);

        return row;
    }

    // ------------------------------------------------------------------ controls

    /**
     * WT's toggle: a small track with a sliding thumb, accent-filled when on.
     *
     * <p>The platform {@link android.widget.Switch} is a OneUI-styled control: its off state
     * draws a dark grey track on a dark grey sheet, which on this device rendered as a black
     * dot - three invisible toggles in the settings list. WT's own toggle is deliberately
     * low-contrast when off and clearly accent-coloured when on, and it is small, so it reads
     * as a value rather than as a button competing with the row.
     */
    static View toggle(Context context, boolean checked, final OnToggle on) {
        final int TRACK_W = 36, TRACK_H = 20, THUMB = 16;
        final boolean[] state = {checked};

        final android.widget.ImageView v = new android.widget.ImageView(context);
        final android.graphics.drawable.GradientDrawable track =
                new android.graphics.drawable.GradientDrawable();
        final android.graphics.drawable.GradientDrawable thumb =
                new android.graphics.drawable.GradientDrawable();
        track.setCornerRadius(TRACK_H / 2f * context.getResources().getDisplayMetrics().density);
        thumb.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        thumb.setColor(0xffffffff);

        final int w = dp(context, TRACK_W), h = dp(context, TRACK_H);
        final int pad = dp(context, 2);
        v.setLayoutParams(new LinearLayout.LayoutParams(w, h));
        v.setPadding(0, 0, 0, 0);
        v.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
        v.setClickable(true);
        v.setFocusable(false);

        // The thumb's travel is animated by moving the layer's inset, not the view: the view
        // is the whole switch and has to stay put. A ValueAnimator from 0 to 1 drives both the
        // position and the track's colour between the two states, so a flip of the switch is
        // one continuous movement instead of a jump followed by a colour.
        final float[] progress = {checked ? 1f : 0f};
        final int thumbSize = dp(context, THUMB);
        final int top = (h - thumbSize) / 2;

        final android.animation.ValueAnimator anim =
                android.animation.ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(Motion.DURATION_STATE);
        anim.setInterpolator(Motion.STANDARD);
        anim.addUpdateListener(a -> {
            progress[0] = (float) a.getAnimatedValue();
            paintToggle(context, v, track, thumb, w, h, pad, thumbSize, top, progress[0]);
        });

        paintToggle(context, v, track, thumb, w, h, pad, thumbSize, top, progress[0]);

        v.setOnClickListener(x -> {
            state[0] = !state[0];
            anim.cancel();
            // From the current position, so a double tap reverses mid-travel rather than
            // restarting from the far end.
            anim.setFloatValues(progress[0], state[0] ? 1f : 0f);
            anim.start();
            on.on(state[0]);
        });
        return v;
    }

    /**
     * Paint a toggle at {@code t} between off (0) and on (1).
     *
     * <p>The track's colour is blended between the two states rather than switched at the
     * half-way point: a toggle that turns blue only when the thumb arrives looks like two
     * independent things changing, and the colour is most of the signal.
     */
    private static void paintToggle(Context context, android.widget.ImageView v,
                                    android.graphics.drawable.GradientDrawable track,
                                    android.graphics.drawable.GradientDrawable thumb,
                                    int w, int h, int pad, int thumbSize, int top, float t) {
        final int off = 0xff3a3f47;
        final int onColor = ACCENT();
        int blended = (blend(off, onColor, t, 16) << 16)
                | (blend(off, onColor, t, 8) << 8)
                | blend(off, onColor, t, 0);
        track.setColor(0xff000000 | blended);

        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{track, thumb});
        int travel = w - thumbSize - 2 * pad;
        int left = pad + Math.round(travel * t);
        layers.setLayerInset(1, left, top, w - left - thumbSize, top);
        v.setImageDrawable(layers);
    }

    /** One colour channel of {@code from} moved toward {@code to} by {@code t}. */
    private static int blend(int from, int to, float t, int shift) {
        int a = (from >> shift) & 0xff;
        int b = (to >> shift) & 0xff;
        return Math.round(a + (b - a) * Math.max(0f, Math.min(1f, t)));
    }

    interface OnToggle {
        void on(boolean checked);
    }

    /**
     * The sheet's title row: name on the left, a close glyph on the right.
     *
     * <p>WT's settings page is a page, not a dialog: it has no OK/Cancel footer, and the way
     * out is closing the surface. The previous sheet ended in a full-width "닫기" button, which
     * is the single most Android-dialog thing about it and the reason it read as a form.
     */
    static View titleRow(Context context, String title, final Runnable onClose) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(context, 10), 0, dp(context, 8));

        TextView t = new TextView(context);
        t.setText(title);
        t.setTextSize(Theme.T_DISPLAY);
        t.setTextColor(TEXT);
        UiFont.apply(t, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(t);

        View close = icon(context, "close", 20, true, v -> onClose.run());
        row.addView(close);
        return row;
    }

    // ------------------------------------------------------------------ icon strip
    private static final int ICON = Theme.TEXT;
    private static final int ICON_DIM = Theme.TEXT_DIM;
    private static final int SHEET_BG = Theme.SHEET;
    private static final int CARD_HI = Theme.CARD_HI;
    private static final int TEXT = Theme.TEXT;
    private static final int HINT = Theme.TEXT_DIM;
    private static final int HAIRLINE = Theme.HAIRLINE;
    /** The single saturated colour in the chrome; see {@link Theme#accent()}. */
    static int ACCENT() { return Theme.accent(); }

    /**
     * A chrome glyph drawn as line art.
     *
     * <p>Windows Terminal's title bar is a row of thin strokes at one weight, so the eye reads
     * position rather than decoration. The previous strip was text ("＋", "▾", "⚙"), which on
     * this device rendered as a mix of full-width CJK plus, a black triangle and a coloured
     * emoji gear - three different weights and one of them in colour. These are paths, so they
     * are the same weight at every density and never fall back to an emoji font.
     *
     * @param path one of {"plus", "chevron", "gear", "terminal", "keyboard", "split", "close"}
     */
    static View icon(Context context, String path, int sizeDp, boolean dim,
                     View.OnClickListener onClick) {
        android.widget.ImageView v = new android.widget.ImageView(context);
        v.setImageDrawable(new Glyph(path, dim ? ICON_DIM : ICON));
        v.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        int s = dp(context, sizeDp);
        v.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        // The inset scales with the glyph: a fixed 4dp on a 16dp icon left 8dp of ink in a
        // 16dp box, which is why the sidebar glyphs rendered at half the size of their labels.
        int inset = Math.round(sizeDp * 0.10f);
        v.setPadding(dp(context, inset), dp(context, inset),
                dp(context, inset), dp(context, inset));
        v.setClickable(onClick != null);
        if (onClick != null) v.setOnClickListener(onClick);
        return v;
    }

    /**
     * A chrome icon: a filled Fluent path, tinted, scaled from a 24-unit grid.
     *
     * <p>The paths live in {@link GlyphPaths}, generated from microsoft/fluentui-system-icons -
     * the family WT's own toolbar uses. They are filled outlines rather than strokes, which is
     * the difference between an icon set that belongs next to Windows Terminal and one that
     * merely resembles it.
     */
    static final class Glyph extends android.graphics.drawable.Drawable {
        private final android.graphics.Path p = new android.graphics.Path();
        private final android.graphics.Path accent = new android.graphics.Path();
        private final android.graphics.Paint paint = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint accentPaint = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);

        /** Package-private so the tab chip can draw the same glyph set at its own tint. */
        Glyph(String name, int color) {
            paint.setColor(color);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            GlyphPaths.build(name, p);
            if (p.isEmpty()) p.addCircle(12, 12, 7, android.graphics.Path.Direction.CW);
            // A two-tone source mark: the second path is the darker half of the same shape,
            // so it is the tint mixed toward the background rather than a second colour. A
            // separate hue would be a brand colour the caller never asked for, and this
            // drawable is used at several tints.
            GlyphPaths.buildAccent(name, accent);
            if (!accent.isEmpty()) {
                accentPaint.setColor(color);
                accentPaint.setStyle(android.graphics.Paint.Style.FILL);
                accentPaint.setAlpha(0x55);
            }
        }

        @Override public void draw(android.graphics.Canvas c) {
            android.graphics.Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            // Centre a square: an icon in a wider box must not be stretched.
            float s = Math.min(b.width(), b.height()) / GlyphPaths.GRID;
            float dx = b.left + (b.width() - GlyphPaths.GRID * s) / 2f;
            float dy = b.top + (b.height() - GlyphPaths.GRID * s) / 2f;
            c.save();
            c.translate(dx, dy);
            c.scale(s, s);
            c.drawPath(p, paint);
            if (!accent.isEmpty()) c.drawPath(accent, accentPaint);
            c.restore();
        }

        @Override public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            if (!accent.isEmpty()) accentPaint.setAlpha(alpha * 0x55 / 0xff);
        }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) {
            paint.setColorFilter(cf);
        }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    // ------------------------------------------------------------------ shared looks

    /**
     * The flat rounded plate every surface is built from: tabs, cards, dropdowns.
     *
     * <p>The radius goes through {@link Theme#plate} because {@code setCornerRadius} takes
     * pixels, not dp. This helper used to pass its dp argument straight through, so every
     * plate in the app was rounded to a fraction of what it asked for, and at this density
     * (600dpi) the result read as a sharp-cornered box.
     */
    static android.graphics.drawable.Drawable plate(Context context, int color, int radiusDp) {
        return Theme.plate(context, color, radiusDp);
    }

    /** A labelled row of the settings sheet: title line, optional hint, optional control. */
    static View row(Context context, String title, String hint) {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(context, Theme.S4), 0, dp(context, Theme.S2));

        TextView t = new TextView(context);
        t.setText(title);
        t.setTextColor(Theme.TEXT);
        t.setTextSize(Theme.T_TITLE);
        UiFont.apply(t, false);
        col.addView(t);

        if (hint != null) {
            TextView h = new TextView(context);
            h.setText(hint);
            h.setTextColor(Theme.TEXT_DIM);
            h.setTextSize(Theme.T_SUB);
            h.setGravity(Gravity.START);
            col.addView(h);
        }
        return col;
    }

    static int dp(Context context, float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, context.getResources().getDisplayMetrics()));
    }
}
