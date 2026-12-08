package io.github.crashedsystem.terminal;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;

import java.util.Random;

/**
 * The grain that makes Mica Mica.
 *
 * <p>Mica is often described as "a subtle wallpaper tint", and that description is what makes
 * people build it wrong - a flat fill at the right grey looks like a flat fill, however
 * carefully the grey was chosen. What actually separates Mica from a solid colour is noise: a
 * sparse, very low-alpha speckle across the whole backdrop. It is why a WinUI window reads as a
 * surface rather than as a rectangle, and it is the thing every hand-rolled attempt misses.
 *
 * <p>The grain is a 128dp tile generated once and repeated with a {@link BitmapShader}, not a
 * per-pixel effect. At this size the tile is invisible as a tile - the eye cannot find the
 * repeat in noise this faint - and it costs one small bitmap for the life of the process.
 *
 * <p>Alpha is deliberately tiny (about 4% of pixels touched at 8-14 alpha). Anything stronger
 * reads as film grain or as a broken renderer, and the effect has to survive being stared at
 * for eight hours in a terminal.
 */
final class Grain {

    /** The tile's side in pixels. Power of two, though nothing depends on that. */
    private static final int TILE = 128;
    /**
     * A pixel is speckled at all this often.
     *
     * <p>0.045 was the WinUI-adjacent value and it measured invisible: over a {@code #17191e}
     * base, an 8-14 alpha speck moves the channel by less than one 8-bit step, so the tile
     * composited to nothing at any zoom. 0.16 with the alpha below is the point where a
     * screenshot at 100% shows texture without the field reading as dirt.
     */
    private static final float DENSITY = 0.16f;

    private static Bitmap sTile;

    private Grain() {
    }

    /**
     * Paint the grain over a canvas.
     *
     * <p>Two passes: slightly darker specks and slightly lighter ones, at half the density
     * each. One pass of a single colour reads as dirt on the screen; the pair reads as the
     * texture of a material, because real surfaces have both.
     *
     * @param alpha scale on the whole effect, 0 for none. Multiply by the theme's own weight.
     */
    static void draw(Canvas canvas, float alpha) {
        if (alpha <= 0f) return;
        Paint p = new Paint();
        p.setShader(shader());
        p.setAlpha(Math.round(255 * Math.min(1f, alpha)));
        canvas.drawRect(0, 0, canvas.getWidth(), canvas.getHeight(), p);
    }

    /**
     * The grain as a tiled drawable, for painting over a surface that already has its own fill.
     *
     * <p>This is the path the terminal uses: the backdrop's own grain is behind an almost
     * opaque pane and never shows, so the same tile is drawn over the pane's colour instead.
     * Both share this one bitmap, so the terminal and the chrome have identical texture - the
     * point of the material is that every surface is cut from it.
     */
    static android.graphics.drawable.Drawable tile(final float alpha) {
        return new android.graphics.drawable.Drawable() {
            private final Paint paint = new Paint();

            @Override public void draw(Canvas canvas) {
                paint.setShader(shader());
                paint.setAlpha(Math.round(255 * Math.min(1f, alpha)));
                canvas.drawRect(getBounds(), paint);
            }

            @Override public void setAlpha(int a) { paint.setAlpha(a); }
            @Override public void setColorFilter(android.graphics.ColorFilter cf) {
                paint.setColorFilter(cf);
            }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    private static Shader shader() {
        if (sTile == null) sTile = build();
        return new BitmapShader(sTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    private static Bitmap build() {
        Bitmap bmp = Bitmap.createBitmap(TILE, TILE, Bitmap.Config.ARGB_8888);
        // A fixed seed: the grain must not shimmer between launches. A different noise every
        // start would read as the display flickering, which is the one thing worse than flat.
        Random rnd = new Random(0x4D696361L);   // "Mica"
        int[] px = new int[TILE * TILE];
        for (int i = 0; i < px.length; i++) {
            if (rnd.nextFloat() > DENSITY) {
                px[i] = 0x00000000;
                continue;
            }
            boolean light = rnd.nextBoolean();
            // 18-34: three to four 8-bit steps over the base, which survives compositing and
            // survives the panel's own gamma. Below ~16 the speck is rounded away.
            int a = 18 + rnd.nextInt(17);
            // White speckles highlight, black ones shade. Both at the same tiny alpha.
            px[i] = (a << 24) | (light ? 0x00FFFFFF : 0x00000000);
        }
        bmp.setPixels(px, 0, TILE, 0, 0, TILE, TILE);
        return bmp;
    }
}
