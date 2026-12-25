# Business Rules -- SimpleX Chat (Android & Desktop, Kotlin Multiplatform)

This document specifies invariants enforced by the Android and Desktop (Kotlin/Compose Multiplatform) clients.

---

## Table of Contents

1. [Security (RULE-01 through RULE-05)](#1-security)
2. [Message Integrity (RULE-06 through RULE-09)](#2-message-integrity)
3. [Group Integrity (RULE-10 through RULE-13)](#3-group-integrity)
4. [File Transfer (RULE-14 through RULE-15)](#4-file-transfer)
5. [Notification Delivery (RULE-16 through RULE-17)](#5-notification-delivery)
6. [Call Integrity (RULE-18)](#6-call-integrity)
7. [Network Configuration (RULE-19)](#7-network-configuration)
8. [Profile Images (RULE-20)](#8-profile-images)
9. [Connection Status Display (RULE-21)](#9-connection-status-display)
10. [Network Status Dot (RULE-22)](#10-network-status-dot)
11. [Servers Import and Export (RULE-23)](#11-servers-import-and-export)
12. [Group Connection Rate in the Chat List (RULE-24)](#12-group-connection-rate-in-the-chat-list)
13. [Chat List Order (RULE-25)](#13-chat-list-order)
14. [Copy Selected Messages (RULE-26)](#14-copy-selected-messages)
15. [Time Format (RULE-27)](#15-time-format)
16. [Range Selection (RULE-28)](#16-range-selection)
17. [Rainbow Mode (RULE-29)](#17-rainbow-mode)
18. [Message Preview (RULE-30)](#18-message-preview)
19. [Chat Translation (RULE-31)](#19-chat-translation)
20. [Desktop Storage Folders (RULE-32)](#20-desktop-storage-folders)
21. [Destroy All Data (RULE-33)](#21-destroy-all-data)
22. [Interface Font (RULE-34)](#22-interface-font)
23. [Chat History Export (RULE-35)](#23-chat-history-export)
24. [Ripple / PanicKit Responder (RULE-36)](#24-ripple--panickit-responder)
25. [Material You (RULE-37)](#25-material-you)
26. [Hide From Task Switcher (RULE-38)](#26-hide-from-task-switcher)

---

## 1. Security

### RULE-01: End-to-End Encryption is Mandatory

**Invariant:** Every message, file chunk, and call signaling payload MUST be encrypted end-to-end before transmission. The app MUST NOT transmit plaintext content to any relay server.

**Enforcement:** The Haskell core library handles all encryption. The Kotlin layer never constructs raw SMP messages. All communication flows through `ChatController.sendCmd()` which delegates to the FFI, ensuring the encryption layer cannot be bypassed.

**Location:** `common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt` -- `ChatController.sendCmd()`, `chatSendCmd()` FFI call

---

### RULE-02: Database Encryption at Rest

**Invariant:** The local SQLite database MUST be encrypted. A passphrase (either user-chosen or randomly generated) MUST be set before the database is operational.

**Enforcement:** On first launch, a random passphrase is generated and stored encrypted via the platform keystore (`CryptorInterface.encryptText`). The `initialRandomDBPassphrase` preference tracks whether the user has set a custom passphrase. Database encryption state is tracked in `ChatModel.chatDbEncrypted`. Encryption/re-encryption is performed via `CC.ApiStorageEncryption(config: DBEncryptionConfig)`.

**Caveat:** The user is not forced to set a custom passphrase -- the random passphrase is stored in app-accessible encrypted preferences. See GAP: "Database passphrase not enforced."

**Location:**
- `common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DatabaseUtils.kt`
- `common/src/commonMain/kotlin/chat/simplex/common/platform/Cryptor.kt` -- `CryptorInterface`
- Android: `common/src/androidMain/kotlin/chat/simplex/common/platform/Cryptor.android.kt` -- Android Keystore
- Desktop: `common/src/desktopMain/kotlin/chat/simplex/common/platform/Cryptor.desktop.kt` -- **placeholder, not implemented**

---

### RULE-03: Local Authentication Gating

**Invariant:** When local authentication is enabled (`AppPreferences.performLA == true`), the app MUST require biometric/PIN authentication before displaying any chat content. The lock engages after `laLockDelay` seconds of inactivity.

**Enforcement:** `AppLock.setPerformLA` controls the lock state. The lock delay is configurable via `AppPreferences.laLockDelay` (default 30 seconds). Authentication mode is set via `AppPreferences.laMode` (system biometric or passcode).

**Location:**
- `common/src/commonMain/kotlin/chat/simplex/common/AppLock.kt`
- `SimpleXAPI.kt` -- `AppPreferences.performLA`, `AppPreferences.laMode`, `AppPreferences.laLockDelay`

---

### RULE-04: Self-Destruct Profile

**Invariant:** When self-destruct is enabled (`AppPreferences.selfDestruct == true`), entering the self-destruct passphrase instead of the real passphrase MUST wipe the database and present a clean profile with `selfDestructDisplayName`.

**Enforcement:** The self-destruct passphrase is stored separately (`encryptedSelfDestructPassphrase` / `initializationVectorSelfDestructPassphrase`). On Android, `SimplexService` checks for self-destruct on initialization. The comparison happens during the local authentication flow.

**Location:**
- `SimpleXAPI.kt` -- `AppPreferences.selfDestruct`, `AppPreferences.selfDestructDisplayName`
- `android/src/main/java/chat/simplex/app/SimplexService.kt` -- initialization check

---

### RULE-05: Screen Protection

**Invariant:** When `AppPreferences.privacyProtectScreen == true` (default), the app MUST prevent screenshots and screen recording. On Android this uses `FLAG_SECURE`; on Desktop this is advisory only.

**Enforcement:** The preference defaults to `true`. The Android activity applies `FLAG_SECURE` to its window based on this preference. The Desktop app cannot enforce this at the OS level.

**Location:** `SimpleXAPI.kt` -- `AppPreferences.privacyProtectScreen`

---

## 2. Message Integrity

### RULE-06: Message Ordering Verification

**Invariant:** The app MUST detect and surface message integrity violations (gaps, duplicates, out-of-order delivery) to the user.

**Enforcement:** The Haskell core tracks message sequence numbers per connection. When a gap or integrity error is detected, a `CIContent.RcvIntegrityError(msgError: MsgErrorType)` chat item is inserted into the conversation. The UI renders these as system messages indicating the integrity issue.

**Location:** `ChatModel.kt:3565` -- `CIContent.RcvIntegrityError`

---

### RULE-07: Decryption Error Surfacing

**Invariant:** When a message cannot be decrypted, the app MUST display a `RcvDecryptionError` item showing the error type and count of affected messages. The app MUST NOT silently drop undecryptable messages.

**Enforcement:** The Haskell core emits `CIContent.RcvDecryptionError(msgDecryptError, msgCount)` which the UI renders with an explanation and count. Ratchet re-synchronization can be triggered via `APISyncContactRatchet` / `APISyncGroupMemberRatchet`.

**Location:** `ChatModel.kt:3566` -- `CIContent.RcvDecryptionError`

---

### RULE-08: Delivery Receipt Consistency

**Invariant:** Delivery receipt settings MUST be consistent: when a user enables/disables receipts globally, the change MUST propagate to all contacts/groups (optionally clearing per-chat overrides via `clearOverrides`).

**Enforcement:** Global receipt toggle triggers `CC.SetAllContactReceipts(enable)`. Per-type settings use `CC.ApiSetUserContactReceipts` / `CC.ApiSetUserGroupReceipts` with `UserMsgReceiptSettings(enable, clearOverrides)`. The `privacyDeliveryReceiptsSet` preference gates the initial setup prompt shown during onboarding.

**Location:**
- `SimpleXAPI.kt` -- `CC.SetAllContactReceipts`, `CC.ApiSetUserContactReceipts`, `CC.ApiSetUserGroupReceipts`
- `SimpleXAPI.kt` -- `ChatController.startChat()` -- triggers `setDeliveryReceipts` prompt

---

### RULE-09: Chat Item TTL Enforcement

**Invariant:** When a chat item TTL (time-to-live) is set globally or per-chat, expired messages MUST be deleted by the core. The app MUST NOT display expired items.

**Enforcement:** Global TTL set via `CC.APISetChatItemTTL(userId, seconds)`. Per-chat TTL set via `CC.APISetChatTTL(userId, chatType, id, seconds)`. The Haskell core performs periodic cleanup. The current global TTL is stored in `ChatModel.chatItemTTL`.

**Location:** `SimpleXAPI.kt` -- `CC.APISetChatItemTTL`, `CC.APISetChatTTL`

---

## 3. Group Integrity

### RULE-10: Role-Based Access Control

**Invariant:** Group operations MUST respect the member's role. Only members with sufficient role level can perform privileged operations:
- **Owner:** can delete group, change any member's role, transfer ownership
- **Admin:** can add/remove members, change roles (up to Admin), create/delete group links
- **Moderator:** can delete other members' messages, block members
- **Member / Author / Observer:** cannot perform administrative actions

**Enforcement:** The Haskell core validates role permissions server-side. The Kotlin UI layer uses `GroupMemberRole` comparisons (the enum is ordered: Observer < Author < Member < Moderator < Admin < Owner) to show/hide action buttons.

**Location:** `ChatModel.kt:2369` -- `enum class GroupMemberRole`; various group management views

---

### RULE-11: Group Member Removal Atomicity

**Invariant:** When removing members from a group, the removal command MUST specify all member IDs atomically. Partial removal MUST NOT leave the group in an inconsistent state.

**Enforcement:** `CC.ApiRemoveMembers(groupId, memberIds: List<Long>, withMessages: Boolean)` sends all member IDs in a single command. The `withMessages` flag controls whether the removed members' messages are also deleted.

**Location:** `SimpleXAPI.kt` -- `CC.ApiRemoveMembers`

---

### RULE-12: Group Link Role Default

**Invariant:** When creating a group link, the default member role for joiners MUST be explicitly specified. The role can be updated after creation without regenerating the link.

**Enforcement:** `CC.APICreateGroupLink(groupId, memberRole)` requires a role. `CC.APIGroupLinkMemberRole(groupId, memberRole)` updates it. The link itself remains stable.

**Location:** `SimpleXAPI.kt` -- `CC.APICreateGroupLink`, `CC.APIGroupLinkMemberRole`

---

### RULE-13: Member Blocking Scope

**Invariant:** Blocking a member (`ApiBlockMembersForAll`) MUST apply the block for all group members (not just the requester). The `blocked` flag is visible to all members. Only roles >= Moderator can block.

**Enforcement:** `CC.ApiBlockMembersForAll(groupId, memberIds, blocked)` sends the block/unblock to the core, which propagates it to all group members.

**Location:** `SimpleXAPI.kt` -- `CC.ApiBlockMembersForAll`; `ChatModel.kt` -- `GroupMember.blockedByAdmin`

---

## 4. File Transfer

### RULE-14: File Encryption in Transit and at Rest

**Invariant:** Files sent via XFTP MUST be encrypted before upload. Files received MUST be decrypted only after download. When `privacyEncryptLocalFiles` is enabled (default `true`), files stored locally MUST be encrypted with per-file keys (`CryptoFile.cryptoArgs`).

**Enforcement:** The Haskell core handles XFTP encryption. Local file encryption is toggled via `CC.ApiSetEncryptLocalFiles(enable)`. The `CryptoFile` type carries optional `CryptoFileArgs` (key + nonce) for local decryption. Files are decrypted on-demand for display via `decryptCryptoFile()`.

**Location:**
- `SimpleXAPI.kt` -- `CC.ApiSetEncryptLocalFiles`, `AppPreferences.privacyEncryptLocalFiles`
- `ChatModel.kt` -- `CryptoFile`, `CryptoFileArgs`
- `RecAndPlay.desktop.kt` -- `decryptCryptoFile()` usage in audio playback

---

### RULE-15: Relay Approval for File Transfer

**Invariant:** When `privacyAskToApproveRelays` is enabled (default `true`), the app MUST prompt the user before using XFTP relay servers suggested by contacts (as opposed to the user's own configured servers). The `userApprovedRelays` flag on `CC.ReceiveFile` records the user's consent.

**Enforcement:** `CC.ReceiveFile(fileId, userApprovedRelays, encrypt, inline)` passes the approval flag. The UI prompts the user when the file is from an unapproved relay.

**Location:** `SimpleXAPI.kt` -- `CC.ReceiveFile`, `AppPreferences.privacyAskToApproveRelays`

---

## 5. Notification Delivery

### RULE-16: Background Message Delivery (Android)

**Invariant:** On Android, when `NotificationsMode.SERVICE` is selected (default), the app MUST maintain a foreground service (`SimplexService`) to ensure continuous message delivery. The service MUST survive app backgrounding and device sleep. When `NotificationsMode.PERIODIC` is selected, `MessagesFetcherWorker` MUST periodically wake and fetch messages. When `NotificationsMode.OFF`, no background delivery occurs.

**Enforcement:**
- `SimplexService` runs as a foreground service with `START_STICKY` and a `WakeLock`. It displays a persistent notification on the `SIMPLEX_SERVICE_NOTIFICATION` channel.
- `MessagesFetcherWorker` is a `PeriodicWorkRequest` scheduled via `WorkManager`.
- The mode is stored in `AppPreferences.notificationsMode` and checked at app startup.

**Location:**
- `android/src/main/java/chat/simplex/app/SimplexService.kt`
- `android/src/main/java/chat/simplex/app/MessagesFetcherWorker.kt`
- `SimpleXAPI.kt:7739` -- `enum class NotificationsMode`

---

### RULE-17: Notification Preview Privacy

**Invariant:** Notification content MUST respect `notificationPreviewMode`:
- `HIDDEN` -- notification shows no sender or message content
- `CONTACT` -- notification shows sender name only
- `MESSAGE` -- notification shows sender name and message preview

**Enforcement:** `NtfManager` (Android) reads the preview mode from `AppPreferences.notificationPreviewMode` and constructs notifications accordingly. The `CallService` also respects this mode for call notifications (showing or hiding caller identity).

**Location:**
- `android/src/main/java/chat/simplex/app/model/NtfManager.android.kt` -- `displayNotification()`, `notifyCallInvitation()`
- `android/src/main/java/chat/simplex/app/CallService.kt` -- `updateNotification()`
- `SimpleXAPI.kt` -- `AppPreferences.notificationPreviewMode`

---

## 6. Call Integrity

### RULE-18: Call Lifecycle Management

**Invariant:** An active call MUST be properly managed across the full lifecycle:
1. **Incoming calls** MUST be reported via `CallManager.reportNewIncomingCall()` which triggers a notification (and on Android, a full-screen intent for lock-screen display).
2. **Only one call** can be active at a time. Accepting a new call MUST end any existing call first (`CallManager.acceptIncomingCall` checks `activeCall` and calls `endCall` if needed, guarded by `switchingCall` flag).
3. **Call state** MUST progress through defined states: `WaitCapabilities` -> `InvitationSent`/`InvitationAccepted` -> `OfferSent`/`OfferReceived` -> `Negotiated` -> `Connected` -> `Ended`.
4. **Call end** MUST clean up all resources: send `WCallCommand.End`, call `apiEndCall`, clear `activeCall`, cancel call notifications, and release platform resources.

**Android enforcement:**
- `CallService` (foreground service) keeps the call alive in background with a `WakeLock` and ongoing notification on `CALL_SERVICE_NOTIFICATION` channel.
- `CallActivity` hosts the WebRTC WebView.
- Lock-screen behavior controlled by `AppPreferences.callOnLockScreen` (DISABLE / SHOW / ACCEPT).

**Desktop enforcement:**
- Calls run in the system browser via the NanoWSD WebSocket server on `localhost:50395`.
- The `WebRTCController` composable manages the WebSocket lifecycle.
- On dispose, `WCallCommand.End` is sent and the server is stopped.

**Location:**
- `common/src/commonMain/kotlin/chat/simplex/common/views/call/CallManager.kt`
- `common/src/commonMain/kotlin/chat/simplex/common/views/call/WebRTC.kt`
- Android: `android/src/main/java/chat/simplex/app/CallService.kt`, `android/src/main/java/chat/simplex/app/views/call/CallActivity.kt`
- Desktop: `common/src/desktopMain/kotlin/chat/simplex/common/views/call/CallView.desktop.kt`

---

## 7. Network Configuration

### RULE-19: Client-Only Server Display Metadata

Organisational data about the user's servers -- the group a server belongs to and the free-form note
attached to it -- is display metadata owned by the client.

1. **`UserServer` MUST NOT gain client-only fields.** The user's server list is serialized verbatim
   into the core command `/_servers <userId> <json>` (`ApiSetUserServers`) and parsed back out of the
   core's reply, so any Kotlin-only field would be silently dropped on the next round-trip. Group
   and note are therefore stored in the preference map `AppPreferences.serverMetadata`
   (`Map<String, ServerMeta>`, `SharedPreferences` key `ServerMetadata`), keyed by the exact
   `UserServer.server` address string.
2. **Metadata MUST never be sent to the core or to a server.** `serverMetadata` is read and written
   only through `AppPreferences`; it is not part of any `CC` command, and the UI states this to the
   user ("Group and note are stored only on this device and are never sent to the servers.").
3. **Metadata MUST follow the address.** When the user edits a server's address, the entry is moved
   from the previous key to the new one and the old key is removed
   (`updatedServerMetadata`), so an address edit never silently loses the group/note.
4. **Blank metadata MUST be dropped.** Saving an empty group and note for an address removes the
   entry rather than leaving an empty `ServerMeta` behind.

**Enforcement:**
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/networkAndServers/ProtocolServersView.kt`
  (`updatedServerMetadata`, `saveServerMetadata`, `serverGroup`, `ServersSection`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/networkAndServers/ProtocolServerView.kt`
  (`ServerGroupAndNoteSection`, saved on modal close)
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/networkAndServers/NewServerView.kt`
  (batch add applies the same metadata to every added address)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/ServerMetadataTest.kt`

---

## 8. Profile Images

### RULE-20: Opt-In Avatar Interaction and Clipboard Images

1. **Avatar clicks MUST be opt-in.** `ProfileImage` / `ChatInfoImage` / `MemberProfileImage` take an
   `onClick` that defaults to `null`; with `null` the avatar renders exactly as before and consumes
   no clicks. Only the four details/member-list avatars pass a callback, so rows that already have
   their own click action (chat list, user picker, welcome, chat items) are unaffected, and a nested
   avatar click wins over the row click where both exist.
2. **The viewer MUST handle the icon-only case.** `showProfileImageModal` returns without opening
   anything when the chat has no custom image, because there is nothing to view or copy.
3. **Copying MUST degrade gracefully.** `copyImageToClipboard` is an `expect`/`actual` that returns
   `false` instead of throwing when the platform refuses; the UI then reports
   `MR.strings.image_copy_failed`.
4. **Android MUST put a readable URI on the clipboard.** The image is written to
   `clipboard_image.png` in the app files dir and exposed through the existing `FileProvider`
   authority, so the clipboard never points at a deleted file.

**Enforcement:**
- `common/src/commonMain/kotlin/chat/simplex/common/views/helpers/ChatInfoImage.kt`
  (`ProfileImage`, `ChatInfoImage`, `ProfileImageViewer`, `showProfileImageModal`)
- `common/src/commonMain/kotlin/chat/simplex/common/platform/Images.kt` (`expect copyImageToClipboard`)
  and `common/src/desktopMain/.../platform/Images.desktop.kt` / `common/src/androidMain/.../platform/Images.android.kt`
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/ChatInfoView.kt`,
  `views/chat/group/GroupChatInfoView.kt`, `views/chat/group/GroupMemberInfoView.kt` (wired call sites)
- Test: `common/src/desktopTest/kotlin/chat/simplex/app/ImageClipboardTest.kt`

---

## 9. Connection Status Display

### RULE-21: Ready-Only Group Connection Rate

1. **Only ready connections count as connected.** The group member connection rate MUST count a
   member as connected only when `GroupMember.ready` is true
   (`activeConn?.connStatus == ConnStatus.Ready`). Connections that are merely prepared, sending-only
   (`SndReady`) or failed MUST NOT be counted as connected.
2. **The current user is part of the rate, and counts as connected when active.**
   `groupMembersConnection` adds the current user's own membership to both the connected and the
   total count, so the rate stays consistent with the `N members` figure in the same section title,
   and a fully connected group reads `N/N (100%)`. The own membership MUST be counted only once (the
   helper filters it out of the member list first, because some lists do contain it), and it MUST be
   treated as connected when it has no active connection but its `memberStatus` is active
   (`memberActive`), because `GroupInfo.membership` normally carries no `activeConn` and the rate
   would otherwise never reach 100%.
3. **The rate is a display only.** It MUST NOT change any state, MUST NOT be persisted, and MUST NOT
   be added to the cross-device backup format; the member search filter MUST NOT affect it (the rate
   is computed from all members, not from the filtered list).
4. **Collapsing the member list is ephemeral.** The collapse toggle MUST be per group and session
   local (`rememberSaveable(groupInfo.id)`), MUST NOT be persisted or added to `AppSettings`, MUST
   NOT clear the search text or any member selection, and MUST NOT hide anything outside the member
   list section, so that expanding it again restores exactly the previous state.

**Enforcement:**
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/group/GroupChatInfoView.kt`
  (`groupMembersConnection`, `groupMembersConnectionRate`, `GroupMembersConnectionStatus`,
  `groupMembersSectionVisible`, `groupMembersRowsVisible`, `membersCollapsed`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/helpers/Section.kt`
  (`SectionViewWithButton` title button and card shape)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/GroupMembersConnectionRateTest.kt`

---

## 10. Network Status Dot

### RULE-22: The Connection Status Dot Reports One Connection Only

1. **One dot, one connection.** A dot MUST describe exactly the connection it is attached to,
   resolved by agent connection id (`connectionSubStatus`), never by chat or contact identity. A
   status that belongs to a different connection MUST NOT be displayed on it.
1b. **One status source for the whole app.** Every place that displays a connection status - the
   dots of the chat list, the chat title, the member list, and the contact / member info pages - MUST
   read it from `ChatModel.connectionStatus(conn)` (the pure `connectionStatus` helper), which
   resolves the live event status first, then the last fetched connection stats, and last the status
   of the open chat for its own connection. Reading the status from anywhere else (for example
   `chatModel.chatSubStatus` directly, as the contact info page did) makes the dot and the info page
   disagree.
2. **The dot is a display only.** It MUST NOT change any state, MUST NOT be persisted, and MUST NOT
   be added to `AppSettings` or to the cross-device backup format; the per-connection status map
   (`ChatModel.connectionSubStatuses`) is session-local client state.
3. **No status, no dot.** When no status is known for the connection (`null`), the dot MUST render
   nothing rather than assuming a connected or a failed state, and it MUST NOT change the row layout
   height.
4. **Direct chats and members only.** The dot MUST only be shown for direct chats/contacts and for
   group members that have an active connection. Group and channel rows MUST NOT show it, because
   they have no single connection to report.
5. **Statuses are requested once, in the background.** Because the core only reports a connection
   status on subscription events, the chat list MUST request the connection stats of the direct chats
   whose status is still unknown once per session in the background
   (`chatsForConnectionStatus` + `ChatModel.connectionStatusRequested`), so the dots are shown without
   opening each chat first. Groups that are already known, connections that are not ready and active,
   and connections requested earlier in the session MUST be skipped, and failures MUST be caught and
   swallowed so the dot simply stays hidden.
6. **The chat title only reports the open chat.** The direct chat title MUST NOT display a status of
   any connection other than the chat's own active connection - in particular it MUST NOT fall back
   to `chatSubStatus` unless that connection is the one currently opened
   (`chatModel.chatAgentConnId`), because `chatSubStatus` is not cleared when a chat is closed.

**Enforcement:**
- `common/src/commonMain/kotlin/chat/simplex/common/views/helpers/SubscriptionStatusDot.kt`
  (`SubscriptionStatusDot`)
- `common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt`
  (`connectionSubStatuses`, `connectionSubStatus`, `ChatModel.connectionStatus`)
- `common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt`
  (`CR.SubscriptionStatusEvt` handler)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatListView.kt`
  (background request of the connection stats, `ChatModel.connectionStatusRequested`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/ChatView.kt`
  (`ChatInfoToolbarTitle`), `views/chatlist/ChatPreviewView.kt` (`chatPreviewTitle`),
  `views/chat/group/GroupChatInfoView.kt` (`MemberRow`), `views/chat/ChatInfoView.kt`
  (`SubStatusRow`, the info-page dot this component was extracted from, and the contact info page's
  network status row), `views/chat/group/GroupMemberInfoView.kt` (member info page's network status
  row)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/ConnectionSubStatusTest.kt`

---

## 11. Servers Import and Export

### RULE-23: Import Merges Validated Custom Servers Only

1. **Only custom servers are exported.** The export MUST skip preset servers (they come from the
   client and operator configuration) and deleted servers, and it MUST keep the operator tag and the
   client-side group/note of each server so that an import can restore them.
2. **The export warning is mandatory.** The export MUST be preceded by a confirmation that states
   that the file contains the server addresses and verification keys (the address string carries the
   key hash and the basic-auth password) and that it must be kept private.
3. **The import warning is mandatory.** The import MUST be preceded by a confirmation that only
   trusted servers should be imported, because an imported server can see the user's connection
   metadata.
4. **Import validates and merges, it never replaces.** Every imported address MUST be validated with
   the core parser (`parseServerAddress`), MUST match the protocol of the list it was exported from,
   and MUST be rejected as invalid otherwise. Addresses already present in the same protocol MUST be
   skipped as duplicates, the existing servers MUST NOT be modified, and the merged list MUST be
   persisted through `setUserServers` like any other server change.
5. **Imported servers are ordinary custom servers.** An imported server MUST be stored with
   `preset = false`, `deleted = false` and no `remoteHostId`/`serverId`, and it MUST be added to the
   operator group with the same `OperatorTag`, falling back to the group without an operator.
6. **The backup format is client-only and separate.** The JSON file MUST NOT become part of
   `AppSettings` or of the cross-device backup format, and the core server list (`/_servers`) MUST
   NOT change its shape.

**Enforcement:**
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/networkAndServers/ServersBackup.kt`
  (`serversBackupOf`, `exportServersBackup`, `parseServersBackup`, `mergeServersBackup`,
  `importedServerMetadata`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/networkAndServers/NetworkAndServers.kt`
  (`ServersImportExportSection`, reuses `saveServers`)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/ServersBackupTest.kt`

---

## 12. Group Connection Rate in the Chat List

### RULE-24: The Chat List Rate Uses Background-Loaded Member Lists Only

1. **Same computation as the info page.** The chat-list dot MUST be derived from the same helpers as
   the group info page (`groupMembersConnection` + `groupMembersConnectionRate`), so the two never
   disagree for the same member list.
2. **Only ordinary groups, only when the list is known.** The dot MUST NOT be shown for relay groups
   (channels) or for groups in `nextConnectPrepared`, mirroring `groupMembersSectionVisible` on the
   info page, and it MUST NOT be shown before a member list is cached - no optimistic or "unknown"
   state such as a grey dot.
3. **The prefetch is bounded and silent.** Member lists MUST be requested at most once per group per
   session (`groupRateRequested`), MUST be requested in the background off the UI thread, MUST skip
   groups whose own membership is inactive, and MUST NOT show progress or error UI in the chat list
   when a request fails. Failures, including an exception thrown by the request (for example when the
   group was deleted meanwhile), MUST be caught and swallowed so that only the dot stays hidden.
4. **The cache is session-local.** `ChatModel.groupMembersForRate` MUST NOT be persisted, MUST NOT be
   part of `AppSettings` or the cross-device backup, and MUST NOT be confused with
   `ChatModel.groupMembers`, which is the member list of the currently opened group.
5. **Member updates keep the cache fresh.** A `CR.GroupMemberUpdated` event MUST update the cached
   list when that group is cached: an active member replaces its entry or is appended, an inactive
   one is removed, and updates for groups that were never cached MUST be ignored.

**Enforcement:**
- `common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt`
  (`groupMembersForRate`, `groupRateRequested`, `updateGroupMembersForRate`,
  `groupChatsForConnectionRate`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatListView.kt`
  (background prefetch effect)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatPreviewView.kt`
  (`chatPreviewTitle` group branch)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/group/GroupChatInfoView.kt`
  (`GroupMembersConnectionRateDot`, shared with the member list title)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/GroupConnectionRateCacheTest.kt`

---

## 13. Chat List Order

### RULE-25: Pinned Favorites Only Reorder the Displayed List

The "Treat favorites as pinned" preference (`AppPreferences.favoritesAsPinned`, default off) moves the
favorited contacts and groups to the top of the home chat list. It is a display preference and nothing
else:

1. **Order is client-side only.** The chats stored in `ChatModel.chats` keep their order (the core's
   order plus the recent-activity pops), and nothing about the order is sent to the core, written to the
   database or persisted per chat; turning the preference off restores the previous order immediately.

2. **Only the home list is affected.** `favoritesPinnedFirst(chats, favoritesAsPinned)` is applied to
   the list produced by `filteredChats` in `ChatListView`. Other lists that reuse `filteredChats` (for
   example the share sheet) keep the original order.

3. **Both halves keep their relative order.** The favorites are moved to the front as a stable group
   (Kotlin `partition`), and the remaining chats keep the order they had, so a new message in a
   non-favorite chat cannot push a favorite down and a favorite cannot jump over another favorite.

4. **Favorite means the existing chat setting.** `isFavoriteChat(chat)` is
   `chat.chatInfo.chatSettings?.favorite == true` — the same flag the favorites filter and the star icon
   use, for contacts and groups alike. No new per-chat state is introduced.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt` (`isFavoriteChat`,
  `favoritesPinnedFirst`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatListView.kt` (ordering applied to
  the filtered list)
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/SettingsView.kt` (the toggle)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/FavoritesPinnedFirstTest.kt`

---

## 14. Copy Selected Messages

### RULE-26: The Copied Text Describes What the Chat Shows

Copying a selection of messages produces a single text block built only from the `ChatItem`s already in
the model — no API call, no core change, no new stored state:

1. **The send time, never the receive time.** The timestamp comes from `meta.itemTs`; `meta.createdAt`
   (the receive time) MUST NOT be used, because for a delayed or forwarded message it differs from the
   time the author sent it. Multi-select copy renders it with `preferredAbsoluteTimestampText` as
   `yyyy/MM/dd HH:mm` (or `yyyy/MM/dd h:mm a` when the `TimeFormat` preference or the system uses the
   12-hour clock, the day period following the locale): unlike `getTimestampText`, which drops the date
   for recent messages and drops the time for older ones, a copied conversation always carries the full
   absolute date and time so it stays unambiguous outside the chat window.

2. **The latest version of the text.** The body is `content.text` of the current `ChatItem`, which the
   core replaces on every edit. Older versions live only in `ChatItemInfo.itemVersions` and MUST NOT be
   fetched or copied, so copying a selection never depends on a network round trip.

3. **Every message names its sender, the local alias first.** `ciSenderName` returns
   `GroupMember.displayName` for a received group message and the contact's
   `localAlias.ifEmpty { displayName }` for a received direct message, so an alias always wins over the
   profile name. Own messages carry the user's own name: the member name of the user in that group for a
   sent group message (the per-group profile can differ from the main one), else the profile
   `displayName` passed in as `ownName` — the same name the chat shows for the message. Only channel
   posts have no sender name.

4. **Every selectable item is copyable, and the whole selection is enough.** `canCopyChatItem` only
   excludes live (voice) dummy items, reports and deleted items; a special item (re-negotiated encryption,
   connection and group member events, feature and preference changes, calls, invitations, decryption
   errors) is copied through `ciCopyBody` as `content.text(isChannel)`, i.e. the description the chat
   renders. The copy action is enabled whenever something is selected (`recheckItems` MUST NOT require all
   of the selected items to be copyable), so one special item never disables copying the rest; the copy
   itself skips the items that yield no text, and when none does `copyItems` shows `nothing_to_copy`
   instead of putting an empty string on the clipboard and reporting success. The action is capped at 200
   items — the delete limit — like delete.

4a. **An attachment copies what the chat shows.** A message copies its text; an image, a video or a voice
   message without text copies a placeholder in the interface language (`copy_image_placeholder`,
   `copy_video_placeholder`, `copy_voice_placeholder`), and a caption the user typed stays under the
   placeholder on the next line. A file without text keeps copying its name. The single-item Copy and the
   multi-select Copy MUST use the same `ciCopyBody`, so they never disagree.

4b. **A special item is one entry, and keeps its name.** Its entry is the bare send time and then the
   description (`time` + newline + text) with no sender line, but a received group event keeps the member
   name the chat puts in front of it (`memberDisplayName`, only for the event contents the chat renders
   with that name), because a description such as “已连接” has no subject on its own. Consecutive events
   are copied one entry per item, NOT merged into the single line the chat view collapses them into: the
   copy follows what the user ticked.

5. **Conversation order, oldest first.** `ChatModel.chatItems` is stored oldest first (the chat view
   reverses it only for rendering with `reverseLayout`), so `selectedChatItemsInOrder` filters that list
   and keeps its order: the oldest selected message starts the copied text. The order of
   `selectedChatItems` (a `Set`) MUST NOT be used, and the list MUST NOT be reversed a second time.

6. **A reply carries its quote.** When the copied message replies to another one, `ciQuoteLine` puts
   `[引用：“quoted text”——author]` on the line before the body (the marker follows the interface language,
   see `copy_quote_with_author` / `copy_quote`); `chatItemToText` places it after the sender/time header
   and the single-message copy (`ciTextWithQuote`) places it first. The quoted text is folded onto one
   line, its author comes from `dirSenderName` on the QUOTE's own direction (so an own quote is named the
   same way an own message is), and a quote without text, or a channel quote without an author, degrades
   to no line / no author instead of an empty placeholder.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt` (`ciSenderName`,
  `dirSenderName`, `ciQuoteLine`, `ciTextWithQuote`, `ciCopyBody`, `canCopyChatItem`, `chatItemToText`,
  `chatItemsToText`, `copyItemsText`, `selectedChatItemsInOrder`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/item/ChatItemView.kt` (single-message
  copy passes `ciTextWithQuote`; `SpecialItemDropdownMenu` shows Copy for the items outside the
  normal-message menu)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/SelectableChatItemToolbars.kt` (the copy
  button and its enablement in `recheckItems`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/ChatView.kt` (the `copyItems` lambda)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/SelectedMessagesCopyTest.kt`,
  `common/src/commonTest/kotlin/chat/simplex/app/CopiedQuoteTest.kt`

---

## 15. Time Format

### RULE-27: One 12/24-Hour Setting for Every Time of Day

The `TimeFormat` preference (`AppPreferences.timeFormat`, values `SYSTEM`, `HOUR_12`, `HOUR_24`, default
`SYSTEM`) decides how a time of day is rendered:

1. **A single resolver.** `uses24HourFormat(format, systemUses24Hour)` maps the preference to a boolean:
   `SYSTEM` uses the platform answer, `HOUR_12` and `HOUR_24` override it. Every time-of-day formatter
   MUST go through it — never read the preference or the platform setting anywhere else.

2. **The platform answer is read, not guessed.** `systemUses24HourFormat()` is an expect/actual pair:
   Android asks `android.text.format.DateFormat.is24HourFormat(context)` (the OS switch, which is
   independent from the locale), desktop reads the default locale's short time pattern. Guessing from
   the locale inside common code would be wrong on Android.

3. **Both the timestamps and the details follow it.** `getTimestampText` (chat list, message bubbles,
   contact requests) and `localTimestamp` (message info rows, server statistics) build their time part
   from `timeOfDayPattern(use24Hour)` = `HH:mm` or `h:mm a` (and the `:ss` variants for
   `localTimestamp`). The date part keeps the localized formatting, so only the 12/24-hour convention
   changes and nothing else shifts.

4. **Changing the setting applies immediately.** The resolver reads
   `AppPreferences.timeFormat.state`, so toggling the dropdown recomposes every visible timestamp —
   no restart and no re-fetch.

5. **Client-side only.** The preference is local device state: it is not sent to the core, not written
   to the chat database and not part of the `AppSettings` cross-device backup, like the other display
   preferences.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt` (`TimeFormat`,
  `AppPreferences.timeFormat`)
- `common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt` (`uses24HourFormat`,
  `timeOfDayPattern`, `timeOfDayPatternWithSeconds`, `preferredTimeFormatUses24Hour`,
  `getTimestampText`, `localTimestamp`)
- `common/src/commonMain/kotlin/chat/simplex/common/platform/TimeFormat.kt` (+ `.android.kt`,
  `.desktop.kt`) — `systemUses24HourFormat`
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/SettingsView.kt` (the dropdown)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/TimeFormatTest.kt`

## 16. Range Selection

### RULE-28: "Select to Here" Extends From One Anchor Over Whole Rows

The chat view offers two "select to here" actions while messages are selected — one at the top edge of
the list and one at the bottom edge:

1. **One anchor, updated by every selection.** The anchor is the id of the last message the user
   selected (`selectionAnchor`, a `rememberSaveable` per chat id). Both the checkbox overlay and the
   item's own select action update it, so the range always grows from the item the user touched last.

2. **Ranges are rows, not raw items.** `selectionRangeRows` works on `MergedItems`, and a range takes
   every id of every merged row it covers (`selectionToHereIds` → `mergedItemChatItemIds`). A collapsed
   group therefore behaves like it does on a tap: the whole group is selected at once. Row indexes are
   the `MergedItems.indexInParentItems` values (the LazyColumn rows), not the indexes of
   `chatsContext.chatItems`, which is a different, reversed list.

3. **The edge is what the user sees.** The top edge row is the largest visible row index and the bottom
   edge row is the smallest (`visibleEdgeRows`), because the list is rendered with `reverseLayout =
   true`. The actions MUST NOT compute edges from the data list, only from
   `listState.layoutInfo.visibleItemsInfo`.

4. **Adding only, never removing.** A range action unions the range into the current selection; it
   never deselects anything, so repeated presses are harmless and a mistaken press can be undone by
   tapping the same item again.

5. **Hidden when useless.** The pills are not rendered when nothing is selected, when there is no
   anchor, or when the range adds nothing new (`selectionToHereAddsItems`). They are pure client-side
   view state: no message is marked, moved or deleted before the toolbar action runs, and nothing is
   sent to the core.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/ChatSelectionRange.kt`
  (`mergedItemChatItemIds`, `selectionRangeRows`, `selectionToHereIds`, `selectionToHereAddsItems`,
  `visibleEdgeRows`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/ChatView.kt` (`selectionAnchor`,
  `SelectToHereButton`, `selectUnselectChatItem` call sites)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/ChatSelectionRangeTest.kt`

---

## 17. Rainbow Mode

### RULE-29: Rainbow Mode Only Changes What Is Displayed

1. **The saved theme is the source of truth.** The palette comes from `CurrentColors` (and the
   `AppPreferences.themeOverrides` stored in it). Rainbow mode is applied on top of that palette when
   it is handed to `MaterialTheme` / `LocalAppColors`; it MUST NOT write back to `CurrentColors`, to
   the theme overrides, or to the user's `uiThemes`.

2. **One phase for the whole interface, from one timer.** Every color is shifted by the same hue
   offset, so the interface cycles as a whole and a swatch in the settings list shows the same hue as
   the color it stands for (the swatches call `shiftHue` with the same phase). `SimpleXTheme` runs the
   only timer and publishes the value through `LocalRainbowPhase`; every other reader, including
   `rememberRainbowPhase()` and the per-message `MarkdownText`, only reads it, so the phase can neither
   drift between screens nor spawn a coroutine per chat item.

3. **Achromatic colors keep their hue.** `shiftHue` returns greys, black and white unchanged
   (saturation `0`), so backgrounds, surfaces and text stay readable while the accents cycle.

4. **Off means zero.** When `appPreferences.rainbowThemeColors` is `false` the phase is `0`,
   `rainbowColors` / `rainbowAppColors` return their input untouched, and no timer runs.

5. **Display-only and local.** The mode is a client-side preference (`rainbowThemeColors`,
   `"RainbowThemeColors"`); it is not stored in the database, not sent to the core, and not part of the
   exported `AppSettings`. Starting or stopping it never re-saves a theme.

6. **Speed is a preference, the cycle stays whole.** `rainbowSpeed` selects the cycle length
   (`SLOW` 32 s, `NORMAL` 16 s, `FAST` 8 s) and `rainbowLowPerformance` selects the update interval
   (`50` ms or `250` ms). The timer is the only one the mode starts, it restarts when either value
   changes, and the phase MUST still wrap inside `0..360` so one cycle returns to the start. No other
   composable may start a rainbow timer.

7. **Exactly one kind of rainbow.** Chat bubble rainbow (`rainbowChatColors`) and message text rainbow
   (`rainbowMessageText`) MUST never be active together: the bubbles carry the text, so two saturated
   hues make it unreadable. `rainbowChatColorsActive` resolves this with the text winning, and the
   settings rows switch the other option off when one is enabled.

8. **Rainbow text gets its own color.** Message text has no hue to rotate, so `rainbowTextColor`
   derives the hue from the phase with a fixed saturation and brightness per theme (bright on dark,
   dark on light). It MUST NOT be a hue shift of `onSurface`, which is achromatic in the shipped themes
   and would stay grey.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/ui/theme/Rainbow.kt` (`shiftHue`, `rainbowColors`,
  `rainbowAppColors`, `rainbowTextColor`, `rainbowCycleMillis`, `rainbowUpdateMillis`,
  `rainbowChatColorsActive`, `LocalRainbowPhase`, `rememberRainbowPhaseTimer`,
  `rememberRainbowPhase`, `rememberRainbowChatColors`, `rememberRainbowMessageTextColor`,
  `nextRainbowPhase`)
- `common/src/commonMain/kotlin/chat/simplex/common/ui/theme/Theme.kt` (`SimpleXTheme` runs the timer,
  publishes `LocalRainbowPhase`, passes the displayed colors and gates the bubble colors;
  `SimpleXThemeOverride`, which wraps a conversation, applies the same phase so a chat screen cycles
  exactly like the settings preview)
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/Appearance.kt`
  (`CustomizeThemeColorsSection`: toggle, speed dropdown, the two exclusive color options, low
  performance, swatches)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/item/TextItemView.kt` (`MarkdownText`
  resolves its default text color through `rememberRainbowMessageTextColor`)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/RainbowTest.kt`

## 18. Message Preview

### RULE-30: The Preview Renders, It Never Sends

1. **Preview uses the chat renderer.** The preview modal MUST render the text with the same
   `MarkdownText` + `parseToMarkdown` path as chat items, so what the user sees is what the message will
   look like. A separate markdown implementation is not acceptable.

2. **The preview is read-only.** Pressing the preview button MUST NOT modify `ComposeState`, send a
   message, start a live message or otherwise reach the core. It is a snapshot of
   `composeState.value.message.text` taken at press time.

3. **Availability is a pure predicate.** `messagePreviewAvailable(text, inProgress)` decides whether the
   button is shown (non-blank text, no in-progress composition); the view additionally hides it for
   `ComposePreview.VoicePreview`, because voice messages have nothing to render.

4. **Honest approximation.** Mentions, links and emoji resolution need chat context, so the preview shows
   them as plain markdown and the footer says so (`preview_message_footer`). The preview MUST NOT claim to
   be exact where it cannot be.

5. **Client-side only.** The preview is UI-only: no core command, no database write, no preference, and
   nothing in `AppSettings`.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/MessagePreviewView.kt`
  (`messagePreviewAvailable`, `MessagePreviewView`, `showMessagePreview`, `MessagePreviewButton`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/SendMsgView.kt` (button placement next to
  the send button)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/MessagePreviewTest.kt`

## 19. Chat Translation

### RULE-31: Translation Is a Client-Side, Rate-Limited, Non-Exportable Service

1. **Pure-client and pluggable.** Translation is implemented entirely in the Kotlin client. The
   `TranslationProvider` is a pluggable choice (`GOOGLE`, `BING`, `BAIDU`, `AI`) dispatched
   through `TranslationService`; the Haskell core and the network protocol MUST NOT be changed. A
   provider is added by describing its request/response in `TranslationApi` and its HTTP in
   `TranslationHttp` — never by touching the core.

2. **Configuration is local only.** The provider, target language, keys and endpoints live in
   `AppPreferences` as the JSON string `translationConfig` (plus the auto-translate flag). They MUST NOT
   be added to the `AppSettings` import/export structure, so a backup/device migration never carries the
   translation service configuration or credentials.

3. **Secrets are encrypted at rest.** Every API key (and the Baidu AppID/secret) MUST be encrypted with
   `Cryptor` and stored in `translationSecrets` together with its IV in `translationSecretsIv`. Secrets
   MUST never be exported and MUST never be written unencrypted.

4. **Translation never mutates the message.** A message-menu translation appends the translated text
   below the original message (below its time and reactions) as a display-only bilingual line; it MUST
   NOT edit or replace the `ChatItem` content. The
   compose-bar translation keeps the original in `ComposeState.translateOriginal` and the translation in
   `translateResult`, and can be undone only while the two agree with the current text (editing the text
   after translating disables undo and the button re-translates instead).

5. **Automatic translation is rate-limited and scoped.** `autoTranslate` MUST translate only the
   messages currently visible in the viewport and MUST cancel a message's in-flight request as soon as it
   scrolls out of view. Both automatic and manual translation go through the same limiter:
   `requestIntervalMs` (default 600), `maxConcurrent` (default 2) and `batchLimit` (default 20), so the
   client never floods a provider and cannot be banned or drain its balance.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/translation/TranslationService.kt`
  (`TranslationService.translateChatItem`/`translateTextNow`/`autoTranslateVisible`, the rate limiter,
  `canUndoTranslation`)
- `common/src/commonMain/kotlin/chat/simplex/common/translation/TranslationModels.kt`
  (`TranslationProvider`, `TranslationConfig`, `TranslationSecrets`, `TranslationRateConfig`)
- `common/src/commonMain/kotlin/chat/simplex/common/translation/TranslationApi.kt` and `TranslationHttp.kt`
  (request/response builders and the `httpGetText`/`httpPostJson` expect/actual)
- `common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt`
  (`AppPreferences.translationConfig`, `translationSecrets`, `translationSecretsIv`,
  `translationAutoTranslate`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/ComposeView.kt`
  (`ComposeState.translateOriginal`, `translateResult`)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/Translation*.kt`

## 20. Desktop Storage Folders

### RULE-32: The Data Folder Is Decided Before Anything Uses It, Saves Never Lose Files

1. **Resolution happens once, in one order.** The data folder MUST be resolved before the
   single-instance lock, the core database and the attachment folders are touched, in this order:
   `--data-dir` argument, then the pointer file in the config folder, then the platform default. The
   pointer MUST NOT live inside the data folder, otherwise moving the data would lose the pointer.

2. **Changing the folder requires a restart.** The settings MUST NOT pretend to apply the change
   immediately: the database, attachments, wallpapers and core temp folder keep using the folder the
   process started with. The app states the restart requirement after every change or reset.

3. **Nothing is lost on a failed switch.** The source folder MUST stay intact, the pointer MUST be
   written only after a successful copy, and copying MUST skip the single-instance lock and show
   signals (`simplex.started`, `simplex.show`) because they describe the running instance only.

4. **Unusable targets are refused, not merged.** The same folder, a folder nested in the current
   data folder, a parent of it, and a non-empty folder MUST be rejected with an explanation. A launch
   argument overrides the pointer, so the app MUST explain that instead of storing a pointer that the
   next start would ignore.

5. **A silent save never overwrites.** Silent saves MUST go to a user-chosen download folder (the
   platform default alone is not enough) and MUST pick a new name when one is taken by a file or a
   folder. Only chat attachments may save silently; the database archive and theme export MUST keep
   the confirmation dialog.

Enforcement:
- `common/src/desktopMain/kotlin/chat/simplex/common/platform/DataDir.kt` (`resolveDataDir`,
  `parseDataDirArg`, `argsWithoutDataDir`, `readDataDirPointer`, `writeDataDirPointer`,
  `checkDataDirMove`, `copyDataDir`, `dataDirCopyExclusions`)
- `common/src/desktopMain/kotlin/chat/simplex/common/platform/DownloadDir.kt` (`configuredDownloadDir`,
  `downloadDirOrDefault`, `silentSaveDir`, `silentSaveTarget`)
- `common/src/desktopMain/kotlin/chat/simplex/common/platform/Files.desktop.kt` (`dataDir` from
  `resolveDataDir`, `FileChooserLauncher.attachmentSave`, dialog `initialDir`)
- `common/src/desktopMain/kotlin/chat/simplex/common/views/usersettings/DesktopStorageSection.kt` and
  `DataDirActions.kt` (the settings rows, validation, copy confirmation and restart notice)
- `desktop/src/jvmMain/kotlin/chat/simplex/desktop/Main.kt` (`initDesktopLaunchArgs(args)` called
  before any read of `dataDir`; it is the only public entry point to the `internal` arguments)
- Test: `common/src/desktopTest/kotlin/chat/simplex/app/DataDirTest.kt`

## 21. Destroy All Data

### RULE-33: Destruction Is Confirmed, Total, and Ends at Onboarding

1. **One confirmation, no other prerequisites.** The toolbar destroy button MUST open a destructive
   confirmation dialog and MUST delete nothing unless the user confirms. It MUST NOT require the app
   passcode or the self-destruct passcode, and MUST NOT add an artificial delay: the confirmation is
   the only gate.

2. **Everything local is destroyed.** Confirming MUST delete the chat and agent databases, their
   backup and exported copies, attachments, wallpapers, assets, temporary directories and app
   notifications through the core `apiDeleteStorage` call plus the client-side file cleanup. A
   partially deleted state is not acceptable.

3. **No credential survives the wipe.** The app passcode and the self-destruct passcode MUST both be
   removed, and `selfDestruct`, `selfDestructDisplayName`, `performLA` and `chatStopped` MUST be
   reset. Carrying a passcode over to the new profile is forbidden — that behaviour belongs to the
   self-destruct passcode flow, which this action deliberately does not reuse.

4. **The app returns to onboarding.** The user, the profiles and the onboarding stage MUST be reset
   to `OnboardingStage.Step1_SimpleXInfo`, and the controller MUST be re-initialized on a fresh empty
   database, so the next profile and the next passcode are created from scratch.

5. **Failures keep the app usable.** If the wipe fails, an error alert MUST be shown and the app MUST
   keep running with its data instead of leaving a half-destroyed state silently.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt`
  (`canDestroyData`, `destroyDataAvailable`, `showDestroyAllDataAlert`, `destroyAllData`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatListView.kt` (the toolbar
  button, shown only when `destroyDataAvailable()` is true)
- `common/src/commonMain/kotlin/chat/simplex/common/views/database/DatabaseView.kt`
  (`deleteChatAsync` and `deleteChatDatabaseFilesAndState` reused for the wipe)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/DestroyDataTest.kt`

## 22. Interface Font

### RULE-34: The Interface Font Is One Family for the Whole UI, and the Default Is Unchanged

1. **One family everywhere.** The chosen font MUST be applied through `MaterialTheme.typography` to
   every screen, including chat message text and the chat list previews. A view MUST NOT hard-code the
   bundled family: an inline `fontFamily` would keep that view on `Inter` while the rest of the app
   changed. The only exceptions are semantic, not stylistic — emoji (`EmojiFont`) and code/monospace
   spans keep their own family.

2. **The default reproduces the previous appearance exactly.** `INTER` MUST map to the same bundled
   family the styles used before the setting existed, and MUST keep every weight and size. Selecting
   it MUST be indistinguishable from a build without the feature.

3. **Only guaranteed families are offered.** The options MUST be the bundled `Inter` plus Compose's
   generic system families (`SansSerif`, `Serif`, `Monospace`, `Cursive`). A font file MUST NOT be
   offered, because a missing or unreadable file has no fallback the user can see. Every option MUST
   resolve to a real face on both Android and Desktop.

4. **A stored value can never break startup.** The preference MUST use the safe enum reader, so an
   unknown or corrupted value (for example written by a newer version) falls back to `INTER` instead
   of throwing during preference initialization.

5. **The setting is device-local.** The font MUST NOT be added to the `AppSettings` export/import
   structure, so the backup format stays compatible; the same applies to `fontScale` and
   `densityScale`. Restoring a backup MUST NOT change the font of the restoring device.

6. **The native Android field follows the setting.** The compose input is a platform `EditText`, which
   does not inherit Compose typography; it MUST apply the same family, while a style that carries its
   own family (the emoji styles) MUST keep it.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt` (`AppFont`,
  `AppPreferences.interfaceFont`, `SHARED_PREFS_INTERFACE_FONT`)
- `common/src/commonMain/kotlin/chat/simplex/common/ui/theme/Type.kt` (`AppFont.fontFamily`,
  `typographyFor`, `appTypography`)
- `common/src/commonMain/kotlin/chat/simplex/common/ui/theme/Theme.kt` (`SimpleXTheme`,
  `SimpleXThemeOverride` pass `appTypography()`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatPreviewView.kt`,
  `ContactRequestView.kt`, `ContactConnectionView.kt` (family taken from the theme)
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/Appearance.kt`
  (`InterfaceFontSection`)
- `common/src/androidMain/kotlin/chat/simplex/common/platform/PlatformTextField.android.kt`
  (`interfaceTypeface`)
- Test: `common/src/desktopTest/kotlin/chat/simplex/app/InterfaceFontTest.kt`

---

## 23. Chat History Export

### RULE-35: The Export Writes What a Copy Shows, One File per Chat

The export writes a plain-text file per selected chat into a folder the user chooses:

1. **One file per chat, named after the chat.** The name is the chat name alone (local alias first),
   never `chatViewName`, which appends ` / full name` for the chat list and would put a slash into a
   file name. Path separators and the characters Windows rejects (`: * ? " < > |`) MUST become `_`;
   a blank name falls back to `chat`; a repeated name in the same export gets ` (2)`, ` (3)`, … so a
   single exported chat always keeps the plain name.

2. **The body is the copy formatter.** Each message MUST be rendered by `chatItemToText` (sender name,
   the absolute send time from `preferredAbsoluteTimestampText`, then `ciTextWithQuote`), so an exported
   message and a copied one cannot disagree. Deleted items MUST be skipped, exactly as copy skips them.

3. **The filters combine, and dates are inclusive.** `ChatExportFilter` keeps a message only when it
   matches every selected condition: text/media/event kind, direction (all / sent / received) and the
   date range on the SEND time (`meta.itemTs`, never `createdAt`), with both bounds inclusive. A message
   kind MUST be decided by `ChatItem.exportKind()`: an event row is an event, an attachment without a
   caption is media, anything else that yields text is text.

4. **The full history is loaded by paging, and one chat cannot break the rest.** The loader starts with
   `ChatPagination.Initial` and walks backwards with `ChatPagination.Before(oldestLoadedId, …)`,
   reversing pages and de-duplicating by item id; a chat that fails or disappeared MUST yield an empty
   result rather than abort the export of the others.

5. **A folder is picked once, and the files are written there.** `ExportDir` is the platform contract.
   The desktop opens the folder chooser and writes plain files; Android picks a Storage Access Framework
   tree and creates the documents with `DocumentsContract.createDocument` — no extra dependency. The
   count of files written is reported, and zero means the export failed.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/model/ChatExport.kt` (`ChatExportFilter`,
  `ChatItem.exportKind`, `chatExportKeeps`, `chatExportText`, `chatExportFileName`,
  `uniqueExportFileNames`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/chat/ChatHistoryExport.kt`
  (`loadFullChatHistory`, `buildChatExportFiles`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/ChatExportView.kt`
- `common/src/commonMain/kotlin/chat/simplex/common/platform/Files.kt` (`ExportDir`,
  `ExportDirLauncher`, `rememberExportDirLauncher`) and its `desktopMain`/`androidMain` actuals
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/SettingsView.kt` (entry)
- Test: `common/src/desktopTest/kotlin/chat/simplex/app/ChatExportTest.kt`

---

## 24. Ripple / PanicKit Responder

### RULE-36: Only a Connected Trigger App Can Destroy Data, and It Destroys Immediately

The Android app registers as a PanicKit responder so Ripple can wipe it in a panic situation:

1. **The responder is a separate exported activity.** `PanicResponderActivity` declares the
   `TRIGGER`, `CONNECT` and `DISCONNECT` filters with the `DEFAULT` category; it must not use
   `singleTask`/`singleInstance`, because the connected trigger's package comes from
   `getCallingActivity()`.
2. **Only the connected trigger package may trigger.** `CONNECT` stores the calling package and
   completes the PanicKit handshake (`DISCONNECT` to the old trigger, `CONNECT` to the new one) and
   returns `RESULT_OK`; `DISCONNECT` clears it when sent by the same package. A `TRIGGER` is accepted
   only when `panicTriggerAllowed(callingPackage, connectedPackage)` is true; any other sender is
   ignored.
3. **The trigger destroys immediately with no confirmation.** `destroyAllDataFromPanicSignal()`
   waits for or initializes the chat controller when the trigger cold-started the process, then runs
   the same shared destruction body as the toolbar button (RULE-33): core storage deletion plus local
   file cleanup, both passcodes removed, state reset, back to onboarding. No dialog is shown.
4. **A core failure cannot leave data behind.** If `deleteChatAsync()` throws, the local databases,
   files and database key are still removed, then the remaining state is cleared.
5. **Nothing new is exported.** The connected trigger package lives only in Android-private
   `panic_responder` preferences; the core, protocol and `AppSettings` are unchanged.

Enforcement:
- `android/src/main/java/chat/simplex/app/PanicResponderActivity.kt`
- `common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt`
  (`panicTriggerAllowed`, `destroyAllDataFromPanicSignal`, `destroyAllDataSuspend`)
- `android/src/main/AndroidManifest.xml`
- Test: `common/src/commonTest/kotlin/chat/simplex/app/PanicResponderTest.kt`

---

## 25. Material You

### RULE-37: Material You Takes Over Every Color, Only on Android 12+

1. **The switch exists only where the platform can honor it.** `materialYouSupported` is true on
   Android 12+ (API 31+) and false on Desktop; `MaterialYouSection` in the Appearance screen is
   rendered only when supported.
2. **Enabled means the dynamic scheme replaces the whole cascade.** `ThemeManager.currentColors()`
   returns the wallpaper-derived `Colors` and `AppColors` (with an empty `AppWallpaper()`) before
   applying any per-chat, per-user or global override; the saved colors and wallpapers are ignored
   without being deleted, and turning the switch off restores them. Light/dark follows the current
   theme/system mode.
3. **The palette comes from the system tonal resources.** `MaterialYou.android.kt` reads
   `system_accent1/2/3_*` and `system_neutral1/2_*`; `materialYouColors()` maps them with the
   Material 3 dynamic roles (missing tones derived by luminance) into `Colors` and `AppColors`
   (sent bubbles from `primaryContainer`, received bubbles from the surface container, quotes derived
   from their bubble).
4. **The preference is device-local and display-only.** `AppPreferences.materialYou`
   (`"MaterialYou"`, default false) is not part of `AppSettings`; toggling calls
   `ThemeManager.applyTheme(...)` so the change is immediate. Rainbow mode may still rotate the
   displayed dynamic colors.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/ui/theme/MaterialYou.kt`
- `common/src/androidMain/kotlin/chat/simplex/common/ui/theme/MaterialYou.android.kt`,
  `common/src/desktopMain/kotlin/chat/simplex/common/ui/theme/MaterialYou.desktop.kt`
- `common/src/commonMain/kotlin/chat/simplex/common/ui/theme/ThemeManager.kt`
  (`currentColors`), `Theme.kt` (`sectionCardColor`)
- `common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/Appearance.kt`
  (`MaterialYouSection`)
- `common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt`
  (`AppPreferences.materialYou`)
- Test: `common/src/commonTest/kotlin/chat/simplex/app/MaterialYouTest.kt`

---

## 26. Hide From Task Switcher

### RULE-38: Hiding the Task Removes the Recents Entry and Its Preview

Settings -> Your privacy -> Device offers "Don't show in task switcher":

1. **The switch is Android-only and off by default.** `privacyHideFromRecents`
   (`"PrivacyHideFromRecents"`) defaults to `false`, lives in the Android `PrivacyDeviceSection`,
   and carries the requested explanation as its footer.
2. **On means the task is excluded from Recents.** `applyHideFromRecents(activity, true)` calls
   `setExcludeFromRecents(true)` on the activity's own task and, on Android 13+, calls
   `setRecentsScreenshotEnabled(false)` as well, so the last frame is not left as a preview when
   "Protect app screen" is off.
3. **The state follows the preference everywhere.** `MainActivity` applies it on create and resume;
   toggling the switch applies it to the current task immediately; turning it off restores the
   normal task entry.
4. **It stays independent from screenshot protection.** Enabling or disabling this switch never
   changes `FLAG_SECURE`/`privacyProtectScreen`.
5. **It is a client preference.** `AppSettings.privacyHideFromRecents` exports it when changed and
   imports it back; the core, protocol and storage format are unchanged.

Enforcement:
- `common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt`
  (`privacyHideFromRecents`, `AppSettings.privacyHideFromRecents`)
- `common/src/androidMain/kotlin/chat/simplex/common/platform/Recents.android.kt`
  (`applyHideFromRecents`)
- `android/src/main/java/chat/simplex/app/MainActivity.kt`
- `common/src/androidMain/kotlin/chat/simplex/common/views/usersettings/PrivacySettings.android.kt`
- Test: `common/src/commonTest/kotlin/chat/simplex/app/HideFromRecentsTest.kt`
