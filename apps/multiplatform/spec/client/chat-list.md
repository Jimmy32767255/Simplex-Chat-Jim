# Chat List Specification

Source: `common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatListView.kt`

---

## Table of Contents

1. [Overview](#1-overview)
2. [ChatListView Composable](#2-chatlistview-composable)
3. [Data Sources](#3-data-sources)
4. [Filter System](#4-filter-system)
5. [Chat Preview](#5-chat-preview)
6. [ChatListNavLinkView](#6-chatlistnavlinkview)
7. [Tag System](#7-tag-system)
8. [UserPicker](#8-userpicker)
9. [Source Files](#9-source-files)
10. [Crowdfunding Banner](#10-crowdfunding-banner)
11. [Destroy All Data](#11-destroy-all-data)

---

## Executive Summary

The Chat List is the landing screen of SimpleX Chat, rendering all conversations for the active user. Built around `ChatListView` (line 179 in `ChatListView.kt`), it provides a searchable, filterable `LazyColumn` of chat previews with a toolbar, tag-based filtering, and a user-switching side panel. The view adapts between one-hand UI mode (toolbar at bottom, reversed list) and standard mode (toolbar at top). Search also accepts SimpleX links for direct connection.

---

## 1. Overview

```
ChatListView
|-- ChatListToolbar               (top or bottom app bar)
|   |-- UserProfileButton         (opens UserPicker)
|   |-- Title ("Your chats")
|   |-- SubscriptionStatusIndicator
|   +-- NewChatButton / StoppedIndicator / DestroyDataButton
|-- ChatListWithLoadingScreen
|   |-- ChatList (LazyColumnWithScrollBar)
|   |   |-- Spacer (top/bottom padding)
|   |   |-- stickyHeader
|   |   |   |-- ChatListSearchBar (search input + filter toggle)
|   |   |   +-- TagsView          (preset + custom tag chips)
|   |   |-- ChatListNavLinkView[] (per-chat row items)
|   |   +-- ChatListFeatureCards  (one-hand UI card, address card)
|   +-- EmptyState text
|-- NewChatSheetFloatingButton    (FAB, standard mode only)
|-- UserPicker                    (slide-in panel, Android)
+-- ActiveCallInteractiveArea     (desktop, in-call banner)
```

---

<a id="ChatListView"></a>

## 2. ChatListView Composable

**Location:** [`ChatListView.kt#L179`](../../common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatListView.kt#L179)

```kotlin
fun ChatListView(
  chatModel: ChatModel,
  userPickerState: MutableStateFlow<AnimatedViewState>,
  setPerformLA: (Boolean) -> Unit,
  stopped: Boolean
)
```

### Initialization

- Shows "What's New" modal on first launch after update (line ~185), with a 1-second delay.
- On desktop, closing a chat resets audio/video players (line ~193).

### Layout Modes

The `oneHandUI` preference (`appPrefs.oneHandUI.state`) controls the layout:

| Mode | Toolbar Position | List Direction | FAB | Search/Tags Position |
|---|---|---|---|---|
| **Standard** (`oneHandUI = false`) | Top | Top-to-bottom | Bottom-right FAB | Below toolbar |
| **One-hand** (`oneHandUI = true`) | Bottom | Bottom-to-top (reversed) | Integrated in toolbar | Above toolbar |

### State

| State | Type | Purpose |
|---|---|---|
| `searchText` | `MutableState<TextFieldValue>` | Search query (saved across recomposition) |
| `listState` | `LazyListState` | Scroll position (persisted in `lazyListState` var) |
| `oneHandUI` | `State<Boolean>` | One-hand UI mode toggle |

### Android-specific

- `SetNotificationsModeAdditions`: Notification permission setup (line ~243).
- `UserPicker`: Overlay side panel for user switching (line ~247).

---

## 3. Data Sources

| Source | Location | Description |
|---|---|---|
| `chatModel.chats` | `ChatModel.chatsContext.chats` | Full list of `Chat` objects for the active user |
| `chatModel.activeChatTagFilter` | `ChatModel.activeChatTagFilter` | Currently active filter (`PresetTag`, `UserTag`, or `Unread`) |
| `chatModel.userTags` | `ChatModel.userTags` | User-created custom tags |
| `chatModel.presetTags` | `ChatModel.presetTags` | Map of `PresetTagKind` to count |
| `chatModel.unreadTags` | `ChatModel.unreadTags` | Map of tag ID to unread count |
| `chatModel.chatId` | `ChatModel.chatId` | Currently selected chat ID (highlights row) |
| `chatModel.currentUser` | `ChatModel.currentUser` | Active user profile |
| `chatModel.users` | `ChatModel.users` | All user profiles (for UserPicker) |
| `chatModel.showChatPreviews` | `ChatModel.showChatPreviews` | Privacy toggle for message previews |

---

## 4. Filter System

### Active Filter Types

Defined as sealed class `ActiveFilter` (line ~59):

```kotlin
sealed class ActiveFilter {
  data class PresetTag(val tag: PresetTagKind) : ActiveFilter()
  data class UserTag(val tag: ChatTag) : ActiveFilter()
  data object Unread : ActiveFilter()
}
```

### PresetTagKind Enum

| Value | Description |
|---|---|
| `GROUP_REPORTS` | Groups with active reports (moderator-visible) |
| `FAVORITES` | Chats marked as favorite |
| `CONTACTS` | Direct (1:1) chats |
| `GROUPS` | Group chats |
| `BUSINESS` | Business-type chats |
| `NOTES` | Local note folders |

### Search Filtering

The `filteredChats` function (`ChatListView.kt#L1521`) applies filters in this order:

1. **SimpleX link match:** If a pasted link resolved to a known contact/group, show only that chat.
2. **Text search:** Case-insensitive match against `chat.chatInfo.chatViewName`, `chat.chatInfo.fullName`, and `chat.chatInfo.localAlias`.
3. **Active filter:**
   - `PresetTag`: Matches chat type and characteristics (e.g., `CONTACTS` filters `ChatInfo.Direct`, `GROUPS` filters `ChatInfo.Group`).
   - `UserTag`: Matches chats whose `chatTags` contain the tag ID.
   - `Unread`: Matches chats with `unreadCount > 0` or `unreadChat == true`.

### Chat List Order

The filtered list keeps the order of `ChatModel.chats` (the core order, with recently updated chats
popped to the front by `ChatsContext`). `ChatListView` then passes it through
`favoritesPinnedFirst(chats, appPrefs.favoritesAsPinned.state.value)`:

- `isFavoriteChat(chat)` is `chat.chatInfo.chatSettings?.favorite == true` (contacts and groups alike).
- With the preference off the list is returned unchanged; with it on, `partition` puts the favorites
  first and both halves keep their relative order.
- The reorder happens in the composable only: `ChatModel.chats` is never mutated, nothing is sent to the
  core, and other consumers of `filteredChats` (the share sheet) keep the original order.

### Search Bar

`ChatListSearchBar` (line ~765) provides:
- Text input with search icon.
- SimpleX link detection: When a pasted string contains a single SimpleX link, it triggers `planAndConnect` for connection, suppressing normal search.
- Unread filter toggle button (right side, when search is empty).

---

<a id="ChatPreviewView"></a>

## 5. Chat Preview

**Location:** [`ChatPreviewView.kt#L44`](../../common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatPreviewView.kt#L44)

```kotlin
fun ChatPreviewView(
  chat: Chat,
  showChatPreviews: Boolean,
  chatModelDraft: ComposeState?,
  chatModelDraftChatId: ChatId?,
  currentUserProfileDisplayName: String?,
  disabled: Boolean,
  linkMode: SimplexLinkMode,
  inProgress: Boolean,
  progressByTimeout: Boolean,
  defaultClickAction: () -> Unit
)
```

### Layout

Each chat preview row contains:

| Element | Position | Content |
|---|---|---|
| Profile image | Left | `ChatInfoImage` with overlay icons for inactive contacts/groups |
| Title row | Top-right of image | Chat name (bold), verified shield (direct), timestamp. Direct chats that are ready and active are preceded by the connection network status dot; ordinary groups with a known member list are preceded by the group member connection-rate dot |
| Preview row | Below title | Last message preview or draft indicator, unread badge |
| Unread badge | Right | Circular badge with count, or dot for muted chats |

### Connection Status Dot

`chatPreviewTitle()` renders `SubscriptionStatusDot(chatModel.connectionStatus(cInfo.contact.activeConn))`
before the verified shield for `ChatInfo.Direct` rows whose contact is `ready && active` and whose
status is known. The dot is the shared component from `views/helpers/SubscriptionStatusDot.kt`; the
per-connection status map is filled from `CR.SubscriptionStatusEvt`, with
`Connection.connectionStats.subStatus` as the fallback. Nothing is rendered when no status is known.

The core only reports a connection status on subscription events, so a connection that is already up
when the app starts has no status until its connection stats are requested. `ChatListView` therefore
requested them once per session in the background: a `LaunchedEffect` over the direct chat ids takes
the chats returned by `chatsForConnectionStatus(chats, chatModel.connectionStatusRequested, statusKnown)`
(ready and active contacts whose connection has no status yet and wasn't requested in this session),
marks their `agentConnId` as requested, and calls `apiContactInfo` inside `withBGApi` — the same call
the chat uses when it is opened — storing the stats with
`ChatsContext.updateContactConnectionStats`, which the resolver reads. Failures are silent (the dot
stays hidden and the connection is not retried this session).

### Group Connection Rate Dot

For `ChatInfo.Group` rows `chatPreviewTitle()` renders `GroupMembersConnectionRateDot` before the name
when `ChatModel.groupMembersForRate[groupId]` is known and
`groupMembersSectionVisible(nextConnectPrepared, useRelays)` is true, with `connected`/`total` coming
from the same `groupMembersConnection(members, membership)` helper as the group info page. The dot is
green when every member has a ready connection, yellow when some do and grey when nobody does; nothing
is rendered while the member list is unknown, so rows never shift.

The list itself is prefetched by `ChatListView`: a `LaunchedEffect` over the group chat ids picks the
chats returned by `groupChatsForConnectionRate(chats, chatModel.groupRateRequested)` (ordinary groups,
active own membership, not requested yet), marks them requested, and requests `apiListMembers` for each
inside `withBGApi`, storing the result in `ChatModel.groupMembersForRate` on the main thread. Failures
are silent. `CR.GroupMemberUpdated` keeps the cached list fresh through
`ChatModel.updateGroupMembersForRate` (replace/append active members, drop inactive ones, ignore
uncached groups). The cache is session-local and never persisted.

### Draft Display

When `chatModelDraftChatId` matches the chat ID, the preview shows a draft indicator (pencil icon) with the draft message text instead of the last chat item.

### Inactive Indicators

- Inactive contacts: cancel icon overlay on profile image.
- Left/removed/deleted groups: cancel icon overlay.

---

<a id="ChatListNavLinkView"></a>

## 6. ChatListNavLinkView

**Location:** [`ChatListNavLinkView.kt#L37`](../../common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatListNavLinkView.kt#L37)

Routes each chat to the appropriate click action and context menu based on `chat.chatInfo`:

| ChatInfo Type | Click Action | Context Menu |
|---|---|---|
| `ChatInfo.Direct` | `directChatAction` (opens chat) | `ContactMenuItems`: mark read/unread, mute, favorite, tag, clear, delete |
| `ChatInfo.Group` | `groupChatAction` (opens chat or joins) | `GroupMenuItems`: mark read/unread, mute, favorite, tag, clear, leave, delete |
| `ChatInfo.Local` | `noteFolderChatAction` (opens notes) | `NoteFolderMenuItems`: mark read, clear, delete |
| `ChatInfo.ContactRequest` | `contactRequestAlertDialog` (accept/reject) | `ContactRequestMenuItems`: reject |
| `ChatInfo.ContactConnection` | Sets `chatModel.chatId` (opens connection info) | `ContactConnectionMenuItems`: delete |
| `ChatInfo.InvalidJSON` | Sets `chatModel.chatId` | No menu |

### Selection Highlight

On desktop, the currently selected chat (`chatModel.chatId.value == chat.id`) receives a highlight background. `nextChatSelected` state is used to suppress the bottom divider when the next chat in the list is selected.

---

## 7. Tag System

### TagsView

**Location:** [`ChatListView.kt#L1220`](../../common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatListView.kt#L1220)

Renders a horizontally scrollable row of tag chips (via `TagsRow`, which is a platform-specific `expect` composable).

Layout logic:
- If there are more than 1 collapsible preset tags and the total tag count exceeds 3, preset tags collapse into a `CollapsedTagsFilterView` dropdown.
- Otherwise, each preset tag renders as an `ExpandedTagFilterView` chip.
- User tags render as individual chips with emoji or label icon, bold when active.
- A "+" button at the end opens `TagListEditor` for creating new tags.

### Tag Interactions

- **Single tap:** Toggles the tag filter on `chatModel.activeChatTagFilter`.
- **Long press / right-click (user tags):** Opens dropdown menu with edit/delete/reorder options.
- **Unread dot:** Shown on tags that have chats with unread messages.

<a id="TagListView"></a>

### TagListView

**Location:** [`TagListView.kt#L47`](../../common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/TagListView.kt#L47)

Full-screen tag management view opened from the "+" button or long-press menu.

```kotlin
fun TagListView(rhId: Long?, chat: Chat? = null, close: () -> Unit, reorderMode: Boolean)
```

- Displays all user tags in a `LazyColumnWithScrollBar`.
- Supports drag-and-drop reordering via `rememberDragDropState` (calls `apiReorderChatTags`).
- Each tag row shows emoji/icon, name, chat count, and a checkbox if opened for a specific chat (to assign/unassign tags).
- "Create list" button opens `TagListEditor` modal.

---

<a id="UserPicker"></a>

## 8. UserPicker

**Location:** [`UserPicker.kt#L46`](../../common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/UserPicker.kt#L46)

```kotlin
fun UserPicker(
  chatModel: ChatModel,
  userPickerState: MutableStateFlow<AnimatedViewState>,
  setPerformLA: (Boolean) -> Unit
)
```

### Behavior

- **Android:** Renders as a slide-up overlay panel on the chat list, triggered by tapping the user profile button in the toolbar.
- **Desktop:** Rendered inline in the left column of `DesktopScreen`, always accessible.
- Closes automatically when any `ModalManager.start` modal opens.
- On Desktop, when there is no active user and no mobile is in use (`desktopNoUserNoRemote`), the SimpleX address and Chat preferences rows and the divider below them are hidden.
- The SimpleX address row opens `UserAddressView` in `ModalManager.start`. With no active user (`currentUser == null`) the modal draws nothing and closes itself when it is the top modal (`ModalManager.start.isLastModal`); if another screen covers it, it closes when the user goes back to it.
- The Chat preferences row closes its modal the same way when there is no active user.

### Content

| Section | Content |
|---|---|
| **Active user** | Profile image, display name, "active" indicator |
| **Other users** | List of non-hidden user profiles sorted by `activeOrder`; tapping switches user |
| **Remote hosts** | Connected remote devices (desktop linking) |
| **Settings** | Opens `SettingsView` modal |
| **Color mode** | `ColorModeSwitcher` for theme toggle |
| **Add profile** | Opens `CreateProfile` flow |
| **Lock** | Locks app (calls `AppLock.setPerformLA`) |

### State Machine

Uses `AnimatedViewState` (`GONE`, `VISIBLE`, `HIDING`) with a `MutableStateFlow` to coordinate animation between the parent screen and the picker overlay.

---

## 9. Source Files

| File | Description |
|---|---|
| `ChatListView.kt` | Main chat list view, toolbar, search, tags, filtering |
| `ChatListNavLinkView.kt` | Per-chat row routing and context menus |
| `ChatPreviewView.kt` | Chat preview row layout (image, title, last message, per-connection network status dot for direct chats) |
| `ChatHelpView.kt` | Empty-state help content |
| `ContactConnectionView.kt` | Pending connection preview row |
| `ContactRequestView.kt` | Contact request preview row |
| `ServersSummaryView.kt` | Server connection status summary |
| `ShareListNavLinkView.kt` | Share target list row (forwarding) |
| `ShareListView.kt` | Share target list (forwarding flow) |
| `TagListView.kt` | Tag management and assignment view |
| `UserPicker.kt` | User switching side panel |
| `GetStakeBanner.kt` | Crowdfunding banner and the shared banner card chrome |

---

<a id="GetStakeBanner"></a>

## 10. Crowdfunding Banner

**Location:** [`GetStakeBanner.kt#L31`](../../common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/GetStakeBanner.kt#L31)

```kotlin
fun GetStakeBanner(showDismiss: Boolean, onTap: () -> Unit, onDismiss: () -> Unit)
```

Gradient card inviting the user to invest on Wefunder. Shown only when `crowdfundingAvailable()` — always outside Play Store builds, and in Play builds only once the store country is known and is the US (or empty) — and only while `getStakeBannerDismissed` is false.

### Placement

| Where | Condition | Layout |
|-------|-----------|--------|
| Chat list | in `ChatList`'s `LazyColumn`, after `ToggleChatListCard` and before the chats | `Box(Modifier.zIndex(1f).padding(16.dp))` |
| Onboarding | inside `ConnectOnboardingView` (`views/newchat/OnboardingCards.kt`), below the pager, so it shares the pages' width limit on desktop and their dimming while a start modal is open; opens the page in `ModalManager.center` on desktop, `ModalManager.start` on Android | `padding(start/end = DEFAULT_PADDING, bottom = 8.dp)`, in a `Column` where the pager takes `weight(1f)` |

The list has a single banner slot, filled by an `if`/`else if` chain in priority order: the badge alert banner, the pitch, then the Wefunder banner. The badge alert banner shows `bannerBadgeAlert()` (`views/newchat/OnboardingCards.kt`), the current profile's alert when its kind has a banner (support ended, renewal failed, subscription ended, payment problem, subscription cancelled, renewal soon; not prepaid ending or a kind from a newer core), and one `when` over the kind at the banner site picks its title, subtitle and warning colour; its X leads to the same remind-later or dismiss alert for every kind. The renewal-failed subtitle is `renewalFailure()`: the reason in `BadgeModel.badgeState`'s `issueError` (`BadgeIssueFailure.text`), or `badges_renewal_failed_unknown` ("Your badge could not be renewed.") when the state carries none, as after an alert that arrives without a new state; the payment-problem subtitle is `badges_payment_problem_subtitle` ("The store could not charge your payment method."), not `issueError`, which in billing retry is a failed renewal request rather than the payment's reason. Each banner's `item` records itself in `ChatModel.chatListBanner` (`BadgeAlert`, `BadgePitch`, `GetStake`) in a `SideEffect`, and the pitch and Wefunder conditions start with `chatModel.bannerSlotFree(banner)` — true only while nothing else was shown this app session — so dismissing a banner never puts another in its place until restart. The alerts have no such check: an alert takes the slot whenever present, and once shown it holds it. The pitch also requires `noShownBadge()` (`views/newchat/OnboardingCards.kt`), false until `BadgeModel.isCurrent` for the current user, so it cannot take the slot from a supporter whose badge loads a moment later. `ConnectOnboardingView` applies the same `bannerSlotFree` check and records `GetStake`.

`crowdfundingAvailable()` launches an effect to load the store country, so both call sites read it in the composable body rather than inside the `LazyColumn` builder.

### Dismissal

| Preference | Set by | Effect |
|------------|--------|--------|
| `getStakeBannerTapped` | `openGetStake()` | the dismiss X appears from then on, while there are chats |
| `getStakeBannerDismissed` | the dismiss X | hides the banner in both placements |
| `supporterBannerTapped` | tapping the supporter pitch | the pitch's dismiss X appears from then on |
| `supporterBannerShown` | the pitch's dismiss X, through its "You can support SimpleX later in Settings." alert, and a successful code redemption | hides the pitch |

The badge alert banner always offers the X; only the pitch waits to be tapped once, so a user who has not looked at it cannot dismiss it unseen.

Both are in `AppPreferences.hintPreferences`, so "Reset all hints" restores the banner. The X is never offered below the onboarding cards, so the banner cannot be dismissed before the user has a chat.

Tapping the card runs `openGetStake()`, which opens `GetStakeView(showFirstImage = true)` as a card modal — `showFirstImage` decides whether the page repeats the first slide's image, which only What's New shows above its own link.

### Shared card chrome

`Modifier.bannerCard(onTap)` (size state, gradient brush, `heightIn`, `clip`, `background`, `clickable`) and `BannerDismissButton` are declared separately from `GetStakeBanner` so other banners can adopt the same chrome; the paddings stay with the caller. The gradient reuses `gradientPoints`, `lightStops` and `darkStops` from `views/newchat/OnboardingCards.kt`.

---

<a id="destroy-all-data"></a>

## 11. Destroy All Data

Source: [`views/helpers/DataDestruction.kt`](../../common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt)

The toolbar's trailing delete-forever button ([`ChatListView.kt#L689-L700`](../../common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatListView.kt#L689-L700)) is the local data destruction entry point. It is rendered only when [`destroyDataAvailable()`](../../common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt#L15-L16) is true, i.e. [`canDestroyData()`](../../common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt#L12-L13) sees a running chat engine and a created profile; starting up, onboarding and a stopped engine hide it, since there is nothing to destroy then.

Tapping it calls [`showDestroyAllDataAlert()`](../../common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt#L18-L25), a standard `AlertManager` confirmation with `destructive = true`, the `destroy_all_data_question` / `destroy_all_data_desc` strings and the `destroy_all_data_confirm` button. There is no delay and no passcode entry in the dialog: `Cancel` dismisses it, and only the confirm runs [`destroyAllData()`](../../common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt#L34-L63).

`destroyAllData()` runs in `withLongRunningApi` and:

1. waits while `chatModel.ctrlInitInProgress` is true, then stops the chat engine with `apiStopChat()` when it is running;
2. calls [`deleteChatAsync()`](../../common/src/commonMain/kotlin/chat/simplex/common/views/database/DatabaseView.kt#L549-L554) — which sends `apiDeleteStorage()` (core `APIDeleteStorage` → `deleteStorage` in `src/Simplex/Chat/Archive.hs`, closing the stores and removing both databases, their `.bak`/`.exported` copies, attachments, assets and the core temp directory), removes the database passphrase and runs `deleteChatDatabaseFilesAndState()`;
3. removes the app passcode (`ksAppPassword`) and the self-destruct passcode (`ksSelfDestructPassword`), and resets `selfDestruct`, `selfDestructDisplayName`, `performLA` and `chatStopped`, so no credential or self-destruct configuration survives the wipe;
4. clears `currentUser` / `users` / `localUserCreated`, sets `onboardingStage` to `OnboardingStage.Step1_SimpleXInfo` and closes modals and alerts;
5. calls [`reinitChatController()`](../../common/src/commonMain/kotlin/chat/simplex/common/views/localauth/LocalAuthView.kt#L104-L113), which initializes a fresh empty database. With no active user the app lands on onboarding, where the profile and the passcode are created from scratch.

This deliberately differs from the self-destruct passcode flow (`deleteStorageAndRestart` in `LocalAuthView.kt`), which reuses the self-destruct passcode as the new app passcode and creates a blank profile in place: the destroy button carries nothing over and always returns to onboarding. Errors are caught and shown as the `error_destroying_data` alert; the app keeps running with its data if the wipe fails midway.
