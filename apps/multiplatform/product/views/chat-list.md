# Chat List (Home Screen)

> **Related spec:** [spec/client/chat-list.md](../../spec/client/chat-list.md)

## Purpose

Main screen of the SimpleX Chat Android and Desktop apps. Displays all conversations sorted by last activity, serves as the navigation root, and provides access to user profiles, settings, and new chat creation.

## Route / Navigation

- **Entry point**: App launch (root view), or back-navigation from any chat
- **Presented by**: `ChatListView` composable as the default view when `chatModel.chatId == null`
- **Navigation**: `ChatListNavLinkView` handles click routing to `ChatView` for each chat type
- **UserPicker**: Triggered by tapping the user avatar in the toolbar; presents `UserPicker` as a custom sheet (Android: bottom sheet overlay; Desktop: sidebar panel)

## Platform Layout

| Platform | Layout |
|---|---|
| Android | Single-column list; toolbar at top or bottom (one-hand UI); FAB for new chat |
| Desktop | 3-column layout: chat list (left), chat view (center), info/detail panel (right via `ModalManager.end`) |

## Page Sections

### Toolbar (`ChatListToolbar`)

| Element | Location | Behavior |
|---|---|---|
| User avatar button | Leading | Opens `UserPicker` sheet (profile switcher, address, settings, preferences, connect to desktop/mobile) |
| "Your chats" title | Center | Tappable to scroll list to top |
| Connection status indicator (`SubscriptionStatusIndicator`) | Adjacent to title | Shows SMP server subscription status; taps open `ServersSummaryView` |
| New chat button (pencil icon) | Trailing (one-hand UI) or FAB (standard) | Opens `NewChatSheet` modal via `showNewChatSheet()` |
| Active call indicator | Trailing (Desktop, one-hand UI) | `ActiveCallInteractiveArea` shown when a call is active |
| Updating progress | Trailing | Shows progress circle/indicator during database updates |
| Stopped indicator | Trailing | Red warning icon when chat engine is stopped |
| Destroy data button | Trailing | Red delete-forever icon; shown only while the chat engine runs and a profile exists. Opens the destructive confirmation below |

The toolbar supports two layout modes controlled by `appPrefs.oneHandUI`:
- **Standard (top)**: `DefaultAppBar` at top with `NavigationButtonMenu` leading, title center, buttons trailing. FAB at bottom-right for new chat.
- **One-hand UI (bottom)**: Toolbar at bottom of screen with `Column(Modifier.align(Alignment.BottomCenter))`; list rendered with `reverseLayout = true`; no FAB (new chat button is inline in toolbar).

### Destroy All Data

A red delete-forever button at the trailing edge of the toolbar deletes everything stored locally, without entering a passcode and without any delay:

1. Tapping it opens a destructive confirmation dialog ("Destroy all data?"). Nothing is deleted unless the user confirms; `Cancel` dismisses it.
2. Confirm stops the chat engine, deletes the chat and agent databases, attachments, wallpapers, assets, temporary directories and notifications through the core (`apiDeleteStorage` plus the client-side file cleanup).
3. Both passcodes are removed with the data — the app passcode and the self-destruct passcode — and the app lock is turned off, so the new passcode is set up from scratch.
4. The app returns to onboarding (`Step1_SimpleXInfo`): a new profile is created there, and the onboarding flow asks to set a new passcode.

The button is hidden while the app is starting, on the onboarding screens, and when the chat engine is stopped, because there is no profile to destroy in those states. If deleting fails, an error alert is shown and the app keeps running with its data.

The same destruction also runs without the confirmation when a connected PanicKit trigger app
(Ripple) sends its `TRIGGER` signal: the Android responder `PanicResponderActivity` verifies the
connected trigger package, then calls `destroyAllDataFromPanicSignal()` (RULE-36). The button is
the only path that shows the confirmation dialog; the panic signal destroys immediately and the app
returns to onboarding.

### Search Bar (`ChatListSearchBar`)

| Element | Description |
|---|---|
| Search icon | Magnifying glass icon at leading edge |
| Text field | `SearchTextField` with placeholder "Search or paste SimpleX link" |
| Filter button | `ToggleFilterEnabledButton` (filter icon) toggles unread-only filter; shown when search text is empty |
| Clear button | Appears when text is entered; `BackHandler` clears search on back |

Behavior:
- Filters chat list in real-time by contact/group name via `filteredChats()`
- Detects pasted SimpleX links (`strHasSingleSimplexLink`) and triggers `planAndConnect()` connection dialogue
- In one-hand UI mode, search bar appears below tag filters with IME spacer; in standard mode, above tag filters

### Chat Filter Tags (`TagsView`)

Managed by `chatModel.userTags`, `chatModel.presetTags`, and `chatModel.activeChatTagFilter`:

| Filter | `PresetTagKind` | Icon | Description |
|---|---|---|---|
| Group Reports | `GROUP_REPORTS` | Flag | Chats with moderation reports (non-collapsible) |
| Favorites | `FAVORITES` | Star | User-favorited chats |
| Contacts | `CONTACTS` | Person | Direct contacts and contact requests |
| Groups | `GROUPS` | Group | Group conversations (non-business) |
| Business | `BUSINESS` | Work | Business chat conversations |
| Notes | `NOTES` | Folder | Notes to self |
| Custom tags | `UserTag(ChatTag)` | Label/emoji | User-created tags with custom emoji and name |
| Unread | `ActiveFilter.Unread` | Filter list icon | Chats with unread messages (toggle via filter button) |

Display logic:
- When collapsible preset tags exceed 3 total (with user tags), they collapse into a `CollapsedTagsFilterView` dropdown menu
- Non-collapsible tags (`GROUP_REPORTS`) always show expanded
- User tags show with emoji or label icon; long-press opens `TagsDropdownMenu` (edit, delete, change order)
- "+" button at end opens `TagListEditor` for creating new tags

### Chat Preview Rows (`ChatPreviewView`)

Each row rendered by `ChatPreviewView` inside `ChatListNavLinkView`:

| Element | Description |
|---|---|
| Avatar | `ProfileImage` with overlay icons (inactive contact, left/removed group member) |
| Chat name | Display name with verified icon for verified contacts; colored for pending/connecting states. Direct chats that are ready and active are preceded by the shared connection network status dot (`SubscriptionStatusDot`: filled green circle = connected, pending icon = connecting, error icon = subscription removed or missing) when a status is known for the contact's connection. Ordinary group chats are preceded by the group member connection-rate dot (`GroupMembersConnectionRateDot`: green = all members connected, yellow = some, grey = none) |
| Last message preview | Truncated text of most recent message; draft indicator with edit icon; attachment icons |
| Timestamp | Relative time of last activity |
| Unread badge | Numeric count badge; distinct styling for mentions |
| Muted indicator | Bell-off icon when notifications are muted |
| Favorite indicator | Star icon for favorited chats |
| Incognito indicator | Shows when connected via incognito profile |
| Connection status | Shows connecting/pending state for incomplete connections |

Chat types handled by `ChatListNavLinkView`:
- `ChatInfo.Direct` -- direct contact chat
- `ChatInfo.Group` -- group chat (with in-progress indicator for joining)
- `ChatInfo.Local` -- note-to-self folder
- `ChatInfo.ContactRequest` -- incoming contact request (tap shows accept/reject alert)
- `ChatInfo.ContactConnection` -- pending connection (tap opens `ContactConnectionView`)

The group connection-rate dot needs the member list, which the home screen does not otherwise
load: when the chat list is shown, `ChatListView` asks `chatModel.controller.apiListMembers` for every
ordinary group once per session (`groupChatsForConnectionRate` skips channels, groups whose own
membership is inactive and groups already requested), stores the result in the session-local
`ChatModel.groupMembersForRate` and keeps it fresh from `CR.GroupMemberUpdated` events
(`ChatModel.updateGroupMembersForRate`). The dot is rendered only once the list is known, reuses the
same `groupMembersConnection`/`groupMembersConnectionRate` helpers as the group info page, and is
hidden for relay groups or groups in `nextConnectPrepared`, exactly like the info-page member section.

The network status dot of a direct chat needs the connection status, and the core only reports one on
subscription events: a connection that was already up when the app started has none, which is why the
dot used to appear only after the chat had been opened once. `ChatListView` therefore requests the
connection stats of the ready and active direct chats whose status is still unknown once per session
in the background (`chatsForConnectionStatus` + `ChatModel.connectionStatusRequested`, with
`apiContactInfo` just like opening the chat), so the dots are there right after startup. The request is
silent on failure and each connection is asked at most once per session.

### Chat List Order

The list itself follows the order of `ChatModel.chats`: the order the core returns, with the chats that
received an update popped to the front by `ChatsContext` (sorted by their last activity).

`ChatListView` then applies `favoritesPinnedFirst(filteredChats(...), appPrefs.favoritesAsPinned.state.value)`:
when the "Treat favorites as pinned" switch (Settings → Chat list) is on, the chats whose
`chatSettings.favorite` is true — contacts and groups alike — are moved to the top as a stable group,
and the remaining chats keep their order. The switch changes the displayed order only: nothing is sent
to the core, no per-chat state is added, and switching it off restores the previous order. Lists that
reuse `filteredChats` (e.g. the share sheet) are not reordered.

### Context Menu (Long Press / Right Click)

Each chat type provides specific dropdown menu items:

| Chat Type | Menu Items |
|---|---|
| Direct contact | Mark read/unread, toggle favorite, toggle notify, tag list, clear chat, delete contact |
| Group | Mark read/unread, toggle favorite, toggle notify, tag list, clear chat, archive all reports (moderator, when reports exist), leave group, delete group |
| Note folder | Mark read/unread, clear notes |
| Contact request | Accept, reject |
| Contact connection | Set name/alias, delete |

### Floating Elements

| Element | Condition | Description |
|---|---|---|
| One-hand UI card (`ToggleChatListCard`) | `oneHandUICardShown == false` | Dismissible card introducing bottom toolbar mode with toggle switch |
| Address creation card (`AddressCreationCard`) | `addressCreationCardShown == false` | Prompts user to create a SimpleX address; tappable card opens `UserAddressLearnMore` |
| FAB (new chat button) | Standard mode, search empty, chat running | `FloatingActionButton` at bottom-right, pencil icon, opens `NewChatSheet` |
| Crowdfunding banner (`GetStakeBanner`) | `crowdfundingAvailable()` and not dismissed | Gradient card above the chats, and below the onboarding cards when there are no conversations; opens `GetStakeView`. The dismiss X appears once the banner has been tapped and there is at least one chat; dismissing hides it until hints are reset |

### Empty States

| State | Display |
|---|---|
| Loading | "Loading chats..." centered text |
| No chats | "You have no chats" centered text |
| No filtered chats | "No chats in list [tag name]" or "No unread chats" with clickable filter reset |
| No search results | "No chats found" centered text |

## Source Files

| File | Path |
|---|---|
| `ChatListView.kt` | `views/chatlist/ChatListView.kt` |
| `ChatListNavLinkView.kt` | `views/chatlist/ChatListNavLinkView.kt` |
| `ChatPreviewView.kt` | `views/chatlist/ChatPreviewView.kt` |
| `UserPicker.kt` | `views/chatlist/UserPicker.kt` |
| `TagListView.kt` | `views/chatlist/TagListView.kt` |
| `GetStakeBanner.kt` | `views/chatlist/GetStakeBanner.kt` |
