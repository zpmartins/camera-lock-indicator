# Camera Lock Indicator

Shows an icon in the Android status bar while the system **Camera access** switch
(Quick Settings, or Settings > Privacy) is off. Needs Android 12 or later.

- It needs the camera permission to read the switch, but never opens the camera.
  `CameraLock.java` explains why.
- It starts again after a reboot or an app update.
- Android requires a second, permanent notification for an app that keeps watching in the
  background. Turn off the "Background monitor" notification category to hide it.
- Android 12 only: because of a bug in Android 12 itself, the state can be wrong right after a
  reboot until the camera switch is used once.

Build: `gradle assembleRelease`. The APK is written to `app/build/outputs/apk/release/`.
For a debuggable build, use `gradle assembleDebug`.

## Signing key

Android only installs an update over the current app if both are signed with the same key. The
key is not in this repository. To build an update for a device that already has the app, copy
the original `debug.keystore` into `app/` first. Git ignores it there.

Without that file the build still works, but it is signed with your computer's own debug key. To
install it, uninstall the existing app first.
