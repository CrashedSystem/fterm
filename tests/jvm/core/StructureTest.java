/**
 * The split that keeps MainActivity and SettingsSheet from becoming monoliths.
 *
 * This is a structural assertion because "maintainable" is not something a runtime test can
 * see: what it can see is that responsibilities live in their own files with a narrow
 * interface, and that neither class quietly grew them back.
 */
public class StructureTest {

    static int pass = 0;

    static void check(boolean c, String what) {
        if (!c) throw new AssertionError(what);
        pass++;
    }

    static String read(String path) throws Exception {
        return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)), "UTF-8");
    }

    static int lines(String s) {
        return s.split("\n", -1).length;
    }

    public static void main(String[] args) throws Exception {
        String dir = System.getProperty("app.dir", "app/src/io/github/crashedsystem/terminal/");
        String main = read(dir + "MainActivity.java");

        // 1. MainActivity stays a coordinator. 1200 lines was the old number and it is the
        //    reason the key bar and the settings sheet were extracted.
        int n = lines(main);
        check(n < 1420, "MainActivity is a coordinator, not a drawer (" + n + " lines)");
        System.out.println("ok  MainActivity " + n + " lines");

        // 1b. The clipboard, the link opener and the text rules behind them live in their own
        //     files, which is what gave the activity its room back: it was living at 1,418 of
        //     the 1,420 it was allowed. The assertions name the moves, not just the result, so
        //     the code cannot drift home a method at a time.
        check(n < 1350, "and has room to grow again (" + n + " lines)");
        String clipboard = read(dir + "ClipboardOps.java");
        check(main.contains("ClipboardOps.paste(this)"), "the clipboard lives in ClipboardOps");
        check(!main.contains("ClipboardImage.pasteIfImage("), "and is not pasted here any more");
        String text = read(dir + "TextOps.java");
        check(text.contains("PASTE_WARN_BYTES = 5120"), "a 5 KB paste is asked about, not blocked");
        check(clipboard.contains("TextOps.needsPasteWarning"), "and the paste asks TextOps");
        check(text.contains("stripTrailingBlanks"), "a copy drops the TUI's padding");
        check(clipboard.contains("TextOps.stripTrailingBlanks("), "on every copy path");
        check(main.contains("UrlOpener.open("), "Ctrl+click hands a link to UrlOpener");
        check(read(dir + "../../../../com.termux/view/TerminalViewClient.java").contains("openUrlAt"),
                "the view asks its client for the link under the pointer");
        check(read(dir + "../../../../com.termux/view/TerminalView.java")
                        .contains("mCtrlLinkGesture"),
                "and swallows the rest of that press instead of reporting it as a mouse event");

        // 2. The pieces that were extracted are actually used, not copied.
        check(main.contains("new KeyBar("), "the key bar lives in KeyBar");
        check(!main.contains("private TextView keyPill("), "and is not duplicated here");
        check(main.contains("new TabStrip("), "tab plates live in TabStrip");
        check(!main.contains("TruncateAt.MARQUEE"), "and the marquee is not wired here");
        check(main.contains("new SettingsSheet("), "settings live in SettingsSheet");
        check(main.contains("new SettingsHost(this)"), "the Host glue lives in SettingsHost");
        check(!main.contains("new SettingsSheet.Host()"), "and is not inlined in the activity");
        check(!main.contains("SeekBar size = new SeekBar(this)"), "and are not built here");

        // 2b. Daemon provisioning is a state machine with four endings, and it has its own file.
        String boot = read(dir + "DaemonBoot.java");
        check(boot.contains("void ready(") && boot.contains("void keeperMissing()")
                        && boot.contains("void daemonSlow()") && boot.contains("void storageBlocked()"),
                "every way the daemon can fail to come up has an ending");
        check(main.contains("new DaemonBoot("), "and the activity asks that class, not its own copy");
        check(!main.contains("pollForToken("), "the polling loop is not inlined again");

        // 2c. The settings surface is one file per section, and the sheet is a router over
        //     them. It used to be a single 1,985-line class; the cap below is what keeps it
        //     from becoming one again, at either end - the sheet absorbing a page, or a page
        //     absorbing the others.
        String sheetSrc = read(dir + "SettingsSheet.java");
        int sheetLines = lines(sheetSrc);
        check(sheetLines < 400, "the settings sheet is a router (" + sheetLines + " lines)");
        check(sheetSrc.contains("new SettingsAppearancePage(this)"),
                "and builds a page object per section");
        check(!sheetSrc.contains("private void appearancePage("),
                "the pages are not inlined in it again");
        for (String page : new String[]{"SettingsUi", "SettingsPage", "SettingsRootPage",
                "SettingsStartPage", "SettingsProfilesPage", "SettingsAppearancePage",
                "SettingsSchemesPage", "SettingsInteractionPage", "SettingsAboutPage",
                "SettingsFontPicker", "SettingsIconPicker", "SettingsSchemeImport",
                "SettingsSchemeEditor"}) {
            int pageLines = lines(read(dir + page + ".java"));
            check(pageLines < 600,
                    page + " is one responsibility, not a drawer (" + pageLines + " lines)");
        }

        // 2d. The user's own colour schemes are a list of up to sixteen, not one slot. What is
        //     asserted is that the list, the migration from the old single slot, and the three
        //     ways the page changes it live where they can be read on their own.
        String schemesSrc = read(dir + "Schemes.java");
        check(schemesSrc.contains("MAX_CUSTOM_SCHEMES = 16"),
                "sixteen user colour schemes are the cap");
        check(schemesSrc.contains("isCustom(int index)"), "and one index range names them");
        String customs = read(dir + "CustomSchemes.java");
        check(customs.contains("fromLegacy"),
                "the store migrates the single palette it used to be");
        check(read(dir + "Prefs.java").contains("customSchemes()"),
                "and Prefs hands the whole list over as one stored string");
        String schemesPage = read(dir + "SettingsSchemesPage.java");
        check(schemesPage.contains("host.customSchemeCount()"),
                "the page lists every saved scheme");
        check(schemesPage.contains("addCustomScheme"), "and can add one");
        check(schemesPage.contains("schemeEditor()"), "and reaches rename/delete from its row");
        check(read(dir + "SettingsSchemeEditor.java").contains("onDeleteCustomScheme"),
                "which is where a saved scheme is deleted");
        check(read(dir + "SettingsSchemeImport.java").contains("addCustomScheme"),
                "an imported Windows Terminal scheme is added, not written over another");

        // 3. The foreground service is what stops the freezer, so it must exist and be started.
        check(main.contains("TerminalService.start(this)"), "the service is started with the activity");
        String svc = read(dir + "TerminalService.java");
        check(svc.contains("startForeground("), "and calls startForeground (the anti-freeze)");
        check(svc.contains("START_STICKY"), "and asks to be restarted");
        check(svc.contains("IMPORTANCE_LOW"), "with a silent channel");
        // The type is specialUse, not dataSync: Android 15 caps dataSync at six hours in any 24,
        // which is shorter than a shell session is meant to live.
        String manifest = read("AndroidManifest.xml");
        check(manifest.contains("foregroundServiceType=\"specialUse\""),
                "the service is specialUse, not dataSync");
        check(!manifest.contains("foregroundServiceType=\"dataSync\""),
                "and dataSync is gone");
        check(manifest.contains("PROPERTY_SPECIAL_USE_FGS_SUBTYPE"),
                "with the subtype Android asks for");
        check(manifest.contains("FOREGROUND_SERVICE_SPECIAL_USE"),
                "and the matching permission");

        // 3b. What the activity holds, it releases. A ToneGenerator owns an audio track for its
        //     whole life, so a recreated activity would leave one behind per recreation.
        check(main.contains("protected void onDestroy()") && main.contains("mBell.release()"),
                "onDestroy releases the bell's tone generator");
        check(main.contains("isFinishing() && mTabs.isEmpty()"),
                "and a finish with no shell left stops the service (a recreation does not)");

        // 4. The bell is its own class and honours silent mode.
        String bell = read(dir + "Bell.java");
        check(bell.contains("VibrationEffect"), "the bell can vibrate");
        check(bell.contains("RINGER_MODE_NORMAL"), "and only beeps when the ringer is normal");

        // 5. Daemon provisioning goes through the keeper, because RUN_COMMAND is dead here.
        String launcher = read(dir + "DaemonLauncher.java");
        check(launcher.contains("fterm-up"), "the app writes the keeper's request file");
        check(launcher.contains("fterm-token"), "and reads the token it publishes");
        // The name appears in the class comment (explaining why it is NOT used), so strip
        // comment lines before checking for the call.
        StringBuilder code = new StringBuilder();
        for (String line : launcher.split("\n")) {
            String t = line.trim();
            if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")) continue;
            code.append(line).append('\n');
        }
        check(!code.toString().contains("RUN_COMMAND"),
                "RUN_COMMAND is not called (it is ignored on this device)");

        // 5a. The setup command the app hands the user must work on a phone that has only the
        //     APK. It used to be "cd ~/projects/fterm && bash termux/install.sh", which is the
        //     path this repository happened to sit at during development: a first-run user was
        //     told to enter a directory that does not exist and had no way past the dialog.
        //     The one place the command may be written is a raw.githubusercontent URL.
        String dialogs = read(dir + "DaemonDialogs.java");
        for (String src : new String[]{launcher, dialogs}) {
            for (String line : src.split("\n")) {
                String t = line.trim();
                if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")) continue;
                check(!t.contains("projects/fterm"),
                        "setup instructions do not name a developer checkout: " + t);
                check(!t.contains("bash termux/install.sh"),
                        "setup instructions do not assume the repository is local: " + t);
            }
        }
        check(dialogs.contains("DaemonLauncher.SETUP_COMMAND"),
                "both dialogs quote the one install line rather than writing their own");

        // 5b. Vendored upstream code keeps a pinned baseline. Without one, taking an upstream
        //     fix means rediscovering what we changed, which is how a 3-way merge quietly
        //     deletes the reasons this app exists.
        String upstream = read("docs/UPSTREAM.md");
        check(upstream.matches("(?s).*\\b[0-9a-f]{40}\\b.*"),
                "docs/UPSTREAM.md pins an upstream commit");
        check(upstream.contains("TerminalEmulator.java") && upstream.contains("TerminalView.java"),
                "and lists the vendored files");
        check(read("tools/upstream-diff.sh").contains("raw.githubusercontent.com/termux/termux-app"),
                "with a script that reproduces the comparison");

        // 5c. The wire protocol has one Java home. The four-way agreement is checked by
        //     tests/test_protocol.py; what is checked here is that the app has one table and not
        //     the two it used to.
        String proto = read(dir + "../../../../com.termux/terminal/Protocol.java");
        check(proto.contains("C_HELLO") && proto.contains("S_ERROR") && proto.contains("E_TOO_MANY"),
                "the protocol constants live in Protocol");
        check(!read(dir + "../../../../com.termux/terminal/SocketTransport.java")
                        .contains("private static final int C_HELLO"),
                "the transport does not keep a second copy");
        check(!read(dir + "../../../../com.termux/terminal/DaemonClient.java")
                        .contains("private static final int C_HELLO"),
                "and neither does the one-shot client");

        // 5d. Memory pressure has a policy of its own, and it is what Android's onTrimMemory
        //     calls: background tabs give history back, the visible screen is untouched.
        String memory = read(dir + "TabMemory.java");
        check(memory.contains("TRIM_MEMORY_COMPLETE"), "the trim policy has two steps");
        check(main.contains("TabMemory.trim("), "and the activity asks it on onTrimMemory");
        check(read(dir + "../../../../com.termux/terminal/TerminalEmulator.java")
                        .contains("public void trimScrollback(int keep)"),
                "the emulator can drop scrollback without touching the screen");

        // 6. An image reaches the prompt by ONE tap in the keyboard's clipboard panel, not
        //    by a focus-time poll. Three things have to be true for that to work.
        String clip = read(dir + "ClipboardImage.java");
        check(clip.contains("new Thread("), "decoding runs off the UI thread");
        check(clip.contains("text/uri-list") || clip.contains("// text/uri-list"),
                "a URI given only as text is still read");
        String view = read(dir + "../../../../com.termux/view/TerminalView.java");
        check(view.contains("contentMimeTypes"), "the editor announces it takes images");
        check(view.contains("commitContent"), "and implements the IME image commit");
        check(view.contains("requestPermission"), "releasing the URI grant the IME hands over");
        check(main.contains("onCommitImage"), "the activity receives the committed image");
        check(!main.contains("addPrimaryClipChangedListener"),
                "no clipboard polling: the tap is the trigger");

        // 7. The chrome icons are Fluent, and the tab row is WT's.
        //
        //    Both were wrong in the same way: plausible-looking but invented. The icons were
        //    hand-drawn strokes standing in for an icon font, and the row had a hamburger and
        //    a gear that WT has never had. A screenshot cannot tell either apart from the real
        //    thing, so these assertions pin the source and the layout.
        String glyphs = read(dir + "GlyphPaths.java");
        check(glyphs.contains("microsoft/fluentui-system-icons"),
                "icons are generated from the Fluent set WT uses");
        check(glyphs.contains("Path.Style") || glyphs.contains("p.cubicTo("),
                "and are filled outlines, not constant-width strokes");
        check(!glyphs.contains("setStrokeWidth"),
                "no stroke width: a stroke is what made them look foreign");
        for (String needed : new String[]{"plus", "chevron", "settings", "search", "copy",
                "clipboard", "pencil", "close", "info", "terminal"}) {
            check(glyphs.contains("case \"" + needed + "\""),
                    "the set has the \"" + needed + "\" glyph the toolbar asks for");
        }
        // WT's TabRowControl: tabs, then a SplitButton (plus + chevron). Nothing else.
        // The row itself moved to TabBar when the activity passed its line budget, so the
        // glyphs are checked where they are built and the activity for wiring the row in.
        String tabBar = read(dir + "TabBar.java");
        check(tabBar.contains("\"chevron\""),
                "the dropdown hangs off a chevron, like WT's split button");
        check(main.contains("TabBar.build("),
                "and the activity builds that row rather than drawing it inline");
        check(!main.contains("Chrome.icon(this, \"menu\""),
                "no hamburger: WT's tab row does not have one");
        check(!main.contains("Chrome.icon(this, \"gear\""),
                "no gear in the tab row: settings is a row in the dropdown");
        check(tabBar.contains("top.addView(plus)") && tabBar.contains("top.addView(drop)"),
                "the plus and the chevron are both in the row");
        int iPlus = tabBar.indexOf("top.addView(plus)");
        int iDrop = tabBar.indexOf("top.addView(drop)");
        check(iPlus >= 0 && iDrop > iPlus, "and the chevron sits after the plus");

        // 7. The R stub the JVM tests compile against must hold every key the XML defines.
        //    Adding a string and forgetting tools/gen_r_stub.py used to surface as a javac
        //    error 40 lines deep; this says which key and how to fix it.
        String xml = read("res/values-ko/strings.xml");
        String stub = read("tests/corestub/io/github/crashedsystem/terminal/R.java");
        java.util.regex.Matcher keys =
                java.util.regex.Pattern.compile("<string name=\"([^\"]+)\"").matcher(xml);
        int checkedKeys = 0;
        java.util.List<String> absent = new java.util.ArrayList<>();
        while (keys.find()) {
            checkedKeys++;
            String key = keys.group(1);
            if (!stub.contains("int " + key + " =")) absent.add(key);
        }
        check(checkedKeys > 0, "the string table has keys to check");
        check(absent.isEmpty(),
                "every string key is in the test R stub, else run tools/gen_r_stub.py: " + absent);

        // 8. 설치가 앱 밖에서 시작된다. APK만 받은 사람이 Termux에서 한 줄로 데몬까지 갖추는
        //    것과, 스코프드 스토리지가 먼저 막는 그 통로를 앱이 스스로 열 수 있는 것이 함께
        //    맞지 않으면 "첫 실행이 늘 수동 토큰"으로 돌아간다.
        check(manifest.contains("android.permission.MANAGE_EXTERNAL_STORAGE"),
                "the app may write the keeper's request file outside its sandbox");
        check(boot.contains("isExternalStorageManager()"),
                "the permission is checked before a request is written");
        check(boot.contains("boolean retryOnResume(") && main.contains("retryOnResume("),
                "and coming back from that screen or from Termux retries by itself");
        String setup = read("termux/setup.sh");
        check(setup.contains("releases/latest/download"),
                "setup.sh installs the prebuilt daemon, no clone and no cargo");
        check(setup.contains("fterm-keeper") && setup.contains("fterm-token"),
                "with the keeper, and publishes the token the app reads");
        // A fresh Termux has no WRITE_EXTERNAL_STORAGE, and without it /sdcard/Download - the
        // only channel between the app and the keeper - is unwritable. The script used to check
        // and give up, so the advertised one line needed two runs on exactly the machine it was
        // written for. It has to ask for the permission itself.
        check(setup.contains("termux-setup-storage"),
                "setup.sh requests storage access instead of requiring a second run");
        // A tty redirect breaks under `curl ... | bash` (stdin is the pipe) and in a background
        // shell (no controlling terminal); termux-setup-storage's only prompt is its y/n.
        // Comment lines are skipped: the fix is documented by naming the thing it avoids.
        StringBuilder setupCode = new StringBuilder();
        for (String line : setup.split("\n")) {
            String t = line.trim();
            if (t.startsWith("#")) continue;
            setupCode.append(line).append('\n');
        }
        check(!setupCode.toString().contains("/dev/tty"),
                "setup.sh does not rely on /dev/tty");
        check(launcher.contains("termux/setup.sh"),
                "the dialog quotes that one line instead of a clone path");

        System.out.println("ok  " + pass + " structure assertions");
        System.out.println("ALL OK");
    }
}
