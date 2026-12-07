package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * A modal surface in this app's own material, instead of the platform's.
 *
 * <p>Every confirmation, prompt and notice in the app was an {@link android.app.AlertDialog},
 * which on this device is a OneUI card: light grey, 20dp corners, its own typeface. Opened over
 * a Mica window it looked like a system permission prompt from another app - the one thing a
 * dialog must not look like is something that arrived from outside.
 *
 * <p>So dialogs are built here: the same Mica backdrop, the same accent, the same hairlines as
 * the settings sheet, with a title row, a body, and up to three actions right-aligned the way
 * Windows puts them.
 *
 * <p>Two shapes, because they answer different questions:
 *
 * <ul>
 *   <li><b>confirm</b> - a sentence and two or three verbs. The body is a message.</li>
 *   <li><b>sheet</b> - arbitrary content: a text field, a colour picker, a licence. The caller
 *       supplies the view and the buttons.</li>
 * </ul>
 */
final class Dialog {

    /** What a button does; the dialog closes itself first, as a platform dialog does. */
    interface Action {
        void run();
    }

    private Dialog() {
    }

    /**
     * A message with buttons.
     *
     * @param positive the confirming verb, or null to show only a dismissal
     * @param onPositive what it does, or null
     * @param negative the cancelling verb, or null
     * @param neutral  an optional third action, drawn furthest left
     */
    static android.app.Dialog confirm(Activity activity, String title, String message,
                                      String positive, final Action onPositive,
                                      String negative, String neutral, final Action onNeutral) {
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(activity, Theme.S6), 0, dp(activity, Theme.S6), 0);

        if (message != null && !message.isEmpty()) {
            TextView t = new TextView(activity);
            t.setText(message);
            t.setTextColor(Theme.TEXT_DIM);
            t.setTextSize(Theme.T_TITLE);
            t.setLineSpacing(dp(activity, 2), 1.35f);
            body.addView(t);
        }

        LinearLayout buttons = new LinearLayout(activity);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);
        buttons.setPadding(0, dp(activity, Theme.S5), 0, 0);

        final android.app.Dialog[] self = new android.app.Dialog[1];

        // The holders are captured by the lambdas, not read now: the dialog does not exist
        // until after the buttons are laid out, so every action has to look it up at click
        // time. Reading self[0] here gave the cancel button a null action, which is how a
        // "cancel" that does nothing gets reported.
        if (neutral != null) {
            buttons.addView(button(activity, neutral, false, () -> {
                if (self[0] != null) self[0].dismiss();
                if (onNeutral != null) onNeutral.run();
            }));
        }
        if (negative != null) {
            buttons.addView(button(activity, negative, false, () -> {
                if (self[0] != null) self[0].dismiss();
            }));
        }
        if (positive != null) {
            buttons.addView(button(activity, positive, true, () -> {
                if (self[0] != null) self[0].dismiss();
                if (onPositive != null) onPositive.run();
            }));
        }
        body.addView(buttons);

        self[0] = sheet(activity, title, body, true);
        return self[0];
    }

    /**
     * Arbitrary content in this app's material.
     *
     * @param cancellable whether a tap outside dismisses it
     */
    static android.app.Dialog sheet(Activity activity, String title, View content,
                                    boolean cancellable) {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(activity, Theme.S5), dp(activity, Theme.S5),
                dp(activity, Theme.S5), dp(activity, Theme.S5));

        if (title != null) {
            TextView t = new TextView(activity);
            t.setText(title);
            t.setTextColor(Theme.TEXT);
            t.setTextSize(Theme.T_DISPLAY);
            UiFont.apply(t, true);
            t.setPadding(dp(activity, 2), 0, dp(activity, 2), dp(activity, Theme.S4));
            column.addView(t);
        }
        // The content scrolls when it is taller than the window.
        //
        // Every caller used to be responsible for its own ScrollView, and one of them - the
        // profile editor, with its ten appearance rows - forgot. The result was a dialog whose
        // bottom half could not be reached: the buttons were off screen and the fields below
        // the fold were unreachable. Putting the scroll here means it cannot be forgotten
        // again, and a content view that is already a ScrollView is left alone.
        View body = content instanceof android.widget.ScrollView
                ? content : scrollable(activity, content);
        column.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        android.app.Dialog dialog = new android.app.Dialog(activity);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(cancellable);

        // The surface: rounded, translucent, over the same Mica as the window behind it.
        // A dialog with no shape of its own is placed by the platform wherever the theme says
        // - on this device that is the bottom of the screen, as a sheet - which is why the
        // notices appeared to rise from the bottom edge instead of opening in front of the
        // user. The shape and the size are stated here so neither is the theme's decision.
        column.setBackground(rounded(activity, Theme.dialogFill(), Theme.R_LG));

        // MicaBackdrop paints an opaque base across its whole width, which squared off the
        // rounded plate underneath it. Clipping the shell to the plate is what makes the
        // corners round and lets the grain reach the edge instead of stopping at a rectangle.
        final float radius = Theme.dp(activity, Theme.R_LG);
        // The column fills the shell. MicaBackdrop.wrap already asks for MATCH_PARENT, but the
        // shell itself is only as tall as the window - which is now bounded - so the weighted
        // body below gets a real height to divide instead of zero.
        MicaBackdrop shell = MicaBackdrop.wrap(activity, column);
        shell.setClipToOutline(true);
        shell.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(android.view.View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
            }
        });
        shell.apply(false);
        dialog.setContentView(shell);

        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            // Centred, and never wider than the screen.
            int screen = activity.getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(screen - dp(activity, 2 * Theme.S4), dp(activity, 560));
            android.view.WindowManager.LayoutParams lp = w.getAttributes();
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = 0.45f;
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setAttributes(lp);

            // A bounded height, stated here and not left to the content.
            //
            // WRAP_CONTENT gives the content an unbounded height, and a weighted child
            // ({@code height = 0, weight = 1}) needs a bound to divide: with none, the weight
            // resolves to zero and the content gets no space at all - which is why the sheet
            // scrolled nowhere. Measuring first and setting the smaller of "what the content
            // wants" and "most of the screen" gives short dialogs their natural size and long
            // ones a scrollable cap.
            shell.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int wanted = shell.getMeasuredHeight();
            int max = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.88f);
            w.setLayout(width, Math.min(wanted, max));
        }
        return dialog;
    }

    /**
     * Fit a dialog's width to the screen and centre it, keeping its measured height.
     *
     * <p>The height is left alone so a wrapped prompt stays exactly as tall as its content.
     * The width is the screen's minus one margin on each side - stating a dp value, as this
     * did with 560, is what made the prompt wider than the display and clipped its buttons.
     */
    static void fitWidth(Activity activity, android.app.Dialog dialog) {
        android.view.Window w = dialog.getWindow();
        if (w == null) return;
        int screen = activity.getResources().getDisplayMetrics().widthPixels;
        w.setLayout(Math.min(screen - dp(activity, 2 * Theme.S4), dp(activity, 560)),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        android.view.WindowManager.LayoutParams lp = w.getAttributes();
        lp.gravity = Gravity.CENTER;
        w.setAttributes(lp);
    }

    /**
     * A one-line text prompt: an editable value and three verbs.
     *
     * <p>The single place every "enter a value" dialog is built, because they were three
     * different dialogs - a settings prompt, a rename, and a path field - each with its own
     * buttons and its own field styling. Two of them were the platform's, which over Mica
     * looked like a prompt from another app.
     *
     * <p>Three buttons do not fit across a phone at full width, so they are weighted: they
     * share the row and shrink together, which is what stops the last one being pushed out of
     * the window. The alternative - wrap_content with a minimum - clipped "기본값" off the
     * edge on a 384dp screen.
     *
     * @param mono    set the field in the UI face or the code face
     * @param note    explanatory text under the field, or null
     * @param neutral label for the third action, or null; it reports "" to {@code onOk}
     * @param onOk    the value; the dialog closes before this runs
     */
    static void prompt(final Activity activity, String title, String value, String hint,
                       boolean mono, String note, String positive, String neutral,
                       final java.util.function.Consumer<String> onOk) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);

        final EditText field = new EditText(activity);
        field.setText(value);
        field.setSingleLine(true);
        field.setTextSize(Theme.T_TITLE);
        field.setTypeface(mono ? Typeface.MONOSPACE : null);
        field.setTextColor(Theme.TEXT);
        field.setHintTextColor(Theme.TEXT_DIM);
        field.setHint(hint);
        field.setSelectAllOnFocus(true);
        box.addView(field);

        if (note != null && !note.isEmpty()) {
            TextView n = new TextView(activity);
            n.setText(note);
            n.setTextColor(Theme.TEXT_FAINT);
            n.setTextSize(Theme.T_CAPTION);
            n.setLineSpacing(dp(activity, 2), 1.35f);
            n.setPadding(0, dp(activity, Theme.S2), 0, dp(activity, Theme.S4));
            box.addView(n);
        }

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        box.addView(row);

        final android.app.Dialog dialog = sheet(activity, title, box, true);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(activity, Theme.S2);

        if (neutral != null) {
            View clear = button(activity, neutral, false, () -> {
                dialog.dismiss();
                onOk.accept("");
            });
            clear.setLayoutParams(lp);
            row.addView(clear);
        }
        View cancel = button(activity, AppStrings.s(R.string.i18n_0058), false, dialog::dismiss);
        cancel.setLayoutParams(lp);
        row.addView(cancel);

        View ok = button(activity, positive, true, () -> {
            dialog.dismiss();
            onOk.accept(field.getText().toString().trim());
        });
        ok.setLayoutParams(lp);
        row.addView(ok);

        dialog.show();
        fitWidth(activity, dialog);
    }

    /**
     * Re-size a dialog to a fraction of the screen, centred.
     *
     * <p>Called after {@code show()}: a wrapped window's height is only known once the content
     * has been measured, and setting it before show leaves the dialog at the theme's default.
     */
    static void fitHeight(Activity activity, android.app.Dialog dialog, float fraction) {
        android.view.Window w = dialog.getWindow();
        if (w == null) return;
        int screen = activity.getResources().getDisplayMetrics().widthPixels;
        int width = Math.min(screen - dp(activity, 2 * Theme.S4), dp(activity, 560));
        int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * fraction);
        w.setLayout(width, height);
        android.view.WindowManager.LayoutParams lp = w.getAttributes();
        lp.gravity = Gravity.CENTER;
        w.setAttributes(lp);
    }

    /** Wrap a view in a scroll view with no visible scrollbar. */
    private static View scrollable(Activity activity, View content) {
        android.widget.ScrollView sv = new android.widget.ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        sv.addView(content, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    /** A flat rounded plate, translucent so the Mica behind it shows through. */
    private static android.graphics.drawable.Drawable rounded(Activity activity, int fill, int radiusDp) {
        android.graphics.drawable.GradientDrawable d =
                new android.graphics.drawable.GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(Theme.dp(activity, radiusDp));
        return d;
    }

    /**
     * A long text the user can scroll: a licence, a notice.
     *
     * <p>Read from the APK's own assets, not from the repository: the point of bundling the
     * notices is that someone who installed the app can read them without the source. A file
     * that fails to load says so rather than showing an empty panel, because "the licence is
     * blank" is a worse answer than "the licence is missing".
     */
    static void text(final Activity activity, String title, final String asset) {
        TextView body = new TextView(activity);
        body.setTextSize(Theme.T_BODY - 1);
        body.setTextColor(Theme.TEXT_DIM);
        body.setTypeface(android.graphics.Typeface.MONOSPACE);
        body.setLineSpacing(dp(activity, 2), 1.3f);
        body.setPadding(dp(activity, 2), 0, dp(activity, 2), 0);
        // Wrap, do not scroll sideways. A licence is prose: a monospace body with an
        // unbounded width simply ran off the right edge, and the horizontal scrollbar is
        // invisible until the finger finds it. A 90-character URL still overflows a phone -
        // that is what BREAK_STRATEGY / hyphenation cannot fix - so a long token breaks
        // anywhere rather than pushing the rest of the line out of view.
        body.setHorizontallyScrolling(false);
        body.setTextIsSelectable(true);
        body.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY);
        body.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        body.setText(readOr(activity, asset, asset));

        ScrollView sv = new ScrollView(activity);
        sv.setFillViewport(false);
        sv.addView(body, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        android.app.Dialog dialog = sheet(activity, title, column, true);
        dialog.show();
        fitHeight(activity, dialog, 0.85f);
    }

    /** The asset's text, or {@code fallback} when it is not in the APK. */
    static String readOr(Activity activity, String asset, String fallback) {
        try (InputStream in = activity.getAssets().open(asset)) {
            byte[] buf = new byte[in.available()];
            int n = in.read(buf);
            // readFully, not a single read: available() is a hint and a short read is normal.
            int total = Math.max(0, n);
            while (total < buf.length && n > 0) {
                n = in.read(buf, total, buf.length - total);
                if (n > 0) total += n;
            }
            return new String(buf, 0, total, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return fallback;
        }
    }

    /** A text button in the Windows style: a label, a ripple, an accent fill for the default. */
    private static View button(Activity activity, String label, boolean accent, Action action) {
        TextView b = new TextView(activity);
        b.setText(label);
        b.setTextSize(Theme.T_TITLE);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(activity, Theme.S5), dp(activity, Theme.S4),
                dp(activity, Theme.S5), dp(activity, Theme.S4));
        UiFont.apply(b, accent);
        b.setTextColor(accent ? 0xffffffff : Theme.TEXT);
        b.setClickable(true);

        android.graphics.drawable.GradientDrawable fill =
                new android.graphics.drawable.GradientDrawable();
        fill.setColor(accent ? Theme.accent() : Theme.CARD_HI);
        fill.setCornerRadius(dp(activity, Theme.R_SM));
        b.setBackground(fill);

        // WinUI's dialog button: a fixed minimum width and one height, so a two-character verb
        // and a four-character one are the same size on the row. Sized by content, "닫기" in
        // bold beside "취소" in regular came out a third wider, and the pair read as two
        // buttons of different importance rather than as a choice.
        b.setMinWidth(dp(activity, 88));
        b.setMinHeight(dp(activity, 40));
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(activity, Theme.S2);
        b.setLayoutParams(lp);

        if (action != null) b.setOnClickListener(v -> action.run());
        return b;
    }

    private static int dp(Activity a, float v) {
        return Theme.dp(a, v);
    }
}
