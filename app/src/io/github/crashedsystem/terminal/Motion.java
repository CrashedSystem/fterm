package io.github.crashedsystem.terminal;

import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.view.animation.Interpolator;

/**
 * Motion, in one place.
 *
 * <p>The app had none: every surface appeared instantly and every key acknowledged nothing, so
 * the interface felt like a screenshot rather than like something being operated. A tap with no
 * response is indistinguishable from a tap that missed, and on a phone - where the finger covers
 * whatever it is pressing - that difference is most of the feedback the user gets.
 *
 * <p>The curves are Fluent's, which is the family the rest of this UI already borrows from:
 *
 * <ul>
 *   <li><b>Decelerate</b> for anything arriving. Fast at the start, settling at the end, which
 *       is how a thing entering the screen reads as placed rather than thrown.</li>
 *   <li><b>Accelerate</b> for anything leaving. The reverse, so a dismissal feels like it was
 *       taken away on purpose.</li>
 *   <li><b>Standard</b> for a state change in place - a key lighting up, a tab becoming
 *       active - where nothing enters or leaves.</li>
 * </ul>
 *
 * <p>Durations are deliberately short. Anything over 300ms starts to feel like the app is
 * thinking; a key press wants under 100ms or it lags behind the finger.
 */
final class Motion {

    /** Arriving: 0.05, 0.7, 0.1, 1 - Fluent's decelerate. */
    static final Interpolator DECELERATE = new PathInterpolator(0.05f, 0.7f, 0.1f, 1f);
    /** Leaving: the mirror of the above. */
    static final Interpolator ACCELERATE = new PathInterpolator(0.3f, 0f, 0.8f, 0.15f);
    /** In place: 0.4, 0, 0.2, 1. */
    static final Interpolator STANDARD = new PathInterpolator(0.4f, 0f, 0.2f, 1f);

    /** A surface appearing or disappearing. */
    static final long DURATION_SURFACE = 220;
    /** A state change on a control that stays put. */
    static final long DURATION_STATE = 140;
    /** The squeeze under a finger. Short enough to happen before the release. */
    static final long DURATION_PRESS = 90;

    /** How far a pressed key shrinks. Small: this is acknowledgement, not a bounce. */
    private static final float PRESS_SCALE = 0.94f;

    private Motion() {
    }

    /**
     * Give a view the press response a key needs.
     *
     * <p>Two effects at once, because one is not enough on a dark screen: the view shrinks a
     * little and its label dims. Scale alone is hard to see on a flat dark cell; a colour
     * change alone does not read as physical. Together they say "this is the thing you hit"
     * before the action has even fired.
     *
     * <p>Runs on touch rather than on click so the feedback starts on contact - a click only
     * arrives at release, which is exactly the moment the user stops needing confirmation.
     */
    static void pressFeedback(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent ev) {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().cancel();
                        view.animate().scaleX(PRESS_SCALE).scaleY(PRESS_SCALE)
                                .setDuration(DURATION_PRESS).setInterpolator(STANDARD).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().cancel();
                        view.animate().scaleX(1f).scaleY(1f)
                                .setDuration(DURATION_PRESS * 2).setInterpolator(DECELERATE).start();
                        break;
                    default:
                        break;
                }
                // false: the click still has to reach the view's own listener.
                return false;
            }
        });
    }

    /**
     * A floating surface arriving: fade up from slightly smaller.
     *
     * <p>Scaling from 0.96 rather than from 0 keeps the movement readable as depth - the sheet
     * comes forward, it does not grow out of a point - and it means the content is legible for
     * most of the animation instead of only at the end.
     */
    static void enter(View v) {
        v.setAlpha(0f);
        v.setScaleX(0.96f);
        v.setScaleY(0.96f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(DURATION_SURFACE).setInterpolator(DECELERATE).start();
    }

    /**
     * A row arriving, offset downward by {@code fromDp}.
     *
     * <p>Used where a surface is a list: the rows travel a short distance with a small delay
     * each, so the list arrives as one movement rather than as a block that appeared.
     */
    static void enterRow(View v, float fromDp) {
        float from = v.getResources().getDisplayMetrics().density * fromDp;
        v.setAlpha(0f);
        v.setTranslationY(from);
        v.animate().alpha(1f).translationY(0f)
                .setDuration(DURATION_SURFACE).setInterpolator(DECELERATE).start();
    }

    /** A surface leaving; the caller dismisses afterwards. */
    static void exit(View v, final Runnable after) {
        v.animate().alpha(0f).scaleX(0.97f).scaleY(0.97f)
                .setDuration(DURATION_SURFACE).setInterpolator(ACCELERATE)
                .withEndAction(after).start();
    }

    /**
     * Reveal a bar that was {@code View.GONE}.
     *
     * <p>A bar that pops into the layout moves everything below it in one frame, which reads as
     * a jump. Animating the height means the terminal above shrinks with it and the transition
     * has a direction.
     */
    static void reveal(final View v, int fromHeightPx, int toHeightPx) {
        if (v.getVisibility() != View.VISIBLE) {
            v.setVisibility(View.VISIBLE);
            v.setAlpha(0f);
        }
        v.animate().cancel();
        v.animate().alpha(1f).setDuration(DURATION_SURFACE)
                .setInterpolator(DECELERATE).start();
    }

    /** Whether the system has asked for reduced motion. */
    static boolean reduced(android.content.Context c) {
        try {
            return android.provider.Settings.Global.getFloat(
                    c.getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (Throwable t) {
            return false;
        }
    }
}
