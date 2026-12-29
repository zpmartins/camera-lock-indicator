# Camera Unlock Indicator

Shows an icon in the Android status bar while the system **Camera access** switch
(Quick Settings, or Settings > Privacy) is on, so you can see that the camera is unlocked. There is
no icon while the camera is locked. Needs Android 12 or later.

- It needs the camera permission to read the switch, but never opens the camera.
  `CameraLock.java` explains why.
- It starts by itself when the device boots, before the first screen unlock, and after an app
  update. It then stays running as a foreground service. Allow it to run without battery limits
  when the app asks, so that the device doesn't stop it.
- It also has a Quick Settings button, "Camera", that is lit while the camera is unlocked. Add it
  from the app, or by editing the Quick Settings panel. Tapping it opens the privacy settings,
  because Android doesn't let normal apps change the switch.
- It is a normal app, not a system app. Android only treats apps in the device's own system image
  as system apps, which needs root or a custom system image. "Force stop" in Settings stops it
  until the app is opened again.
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
