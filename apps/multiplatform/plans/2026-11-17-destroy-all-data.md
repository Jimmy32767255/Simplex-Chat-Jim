# Destroy all data from the chat list toolbar

## Problem

There is no one-step way to wipe everything the app stores locally. The existing paths are either
buried in Settings (**Database → Delete database**, which needs the chat to be stopped first), or
triggered by entering the self-destruct passcode at the lock screen — and that flow carries the
self-destruct passcode over as the new app passcode and creates a blank profile in place, so the user
never re-creates the profile deliberately.

The request: a destroy button in the home screen toolbar (the bar with the avatar, "Chats" and the
connection indicator), a second confirmation dialog on tap, and, on confirm, the destruction of all
data through the same core interface the self-destruct flow uses.

## Solution summary

Add a red delete-forever button at the trailing edge of `ChatListToolbar`. It appears only when a
profile exists and the chat engine is running. Tapping it opens a standard destructive
`AlertManager` confirmation; there is no countdown and no passcode entry, the confirmation is the
only gate. Confirming reuses the existing destruction primitives (`apiDeleteStorage()` through
`deleteChatAsync()`, `deleteChatDatabaseFilesAndState()`), removes both passcodes, resets the lock and
onboarding preferences, and re-initializes the controller on a fresh database, so the app lands on
onboarding and the profile and passcode are created from scratch.

## Technical design

- `views/helpers/DataDestruction.kt` (new):
  - `canDestroyData(chatRunning, profileCreated)` — pure predicate.
  - `destroyDataAvailable(m)` — reads `chatRunning` / `localUserCreated` from the model.
  - `showDestroyAllDataAlert()` — `AlertManager.showAlertDialog(destructive = true)`.
  - `destroyAllData()` — runs in `withLongRunningApi`: waits out `ctrlInitInProgress`, stops the chat
    engine, calls `deleteChatAsync()` (core `APIDeleteStorage` plus client-side file cleanup), removes
    `ksAppPassword` and `ksSelfDestructPassword`, resets `selfDestruct`, `selfDestructDisplayName`,
    `performLA` and `chatStopped`, clears the user/profile state, sets
    `onboardingStage = Step1_SimpleXInfo`, closes modals and alerts, and calls
    `reinitChatController()`. Errors surface as the `error_destroying_data` alert.
- `views/chatlist/ChatListView.kt`: the button is appended to `barButtons` inside the non-stopped
  branch, gated by `destroyDataAvailable(chatModel)`.
- Strings: `destroy_all_data`, `destroy_all_data_question`, `destroy_all_data_desc`,
  `destroy_all_data_confirm`, `error_destroying_data` (base + zh-rCN).
- No core (Haskell) change, no API change, no new stored preference, no change to `AppSettings` or
  the backup format. The action only reuses existing commands and cleanup helpers.

## Affected documentation

- `spec/client/chat-list.md` — new section 11 "Destroy All Data", toolbar tree line.
- `product/views/chat-list.md` — toolbar row and the "Destroy All Data" behaviour section.
- `product/rules.md` — new section 21, RULE-33.
- `product/concepts.md` — PC49.
- `product/README.md` — capability map row in Data Management.
- `spec/impact.md` — PC49 legend, `ChatListView.kt` row, new `DataDestruction.kt` row.
- `spec/README.md` — concept count.
- `TODO.md` — feature entry.

## Implementation steps

1. Add `DataDestruction.kt` with the predicate, dialog and wipe sequence.
2. Append the button to `ChatListToolbar` in `ChatListView.kt`.
3. Add the five strings to base and zh-rCN resources.
4. Add `DestroyDataTest.kt` covering `canDestroyData`.
5. Run `./gradlew :common:desktopTest` and `:common:compileDebugKotlinAndroid`.
6. Update spec/ and product/ documents and this plan; store the diff as a patch in `diff/`.

## Adversarial self-review

- *Can a half-destroyed state be left behind?* `destroyAllData()` catches every exception and shows an
  error; the database itself is removed by the core in one command, and the client-side cleanup is
  idempotent (`File.delete()` on missing files is a no-op). A failure leaves the app running; the
  user can retry.
- *Does any credential survive?* Both keychain items are removed and `performLA` is reset, so no
  stale passcode can lock the fresh state or match the old data. `chatStopped` is reset so the fresh
  database starts normally.
- *Can the button be reached in a state with nothing to destroy?* It is gated on a running engine and
  a created profile; onboarding and startup do not show it.
- *Does this conflict with the self-destruct passcode flow?* No: that flow keeps its own behaviour
  (self-destruct passcode becomes the new app passcode, blank profile created in place). RULE-33
  records the difference so future changes do not merge them.
- *Privacy/security:* no data leaves the device, no identifiers are added; the wipe is local only.
