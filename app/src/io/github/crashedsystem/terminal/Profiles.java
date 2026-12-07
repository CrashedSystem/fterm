package io.github.crashedsystem.terminal;

import java.util.ArrayList;
import java.util.List;

/**
 * A profile is what a tab starts as: a name, where it starts, which shell runs, and a
 * command to run once that shell is up.
 *
 * <p>Windows Terminal's dropdown opens with a list of these, and an "ssh profile" is simply
 * a profile whose command is {@code ssh host}. The command is written into the PTY after the
 * shell has started rather than exec'd in its place - that keeps the login shell's
 * environment and startup files, which is what makes {@code ssh} find the keys it should,
 * and it does not widen what the daemon is willing to execute.
 *
 * <p>Storage is one string, not JSON: the fields contain paths, and the two separator
 * characters (record and unit separators) do not appear in paths, names, or shell commands,
 * so a hand-rolled format cannot be attacked by quoting. Parsing is total - a malformed
 * record is dropped, because a profile list is a convenience and must never stop a tab from
 * opening.
 *
 * <p>A record has five fields. It used to have four, and the fifth (the icon) was added at
 * the end rather than in the middle for exactly that reason: an old store still decodes, with
 * an empty icon, and no migration pass is needed for a value that means "the default".
 */
public final class Profiles {

    /**
     * The name of the default profile - the one that is not in the user's list because it
     * is what a tab is when nothing else was chosen.
     *
     * <p>It is the shell the daemon actually starts, not a generic word: the daemon's
     * {@code default_shell()} resolves to bash in Termux, and a dropdown that says "shell"
     * while the prompt says bash is a small lie told every time the menu opens.
     */
    public static final String DEFAULT_NAME = "bash";

    /**
     * The name the default profile goes by, given what the user stored.
     *
     * <p>Takes the stored string rather than {@link Prefs}: this class is compiled into the
     * JVM suites, which have no Android runtime, and a reference to the store would drag the
     * platform in. The fallback is the constant, which is what an install that never renamed
     * it sees.
     */
    public static String defaultName(String stored) {
        return stored == null || stored.isEmpty() ? DEFAULT_NAME : stored;
    }

    /**
     * The name the default profile shows: the user's own, or the shell's.
     *
     * <p>A renamed profile keeps its name - that is what renaming is for. An unnamed one
     * follows the shell, because the row's job is to say what "+" opens and the name is the
     * first half of that answer. With this, changing the shell to zsh changes the row to
     * "zsh" without asking, and a user who wants something else has only to rename it once.
     *
     * <p>Not {@link #DEFAULT_NAME}: "bash" was the constant, and it was wrong on every
     * install whose shell is not bash.
     *
     * @param stored the renamed value, empty when the profile has never been renamed
     * @param shell  the configured shell path, empty for the daemon's default
     */
    public static String defaultName(String stored, String shell) {
        if (stored != null && !stored.isEmpty()) return stored;
        if (shell != null && !shell.isEmpty()) {
            String name = new java.io.File(shell).getName();
            if (!name.isEmpty()) return name;
        }
        return DEFAULT_NAME;
    }

    private static final char UNIT = '\u001f';
    private static final char RECORD = '\u001e';

    /** A tab's starting configuration. Every field may be empty, meaning "use the default". */
    public static final class Profile {
        public String name = "";
        public String dir = "";
        public String shell = "";
        public String command = "";
        /**
         * The tab mark for this profile: a {@link TabIcons} glyph id, literal text, or "" to
         * inherit the global tab icon.
         *
         * <p>Per profile rather than global because that is the whole point of having
         * profiles: one tab is an ssh session, one is a database console, one is opencode,
         * and the mark is how a glance tells them apart before the title is read.
         */
        public String icon = "";
        /**
         * The colour scheme this profile's tabs use, or -1 to follow the app's.
         *
         * <p>A scheme index, not a palette: a profile is meant to be a few small fields, and
         * copying nineteen colours into each one would make editing a scheme a per-profile
         * operation. It is how an ssh profile gets a different palette from the local shell,
         * which is the whole reason someone would want this.
         */
        public int scheme = -1;

        // ------------------------------------------------------------------ look
        //
        // Every appearance setting the app has, per profile. Each is independent and each has
        // a "follow the app" value, so a profile can change one thing - a font, a cursor - and
        // leave the other ten to the app. That is what settings.json does for Windows Terminal
        // profiles, and it is the reason to have profiles at all: the ssh session wants the
        // ssh palette and a smaller font, the local shell wants neither.
        //
        // The sentinels are deliberate: -1 for a number, "" for a string, and -2 for a
        // three-state flag (follow / off / on). A boolean cannot express "follow the app",
        // and defaulting to false would silently turn features off in every profile written
        // before the field existed.

        /** Font size in dp, or -1 to follow the app. */
        public int fontSizeDp = -1;
        /** Latin face id, or "" to follow the app. */
        public String fontFamily = "";
        /** Hangul face id, or "" to follow the app. */
        public String hangulFamily = "";
        /** CJK face id, or "" to follow the app. */
        public String cjkFamily = "";
        /** Chrome major colour, or 0 to follow the app. */
        public int majorColor = 0;
        /** Cursor shape: 0 block, 1 underline, 2 bar, or -1 to follow the app. */
        public int cursorStyle = -1;
        /** Cursor colour, or 0 to follow the app (which itself may follow the scheme). */
        public int cursorColor = 0;
        /** Cursor blink switch: -1 follow, 0 off, 1 on. */
        public int cursorBlink = -1;
        /** Cursor blink period in ms, or -1 to follow the app. */
        public int cursorBlinkMs = -1;
        /** CRT effect: -1 follow, 0 off, 1 on. */
        public int retro = -1;

        public Profile() {}

        public Profile(String name, String dir, String shell, String command) {
            this(name, dir, shell, command, "");
        }

        public Profile(String name, String dir, String shell, String command, String icon) {
            this(name, dir, shell, command, icon, -1);
        }

        public Profile(String name, String dir, String shell, String command, String icon,
                       int scheme) {
            this.scheme = scheme;
            this.name = safe(name);
            this.dir = safe(dir);
            this.shell = safe(shell);
            this.command = safe(command);
            this.icon = safe(icon);
        }

        /** What the dropdown and the settings list print under the name. */
        public String subtitle() {
            if (!command.isEmpty()) return command;
            if (!shell.isEmpty()) return shell;
            return dir;
        }
    }

    private Profiles() {}

    /**
     * The example profile the settings page offers: opencode, started on top of the shell.
     *
     * <p>Here, beside {@link #DEFAULT_NAME}, because it is the app's own example and not a
     * user setting - a literal in the settings UI would be the same string in a place where
     * no test can reach it. The command is the bare name, not an absolute path: opencode is
     * on PATH through the shell's startup files, and a hard-coded
     * {@code /data/data/com.termux/files/home/.local/bin/opencode} would break the moment the
     * user moves it and would say nothing about <em>how</em> the profile runs it.
     */
    public static Profile opencodeExample() {
        return new Profile("opencode", "", "", "opencode", "opencode");
    }

    /**
     * What the look fields encode to when none of them is set.
     *
     * <p>Compared against, not parsed: a record whose look run equals this is the same as a
     * record with no look at all, and is written without one so the store stays the size an
     * older version left it.
     */
    private static final String DEFAULTS =
            "-1\u001f\u001f\u001f\u001f0\u001f-1\u001f0\u001f-1\u001f-1\u001f-1";

    /** A field as an int, or {@code fallback} when it is empty or not a number. */
    private static int num(String field, int fallback) {
        if (field == null || field.isEmpty()) return fallback;
        try {
            return Integer.parseInt(field);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** Drop the separators; a name with a record separator would otherwise split the list. */
    private static String safe(String s) {
        if (s == null) return "";
        return s.replace(UNIT, ' ').replace(RECORD, ' ');
    }

    public static String encode(List<Profile> list) {
        StringBuilder out = new StringBuilder();
        for (Profile p : list) {
            if (p == null) continue;
            if (out.length() > 0) out.append(RECORD);
            out.append(safe(p.name)).append(UNIT)
                    .append(safe(p.dir)).append(UNIT)
                    .append(safe(p.shell)).append(UNIT)
                    .append(safe(p.command)).append(UNIT)
                    .append(safe(p.icon));
            // Fields beyond the sixth are written only when set, and always as a run ending
            // at the last one that is set. A record with nothing customised therefore stays
            // six fields - byte for byte what an older version wrote - so a downgrade reads
            // it and the store does not grow for users who never opened the editor.
            // Field 6 is the scheme, 7..16 the look. The scheme is always written once any
            // look is set, so the run has one shape and the decoder reads it by length.
            StringBuilder look = new StringBuilder();
            look.append(p.fontSizeDp).append(UNIT)
                    .append(safe(p.fontFamily)).append(UNIT)
                    .append(safe(p.hangulFamily)).append(UNIT)
                    .append(safe(p.cjkFamily)).append(UNIT)
                    .append(p.majorColor).append(UNIT)
                    .append(p.cursorStyle).append(UNIT)
                    .append(p.cursorColor).append(UNIT)
                    .append(p.cursorBlink).append(UNIT)
                    .append(p.cursorBlinkMs).append(UNIT)
                    .append(p.retro);
            if (!look.toString().equals(DEFAULTS)) {
                out.append(UNIT).append(p.scheme).append(UNIT).append(look);
            } else if (p.scheme >= 0) {
                // A scheme with no other look: six fields, which is what an older version
                // wrote and still reads.
                out.append(UNIT).append(p.scheme);
            }
        }
        return out.toString();
    }

    public static List<Profile> decode(String stored) {
        List<Profile> out = new ArrayList<>();
        if (stored == null || stored.isEmpty()) return out;
        for (String record : stored.split(String.valueOf(RECORD), -1)) {
            if (record.isEmpty()) continue;
            // Four fields is a profile from before icons, five adds the icon, six adds the
            // per-profile scheme. Anything else is a leftover format not worth guessing at.
            String[] f = record.split(String.valueOf(UNIT), -1);
            // 4 or 5: the oldest forms. 6: a scheme and nothing else. 15: a look and no
            // scheme. 16: both. Anything else is a format this version cannot read.
            if (f.length != 4 && f.length != 5 && f.length != 6 && f.length != 16) continue;
            if (f[0].isEmpty() && f[1].isEmpty() && f[2].isEmpty() && f[3].isEmpty()) continue;

            Profile p = new Profile(f[0], f[1], f[2], f[3], f.length >= 5 ? f[4] : "");
            p.scheme = f.length >= 6 ? num(f[5], -1) : -1;
            // Field 5 is the scheme; the ten look values follow it, so a full record is 16
            // fields and the look starts at 6.
            int at = f.length == 16 ? 6 : -1;
            if (at > 0) {
                p.fontSizeDp = num(f[at], -1);
                p.fontFamily = f[at + 1];
                p.hangulFamily = f[at + 2];
                p.cjkFamily = f[at + 3];
                p.majorColor = num(f[at + 4], 0);
                p.cursorStyle = num(f[at + 5], -1);
                p.cursorColor = num(f[at + 6], 0);
                p.cursorBlink = num(f[at + 7], -1);
                p.cursorBlinkMs = num(f[at + 8], -1);
                p.retro = num(f[at + 9], -1);
            }
            out.add(p);
        }
        return out;
    }

    /**
     * Whether this command can be typed into a shell as a single line.
     *
     * <p>A newline would execute more than the user sees in the menu, so it is rejected
     * rather than silently split: the point of a profile is that opening it does what its
     * subtitle says.
     */
    /**
     * The profile with this name, or null.
     *
     * <p>Null means "the default profile", which is what a caller passes to open the built-in
     * one - so a name that no longer exists and an empty name both answer the same way, and
     * deleting the chosen profile silently returns "+" to the default instead of breaking it.
     */
    public static Profile byName(final List<Profile> list, String name) {
        if (list == null || name == null || name.isEmpty()) return null;
        for (Profile p : list) {
            if (name.equals(p.name)) return p;
        }
        return null;
    }

    public static boolean commandIsOneLine(String command) {
        return command != null && command.indexOf('\n') < 0 && command.indexOf('\r') < 0;
    }
}
