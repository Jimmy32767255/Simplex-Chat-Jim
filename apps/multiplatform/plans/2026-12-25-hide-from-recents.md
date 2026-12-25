# Hide the app from the task switcher

## Goal

Add a switch under Settings -> Your privacy -> Device ("Don't show in task switcher") with the
requested explanation below it. When the app is not protected with `FLAG_SECURE`, Android keeps the
last frame of the app as its Recents preview; hiding the task from the task switcher removes that
leak and makes it harder for a reviewer to see that SimpleX Chat is installed.

## Implementation

1. `model/SimpleXAPI.kt`: new `AppPreferences.privacyHideFromRecents`
   (`"PrivacyHideFromRecents"`, default `false`) and an `AppSettings.privacyHideFromRecents` field
   (export when changed, import, defaults, current).
2. `common/src/androidMain/.../platform/Recents.android.kt`: `applyHideFromRecents(activity, hide)`
   finds the current task in `ActivityManager.appTasks` (`taskInfo.taskId == activity.taskId`) and
   calls `setExcludeFromRecents(hide)`; on Android 13+ it also calls
   `setRecentsScreenshotEnabled(!hide)`.
3. `MainActivity`: applies the preference on startup and on resume, so a persisted setting is honored
   on every launch.
4. `PrivacySettings.android.kt`: adds the switch (icon `ic_task`) in the Device section below
   "Protect app screen", calls `applyHideFromRecents` when toggled, and renders
   `hide_from_recents_footer` under the section.
5. Strings `hide_from_recents` and `hide_from_recents_footer` in base and zh-rCN (the footer is the
   exact explanation requested by the user). Test `HideFromRecentsTest` checks the default and the
   `AppSettings` export behavior.

## Decisions and limits

- Android-only: the switch is in the Android `PrivacyDeviceSection`; Desktop has no task switcher.
- Hiding a task and blocking screenshots (`Protect app screen`) stay independent: turning this on does
  not set `FLAG_SECURE`, and turning Protect app screen off does not turn this on.
- While the switch is on the task is not shown in Recents; turning it off restores the normal task
  entry. No core or protocol change.

## Affected documentation

- New `spec/client/privacy.md`; `spec/README.md`, `spec/state.md`, `spec/impact.md`.
- `product/views/settings.md`, `product/rules.md` (RULE-38), `product/concepts.md` (PC54),
  `product/README.md`, `TODO.md`.
