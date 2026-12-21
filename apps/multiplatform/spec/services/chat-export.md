# Chat history export (TXT)

Exporting chat history writes one plain-text file per selected chat into a folder the user chooses.
The message text is produced by the same formatters the multi-select copy uses, so an exported
conversation and a copied selection never disagree.

## Scope

- Client only: every message comes from `apiGetChat` pages already available through the Core. No
  new Core command, no protocol change, no `AppSettings` field.
- One file per chat, named after the chat. A selected set of chats produces a set of `*.txt` files.
- The export is a snapshot of the messages the model can load; it does not download files or media.

## Entry point

Settings → *Chat list* section → **Export chat history** (`SettingsView.kt`). The page is a modal
(`ChatExportView.kt`), so it can be opened while a chat is running and it keeps the chat list intact.

## Filters

`ChatExportFilter` (in `model/ChatExport.kt`) applies every selected condition:

| Field | Meaning |
|---|---|
| `textMessages` | Text, links, and attachments that carry a caption |
| `mediaMessages` | Attachments without a caption: image, video, voice, file (exported as the copy placeholders) |
| `events` | Centred event rows: membership, profile, group feature/preference changes, calls, invitations |
| `sentOnly` | `null` keeps both directions; `true` keeps sent, `false` keeps received |
| `fromDate` / `untilDate` | Inclusive bounds on the send time (`meta.itemTs`), `null` means unbounded |

A message is exported when it matches all of them. Deleted items are always dropped, because the copy
skips them too and an export must not contain tombstones.

The kind of a message is decided once (`ChatItem.exportKind()`): an event row is `EVENT`, an
attachment without a caption is `MEDIA`, and anything else that yields text is `TEXT`.

## Loading the full history

`loadFullChatHistory` (`views/chat/ChatHistoryExport.kt`) pages through `apiGetChat`:

1. The first page is `ChatPagination.Initial(EXPORT_PAGE_SIZE)`, the page size the chat view preloads.
2. Each further page asks for `ChatPagination.Before(oldestLoadedId, EXPORT_PAGE_SIZE)`, so the loader
   walks towards the beginning of the conversation.
3. Pages arrive newest-first, so they are reversed and de-duplicated by item id; a page that yields no
   new messages ends the loop, and a page counter guards against a misbehaving Core.

A chat that disappeared meanwhile yields an empty list, and one failing chat does not stop the others.

## Format

The layout follows the sample the user provided:

```
SimpleX Chat
Fork: Jim
Ver: 7.1.10(181)
User: <own profile name>
Group: <chat name>            (Contact / Note for direct chats and notes)
Introduction: <chat description or (None)>
E2EE: Quantum resistant

---Welcome-Msg---

<group description or (None)>

---Chat-Log-Export---

<sender, yyyy/MM/dd HH:mm>
<body>
```

- The metadata lines come from the app version (`appVersionInfo`) and the chat itself, so the file
  records which build and which peer it belongs to.
- The welcome message is the group description — the field the group info page edits. Direct chats and
  notes have none and render `(None)`.
- Each message is rendered by `chatItemToText`, the copy formatter: the sender name (local alias
  first), the absolute send time (`preferredAbsoluteTimestampText`, `yyyy/MM/dd HH:mm`, 12/24-hour
  following the time-format setting), then `ciTextWithQuote` — the quote line when the message replies
  to one, then the body. This keeps the export identical to multi-select copy.
- Messages are separated by an empty line and follow conversation order, oldest first.

## File naming

`chatExportFileName` uses the chat name alone (local alias first, falling back to the display name),
not `chatViewName` — that one appends ` / full name` for the chat list and would leak a slash.
Path separators and the characters Windows rejects (`: * ? " < > |`) become `_`, control characters
become `_`, a blank name becomes `chat`, and the extension is `.txt`. `uniqueExportFileNames` appends
` (2)`, ` (3)`, … to a repeated name inside one export, so a single exported chat keeps the plain name.

## Writing the files

`ExportDir` is the platform contract; `rememberExportDirLauncher` picks the folder:

- **Desktop** (`Files.desktop.kt`): the save dialog is opened with no filename, which makes it a folder
  chooser; each file is written with `File(dir, name).writeText(..., UTF_8)`.
- **Android** (`Files.android.kt`): `ActivityResultContracts.OpenDocumentTree` returns a tree uri and
  the export asks for persistent write permission for it. Each file is created with
  `DocumentsContract.createDocument(contentResolver, parentUri, "text/plain", name)` and written through
  `contentResolver.openOutputStream`. `DocumentsContract` is part of the platform, so no extra
  dependency is added.

`ExportDir.writeAll` returns how many files were written; the page reports the count, and a zero means
the export failed (the folder was not writable or every chat failed to load).
