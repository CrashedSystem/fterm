package io.github.crashedsystem.terminal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;

/**
 * The Mica backdrop: base colour, a soft vertical wash, and grain.
 *
 * <p>Mica Alt is the variant Microsoft recommends for an app with a tabbed title bar, which is
 * what this is - the tabs are in the window chrome, not in the content. Its hierarchy is three
 * layers:
 *
 * <ol>
 *   <li><b>Base</b> - the page colour, sampling the "desktop" in WinUI terms. Here it is the
 *       terminal's own background, so the material and the content agree.</li>
 *   <li><b>Commanding layer</b> - the tab bar, lifted off the base by a translucent white
 *       overlay rather than by a different colour. That is the whole trick: layers stack with
 *       alpha, so they stay related, and a theme change moves all of them at once.</li>
 *   <li><b>Content layer</b> - the terminal pane, on {@code LayerFillColorDefault}.</li>
 * </ol>
 *
 * <p>The wash is a 3% top-to-bottom gradient. It is nearly invisible on its own and that is
 * intended: Mica's job is to stop a large flat area from reading as dead space, not to be
 * noticed.
 *
 * <p>Grain is drawn last, over everything the backdrop covers, because in a real Mica window
 * the noise is in the material - not in any of the surfaces stacked on it.
 */
final class MicaBackdrop extends FrameLayout {

    /** Grain strength. The WinUI noise is this faint; see {@link Grain}. */
    private static final float GRAIN = 0.55f;

    private final Paint mWash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean mOled;

    MicaBackdrop(Context context) {
        super(context);
        setWillNotDraw(false);
    }

    /** Wrap the app's column in a Mica backdrop and return the backdrop to set as content. */
    static MicaBackdrop wrap(Context context, View column) {
        MicaBackdrop backdrop = new MicaBackdrop(context);
        backdrop.addView(column, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        return backdrop;
    }

    void apply(boolean oled) {
        mOled = oled;
        mWash.setShader(new android.graphics.LinearGradient(
                0, 0, 0, Math.max(1, getHeight()),
                Theme.micaTop(oled), Theme.micaBottom(oled),
                android.graphics.Shader.TileMode.CLAMP));
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        apply(mOled);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        // Base first, then the wash, then grain, then the children. Drawing the base here
        // rather than with setBackground keeps all three in one place and in one order.
        canvas.drawColor(Theme.micaBase(mOled));
        canvas.drawRect(0, 0, getWidth(), getHeight(), mWash);
        Grain.draw(canvas, GRAIN);
        super.dispatchDraw(canvas);
    }

    /**
     * Mica's commanding layer: a translucent overlay, not a colour.
     *
     * <p>Compiling "white at 4%" against the base here would give a workable grey, but it would
     * stop being a layer: a later change to the base would no longer move the bar with it, and
     * the bar would drift away from the material it is supposed to sit on.
     */
    static GradientDrawable commanding(boolean oled) {
        GradientDrawable d = new GradientDrawable();
        // A step of the major colour. It used to be a 5% white overlay, which is WinUI's
        // answer and is why the bars stayed grey: 5% white over a chosen hue withholds the hue
        // from the two surfaces that frame the screen. An opaque step keeps them related to the
        // colour the user picked and still distinct from the pane between them.
        d.setColor(oled ? 0xff0a0a0a : Theme.barFill());
        return d;
    }
}
