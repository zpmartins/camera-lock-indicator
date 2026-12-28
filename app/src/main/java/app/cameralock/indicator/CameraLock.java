package app.cameralock.indicator;

import android.Manifest;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.SensorPrivacyManager;
import android.os.Process;

/**
 * Reads the system "Camera access" switch.
 *
 * <p>Android has no public API for apps to read the switch. While it is off, though, the system
 * restricts the camera app-op for every app, and an app may check its own op. Without the CAMERA
 * permission that op always reads "ignored", so the app needs the permission to tell the
 * difference. It never opens the camera.
 */
final class CameraLock {
    enum State { LOCKED, UNLOCKED, NO_PERMISSION }

    static final String OP = AppOpsManager.OPSTR_CAMERA;

    private CameraLock() {}

    static State read(Context context) {
        if (context.checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            return State.NO_PERMISSION;
        }
        // The raw mode is needed: the evaluated one is also "ignored" whenever this app is in
        // the background.
        int mode = context.getSystemService(AppOpsManager.class)
                .unsafeCheckOpRawNoThrow(OP, Process.myUid(), context.getPackageName());
        return mode == AppOpsManager.MODE_IGNORED ? State.LOCKED : State.UNLOCKED;
    }

    /** Whether this device has a "Camera access" switch at all. */
    static boolean isSupported(Context context) {
        SensorPrivacyManager manager = context.getSystemService(SensorPrivacyManager.class);
        return manager != null
                && manager.supportsSensorToggle(SensorPrivacyManager.Sensors.CAMERA);
    }
}
