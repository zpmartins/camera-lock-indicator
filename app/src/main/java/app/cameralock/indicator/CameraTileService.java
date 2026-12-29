package app.cameralock.indicator;

import android.annotation.SuppressLint;
import android.app.AppOpsManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * A Quick Settings button that is lit while the camera is unlocked. Tapping it opens the privacy
 * settings, because Android doesn't let normal apps change the switch themselves.
 *
 * <p>It reads the switch itself whenever the panel is open, so it also works while the status bar
 * icon is turned off.
 */
public class CameraTileService extends TileService {
    private static final String PREFS = "tile";
    private static final String KEY_ADDED = "added";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AppOpsManager.OnOpChangedListener listener =
            (op, packageName) -> handler.post(this::refresh);

    static ComponentName component(Context context) {
        return new ComponentName(context, CameraTileService.class);
    }

    static boolean isAdded(Context context) {
        return context.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_ADDED, false);
    }

    static void setAdded(Context context, boolean added) {
        context.getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit().putBoolean(KEY_ADDED, added).apply();
    }

    @Override
    public void onTileAdded() {
        setAdded(this, true);
    }

    @Override
    public void onTileRemoved() {
        setAdded(this, false);
    }

    @Override
    public void onStartListening() {
        getSystemService(AppOpsManager.class).startWatchingMode(CameraLock.OP, null, listener);
        refresh();
    }

    @Override
    public void onStopListening() {
        getSystemService(AppOpsManager.class).stopWatchingMode(listener);
    }

    @Override
    public void onDestroy() {
        getSystemService(AppOpsManager.class).stopWatchingMode(listener);
        super.onDestroy();
    }

    @Override
    // The replacement only exists on Android 14 and later, where it is used.
    @SuppressWarnings("deprecation")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    public void onClick() {
        Intent intent = CameraLock.read(this) == CameraLock.State.NO_PERMISSION
                ? new Intent(this, MainActivity.class)
                : new Intent(Settings.ACTION_PRIVACY_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 2, intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else {
            startActivityAndCollapse(intent);
        }
    }

    private void refresh() {
        Tile tile = getQsTile();
        if (tile == null) {
            return; // The panel closed in the meantime.
        }
        CameraLock.State state = CameraLock.read(this);
        boolean unlocked = state == CameraLock.State.UNLOCKED;
        tile.setState(unlocked ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setIcon(Icon.createWithResource(this,
                state == CameraLock.State.LOCKED
                        ? R.drawable.ic_camera_locked : R.drawable.ic_camera));
        tile.setLabel(getString(R.string.tile_label));
        tile.setSubtitle(getString(unlocked ? R.string.tile_unlocked
                : state == CameraLock.State.LOCKED
                        ? R.string.tile_locked : R.string.tile_unknown));
        tile.updateTile();
    }
}
