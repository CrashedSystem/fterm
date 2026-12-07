package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * One tab's plate: the icon slot, the title, and the close box.
 *
 * <p>Windows Terminal's tab is a plate rounded only at the top, filled with the terminal it
 * belongs to, so the active tab reads as continuous with the pane below it and the inactive
 * ones sink into the bar. That shape is the whole point of it: a tab is not a chip floating on
 * a toolbar, it is the top edge of the thing the shell is drawing into.
 *
 * <p>A colour the user picked fills the plate. That is what the colour is for - telling five
 * shells apart at a glance - and drawing it as a 7dp dot instead made a marked tab almost
 * indistinguishable from an unmarked one, which is a worse outcome than no colour at all. The
 * active state is carried by the fill reaching the pane plus the accent rule along the bottom,
 * so a coloured tab still shows whether it is the one on screen.
 *
 * <p>This is presentation, so it lives outside the activity; the activity owns which tab is
 * active and what closing one means.
 */
final class TabStrip {

    /** The three views a tab is made of, kept together so painting one is one call. */
    static final class Chip {
        LinearLayout plate;
        TextView title;
        TextView close;
        /** The icon slot, replaced rather than re-tinted when the setting changes. */
        View icon;
        /** What {@link #icon} was built from, so a repaint knows whether to rebuild it. */
        String iconTag;
        int iconTint;
    }

    /** The inactive tab's icon tint: present, but not competing with the title. */
    private static final int ICON_DIM = 0xff7c8492;

    private static final float HEIGHT_DP = 34f;

    /** The top corner radius. Windows Terminal uses 8 on a 34dp tab. */
    private static final float CORNER_DP = 8f;

    /** Marks a plate whose pulse is already running, so a repaint does not stack a second. */
    private static final int PULSING_TAG = 0x7f00b001;

    /** One half of the breathe. 900ms is slow enough to read as attention, not as a fault. */
    private static final long PULSE_MS = 900;

    /** The unread mark: a bell in the accent, beside the title. */
    /** The unread bell: large enough to read as a glyph, small enough not to be an icon. */
    private static final float BADGE_DP = 14f;
    private static final String BADGE_TAG = "tab-badge";

    private final Activity mActivity;
    private final String mIcon;

    /**
     * @param iconId the tab icon preference; null means {@link TabIcons#DEFAULT_ID}. Chips
     *               already on screen keep the icon they were built with, so the caller
     *               rebuilds the strip when this changes.
     */
    TabStrip(Activity activity, String iconId) {
        mActivity = activity;
        mIcon = iconId;
    }

    /**
     * Build a tab.
     *
     * <p>The title's four marquee settings are all required and each fails silently on its
     * own: MARQUEE as the ellipsizer, horizontal scrolling on, the view selected (the
     * platform's marquee is driven by the selected state, not by focus), and a bounded width -
     * a wrap_content TextView always has room for its text, so it has nothing to scroll.
     */
    Chip create(String title, Runnable onActivate, Runnable onClose, Runnable onMenu) {
        Chip chip = new Chip();

        LinearLayout plate = new LinearLayout(mActivity);
        plate.setOrientation(LinearLayout.HORIZONTAL);
        plate.setGravity(Gravity.CENTER_VERTICAL);
        plate.setPadding(dp(Theme.S3), 0, dp(Theme.S2), 0);
        // No margin: WT's tabs sit shoulder to shoulder and the separation is drawn by the
        // fill, not by a gap. A gap between plates is what makes a strip read as a toolbar.
        plate.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(HEIGHT_DP)));
        plate.setOnClickListener(v -> onActivate.run());
        // Long press opens the tab's own menu (rename / colour / duplicate / move). It used
        // to close the tab, which made the visible X redundant and turned a slip of the
        // finger into a killed shell.
        plate.setOnLongClickListener(v -> {
            onMenu.run();
            return true;
        });
        chip.plate = plate;

        // The icon is added by paint(), not here: paint is the one place that knows the
        // active state, and building it twice would show the dim glyph on the active tab
        // for the frame between create and the first paint.

        TextView label = new TextView(mActivity);
        label.setTextSize(Theme.T_BODY);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        label.setHorizontallyScrolling(true);
        label.setMarqueeRepeatLimit(-1);
        label.setFocusable(false);
        // The cap is what gives the marquee something to scroll: with wrap_content and no
        // limit the view is always exactly as wide as the text.
        label.setMaxWidth(dp(160));
        // A TextView inside a taller row draws its text at the TOP unless told otherwise.
        // The tab title was doing exactly that - the row is 34dp and the text sat on its
        // upper edge, which reads as a misaligned row rather than as a tab.
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.setIncludeFontPadding(false);
        label.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(HEIGHT_DP)));
        label.setPadding(dp(Theme.S1), 0, dp(Theme.S1), 0);
        label.setTag("tab-title");
        plate.addView(label);

        TextView close = new TextView(mActivity);
        close.setText("\u00d7");
        close.setTextSize(15);
        close.setGravity(Gravity.CENTER);
        close.setIncludeFontPadding(false);
        // Right next to the title, not at the far edge: the X belongs to the tab, and a wide
        // gap makes it look like it belongs to the next one.
        close.setLayoutParams(new LinearLayout.LayoutParams(dp(20), dp(HEIGHT_DP)));
        close.setOnClickListener(v -> onClose.run());
        plate.addView(close);

        chip.plate = plate;
        chip.title = label;
        chip.close = close;
        paint(chip, title, false, 0, false, 0, false);
        return chip;
    }

    /**
     * Active: a pill one tone above the bar. Inactive: text on the bar, no shape.
     *
     * <p>{@code oled} keeps the pill from lighting a grey square on a true-black panel; on
     * OLED the lift is a hairline instead of a fill, because there is no tone between black
     * and the bar when the bar is black too.
     *
     * <p>{@code tabColor} is a colour the user picked for this tab, or 0 for the defaults. It
     * is drawn as a small dot rather than as the pill's fill: filling the chip meant a
     * coloured tab could no longer show whether it was active, and a dot carries the same
     * mnemonic at a fraction of the noise.
     */
    void paint(Chip chip, String title, boolean active, int termBg, boolean oled, int tabColor,
               boolean unread) {
        if (chip == null || chip.title == null || chip.plate == null) return;
        chip.title.setText(title);
        // The marquee runs only on the active tab. The platform drives a marquee from the
        // selected state, and leaving it set on inactive tabs would have every long title in
        // the strip scrolling at once, which is noise rather than information.
        //
        // Cleared first so a title change restarts the scroll at column zero. setSelected(true)
        // on a view that is already selected is a no-op, so without the toggle a shell that
        // updates its title mid-scroll leaves the new text halfway across the tab.
        chip.title.setSelected(false);
        chip.title.setSelected(active);

        // Windows Terminal's tab: rounded at the top only, filled, sitting flush on the pane.
        //
        // The fill has three sources, in order of precedence:
        //   1. the colour the user picked for this tab - it is a mnemonic, so it wins;
        //   2. the terminal's own background, when this is the active tab, so plate and pane
        //      are one surface and the tab reads as the top of the shell;
        //   3. the bar's active tone, for an inactive tab.
        //
        // The accent rule along the bottom edge stays in every case, because a coloured or
        // active tab must still answer "which one am I looking at".
        // Active: the pane's own colour, so the tab and the shell are one surface - the whole
        // point of WT's shape. An inactive tab is a step over the bar. A colour the user picked
        // overrides the fill, because it is a mnemonic and has to be seen.
        int fill;
        if (tabColor != 0) {
            fill = tabColor;
        } else if (active) {
            fill = Theme.tabActive(oled);
        } else {
            fill = Theme.tabInactive(oled);
        }

        GradientDrawable body = new GradientDrawable();
        body.setColor(fill);
        // Top corners only. The bottom edge is the seam with the pane and stays square.
        body.setCornerRadii(new float[]{dp(CORNER_DP), dp(CORNER_DP),
                dp(CORNER_DP), dp(CORNER_DP), 0, 0, 0, 0});

        if (active) {
            // WT's accent rule along the bottom edge. A layer rather than setStroke, which
            // draws on all four sides and turned the active tab into a focus rectangle - the
            // one shape a tab must not be, because a ring says "this has keyboard focus"
            // everywhere else on the platform.
            GradientDrawable rule = new GradientDrawable();
            rule.setColor(Theme.accent());
            android.graphics.drawable.LayerDrawable layers =
                    new android.graphics.drawable.LayerDrawable(
                            new android.graphics.drawable.Drawable[]{body, rule});
            layers.setLayerGravity(1, Gravity.BOTTOM);
            layers.setLayerHeight(1, Math.max(2, dp(2)));
            chip.plate.setBackground(layers);
        } else {
            chip.plate.setBackground(body);
        }

        // The icon follows the title's weight: a bright title beside a dim mark reads as a
        // broken image, and the active tab is the one the eye is on. A plain tint is not
        // enough - Glyph bakes its colour in at construction, and the preference itself can
        // change between paints - so the view is rebuilt whenever either input changed.
        // A coloured tab overrides the active/inactive tint pair: the plate is no longer the
        // bar's colour, so the label and the mark have to be read against the user's swatch.
        // Without this a navy tab kept near-black text and could not be read at all.
        final boolean coloured = tabColor != 0;
        final int onFill = coloured ? Theme.onTabColor(tabColor) : 0;
        int tint = coloured ? onFill : active ? Theme.TEXT : ICON_DIM;
        if (chip.icon == null || !mIcon.equals(chip.iconTag) || chip.iconTint != tint) {
            int at = chip.plate.indexOfChild(chip.icon);
            View fresh = TabIcons.build(mActivity, mIcon, tint);
            if (chip.icon == null) {
                // First paint: the icon belongs before the title, which is the only other
                // child until the close box is added below.
                chip.plate.addView(fresh, 0);
            } else {
                chip.plate.removeView(chip.icon);
                chip.plate.addView(fresh, Math.max(0, at));
            }
            chip.icon = fresh;
            chip.iconTag = mIcon;
            chip.iconTint = tint;
        }
        chip.title.setTextColor(coloured ? onFill : active ? Theme.TEXT : Theme.TEXT_DIM);
        chip.close.setTextColor(coloured ? onFill : active ? Theme.TEXT_FAINT : 0x00000000);
        chip.close.setVisibility(active ? View.VISIBLE : View.INVISIBLE);

        // The mark for "something happened here": a bell, blinking, between the icon and the
        // title.
        //
        // A dot was the first attempt and it failed for a reason worth writing down: at 8dp
        // and one flat colour it is indistinguishable from a rendering artifact, and it says
        // nothing about what happened. A bell is legible at 12dp, names the event, and - with
        // the pulse below - is impossible to miss in peripheral vision, which is where a
        // background tab is.
        final View badge = chip.plate.findViewWithTag(BADGE_TAG);
        if (unread) {
            if (badge == null) {
                ImageView bell = new ImageView(mActivity);
                bell.setTag(BADGE_TAG);
                bell.setImageDrawable(new Chrome.Glyph("alert", Theme.accent()));
                bell.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                LinearLayout.LayoutParams blp =
                        new LinearLayout.LayoutParams(dp(BADGE_DP), dp(BADGE_DP));
                blp.rightMargin = dp(Theme.S2);
                blp.leftMargin = dp(1);
                bell.setLayoutParams(blp);
                chip.plate.addView(bell, indexOfTitle(chip));
            }
        } else if (badge != null) {
            chip.plate.removeView(badge);
        }

        // The pulse is on the whole tab, not on the bell.
        //
        // A blinking bell is a blinking dot: the eye finds it only if it was already looking
        // at the strip, which is exactly what a background tab is not. Pulsing the plate
        // instead makes the tab itself the signal - its fill, icon and title all rise and fade
        // together, so the movement is visible from wherever the eye actually is.
        pulsePlate(chip.plate, unread);

        // Any leftover colour dot from an earlier paint. The plate carries the colour now, so
        // a dot beside it would say the same thing twice.
        View stale = chip.plate.findViewWithTag("tabdot");
        if (stale != null) chip.plate.removeView(stale);
    }

    /**
     * Breathe the whole tab while it holds something unread.
     *
     * <p>Slow (900ms each way) and never fully transparent (0.35): a fast or total blink reads
     * as a rendering fault, and at this speed it reads as the tab asking to be looked at. The
     * opacity is the plate's, so the fill, the icon and the title dim together - one object
     * pulsing, not a light inside it.
     *
     * <p>Idempotent. Every repaint of the strip calls this, and a second animator stacked on a
     * running one would freeze the tab at whichever frame it was on.
     */
    private void pulsePlate(View plate, boolean unread) {
        if (plate == null) return;
        if (!unread) {
            if (Boolean.TRUE.equals(plate.getTag(PULSING_TAG))) {
                plate.setTag(PULSING_TAG, null);
                plate.animate().cancel();
                plate.setAlpha(1f);
            }
            return;
        }
        if (Boolean.TRUE.equals(plate.getTag(PULSING_TAG))) return;
        plate.setTag(PULSING_TAG, Boolean.TRUE);
        plate.animate().cancel();
        plate.setAlpha(1f);
        breathe(plate);
    }

    private void breathe(final View v) {
        v.animate().alpha(0.35f).setDuration(PULSE_MS)
                .setInterpolator(Motion.STANDARD)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (v.getParent() == null || !Boolean.TRUE.equals(v.getTag(PULSING_TAG))) {
                            v.setTag(PULSING_TAG, null);
                            return;
                        }
                        v.animate().alpha(1f).setDuration(PULSE_MS)
                                .setInterpolator(Motion.STANDARD)
                                .withEndAction(new Runnable() {
                                    @Override public void run() {
                                        if (v.getParent() != null
                                                && Boolean.TRUE.equals(v.getTag(PULSING_TAG))) {
                                            breathe(v);
                                        } else {
                                            v.setTag(PULSING_TAG, null);
                                        }
                                    }
                                }).start();
                    }
                }).start();
    }

    /** Where the title sits, so the unread mark can be inserted without appending. */
    private int indexOfTitle(Chip chip) {
        int at = chip.plate.indexOfChild(chip.title);
        return at < 0 ? chip.plate.getChildCount() : at;
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                mActivity.getResources().getDisplayMetrics());
    }
}
