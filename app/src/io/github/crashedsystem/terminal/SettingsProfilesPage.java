package io.github.crashedsystem.terminal;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * WT's profiles page: a list of them, and an editor per profile.
 *
 * <p>A profile here is the four things a tab can differ in. The command is the field that
 * makes an "ssh profile" possible, and it is typed into the shell rather than replacing
 * it - see {@link Profiles}.
 */
final class SettingsProfilesPage extends SettingsPage {

    SettingsProfilesPage(SettingsSheet sheet) {
        super(sheet);
    }

    @Override
    void build(LinearLayout col) {
        LinearLayout card = ui.card(col);

        // The default profile is the first row of the same list, not a separate page.
        //
        // It is not a Profiles.Profile: its directory and shell are start_dir and
        // start_shell, which every install already has and nothing else reads. Folding it
        // into the user's list would need a migration and would leave two ways to say the
        // same thing. What was wrong was only that it lived on another page, so "which
        // profile does + open" was answered in a place that could not show the others.
        card.addView(defaultRow());

        java.util.List<Profiles.Profile> list = host.profiles();
        if (list.isEmpty()) {
            LinearLayout empty = new LinearLayout(activity);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14));
            TextView t = new TextView(activity);
            t.setText(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0210));
            t.setTextColor(ui.TEXT);
            t.setTextSize(Theme.T_BODY);
            empty.addView(t);
            TextView sub = new TextView(activity);
            sub.setText(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0211));
            sub.setTextColor(ui.HINT);
            sub.setTextSize(Theme.T_CAPTION);
            sub.setPadding(0, ui.dp(3), 0, 0);
            empty.addView(sub);
            card.addView(empty);
        } else {
            for (int i = 0; i < list.size(); i++) {
                final int index = i;
                final Profiles.Profile p = list.get(i);
                card.addView(profileRow(p, () -> editProfile(index, false),
                        i == list.size() - 1));
            }
        }

        // What "+" opens. Above the add row because it is a choice about the set, not an
        // addition to it - and because a user looking for "which profile does plus use" will
        // read the list first.
        card.addView(ui.valueRow(AppStrings.s(R.string.i18n_0420), AppStrings.s(R.string.i18n_0421),
                plusOpensLabel(), this::choosePlusProfile, false));

        card.addView(ui.valueRow(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0212), io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0213), "+",
                () -> editProfile(-1, true), false));

        // An example, not documentation. io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0214) is a sentence the user
        // has to translate into four fields and an icon; a row that installs the finished
        // profile is the same information in one tap, and it doubles as the only place the
        // OpenCode mark is discoverable without opening the icon grid.
        card.addView(ui.valueRow(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0215), io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0216), "",
                this::addOpencodeExample, true));

        ui.hint(col, io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0217)
                + io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0218)
                + io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0219));
    }

    /** What "+" will open, as the user would name it. */
    private String plusOpensLabel() {
        Profiles.Profile p = Profiles.byName(host.profiles(), host.prefs().defaultProfile());
        if (p == null) {
            return Profiles.defaultName(host.prefs().defaultProfileName(),
                    host.prefs().startShell());
        }
        return p.name.isEmpty() ? AppStrings.s(R.string.profile_unnamed) : p.name;
    }

    /** Choose which profile "+" opens: the built-in default, or one of the user's. */
    private void choosePlusProfile() {
        final java.util.List<Profiles.Profile> list = host.profiles();
        final java.util.List<String> names = new java.util.ArrayList<>();
        final java.util.List<String> values = new java.util.ArrayList<>();

        names.add(Profiles.defaultName(host.prefs().defaultProfileName(),
                host.prefs().startShell()));
        values.add("");
        for (Profiles.Profile p : list) {
            names.add(p.name.isEmpty() ? AppStrings.s(R.string.profile_unnamed) : p.name);
            values.add(p.name);
        }

        String current = host.prefs().defaultProfile();
        int checked = Math.max(0, values.indexOf(current));

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        final android.app.Dialog[] dialog = new android.app.Dialog[1];

        for (int i = 0; i < names.size(); i++) {
            final String value = values.get(i);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ui.dp(Theme.S3), ui.dp(Theme.S4), ui.dp(Theme.S3), ui.dp(Theme.S4));
            row.setBackground(i == checked ? ui.selectedItem() : ui.touchable());
            row.setClickable(true);

            TextView t = new TextView(activity);
            t.setText(names.get(i));
            t.setTextColor(ui.TEXT);
            t.setTextSize(Theme.T_TITLE);
            t.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(t);
            if (i == checked) row.addView(Chrome.icon(activity, "check", 16, false, null));

            row.setOnClickListener(v -> {
                if (dialog[0] != null) dialog[0].dismiss();
                host.onDefaultProfile(value);
                render();
            });
            box.addView(row);
        }

        ScrollView sv = new ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);

        dialog[0] = Dialog.sheet(activity, AppStrings.s(R.string.i18n_0420), sv, true);
        dialog[0].show();
        Dialog.fitHeight(activity, dialog[0], 0.6f);
    }

    /**
     * The default profile's row: its name, what it opens, and a way into its editor.
     *
     * <p>Marked as the default rather than listed among the others, because it cannot be
     * deleted or moved - it is what "+" uses when no profile is chosen. The mark is the same
     * glyph the dropdown shows, so the two lists agree about which row is which.
     */
    private View defaultRow() {
        Profiles.Profile shown = new Profiles.Profile(
                Profiles.defaultName(host.prefs().defaultProfileName(), host.prefs().startShell()),
                host.startDir(), host.startShell(), "", "");

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ui.dp(Theme.S4), 0, ui.dp(Theme.S4));
        row.setClickable(true);
        row.setBackground(ui.touchable());
        row.setOnClickListener(v -> editDefaultProfile());

        row.addView(TabIcons.build(activity, "terminal", ui.TEXT));

        LinearLayout text = new LinearLayout(activity);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        text.setPadding(ui.dp(Theme.S4), 0, 0, 0);

        TextView name = new TextView(activity);
        name.setText(shown.name);
        name.setTextColor(ui.TEXT);
        name.setTextSize(Theme.T_TITLE);
        UiFont.apply(name, true);
        text.addView(name);

        TextView sub = new TextView(activity);
        sub.setText(shown.shell.isEmpty()
                ? AppStrings.s(R.string.i18n_0315)
                : shown.shell);
        sub.setTextColor(ui.HINT);
        sub.setTextSize(Theme.T_CAPTION);
        text.addView(sub);
        row.addView(text);

        return ui.cardRow(row, false);
    }

    /**
     * Edit the default profile: its name, then its shell and directory.
     *
     * <p>Three prompts in sequence rather than one form. A form would be a second editor next
     * to the one the other profiles use; three prompts are the same fields in the same order,
     * and each one is the dialog the app already has.
     */
    private void editDefaultProfile() {
        // No placeholder: the field is a name, and the row above already says which name is
        // in effect. A grey "bash" under an empty field reads as a value that is set.
        Dialog.prompt(activity, AppStrings.s(R.string.i18n_0425),
                host.prefs().defaultProfileName(), null, false,
                AppStrings.s(R.string.i18n_0426),
                AppStrings.s(R.string.i18n_0424), AppStrings.s(R.string.i18n_0323), name -> {
                    host.onDefaultProfileName(name);
                    render();
                });
    }

    /**
     * The example profile: opencode, with its own mark.
     *
     * <p>Four fields are already filled in by {@link Profiles#opencodeExample()}, so this is
     * only the confirmation step - the row says what it will do, the dialog names the command,
     * and a second opencode profile is refused rather than piled up.
     */
    private void addOpencodeExample() {
        Profiles.Profile example = Profiles.opencodeExample();
        boolean present = false;
        for (Profiles.Profile p : host.profiles()) {
            if (example.name.equals(p.name) && example.command.equals(p.command)) present = true;
        }
        if (present) {
            new android.app.AlertDialog.Builder(activity)
                    .setTitle(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0215))
                    .setMessage(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0220))
                    .setPositiveButton(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0172), null)
                    .show();
            return;
        }
        new android.app.AlertDialog.Builder(activity)
                .setTitle(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0215))
                .setMessage(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0221) + example.name + io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0222) + example.command
                        + io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0223)
                        + io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0224)
                        + io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0225))
                .setPositiveButton(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0226), (d, w) -> {
                    java.util.List<Profiles.Profile> list = host.profiles();
                    list.add(example);
                    host.onProfiles(list);
                    render();
                })
                .setNegativeButton(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0058), null)
                .show();
    }

    /**
     * One row of the profile list: the mark the tab will carry, the name, the subtitle.
     *
     * <p>The mark is shown here rather than only in the editor because the list is where the
     * user decides which profile is which. A name alone makes two profiles called io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0227)
     * indistinguishable; the icon is the thing that would have told them apart in the tab
     * strip, so it belongs in the list that configures the strip.
     */
    private View profileRow(Profiles.Profile p, Runnable onClick, boolean last) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ui.dp(9), 0, ui.dp(9));
        row.setClickable(true);
        row.setBackground(ui.touchable());
        row.setOnClickListener(v -> onClick.run());

        LinearLayout slot = new LinearLayout(activity);
        slot.setGravity(Gravity.CENTER);
        slot.setLayoutParams(new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28)));
        String icon = p.icon == null || p.icon.isEmpty() ? "" : p.icon;
        slot.addView(icon.isEmpty()
                ? Chrome.icon(activity, "terminal", 16, true, null)
                : TabIcons.build(activity, icon, ui.HINT));
        LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) slot.getLayoutParams();
        slp.rightMargin = ui.dp(10);
        slot.setLayoutParams(slp);
        row.addView(slot);

        LinearLayout text = new LinearLayout(activity);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView name = new TextView(activity);
        name.setText(p.name.isEmpty() ? io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0228) : p.name);
        name.setTextColor(ui.TEXT);
        name.setTextSize(Theme.T_BODY);
        UiFont.apply(name, false);
        text.addView(name);
        String sub = p.subtitle();
        if (!sub.isEmpty()) {
            TextView s = new TextView(activity);
            s.setText(sub);
            s.setTextColor(ui.HINT);
            s.setTextSize(Theme.T_CAPTION);
            text.addView(s);
        }
        row.addView(text);
        row.addView(Chrome.icon(activity, "right", 16, true, null));
        return ui.cardRow(row, last);
    }

    /**
     * Edit or create the profile at {@code index}; {@code -1} means a new one.
     *
     * <p>The index, not the object, is the handle. {@link SettingsHost#profiles()} decodes the
     * stored string afresh on every call, so the instance this dialog was built from is never
     * the instance the save path sees - identity comparison there silently did nothing, and a
     * deleted profile reappeared on the next render.
     */
    /**
     * Pick this profile's theme, or the app's.
     *
     * <p>A list, not a wheel: there are at most a dozen schemes and the user already knows
     * their names from the colour scheme page. The first entry is "follow the app", which is
     * what a profile without a choice means.
     */
    private void chooseScheme(int current, final java.util.function.IntConsumer onPick) {
        final java.util.List<String> names = new java.util.ArrayList<>();
        final java.util.List<Integer> values = new java.util.ArrayList<>();

        names.add(AppStrings.s(R.string.i18n_0423));
        values.add(-1);

        java.util.List<String> all = host.schemeNames();
        for (int i = 0; i < all.size(); i++) {
            names.add(all.get(i));
            values.add(i);
        }

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        final android.app.Dialog[] dialog = new android.app.Dialog[1];

        int checked = Math.max(0, values.indexOf(current));
        for (int i = 0; i < names.size(); i++) {
            final int value = values.get(i);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ui.dp(Theme.S3), ui.dp(Theme.S4), ui.dp(Theme.S3), ui.dp(Theme.S4));
            row.setBackground(i == checked ? ui.selectedItem() : ui.touchable());
            row.setClickable(true);

            TextView t = new TextView(activity);
            t.setText(names.get(i));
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

        ScrollView sv = new ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);

        dialog[0] = Dialog.sheet(activity, AppStrings.s(R.string.i18n_0422), sv, true);
        dialog[0].show();
        Dialog.fitHeight(activity, dialog[0], 0.7f);
    }

    /** A face's display name, for the row's value line. */
    private String labelOfFace(int which, String id, String fallback) {
        java.util.List<Fonts.Face> catalogue = which == 0 ? Fonts.catalog(activity)
                : which == 1 ? Fonts.hangulCatalog(activity) : Fonts.cjkCatalog(activity);
        for (Fonts.Face f : catalogue) {
            if (f.id.equals(id)) return f.label;
        }
        return id;
    }

    private void editProfile(final int index, final boolean isNew) {
        java.util.List<Profiles.Profile> current = host.profiles();
        if (!isNew && (index < 0 || index >= current.size())) return;
        final Profiles.Profile existing = isNew ? new Profiles.Profile() : current.get(index);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ui.dp(20), ui.dp(4), ui.dp(20), 0);

        final EditText name = ui.field(existing.name, io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0229));
        final EditText dir = ui.field(existing.dir, "/data/data/com.termux/files/home");
        final EditText shell = ui.field(existing.shell, "/data/data/com.termux/files/usr/bin/bash");
        final EditText command = ui.field(existing.command, "ssh myhost");

        // The icon is picked, not typed, so it lives in a mutable holder rather than in an
        // EditText: the dialog reads it when Save is pressed, exactly like the fields.
        final String[] icon = {existing.icon == null ? "" : existing.icon};

        // -1 means "follow the app", which is what a profile written before this field means.
        // Held separately from the profile object, like the icon, and read on save.
        final int[] scheme = {existing.scheme};

        box.addView(ui.label(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0230)));
        box.addView(name);

        LinearLayout iconRow = new LinearLayout(activity);
        iconRow.setOrientation(LinearLayout.HORIZONTAL);
        iconRow.setGravity(Gravity.CENTER_VERTICAL);
        iconRow.setPadding(0, ui.dp(8), 0, 0);
        iconRow.setClickable(true);
        iconRow.setBackground(ui.touchable());
        LinearLayout iconText = new LinearLayout(activity);
        iconText.setOrientation(LinearLayout.VERTICAL);
        iconText.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView iconTitle = new TextView(activity);
        iconTitle.setText(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0231));
        iconTitle.setTextColor(ui.TEXT);
        iconTitle.setTextSize(Theme.T_BODY);
        UiFont.apply(iconTitle, false);
        iconText.addView(iconTitle);
        TextView iconValue = new TextView(activity);
        iconValue.setTextColor(ui.HINT);
        iconValue.setTextSize(Theme.T_SUB);
        iconText.addView(iconValue);
        iconRow.addView(iconText);
        // A live preview of the mark beside its name, drawn by the same builder the tab uses.
        LinearLayout iconPreview = new LinearLayout(activity);
        iconPreview.setGravity(Gravity.CENTER);
        iconPreview.setLayoutParams(new LinearLayout.LayoutParams(ui.dp(30), ui.dp(30)));
        iconRow.addView(iconPreview);
        box.addView(iconRow);

        final Runnable repaintIcon = () -> {
            String id = icon[0];
            String shown = id.isEmpty() ? io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0232)
                    : TabIcons.isGlyph(id)
                            ? TabIcons.GLYPH_NAMES[SettingsIconPicker.glyphIndexOf(id)]
                            : id;
            iconValue.setText(shown);
            iconPreview.removeAllViews();
            iconPreview.addView(TabIcons.build(activity, id.isEmpty()
                    ? TabIcons.DEFAULT_ID : id, ui.TEXT));
        };
        repaintIcon.run();
        iconRow.setOnClickListener(v -> SettingsIconPicker.pick(activity, ui,
                io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0233), icon[0], io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0094), id -> {
                    icon[0] = id;
                    repaintIcon.run();
                }));

        // ---- appearance overrides -------------------------------------------
        //
        // Ten rows, one per setting, each reading "follow the app" until it is changed. This
        // is settings.json's per-profile block: a profile can change one thing and leave the
        // rest alone, which is what makes it useful for an ssh session that wants its own
        // palette and font without becoming a second app.
        final int[] look = {
                scheme[0], existing.fontSizeDp, existing.majorColor, existing.cursorStyle,
                existing.cursorColor, existing.cursorBlink, existing.cursorBlinkMs,
                existing.retro,
        };
        final String[] faces = {
                existing.fontFamily, existing.hangulFamily, existing.cjkFamily,
        };
        new ProfileLookEditor(this).build(box, look, faces);

        box.addView(ui.label(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0234)));
        box.addView(dir);
        box.addView(ui.label(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0235)));
        box.addView(shell);
        box.addView(ui.label(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0236)));
        box.addView(command);
        TextView note = new TextView(activity);
        note.setText(io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0237));
        note.setTextColor(ui.HINT);
        note.setTextSize(Theme.T_CAPTION);
        note.setPadding(0, ui.dp(6), 0, 0);
        box.addView(note);

        // The app's dialog, not the platform's: this editor is the longest form in the app -
        // ten appearance rows plus five fields - and an AlertDialog's view area does not
        // scroll on its own, so its buttons sat below the bottom of the screen and the fields
        // past the fold could not be reached. Dialog.sheet owns the scroll and the height cap.
        final android.app.Dialog dialog = Dialog.sheet(activity,
                isNew ? AppStrings.s(R.string.i18n_0212) : AppStrings.s(R.string.i18n_0238),
                box, true);

        LinearLayout buttons = new LinearLayout(activity);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);
        box.addView(buttons);

        if (!isNew) {
            buttons.addView(ui.button(AppStrings.s(R.string.i18n_0239), false, () -> {
                dialog.dismiss();
                java.util.List<Profiles.Profile> list = host.profiles();
                if (index < list.size()) list.remove(index);
                host.onProfiles(list);
                render();
            }));
        }
        buttons.addView(ui.button(AppStrings.s(R.string.i18n_0058), false, dialog::dismiss));
        buttons.addView(ui.button(AppStrings.s(R.string.i18n_0057), true, () -> {
            dialog.dismiss();
            Profiles.Profile p = new Profiles.Profile(
                    name.getText().toString().trim(),
                    dir.getText().toString().trim(),
                    shell.getText().toString().trim(),
                    command.getText().toString().trim(),
                    icon[0], look[0]);
            // The look: eight ints and three face ids, written from the same holders the rows
            // edit. A new profile starts with the sentinels (follow the app).
            p.fontSizeDp = look[1];
            p.majorColor = look[2];
            p.cursorStyle = look[3];
            p.cursorColor = look[4];
            p.cursorBlink = look[5];
            p.cursorBlinkMs = look[6];
            p.retro = look[7];
            p.fontFamily = faces[0];
            p.hangulFamily = faces[1];
            p.cjkFamily = faces[2];
            java.util.List<Profiles.Profile> list = host.profiles();
            if (isNew || index >= list.size()) {
                list.add(p);
            } else {
                // Editing in place keeps the menu order the user built.
                list.set(index, p);
            }
            host.onProfiles(list);
            render();
        }));

        dialog.show();
        Dialog.fitHeight(activity, dialog, 0.88f);
    }
}
