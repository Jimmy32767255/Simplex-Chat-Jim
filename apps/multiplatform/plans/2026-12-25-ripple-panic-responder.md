# Ripple (PanicKit) panic responder

## Goal

Let SimpleX Chat on Android register as a PanicKit responder so Ripple (or another PanicKit trigger
app) can trigger it in a panic situation. A trigger from the connected trigger app destroys all local
data immediately, with the same result as the home toolbar's destroy-all-data button after its
confirmation: databases and files are deleted, both passcodes removed, and the app returns to
onboarding.

## Decisions taken with the user

- **Immediate destruction, no confirmation.** The trigger must work without anyone operating the app;
  only the trigger app connection is the opt-in gate.
- **Only a connected trigger app may destroy data.** The destructiveness is gated by the PanicKit
  connection (the user connects the trigger app to SimpleX; the calling package is verified against
  the stored one), so other apps cannot forge a trigger.
- No confirmation dialog is shown for the panic signal; the confirmation stays only on the toolbar
  button.

## Implementation

1. `android/src/main/java/chat/simplex/app/PanicResponderActivity.kt` — an exported, invisible
   responder `Activity` (it cannot be `MainActivity`, which is `singleTask` and could not see the
   calling package):
   - `CONNECT`: stores the calling trigger package in private prefs (`panic_responder` /
     `trigger_package`), sends `DISCONNECT` to the previous trigger and `CONNECT` to the new one (the
     same handshake Ripple expects), returns `RESULT_OK`.
   - `DISCONNECT`: clears the trigger package when the sender matches.
   - `TRIGGER`: accepts only when the calling package equals the stored connected package
     (`panicTriggerAllowed`); then calls `destroyAllDataFromPanicSignal()` on a background coroutine
     and keeps the activity alive until the wipe finishes.
2. `common/.../views/helpers/DataDestruction.kt`:
   - `panicTriggerAllowed(callingPackage, connectedPackage)` — pure predicate.
   - `destroyAllDataFromPanicSignal()` — waits out `ctrlInitInProgress`, initializes the chat
     controller if the trigger cold-started the process and the controller is not ready yet, then runs
     the shared destruction body.
   - `destroyAllData()` and the panic path share `destroyAllDataSuspend()`. If deleting through the
     core fails, local database/files are still removed before the passcodes and state are cleared,
     so a broken core cannot leave data behind.
3. `android/src/main/AndroidManifest.xml` — declares the exported `PanicResponderActivity` with the
   `TRIGGER` filter (and `CONNECT`/`DISCONNECT`), a translucent no-title theme and
   `excludeFromRecents`; adds `<queries>` for CONNECT/DISCONNECT so the handshake can resolve Ripple.
4. Strings are not needed (the responder has no UI). No core, protocol or `AppSettings` change.
5. Test: `PanicResponderTest` covers the trigger-source predicate.

## Test plan

- `PanicResponderTest`: connected package accepted; other package rejected; no connected package
  rejected; empty/null caller rejected.
- `./gradlew :common:desktopTest` (desktop tests include the new predicate).
- `./gradlew :common:compileKotlinDesktop`, `:common:compileDebugKotlinAndroid` and
  `:android:compileFossDebugKotlin` pass.

## Limits / security notes

- PanicKit identifies the sender by package name (its own library has the same limitation: a fake app
  occupying the same package name is not detected). Only an app the user explicitly connected in
  the trigger app's UI can trigger destruction.
- The trigger is destructive only; an unconnected sender is ignored without destroying anything.
- The invisible activity uses a translucent theme (not `Theme.NoDisplay`) because it stays alive
  until the asynchronous wipe completes.
- The dedicated `panic_responder` preferences are Android-only and are not part of `AppSettings`.

## Affected documentation

- New `spec/services/panic-responder.md`; index entry in `spec/README.md`.
- `spec/architecture.md` source table (Android responder activity).
- `spec/impact.md` (PC52 and new source rows), `product/concepts.md` (PC52),
  `product/rules.md` (RULE-36), `product/README.md` (Data Management row),
  `product/views/chat-list.md` (Destroy All Data note), `TODO.md`.
