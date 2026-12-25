# PanicKit (Ripple) Responder

## Overview

On Android, SimpleX Chat registers as a [PanicKit](https://github.com/guardianproject/PanicKit)
responder so a trigger app such as Ripple can wipe all local data in a panic situation. The responder
is an exported, invisible `Activity` (`PanicResponderActivity`) declared in the Android manifest
with intent filters for the three PanicKit actions:

| Action | Meaning |
|---|---|
| `info.guardianproject.panic.action.CONNECT` | Bind the calling trigger app to this responder |
| `info.guardianproject.panic.action.DISCONNECT` | Remove the connected trigger app |
| `info.guardianproject.panic.action.TRIGGER` | Wipe all local data (only from the connected trigger app) |

`MainActivity` is `singleTask`, which prevents an activity from learning the package of its caller;
the responder is therefore a separate activity whose default `standard` launch mode keeps
`getCallingActivity()` available.

## Connection

The connected trigger package is kept in the Android-private preferences `panic_responder` under
`trigger_package`. It is not part of `AppPreferences`/`AppSettings`.

- On `CONNECT`, the calling package (`callingActivity?.packageName`) is required. The responder stores
  it, returns `RESULT_OK`, and performs the PanicKit handshake: `DISCONNECT` to the previously stored
  trigger and `CONNECT` back to the new trigger, so the trigger app also records this responder as
  connected. Ripple's `onActivityResult` expects `RESULT_OK`.
- On `DISCONNECT`, the stored package is cleared only when the sender matches it.
- Resolution of the trigger app's `CONNECT`/`DISCONNECT` activities uses `<queries>` in the manifest
  (`info.guardianproject.panic.action.CONNECT` and `...DISCONNECT`).

<a id="triggerCheck"></a>
## Trigger check

`panicTriggerAllowed(callingPackage, connectedPackage)` in `DataDestruction.kt` is the pure check:
the caller package must be non-empty and equal to the connected package. A `TRIGGER` from any other
app (or when no trigger app is connected) is ignored and the activity finishes without touching
data. This mirrors PanicKit's rule that only connected trigger apps may request a destructive
response. As with PanicKit itself, the check is by package name (no signing-certificate pinning).

<a id="destruction"></a>
## Destruction

A valid trigger calls `destroyAllDataFromPanicSignal()` in `DataDestruction.kt`. It uses the same
destruction body as the home toolbar button (after that button's confirmation), with no dialog and
no delay:

1. Wait for `ctrlInitInProgress`; if the trigger cold-started the process and the controller is not
   initialized (`getChatCtrl() == -1L` or `chatDbStatus == null`), start `initChatController()` and
   wait for it.
2. Stop the chat engine if running, then call `deleteChatAsync()` (core `apiDeleteStorage` plus
   local cleanup). If the core call throws, the local databases/files and database key are still
   removed so a broken core cannot leave data behind.
3. Remove both passcodes (`ksAppPassword`, `ksSelfDestructPassword`), reset `selfDestruct`,
   `selfDestructDisplayName`, `performLA` and `chatStopped`, clear the current user/profile state,
   set `onboardingStage = Step1_SimpleXInfo`, close modals and alerts, and call
   `reinitChatController()`.

The activity uses a translucent no-title theme and stays alive until the wipe completes, then
finishes. Its `result` is `RESULT_OK`. Errors are logged; the toolbar button's error alert remains
the only UI feedback.

## Tests

`common/src/commonTest/kotlin/chat/simplex/app/PanicResponderTest.kt` covers `panicTriggerAllowed`
(connected package accepted; other package, no connected package and empty/null caller rejected).

## Source Files

| File | Purpose |
|---|---|
| `android/src/main/java/chat/simplex/app/PanicResponderActivity.kt` | Manifest-declared responder activity: connection handshake and trigger handling |
| `common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt` | `panicTriggerAllowed`, `destroyAllDataFromPanicSignal`, shared `destroyAllDataSuspend` |
| `android/src/main/AndroidManifest.xml` | Responder declaration, intent filters, `<queries>` |
