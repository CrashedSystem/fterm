package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

/**
 * The bar above the terminal: the tab strip, then the split button.
 *
 * <p>One surface, not three. The bar, the strip and the terminal's frame all take
 * {@link Theme#bar} / {@link Theme#root}, so there is no tonal seam where the tab row meets
 * the pane below it; the tabs themselves are the only thing that steps up. The previous
 * version had the bar at {@code #2b2b2b}, the terminal at {@code #1e1e1e} and the strip at a
 * third value, which drew a visible edge across the screen.
 *
 * <p>The row is a ContentPresenter for the tabs and a SplitButton - a plus that opens a tab and
 * a chevron that opens the dropdown. No hamburger, no gear: settings is a row in the dropdown.
 */
final class TabBar {

    /** The pieces the activity needs to keep, and the two gestures the buttons carry. */
    static final class Parts {
        LinearLayout top;
        HorizontalScrollView scroll;
        LinearLayout strip;
    }

    /** The bar's height without system insets. Tall enough for a 34dp pill and its margins. */
    static final float HEIGHT_DP = 44f;

    private TabBar() {
    }

    /**
     * Build the row.
     *
     * @param onNewTab  the plus; the primary half of the split button
     * @param onMenu    the chevron, and the plus's long press
     */
    static Parts build(Activity activity, Runnable onNewTab, View.OnClickListener onMenu) {
        Parts parts = new Parts();

        parts.strip = new LinearLayout(activity);
        parts.strip.setOrientation(LinearLayout.HORIZONTAL);
        // Centre, not bottom: the plates are 34dp in a 40dp bar, and the buttons beside them
        // are shorter still - bottom-gravity left the two split-button halves below the tab's
        // centre line, which read as a misaligned pair.
        parts.strip.setGravity(Gravity.CENTER_VERTICAL);
        // A margin at each end of the strip, not just on the first tab: with only the plate's
        // own padding, a single tab starts flush against the screen edge and the row looks
        // like it fell over. The gap before "+" does the same job on the right.
        parts.strip.setPadding(dp(activity, 8), dp(activity, 3), dp(activity, 8), 0);

        parts.scroll = new HorizontalScrollView(activity);
        parts.scroll.setHorizontalScrollBarEnabled(false);
        parts.scroll.setFillViewport(false);
        // Weight 1, not wrap_content: the strip must be the thing that gives way when the tabs
        // do not fit. With wrap_content the plates and the two buttons together were wider than
        // the bar at three tabs, and the chevron - the last child - was what got cut off.
        parts.scroll.setLayoutParams(new LinearLayout.LayoutParams(0, dp(activity, HEIGHT_DP), 1f));
        parts.scroll.addView(parts.strip);

        View plus = Chrome.icon(activity, "plus", 26, false, v -> onNewTab.run());
        View drop = Chrome.icon(activity, "chevron", 20, true, onMenu);
        // The two halves of the split button are a pair, so they get one touch target's worth
        // of air between them and the tabs; the old row set both flush against the scroll view
        // and the plus read as part of the last tab.
        LinearLayout.LayoutParams plusLp = new LinearLayout.LayoutParams(dp(activity, 34), dp(activity, 34));
        plusLp.leftMargin = dp(activity, 2);
        plus.setLayoutParams(plusLp);
        drop.setLayoutParams(new LinearLayout.LayoutParams(dp(activity, 28), dp(activity, 34)));
        drop.setPadding(dp(activity, 2), dp(activity, 7), dp(activity, 6), dp(activity, 7));
        // Long-press "+" opens the dropdown too: it is the gesture that was here before, and
        // it costs nothing to keep for a hand that has already learned it.
        plus.setOnLongClickListener(v -> {
            onMenu.onClick(v);
            return true;
        });

        parts.top = new LinearLayout(activity);
        parts.top.setOrientation(LinearLayout.HORIZONTAL);
        parts.top.setGravity(Gravity.CENTER_VERTICAL);
        parts.top.setPadding(dp(activity, 2), 0, dp(activity, 2), 0);
        parts.top.addView(parts.scroll);
        parts.top.addView(plus);
        // No gap between the two: they read as the one split button they are.
        parts.top.addView(drop);
        parts.top.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, HEIGHT_DP)));
        return parts;
    }

    private static int dp(Activity activity, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                activity.getResources().getDisplayMetrics()));
    }
}
