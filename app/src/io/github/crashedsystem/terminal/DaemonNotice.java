package io.github.crashedsystem.terminal;

import android.app.Activity;
import android.os.Handler;

/**
 * Notices about the daemon the app is talking to.
 *
 * <p>Currently one: it is older than this app. The app cannot ask - {@code S_HELLO_OK} carries
 * a single byte, the protocol version, and that did not change - so the signal is behavioural.
 * The shell probe tries ten candidates; an old daemon substitutes its default for a name it
 * cannot run and answers success, so all ten pass. No device has all ten installed.
 *
 * <p>Offered once per launch and dismissible. Nothing is broken for normal use - the shell
 * runs, the terminal works - and a modal that insists the app is broken when it is not is
 * worse than the missing feature. What is missing is only the shell picker's accuracy.
 */
final class DaemonNotice {

    private static boolean sShown;

    private DaemonNotice() {
    }

    /** Run the shell probe and, if it shows an old daemon, say so once. */
    static void checkShells(final Activity activity, Prefs prefs, final Handler ui) {
        Shells.probeOnce(prefs, () -> ui.post(() -> {
            if (activity.isFinishing() || sShown) return;
            sShown = true;
            DaemonDialogs.daemonOld(activity);
        }));
    }
}
