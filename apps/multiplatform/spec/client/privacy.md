# Privacy Settings

## Overview

`PrivacySettingsView` (`views/usersettings/PrivacySettings.kt`) contains the platform-specific
`PrivacyDeviceSection` plus the chats, files and more-privacy sections. The Android
`PrivacyDeviceSection` (`views/usersettings/PrivacySettings.android.kt`) holds SimpleX Lock,
"Protect app screen" (`privacyProtectScreen`) and the task-switcher switch described below.

<a id="hide-from-recents"></a>
## Hide from the task switcher

Settings -> Your privacy -> Device shows the **Don't show in task switcher** switch, backed by
`AppPreferences.privacyHideFromRecents` (`"PrivacyHideFromRecents"`, default `false`). Its footer
explains why it exists: when "Protect app screen" is off, Android keeps the app's last frame as the
Recents preview after it is sent to the background; hiding the task fixes that leak and makes it
harder for a reviewer to discover that SimpleX Chat is installed.

- `applyHideFromRecents(activity, hide)` in
  `common/src/androidMain/kotlin/chat/simplex/common/platform/Recents.android.kt`:
  finds the activity's task in `ActivityManager.appTasks` by `taskId` and calls
  `setExcludeFromRecents(hide)`. On Android 13+ (`TIRAMISU`) it also calls
  `setRecentsScreenshotEnabled(!hide)`, so the Recents screenshot is disabled even where a task can
  still be inspected.
- `MainActivity` applies the preference on `onCreate` and `onResume`; toggling the switch in
  `PrivacySettings.android.kt` sets the preference and applies it to the current task immediately.
- The setting is exported in `AppSettings.privacyHideFromRecents` (only when it differs from the
  default) and applied on import. It does not set `FLAG_SECURE`; screenshot protection remains the
  separate `privacyProtectScreen` switch. The Haskell core and protocol are untouched.

### Tests

`common/src/commonTest/kotlin/chat/simplex/app/HideFromRecentsTest.kt`: default is off; the value is
exported only when changed from the default.

### Source files

| File | Purpose |
|---|---|
| `common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt` | `AppPreferences.privacyHideFromRecents`, `AppSettings.privacyHideFromRecents` |
| `common/src/androidMain/kotlin/chat/simplex/common/platform/Recents.android.kt` | `applyHideFromRecents` |
| `android/src/main/java/chat/simplex/app/MainActivity.kt` | Applies the preference on create/resume |
| `common/src/androidMain/kotlin/chat/simplex/common/views/usersettings/PrivacySettings.android.kt` | Switch and footer in the Device section |
| `common/src/commonMain/moko-resources/{base,zh-rCN}/strings.xml` | `hide_from_recents`, `hide_from_recents_footer` |
