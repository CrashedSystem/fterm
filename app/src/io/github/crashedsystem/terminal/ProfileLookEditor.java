package io.github.crashedsystem.terminal;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The appearance half of a profile's editor: ten rows, one per setting.
 *
 * <p>This is settings.json's per-profile block, as rows. Each reads "follow the app" until it
 * is changed, and each change writes into the arrays the caller owns - the editor reads them
 * back when Save is pressed, the same way the icon holder works.
 *
 * <p>Its own file because the profile page is a list and an editor, and this is a third thing:
 * the editor's appearance section, which is longer than the other two together. The structure
 * test caps a page at 600 lines for exactly this reason.
 *
 * <p>The eight ints in {@code look} are, in order: scheme, font size, major colour, cursor
 * shape, cursor colour, cursor blink, blink ms, retro. Indices are not named constants because
 * they are not public: this class is the only reader and {@code SettingsProfilesPage} the only
 * writer, and a constant would be a third place to keep in step.
 */
final class ProfileLookEditor {

    private final SettingsProfilesPage mPage;
    private final SettingsUi mUi;
    private final android.app.Activity mActivity;
    private final SettingsSheet.Host mHost;

    ProfileLookEditor(SettingsProfilesPage page) {
        mPage = page;
        mUi = page.ui;
        mActivity = page.activity;
        mHost = page.host;
    }

    /** Build every row into {@code box}. */
    void build(LinearLayout box, final int[] look, final String[] faces) {
        addTheme(box, look);
        addFontSize(box, look);
        addFaces(box, faces);
        addMajorColour(box, look);
        addCursorShape(box, look);
        addCursorColour(box, look);
        addBlink(box, look);
        addRetro(box, look);
    }

    private void addTheme(LinearLayout box, final int[] look) {
        final TextView[] v = new TextView[1];
        LinearLayout row = LookRows.row(mActivity, mUi, AppStrings.s(R.string.i18n_0422), v);
        final List<String> names = mHost.schemeNames();
        v[0].setText(themeLabel(look[0], names));
        row.setOnClickListener(x -> LookRows.pickStrings(mActivity, mUi,
                AppStrings.s(R.string.i18n_0422), withFollow(lookLabels(names)),
                followValues(names), look[0] < 0 ? "" : String.valueOf(look[0]), picked -> {
                    look[0] = picked.isEmpty() ? -1 : Integer.parseInt(picked);
                    v[0].setText(themeLabel(look[0], names));
                }));
        box.addView(row);
    }

    private String themeLabel(int value, List<String> names) {
        if (value < 0 || value >= names.size()) {
            int app = mHost.scheme();
            return LookRows.follow(app < names.size() ? names.get(app) : "");
        }
        return names.get(value);
    }

    private void addFontSize(LinearLayout box, final int[] look) {
        final TextView[] v = new TextView[1];
        LinearLayout row = LookRows.row(mActivity, mUi, AppStrings.s(R.string.i18n_0123), v);
        v[0].setText(sizeLabel(look[1]));
        row.setOnClickListener(x -> {
            List<String> labels = new ArrayList<>();
            List<Integer> values = new ArrayList<>();
            labels.add(LookRows.follow(mHost.fontSizeDp() + " dp"));
            values.add(-1);
            for (int dp = FontZoom.MIN_DP; dp <= FontZoom.MAX_DP; dp++) {
                labels.add(dp + " dp");
                values.add(dp);
            }
            LookRows.pick(mActivity, mUi, AppStrings.s(R.string.i18n_0123), labels, values, look[1],
                    picked -> {
                        look[1] = picked;
                        v[0].setText(sizeLabel(picked));
                    });
        });
        box.addView(row);
    }

    private String sizeLabel(int value) {
        return value > 0 ? value + " dp" : LookRows.follow(mHost.fontSizeDp() + " dp");
    }

    private void addFaces(LinearLayout box, final String[] faces) {
        String[] titles = {
                AppStrings.s(R.string.i18n_0124),
                AppStrings.s(R.string.i18n_0126),
                AppStrings.s(R.string.i18n_0397),
        };
        for (int i = 0; i < 3; i++) {
            final int at = i;
            final TextView[] v = new TextView[1];
            LinearLayout row = LookRows.row(mActivity, mUi, titles[i], v);
            final String appValue = appFaceLabel(at);
            v[0].setText(faces[at].isEmpty() ? LookRows.follow(appValue) : faceLabel(at, faces[at]));
            row.setOnClickListener(x -> {
                List<Fonts.Face> catalogue = catalogue(at);
                List<String> labels = new ArrayList<>();
                List<String> values = new ArrayList<>();
                labels.add(LookRows.follow(appValue));
                values.add("");
                for (Fonts.Face f : catalogue) {
                    labels.add(f.label);
                    values.add(f.id);
                }
                LookRows.pickStrings(mActivity, mUi, titles[at], labels, values, faces[at],
                        picked -> {
                            faces[at] = picked;
                            v[0].setText(picked.isEmpty()
                                    ? LookRows.follow(appValue) : faceLabel(at, picked));
                        });
            });
            box.addView(row);
        }
    }

    private String appFaceLabel(int which) {
        Prefs prefs = mHost.prefs();
        if (which == 0) return Fonts.labelOf(mActivity, prefs.fontFamily());
        if (which == 1) return Fonts.labelOfHangul(mActivity, prefs.hangulFamily());
        String id = prefs.cjkFamily();
        if (id == null || id.isEmpty()) return AppStrings.s(R.string.i18n_0396);
        return faceLabel(2, id);
    }

    private List<Fonts.Face> catalogue(int which) {
        if (which == 0) return Fonts.catalog(mActivity);
        if (which == 1) return Fonts.hangulCatalog(mActivity);
        return Fonts.cjkCatalog(mActivity);
    }

    private String faceLabel(int which, String id) {
        for (Fonts.Face f : catalogue(which)) {
            if (f.id.equals(id)) return f.label;
        }
        return id;
    }

    private void addMajorColour(LinearLayout box, final int[] look) {
        final TextView[] v = new TextView[1];
        LinearLayout row = LookRows.row(mActivity, mUi, AppStrings.s(R.string.i18n_0400), v);
        v[0].setText(colourLabel(look[2], appMajorHex()));
        row.setOnClickListener(x -> Dialog.prompt(mActivity, AppStrings.s(R.string.i18n_0400),
                look[2] != 0 ? hex(look[2]) : "", null, false,
                AppStrings.s(R.string.i18n_0386),
                AppStrings.s(R.string.i18n_0057), AppStrings.s(R.string.i18n_0323), text -> {
                    Integer c = text.isEmpty() ? Integer.valueOf(0) : SettingsUi.parseHex(text);
                    if (c == null) return;
                    look[2] = c;
                    v[0].setText(colourLabel(c, appMajorHex()));
                }));
        box.addView(row);
    }

    private String appMajorHex() {
        int major = mHost.prefs().majorColor();
        return hex(major == 0 ? Palette.DEFAULT : major);
    }

    private String colourLabel(int value, String appHex) {
        return value != 0 ? hex(value) : LookRows.follow(appHex);
    }

    private static String hex(int color) {
        return String.format("#%06X", color & 0xffffff);
    }

    private void addCursorShape(LinearLayout box, final int[] look) {
        final TextView[] v = new TextView[1];
        LinearLayout row = LookRows.row(mActivity, mUi, AppStrings.s(R.string.i18n_0134), v);
        final String[] shapes = {
                AppStrings.s(R.string.i18n_0120),
                AppStrings.s(R.string.i18n_0121),
                AppStrings.s(R.string.i18n_0122),
        };
        v[0].setText(shapeLabel(look[3], shapes));
        row.setOnClickListener(x -> {
            List<String> labels = new ArrayList<>();
            List<Integer> values = new ArrayList<>();
            labels.add(LookRows.follow(shapes[Math.min(2, mHost.cursorStyle())]));
            values.add(-1);
            for (int i = 0; i < shapes.length; i++) {
                labels.add(shapes[i]);
                values.add(i);
            }
            LookRows.pick(mActivity, mUi, AppStrings.s(R.string.i18n_0134), labels, values, look[3],
                    picked -> {
                        look[3] = picked;
                        v[0].setText(shapeLabel(picked, shapes));
                    });
        });
        box.addView(row);
    }

    private String shapeLabel(int value, String[] shapes) {
        if (value >= 0) return shapes[Math.min(2, value)];
        return LookRows.follow(shapes[Math.min(2, mHost.cursorStyle())]);
    }

    private void addCursorColour(LinearLayout box, final int[] look) {
        final TextView[] v = new TextView[1];
        LinearLayout row = LookRows.row(mActivity, mUi, AppStrings.s(R.string.i18n_0138), v);
        v[0].setText(look[4] != 0 ? hex(look[4])
                : LookRows.follow(AppStrings.s(R.string.i18n_0140)));
        row.setOnClickListener(x -> Dialog.prompt(mActivity, AppStrings.s(R.string.i18n_0138),
                look[4] != 0 ? hex(look[4]) : "", null, false,
                AppStrings.s(R.string.i18n_0140),
                AppStrings.s(R.string.i18n_0057), AppStrings.s(R.string.i18n_0323), text -> {
                    Integer c = text.isEmpty() ? Integer.valueOf(0) : SettingsUi.parseHex(text);
                    if (c == null) return;
                    look[4] = c;
                    v[0].setText(c != 0 ? hex(c) : LookRows.follow(AppStrings.s(R.string.i18n_0140)));
                }));
        box.addView(row);
    }

    private void addBlink(LinearLayout box, final int[] look) {
        addFlag(box, look, 5, AppStrings.s(R.string.i18n_0378), mHost.prefs().cursorBlink());
    }

    private void addRetro(LinearLayout box, final int[] look) {
        addFlag(box, look, 7, AppStrings.s(R.string.i18n_0143), mHost.prefs().retroEffect());
    }

    /** A three-state row: follow, on, off. Shared by blink and retro. */
    private void addFlag(LinearLayout box, final int[] look, final int index, String title,
                         final boolean appOn) {
        final TextView[] v = new TextView[1];
        LinearLayout row = LookRows.row(mActivity, mUi, title, v);
        v[0].setText(flagLabel(look[index], appOn));
        row.setOnClickListener(x -> {
            List<String> labels = new ArrayList<>();
            List<Integer> values = new ArrayList<>();
            labels.add(LookRows.follow(flagLabel(appOn ? 1 : 0, appOn)));
            values.add(-1);
            labels.add(AppStrings.s(R.string.i18n_0427));
            values.add(1);
            labels.add(AppStrings.s(R.string.i18n_0428));
            values.add(0);
            LookRows.pick(mActivity, mUi, title, labels, values, look[index], picked -> {
                look[index] = picked;
                v[0].setText(flagLabel(picked, appOn));
            });
        });
        box.addView(row);
    }

    private String flagLabel(int value, boolean appOn) {
        if (value < 0) return LookRows.follow(flagLabel(appOn ? 1 : 0, appOn));
        return AppStrings.s(value == 1 ? R.string.i18n_0427 : R.string.i18n_0428);
    }

    private static List<String> withFollow(List<String> src) {
        List<String> out = new ArrayList<>();
        out.add(AppStrings.s(R.string.i18n_0423));
        out.addAll(src);
        return out;
    }

    private List<String> lookLabels(List<String> names) {
        return names;
    }

    /**
     * The values behind the labels, in the same order: "" for "follow", then the indices.
     *
     * <p>The labels are names and the values have to be numbers, because what a profile stores
     * is a scheme index. Passing the names as values - which this did - meant picking a theme
     * ran {@code Integer.parseInt("Campbell")} and the app closed. It is the one bug in this
     * editor that a user meets on their first tap, so the two lists are built together here
     * and a missing entry cannot slip between them.
     */
    private static List<String> followValues(List<String> names) {
        List<String> out = new ArrayList<>();
        out.add("");
        for (int i = 0; i < names.size(); i++) out.add(String.valueOf(i));
        return out;
    }
}
