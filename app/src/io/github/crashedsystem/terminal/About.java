package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 정보: what this app is, what is connected, and the notices it has to carry.
 *
 * <p>It used to be a platform dialog with a wall of text and one 닫기 button, and the text had
 * drifted: it still described the key bar's two edge tabs as the way to the function keys,
 * which stopped being true when that was replaced by a switch, and again when the switch moved
 * to the right edge. A screen that explains the app is the one screen where being out of date
 * is worst, so what it says here is generated from the state the app runs on - the version from
 * the manifest, the session count and address from the activity - rather than typed out.
 *
 * <p>The licences are readable because they are in the APK: the build copies {@code NOTICE.md},
 * {@code LICENSE} and {@code licenses/} into {@code assets/}. Someone who installed the app and
 * never saw the repository can read what it is made of, which is what Apache-2.0 and OFL-1.1
 * require of a distributed binary.
 */
final class About {

    /** The bundled notices, in the order they are offered. */
    private static final String[] NOTICES = {
            "NOTICE.md",
            "LICENSE",
            "licenses/Apache-2.0.txt",
            "licenses/OFL-1.1.txt",
            "licenses/MIT.txt",
    };

    private About() {
    }

    static void show(final Activity activity, String status) {
        String version = versionOf(activity);

        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, 0, Theme.dp(activity, Theme.S5));

        TextView name = new TextView(activity);
        name.setText(activity.getString(R.string.app_name));
        name.setTextColor(Theme.TEXT);
        name.setTextSize(Theme.T_DISPLAY + 6);
        UiFont.apply(name, true);
        col.addView(name);

        TextView sub = new TextView(activity);
        sub.setText("v" + version + "  ·  " + status);
        sub.setTextColor(Theme.TEXT_FAINT);
        sub.setTextSize(Theme.T_SUB);
        sub.setPadding(0, Theme.dp(activity, 2), 0, Theme.dp(activity, Theme.S5));
        col.addView(sub);

        col.addView(section(activity, AppStrings.s(R.string.i18n_0118)));
        col.addView(note(activity, AppStrings.s(R.string.i18n_0119)));

        // The gestures, stated from what the app actually does now. Each line is a fact the
        // user cannot discover by reading the screen, which is why they are worth listing.
        LinearLayout gestures = new LinearLayout(activity);
        gestures.setOrientation(LinearLayout.VERTICAL);
        gestures.setPadding(0, Theme.dp(activity, Theme.S4), 0, 0);
        for (int key : new int[]{R.string.i18n_0026, R.string.i18n_0027,
                R.string.i18n_0411, R.string.i18n_0412}) {
            TextView t = new TextView(activity);
            t.setText("· " + AppStrings.s(key));
            t.setTextColor(Theme.TEXT_DIM);
            t.setTextSize(Theme.T_BODY);
            t.setPadding(0, Theme.dp(activity, 1), 0, Theme.dp(activity, 1));
            gestures.addView(t);
        }
        col.addView(gestures);

        col.addView(section(activity, AppStrings.s(R.string.i18n_0413)));
        for (final String asset : NOTICES) {
            col.addView(noticeRow(activity, asset));
        }

        ScrollView sv = new ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        sv.addView(col, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout frame = new LinearLayout(activity);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setPadding(Theme.dp(activity, Theme.S5), 0, Theme.dp(activity, Theme.S5), 0);
        frame.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        android.app.Dialog dialog = Dialog.sheet(activity, null, frame, true);
        dialog.show();
        Dialog.fitHeight(activity, dialog, 0.88f);
    }

    /** A row that opens one bundled notice. */
    private static View noticeRow(final Activity activity, final String asset) {
        TextView t = new TextView(activity);
        t.setText(labelOf(asset));
        t.setTextColor(Theme.accent());
        t.setTextSize(Theme.T_TITLE);
        t.setPadding(0, Theme.dp(activity, Theme.S3), 0, Theme.dp(activity, Theme.S3));
        t.setClickable(true);
        t.setOnClickListener(v -> Dialog.text(activity, labelOf(asset), asset));
        return t;
    }

    /** A readable name for an asset path, so the row says "Apache-2.0", not "licenses/…". */
    private static String labelOf(String asset) {
        if ("NOTICE.md".equals(asset)) return AppStrings.s(R.string.i18n_0414);
        if ("LICENSE".equals(asset)) return AppStrings.s(R.string.i18n_0415);
        String name = asset.substring(asset.lastIndexOf('/') + 1);
        return name.replace(".txt", "");
    }

    private static View section(Activity activity, String text) {
        TextView t = new TextView(activity);
        t.setText(text);
        t.setTextColor(Theme.TEXT);
        t.setTextSize(Theme.T_SUB);
        t.setLetterSpacing(0.04f);
        t.setPadding(0, Theme.dp(activity, Theme.S6), 0, Theme.dp(activity, 2));
        UiFont.apply(t, true);
        return t;
    }

    private static View note(Activity activity, String text) {
        TextView t = new TextView(activity);
        t.setText(text);
        t.setTextColor(Theme.TEXT_DIM);
        t.setTextSize(Theme.T_BODY);
        t.setLineSpacing(Theme.dp(activity, 2), 1.35f);
        return t;
    }

    private static String versionOf(Activity activity) {
        try {
            return activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }
}
