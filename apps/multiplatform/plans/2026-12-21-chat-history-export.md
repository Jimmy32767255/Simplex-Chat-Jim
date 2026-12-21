# Chat history export to TXT

## Goal

Add a chat history export to the settings: a page to pick chats and filters, then one TXT file per chat
written into a chosen folder, with the same message text multi-select copy produces.

## Decisions taken with the user

- **Several chats per export, one file per chat.** The user asked for multiple chats but each chat in
  its own file, chosen by picking a folder, with the file named after the chat.
- **Both platforms pick a folder.** Android gets Storage Access Framework directory access rather than
  the one-document-per-save dialog, so both platforms behave the same.
- **File name is the chat name alone.**
- **Filters: kind (checkbox), direction (radio), date range (two optional dates, inclusive).**
- **Format follows the sample at `SxC-Jim_ChatLogExport_<chat>.txt`** the user provided: a header with
  `SimpleX Chat / Fork / Ver / User / <kind>: <chat> / Introduction / E2EE`, a `---Welcome-Msg---`
  section, then `---Chat-Log-Export---` and the messages as "sender, time" over the body.

## Implementation

1. `model/ChatExport.kt` — pure functions: `ChatExportFilter`, `ChatExportTarget`,
   `ChatItem.exportKind()`, `chatExportKeeps()`, `chatItemsToExport()`, `chatExportText()`,
   `chatExportHeader()`, `chatExportWelcome()`, `chatName()`, `chatExportFileName()`,
   `uniqueExportFileNames()`, `parseExportDate()`, `exportTimeText()`.
2. `views/chat/ChatHistoryExport.kt` — `loadFullChatHistory()` pages with `Initial` then `Before`,
   reverses and de-duplicates; `buildChatExportFiles()` turns a selection into `(name, text)` pairs.
3. `platform/Files.kt` + actuals — `ExportDir` and `ExportDirLauncher` with
   `rememberExportDirLauncher`: desktop folder chooser writing plain files, Android
   `OpenDocumentTree` + `DocumentsContract.createDocument`.
4. `views/usersettings/ChatExportView.kt` — the page; entry in the settings "Chat list" section.
5. Strings in `moko-resources/{base,zh-rCN}/strings.xml`; test in `ChatExportTest.kt`.

## Test plan

- `ChatExportTest`: kind classification, every filter dimension and their combination, inclusive date
  bounds, deleted items, file naming (separators, Windows characters, blank, duplicates), date parsing,
  header fields, welcome message, full text layout, filter applied to the text, empty selection.
- Compile `:common:compileKotlinDesktop` and `:common:compileDebugKotlinAndroid`.
- Run `:common:desktopTest`.

## Limits

- The export is a snapshot: it does not download files or media, and an event row exports as the copy
  renders it.
- Native core is untouched, and no `AppSettings` field is added.
