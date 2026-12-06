import java.nio.file.*;

/**
 * The key bar's fixed layout, verified against the real sources.
 *
 * <p>The bar is no longer user-editable: the user removed the editor ("키바 편집 기능은
 * 삭제해. 이대로가 좋아"). That makes the layout a constant, and a constant is worth asserting
 * precisely - the two rows of six are the contract with the screenshot the bar was matched to,
 * and the function layer is what replaced the editor as the way to reach more keys.
 *
 * <p>Android imports keep KeyBar out of this JVM test, so the checks are made against the
 * source text. They are meant to break when the shape changes, not when a colour does.
 */
public class KeyBarPrefsTest {
  static int pass = 0;
  static void eq(Object a, Object b, String what) {
    if (!java.util.Objects.equals(a, b)) throw new AssertionError(what + ": expected <" + b + "> got <" + a + ">");
    pass++;
  }
  static void check(boolean c, String m) { if (!c) throw new AssertionError(m); pass++; }
  static String src(String name) throws Exception {
    return new String(Files.readAllBytes(Paths.get(System.getProperty("root") + "/app/src/io/github/crashedsystem/terminal/" + name)));
  }

  public static void main(String[] args) throws Exception {
    String kb = src("KeyBar.java");
    String prefs = src("Prefs.java");
    String main = src("MainActivity.java");
    String settings = SettingsSources.all(System.getProperty("root")
            + "/app/src/io/github/crashedsystem/terminal/SettingsSheet.java");

    // 1. The main layer is the two fixed rows of six, in the screenshot's order.
    for (String label : new String[]{"\"Esc\"", "\"Tab\"", "\"Home\"", "\"End\"", "\"PgUp\"", "\"PgDn\"",
                                     "\"Ctrl\"", "\"Alt\""}) {
      check(kb.contains(label), "main layer missing " + label);
    }
    check(kb.contains("\\u2191") && kb.contains("\\u2193")
            && kb.contains("\\u2190") && kb.contains("\\u2192"), "all four arrow cells present");
    // Six cells per row: the count is what keeps the grid from silently becoming seven. The
    // function layer reuses the same rows, so its "F" cells are subtracted first.
    check(countOccurrences(kb, "addGridCell(mRow,")
            - countOccurrences(kb, "addGridCell(mRow, \"F\"") == 6, "row 1 has six cells");
    check(countOccurrences(kb, "addGridCell(mUserRow,")
            - countOccurrences(kb, "addGridCell(mUserRow, \"F\"") == 6, "row 2 has six cells");

    // 2. The function layer exists, is reachable, and is twelve keys.
    check(kb.contains("mAction.function("), "function keys are routed through the action");
    check(kb.contains("F\" + i"), "F-labels are generated, not typed out");
    check(kb.contains("i <= 12") || kb.contains("<= 12"), "the layer covers F1..F12");
    check(kb.contains("setFnLayer"), "a layer switch exists");
    // The layer is reached by one visible switch on the right edge: a full-height column
    // beside PgUp and PgDn. It replaced a pair of 16dp tabs (under the touch minimum, sitting
    // on Esc and PgDn, drawn nearly invisible) and then a swipe.
    check(!kb.contains("edgeTab("), "no edge tab: it was 16dp wide and stole Esc's taps");
    check(kb.contains("layerSwitch()"), "the switch is built by its own method");
    check(kb.contains("Gravity.END"), "and sits on the right edge");
    check(kb.contains("LAYER_W_DP"), "with its width reserved out of the key rows");
    // A swipe is gone on purpose: it fires after the finger has moved, nothing on screen
    // announces it, and it changes what the next key press means. A visible control does the
    // same job without any of those three problems.
    check(!kb.contains("claimSwipe") && !kb.contains("onInterceptTouchEvent"),
            "no swipe: no intercepting gesture handler on the bar");
    check(!kb.contains("SWIPE_SLOP_DP"), "and no slop constant left behind");
    // The chevron has to say where it goes, or it is a button with no label.
    check(kb.contains("setFnLayer(!mFnLayer)"), "the switch toggles the layer");
    check(kb.contains("paintSwitch"), "and its face is repainted when the layer changes");
    check(kb.contains("mRepeat.stop()"), "the bar stops the repeat chain on a layer change");

    // 3. Hold-to-repeat is owned by one place and bounded - the old flood was 1,800 presses.
    String repeat = src("KeyRepeat.java");
    check(repeat.contains("MAX_PRESSES"), "a hold has a ceiling");
    check(repeat.contains("mGeneration"), "a stale chain is invalidated by generation");
    check(repeat.contains("removeCallbacksAndMessages"), "cancel clears the queue, not just one token");
    check(kb.contains("mRepeat.stop()"), "the bar stops the chain on release and layer change");
    check(kb.contains("ACTION_CANCEL"), "and on a cancelled touch");

    // 4. The editor is gone, all the way down: no host hook, no prefs, no picker.
    check(!settings.contains("keybarKeys"), "settings no longer asks for editable keys");
    check(!settings.contains("showAddDialog"), "the add-key picker is gone");
    check(!prefs.contains("keybarKeys"), "prefs no longer store a key list");
    check(!prefs.contains("DEFAULT_KEYBAR_KEYS"), "and its default list is gone");
    check(!main.contains("mKeyBar.setKeys"), "the bar is never fed a user list");

    // 5. Function keys go through the emulator's translation, never a hardcoded sequence.
    check(main.contains("KEYCODE_F1 + (number - 1)"), "F-keys map to real key codes");
    check(main.contains("handleKeyCode(KeyEvent.KEYCODE_F1"), "and are translated by the emulator");
    check(!main.contains("\\u001bOP"), "no hardcoded SS3 sequence (which broke inside vim)");

    System.out.println("KeyBarPrefsTest: " + pass + " assertions OK");
  }

  static int countOccurrences(String haystack, String needle) {
    int n = 0;
    for (int i = haystack.indexOf(needle); i >= 0; i = haystack.indexOf(needle, i + needle.length())) n++;
    return n;
  }
}
