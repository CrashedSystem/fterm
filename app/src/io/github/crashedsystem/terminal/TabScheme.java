package io.github.crashedsystem.terminal;

/**
 * Which colour scheme applies to a tab.
 *
 * <p>A profile may name a scheme, and a tab carries the profile it was opened from, so the
 * question "which palette is this pane using" has a per-tab answer. That answer was the
 * activity's field {@code mScheme} everywhere, which made a profile's scheme impossible to
 * express and left the window chrome showing the wrong colours as soon as two tabs on
 * different profiles were open.
 *
 * <p>Two small functions rather than a field on {@link Tab}: a tab stores what it was opened
 * with, and everything about what that means - a scheme index, a fallback, clamping against
 * however many custom schemes exist - belongs where it can be read on its own.
 */
final class TabScheme {

    private TabScheme() {
    }

    /**
     * The scheme index for a tab.
     *
     * @param appScheme the app's own scheme, used when the profile names none
     */
    static int of(Tab tab, int appScheme, CustomSchemes customs) {
        if (tab == null || tab.profile == null || tab.profile.scheme < 0) return appScheme;
        int count = customs == null ? 0 : customs.size();
        return Schemes.clampScheme(tab.profile.scheme, count);
    }

    /**
     * The editable slots for a scheme: a custom one's own edits, or the app's for its own.
     *
     * <p>The app scheme's slots are the live ones the user is editing; a custom scheme's are
     * read from the store. Returning the wrong pair makes a scheme editor write into the
     * wrong scheme, so this is the only place the decision is made.
     */
    static int[] slots(int scheme, int appScheme, int[] appSlots, CustomSchemes customs) {
        if (scheme == appScheme) return appSlots;
        return customs == null ? appSlots : customs.slotsForScheme(scheme);
    }
}
