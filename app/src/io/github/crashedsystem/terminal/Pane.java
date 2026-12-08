package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * The terminal pane: the whole area between the tab bar and the key bar, edge to edge.
 *
 * <p>It was briefly drawn as a rounded card floating on the page - a 12dp radius and 6dp of
 * margin on each side. That is the wrong shape for a terminal. A card says "this is an object
 * you can pick up"; a terminal is the screen, and the character grid has to reach the edges or
 * the app feels like it is running inside a box. It also cost real columns: 12dp of the width
 * is one character per line at this density, for no information gained.
 *
 * <p>What is left is the only thing that was ever needed: the frame holds the terminal and the
 * page keeps its colour. No radius, no inset, no outline.
 */
final class Pane {

    /** Nothing is rounded and nothing is inset: the pane fills its row. */
    private static final float RADIUS_DP = 0f;
    private static final float SIDE_DP = 0f;
    private static final float TOP_DP = 0f;
    private static final float BOTTOM_DP = 0f;

    private static final String CARD_TAG = "pane-card";
    private static final String HOLDER_TAG = "pane-holder";

    private Pane() {
    }

    /**
     * The holder to add to the root column, and the card inside it.
     *
     * <p>Two views, deliberately. The holder is what the layout weights and what the page
     * colour goes on; the card is the clipped, outlined surface the terminal draws inside.
     * The activity keeps the <em>card</em> as its terminal frame, because the splash and the
     * inset pass both operate on "the view that contains the terminal" - and if they were given
     * the holder, the splash would remove the card and the terminal with it, which is exactly
     * the stuck "connecting" frame this came from.
     */
    static FrameLayout attach(Activity activity, View terminal) {
        FrameLayout card = new FrameLayout(activity);
        card.setTag(CARD_TAG);
        card.addView(terminal, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        FrameLayout holder = new FrameLayout(activity);
        holder.setTag(HOLDER_TAG);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.leftMargin = Theme.dp(activity, SIDE_DP);
        lp.rightMargin = Theme.dp(activity, SIDE_DP);
        lp.topMargin = Theme.dp(activity, TOP_DP);
        lp.bottomMargin = Theme.dp(activity, BOTTOM_DP);
        holder.setLayoutParams(lp);
        holder.addView(card, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return holder;
    }

    /** The card inside the holder: the view the activity treats as the terminal's frame. */
    static FrameLayout card(View holder) {
        if (holder == null) return null;
        View v = holder.findViewWithTag(CARD_TAG);
        return v instanceof FrameLayout ? (FrameLayout) v : null;
    }

    /**
     * Repaint the page and the card's edge.
     *
     * <p>One call rather than two assignments in the activity: the page colour and the edge
     * that sits on it have to move as a pair, and splitting them is how they drift apart when
     * someone adds a third tone later.
     */
    static void applyScheme(View holder, boolean oled) {
        if (holder == null) return;
        // Transparent, not the page colour. The pane is Mica's content layer: a solid fill
        // here covers the material before the terminal draws a single cell, which is exactly
        // why the grain was invisible no matter how strong it was made.
        holder.setBackgroundColor(0x00000000);
    }

}
