package app.cameralock.indicator;

import android.app.AppOpsManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;

import java.util.List;

/** Stays running and shows the "camera unlocked" status bar icon while camera access is on. */
public class IndicatorService extends Service {
    static final String CHANNEL_UNLOCKED = "camera_unlocked";
    static final String CHANNEL_MONITOR = "monitor";

    private static final int ID_MONITOR = 1;
    private static final int ID_STATE = 2;
    private static final String PREFS = "settings";
    private static final String KEY_ENABLED = "enabled";

    private final Handler handler = new Handler(Looper.getMainLooper());
    // Called on a binder thread, with a null package name when the switch changes.
    private final AppOpsManager.OnOpChangedListener listener =
            (op, packageName) -> handler.post(this::refresh);

    private boolean destroyed;

    static boolean isEnabled(Context context) {
        return settings(context).getBoolean(KEY_ENABLED, true);
    }

    /** Kept in storage that can be read before the first screen unlock after a reboot. */
    private static SharedPreferences settings(Context context) {
        return context.createDeviceProtectedStorageContext()
                .getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    /** Version 1.0 kept the settings in the normal storage. */
    static void migrateSettings(Context context) {
        context.createDeviceProtectedStorageContext().moveSharedPreferencesFrom(context, PREFS);
    }

    static void setEnabled(Context context, boolean enabled) {
        settings(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
        if (enabled) {
            startFromScreen(context);
        } else {
            context.stopService(new Intent(context, IndicatorService.class));
        }
    }

    /**
     * For use while the app is on screen. A plain start is allowed there, and unlike a foreground
     * start it can't crash the app if a busy device is slow to run the service.
     */
    static void startFromScreen(Context context) {
        context.startService(new Intent(context, IndicatorService.class));
    }

    static void startFromBackground(Context context) {
        context.startForegroundService(new Intent(context, IndicatorService.class));
    }

    static void createChannels(Context context) {
        NotificationChannel unlocked = new NotificationChannel(CHANNEL_UNLOCKED,
                context.getString(R.string.channel_unlocked), NotificationManager.IMPORTANCE_LOW);
        unlocked.setDescription(context.getString(R.string.channel_unlocked_description));
        unlocked.setShowBadge(false);

        NotificationChannel monitor = new NotificationChannel(CHANNEL_MONITOR,
                context.getString(R.string.channel_monitor), NotificationManager.IMPORTANCE_LOW);
        monitor.setDescription(context.getString(R.string.channel_monitor_description));
        monitor.setShowBadge(false);

        NotificationManager notifications = context.getSystemService(NotificationManager.class);
        notifications.createNotificationChannels(List.of(unlocked, monitor));
        notifications.deleteNotificationChannel("camera_locked"); // Used by version 1.0.
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannels(this);
        getSystemService(AppOpsManager.class).startWatchingMode(CameraLock.OP, null, listener);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID_MONITOR, monitorNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(ID_MONITOR, monitorNotification());
        }
        refresh();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        destroyed = true;
        getSystemService(AppOpsManager.class).stopWatchingMode(listener);
        getSystemService(NotificationManager.class).cancel(ID_STATE);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void refresh() {
        if (destroyed) {
            return;
        }
        NotificationManager notifications = getSystemService(NotificationManager.class);
        switch (CameraLock.read(this)) {
            case UNLOCKED:
                notifications.notify(ID_STATE, unlockedNotification());
                break;
            case NO_PERMISSION:
                // Android can take the permission back from apps that are rarely opened. Say so,
                // because a missing icon would look like a locked camera.
                notifications.notify(ID_STATE, permissionNotification());
                break;
            default:
                notifications.cancel(ID_STATE);
        }
    }

    private Notification unlockedNotification() {
        PendingIntent openPrivacy = PendingIntent.getActivity(this, 0,
                new Intent(Settings.ACTION_PRIVACY_SETTINGS), PendingIntent.FLAG_IMMUTABLE);
        // Android 14 and later let people swipe ongoing notifications away. Put it back if the
        // camera is still unlocked, so that the icon can be trusted.
        PendingIntent onDismissed = PendingIntent.getForegroundService(this, 0,
                new Intent(this, IndicatorService.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_UNLOCKED)
                .setSmallIcon(R.drawable.ic_camera)
                .setContentTitle(getString(R.string.unlocked_title))
                .setContentText(getString(R.string.unlocked_text))
                .setContentIntent(openPrivacy)
                .setDeleteIntent(onDismissed)
                .setOngoing(true)
                .setShowWhen(false)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                // Its own group, or Android may merge it with the monitor and hide the icon.
                .setGroup(CHANNEL_UNLOCKED)
                .build();
    }

    private Notification permissionNotification() {
        return new Notification.Builder(this, CHANNEL_UNLOCKED)
                .setSmallIcon(R.drawable.ic_monitor)
                .setContentTitle(getString(R.string.permission_title))
                .setContentText(getString(R.string.permission_text))
                .setContentIntent(openApp())
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setGroup(CHANNEL_UNLOCKED)
                .build();
    }

    private PendingIntent openApp() {
        return PendingIntent.getActivity(this, 1,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification monitorNotification() {
        return new Notification.Builder(this, CHANNEL_MONITOR)
                .setSmallIcon(R.drawable.ic_monitor)
                .setContentTitle(getString(R.string.monitor_title))
                .setContentText(getString(R.string.monitor_text))
                .setContentIntent(openApp())
                .setOngoing(true)
                .setShowWhen(false)
                .setGroup(CHANNEL_MONITOR)
                .build();
    }
}
