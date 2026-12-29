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

## Signing keys

Android only installs an update over the current app if both are signed with the same key. The
keys are not in this repository.

To build an update for a published version, copy `release.keystore` and `release.properties` into
`app/` first. Git ignores them there. Without them, `gradle assembleRelease` still works but signs
with the debug key, and the result only installs after the published app is uninstalled.

`release.properties` holds `storePassword`, `keyAlias` and `keyPassword`. Keep a backup of both
files: if the key is lost, no update can be installed over the published app.
