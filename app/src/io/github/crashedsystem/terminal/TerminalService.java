package io.github.crashedsystem.terminal;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/**
 * Keeps the terminal process out of Android's freezer.
 *
 * The reported bug - "the terminal dies when idle" - was measured, not guessed. With fterm in
 * the background, `dumpsys activity processes` reports:
 *
 *     isFrozen=true   curProcState=16 (CACHED_EMPTY)
 *
 * Android 12+ freezes cached app processes (SIGSTOP). A frozen process stops reading its
 * socket, so the daemon sees a silent client, and on return the socket is a corpse. A ping and
 * a read timeout (already in {@link com.termux.terminal.SocketTransport}) make the client
 * *notice* a dead link; they cannot stop it dying.
 *
 * A foreground service is the platform's own answer: `startForeground()` moves the process out
 * of CACHED and it is never frozen. That is exactly what Termux itself does, and why its
 * session survives.
 *
 * The notification is also the terminal's status surface: it names the connected daemon and
 * gives a way back into the app. It is `ongoing` and low-priority, so it stays in the shade
 * without a sound.
 */
public final class TerminalService extends Service {

    private static final String CHANNEL_ID = "terminal.session";
    private static final int NOTIFICATION_ID = 1001;

    /**
     * {@code ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE}, spelled out.
     *
     * <p>Constant inlined as a literal so this file still compiles against an older android.jar:
     * the value is part of the API 34 surface, but the bit is simply ignored by older platforms,
     * where the manifest attribute is what Android reads.
     */
    private static final int FGS_TYPE_SPECIAL_USE = 1 << 30;

    /** Start (or keep) the service. Idempotent. */
    static void start(Context context) {
        Intent intent = new Intent(context, TerminalService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (Throwable ignored) {
            // A foreground service can be refused right after boot or in the background;
            // the terminal still works, it is just freezable.
        }
    }

    static void stop(Context context) {
        try {
            context.stopService(new Intent(context, TerminalService.class));
        } catch (Throwable ignored) {
        }
    }

    /** Update the notification's text, e.g. after connecting or when the shell exits. */
    /**
     * Repaint the foreground notification's title and text.
     *
     * <p>{@code setOnlyAlertOnce} only suppresses the announcement when the same
     * {@code Notification} is handed to {@code notify()} twice; a freshly built one is a new
     * notification as far as the system is concerned, and every tab switch announced itself
     * again. So the object is built once and kept, and later updates reuse it - which is also
     * why the title and text are set on it rather than passed to the builder.
     */
    private static final Object sLock = new Object();
    private static Notification sNotification;

    static void update(Context context, String title, String text) {
        try {
            NotificationManager nm =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            synchronized (sLock) {
                if (sNotification == null || Build.VERSION.SDK_INT < 23) {
                    sNotification = build(context, title, text);
                } else {
                    // Same id, same object: the system treats this as an update, which is what
                    // setOnlyAlertOnce is written to suppress.
                    sNotification = rebuild(context, sNotification, title, text);
                }
                nm.notify(NOTIFICATION_ID, sNotification);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * A copy of {@code base} with a new title and text.
     *
     * <p>{@link Notification.Builder#recoverBuilder} carries every field forward, so the
     * channel, the pending intent and the ongoing flag stay as the service set them. Below
     * API 24 there is no recoverBuilder, and the caller builds a new one instead - the
     * announcement is a minor cost on those releases.
     */
    private static Notification rebuild(Context context, Notification base, String title,
                                        String text) {
        try {
            Notification.Builder b = Notification.Builder.recoverBuilder(context, base);
            b.setContentTitle(title).setContentText(text).setOnlyAlertOnce(true);
            return b.build();
        } catch (Throwable t) {
            return build(context, title, text);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel(this);
        Notification n = build(this, getString(R.string.app_name), io.github.crashedsystem.terminal.AppStrings.s(io.github.crashedsystem.terminal.R.string.i18n_0377));
        synchronized (sLock) {
            sNotification = n;
        }
        if (Build.VERSION.SDK_INT >= 34) {
            // The type is declared in the manifest too; passing it here is what Android 14+
            // asks for explicitly, and it is what makes the specialUse exemption checkable.
            startForeground(NOTIFICATION_ID, n, FGS_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, n);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // START_STICKY: if the system does kill the process under memory pressure, the
        // service is restarted - the daemon still owns the shell, so the app reattaches.
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        // The channel is deleted and recreated, not merely created.
        //
        // createNotificationChannel does nothing to a channel that already exists, so every
        // setting above is frozen at whatever the first install of the app wrote. On this
        // device the channel survived several reinstalls with a setting that re-announced
        // every update - which is why setOnlyAlertOnce on the notification did not stop the
        // status bar flashing on every tab switch: the channel was allowed to alert, and a
        // channel outranks the notification.
        //
        // Deleting first means the definition below is the one in effect. The cost is that a
        // user who had customised this channel loses that; it is a status line with no sound,
        // so there is nothing to customise.
        nm.deleteNotificationChannel(CHANNEL_ID);

        // LOW: no sound, no heads-up. MIN would hide it from the shade entirely, and a
        // foreground service's notification is the one place the app says what it is doing.
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, context.getString(R.string.notify_channel_session),
                NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.setBypassDnd(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
        nm.createNotificationChannel(ch);
    }

    private static Notification build(Context context, String title, String text) {
        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pendingFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent content =
                PendingIntent.getActivity(context, 0, open, pendingFlags);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);

        b.setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_notify_terminal)
                .setContentIntent(content)
                .setOngoing(true)
                // Title and text change on every tab switch. Without this, each update is a
                // fresh notification: it re-enters the shade, the app name flashes in the
                // status bar, and on OneUI it briefly scrolls the ticker. The row still
                // updates - "alert once" suppresses the announcement, not the content.
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setPriority(Notification.PRIORITY_LOW);

        if (Build.VERSION.SDK_INT >= 26) b.setChannelId(CHANNEL_ID);
        return b.build();
    }
}
