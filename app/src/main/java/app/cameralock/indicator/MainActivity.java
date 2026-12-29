package app.cameralock.indicator;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.StatusBarManager;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

/** Shows the current state and the one-time setup steps. */
public class MainActivity extends Activity {
    private final AppOpsManager.OnOpChangedListener listener =
            (op, packageName) -> runOnUiThread(this::render);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        IndicatorService.createChannels(this);

        Switch enabled = findViewById(R.id.enabled);
        enabled.setChecked(IndicatorService.isEnabled(this));
        enabled.setOnCheckedChangeListener((view, checked) -> {
            IndicatorService.setEnabled(this, checked);
            render();
        });
        findViewById(R.id.open_privacy).setOnClickListener(
                view -> startActivity(new Intent(Settings.ACTION_PRIVACY_SETTINGS)));
        findViewById(R.id.allow_camera).setOnClickListener(view -> allowCamera());
        findViewById(R.id.allow_notifications).setOnClickListener(view -> openAppSettings());
        findViewById(R.id.allow_background).setOnClickListener(view -> allowBackground());
        findViewById(R.id.hide_monitor).setOnClickListener(
                view -> openChannelSettings(IndicatorService.CHANNEL_MONITOR));
        findViewById(R.id.add_tile).setOnClickListener(view -> addTile());

        if (savedInstanceState == null) {
            // Asks only for what isn't already granted or permanently refused.
            requestPermissions(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ? new String[] {
                            Manifest.permission.CAMERA, Manifest.permission.POST_NOTIFICATIONS}
                    : new String[] {Manifest.permission.CAMERA}, 0);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        getSystemService(AppOpsManager.class).startWatchingMode(CameraLock.OP, null, listener);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Also runs after the permission prompt closes, which reposts the notifications.
        if (IndicatorService.isEnabled(this)) {
            IndicatorService.startFromScreen(this);
        }
        render();
    }

    @Override
    protected void onStop() {
        getSystemService(AppOpsManager.class).stopWatchingMode(listener);
        super.onStop();
    }

    private void render() {
        boolean supported = CameraLock.isSupported(this);
        CameraLock.State state = CameraLock.read(this);
        boolean locked = state == CameraLock.State.LOCKED;
        boolean hasPermission = state != CameraLock.State.NO_PERMISSION;
        ((ImageView) findViewById(R.id.state_icon)).setImageResource(
                locked ? R.drawable.ic_camera_locked : R.drawable.ic_camera);
        ((TextView) findViewById(R.id.state)).setText(
                locked ? R.string.state_locked
                        : !supported ? R.string.state_unsupported
                        : hasPermission ? R.string.state_unlocked : R.string.state_unknown);
        findViewById(R.id.step_camera).setVisibility(hasPermission ? View.GONE : View.VISIBLE);

        boolean enabled = IndicatorService.isEnabled(this);
        boolean canShow = canShowIcon();
        findViewById(R.id.step_notifications).setVisibility(
                enabled && !canShow ? View.VISIBLE : View.GONE);
        findViewById(R.id.step_background).setVisibility(
                enabled && !getSystemService(PowerManager.class)
                        .isIgnoringBatteryOptimizations(getPackageName())
                        ? View.VISIBLE : View.GONE);
        findViewById(R.id.step_monitor).setVisibility(
                enabled && canShow && isChannelOn(IndicatorService.CHANNEL_MONITOR)
                        ? View.VISIBLE : View.GONE);
        // Before Android 13 an app can't ask, but the button can be added by editing the panel.
        findViewById(R.id.step_tile).setVisibility(
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        && !CameraTileService.isAdded(this) ? View.VISIBLE : View.GONE);
    }

    private boolean canShowIcon() {
        return getSystemService(NotificationManager.class).areNotificationsEnabled()
                && isChannelOn(IndicatorService.CHANNEL_UNLOCKED);
    }

    private boolean isChannelOn(String id) {
        NotificationChannel channel =
                getSystemService(NotificationManager.class).getNotificationChannel(id);
        return channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    private void allowCamera() {
        if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            requestPermissions(new String[] {Manifest.permission.CAMERA}, 0);
        } else {
            // Android no longer shows the prompt after two refusals.
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)));
        }
    }

    private void allowBackground() {
        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.fromParts("package", getPackageName(), null)));
    }

    private void addTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        getSystemService(StatusBarManager.class).requestAddTileService(
                CameraTileService.component(this), getString(R.string.tile_label),
                Icon.createWithResource(this, R.drawable.ic_camera), getMainExecutor(),
                result -> {
                    if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
                            || result
                            == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                        CameraTileService.setAdded(this, true);
                        render();
                    }
                });
    }

    private void openAppSettings() {
        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }

    private void openChannelSettings(String channel) {
        startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                .putExtra(Settings.EXTRA_CHANNEL_ID, channel));
    }
}
