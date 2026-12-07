package io.github.crashedsystem.terminal;

import android.widget.LinearLayout;
import android.widget.TextView;

import com.termux.terminal.SocketTransport;
import com.termux.terminal.TerminalSession;

/**
 * One tab: a session, the views that show it, and the two pieces of state the strip needs.
 *
 * <p>It is a record, not a class with behaviour - the activity owns what a tab means (which
 * one is active, what closing one does) and {@link TabStrip} owns how it looks. It lives in
 * its own file because it was the largest thing in the activity that was neither a
 * coordinator nor a rule. The one method it carries is {@link #applyMeta}: the fields a
 * reopened tab takes back from {@link TabMetaStore} belong here, next to the fields they set.
 */
final class Tab {

    TerminalSession session;
    SocketTransport transport;
    TextView chip;
    LinearLayout plate;
    TextView closeBox;
    /** The plate, title and close box as one object; see TabStrip. */
    TabStrip.Chip chipView;
    /** Seeded by the activity from the default profile's name, then the shell's OSC title. */
    String title = Profiles.DEFAULT_NAME;
    /** Set once the user renames the tab; the shell's OSC title stops winning. */
    boolean userTitled;
    /** The profile this tab was opened from, or null for the default profile. */
    Profiles.Profile profile;
    /** Typed into the shell once it has printed something; see openSession(). */
    String pendingCommand;
    int id;
    boolean running;
    /** A colour chosen for this tab's plate, or 0 to follow the active/inactive default. */
    int color;
    /**
     * Something happened here while the user was looking at another tab.
     *
     * <p>Set by a notification from this session and cleared when the tab is activated. It is
     * the only per-tab signal the strip draws, and it exists because the system notification
     * alone is not enough on a phone: the notification tray says "a build finished", but not
     * which of five shells did it.
     */
    boolean unread;

    /**
     * Take back the look this session had before the app was last closed.
     *
     * <p>The shell is the daemon's and outlives the app, but the tab around it is rebuilt on
     * every launch, so the title and the colour come from the store rather than from the
     * session. A null means this id is new - the daemon has a shell this app has never drawn -
     * and the tab keeps its defaults.
     */
    void applyMeta(TabMetaStore.Meta meta) {
        if (meta == null) return;
        title = meta.title;
        color = meta.color;
        userTitled = meta.customTitle;
    }
}
