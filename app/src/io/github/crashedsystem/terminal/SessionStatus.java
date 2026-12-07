package io.github.crashedsystem.terminal;

import android.content.Context;

/**
 * The foreground service's status line.
 *
 * <p>{@link TerminalService#update} existed from the first version and was never called, so the
 * notification said "connected" from launch until the process died - through five tabs, through
 * a shell exiting, through the daemon going away. A status surface that never changes is worse
 * than no status surface: it reports a state that was true once.
 *
 * <p>What it shows now is the one line worth having in a notification shade: which shell you
 * are looking at, and how many others are behind it. The daemon's address is in the expanded
 * text rather than the title, because it does not change and the title is the part that does.
 *
 * <p>Kept out of the activity for the line budget, and out of the service because the service
 * cannot know how many tabs exist - it has no view of the app's state.
 */
final class SessionStatus {

    private SessionStatus() {
    }

    /**
     * Repaint the notification for the current tab set.
     *
     * @param context the app context; the service is started from it, not by it
     * @param tabs   the app's tab list; the count and the active tab both come from it
     * @param active the tab on screen, or null when there is none
     */
    static void refresh(Context context, java.util.List<Tab> tabs, Tab active, Prefs prefs) {
        if (context == null || tabs == null || tabs.isEmpty() || prefs == null) return;
        String title = active == null || active.title == null || active.title.isEmpty()
                ? AppStrings.s(R.string.app_name)
                : active.title;
        String text = tabs.size() + AppStrings.s(R.string.i18n_0197)
                + prefs.host() + ":" + prefs.port();
        TerminalService.update(context, title, text);
    }
}
