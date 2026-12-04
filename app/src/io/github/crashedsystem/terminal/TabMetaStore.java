package io.github.crashedsystem.terminal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeMap;

/**
 * What each tab is called and what colour it carries, remembered by session id.
 *
 * <p>The daemon keeps the shells across a launch, but it has never known anything about the
 * tab: the title is an OSC escape the shell printed, and the colour is a menu choice. So when
 * the app came back and asked "which sessions are alive?", every tab was rebuilt from nothing
 * but its id - {@code bash}, no colour - and the strip the user had arranged was gone on every
 * return from the background or the recent-apps screen.
 *
 * <p>This is the missing half of that query. For each id the daemon reports it holds the
 * title, the colour, and whether the user chose the title: a chosen title outranks the shell's
 * OSC forever, while an inherited one follows the shell and is saved as it changes, so the next
 * launch opens on the words that were on screen rather than on the default.
 *
 * <p>Storage is one string in {@link Prefs}, in the separator style {@link Profiles} uses: a
 * session id is a small integer and a title is a line a shell printed, so neither separator can
 * arrive from anywhere but here. Decoding is total - a malformed record is dropped, because a
 * tab that opens under its default title is a small loss and a tab set that fails to open is
 * not.
 *
 * <p>Writes go out through {@link Sink} on the change itself, not on a timer and not on a
 * later repaint: a title the shell set and a colour the user picked are both things the next
 * launch must open with, and neither survives a process the system killed while the app was
 * away.
 */
final class TabMetaStore {

    private static final char UNIT = '\u001f';
    private static final char RECORD = '\u001e';

    /** One tab's remembered look. {@code customTitle} means the user chose the title. */
    static final class Meta {
        final String title;
        final int color;
        final boolean customTitle;

        Meta(String title, int color, boolean customTitle) {
            this.title = title == null ? "" : title;
            this.color = color;
            this.customTitle = customTitle;
        }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Meta)) return false;
            Meta other = (Meta) o;
            return color == other.color && customTitle == other.customTitle
                    && title.equals(other.title);
        }

        @Override public int hashCode() {
            return title.hashCode() * 31 + color + (customTitle ? 1 : 0);
        }
    }

    /** Where an encoded change goes; the activity hands over the preference writer. */
    interface Sink {
        void write(String encoded);
    }

    private final TreeMap<Integer, Meta> mEntries = new TreeMap<>();
    private final Sink mSink;

    /** @param stored what {@link #encode()} left last time; may be null or empty */
    TabMetaStore(String stored, Sink sink) {
        mSink = sink;
        decode(stored);
    }

    /** The look this session had, or null when it is one this app has never seen. */
    Meta get(int id) {
        return mEntries.get(id);
    }

    /**
     * Remember a tab's look, writing only when it actually differs.
     *
     * <p>"Only when it differs" is what lets the caller put this on the repaint path: a tab
     * switch repaints every chip, and a store that wrote on each of those would turn a tap into
     * a burst of preference writes for the same unchanged values.
     */
    boolean put(int id, String title, int color, boolean customTitle) {
        Meta next = new Meta(safe(title), color, customTitle);
        Meta old = mEntries.get(id);
        if (next.equals(old)) return false;
        mEntries.put(id, next);
        write();
        return true;
    }

    /** Forget a session id; called when its tab closes, so the store cannot outlive it. */
    boolean remove(int id) {
        if (mEntries.remove(id) == null) return false;
        write();
        return true;
    }

    /**
     * Drop ids the daemon no longer reports.
     *
     * <p>The daemon frees a session id when its shell exits, so an id that comes back later is
     * a different shell. Without this, a tab opened tomorrow could inherit the title and colour
     * of a tab closed today.
     */
    boolean prune(Collection<Integer> live) {
        List<Integer> stale = new ArrayList<>();
        for (Integer id : mEntries.keySet()) {
            if (live == null || !live.contains(id)) stale.add(id);
        }
        if (stale.isEmpty()) return false;
        for (Integer id : stale) mEntries.remove(id);
        write();
        return true;
    }

    /** Every entry as id, title, colour and the chose-the-title flag; ids ascend. */
    String encode() {
        StringBuilder out = new StringBuilder();
        for (Integer id : mEntries.keySet()) {
            Meta m = mEntries.get(id);
            if (m == null) continue;
            if (out.length() > 0) out.append(RECORD);
            out.append(id).append(UNIT)
                    .append(safe(m.title)).append(UNIT)
                    .append(m.color).append(UNIT)
                    .append(m.customTitle ? '1' : '0');
        }
        return out.toString();
    }

    private void decode(String stored) {
        if (stored == null || stored.isEmpty()) return;
        for (String record : stored.split(String.valueOf(RECORD), -1)) {
            if (record.isEmpty()) continue;
            String[] f = record.split(String.valueOf(UNIT), -1);
            if (f.length != 4) continue;
            int id;
            int color;
            try {
                id = Integer.parseInt(f[0]);
                color = Integer.parseInt(f[2]);
            } catch (NumberFormatException bad) {
                continue;
            }
            if (id < 0) continue;
            mEntries.put(id, new Meta(f[1], color, "1".equals(f[3])));
        }
    }

    private void write() {
        if (mSink != null) mSink.write(encode());
    }

    /** Drop the separators; a title holding one would otherwise split the list. */
    private static String safe(String s) {
        if (s == null) return "";
        return s.replace(UNIT, ' ').replace(RECORD, ' ');
    }
}
