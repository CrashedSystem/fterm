package io.github.crashedsystem.terminal;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The row of keys above the soft keyboard.
 *
 * <p>Two docked rows of six cells: Esc Tab Home End PgUp PgDn over Ctrl Alt and the four
 * arrows. Nothing scrolls and nothing hides - a phone cannot afford a gesture to reach a key
 * it uses ten times a minute.
 *
 * <p>There are no boxes. The cells are separated by a single vertical rule and the bar by one
 * horizontal rule, both at the same weight, and nothing else is drawn. Earlier versions drew
 * every key as a rounded filled rectangle, which is the shape of a calculator: twelve 200dp
 * plates of colour with three characters floating in each, reading as a keypad laid over a
 * terminal rather than as the top edge of the terminal. A key bar is chrome, not furniture -
 * the division is the only thing that has to be visible, and the fills were doing nothing but
 * adding weight to the heaviest part of the screen.
 *
 * <p>The modifiers are sticky rather than held: a phone cannot press two keys at once, so CTRL
 * latches and the next keystroke releases it. That release lives in MainActivity's onCodePoint,
 * not here - this only renders the latched state.
 *
 * <p>Function keys live on a second layer, reached by the switch on the right edge. It is one
 * full-height column rather than a pair of small tabs: the tabs this replaced were 16dp wide,
 * sat on top of Esc and PgDn, and were drawn at a contrast that hid them, so the F keys were
 * reachable only by luck.
 *
 * <p>There is no swipe. A gesture that changes the meaning of the next key press is the wrong
 * thing to make hidden and irreversible-feeling: it fires on release, after the finger has
 * already moved, and nothing on screen told the user it existed.
 */
final class KeyBar {

    /** What a key press means to the terminal. */
    interface Action {
        /** A named special key: tab, esc, left, right, up, down. */
        void special(String name);

        /** Raw bytes to write (e.g. ^C). */
        void raw(String bytes);

        void toggleKeyboard();

        /** The terminal's own paste (clipboard image detection included). */
        void paste();

        /** A function key: 1..12. */
        void function(int number);
    }

    // The bar's job is to be reachable, not to be looked at. Keys therefore get almost no
    // fill of their own - they are separated by a 2dp gap in the page colour, which reads as
    // a seam between keys rather than as twelve grey slabs. A momentary key brightens on
    // touch; a latched modifier is the only thing that takes the accent. Twelve equal
    // mid-grey rectangles was the single heaviest element on the screen, and it was the
    // thing that made the app look like a tool rather than a product.
    // Key labels are TEXT_DIM, not TEXT_FAINT: a faint label on a faint fill reads as a
    // disabled control, and these are the most-pressed things on the screen. The fill is what
    // stays quiet; the word on it does not.
    private static final int KEY_TEXT = Theme.TEXT_DIM;


    /** Two key heights: a modifier is a row of its own, a key is what you press. */
    private static final int KEY_GAP_DP = 2;
    private static final int ROW_GAP_DP = 2;

    /**
     * A key's height.
     *
     * <p>44dp, not the 32 it was. Two rows of 32 left most of the bar's cells below the 48dp
     * minimum touch target once the gaps were taken out, which is why keys felt like they had
     * to be hit rather than pressed. The terminal gives up 12dp per row for this.
     */
    /**
     * A key's height: 38dp, not 44.
     *
     * <p>44dp is the touch-target minimum for a control the user has to acquire and aim at. A
     * key bar is not that - the whole bar is a target, the six cells across the screen are
     * 200dp wide, and a thumb lands on one of them without looking. What 44dp cost was 18dp of
     * terminal, per launch, forever. 38dp keeps the rows comfortable and gives the pane back
     * the height.
     */
    private static final int KEY_H_DP = 30;

    /** A latched key's corner. The only shape the bar draws. */
    private static final int KEY_RADIUS_DP = 6;


    /** The bar's own height: two rows, the gap between them, and the padding around them. */
    static final float HEIGHT_DP = KEY_H_DP * 2 + ROW_GAP_DP + 6;

    /**
     * How wide the keys are allowed to spread.
     *
     * <p>Six cells with weight 1 fill whatever width they are given, and a 12" tablet gives
     * them 210dp each - a strip of panels rather than keys, with the outer two further from a
     * thumb than any phone key has ever been. Past a comfortable key width the whole bar stops
     * growing and centres instead.
     */
    private static final int MAX_CONTENT_DP = 520;

    private final Context mContext;
    private final Action mAction;
    private final LinearLayout mRow;
    private final LinearLayout mUserRow;
    private final LinearLayout mRoot;
    private final FrameLayout mInner;
    private final FrameLayout mFrame;
    /** The layer switch on the right edge; see {@link #layerSwitch}. */
    private View mSwitch;

    /** Its width, reserved out of the row so no key sits under it. */
    private static final int LAYER_W_DP = 30;

    /** True while the bar shows F1..F12 instead of the main layer. */
    private boolean mFnLayer;

    /** Which surface tone the cells are painted on: OLED has its own. */
    private boolean mOled;

    /** One repeat chain for the whole bar: two fingers cannot hold two keys here. */
    private final KeyRepeat mRepeat = new KeyRepeat();
    /** Set when the current touch turned into a repeat, so release does not add one more. */
    private boolean mRepeated;

    private boolean mCtrl, mAlt, mShift;

    KeyBar(Context context, Action action) {
        mContext = context;
        mAction = action;

        mRoot = new LinearLayout(context);
        mRoot.setOrientation(LinearLayout.VERTICAL);
        // The bar is taller than its two rows by the navigation-bar inset plus 8dp of slack
        // (EdgeToEdge raises the height and pads the bottom). Without centring, the rows sit
        // at the top and the gap shows as a band under the keys - the keys looked like they
        // had sunk to the floor of the screen when in fact the bar had grown downward.
        mRoot.setGravity(Gravity.CENTER_VERTICAL);
        // Symmetric 4dp: with the edge tabs gone there is nothing overlaid on the first and
        // last cells any more, so the keys can reach the screen edge and stay wide.
        // The right inset holds the layer switch clear of PgUp and PgDn; the left stays
        // symmetric so the first column is not pushed off-centre against the rest.
        mRoot.setPadding(dp(Theme.S1), dp(3), dp(Theme.S1) + dp(LAYER_W_DP), dp(3));

        mRow = new LinearLayout(context);
        mUserRow = new LinearLayout(context);
        for (LinearLayout row : new LinearLayout[]{mRow, mUserRow}) {
            row.setOrientation(LinearLayout.HORIZONTAL);
        }

        mFrame = new FrameLayout(context);
        // The keys live in a centred, width-capped layer of their own: the frame is what the
        // system draws behind and insets, and it must stay full width for the bar to reach the
        // edges of a phone screen.
        mInner = new FrameLayout(context);
        mInner.addView(mRoot, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // The layer switch, overlaid on the right edge. It existed before as a pair of 16dp
        // tabs - below the touch minimum, sitting on Esc and PgDn, and drawn at a contrast
        // that hid them - so it was removed and replaced by a swipe. A swipe alone is not
        // enough: it is undiscoverable, and a user who never swipes never reaches F1..F12.
        // One button, one gesture, both paths to the same place.
        mSwitch = layerSwitch();
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                dp(LAYER_W_DP), ViewGroup.LayoutParams.MATCH_PARENT);
        slp.gravity = Gravity.END;
        mInner.addView(mSwitch, slp);
        FrameLayout.LayoutParams innerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        innerLp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
        mFrame.addView(mInner, innerLp);
        // Width is known only after the first layout pass, so the clamp runs there and on
        // every resize (a DeX window is resized as often as it is moved).
        mFrame.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> clampWidth());

        buildLayer(false);
    }

    private void clampWidth() {
        int avail = mFrame.getWidth() - mFrame.getPaddingLeft() - mFrame.getPaddingRight();
        if (avail <= 0) return;
        ViewGroup.LayoutParams lp = mInner.getLayoutParams();
        int want = Math.min(avail, dp(MAX_CONTENT_DP));
        if (lp.width == want) return;
        lp.width = want;
        mInner.setLayoutParams(lp);
    }

    private void buildLayer(boolean fnLayer) {
        mFnLayer = fnLayer;
        mRow.removeAllViews();
        mUserRow.removeAllViews();
        mRoot.removeAllViews();

        if (fnLayer) {
            for (int i = 1; i <= 6; i++) {
                final int n = i;
                addGridCell(mRow, "F" + i, () -> mAction.function(n), "f" + i);
            }
            for (int i = 7; i <= 12; i++) {
                final int n = i;
                addGridCell(mUserRow, "F" + i, () -> mAction.function(n), "f" + i);
            }
        } else {
            addGridCell(mRow, "Esc",    () -> mAction.special("esc"),  "esc");
            addGridCell(mRow, "Tab",    () -> mAction.special("tab"),  "tab");
            addGridCell(mRow, "Home",   () -> mAction.special("home"), "home");
            addGridCell(mRow, "\u2191", () -> mAction.special("up"),   "up");
            addGridCell(mRow, "End",    () -> mAction.special("end"),  "end");
            addGridCell(mRow, "PgUp",   () -> mAction.special("pgup"), "pgup");

            addGridCell(mUserRow, "Ctrl",  () -> toggleMod("ctrl"), "ctrl");
            addGridCell(mUserRow, "Alt",   () -> toggleMod("alt"),  "alt");
            addGridCell(mUserRow, "\u2190", () -> mAction.special("left"),  "left");
            addGridCell(mUserRow, "\u2193", () -> mAction.special("down"),  "down");
            addGridCell(mUserRow, "\u2192", () -> mAction.special("right"), "right");
            addGridCell(mUserRow, "PgDn",  () -> mAction.special("pgdn"),  "pgdn");
        }

        LinearLayout.LayoutParams first = rowParams();
        first.bottomMargin = dp(ROW_GAP_DP);
        mRoot.addView(mRow, first);
        mRoot.addView(mUserRow, rowParams());

        refresh();
    }

    /**
     * The layer switch: a chevron and a hint of which way the bar can go.
     *
     * <p>Two taps in one place rather than a left/right pair. The bar only ever has two layers,
     * so a single control that says where you are going is one target to learn instead of two,
     * and it cannot be confused with the arrow keys - which are the one group of keys it sits
     * next to.
     *
     * <p>It is {@link #KEY_H_DP} tall and 30dp wide, which is under the 48dp guideline on one
     * axis. That is deliberate and is the reason it is a full-height column: 30 x 68dp of
     * touch area, overlapping both rows, so a thumb does not have to aim at a row either.
     */
    private View layerSwitch() {
        final TextView t = new TextView(mContext);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setTextSize(Theme.T_LARGE);
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(v -> {
            setFnLayer(!mFnLayer);
            pressIn(v);
            v.postDelayed(() -> pressOut(v), Motion.DURATION_PRESS);
        });
        paintSwitch(t);
        return t;
    }

    /**
     * The chevron points the way the bar will move: up to reach F1..F12, down to come back.
     *
     * <p>The arrow glyphs, not U+2303/U+2304: those two are technical-drawing characters whose
     * width and weight differ from every other glyph on the bar, and they render as hairlines
     * beside the arrow keys they are meant to sit next to.
     */
    private void paintSwitch(TextView t) {
        t.setText(mFnLayer ? "\u2193" : "\u2191");
        t.setTextColor(Theme.TEXT_DIM);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Theme.key(mOled));
        d.setCornerRadius(dp(KEY_RADIUS_DP));
        t.setBackground(d);
    }

    /** Switch between the main keys and F1..F12. */
    private void setFnLayer(boolean fnLayer) {
        if (mFnLayer == fnLayer) return;
        mRepeat.stop();
        buildLayer(fnLayer);
        if (mSwitch instanceof TextView) paintSwitch((TextView) mSwitch);
    }

    /** The view to add to the layout. */
    View view() {
        return mFrame;
    }

    boolean ctrl() { return mCtrl; }
    boolean alt() { return mAlt; }
    boolean shift() { return mShift; }

    /** Release every latched modifier; called after a keystroke has used them. */
    void clear() {
        mCtrl = mAlt = mShift = false;
        refresh();
    }

    void setVisible(boolean visible) {
        mFrame.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) mRepeat.stop();
    }

    /** Stop any hold in progress; called when the window loses focus. */
    void cancelRepeat() {
        mRepeat.stop();
    }

    /**
     * Recolour the bar for a scheme.
     *
     * <p>The bar takes {@link Theme#root}, the same tone as the tab bar and the frame around
     * the terminal: three surfaces that used to be three different greys now read as one
     * bracket around the pane. The key cells are the only thing that steps up from it.
     */
    void applyTheme(boolean oled) {
        mOled = oled;
        // The bar is a commanding layer: one opaque step above the page, in the user's own
        // hue. Translucent showed the backdrop but withheld the colour, which is why the key
        // bar stayed grey while everything else moved.
        mFrame.setBackground(MicaBackdrop.commanding(oled));
        mInner.setBackground(null);
        mRoot.setBackground(null);
        mRow.setBackground(null);
        mUserRow.setBackground(null);
        refresh();
    }

    /**
     * A row is a fixed 44dp, not a share of whatever the bar was given.
     *
     * <p>Weighted rows meant the key height was decided by a number in MainActivity (88dp minus
     * padding, split in two), and every inset change silently resized the keys. Two 44dp rows
     * plus their gaps is the bar's own height, so the cells are the size they were designed at
     * whatever the system does with the window.
     */
    private LinearLayout.LayoutParams rowParams() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(KEY_H_DP));
    }

    /** Modifier latch - CTRL/ALT/SHIFT share one state and one visual. */
    private void toggleMod(String kind) {
        switch (kind) {
            case "ctrl": mCtrl = !mCtrl; break;
            case "alt": mAlt = !mAlt; break;
            case "shift": mShift = !mShift; break;
            default: break;
        }
        refresh();
    }

    /**
     * One grid cell: the label centred in the cell, the cell is the whole touch target.
     *
     * <p>Press fires the key immediately, holding keeps firing it (see {@link KeyRepeat}).
     * The repeat is owned by the bar, not by the cell, so switching layers mid-hold or
     * hiding the bar cannot leave a chain behind: every one of those paths stops the same
     * chain, and the chain also caps itself.
     */
    private void addGridCell(LinearLayout row, String label, Runnable action, final String tag) {
        final TextView cell = new TextView(mContext);
        cell.setText(label);
        // A key label is one to four characters, so it is set as a word rather than as body
        // copy: medium weight, tight padding, and no font padding at all. Without the weight
        // the twelve labels read as paragraphs sitting in boxes.
        cell.setTextSize(isArrow(label) ? Theme.T_LARGE : Theme.T_BODY);
        // TEXT_DIM, not TEXT: the keys are the quietest text on screen, because the eye
        // belongs in the terminal above them. Bright labels here pull attention downward all
        // day long.
        cell.setTextColor(KEY_TEXT);
        cell.setGravity(Gravity.CENTER);
        cell.setIncludeFontPadding(false);
        // No background of its own: a touch wash only while a finger is down. This is the
        // mterm bar, and the difference from every earlier attempt is that the keys are not
        // objects. There is no fill, no border and no radius at rest - the six labels per row
        // are simply laid out and the space between them is the division. A bar of twelve
        // drawn keys is a keypad; a bar of twelve words is chrome, which is what this is.
        cell.setBackground(pressWash());
        cell.setClickable(true);
        cell.setFocusable(true);
        cell.setTag(tag);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        cell.setLayoutParams(lp);

        cell.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mRepeated = false;
                    mRepeat.start(() -> {
                        mRepeated = true;
                        action.run();
                    });
                    // The response starts on contact, not on release: a click arrives after
                    // the finger has already lifted, which is the moment the confirmation is
                    // no longer needed.
                    pressIn(v);
                    // false: the view still gets its click on release, which is the single
                    // press path. The repeat has already sent everything after the delay.
                    return false;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    mRepeat.stop();
                    pressOut(v);
                    return false;
                default:
                    return false;
            }
        });
        cell.setOnClickListener(v -> {
            if (mRepeated) {
                // The hold already sent this key a number of times; the release click is the
                // one duplicate worth suppressing.
                mRepeated = false;
                return;
            }
            action.run();
        });
        row.addView(cell);
    }

    /** True while the bar shows F1..F12; the activity's hardware handler reads this too. */
    boolean fnLayer() {
        return mFnLayer;
    }

    private void refresh() {
        java.util.ArrayList<View> all = new java.util.ArrayList<>();
        collectViews(mRoot, all);
        for (View v : all) {
            if (!(v instanceof TextView)) continue;
            Object tag = v.getTag();
            if (tag == null) continue;
            boolean on;
            switch (tag.toString()) {
                case "ctrl": on = mCtrl; break;
                case "alt": on = mAlt; break;
                case "shift": on = mShift; break;
                default: continue;
            }
            // Latched = a SOLID blue background replaces the state list entirely. Toggling
            // through a StateListDrawable's inner gradient was unreliable: getCurrent()
            // returns whichever state drawable is active, so the recolour sometimes landed
            // on the pressed copy and the latch looked like it did nothing.
            if (on) {
                // A latched modifier is the one shape the bar draws: a filled pill. With no
                // resting key shapes, the pill cannot be confused with a key's fill - it is
                // the only thing on the row with a boundary, which is exactly the signal.
                GradientDrawable latched = new GradientDrawable();
                latched.setColor(Theme.accent());
                // Pressed while latched uses the ramp's dark step, not a darker fill of the
                // same hue: the WinUI ramp is what keeps a latched key looking like the same
                // control in every state rather than like a different blue each time.
                GradientDrawable latchedPressed = new GradientDrawable();
                latchedPressed.setColor(Theme.accentPressed());
                latchedPressed.setCornerRadius(dp(KEY_RADIUS_DP));
                android.graphics.drawable.StateListDrawable states =
                        new android.graphics.drawable.StateListDrawable();
                states.addState(new int[]{android.R.attr.state_pressed}, latchedPressed);
                states.addState(new int[]{}, latched);
                v.setBackground(states);
                ((TextView) v).setTextColor(0xffffffff);
            } else {
                v.setBackground(pressWash());
                ((TextView) v).setTextColor(KEY_TEXT);
            }
        }
    }

    /**
     * What a cell shows while it is being pressed, and nothing at rest.
     *
     * <p>A terminal's key bar is chrome: it has to be reachable without being looked at, and
     * the eye belongs in the pane above. Drawing twelve rounded plates makes the bar the
     * heaviest thing on the screen and turns the keys into furniture. What a key needs is a
     * confirmation that the press landed - a wash for the duration of the touch - and nothing
     * else. That is the whole visual.
     */
    private android.graphics.drawable.Drawable pressWash() {
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(Theme.keyPressed(mOled));
        pressed.setCornerRadius(dp(KEY_RADIUS_DP));

        android.graphics.drawable.StateListDrawable sl =
                new android.graphics.drawable.StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sl.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(0x00000000));
        return sl;
    }

    /**
     * A key under a finger: it shrinks a little and its label brightens.
     *
     * <p>Two cues rather than one, because neither survives alone on this bar. Scale is hard to
     * see on a cell with no fill to compare against, and a colour change alone does not read as
     * something being pushed. Together they are unmistakable without adding back the plate that
     * the whole redesign removed.
     */
    private void pressIn(View v) {
        v.animate().cancel();
        v.animate().scaleX(0.94f).scaleY(0.94f).alpha(1f)
                .setDuration(Motion.DURATION_PRESS)
                .setInterpolator(Motion.STANDARD).start();
        if (v instanceof TextView) ((TextView) v).setTextColor(Theme.TEXT);
    }

    /** Release: back to rest over twice the press duration, so it settles rather than snaps. */
    private void pressOut(View v) {
        v.animate().cancel();
        v.animate().scaleX(1f).scaleY(1f)
                .setDuration(Motion.DURATION_PRESS * 2)
                .setInterpolator(Motion.DECELERATE).start();
        // The label's colour is the latched state's business too, so it is re-derived rather
        // than simply reset - a Ctrl press while latched must stay accent-coloured.
        if (v instanceof TextView) {
            boolean latched = v.getTag() != null
                    && ("ctrl".equals(v.getTag().toString()) && mCtrl
                        || "alt".equals(v.getTag().toString()) && mAlt);
            ((TextView) v).setTextColor(latched ? Theme.accent() : KEY_TEXT);
        }
    }

    /** The four arrows are set a size up: they are glyphs, and a glyph at body size is small. */
    private static boolean isArrow(String label) {
        return "\u2190".equals(label) || "\u2191".equals(label)
                || "\u2192".equals(label) || "\u2193".equals(label);
    }

    private void collectViews(ViewGroup group, java.util.ArrayList<View> out) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View c = group.getChildAt(i);
            out.add(c);
            if (c instanceof ViewGroup) collectViews((ViewGroup) c, out);
        }
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, mContext.getResources().getDisplayMetrics()));
    }
}
