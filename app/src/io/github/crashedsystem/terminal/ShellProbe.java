package io.github.crashedsystem.terminal;

import java.util.List;
import java.util.Set;

/**
 * Ask the daemon which shells it can run, by trying them.
 *
 * <p>One probe per candidate, each a short-lived session opened and immediately closed. That is
 * heavier than a query would be - a query does not exist, and adding a frame to the protocol
 * would mean every user has to update {@code ftermd} before the picker works. The daemon
 * already validates a shell on open and answers {@code E_SPAWN} when it cannot, so the probe
 * needs no new protocol and works against every daemon already deployed.
 *
 * <p>It runs on a background thread because each open is a socket round trip. The activity
 * hands over its host, port and token rather than the probe building them, because the probe
 * has no business knowing where the daemon lives.
 *
 * <p>A probe failure is never a hard error: the shells already known stay known. Losing the
 * whole list because the daemon was busy would be worse than offering one shell too many.
 */
final class ShellProbe {

    /** How long one candidate may take before it is treated as unusable. */
    private static final int TIMEOUT_MS = 2500;

    private ShellProbe() {
    }

    /** Where the daemon is. */
    static final class Target {
        final String host;
        final int port;
        final String token;

        Target(String host, int port, String token) {
            this.host = host;
            this.port = port;
            this.token = token;
        }
    }

    /** What to do when the probe finishes. Called on the probe's own thread. */
    interface Done {
        void onProbed(Set<String> usable);
    }

    /**
     * Probe every candidate, on a background thread.
     *
     * @param skip probe results start as this; pass {@link Shells#emptyResult()} to start clean
     */
    static void run(final Target target, final Set<String> skip, final Done done) {
        if (target == null || target.token == null || target.token.isEmpty()) return;
        new Thread(() -> {
            Set<String> usable = skip == null ? Shells.emptyResult() : skip;
            for (String name : Shells.CANDIDATES) {
                if (canOpen(target, Shells.BIN + name)) usable.add(name);
            }
            if (done != null) done.onProbed(usable);
        }, "fterm-shell-probe").start();
    }

    /**
     * Whether the daemon will run this shell.
     *
     * <p>Uses the same client the app uses to list sessions, and reads the result from its
     * exception: a spawn failure is the answer "no", not an error to report. Anything else -
     * a bad token, a daemon that is down - also answers no, which is the conservative
     * direction: a shell wrongly dropped from the list is a missing row, a shell wrongly kept
     * is a tab that dies.
     */
    private static boolean canOpen(Target target, String shell) {
        try {
            com.termux.terminal.DaemonClient.probeShell(
                    target.host, target.port, target.token, shell, TIMEOUT_MS);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
