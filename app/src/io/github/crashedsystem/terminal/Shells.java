package io.github.crashedsystem.terminal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Which shells this device can actually run.
 *
 * <p>The picker cannot look: Termux's prefix is {@code 0700} and owned by Termux, so inside
 * this app's sandbox {@code File.canExecute()} answers false for bash itself. Offering the
 * whole candidate list instead meant a user could pick zsh on a device without zsh, get a tab
 * that died on open with a daemon error, and conclude the app was broken.
 *
 * <p>The answer is the daemon's, not the filesystem's - and it arrives for free. Asking the
 * daemon to open a session with a shell it cannot run produces {@code E_SPAWN}, which
 * {@link com.termux.terminal.SocketTransport} already reports. So the list is learned once, on
 * first use: try each candidate, keep the ones the daemon accepted, remember the result.
 *
 * <p>Remembered in a preference rather than in memory: the probe costs one round trip per
 * candidate, and repeating it on every launch would be a second of sockets for an answer that
 * changes about as often as the user installs a package. A shell installed later is picked up
 * by the retry below, which runs when the remembered list is missing or the user asks.
 */
final class Shells {

    /** Prefix every offered shell shares. */
    static final String BIN = "/data/data/com.termux/files/usr/bin/";

    /** The shells worth offering, in the order a terminal user thinks of them. */
    static final String[] CANDIDATES = {
            "bash", "zsh", "fish", "dash", "sh", "mksh", "ksh", "tcsh", "nu", "elvish",
    };

    /** Known-good names, comma separated. Empty means "not probed yet". */
    private static final String KEY = "known_shells";

    private Shells() {
    }

    /** The shells believed to work, as names. Empty when nothing has been probed. */
    static List<String> known(Prefs prefs) {
        List<String> out = new ArrayList<>();
        if (prefs == null) return out;
        String stored = prefs.knownShells();
        if (stored.isEmpty()) return out;
        for (String name : stored.split(",")) {
            if (!name.isEmpty()) out.add(name);
        }
        return out;
    }

    /** The same, as absolute paths, with the default entry first. */
    static List<String> knownPaths(Prefs prefs) {
        List<String> out = new ArrayList<>();
        out.add("");
        for (String name : known(prefs)) out.add(BIN + name);
        return out;
    }

    /** Record what a probe found. */
    static void remember(Prefs prefs, Set<String> names) {
        if (prefs == null) return;
        StringBuilder sb = new StringBuilder();
        for (String candidate : CANDIDATES) {
            if (!names.contains(candidate)) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(candidate);
        }
        prefs.setKnownShells(sb.toString());
    }

    /** A probe is in flight. Static because the app has one daemon and one answer. */
    private static boolean sProbing;

    /**
     * Learn which shells run here, once per install.
     *
     * <p>Called after the first tab exists, so the daemon is up and the probe is not competing
     * with the session the user is waiting for. The answer is a preference, so this costs a
     * handful of sockets on first launch and nothing after - which is why it lives here and
     * not on a timer.
     */
    static void probeOnce(final Prefs prefs) {
        probeOnce(prefs, null);
    }

    /** As above, calling {@code onOldDaemon} when the probe shows a daemon that needs updating. */
    static void probeOnce(final Prefs prefs, final Runnable onOldDaemon) {
        if (prefs == null || sProbing || !known(prefs).isEmpty()) return;
        if (prefs.token().isEmpty()) return;
        sProbing = true;
        ShellProbe.run(new ShellProbe.Target(prefs.host(), prefs.port(), prefs.token()),
                emptyResult(), usable -> {
                    sProbing = false;
                    if (usable.size() == CANDIDATES.length) {
                        // Every candidate "worked". No device has all ten installed, so the
                        // daemon is the old one: it silently substitutes its default shell
                        // for a name it cannot run, so every probe succeeds.
                        //
                        // The app cannot ask which version it is talking to - S_HELLO_OK
                        // carries one byte, the protocol version, and that did not change.
                        // This is the only signal available, and it is unambiguous.
                        prefs.setDaemonNeedsUpdate(true);
                        if (onOldDaemon != null) onOldDaemon.run();
                        return;
                    }
                    prefs.setDaemonNeedsUpdate(false);
                    remember(prefs, usable);
                });
    }

    /** A mutable set to build a probe result in, ordered by {@link #CANDIDATES}. */
    static Set<String> emptyResult() {
        return new HashSet<>();
    }

    /**
     * Whether a stored path is one this app would offer.
     *
     * <p>Used to decide whether the current choice still deserves a row: a shell outside the
     * candidate list is still shown, because the daemon allows any binary under its prefixes
     * and this app is not the authority on what the user has installed.
     */
    static boolean isCandidate(String path) {
        if (path == null || !path.startsWith(BIN)) return false;
        String name = path.substring(BIN.length());
        for (String c : CANDIDATES) if (c.equals(name)) return true;
        return false;
    }
}
