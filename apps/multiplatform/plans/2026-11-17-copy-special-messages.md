# Copying selections that contain special messages

Date: 2026-11-17 · Baseline: SimpleX Chat 7.1.4 · Scope: `apps/multiplatform` (client only)

## 1. Problem statement

The multi-select copy button does nothing at all when the selection contains a special item:
re-negotiation of the encryption (ratchet sync), connection and address changes, member added /
connected / removed, feature and preference changes, calls, group invitations, and media with no
caption.

Root cause is the enablement, not the copy itself. `recheckItems` in `SelectableChatItemToolbars.kt`
folds every selected item with `canCopyChatItem(ci)`, which requires `content.msgContent != null`.
A single special item in the selection therefore disables the button (`enabled = false`), so the click
is swallowed and nothing happens — not even a copy of the other, normal messages.

There is a second, related gap: the same `msgContent != null` condition is what makes the single-item
context menu show **Copy** at all, so a special item has no Copy action there either.

## 2. Requirements (confirmed with the user)

1. Every item that can be selected must be copyable; the button must never be disabled just because one
   of the selected items is special.
2. A normal message is copied exactly as it is shown today (sender, send time, latest text, quote line).
3. Media without text is copied as a placeholder the user recognises, e.g. `[语音消息]` / `[图片]`,
   following the interface language.
4. Special items are copied as `time` + newline + the event description, i.e. the same two-line shape as
   a normal message, only without a sender name. They are copied one by one, NOT merged the way the
   chat view merges consecutive events.
5. Media with a caption keeps the caption under the placeholder.
6. The single-item context menu gets the same Copy action for special items.
7. When the selection yields nothing at all (e.g. only deleted items), show a toast saying there is
   nothing to copy, instead of silently doing nothing.
8. Full workflow: implementation, tests, product/spec docs, plan record and a `diff/` patch.

## 3. Design

### 3.1 One copyable-text resolver

`ciCopyBody(ci, isChannel)` replaces the body of `chatItemToText`. It keeps the existing header rule
(`sender, time` or `time`) and derives the body from the content:

| Content | Body |
|---|---|
| text, link, chat-link or file message | the existing `ChatItem.text(isChannel)` (the text, or the file name when there is none) |
| `MCImage` / `MCVideo` / `MCVoice` | the placeholder `[image]` / `[video]` / `[voice message]` (new strings `copy_image_placeholder`, `copy_video_placeholder`, `copy_voice_placeholder`), with the caption on the next line when the user typed one — the placeholder always stands for the attachment itself, so a captioned image does not lose it |
| event / feature / preference content | `content.text(isChannel)`, i.e. exactly the description the chat renders; a received group event is prefixed by the member name the chat shows (`memberDisplayName`), because event texts such as “已连接” have no subject. Event items have NO sender name in the header (the chat has no sender row for them), so the timestamp line is bare |
| call / invitation / decryption error / moderated content | `content.text(isChannel)`, the description the chat renders, with the usual `sender, time` header because the chat shows a sender row for these |

Media body: the placeholder is what the user sees for the attachment itself; a caption (the user's own
text) is never dropped.

### 3.2 Enablement and the empty result

`canCopyChatItem` becomes "the item is not live, not a report, not deleted, and its content produces
some text". Deleted items keep being skipped from the copied text (`chatItemsToText`), and the header
alone never counts as text. `recheckItems` therefore enables the button whenever something is selected,
instead of requiring ALL of the selected items to be copyable.

Because the button can now be enabled while the selection still copies to nothing (the reachable case
is a selection of deleted items, which the chat still lets the user tick), `copyItems` checks the
composed text and shows `nothing_to_copy` instead of putting an empty string on the clipboard and
claiming "Copied to clipboard".

### 3.3 Single-item Copy

The condition `cItem.content.msgContent != null && ...` of `MsgContentItemDropdownMenu` in
`ChatItemView.kt` guards the whole normal-message menu (reactions, reply, edit, forward, select), so it
MUST NOT be widened. Instead `SpecialItemDropdownMenu` (Copy, Info, Delete, Select) is used by the event,
feature, call and invitation branches, and `DeleteItemMenu` gains the same Copy for the decryption-error,
preference and invalid-JSON branches. Copy reuses the same resolver through `ciTextWithQuote`, so the
single-item and the multi-item forms agree.

## 4. Implementation steps

1. `model/ChatModel.kt`: rewrite `canCopyChatItem`, add `ciCopyBody` (body plus the event/media rules),
   keep `chatItemToText` / `chatItemsToText` / `selectedChatItemsInOrder` signatures, add
   `copyItemsText` (the selection → text entry point used by the view).
2. `SelectableChatItemToolbars.kt`: enable Copy for any non-empty selection and let the copy itself skip
   the items that yield no text; the 200-item cap stays as the delete limit.
3. `views/chat/ChatView.kt`: `copyItems` composes with `copyItemsText` and warns when empty.
4. `views/chat/item/ChatItemView.kt`: Copy for special items in the context menu.
5. `moko-resources/base/strings.xml` + `zh-rCN/strings.xml`: the placeholders and `nothing_to_copy`.
6. Tests in `common/src/commonTest/.../SelectedMessagesCopyTest.kt`.
7. Docs: `product/views/chat.md`, `product/rules.md` (RULE-26), `spec/client/chat-view.md`,
   `spec/impact.md`, `product/concepts.md` (PC42), `TODO.md`.

## 5. Adversarial self-review

- A channel post is a received group item without a sender name (`ciSenderName` returns null) — the
  header correctly degrades to the bare time.
- A received group event shows the member name in the chat as a separate styled prefix; the copy
  prefixes `memberDisplayName` only for `CIDirection.GroupRcv`, which is exactly where the chat shows
  it, and skips it for an own (sent) event, which the chat does not name.
- The merged-events display groups consecutive `MemberConnected` items into one line; the copy stays
  per item by design (requirement 4), so a selection of three connected members yields three lines
  while the chat shows one. This is the documented trade-off: the copy follows what the user ticked.
- Reports are still excluded: their content is not the user's message and `MCReport` text would leak
  a report body into a copy the user did not intend.
- Live (voice being recorded) dummies stay excluded: they have no final text.
- Copying must not trigger a network call: everything comes from the `ChatItem` in the model.
