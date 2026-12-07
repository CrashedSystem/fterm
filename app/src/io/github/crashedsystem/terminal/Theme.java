package io.github.crashedsystem.terminal;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;

/**
 * The one place colour, radius, type and spacing are decided.
 *
 * <p>Before this file every surface carried its own literals: the tab bar was {@code 0xff2b2b2b}
 * in one file, the key bar {@code 0xff1b1d21} in another, the settings cards a third, and each
 * one shifted the grey by a few points. Three near-identical greys next to each other read as a
 * seam rather than as one app. Eight font sizes did the same to the text.
 *
 * <p>The scale is deliberately small: four surfaces, three ink levels, one accent. Anything
 * that needs a fourth grey is asking for a decoration, not a surface.
 *
 * <p>OLED is a parameter, not a second table. True black has to collapse the chrome into the
 * terminal's own background, because a {@code #15171b} strip beside a {@code #000000} pane is
 * both a visible edge and lit pixels on an OLED panel.
 */
final class Theme {

    /**
     * The user's major colour: one value the whole chrome is derived from.
     *
     * <p>A static field rather than a parameter passed to thirty call sites, because every
     * surface in the app asks for its colour through this class and threading the choice
     * through all of them would make each one carry a value none of them own. It is set once
     * at launch and on change; nothing reads it before {@link #apply} has run.
     */
    private static int sMajor = Palette.DEFAULT;

    private Theme() {}

    /**
     * Adopt a major colour.
     *
     * <p>Callers must repaint: every getter below changes its answer, and nothing in this class
     * holds a view.
     */
    static void apply(int major) {
        sMajor = major == 0 ? Palette.DEFAULT : major;
    }

    /** The colour everything is derived from. */
    static int major() {
        return sMajor;
    }

    // ------------------------------------------------------------------ surfaces

    /**
     * Mica's base layer.
     *
     * <p>WinUI's dark {@code SolidBackgroundFillColorBaseAlt} is {@code #0F0F0F} for Mica Alt
     * and {@code #202020} for the plain variant. This app is a terminal, so the base is the
     * terminal's own background: the material has to agree with the content it sits behind, or
     * the pane and the chrome read as two different screens.
     */
    static int micaBase(boolean oled) {
        return oled ? 0xff000000 : Palette.surface(sMajor);
    }

    /** The wash's top and bottom: a 3% gradient, barely visible by design. */
    static int micaTop(boolean oled) {
        return oled ? 0xff0b0b0b : Palette.surfaceTop(sMajor);
    }

    static int micaBottom(boolean oled) {
        return oled ? 0xff050505 : Palette.surfaceBottom(sMajor);
    }

    /** A page or pane surface: Mica's base, one step up. */
    static int root(boolean oled) {
        return micaBase(oled);
    }

    /** The tab bar's fill: the surface lifted, opaque. */
    static int bar(boolean oled) {
        return oled ? 0xff000000 : barFill();
    }

    /**
     * The commanding layer's colour: one step over the page, opaque.
     *
     * <p>Opaque because two translucent layers over the wash are a difference of two or three
     * values - the bars read as part of the backdrop rather than as rows above and below the
     * pane. A step of the same hue keeps the whole window one colour instead of a coloured
     * centre between grey bars.
     */
    static int barFill() {
        // +5%, not +2%. Two percent is six 8-bit steps: measurable, and invisible on a phone
        // outdoors. The bars have to read as rows of the window rather than as an unfilled
        // area, and this is the smallest step that does that on every major colour.
        return Palette.lift(Palette.surface(sMajor), 0.05f);
    }

    /** The key bar: the same commanding layer as the tab bar, on the opposite edge. */
    static int keys(boolean oled) {
        return oled ? 0xff000000 : barFill();
    }

    /**
     * The active tab's fill, when the scheme's own background is not distinct enough.
     *
     * <p>Windows Terminal fills the active tab with the pane's colour so the two read as one
     * surface. That works there because the tab bar is a different tone; here the bar is
     * transparent over Mica, so a pane-coloured tab would vanish. This is the pane colour
     * lifted by one step - still obviously continuous with the terminal, still visible.
     */
    static int tabActive(boolean oled) {
        // +13%: a clear step over the bar at +5%, which is what makes the active tab read as
        // raised rather than as a slightly different patch of the same row.
        return oled ? 0xff1a1a1a : Palette.lift(Palette.surface(sMajor), 0.13f);
    }

    /** An inactive tab: the bar lifted just enough to read as a plate, not as a button. */
    static int tabInactive(boolean oled) {
        // +9%: above the bar (+5%) so an inactive tab is a plate, below the active one (+13%).
        return oled ? 0xff141414 : Palette.lift(Palette.surface(sMajor), 0.09f);
    }

    /**
     * Text on a coloured tab.
     *
     * <p>Picked by luminance rather than by the theme: a tab colour is the user's, and a light
     * swatch needs dark text however dark the rest of the app is. Below 0.5 relative luminance
     * the label stays white, above it goes near-black.
     */
    static int onTabColor(int color) {
        float r = ((color >> 16) & 0xff) / 255f;
        float g = ((color >> 8) & 0xff) / 255f;
        float b = (color & 0xff) / 255f;
        // Rec. 709 coefficients, the same weighting Android's own contrast utilities use.
        float lum = 0.2126f * r + 0.7152f * g + 0.0722f * b;
        return lum > 0.5f ? 0xff1a1a1a : 0xffffffff;
    }

    /**
     * A key cell: {@code ControlFillColorDefault}, dark {@code #0FFFFFFF}.
     *
     * <p>Translucent, not a solid grey. On Mica a control is an overlay on the material, so the
     * grain and the wash show through it - which is exactly what stops a key from looking like
     * a grey sticker.
     */
    static int key(boolean oled) {
        // Derived from the major colour, not a white wash. A white overlay is what WinUI does
        // and it is why the keys stayed grey while everything around them turned: 8% white
        // over a green surface is a slightly-green grey, not a green key. The lift keeps the
        // user's hue in the keys, which is the point of choosing one.
        return oled ? 0x0FFFFFFF : Palette.lift(Palette.surface(sMajor), 0.075f);
    }

    /** A key under a finger: {@code ControlFillColorSecondary}, dark {@code #15FFFFFF}. */
    static int keyPressed(boolean oled) {
        return oled ? 0x1FFFFFFF : Palette.lift(Palette.surface(sMajor), 0.16f);
    }

    /** Floating surfaces: the dropdown, the palette, the settings sheet. */
    static final int SHEET = 0xff202020;

    /** Cards inside a sheet: {@code CardBackgroundFillColorDefault}, dark {@code #0DFFFFFF}. */
    static final int CARD = 0x1FFFFFFF;

    /** A card that reads as raised, or a glyph plate. */
    static final int CARD_HI = 0x2BFFFFFF;

    /** The rule between rows: {@code DividerStrokeColorDefault}, dark {@code #15FFFFFF}. */
    static final int HAIRLINE = 0x1AFFFFFF;

    /** A card's edge: {@code CardStrokeColorDefault}, dark {@code #19000000} lifted for a dark surface. */
    static final int CARD_EDGE = 0x1EFFFFFF;

    // ------------------------------------------------------------------ ink

    /** {@code TextFillColorPrimary}, white. */
    static final int TEXT = 0xffffffff;

    /** {@code TextFillColorSecondary}, dark {@code #C5FFFFFF}. */
    static final int TEXT_DIM = 0xffc5c5c5;

    /** {@code TextFillColorTertiary}, dark {@code #87FFFFFF}. */
    static final int TEXT_FAINT = 0xff8b8b8b;

    /**
     * How strong the grain is over the terminal's own background.
     *
     * <p>The pane is fully opaque and the texture is painted on top of it: a terminal's
     * background is not a translucent card, and compositing a 4%-alpha speck through an
     * almost-black fill leaves nothing a panel can show. Drawn over the fill at this weight,
     * the speck is 3-5 8-bit steps - visible as texture, invisible as dirt.
     */
    static final float PANE_GRAIN = 0.5f;

    // ------------------------------------------------------------------ accent

    /**
     * The single saturated colour in the chrome: WinUI's {@code SystemAccentColor}.
     *
     * <p>{@code #0078D4}, not the {@code #4A9EFF} this used to be. The lighter blue is the
     * colour of a link in a chat app; it reads bright and weightless, and next to Mica - which
     * is a grey material with no colour of its own - it looked like an overlay rather than like
     * part of the window. This is the blue Windows Terminal itself uses, and it is the colour
     * the Mica guidance assumes when it says a backdrop should carry a single accent.
     */
    static int accent() {
        return Palette.accent(sMajor);
    }

    /**
     * The accent's hover and pressed shades, from the same WinUI ramp.
     *
     * <p>Light1 for hover, Dark1 for pressed - the direction Windows uses: an interactive
     * accent brightens under the pointer and darkens when committed. Using opacity for both
     * states, which is what the app did, mixes the accent with whatever is behind it and
     * produces a different colour on every surface.
     */
    static int accentHover() {
        return Palette.accentHover(sMajor);
    }

    static int accentPressed() {
        return Palette.accentPressed(sMajor);
    }

    /**
     * A dialog's own surface: translucent, so the Mica behind it shows through.
     *
     * <p>Not a solid card. A dialog is the top layer of the same material, and painting it
     * opaque made it look like a window from another app pasted over this one - the texture
     * stopped at its edge.
     */
    static int dialogFill() {
        return 0xE6202126;
    }

    /**
     * The accent as a fill, so a latched control reads as "on" without a slab of blue.
     *
     * <p>{@code alpha} is the opacity of the accent over whatever is behind it. Kept for the
     * selection washes, where a tint is wanted rather than a shade.
     */
    static int accentSoft(int alpha) {
        return (accent() & 0x00ffffff) | ((alpha & 0xff) << 24);
    }

    // ------------------------------------------------------------------ radii

    /** A colour swatch, a hairline chip. */
    static final int R_XS = 4;
    /** A key cell, a glyph plate. */
    static final int R_SM = 6;
    /** A tab, a card. */
    static final int R_MD = 10;
    /** A floating surface. */
    static final int R_LG = 14;

    // ------------------------------------------------------------------ type

    /** Page and sheet titles. */
    static final float T_DISPLAY = 17f;
    /** A colour field, a font sample: the one place text is the content. */
    static final float T_LARGE = 15f;
    /** A row's label. */
    static final float T_TITLE = 14f;
    /** Tab titles, menu labels, values. */
    static final float T_BODY = 13.5f;
    /** A secondary value: a path, a size in a list. */
    static final float T_BODY_SMALL = 12f;
    /** A row's hint, a key bar cell. */
    static final float T_SUB = 11f;
    /** Card captions and notes. */
    static final float T_CAPTION = 10.5f;

    // ------------------------------------------------------------------ spacing

    static final int S1 = 4;
    static final int S2 = 6;
    static final int S3 = 8;
    static final int S4 = 10;
    static final int S5 = 12;
    static final int S6 = 16;

    // ------------------------------------------------------------------ shapes

    /**
     * A flat rounded plate.
     *
     * <p>The radius is in dp and converted here. It has to be: {@code setCornerRadius} takes
     * pixels, and the previous helper passed its dp argument straight through, so every plate
     * in the app was rounded to a fraction of what it asked for and the whole UI looked like
     * sharp-cornered boxes.
     */
    static GradientDrawable plate(Context context, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(context, radiusDp));
        return d;
    }

    static int dp(Context context, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                context.getResources().getDisplayMetrics()));
    }
}
