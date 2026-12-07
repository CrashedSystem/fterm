package io.github.crashedsystem.terminal;

/**
 * The appearance a tab should use: its profile's settings, falling back to the app's.
 *
 * <p>Windows Terminal does this with {@code profiles[].font}, {@code colorScheme} and friends,
 * each field independent and each falling back to the global default when absent. This is the
 * same idea with the same sentinel: every profile field has an "unset" value, and only the set
 * ones override.
 *
 * <p>Why a separate resolver rather than reading {@code tab.profile.x} wherever it is needed:
 * the sentinels are three different values (-1 for a number, "" for a string, -2 for a
 * tri-state) and every call site would have to remember which. One place that knows the
 * encoding is one place to change it.
 */
final class TabLook {

    private TabLook() {
    }

    /** Font size in dp for a tab. */
    static int fontSizeDp(Tab tab, Prefs prefs) {
        if (custom(tab) && tab.profile.fontSizeDp > 0) return tab.profile.fontSizeDp;
        return prefs.fontSizeDp();
    }

    /** The Latin face id for a tab; "" means the bundled default. */
    static String fontFamily(Tab tab, Prefs prefs) {
        if (custom(tab) && !tab.profile.fontFamily.isEmpty()) return tab.profile.fontFamily;
        return prefs.fontFamily();
    }

    /** The Hangul face id for a tab. */
    static String hangulFamily(Tab tab, Prefs prefs) {
        if (custom(tab) && !tab.profile.hangulFamily.isEmpty()) return tab.profile.hangulFamily;
        return prefs.hangulFamily();
    }

    /** The CJK face id for a tab. */
    static String cjkFamily(Tab tab, Prefs prefs) {
        if (custom(tab) && !tab.profile.cjkFamily.isEmpty()) return tab.profile.cjkFamily;
        return prefs.cjkFamily();
    }

    /** The chrome's major colour for a tab; 0 means the app's. */
    static int majorColor(Tab tab, Prefs prefs) {
        if (custom(tab) && tab.profile.majorColor != 0) return tab.profile.majorColor;
        return prefs.majorColor();
    }

    /** Cursor shape: 0 block, 1 underline, 2 bar. */
    static int cursorStyle(Tab tab, Prefs prefs) {
        if (custom(tab) && tab.profile.cursorStyle >= 0) return tab.profile.cursorStyle;
        return prefs.cursorStyle();
    }

    /** Cursor colour, or 0 to follow the scheme. */
    static int cursorColor(Tab tab, Prefs prefs) {
        if (custom(tab) && tab.profile.cursorColor != 0) return tab.profile.cursorColor;
        return prefs.cursorColor();
    }

    /** Whether the cursor blinks at all. */
    static boolean cursorBlink(Tab tab, Prefs prefs) {
        if (custom(tab) && tab.profile.cursorBlink >= 0) return tab.profile.cursorBlink == 1;
        return prefs.cursorBlink();
    }

    /** Blink period in milliseconds, used only when {@link #cursorBlink} is true. */
    static int cursorBlinkMs(Tab tab, Prefs prefs) {
        if (custom(tab) && tab.profile.cursorBlinkMs > 0) return tab.profile.cursorBlinkMs;
        return prefs.cursorBlinkMs();
    }

    /** Whether the CRT effect is on. */
    static boolean retro(Tab tab, Prefs prefs) {
        if (custom(tab) && tab.profile.retro >= 0) return tab.profile.retro == 1;
        return prefs.retroEffect();
    }

    /** Whether this tab carries a profile that can override anything. */
    private static boolean custom(Tab tab) {
        return tab != null && tab.profile != null;
    }
}
