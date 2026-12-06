package io.github.crashedsystem.terminal;

import java.util.ArrayList;
import java.util.List;

/**
 * Rebuilding the tab set from what the daemon still holds.
 *
 * <p>Three decisions live here, and each one was a visible bug when it was made implicitly:
 *
 * <p><b>Order of work.</b> Chips first, then sockets. Opening a session is a socket connect
 * on its own thread, and doing it inside the loop that creates tabs meant the second tab's
 * chip did not exist until the first tab's socket had been asked for. On a restore with five
 * tabs the strip filled in slowly while the screen still said "looking for your shells".
 *
 * <p><b>Which tab is on screen.</b> The daemon lists sessions by id, and the lowest id is the
 * oldest shell, not the one being used. The user's last selection is stored separately
 * ({@link Prefs#activeTab()}) and applied before any session is opened, so the pane starts on
 * the right shell instead of swapping under the finger once the sockets arrive.
 *
 * <p><b>What happens with no sessions.</b> None means every shell exited, which is not the same
 * as a failure - a fresh tab is the answer, not a dialog.
 *
 * <p>It is a free function rather than a method on the activity because the activity is at the
 * line budget the structure test enforces, and because this is a policy that can be read and
 * changed without the rest of the window around it.
 */
final class SessionRestore {

    /** What the activity does with each step. All are called on the UI thread. */
    interface Host {
        /** Create a tab and its chip for a session id, with the look it had before. */
        void add(int id, TabMetaStore.Meta meta);

        /** The tab for an id, or null. Only called for ids that were just added. */
        Tab find(int id);

        void activate(Tab tab);

        void open(Tab tab);
    }

    private SessionRestore() {
    }

    /**
     * Rebuild every live session as a tab.
     *
     * @param ids       what the daemon reports, in its own order
     * @param meta      the remembered titles and colours, pruned by the caller afterwards
     * @param wantId    the tab that was active last time, or 0
     */
    static void run(List<Integer> ids, TabMetaStore meta, int wantId, Host host) {
        if (ids == null || host == null) return;

        // 1. Every chip, with the look it had before its chip is drawn.
        List<Tab> restored = new ArrayList<>();
        for (int id : ids) {
            host.add(id, meta == null ? null : meta.get(id));
            Tab tab = host.find(id);
            if (tab != null) restored.add(tab);
        }

        // 2. The selection, before any socket exists. Activating later would show one shell
        //    and then replace it, which reads as the app changing its mind.
        Tab pick = null;
        for (Tab t : restored) {
            if (t.id == wantId) pick = t;
        }
        // A stored id the daemon no longer holds means that shell exited while the app was
        // away; falling back to the first tab is better than opening nothing.
        if (pick == null && !restored.isEmpty()) pick = restored.get(0);
        if (pick != null) host.activate(pick);

        // 3. The sockets. Each connect is its own thread, so this loop returns immediately and
        //    the five connections overlap instead of queueing.
        for (Tab t : restored) host.open(t);
    }
}
