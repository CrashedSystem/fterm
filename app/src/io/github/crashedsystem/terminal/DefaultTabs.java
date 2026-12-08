package io.github.crashedsystem.terminal;

import java.util.List;

/**
 * Retitling tabs whose name this app generated.
 *
 * <p>A tab's title has three sources, and they outrank each other: the user's rename, the
 * shell's OSC sequence, and - when neither has happened - the default profile's name plus the
 * session id. Only the third is the app's own text, and therefore the only one that may be
 * rewritten when the default profile changes.
 *
 * <p>The rule matters because the alternative is worse than a stale name. Renaming a tab a
 * user named, or one whose shell announced itself, would be the app overwriting an answer it
 * was given; the user sees their title change for a reason they did not ask for and cannot
 * undo it, since the original text is gone.
 */
final class DefaultTabs {

    private DefaultTabs() {
    }

    /**
     * Replace a generated name with the current default, keeping the session suffix.
     *
     * <p>The suffix is kept rather than reapplied: "bash 3" becomes "zsh 3", not "zsh 1",
     * because the number is what tells three tabs apart.
     *
     * @param repaint called once per tab that changed
     */
    static void retitle(List<Tab> tabs, Prefs prefs, java.util.function.Consumer<Tab> repaint) {
        if (tabs == null || prefs == null) return;
        String now = Profiles.defaultName(prefs.defaultProfileName(), prefs.startShell());
        for (Tab t : tabs) {
            if (t == null || t.userTitled || t.profile != null) continue;
            String title = t.title;
            if (title == null) continue;
            int space = title.lastIndexOf(' ');
            if (space <= 0) continue;
            // Only the generated form: "<name> <id>". A shell title with a trailing number is
            // its own business, and the id check is what tells the two apart.
            String suffix = title.substring(space + 1);
            if (!suffix.equals(String.valueOf(t.id))) continue;
            String next = now + " " + suffix;
            if (next.equals(title)) continue;
            t.title = next;
            if (repaint != null) repaint.accept(t);
        }
    }
}
