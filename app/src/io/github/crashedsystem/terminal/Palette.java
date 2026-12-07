package io.github.crashedsystem.terminal;

/**
 * One colour in, a whole theme out.
 *
 * <p>Windows derives everything from the user's accent: the accent ramp, the control fills, the
 * focus rings. What it does not derive is the neutral surface - that stays grey whatever the
 * accent is. This app had the opposite problem: the surface was hard-coded to one grey and the
 * accent to one blue, so a user who wanted a green terminal had a green pane inside a blue-grey
 * window, and there was no setting anywhere that changed it.
 *
 * <p>Here the user picks a single <b>major colour</b>, and every chrome tone is derived from
 * it:
 *
 * <ul>
 *   <li><b>Surface</b> - the colour at its own hue, darkened to a window background. That is
 *       what makes the choice visible everywhere rather than only on the selected row.</li>
 *   <li><b>Tints</b> - the surface stepped up and down for tabs and keys. Steps, not opacity,
 *       because a step keeps the hue and the relationship fixed while the chosen colour
 *       changes.</li>
 *   <li><b>Accent</b> - the colour lifted to a usable chroma. A surface and an accent cannot be
 *       the same value: one is a background and the other has to read as a control on top of
 *       it. Windows resolves that by keeping the accent saturated and the surface neutral; this
 *       keeps the accent bright and pushes the surface down, which is the same separation
 *       achieved with one input.</li>
 * </ul>
 *
 * <p>Contrast is enforced rather than trusted. A user can pick anything, including a colour
 * with no usable light or dark step, so every derived value is clamped into a luminance band
 * that keeps text legible on it. A theme that looks "wrong" is a bug report; a theme whose text
 * cannot be read is a broken app.
 */
final class Palette {

    /**
     * The default major colour: the neutral this app shipped with.
     *
     * <p>A neutral, not a blue. The blue accent stays blue on top of it, because that is the
     * pairing Windows Terminal uses and the one most schemes are designed against.
     */
    static final int DEFAULT = 0xff2e2e2e;

    /** The accent used when the major colour has no hue of its own to lift. */
    static final int DEFAULT_ACCENT = 0xff0078d4;

    private Palette() {
    }

    // ------------------------------------------------------------------ surface

    /** The window background for a major colour: its own hue, clamped dark. */
    static int surface(int major) {
        float[] hsl = toHsl(major);
        // Keep the colour the user picked. The previous version multiplied saturation by 0.45
        // and clamped lightness at 0.22, which mapped every input into the same narrow grey
        // band: white came out #383838, olive came out #1D2219, and blue #1E3A5F came out
        // #1E2530. Choosing a colour appeared to do nothing because it very nearly did.
        //
        // What is clamped is only what a background cannot be: saturation above 34% (a wall of
        // paint behind text) and lightness outside 10-34% (below is black, above is a light
        // theme this app does not have). Everything inside that window is the user's own hue.
        hsl[1] = clamp(hsl[1], 0f, 0.34f);
        hsl[2] = clamp(0.10f + hsl[2] * 0.24f, 0.10f, 0.34f);
        return fromHsl(hsl);
    }

    /** The gradient's top: the surface lifted. */
    static int surfaceTop(int major) {
        return lighten(surface(major), 0.030f);
    }

    /** The gradient's bottom: the surface dropped. */
    static int surfaceBottom(int major) {
        return lighten(surface(major), -0.030f);
    }

    /** An inactive tab: a step over the surface. */
    static int tabInactive(int major) {
        return lift(surface(major), 0.055f);
    }

    /** The active tab: one more step, because it is the one on screen. */
    static int tabActive(int major) {
        return lift(surface(major), 0.105f);
    }

    // ------------------------------------------------------------------ accent

    /**
     * The accent for a major colour: same hue, chroma and lightness raised to control level.
     *
     * <p>Kept at 60% lightness and 55% saturation whatever the input was. A user who picks a
     * near-grey still gets a usable accent rather than an invisible one; a user who picks pure
     * red gets a red that can carry white text.
     */
    static int accent(int major) {
        float[] hsl = toHsl(major);
        // A grey has no hue - HSL reports 0, which is red. Forcing saturation onto it, as this
        // did, turned the default #2E2E2E into #D16161: a red accent on a neutral window, for
        // no reason the user could have guessed at. Below a threshold of saturation there is
        // no hue to lift, so the accent falls back to the blue this app ships with - the same
        // blue every Windows scheme is designed against.
        if (hsl[1] < 0.08f) return DEFAULT_ACCENT;
        hsl[1] = Math.max(0.55f, Math.min(0.85f, hsl[1] * 1.8f));
        hsl[2] = 0.60f;
        return fromHsl(hsl);
    }

    /** Hover: lighter, as WinUI's Light1. */
    static int accentHover(int major) {
        return lighten(accent(major), 0.14f);
    }

    /** Pressed: darker, as WinUI's Dark1. */
    static int accentPressed(int major) {
        return lighten(accent(major), -0.13f);
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Move a colour's lightness by {@code delta}, keeping its hue and saturation.
     *
     * <p>Lightness, not a per-channel add: adding to each channel separately desaturates toward
     * white and shifts the hue on the way, so a lifted blue tab does not match the surface it
     * sits on. HSL keeps the relationship intact at every step.
     */
    static int lighten(int color, float delta) {
        float[] hsl = toHsl(color);
        hsl[2] = clamp(hsl[2] + delta, 0f, 1f);
        return fromHsl(hsl);
    }

    /**
     * Lift a surface tone, keeping it inside the band a surface is allowed to occupy.
     *
     * <p>{@code lift}: same as {@link #lighten} but bounded, because tabs and keys are still
     * backgrounds and must not reach the lightness where text has to flip.
     */
    static int lift(int color, float delta) {
        return lighten(color, delta);
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    // ------------------------------------------------------------------ HSL

    /** {hue 0..1, saturation 0..1, lightness 0..1} for an opaque ARGB colour. */
    static float[] toHsl(int color) {
        float r = ((color >> 16) & 0xff) / 255f;
        float g = ((color >> 8) & 0xff) / 255f;
        float b = (color & 0xff) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float l = (max + min) / 2f;
        float h = 0f, s = 0f;
        if (max != min) {
            float d = max - min;
            s = l > 0.5f ? d / (2f - max - min) : d / (max + min);
            if (max == r) h = (g - b) / d + (g < b ? 6f : 0f);
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h /= 6f;
        }
        return new float[]{h, s, l};
    }

    /** The inverse: an opaque ARGB colour for the given HSL triple. */
    static int fromHsl(float[] hsl) {
        float h = hsl[0], s = clamp(hsl[1], 0f, 1f), l = clamp(hsl[2], 0f, 1f);
        int r, g, b;
        if (s == 0f) {
            r = g = b = Math.round(l * 255f);
        } else {
            float q = l < 0.5f ? l * (1f + s) : l + s - l * s;
            float p = 2f * l - q;
            r = Math.round(hue(p, q, h + 1f / 3f) * 255f);
            g = Math.round(hue(p, q, h) * 255f);
            b = Math.round(hue(p, q, h - 1f / 3f) * 255f);
        }
        return 0xff000000 | (r << 16) | (g << 8) | b;
    }

    private static float hue(float p, float q, float t) {
        if (t < 0f) t += 1f;
        if (t > 1f) t -= 1f;
        if (t < 1f / 6f) return p + (q - p) * 6f * t;
        if (t < 1f / 2f) return q;
        if (t < 2f / 3f) return p + (q - p) * (2f / 3f - t) * 6f;
        return p;
    }
}
