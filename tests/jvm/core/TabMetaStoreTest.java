package io.github.crashedsystem.terminal;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

/**
 * The tab strip's memory: what each session id is called and coloured, and when that is written.
 *
 * <p>The daemon keeps the shell, the app keeps the tab, and the two meet at the session id. The
 * bug this exists for: the app came back from the background, got its ids from the daemon, and
 * rebuilt every tab from a default - `bash`, no colour - because nothing had ever written the
 * title or the colour down. So the checks are the three halves of that: the store round-trips
 * what a tab looked like, it writes on the change rather than on a hope, and the activity's
 * repaint path is where it is told.
 *
 * <p>The wiring half reads the shipped sources, because "the store exists" is worth nothing if
 * nothing calls it: those assertions name the four moments the brief names - restore on
 * reconnect, a rename, a colour pick and a shell's OSC title (both of which end in
 * {@code updateChip}), and a tab closing.
 */
public final class TabMetaStoreTest {

    static int pass = 0;

    static void check(boolean cond, String what) {
        if (!cond) throw new AssertionError(what);
        pass++;
    }

    /** A sink that keeps the last value and counts writes, standing in for Prefs. */
    static final class Recorder implements TabMetaStore.Sink {
        String last;
        int writes;

        @Override public void write(String encoded) {
            last = encoded;
            writes++;
        }
    }

    static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    public static void main(String[] args) throws Exception {
        String dir = System.getProperty("app.dir", "app/src/io/github/crashedsystem/terminal/");

        // 1. What a tab looked like comes back: title, colour, and who chose the title.
        Recorder rec = new Recorder();
        TabMetaStore store = new TabMetaStore("", rec);
        check(store.put(3, "vim ~/fterm", 0xff1f4e79, false), "a new entry is a change");
        check(store.put(7, "build", 0, true), "and so is the next one");
        check(rec.writes == 2, "each change is written once, as it happens");

        TabMetaStore.Meta m = store.get(3);
        check(m != null && m.title.equals("vim ~/fterm"), "the title is kept");
        check(m.color == 0xff1f4e79, "the colour is kept");
        check(!m.customTitle, "and an inherited title is not marked as chosen");
        check(store.get(7).customTitle, "while a renamed tab is");
        check(store.get(4) == null, "an id with no tab has no entry");

        // 2. It survives the trip through one preference string.
        TabMetaStore reloaded = new TabMetaStore(store.encode(), null);
        check(reloaded.encode().equals(store.encode()), "encode/decode is a round trip");
        check(reloaded.get(7).customTitle && reloaded.get(7).title.equals("build"),
                "including the flag that outranks the shell's OSC");

        // 3. A repaint is not a write. updateChip() calls this on every tab switch, and a store
        //    that wrote on each of those would turn one tap into a burst of preference writes.
        int before = rec.writes;
        check(!store.put(3, "vim ~/fterm", 0xff1f4e79, false), "the same values are not a change");
        check(!store.put(3, "vim ~/fterm", 0xff1f4e79, false), "still not");
        check(rec.writes == before, "and nothing was written for them");

        // 4. A rename is a change, and so is a colour pick; both land in the encoded string.
        check(store.put(3, "nvim", 0xff6e2424, true), "a new title and colour are a change");
        check(rec.last.contains("nvim") && rec.last.contains("\u001f" + 0xff6e2424),
                "and the written string names both");

        // 5. Closing a tab forgets it - the store must not outlive the session it describes.
        check(store.remove(3), "removing a live id is a change");
        check(store.get(3) == null, "and the entry is gone");
        check(!store.remove(3), "removing it again is not");
        check(!store.remove(99), "nor is removing an id that was never there");

        // 6. Ids the daemon no longer reports are stale. The daemon frees an id when a shell
        //    exits, so the next shell can be given the same one: keeping the entry would hand
        //    tomorrow's tab today's title.
        TabMetaStore live = new TabMetaStore("", null);
        live.put(1, "one", 0, false);
        live.put(2, "two", 0, false);
        live.put(5, "five", 0, false);
        Recorder pruned = new Recorder();
        TabMetaStore prunedStore = new TabMetaStore(live.encode(), pruned);
        check(prunedStore.prune(Arrays.asList(2, 5)), "a shorter live list is a change");
        check(prunedStore.get(1) == null, "the freed id is dropped");
        check(prunedStore.get(2) != null && prunedStore.get(5) != null, "the live ones stay");
        check(pruned.writes == 1 && !pruned.last.contains("one"), "and the drop was written");
        check(!prunedStore.prune(Arrays.asList(2, 5)), "pruning to the same set is not a change");

        // 7. Decoding is total: a store written by a different version, or by nothing at all,
        //    opens the tabs it can read and drops the rest. It must never throw - the tab set
        //    comes before any one entry.
        TabMetaStore junk = new TabMetaStore(
                "1\u001ffine\u001f0\u001f0\u001e"      // good
                        + "not-a-number\u001fx\u001f0\u001f0\u001e"  // id is not an id
                        + "2\u001ftwo\u001fzz\u001f0\u001e"          // colour is not a colour
                        + "3\u001fmissing-a-field\u001e"              // short record
                        + "-4\u001fnegative\u001f0\u001f0",          // no id can be negative
                null);
        check(junk.get(1) != null && junk.get(1).title.equals("fine"), "a good record survives");
        check(junk.get(2) == null, "a record with a bad colour is dropped");
        check(junk.get(3) == null, "a short record is dropped");
        check(junk.get(-4) == null, "a negative id is dropped");
        check(new TabMetaStore(null, null).encode().isEmpty(), "no store is an empty store");

        // 8. A title is text a shell printed, so it may hold anything but the two separators.
        //    They are replaced rather than allowed to split the list - and that keeps the record
        //    count, which is what a tab set is made of.
        TabMetaStore odd = new TabMetaStore("", null);
        odd.put(1, "a\u001eb\u001fc", 0, false);
        check(odd.get(1).title.indexOf('\u001e') < 0 && odd.get(1).title.indexOf('\u001f') < 0,
                "the separators are dropped from a title");
        check(new TabMetaStore(odd.encode(), null).get(1) != null,
                "so the record still parses, as one tab and not three");

        // 9. The same tabs encode to the same string whatever order they were opened in: this
        //    is what makes a preference diff readable and the round trip above meaningful.
        TabMetaStore a = new TabMetaStore("", null);
        a.put(9, "nine", 0, false);
        a.put(2, "two", 0, false);
        TabMetaStore b = new TabMetaStore("", null);
        b.put(2, "two", 0, false);
        b.put(9, "nine", 0, false);
        check(a.encode().equals(b.encode()), "ids ascend, so the order of use does not matter");

        // 10. The wiring. The store is only worth its file if the activity asks it at the
        //     moments that make the difference the user noticed.
        String main = read(dir + "MainActivity.java");
        String tab = read(dir + "Tab.java");
        String prefs = read(dir + "Prefs.java");

        check(main.contains("new TabMetaStore(mPrefs.tabMeta(), mPrefs::setTabMeta)"),
                "the store is built from the preference it writes to");
        // The restore loop lives in SessionRestore now (the activity is at its line budget),
        // so the look is fetched there and handed to addTab through the host interface.
        String restore = read(dir + "SessionRestore.java");
        check(restore.contains("host.add(id, meta == null ? null : meta.get(id))"),
                "a session the daemon still has gets its tab back, not a default one");
        check(main.contains("addTab(id, null, meta)"),
                "and the activity builds that tab instead of inventing a default one");
        check(main.contains("mMeta.prune(ids)"),
                "and an id the daemon no longer has is forgotten, so it cannot be inherited");
        // The selection is restored before the sockets open, and it is remembered when the
        // user changes it - otherwise a restore opens the oldest shell instead of theirs.
        check(restore.contains("mPrefs.activeTab()") || restore.contains("wantId"),
                "the restore is told which tab was active");
        check(main.contains("mPrefs.setActiveTab(tab.id)"),
                "and the activity records every change of selection");
        int setActive = main.indexOf("mPrefs.setActiveTab(tab.id)");
        int activateBody = main.indexOf("private void activate(Tab tab)");
        check(activateBody >= 0 && setActive > activateBody,
                "from inside activate, so no path can change tabs without it");
        check(tab.contains("void applyMeta(TabMetaStore.Meta meta)"),
                "the fields it restores live with the fields themselves");

        // The restore has to land before the chip is drawn, because drawing the chip is what
        // tells the store what the tab is: a tab named after its chip would be saved as \`bash\`
        // first and restored second, which is the bug this whole file is about.
        int addTab = main.indexOf("private Tab addTab(int id, Profiles.Profile profile,");
        check(addTab >= 0, "a tab is built in one place");
        String addTabBody = main.substring(addTab, Math.min(main.length(),
                main.indexOf("\n    }", addTab)));
        check(addTabBody.contains("tab.applyMeta(meta)"), "which restores the look it had");
        check(addTabBody.indexOf("applyMeta") < addTabBody.indexOf("addTabChip(tab)"),
                "before the chip is drawn, not after it");

        // The repaint is the write point: a rename, a colour pick, a duplicate and the shell's
        // OSC title all call updateChip, so placing it anywhere else would need four copies.
        int update = main.indexOf("private void updateChip(Tab tab)");
        check(update >= 0, "updateChip is where a tab is painted");
        String updateBody = main.substring(update, Math.min(main.length(),
                main.indexOf("\n    private void activate(", update)));
        check(updateBody.contains("mMeta.put(tab.id, tab.title, tab.color, tab.userTitled)"),
                "a tab's look is remembered where it is painted");
        check(main.contains("mMeta.remove(tab.id)"), "and forgotten when its tab closes");
        check(prefs.contains("setTabMeta"), "Prefs is the one place that string is stored");

        // The rename path must be one path: a second copy of the callback is how the menu and
        // the dropdown drift apart, and how one of them stops saving.
        check(!main.contains("Chrome.renameTab(this, mActive.title"),
                "the active tab's rename goes through renameTab(Tab)");
        check(main.contains("if (mActive != null) renameTab(mActive);"),
                "rather than repeating the callback");

        // The title the shell prints still reaches the store on its own: onTitleChanged paints
        // the chip, and the chip is what is remembered.
        check(main.contains("if (t.userTitled) return;"), "a renamed tab still ignores OSC");

        System.out.println("TabMetaStoreTest: " + pass + " assertions OK");
    }
}
