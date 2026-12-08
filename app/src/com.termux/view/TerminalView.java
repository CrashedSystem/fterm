package com.termux.view;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.content.ClipDescription;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.ActionMode;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityManager;
import android.view.autofill.AutofillManager;
import android.view.autofill.AutofillValue;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.Scroller;


import com.termux.terminal.KeyHandler;
import com.termux.terminal.TerminalBuffer;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalSession;
import com.termux.view.textselection.TextSelectionCursorController;

/** View displaying and interacting with a {@link TerminalSession}. */
public final class TerminalView extends View {

    /** Log terminal view key and IME events. */
    private static boolean TERMINAL_VIEW_KEY_LOGGING_ENABLED = false;

    /** The currently displayed terminal session, whose emulator is {@link #mEmulator}. */
    public TerminalSession mTermSession;
    /** Our terminal emulator whose session is {@link #mTermSession}. */
    public TerminalEmulator mEmulator;

    public TerminalRenderer mRenderer;

    public TerminalViewClient mClient;

    private TextSelectionCursorController mTextSelectionCursorController;

    private Handler mTerminalCursorBlinkerHandler;
    private TerminalCursorBlinkerRunnable mTerminalCursorBlinkerRunnable;
    private int mTerminalCursorBlinkerRate;
    private boolean mTerminalCursorBlinkerActive = false;
    private boolean mCursorInvisibleIgnoreOnce;
    public static final int TERMINAL_CURSOR_BLINK_RATE_MIN = 100;
    public static final int TERMINAL_CURSOR_BLINK_RATE_MAX = 2000;

    /** The top row of text to display. Ranges from -activeTranscriptRows to 0. */
    int mTopRow;
    int[] mDefaultSelectors = new int[]{-1,-1,-1,-1};

    float mScaleFactor = 1.f;
    final GestureAndScaleRecognizer mGestureRecognizer;

    /** Keep track of where mouse touch event started which we report as mouse scroll. */
    private int mMouseScrollStartX = -1, mMouseScrollStartY = -1;
    /** Keep track of the time when a touch event leading to sending mouse scroll events started. */
    private long mMouseStartDownTime = -1;

    /**
     * True while the press that opened a link is still down, so the rest of that gesture is
     * swallowed instead of also becoming a mouse report for the program.
     */
    private boolean mCtrlLinkGesture;

    final Scroller mScroller;

    /** What was left in from scrolling movement. */
    float mScrollRemainder;

    /** If non-zero, this is the last unicode code point received if that was a combining character. */
    int mCombiningAccent;

    /**
     * The current AutoFill type returned for {@link View#getAutofillType()} by {@link #getAutofillType()}.
     *
     * The default is {@link #AUTOFILL_TYPE_NONE} so that AutoFill UI, like toolbar above keyboard
     * is not shown automatically, like on Activity starts/View create. This value should be updated
     * to required value, like {@link #AUTOFILL_TYPE_TEXT} before calling
     * {@link AutofillManager#requestAutofill(View)} so that AutoFill UI shows. The updated value
     * set will automatically be restored to {@link #AUTOFILL_TYPE_NONE} in
     * {@link #autofill(AutofillValue)} so that AutoFill UI isn't shown anymore by calling
     * {@link #resetAutoFill()}.
     */
    @android.annotation.TargetApi(26)
    private int mAutoFillType = AUTOFILL_TYPE_NONE;

    /**
     * The current AutoFill type returned for {@link View#getImportantForAutofill()} by
     * {@link #getImportantForAutofill()}.
     *
     * The default is {@link #IMPORTANT_FOR_AUTOFILL_NO} so that view is not considered important
     * for AutoFill. This value should be updated to required value, like
     * {@link #IMPORTANT_FOR_AUTOFILL_YES} before calling {@link AutofillManager#requestAutofill(View)}
     * so that Android and apps consider the view as important for AutoFill to process the request.
     * The updated value set will automatically be restored to {@link #IMPORTANT_FOR_AUTOFILL_NO} in
     * {@link #autofill(AutofillValue)} by calling {@link #resetAutoFill()}.
     */
    @android.annotation.TargetApi(26)
    private int mAutoFillImportance = IMPORTANT_FOR_AUTOFILL_NO;

    /**
     * The current AutoFill hints returned for {@link View#getAutofillHints()} ()} by {@link #getAutofillHints()} ()}.
     *
     * The default is an empty `string[]`. This value should be updated to required value. The
     * updated value set will automatically be restored an empty `string[]` in
     * {@link #autofill(AutofillValue)} by calling {@link #resetAutoFill()}.
     */
    private String[] mAutoFillHints = new String[0];

    private final boolean mAccessibilityEnabled;

    /** The {@link KeyEvent} is generated from a virtual keyboard, like manually with the {@link KeyEvent#KeyEvent(int, int)} constructor. */
    public final static int KEY_EVENT_SOURCE_VIRTUAL_KEYBOARD = KeyCharacterMap.VIRTUAL_KEYBOARD; // -1

    /** The {@link KeyEvent} is generated from a non-physical device, like if 0 value is returned by {@link KeyEvent#getDeviceId()}. */
    public final static int KEY_EVENT_SOURCE_SOFT_KEYBOARD = 0;

    private static final String LOG_TAG = "TerminalView";

    public TerminalView(Context context, AttributeSet attributes) { // NO_UCD (unused code)
        super(context, attributes);
        // A renderer is needed before the first layout pass: onSizeChanged() asks it for
        // font metrics and does not null-check it.
        mRenderer = new TerminalRenderer(14, Typeface.MONOSPACE);
        // Focus reporting (DECSET 1004): the program in the shell - opencode, vim, tmux -
        // learns the user left or came back through CSI I / CSI O, which onWindowFocusChanged
        // emits on every real focus change. Without it a TUI gates its notifications on focus
        // it cannot see and stays silent forever.
        mGestureRecognizer = new GestureAndScaleRecognizer(context, new GestureAndScaleRecognizer.Listener() {

            boolean scrolledWithFinger;

            @Override
            public boolean onUp(MotionEvent event) {
                mScrollRemainder = 0.0f;
                if (mEmulator != null && mEmulator.isMouseTrackingActive() && !event.isFromSource(InputDevice.SOURCE_MOUSE) && !isSelectingText() && !scrolledWithFinger) {
                    // Quick event processing when mouse tracking is active - do not wait for check of double tapping
                    // for zooming.
                    sendMouseEventCode(event, TerminalEmulator.MOUSE_LEFT_BUTTON, true);
                    sendMouseEventCode(event, TerminalEmulator.MOUSE_LEFT_BUTTON, false);
                    return true;
                }
                scrolledWithFinger = false;
                return false;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent event) {
                if (mEmulator == null) return true;

                if (isSelectingText()) {
                    stopTextSelectionMode();
                    return true;
                }
                requestFocus();
                mClient.onSingleTapUp(event);
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e, float distanceX, float distanceY) {
                if (mEmulator == null) return true;
                if (mEmulator.isMouseTrackingActive() && e.isFromSource(InputDevice.SOURCE_MOUSE)) {
                    // If moving with mouse pointer while pressing button, report that instead of scroll.
                    // This means that we never report moving with button press-events for touch input,
                    // since we cannot just start sending these events without a starting press event,
                    // which we do not do for touch input, only mouse in onTouchEvent().
                    sendMouseEventCode(e, TerminalEmulator.MOUSE_LEFT_BUTTON_MOVED, true);
                } else {
                    scrolledWithFinger = true;
                    distanceY += mScrollRemainder;
                    int deltaRows = (int) (distanceY / mRenderer.mFontLineSpacing);
                    mScrollRemainder = distanceY - deltaRows * mRenderer.mFontLineSpacing;
                    doScroll(e, deltaRows);
                }
                return true;
            }

            @Override
            public boolean onScale(float focusX, float focusY, float scale) {
                if (mEmulator == null || isSelectingText()) return true;
                mScaleFactor *= scale;
                mScaleFactor = mClient.onScale(mScaleFactor);
                return true;
            }

            @Override
            public boolean onFling(final MotionEvent e2, float velocityX, float velocityY) {
                if (mEmulator == null) return true;
                // Do not start scrolling until last fling has been taken care of:
                if (!mScroller.isFinished()) return true;

                final boolean mouseTrackingAtStartOfFling = mEmulator.isMouseTrackingActive();
                float SCALE = 0.25f;
                if (mouseTrackingAtStartOfFling) {
                    mScroller.fling(0, 0, 0, -(int) (velocityY * SCALE), 0, 0, -mEmulator.mRows / 2, mEmulator.mRows / 2);
                } else {
                    mScroller.fling(0, mTopRow, 0, -(int) (velocityY * SCALE), 0, 0, -mEmulator.getScreen().getActiveTranscriptRows(), 0);
                }

                post(new Runnable() {
                    private int mLastY = 0;

                    @Override
                    public void run() {
                        if (mouseTrackingAtStartOfFling != mEmulator.isMouseTrackingActive()) {
                            mScroller.abortAnimation();
                            return;
                        }
                        if (mScroller.isFinished()) return;
                        boolean more = mScroller.computeScrollOffset();
                        int newY = mScroller.getCurrY();
                        int diff = mouseTrackingAtStartOfFling ? (newY - mLastY) : (newY - mTopRow);
                        doScroll(e2, diff);
                        mLastY = newY;
                        if (more) post(this);
                    }
                });

                return true;
            }

            @Override
            public boolean onDown(float x, float y) {
                // Why is true not returned here?
                // https://developer.android.com/training/gestures/detector.html#detect-a-subset-of-supported-gestures
                // Although setting this to true still does not solve the following errors when long pressing in terminal view text area
                // ViewDragHelper: Ignoring pointerId=0 because ACTION_DOWN was not received for this pointer before ACTION_MOVE
                // Commenting out the call to mGestureDetector.onTouchEvent(event) in GestureAndScaleRecognizer#onTouchEvent() removes
                // the error logging, so issue is related to GestureDetector
                return false;
            }

            @Override
            public boolean onDoubleTap(MotionEvent event) {
                // Do not treat is as a single confirmed tap - it may be followed by zoom.
                return false;
            }

            @Override
            public void onLongPress(MotionEvent event) {
                if (mGestureRecognizer.isInProgress()) return;
                if (mClient.onLongPress(event)) return;
                if (!isSelectingText()) {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    startTextSelectionMode(event);
                }
            }
        });
        mScroller = new Scroller(context);
        AccessibilityManager am = (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        mAccessibilityEnabled = am.isEnabled();
    }



    /**
     * @param client The {@link TerminalViewClient} interface implementation to allow
     *                           for communication between {@link TerminalView} and its client.
     */
    public void setTerminalViewClient(TerminalViewClient client) {
        this.mClient = client;
    }

    /**
     * Sets whether terminal view key logging is enabled or not.
     *
     * @param value The boolean value that defines the state.
     */
    public void setIsTerminalViewKeyLoggingEnabled(boolean value) {
        TERMINAL_VIEW_KEY_LOGGING_ENABLED = value;
    }



    /**
     * Attach a {@link TerminalSession} to this view.
     *
     * @param session The {@link TerminalSession} this view will be displaying.
     */
    public boolean attachSession(TerminalSession session) {
        if (session == mTermSession) return false;

        mTermSession = session;
        mEmulator = null;
        mCombiningAccent = 0;

        // The emulator's cached value will be read in `updateSize()` when emulator is set.
        setTopRow(0, false);

        updateSize();
        if (mEmulator == null) {
            // Cold start: the view is not measured yet, so updateSize() returned without
            // creating the emulator - and any ring replay delivered before the first
            // layout pass had nowhere to go (the "first shell is blank" bug). Create the
            // emulator at a default size now; updateSize() resizes it after layout.
            mTermSession.updateSize(80, 24,
                    (int) mRenderer.getFontWidth(), (int) mRenderer.getFontLineSpacing());
            mEmulator = mTermSession.getEmulator();
            mClient.onEmulatorSet();
        }

        // Tell the new program whether the window is focused right now. A fresh TUI starts
        // assuming focus "unknown"; giving it the real state on attach means a TUI opened in
        // the background (or reattached while the user is elsewhere) reports correctly from
        // the first frame instead of waiting for a focus change that may never come.
        if (mEmulator != null) mEmulator.reportFocus(hasWindowFocus());

        // Wait with enabling the scrollbar until we have a terminal to get scroll position from.
        setVerticalScrollBarEnabled(true);

        // The blinker needs an emulator, and the activity configures it before any session
        // exists (onCreate -> applyCursor), so that first call was a no-op and nothing ever
        // started it again: the cursor only ever blinked for the moment the setting was
        // touched. Starting it here covers every path that produces an emulator.
        //
        // A running blinker must also be pointed at the NEW emulator: a new tab replaces
        // mEmulator, and a runnable still holding the old one toggles a session that is no
        // longer on screen - which is exactly "the new tab does not blink".
        adoptEmulatorForCursorBlinker();
        if (!mTerminalCursorBlinkerActive) startTerminalCursorBlinkerIfConfigured();

        return true;
    }

    /**
     * Point the blinker at {@link #mEmulator} and turn blinking on for it.
     *
     * <p>A fresh {@link TerminalEmulator} is built with {@code mCursorBlinkingEnabled = false},
     * so {@code shouldCursorBeVisible()} answers {@code true} unconditionally: the renderer
     * then draws the cursor every frame and the runnable's toggles do nothing. Swapping the
     * emulator without this flag is why a new tab stopped blinking while the first tab kept
     * blinking.
     */
    private void adoptEmulatorForCursorBlinker() {
        if (mEmulator == null) return;
        if (mTerminalCursorBlinkerRate <= 0) return;
        if (mTerminalCursorBlinkerRunnable != null) {
            mTerminalCursorBlinkerRunnable.setEmulator(mEmulator);
            mEmulator.setCursorBlinkingEnabled(true);
        }
    }

    /**
     * Start the blinker when a rate is configured and it is not already running.
     *
     * <p>Called whenever an emulator appears (attach, resize, resume). Safe to call when
     * blinking is off: the rate check inside {@link #setTerminalCursorBlinkerState} returns
     * without doing anything.
     */
    private void startTerminalCursorBlinkerIfConfigured() {
        if (mEmulator == null) return;
        if (mTerminalCursorBlinkerRate <= 0) return;
        if (mTerminalCursorBlinkerActive) return;
        setTerminalCursorBlinkerState(true, true);
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        // Ensure that inputType is only set if TerminalView is selected view with the keyboard and
        // an alternate view is not selected, like an EditText. This is necessary if an activity is
        // initially started with the alternate view or if activity is returned to from another app
        // and the alternate view was the one selected the last time.
        if (mClient.isTerminalViewSelected()) {
            if (mClient.shouldEnforceCharBasedInput()) {
                // Some keyboards seems do not reset the internal state on TYPE_NULL.
                // Affects mostly Samsung stock keyboards.
                // https://github.com/termux/termux-app/issues/686
                // However, this is not a valid value as per AOSP since `InputType.TYPE_CLASS_*` is
                // not set and it logs a warning:
                // W/InputAttributes: Unexpected input class: inputType=0x00080090 imeOptions=0x02000000
                // https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:packages/inputmethods/LatinIME/java/src/com/android/inputmethod/latin/InputAttributes.java;l=79
                outAttrs.inputType = InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
            } else {
                // Using InputType.NULL is the most correct input type and avoids issues with other hacks.
                //
                // Previous keyboard issues:
                // https://github.com/termux/termux-packages/issues/25
                // https://github.com/termux/termux-app/issues/87.
                // https://github.com/termux/termux-app/issues/126.
                // https://github.com/termux/termux-app/issues/137 (japanese chars and TYPE_NULL).
                outAttrs.inputType = InputType.TYPE_NULL;
            }
        } else {
            // Corresponds to android:inputType="text"
            outAttrs.inputType =  InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_NORMAL;
        }

        // Note that IME_ACTION_NONE cannot be used as that makes it impossible to input newlines using the on-screen
        // keyboard on Android TV (see https://github.com/termux/termux-app/issues/221).
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN;

        // Announce that this editor takes pictures, so a keyboard shows its clipboard
        // thumbnails at all: Samsung keyboard and Gboard only offer the image row when the
        // editor lists a content type. "image/*" rather than "*/*" is deliberate - measured
        // Samsung behaviour is that a */* list makes it refuse the commit ("Can't enter this
        // content here"), while image/* is accepted. API 25+ only; older IMEs ignore it.
        if (Build.VERSION.SDK_INT >= 25) {
            outAttrs.contentMimeTypes = new String[]{"image/*"};
        }

        return new BaseInputConnection(this, true) {

            /**
             * The composition as last projected into the terminal.
             *
             * This is the fix from ConnectBot's termlib (connectbot#2352, connectbot/termlib
             * ImeInputView): Android IMEs send the WHOLE composition on every keystroke
             * (io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0022), then io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0023)), not a delta, and a terminal has no composition region on the
             * shell side. So the composition is projected live and repaired: append what
             * grew, erase what shrank. The image the user sees builds up in place, and the
             * shell receives only the finished letters because the erase happens before the
             * next write - not after it, which is what made it look like a stutter.
             */
            private String mComposing = "";

            /**
             * A picture tapped in the keyboard's clipboard panel.
             *
             * <p>This is the "one tap on the clipboard" path: the copy happens in the
             * gallery, the user opens the keyboard here, taps the thumbnail, and the IME
             * calls {@code commitContent()} instead of {@code commitText()} because a
             * picture is not text. Without a {@code contentMimeTypes} declaration in
             * {@link EditorInfo} the panel does not even show images for a terminal.
             *
             * <p>The URI grant is temporary; it is requested here and released by the
             * client through {@code afterRead} once the bytes are on disk.
             */
            @Override
            public boolean commitContent(android.view.inputmethod.InputContentInfo info,
                                         int flags, Bundle opts) {
                if (Build.VERSION.SDK_INT < 25 || info == null) return false;
                android.net.Uri uri;
                try {
                    uri = info.getContentUri();
                } catch (Throwable t) {
                    return false;
                }
                if (uri == null) return false;
                ClipDescription description = info.getDescription();
                // Anything but an image is not ours to handle: a terminal has no place for
                // a sticker or an animated GIF frame.
                if (description != null && !description.hasMimeType("image/*")) {
                    mClient.logInfo(LOG_TAG, "IME: commitContent ignored, not an image");
                    return false;
                }
                final boolean granted =
                        (flags & InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION) != 0;
                if (granted) {
                    try {
                        info.requestPermission();
                    } catch (Throwable t) {
                        // No grant means the read would fail with EACCES later; say so now.
                        mClient.logWarn(LOG_TAG, "IME: commitContent permission denied");
                        return false;
                    }
                }
                CharSequence label = description == null ? null : description.getLabel();
                mClient.logInfo(LOG_TAG, "IME: commitContent " + uri);
                mClient.onCommitImage(uri, label == null ? null : label.toString(), () -> {
                    if (!granted) return;
                    try {
                        info.releasePermission();
                    } catch (Throwable ignored) {
                        // The grant expires with the process anyway.
                    }
                });
                return true;
            }

            @Override
            public boolean setComposingText(CharSequence text, int newCursorPosition) {
                final String next = text == null ? "" : text.toString();
                if (TERMINAL_VIEW_KEY_LOGGING_ENABLED) {
                    mClient.logInfo(LOG_TAG, "IME: setComposingText(\"" + next + "\")");
                }
                super.setComposingText(text, newCursorPosition);
                if (mEmulator == null) { mComposing = next; return true; }
                if (next.equals(mComposing)) return true;

                if (next.isEmpty()) {
                    sendBackspaces(mComposing);
                    mComposing = "";
                    return true;
                }
                if (next.startsWith(mComposing)) {
                    writeToTerminal(next.substring(mComposing.length()));
                } else if (mComposing.startsWith(next)) {
                    sendBackspaces(mComposing.substring(next.length()));
                } else {
                    sendBackspaces(mComposing);
                    writeToTerminal(next);
                }
                mComposing = next;
                return true;
            }

            @Override
            public boolean finishComposingText() {
                if (TERMINAL_VIEW_KEY_LOGGING_ENABLED) mClient.logInfo(LOG_TAG, "IME: finishComposingText()");
                super.finishComposingText();
                // Already on screen: writing it again would duplicate it.
                mComposing = "";
                getEditable().clear();
                return true;
            }

            @Override
            public boolean commitText(CharSequence text, int newCursorPosition) {
                if (TERMINAL_VIEW_KEY_LOGGING_ENABLED) {
                    mClient.logInfo(LOG_TAG, "IME: commitText(\"" + text + "\")");
                }
                super.commitText(text, newCursorPosition);
                if (mEmulator == null) return true;

                // Some keyboards (Samsung's, measured on this device) deliver a clipboard
                // paste as one commitText PER CHARACTER instead of one commit for the whole
                // clip. Character-by-character delivery defeats the multi-line branch below,
                // so the opencode prompt received each newline as a Return press and the
                // "[Pasted N lines]" summary never appeared. Detect it: a run of commits that
                // walks through the clipboard text exactly is a paste - buffer the progress
                // and, once the clip is fully typed, send it through Emulator.paste() as one
                // bracketed block. Anything that breaks the walk (normal typing) resets it.
                if (trackClipboardTyping(text)) return true;

                Editable content = getEditable();
                String committed = content.toString();
                String pending;
                if (mComposing.isEmpty()) {
                    pending = committed;
                } else if (committed.startsWith(mComposing)) {
                    pending = committed.substring(mComposing.length());
                } else if (committed.endsWith(mComposing)) {
                    pending = committed.substring(0, committed.length() - mComposing.length());
                } else if (committed.contains(mComposing)) {
                    int at = committed.indexOf(mComposing);
                    pending = committed.substring(0, at) + committed.substring(at + mComposing.length());
                } else {
                    sendBackspaces(mComposing);
                    pending = committed;
                }
                if (!pending.isEmpty()) {
                    // A multi-character commit that is not live composition is a paste (the
                    // keyboard's clipboard button, autofill, a suggestion applied at once).
                    // Send it through Emulator.paste(), which strips escapes, normalises
                    // newlines to CR and - when the program asked for bracketed paste
                    // (DECSET 2004) - wraps it in \e[200~..\e[201~ so a full-screen TUI
                    // shows "[N lines pasted]" instead of executing one line at a time.
                    // Character-by-character sendCodePointToTerminal() would deliver each
                    // newline as a Return press.
                    boolean multiLine = pending.indexOf('\n') >= 0 || pending.indexOf('\r') >= 0;
                    if (multiLine && mEmulator != null) {
                        mEmulator.paste(pending);
                    } else {
                        writeToTerminal(pending);
                    }
                }
                mComposing = "";
                content.clear();
                return true;
            }

            @Override
            public boolean deleteSurroundingText(int leftLength, int rightLength) {
                if (TERMINAL_VIEW_KEY_LOGGING_ENABLED) {
                    mClient.logInfo(LOG_TAG, "IME: deleteSurroundingText(" + leftLength + ", " + rightLength + ")");
                }
                // Delivered as DEL bytes rather than sendKeyEvent(): a key event clears the
                // IME's editable, which makes an in-progress Hangul composition be abandoned
                // mid-syllable (the termlib comment records the same finding).
                int count = Math.min(Math.max(leftLength, 0), 8);
                for (int i = 0; i < count; i++) {
                    if (mTermSession != null) mTermSession.write("\u007f");
                }
                return true;
            }

            /** Clipboard state for {@link #trackClipboardTyping}. */
    private String mClipText = "";
    private int mClipProgress = 0;
    private long mClipLastAt = 0;
    /** Manual typing rarely lands under 60ms/char; a keyboard-internal paste does. */
    private static final long CLIPBOARD_TYPING_GAP_MS = 60;
    /**
     * Only multi-line clips are candidates: the rewrite (backspace + bracketed re-send)
     * is worth it exactly when the paste would otherwise submit line by line, and a
     * 5-line threshold makes it impossible for ordinary typing to look like a paste.
     */
    private static final int CLIPBOARD_MIN_LINES = 5;

    /**
     * Recognise a clipboard paste that the keyboard delivers character by character.
     *
     * Returns true when the caller should NOT send {@code text} itself - either because it
     * was consumed as the next piece of the clip (a paste in progress) or because the run
     * just completed and the whole clip was re-sent through {@link TerminalEmulator#paste}.
     * The already-sent characters are unsent with backspaces, which the shell erases from
     * the prompt before the bracketed block arrives.
     */
    private boolean trackClipboardTyping(CharSequence text) {
        String clip = getClipboardText();
        int lines = 0;
        if (clip != null) {
            for (int i = clip.indexOf('\n'); i >= 0; i = clip.indexOf('\n', i + 1)) lines++;
            if (lines > 0 || !clip.isEmpty()) lines++;
        }
        if (clip == null || clip.isEmpty() || lines < CLIPBOARD_MIN_LINES) {
            resetClipboardTracking();
            return false;
        }
        String t = text.toString();
        int pos = mClipProgress;
        // Too long since the last matching commit: this is the user typing words that
        // happen to match the clip, not a paste. (The original trigger for this whole
        // feature - typing "ls" while "ls" sat in the clipboard - must stay typing.)
        long now = System.currentTimeMillis();
        if (pos > 0 && now - mClipLastAt > CLIPBOARD_TYPING_GAP_MS) {
            resetClipboardTracking();
            return false;
        }
        if (pos >= clip.length() || !clip.startsWith(t, pos)) {
            resetClipboardTracking();
            return false;
        }
        pos += t.length();
        mClipLastAt = now;
        if (pos < clip.length()) {
            // Mid-paste: the characters are already on screen (and in the shell's input).
            // Remember how far we are; the completion step below rewinds and re-sends.
            mClipText = clip;
            mClipProgress = pos;
            return true;
        }
        // The clip is fully typed. Erase what the per-character commits already sent and
        // re-send the whole thing through the emulator: one bracketed block, escapes
        // stripped, newlines as CR - what a TUI recognises as a single paste.
        resetClipboardTracking();
        int chars = clip.codePointCount(0, clip.length());
        StringBuilder bs = new StringBuilder();
        for (int i = 0; i < chars; i++) bs.append('\u007f');
        if (mTermSession != null) mTermSession.write(bs.toString());
        mEmulator.paste(clip);
        return true;
    }

    private void resetClipboardTracking() {
        mClipText = "";
        mClipProgress = 0;
    }

    private String getClipboardText() {
        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                getContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) return null;
        android.content.ClipData.Item item = cm.getPrimaryClip().getItemAt(0);
        if (item == null) return null;
        CharSequence cs = item.coerceToText(getContext());
        return cs == null ? null : cs.toString();
    }

    private void writeToTerminal(String text) {
                if (text.isEmpty()) return;
                stopTextSelectionMode();
                for (int i = 0; i < text.length(); ) {
                    int cp = Character.codePointAt(text, i);
                    i += Character.charCount(cp);
                    sendCodePointToTerminal(cp);
                }
            }

            private void sendBackspaces(String text) {
                if (mTermSession == null) return;
                int count = text.codePointCount(0, text.length());
                for (int i = 0; i < count; i++) mTermSession.write("\u007f");
            }
        };
    }

    @Override
    protected int computeVerticalScrollRange() {
        return mEmulator == null ? 1 : mEmulator.getScreen().getActiveRows();
    }

    @Override
    protected int computeVerticalScrollExtent() {
        return mEmulator == null ? 1 : mEmulator.mRows;
    }

    @Override
    protected int computeVerticalScrollOffset() {
        return mEmulator == null ? 1 : mEmulator.getScreen().getActiveRows() + mTopRow - mEmulator.mRows;
    }

    public void onScreenUpdated() {
        onScreenUpdated(false);
    }

    public void onScreenUpdated(boolean skipScrolling) {
        if (mEmulator == null) return;

        int rowsInHistory = mEmulator.getScreen().getActiveTranscriptRows();
        if (mTopRow < -rowsInHistory) setTopRow(-rowsInHistory);

        if (isSelectingText() || mEmulator.isAutoScrollDisabled()) {
            // Do not scroll when selecting text.
            int rowShift = mEmulator.getScrollCounter();
            if (-mTopRow + rowShift > rowsInHistory) {
                // .. unless we're hitting the end of history transcript, in which
                // case we abort text selection and scroll to end.
                if (isSelectingText())
                    stopTextSelectionMode();

                if (mEmulator.isAutoScrollDisabled()) {
                    setTopRow(-rowsInHistory);
                    skipScrolling = true;
                }
            } else {
                skipScrolling = true;
                setTopRow(mTopRow - rowShift);
                decrementYTextSelectionCursors(rowShift);
            }
        }

        if (!skipScrolling && mTopRow != 0) {
            // Scroll down if not already there.
            if (mTopRow < -3) {
                // Awaken scroll bars only if scrolling a noticeable amount
                // - we do not want visible scroll bars during normal typing
                // of one row at a time.
                awakenScrollBars();
            }
            setTopRow(0);
        }

        mEmulator.clearScrollCounter();

        invalidate();
        if (mAccessibilityEnabled) setContentDescription(getText());
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        // View focus tracks which widget the IME targets; WINDOW focus tracks whether the
        // user can see the app at all. Focus reporting (DECSET 1004) means the second kind:
        // "user is looking / user left". Emitted on every change so a TUI's notification
        // gate - opencode skips notifications while focus is "unknown" or "focused" - sees
        // the real thing.
        if (mEmulator != null) mEmulator.reportFocus(hasWindowFocus);
    }

    /** This must be called by the hosting activity in {@link Activity#onContextMenuClosed(Menu)}
     * when context menu for the {@link TerminalView} is started by
     * {@link TextSelectionCursorController#ACTION_MORE} is closed. */
    public void onContextMenuClosed(Menu menu) {
        // Unset the stored text since it shouldn't be used anymore and should be cleared from memory
        unsetStoredSelectedText();
    }

    /**
     * A right-click from a mouse or trackpad, handed to the host.
     *
     * <p>Upstream relies on {@link #showContextMenu()} reaching an Activity listener, and this
     * app has none - so the call was a no-op and right-click did nothing at all. The host owns
     * the menu instead (Copy / Paste / Select All / Find / Settings, see TerminalMenu).
     */
    public interface ContextMenuRequest {
        void onContextMenu(MotionEvent event);
    }

    private ContextMenuRequest mContextMenuRequest;

    public void setContextMenuRequest(ContextMenuRequest request) {
        mContextMenuRequest = request;
    }

    /**
     * Select the whole screen, scrollback included.
     *
     * <p>Upstream has no such entry: its selection always starts at a touch point, which is the
     * only thing a finger can give it. A mouse right-click menu is expected to offer it, and
     * the selection it makes is a real one - the same handles, the same action mode, the same
     * copy path as a long press.
     */
    public void selectAll() {
        if (mEmulator == null || mTextSelectionCursorController == null) return;
        if (!requestFocus()) return;
        TerminalBuffer screen = mEmulator.getScreen();
        mTextSelectionCursorController.selectAll(mEmulator.mColumns,
                -screen.getActiveTranscriptRows(), mEmulator.mRows - 1);
        mClient.copyModeChanged(isSelectingText());
        invalidate();
    }

    /**
     * Sets the text size, which in turn sets the number of rows and columns.
     *
     * @param textSize the new font size, in density-independent pixels.
     */
    public void setTextSize(int textSize) {
        TerminalRenderer.FaceSelector faces = mRenderer == null ? null : mRenderer.mFaces;
        mRenderer = new TerminalRenderer(textSize, mRenderer == null ? Typeface.MONOSPACE : mRenderer.mTypeface);
        mRenderer.setFaceSelector(faces);
        updateSize();
        invalidate();
    }

    /** Install the multi-face stack (Latin / Hangul / icons) for the renderer to use. */
    public void setFaceSelector(TerminalRenderer.FaceSelector faces) {
        if (mRenderer != null) mRenderer.setFaceSelector(faces);
        invalidate();
    }

    /** The default face's cell width at the current text size. */
    public float getFontWidth() {
        return mRenderer == null ? 0f : mRenderer.getFontWidth();
    }

    /** The renderer's current text size in px. */
    public int getTextSize() {
        return mRenderer == null ? 0 : mRenderer.mTextSize;
    }

    public void setTypeface(Typeface newTypeface) {
        // Carry the face selector across, the same way setTextSize does. Replacing the
        // renderer drops it otherwise, and a caller that installs the stack and then the
        // default face - which is exactly what loadFonts() does - would silently lose the
        // Hangul and icon faces: every code point would render with the platform's own
        // fallback, so changing the Korean font looked like it did nothing.
        TerminalRenderer.FaceSelector faces = mRenderer == null ? null : mRenderer.mFaces;
        mRenderer = new TerminalRenderer(mRenderer.mTextSize, newTypeface);
        mRenderer.setFaceSelector(faces);
        updateSize();
        invalidate();
    }

    @Override
    public boolean onCheckIsTextEditor() {
        return true;
    }

    @Override
    public boolean isOpaque() {
        return true;
    }

    /**
     * Get the zero indexed column and row of the terminal view for the
     * position of the event.
     *
     * @param event The event with the position to get the column and row for.
     * @param relativeToScroll If true the column number will take the scroll
     * position into account. E.g. if scrolled 3 lines up and the event
     * position is in the top left, column will be -3 if relativeToScroll is
     * true and 0 if relativeToScroll is false.
     * @return Array with the column and row.
     */
    public int[] getColumnAndRow(MotionEvent event, boolean relativeToScroll) {
        int column = (int) (event.getX() / mRenderer.mFontWidth);
        int row = (int) ((event.getY() - mRenderer.mFontLineSpacingAndAscent) / mRenderer.mFontLineSpacing);
        if (relativeToScroll) {
            row += mTopRow;
        }
        return new int[] { column, row };
    }

    /** Send a single mouse event code to the terminal. */
    void sendMouseEventCode(MotionEvent e, int button, boolean pressed) {
        int[] columnAndRow = getColumnAndRow(e, false);
        int x = columnAndRow[0] + 1;
        int y = columnAndRow[1] + 1;
        if (pressed && (button == TerminalEmulator.MOUSE_WHEELDOWN_BUTTON || button == TerminalEmulator.MOUSE_WHEELUP_BUTTON)) {
            if (mMouseStartDownTime == e.getDownTime()) {
                x = mMouseScrollStartX;
                y = mMouseScrollStartY;
            } else {
                mMouseStartDownTime = e.getDownTime();
                mMouseScrollStartX = x;
                mMouseScrollStartY = y;
            }
        }
        mEmulator.sendMouseEvent(button, x, y, pressed);
    }

    /** Perform a scroll, either from dragging the screen or by scrolling a mouse wheel. */
    void doScroll(MotionEvent event, int rowsDown) {
        boolean up = rowsDown < 0;
        int amount = Math.abs(rowsDown);
        for (int i = 0; i < amount; i++) {
            if (mEmulator.isMouseTrackingActive()) {
                sendMouseEventCode(event, up ? TerminalEmulator.MOUSE_WHEELUP_BUTTON : TerminalEmulator.MOUSE_WHEELDOWN_BUTTON, true);
            } else if (mEmulator.isAlternateBufferActive()) {
                // Send up and down key events for scrolling, which is what some terminals do to make scroll work in
                // e.g. less, which shifts to the alt screen without mouse handling.
                handleKeyCode(up ? KeyEvent.KEYCODE_DPAD_UP : KeyEvent.KEYCODE_DPAD_DOWN, 0);
            } else {
                setTopRow(Math.min(0, Math.max(-(mEmulator.getScreen().getActiveTranscriptRows()), mTopRow + (up ? -1 : 1))));
                if (!awakenScrollBars()) invalidate();
            }
        }
    }

    /** Overriding {@link View#onGenericMotionEvent(MotionEvent)}. */
    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (mEmulator != null && event.isFromSource(InputDevice.SOURCE_MOUSE) && event.getAction() == MotionEvent.ACTION_SCROLL) {
            // Handle mouse wheel scrolling.
            boolean up = event.getAxisValue(MotionEvent.AXIS_VSCROLL) > 0.0f;
            doScroll(event, up ? -3 : 3);
            return true;
        }
        return false;
    }

    /** The host's menu when it has one, else the platform's (unused here, but let it try). */
    private void requestContextMenu(MotionEvent event) {
        if (mContextMenuRequest != null) mContextMenuRequest.onContextMenu(event);
        else showContextMenu();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    @TargetApi(23)
    public boolean onTouchEvent(MotionEvent event) {
        if (mEmulator == null) return true;
        final int action = event.getAction();

        // Ctrl+tap / Ctrl+click opens a link. This has to come before the mouse report below:
        // a TUI that asked for mouse reporting (Claude Code, opencode, tmux) turns every press
        // into its own event, so a link the program printed was otherwise unreachable. A tap
        // that is not on a link falls through untouched - the program still gets its click.
        if (mCtrlLinkGesture) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                mCtrlLinkGesture = false;
            }
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN && !isSelectingText() && ctrlHeld(event)) {
            int[] cell = getColumnAndRow(event, true);
            if (mClient.openUrlAt(cell[1], cell[0])) {
                // The rest of this gesture belongs to the link, not to the program: swallowing
                // it is what keeps the TUI from also seeing a press on its prompt.
                mCtrlLinkGesture = true;
                return true;
            }
        }

        if (isSelectingText()) {
            updateFloatingToolbarVisibility(event);
            mGestureRecognizer.onTouchEvent(event);
            return true;
        } else if (event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            if (event.isButtonPressed(MotionEvent.BUTTON_SECONDARY)) {
                if (action == MotionEvent.ACTION_DOWN) requestContextMenu(event);
                return true;
            } else if (event.isButtonPressed(MotionEvent.BUTTON_TERTIARY)) {
                ClipboardManager clipboardManager = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clipData = clipboardManager.getPrimaryClip();
                if (clipData != null) {
                    ClipData.Item clipItem = clipData.getItemAt(0);
                    if (clipItem != null) {
                        CharSequence text = clipItem.coerceToText(getContext());
                        if (!TextUtils.isEmpty(text)) mEmulator.paste(text.toString());
                    }
                }
            } else if (mEmulator.isMouseTrackingActive()) { // BUTTON_PRIMARY.
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                    case MotionEvent.ACTION_UP:
                        sendMouseEventCode(event, TerminalEmulator.MOUSE_LEFT_BUTTON, event.getAction() == MotionEvent.ACTION_DOWN);
                        break;
                    case MotionEvent.ACTION_MOVE:
                        sendMouseEventCode(event, TerminalEmulator.MOUSE_LEFT_BUTTON_MOVED, true);
                        break;
                }
            }
        }

        mGestureRecognizer.onTouchEvent(event);
        return true;
    }

    /**
     * Whether Ctrl is held for this event - the hardware key's meta state, or the key bar's
     * sticky CTRL latch, which is how a phone without one presses it.
     */
    private boolean ctrlHeld(MotionEvent event) {
        return (event.getMetaState() & KeyEvent.META_CTRL_ON) != 0 || mClient.readControlKey();
    }

    @Override
    public boolean onKeyPreIme(int keyCode, KeyEvent event) {
        if (TERMINAL_VIEW_KEY_LOGGING_ENABLED)
            mClient.logInfo(LOG_TAG, "onKeyPreIme(keyCode=" + keyCode + ", event=" + event + ")");
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            cancelRequestAutoFill();
            if (isSelectingText()) {
                stopTextSelectionMode();
                return true;
            } else if (mClient.shouldBackButtonBeMappedToEscape()) {
                // Intercept back button to treat it as escape:
                switch (event.getAction()) {
                    case KeyEvent.ACTION_DOWN:
                        return onKeyDown(keyCode, event);
                    case KeyEvent.ACTION_UP:
                        return onKeyUp(keyCode, event);
                }
            }
        } else if (mClient.shouldUseCtrlSpaceWorkaround() &&
                   keyCode == KeyEvent.KEYCODE_SPACE && event.isCtrlPressed()) {
            /* ctrl+space does not work on some ROMs without this workaround.
               However, this breaks it on devices where it works out of the box. */
            return onKeyDown(keyCode, event);
        }
        return super.onKeyPreIme(keyCode, event);
    }

    /**
     * Key presses in software keyboards will generally NOT trigger this listener, although some
     * may elect to do so in some situations. Do not rely on this to catch software key presses.
     * Gboard calls this when shouldEnforceCharBasedInput() is disabled (InputType.TYPE_NULL) instead
     * of calling commitText(), with deviceId=-1. However, Hacker's Keyboard, OpenBoard, LG Keyboard
     * call commitText().
     *
     * This function may also be called directly without android calling it, like by
     * `TerminalExtraKeys` which generates a KeyEvent manually which uses {@link KeyCharacterMap#VIRTUAL_KEYBOARD}
     * as the device (deviceId=-1), as does Gboard. That would normally use mappings defined in
     * `/system/usr/keychars/Virtual.kcm`. You can run `dumpsys input` to find the `KeyCharacterMapFile`
     * used by virtual keyboard or hardware keyboard. Note that virtual keyboard device is not the
     * same as software keyboard, like Gboard, etc. Its a fake device used for generating events and
     * for testing.
     *
     * We handle shift key in `commitText()` to convert codepoint to uppercase case there with a
     * call to {@link Character#toUpperCase(int)}, but here we instead rely on getUnicodeChar() for
     * conversion of keyCode, for both hardware keyboard shift key (via effectiveMetaState) and
     * `mClient.readShiftKey()`, based on value in kcm files.
     * This may result in different behaviour depending on keyboard and android kcm files set for the
     * InputDevice for the event passed to this function. This will likely be an issue for non-english
     * languages since `Virtual.kcm` in english only by default or at least in AOSP. For both hardware
     * shift key (via effectiveMetaState) and `mClient.readShiftKey()`, `getUnicodeChar()` is used
     * for shift specific behaviour which usually is to uppercase.
     *
     * For fn key on hardware keyboard, android checks kcm files for hardware keyboards, which is
     * `Generic.kcm` by default, unless a vendor specific one is defined. The event passed will have
     * {@link KeyEvent#META_FUNCTION_ON} set. If the kcm file only defines a single character or unicode
     * code point `\\uxxxx`, then only one event is passed with that value. However, if kcm defines
     * a `fallback` key for fn or others, like `key DPAD_UP { ... fn: fallback PAGE_UP }`, then
     * android will first pass an event with original key `DPAD_UP` and {@link KeyEvent#META_FUNCTION_ON}
     * set. But this function will not consume it and android will pass another event with `PAGE_UP`
     * and {@link KeyEvent#META_FUNCTION_ON} not set, which will be consumed.
     *
     * Now there are some other issues as well, firstly ctrl and alt flags are not passed to
     * `getUnicodeChar()`, so modified key values in kcm are not used. Secondly, if the kcm file
     * for other modifiers like shift or fn define a non-alphabet, like { fn: '\u0015' } to act as
     * DPAD_LEFT, the `getUnicodeChar()` will correctly return `21` as the code point but action will
     * not happen because the `handleKeyCode()` function that transforms DPAD_LEFT to `\033[D`
     * escape sequence for the terminal to perform the left action would not be called since its
     * called before `getUnicodeChar()` and terminal will instead get `21 0x15 Negative Acknowledgement`.
     * The solution to such issues is calling `getUnicodeChar()` before the call to `handleKeyCode()`
     * if user has defined a custom kcm file, like done in POC mentioned in #2237. Note that
     * Hacker's Keyboard calls `commitText()` so don't test fn/shift with it for this function.
     * https://github.com/termux/termux-app/pull/2237
     * https://github.com/agnostic-apollo/termux-app/blob/terminal-code-point-custom-mapping/terminal-view/src/main/java/com/termux/view/TerminalView.java
     *
     * Key Character Map (kcm) and Key Layout (kl) files info:
     * https://source.android.com/devices/input/key-character-map-files
     * https://source.android.com/devices/input/key-layout-files
     * https://source.android.com/devices/input/keyboard-devices
     * AOSP kcm and kl files:
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/base/data/keyboards
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/base/packages/InputDevices/res/raw
     *
     * KeyCodes:
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/base/core/java/android/view/KeyEvent.java
     * https://cs.android.com/android/platform/superproject/+/master:frameworks/native/include/android/keycodes.h
     *
     * `dumpsys input`:
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/native/services/inputflinger/reader/EventHub.cpp;l=1917
     *
     * Loading of keymap:
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/native/services/inputflinger/reader/EventHub.cpp;l=1644
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/native/libs/input/Keyboard.cpp;l=41
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/native/libs/input/InputDevice.cpp
     * OVERLAY keymaps for hardware keyboards may be combined as well:
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/native/libs/input/KeyCharacterMap.cpp;l=165
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/native/libs/input/KeyCharacterMap.cpp;l=831
     *
     * Parse kcm file:
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/native/libs/input/KeyCharacterMap.cpp;l=727
     * Parse key value:
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/native/libs/input/KeyCharacterMap.cpp;l=981
     *
     * `KeyEvent.getUnicodeChar()`
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/base/core/java/android/view/KeyEvent.java;l=2716
     * https://cs.android.com/android/platform/superproject/+/master:frameworks/base/core/java/android/view/KeyCharacterMap.java;l=368
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/base/core/jni/android_view_KeyCharacterMap.cpp;l=117
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/native/libs/input/KeyCharacterMap.cpp;l=231
     *
     * Keyboard layouts advertised by applications, like for hardware keyboards via #ACTION_QUERY_KEYBOARD_LAYOUTS
     * Config is stored in `/data/system/input-manager-state.xml`
     * https://github.com/ris58h/custom-keyboard-layout
     * Loading from apps:
     * https://cs.android.com/android/platform/superproject/+/master:frameworks/base/services/core/java/com/android/server/input/InputManagerService.java;l=1221
     * Set:
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/base/core/java/android/hardware/input/InputManager.java;l=89
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/base/core/java/android/hardware/input/InputManager.java;l=543
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:packages/apps/Settings/src/com/android/settings/inputmethod/KeyboardLayoutDialogFragment.java;l=167
     * https://cs.android.com/android/platform/superproject/+/master:frameworks/base/services/core/java/com/android/server/input/InputManagerService.java;l=1385
     * https://cs.android.com/android/platform/superproject/+/master:frameworks/base/services/core/java/com/android/server/input/PersistentDataStore.java
     * Get overlay keyboard layout
     * https://cs.android.com/android/platform/superproject/+/master:frameworks/base/services/core/java/com/android/server/input/InputManagerService.java;l=2158
     * https://cs.android.com/android/platform/superproject/+/android-11.0.0_r40:frameworks/base/services/core/jni/com_android_server_input_InputManagerService.cpp;l=616
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (TERMINAL_VIEW_KEY_LOGGING_ENABLED)
            mClient.logInfo(LOG_TAG, "onKeyDown(keyCode=" + keyCode + ", isSystem()=" + event.isSystem() + ", event=" + event + ")");
        if (mEmulator == null) return true;
        if (isSelectingText()) {
            stopTextSelectionMode();
        }

        if (mClient.onKeyDown(keyCode, event, mTermSession)) {
            invalidate();
            return true;
        } else if (event.isSystem() && (!mClient.shouldBackButtonBeMappedToEscape() || keyCode != KeyEvent.KEYCODE_BACK)) {
            return super.onKeyDown(keyCode, event);
        } else if (event.getAction() == KeyEvent.ACTION_MULTIPLE && keyCode == KeyEvent.KEYCODE_UNKNOWN) {
            mTermSession.write(event.getCharacters());
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_LANGUAGE_SWITCH) {
            return super.onKeyDown(keyCode, event);
        }

        final int metaState = event.getMetaState();
        final boolean controlDown = event.isCtrlPressed() || mClient.readControlKey();
        final boolean leftAltDown = (metaState & KeyEvent.META_ALT_LEFT_ON) != 0 || mClient.readAltKey();
        final boolean shiftDown = event.isShiftPressed() || mClient.readShiftKey();
        final boolean rightAltDownFromEvent = (metaState & KeyEvent.META_ALT_RIGHT_ON) != 0;

        int keyMod = 0;
        if (controlDown) keyMod |= KeyHandler.KEYMOD_CTRL;
        if (event.isAltPressed() || leftAltDown) keyMod |= KeyHandler.KEYMOD_ALT;
        if (shiftDown) keyMod |= KeyHandler.KEYMOD_SHIFT;
        if (event.isNumLockOn()) keyMod |= KeyHandler.KEYMOD_NUM_LOCK;
        // https://github.com/termux/termux-app/issues/731
        if (!event.isFunctionPressed() && handleKeyCode(keyCode, keyMod)) {
            if (TERMINAL_VIEW_KEY_LOGGING_ENABLED) mClient.logInfo(LOG_TAG, "handleKeyCode() took key event");
            return true;
        }

        // Clear Ctrl since we handle that ourselves:
        int bitsToClear = KeyEvent.META_CTRL_MASK;
        if (rightAltDownFromEvent) {
            // Let right Alt/Alt Gr be used to compose characters.
        } else {
            // Use left alt to send to terminal (e.g. Left Alt+B to jump back a word), so remove:
            bitsToClear |= KeyEvent.META_ALT_ON | KeyEvent.META_ALT_LEFT_ON;
        }
        int effectiveMetaState = event.getMetaState() & ~bitsToClear;

        if (shiftDown) effectiveMetaState |= KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
        if (mClient.readFnKey()) effectiveMetaState |= KeyEvent.META_FUNCTION_ON;

        int result = event.getUnicodeChar(effectiveMetaState);
        if (TERMINAL_VIEW_KEY_LOGGING_ENABLED)
            mClient.logInfo(LOG_TAG, "KeyEvent#getUnicodeChar(" + effectiveMetaState + ") returned: " + result);
        if (result == 0) {
            return false;
        }

        int oldCombiningAccent = mCombiningAccent;
        if ((result & KeyCharacterMap.COMBINING_ACCENT) != 0) {
            // If entered combining accent previously, write it out:
            if (mCombiningAccent != 0)
                inputCodePoint(event.getDeviceId(), mCombiningAccent, controlDown, leftAltDown);
            mCombiningAccent = result & KeyCharacterMap.COMBINING_ACCENT_MASK;
        } else {
            if (mCombiningAccent != 0) {
                int combinedChar = KeyCharacterMap.getDeadChar(mCombiningAccent, result);
                if (combinedChar > 0) result = combinedChar;
                mCombiningAccent = 0;
            }
            inputCodePoint(event.getDeviceId(), result, controlDown, leftAltDown);
        }

        if (mCombiningAccent != oldCombiningAccent) invalidate();

        return true;
    }

    /** Send one already-decoded code point to the terminal, honouring the sticky modifiers. */
    void sendCodePointToTerminal(int codePoint) {
        // The soft keyboard's Enter arrives as text, not as a key event, so it never reaches
        // onKeyDown(). A finished shell waits for Enter there, so forward it.
        if (codePoint == '\r' || codePoint == '\n') {
            if (mClient.onKeyDown(KeyEvent.KEYCODE_ENTER,
                    new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER), mTermSession)) {
                return;
            }
        }
        inputCodePoint(KEY_EVENT_SOURCE_SOFT_KEYBOARD, codePoint, false, false);
    }

    public void inputCodePoint(int eventSource, int codePoint, boolean controlDownFromEvent, boolean leftAltDownFromEvent) {
        if (TERMINAL_VIEW_KEY_LOGGING_ENABLED) {
            mClient.logInfo(LOG_TAG, "inputCodePoint(eventSource=" + eventSource + ", codePoint=" + codePoint + ", controlDownFromEvent=" + controlDownFromEvent + ", leftAltDownFromEvent="
                + leftAltDownFromEvent + ")");
        }

        if (mTermSession == null) return;

        // Ensure cursor is shown when a key is pressed down like long hold on (arrow) keys
        if (mEmulator != null)
            mEmulator.setCursorBlinkState(true);

        final boolean controlDown = controlDownFromEvent || mClient.readControlKey();
        final boolean altDown = leftAltDownFromEvent || mClient.readAltKey();

        if (mClient.onCodePoint(codePoint, controlDown, mTermSession)) return;

        if (controlDown) {
            if (codePoint >= 'a' && codePoint <= 'z') {
                codePoint = codePoint - 'a' + 1;
            } else if (codePoint >= 'A' && codePoint <= 'Z') {
                codePoint = codePoint - 'A' + 1;
            } else if (codePoint == ' ' || codePoint == '2') {
                codePoint = 0;
            } else if (codePoint == '[' || codePoint == '3') {
                codePoint = 27; // ^[ (Esc)
            } else if (codePoint == '\\' || codePoint == '4') {
                codePoint = 28;
            } else if (codePoint == ']' || codePoint == '5') {
                codePoint = 29;
            } else if (codePoint == '^' || codePoint == '6') {
                codePoint = 30; // control-^
            } else if (codePoint == '_' || codePoint == '7' || codePoint == '/') {
                // "Ctrl-/ sends 0x1f which is equivalent of Ctrl-_ since the days of VT102"
                // - http://apple.stackexchange.com/questions/24261/how-do-i-send-c-that-is-control-slash-to-the-terminal
                codePoint = 31;
            } else if (codePoint == '8') {
                codePoint = 127; // DEL
            }
        }

        if (codePoint > -1) {
            // If not virtual or soft keyboard.
            if (eventSource > KEY_EVENT_SOURCE_SOFT_KEYBOARD) {
                // Work around bluetooth keyboards sending funny unicode characters instead
                // of the more normal ones from ASCII that terminal programs expect - the
                // desire to input the original characters should be low.
                switch (codePoint) {
                    case 0x02DC: // SMALL TILDE.
                        codePoint = 0x007E; // TILDE (~).
                        break;
                    case 0x02CB: // MODIFIER LETTER GRAVE ACCENT.
                        codePoint = 0x0060; // GRAVE ACCENT (`).
                        break;
                    case 0x02C6: // MODIFIER LETTER CIRCUMFLEX ACCENT.
                        codePoint = 0x005E; // CIRCUMFLEX ACCENT (^).
                        break;
                }
            }

            // If left alt, send escape before the code point to make e.g. Alt+B and Alt+F work in readline:
            mTermSession.writeCodePoint(altDown, codePoint);
        }
    }

    /** Input the specified keyCode if applicable and return if the input was consumed. */
    public boolean handleKeyCode(int keyCode, int keyMod) {
        // Ensure cursor is shown when a key is pressed down like long hold on (arrow) keys
        if (mEmulator != null)
            mEmulator.setCursorBlinkState(true);

        if (handleKeyCodeAction(keyCode, keyMod))
            return true;

        TerminalEmulator term = mTermSession.getEmulator();
        String code = KeyHandler.getCode(keyCode, keyMod, term.isCursorKeysApplicationMode(), term.isKeypadApplicationMode());
        if (code == null) return false;
        mTermSession.write(code);
        return true;
    }

    public boolean handleKeyCodeAction(int keyCode, int keyMod) {
        boolean shiftDown = (keyMod & KeyHandler.KEYMOD_SHIFT) != 0;

        switch (keyCode) {
            case KeyEvent.KEYCODE_PAGE_UP:
            case KeyEvent.KEYCODE_PAGE_DOWN:
                // shift+page_up and shift+page_down should scroll scrollback history instead of
                // scrolling command history or changing pages
                if (shiftDown) {
                    long time = SystemClock.uptimeMillis();
                    MotionEvent motionEvent = MotionEvent.obtain(time, time, MotionEvent.ACTION_DOWN, 0, 0, 0);
                    doScroll(motionEvent, keyCode == KeyEvent.KEYCODE_PAGE_UP ? -mEmulator.mRows : mEmulator.mRows);
                    motionEvent.recycle();
                    return true;
                }
        }

       return false;
    }

    /**
     * Called when a key is released in the view.
     *
     * @param keyCode The keycode of the key which was released.
     * @param event   A {@link KeyEvent} describing the event.
     * @return Whether the event was handled.
     */
    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (TERMINAL_VIEW_KEY_LOGGING_ENABLED)
            mClient.logInfo(LOG_TAG, "onKeyUp(keyCode=" + keyCode + ", event=" + event + ")");

        // Do not return for KEYCODE_BACK and send it to the client since user may be trying
        // to exit the activity.
        if (mEmulator == null && keyCode != KeyEvent.KEYCODE_BACK) return true;

        if (mClient.onKeyUp(keyCode, event)) {
            invalidate();
            return true;
        } else if (event.isSystem()) {
            // Let system key events through.
            return super.onKeyUp(keyCode, event);
        }

        return true;
    }

    /**
     * This is called during layout when the size of this view has changed. If you were just added to the view
     * hierarchy, you're called with the old values of 0.
     */
    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        if (mBackgroundImage != null) mBackgroundImage.setBounds(0, 0, w, h);
        if (mTexture != null) mTexture.setBounds(0, 0, w, h);
        updateSize();
        // The shader's resolution uniform is per size, so a rotation or a keyboard show
        // needs a fresh effect - the old one would sample outside the frame.
        mRetroEffect = null;
        mRetroEffectW = mRetroEffectH = 0;
        ensureRetroEffect();
    }

    /** Check if the terminal size in rows and columns should be updated. */
    public void updateSize() {
        int viewWidth = getWidth();
        int viewHeight = getHeight();
        if (viewWidth == 0 || viewHeight == 0 || mTermSession == null) return;

        // Set to 80 and 24 if you want to enable vttest.
        int newColumns = Math.max(4, (int) (viewWidth / mRenderer.mFontWidth));
        int newRows = Math.max(4, (viewHeight - mRenderer.mFontLineSpacingAndAscent) / mRenderer.mFontLineSpacing);

        if (mEmulator == null || (newColumns != mEmulator.mColumns || newRows != mEmulator.mRows)) {
            mTermSession.updateSize(newColumns, newRows, (int) mRenderer.getFontWidth(), mRenderer.getFontLineSpacing());
            mEmulator = mTermSession.getEmulator();
            mClient.onEmulatorSet();

            // Update mTerminalCursorBlinkerRunnable inner class mEmulator on session change
            if (mTerminalCursorBlinkerRunnable != null)
                mTerminalCursorBlinkerRunnable.setEmulator(mEmulator);
            else
                startTerminalCursorBlinkerIfConfigured();
            // A resized/new emulator starts with blinking off; see adoptEmulatorForCursorBlinker.
            adoptEmulatorForCursorBlinker();

            // Restore cached top row value if session/emulator was switched back from a
            // different session or after activity restart. The top row value also needs to be
            // maintained after opening/closing soft keyboard.
            int topRow = 0;
            if (mEmulator != null) {
                int rowsInHistory = mEmulator.getScreen().getActiveTranscriptRows();
                int cachedTopRow = mEmulator.getTopRow();
                if (cachedTopRow >= -rowsInHistory) {
                    topRow = cachedTopRow;
                }
            }
            setTopRow(topRow);

            scrollTo(0, 0);
            invalidate();
        }
    }

    /** Optional picture drawn behind the terminal; see TerminalBackground. */
    private Drawable mBackgroundImage;
    /** Optional retro pass over the finished frame; see RetroOverlay. */
    private io.github.crashedsystem.terminal.RetroOverlay mRetroOverlay;
    /** Set once per size: the shader's resolution uniform is the only thing that changes. */
    private android.graphics.RenderEffect mRetroEffect;
    private int mRetroEffectW, mRetroEffectH;

    /**
     * Turn the retro effect on or off.
     *
     * <p>On API 33+ this installs a {@link android.graphics.RenderEffect} on the view, so the
     * glow sees the rendered text rather than a guess at it. Below that, the overlay draws
     * dark scanline rows after the frame, which is the half of WT's effect that a software
     * Canvas can do.
     */
    public void setRetroOverlay(io.github.crashedsystem.terminal.RetroOverlay overlay) {
        mRetroOverlay = overlay;
        mRetroEffect = null;
        mRetroEffectW = mRetroEffectH = 0;
        if (overlay == null) {
            setRenderEffect(null);
        } else {
            ensureRetroEffect();
        }
        invalidate();
    }

    /** (Re)build the shader effect for the current size and cell height. */
    private void ensureRetroEffect() {
        if (mRetroOverlay == null) return;
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (mRetroEffect != null && w == mRetroEffectW && h == mRetroEffectH) return;
        // WT's "scale" is the UI scale - the text/UI zoom factor - and its scanline period is
        // that many pixels, so a 2x desktop gets a 2 px stripe. On a phone the exact analogue
        // is the display density (3.75 here), which yields a ~1 dp stripe. The cell height is
        // the tempting substitute and it is wrong: half a row is 22 px, a stripe you can read
        // across the room rather than the fine texture WT has.
        float scale = Math.max(1f, getResources().getDisplayMetrics().density);
        float sigma = 2f * scale;
        mRetroEffect = mRetroOverlay.effectFor(w, h, scale, sigma, mBackgroundImage != null);
        mRetroEffectW = w;
        mRetroEffectH = h;
        setRenderEffect(mRetroEffect);
    }

    public void setBackgroundImage(Drawable image) {
        mBackgroundImage = image;
        if (image != null) image.setBounds(0, 0, getWidth(), getHeight());
        // The retro strength depends on whether a picture is behind the text, so the shader
        // has to be rebuilt when that changes - a stale effect keeps the old depth.
        mRetroEffect = null;
        mRetroEffectW = mRetroEffectH = 0;
        if (mRetroOverlay != null) ensureRetroEffect();
        invalidate();
    }

    /**
     * How opaque the pane's own background is.
     *
     * <p>1 is a normal terminal: the scheme colour fills the view. Below 1 the caller is
     * compositing the terminal over something - this app's Mica backdrop - and the base colour
     * has to let that through or the material is painted over before anything else draws.
     *
     * <p>It cannot be done by giving the palette entry an alpha channel: the cell renderer
     * compares each cell's colour against the palette's background and, on any difference,
     * fills that cell with a rectangle. An alpha there makes every cell "different", which
     * draws the whole screen cell by cell and takes the material with it. The view's own fill
     * is the one place the value is read once and used once.
     */
    private float mBackgroundAlpha = 1f;

    /** 0..1. Set by the activity so the Mica backdrop shows through the pane. */
    public void setTerminalBackgroundAlpha(float alpha) {
        float clamped = Math.max(0f, Math.min(1f, alpha));
        if (clamped == mBackgroundAlpha) return;
        mBackgroundAlpha = clamped;
        invalidate();
    }

    /**
     * A texture painted over the pane's background and under the text.
     *
     * <p>Compositing the terminal over a backdrop does not work for a theme with a near-black
     * background, and this is the arithmetic that proves it: 87% of {@code #0f0f0f} over a
     * grain whose specks are 18-34 alpha leaves the speck about two 8-bit steps from the base,
     * which no panel shows. The material is invisible not because it is too weak but because
     * the pane is nearly opaque by nature - a terminal's background is not a translucent card.
     *
     * <p>So the grain is applied here instead, after the background and before the renderer:
     * the speck is drawn at full strength over the pane's own colour, and the text lands on top
     * of it. The terminal therefore has its exact scheme background, its exact contrast, and
     * still the texture - which is what a Mica card would look like if the card were the
     * window rather than a panel on it.
     */
    private android.graphics.drawable.Drawable mTexture;

    /** A drawable tiled over the background, under the text. Null clears it. */
    public void setTerminalTexture(android.graphics.drawable.Drawable texture) {
        mTexture = texture;
        if (texture != null) texture.setBounds(0, 0, getWidth(), getHeight());
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mEmulator == null) {
            canvas.drawColor(0XFF000000);
        } else {
            // The scheme's own background is the view's job: the renderer only fills cells
            // that differ from the default, so without this every theme sat on window black.
            int base = mEmulator.mColors.mCurrentColors[
                    com.termux.terminal.TextStyle.COLOR_INDEX_BACKGROUND];
            if (mBackgroundAlpha < 1f) {
                // Replaces the alpha byte only; the colour stays the scheme's, so the terminal
                // still has its own tint over the material rather than a hole in the window.
                base = (base & 0x00ffffff)
                        | (Math.round(255 * mBackgroundAlpha) << 24);
            }
            canvas.drawColor(base);
            // Texture over the background, under everything else: the text has to stay at the
            // scheme's full contrast, so nothing may be drawn over it.
            if (mTexture != null) mTexture.draw(canvas);
            if (mBackgroundImage != null) mBackgroundImage.draw(canvas);
            // render the terminal view and highlight any selected text
            int[] sel = mDefaultSelectors;
            if (mTextSelectionCursorController != null) {
                mTextSelectionCursorController.getSelectors(sel);
            }

            mRenderer.render(mEmulator, canvas, mTopRow, sel[0], sel[1], sel[2], sel[3]);
            drawFindHighlights(canvas);

            // render the text selection handles
            renderTextSelection();

            if (mRetroOverlay != null) {
                mRetroOverlay.draw(canvas, getWidth(), getHeight(),
                        Math.max(1f, getResources().getDisplayMetrics().density),
                        mBackgroundImage != null);
            }
        }
    }

    public TerminalSession getCurrentSession() {
        return mTermSession;
    }

    private CharSequence getText() {
        return mEmulator.getScreen().getSelectedText(0, mTopRow, mEmulator.mColumns, mTopRow + mEmulator.mRows);
    }

    public int getCursorX(float x) {
        return (int) (x / mRenderer.mFontWidth);
    }

    public int getCursorY(float y) {
        return (int) (((y - 40) / mRenderer.mFontLineSpacing) + mTopRow);
    }

    public int getPointX(int cx) {
        if (cx > mEmulator.mColumns) {
            cx = mEmulator.mColumns;
        }
        return Math.round(cx * mRenderer.mFontWidth);
    }

    public int getPointY(int cy) {
        return Math.round((cy - mTopRow) * mRenderer.mFontLineSpacing);
    }

    public int getTopRow() {
        return mTopRow;
    }

    /** Search matches, as {row, startColumn, endColumn}; null or empty when not searching. */
    private int[][] mFindHits;
    private int mFindCurrent = -1;

    /**
     * Draw the find bar's matches.
     *
     * <p>Columns, not character indices: the renderer works in cells, and a wide character
     * occupies two of them, so anything else would paint over the neighbouring text. The
     * current match is a solid amber and the rest a faint wash, which is the distinction that
     * makes "next" legible when several matches share a screen.
     *
     * <p>Painted after the renderer and before the retro overlay, so a scanline pass dims the
     * highlight with the text rather than leaving a bright rectangle on a dark frame.
     */
    public void setFindHighlights(int[][] hits, int current) {
        mFindHits = hits;
        mFindCurrent = current;
        invalidate();
    }

    public void clearFindHighlights() {
        mFindHits = null;
        mFindCurrent = -1;
        invalidate();
    }

    private void drawFindHighlights(Canvas canvas) {
        if (mFindHits == null || mFindHits.length == 0 || mEmulator == null) return;
        final float cellW = mRenderer.mFontWidth;
        final float lineH = mRenderer.mFontLineSpacing;
        final android.graphics.Paint p = new android.graphics.Paint();
        for (int i = 0; i < mFindHits.length; i++) {
            int[] hit = mFindHits[i];
            int row = hit[0] - mTopRow;
            if (row < 0 || hit[0] < mTopRow || row >= mEmulator.mRows) continue;
            // Both fills are heavily transparent: a match is drawn OVER the glyphs, so an
            // opaque rectangle hides the very text it is pointing at. The current match is
            // told apart by a drawn border rather than by being more solid.
            boolean current = i == mFindCurrent;
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(current ? 0x4dffb300 : 0x26ffd479);
            float left = hit[1] * cellW;
            float top = row * lineH;
            float right = hit[2] * cellW;
            float bottom = top + lineH;
            canvas.drawRect(left, top, right, bottom, p);
            if (current) {
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, cellW * 0.12f));
                p.setColor(0xffffb300);
                canvas.drawRect(left, top, right, bottom, p);
            }
        }
    }

    public void setTopRow(int topRow) {
        setTopRow(topRow, true);
    }

    public void setTopRow(int topRow, boolean updateEmulator) {
        mTopRow = topRow;
        if (updateEmulator && mEmulator != null) {
            mEmulator.setTopRow(mTopRow);
        }
    }



    /**
     * Define functions required for AutoFill API
     */
    @android.annotation.TargetApi(26)
    @Override
    public void autofill(AutofillValue value) {
        if (value.isText()) {
            mTermSession.write(value.getTextValue().toString());
        }

        resetAutoFill();
    }

    @android.annotation.TargetApi(26)
    @Override
    public int getAutofillType() {
        return mAutoFillType;
    }

    @android.annotation.TargetApi(26)
    @Override
    public String[] getAutofillHints() {
        return mAutoFillHints;
    }

    @android.annotation.TargetApi(26)
    @Override
    public AutofillValue getAutofillValue() {
        return AutofillValue.forText("");
    }

    @android.annotation.TargetApi(26)
    @Override
    public int getImportantForAutofill() {
        return mAutoFillImportance;
    }

    @android.annotation.TargetApi(26)
    private synchronized void resetAutoFill() {
        // Restore none type so that AutoFill UI isn't shown anymore.
        mAutoFillType = AUTOFILL_TYPE_NONE;
        mAutoFillImportance = IMPORTANT_FOR_AUTOFILL_NO;
        mAutoFillHints = new String[0];
    }

    public AutofillManager getAutoFillManagerService() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null;

        try {
            Context context = getContext();
            if (context == null) return null;
            return context.getSystemService(AutofillManager.class);
        } catch (Exception e) {
            mClient.logStackTraceWithMessage(LOG_TAG, "Failed to get AutofillManager service", e);
            return null;
        }
    }

    public boolean isAutoFillEnabled() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;

        try {
            AutofillManager autofillManager = getAutoFillManagerService();
            return autofillManager != null && autofillManager.isEnabled();
        } catch (Exception e) {
            mClient.logStackTraceWithMessage(LOG_TAG, "Failed to check if Autofill is enabled", e);
            return false;
        }
    }

    public synchronized void requestAutoFillUsername() {
        requestAutoFill(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? new String[]{View.AUTOFILL_HINT_USERNAME} :
                null);
    }

    public synchronized void requestAutoFillPassword() {
        requestAutoFill(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? new String[]{View.AUTOFILL_HINT_PASSWORD} :
            null);
    }

    public synchronized void requestAutoFill(String[] autoFillHints) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        if (autoFillHints == null || autoFillHints.length < 1) return;

        try {
            AutofillManager autofillManager = getAutoFillManagerService();
            if (autofillManager != null && autofillManager.isEnabled()) {
                // Update type that will be returned by `getAutofillType()` so that AutoFill UI is shown.
                mAutoFillType = AUTOFILL_TYPE_TEXT;
                // Update importance that will be returned by `getImportantForAutofill()` so that
                // AutoFill considers the view as important.
                mAutoFillImportance = IMPORTANT_FOR_AUTOFILL_YES;
                // Update hints that will be returned by `getAutofillHints()` for which to show AutoFill UI.
                mAutoFillHints = autoFillHints;
                autofillManager.requestAutofill(this);
            }
        } catch (Exception e) {
            mClient.logStackTraceWithMessage(LOG_TAG, "Failed to request Autofill", e);
        }
    }

    public synchronized void cancelRequestAutoFill() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        if (mAutoFillType == AUTOFILL_TYPE_NONE) return;

        try {
            AutofillManager autofillManager = getAutoFillManagerService();
            if (autofillManager != null && autofillManager.isEnabled()) {
                resetAutoFill();
                autofillManager.cancel();
            }
        } catch (Exception e) {
            mClient.logStackTraceWithMessage(LOG_TAG, "Failed to cancel Autofill request", e);
        }
    }





    /**
     * Set terminal cursor blinker rate. It must be between {@link #TERMINAL_CURSOR_BLINK_RATE_MIN}
     * and {@link #TERMINAL_CURSOR_BLINK_RATE_MAX}, otherwise it will be disabled.
     *
     * The {@link #setTerminalCursorBlinkerState(boolean, boolean)} must be called after this
     * for changes to take effect if not disabling.
     *
     * @param blinkRate The value to set.
     * @return Returns {@code true} if setting blinker rate was successfully set, otherwise [@code false}.
     */
    public synchronized boolean setTerminalCursorBlinkerRate(int blinkRate) {
        boolean result;

        // If cursor blinking rate is not valid
        if (blinkRate != 0 && (blinkRate < TERMINAL_CURSOR_BLINK_RATE_MIN || blinkRate > TERMINAL_CURSOR_BLINK_RATE_MAX)) {
            mClient.logError(LOG_TAG, "The cursor blink rate must be in between " + TERMINAL_CURSOR_BLINK_RATE_MIN + "-" + TERMINAL_CURSOR_BLINK_RATE_MAX + ": " + blinkRate);
            mTerminalCursorBlinkerRate = 0;
            result = false;
        } else {
            mClient.logVerbose(LOG_TAG, "Setting cursor blinker rate to " + blinkRate);
            mTerminalCursorBlinkerRate = blinkRate;
            result = true;
        }

        if (mTerminalCursorBlinkerRate == 0) {
            mClient.logVerbose(LOG_TAG, "Cursor blinker disabled");
            stopTerminalCursorBlinker();
        }
        // If the blinker is currently active, restart it so the new rate takes effect immediately.
        if (result && mTerminalCursorBlinkerActive && mTerminalCursorBlinkerRate > 0) {
            // Respect current emulator cursor enabled state when restarting.
            setTerminalCursorBlinkerState(true, true);
        }

        return result;
    }

    /**
     * Sets whether cursor blinker should be started or stopped. Cursor blinker will only be
     * started if {@link #mTerminalCursorBlinkerRate} does not equal 0 and is between
     * {@link #TERMINAL_CURSOR_BLINK_RATE_MIN} and {@link #TERMINAL_CURSOR_BLINK_RATE_MAX}.
     *
     * This should be called when the view holding this activity is resumed or stopped so that
     * cursor blinker does not run when activity is not visible. If you call this on onResume()
     * to start cursor blinking, then ensure that {@link #mEmulator} is set, otherwise wait for the
     * {@link TerminalViewClient#onEmulatorSet()} event after calling {@link #attachSession(TerminalSession)}
     * for the first session added in the activity since blinking will not start if {@link #mEmulator}
     * is not set, like if activity is started again after exiting it with double back press. Do not
     * call this directly after {@link #attachSession(TerminalSession)} since {@link #updateSize()}
     * may return without setting {@link #mEmulator} since width/height may be 0. Its called again in
     * {@link #onSizeChanged(int, int, int, int)}. Calling on onResume() if emulator is already set
     * is necessary, since onEmulatorSet() may not be called after activity is started after device
     * display timeout with double tap and not power button.
     *
     * It should also be called on the
     * {@link com.termux.terminal.TerminalSessionClient#onTerminalCursorStateChange(boolean)}
     * callback when cursor is enabled or disabled so that blinker is disabled if cursor is not
     * to be shown. It should also be checked if activity is visible if blinker is to be started
     * before calling this.
     *
     * It should also be called after terminal is reset with {@link TerminalSession#reset()} in case
     * cursor blinker was disabled before reset due to call to
     * {@link com.termux.terminal.TerminalSessionClient#onTerminalCursorStateChange(boolean)}.
     *
     * How cursor blinker starting works is by registering a {@link Runnable} with the looper of
     * the main thread of the app which when run, toggles the cursor blinking state and re-registers
     * itself to be called with the delay set by {@link #mTerminalCursorBlinkerRate}. When cursor
     * blinking needs to be disabled, we just cancel any callbacks registered. We don't run our own
     * "thread" and let the thread for the main looper do the work for us, whose usage is also
     * required to update the UI, since it also handles other calls to update the UI as well based
     * on a queue.
     *
     * Note that when moving cursor in text editors like nano, the cursor state is quickly
     * toggled `-> off -> on`, which would call this very quickly sequentially. So that if cursor
     * is moved 2 or more times quickly, like long hold on arrow keys, it would trigger
     * `-> off -> on -> off -> on -> ...`, and the "on" callback at index 2 is automatically
     * cancelled by next "off" callback at index 3 before getting a chance to be run. For this case
     * we log only if {@link #TERMINAL_VIEW_KEY_LOGGING_ENABLED} is enabled, otherwise would clutter
     * the log. We don't start the blinking with a delay to immediately show cursor in case it was
     * previously not visible.
     *
     * @param start If cursor blinker should be started or stopped.
     * @param startOnlyIfCursorEnabled If set to {@code true}, then it will also be checked if the
     *                                 cursor is even enabled by {@link TerminalEmulator} before
     *                                 starting the cursor blinker.
     */
    public synchronized void setTerminalCursorBlinkerState(boolean start, boolean startOnlyIfCursorEnabled) {
        // Stop any existing cursor blinker callbacks
        stopTerminalCursorBlinker();

        if (mEmulator == null) return;

        mEmulator.setCursorBlinkingEnabled(false);

        if (start) {
            // If cursor blinker is not enabled or is not valid
            if (mTerminalCursorBlinkerRate < TERMINAL_CURSOR_BLINK_RATE_MIN || mTerminalCursorBlinkerRate > TERMINAL_CURSOR_BLINK_RATE_MAX)
                return;
            // If cursor blinder is to be started only if cursor is enabled
            else if (startOnlyIfCursorEnabled && ! mEmulator.isCursorEnabled()) {
                if (TERMINAL_VIEW_KEY_LOGGING_ENABLED)
                    mClient.logVerbose(LOG_TAG, "Ignoring call to start cursor blinker since cursor is not enabled");
                return;
            }

            // Start cursor blinker runnable
            if (TERMINAL_VIEW_KEY_LOGGING_ENABLED)
                mClient.logVerbose(LOG_TAG, "Starting cursor blinker with the blink rate " + mTerminalCursorBlinkerRate);
            if (mTerminalCursorBlinkerHandler == null)
                mTerminalCursorBlinkerHandler = new Handler(Looper.getMainLooper());
            mTerminalCursorBlinkerRunnable = new TerminalCursorBlinkerRunnable(mEmulator);
            mEmulator.setCursorBlinkingEnabled(true);
            mTerminalCursorBlinkerRunnable.run();
            mTerminalCursorBlinkerActive = true;
        }
    }

    /**
     * Cancel the terminal cursor blinker callbacks
     */
    private void stopTerminalCursorBlinker() {
        if (mTerminalCursorBlinkerHandler != null && mTerminalCursorBlinkerRunnable != null) {
            if (TERMINAL_VIEW_KEY_LOGGING_ENABLED)
                mClient.logVerbose(LOG_TAG, "Stopping cursor blinker");
            mTerminalCursorBlinkerHandler.removeCallbacks(mTerminalCursorBlinkerRunnable);
        }
        mTerminalCursorBlinkerActive = false;
        mTerminalCursorBlinkerRunnable = null;
    }

    private class TerminalCursorBlinkerRunnable implements Runnable {

        private TerminalEmulator mEmulator;

        // Initialize with false so that initial blink state is visible after toggling
        boolean mCursorVisible = false;

        public TerminalCursorBlinkerRunnable(TerminalEmulator emulator) {
            mEmulator = emulator;
        }

        public void setEmulator(TerminalEmulator emulator) {
            mEmulator = emulator;
        }

        public void run() {
            try {
                if (mEmulator != null) {
                    // Toggle the blink state and then invalidate() the view so
                    // that onDraw() is called, which then calls TerminalRenderer.render()
                    // which checks with TerminalEmulator.shouldCursorBeVisible() to decide whether
                    // to draw the cursor or not
                    mCursorVisible = !mCursorVisible;
                    mEmulator.setCursorBlinkState(mCursorVisible);
                    invalidate();
                }
            } finally {
                // Use the current rate from the outer TerminalView so runtime changes take effect.
                int rate = TerminalView.this.mTerminalCursorBlinkerRate;
                if (mTerminalCursorBlinkerHandler != null && rate > 0) {
                    mTerminalCursorBlinkerHandler.postDelayed(this, rate);
                }
            }
        }
    }



    /**
     * Define functions required for text selection and its handles.
     */
    TextSelectionCursorController getTextSelectionCursorController() {
        if (mTextSelectionCursorController == null) {
            mTextSelectionCursorController = new TextSelectionCursorController(this);

            final ViewTreeObserver observer = getViewTreeObserver();
            if (observer != null) {
                observer.addOnTouchModeChangeListener(mTextSelectionCursorController);
            }
        }

        return mTextSelectionCursorController;
    }

    private void showTextSelectionCursors(MotionEvent event) {
        getTextSelectionCursorController().show(event);
    }

    private boolean hideTextSelectionCursors() {
        return getTextSelectionCursorController().hide();
    }

    private void renderTextSelection() {
        if (mTextSelectionCursorController != null)
            mTextSelectionCursorController.render();
    }

    public boolean isSelectingText() {
        if (mTextSelectionCursorController != null) {
            return mTextSelectionCursorController.isActive();
        } else {
            return false;
        }
    }

    /** Get the currently selected text if selecting. */
    public String getSelectedText() {
        if (isSelectingText() && mTextSelectionCursorController != null)
            return mTextSelectionCursorController.getSelectedText();
        else
            return null;
    }

    /** Get the selected text stored before "MORE" button was pressed on the context menu. */
    // nullable
    public String getStoredSelectedText() {
        return mTextSelectionCursorController != null ? mTextSelectionCursorController.getStoredSelectedText() : null;
    }

    /** Unset the selected text stored before "MORE" button was pressed on the context menu. */
    public void unsetStoredSelectedText() {
        if (mTextSelectionCursorController != null) mTextSelectionCursorController.unsetStoredSelectedText();
    }

    private ActionMode getTextSelectionActionMode() {
        if (mTextSelectionCursorController != null) {
            return mTextSelectionCursorController.getActionMode();
        } else {
            return null;
        }
    }

    public void startTextSelectionMode(MotionEvent event) {
        if (!requestFocus()) {
            return;
        }

        showTextSelectionCursors(event);
        mClient.copyModeChanged(isSelectingText());

        invalidate();
    }

    public void stopTextSelectionMode() {
        if (hideTextSelectionCursors()) {
            mClient.copyModeChanged(isSelectingText());
            invalidate();
        }
    }

    private void decrementYTextSelectionCursors(int decrement) {
        if (mTextSelectionCursorController != null) {
            mTextSelectionCursorController.decrementYTextSelectionCursors(decrement);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();

        if (mTextSelectionCursorController != null) {
            getViewTreeObserver().addOnTouchModeChangeListener(mTextSelectionCursorController);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();

        if (mTextSelectionCursorController != null) {
            // Might solve the following exception
            // android.view.WindowLeaked: Activity com.termux.app.TermuxActivity has leaked window android.widget.PopupWindow
            stopTextSelectionMode();

            getViewTreeObserver().removeOnTouchModeChangeListener(mTextSelectionCursorController);
            mTextSelectionCursorController.onDetached();
        }
    }



    /**
     * Define functions required for long hold toolbar.
     */
    private final Runnable mShowFloatingToolbar = new Runnable() {
        @android.annotation.TargetApi(23)
        @Override
        public void run() {
            if (getTextSelectionActionMode() != null) {
                getTextSelectionActionMode().hide(0);  // hide off.
            }
        }
    };

    @android.annotation.TargetApi(23)
    private void showFloatingToolbar() {
        if (getTextSelectionActionMode() != null) {
            int delay = ViewConfiguration.getDoubleTapTimeout();
            postDelayed(mShowFloatingToolbar, delay);
        }
    }

    @android.annotation.TargetApi(23)
    void hideFloatingToolbar() {
        if (getTextSelectionActionMode() != null) {
            removeCallbacks(mShowFloatingToolbar);
            getTextSelectionActionMode().hide(-1);
        }
    }

    public void updateFloatingToolbarVisibility(MotionEvent event) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && getTextSelectionActionMode() != null) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    hideFloatingToolbar();
                    break;
                case MotionEvent.ACTION_UP:  // fall through
                case MotionEvent.ACTION_CANCEL:
                    showFloatingToolbar();
            }
        }
    }

}
