# Custom data and download folders on desktop

Date: 2026-11-17 · Baseline: SimpleX Chat 7.1.4 · Scope: `apps/multiplatform` + `desktop/` (client only)

## 1. Problem statement

The desktop app keeps its database, attachments, wallpapers, core temp folder and single-instance lock
under one folder that was hard-coded in `DesktopPlatform` (`dataPath`: `~/.local/share/simplex`,
`%AppData%\SimpleX`, or the macOS Application Support folder). Users can only move their data by hand,
and the app can never live on a different volume — a real limitation when the home partition is small
or the data belongs on an encrypted, synced or externally mounted disk.

Saving files has a related but separate gap: `FileChooserLauncher` always opens the platform save
dialog, so there is no "remembered" folder and no way to save a received file without a dialog.

## 2. Requirements (confirmed with the user)

1. Data folder: in-app switch, with the option to copy the existing data or start with the empty
   folder, and an explicit restart requirement.
2. Data folder: additionally overridable with a `--data-dir` launch argument.
3. Download folder: the save dialog opens there, **and** an optional "save without asking" mode.
4. When switching, the whole data folder moves (database, attachments, wallpapers, remote hosts,
   core temp) — the config folder stays put.
5. Full workflow: implementation, tests, product/spec docs, plan record and a `diff/` patch.

## 3. Key constraint: the folder must be known before anything reads it

`dataDir` is an `actual val` evaluated on first access, and everything derives from it: the
single-instance lock (`simplex.started`), `dbAbsolutePrefixPath` passed to `chatMigrateInit`,
`filesDir`/`appFilesDir`, `wallpapersDir`, `coreTmpDir`. The Haskell core binds the database path at
`initChatController`, so the folder cannot change inside a running process; a restart is the only
correct semantics. That is why the settings flow always ends with a restart notice rather than an
"applied" message.

The pointer that remembers the chosen folder therefore lives in the **config** folder
(`<configPath>/data_dir`), which does not depend on the data folder. Storing it inside the data folder
would lose the pointer exactly when the data moves.

## 4. Design

### Resolution order (`DataDir.kt`)

| Priority | Source | Notes |
|---|---|---|
| 1 | `--data-dir <path>` / `--data-dir=<path>` | `parseDataDirArg`; `argsWithoutDataDir` strips it before link detection so a link passed in the same launch is still recognised |
| 2 | `<configPath>/data_dir` | One line with the absolute path; a blank or unreadable pointer falls back to the default |
| 3 | `desktopPlatform.dataPath` | The previous hard-coded behaviour |

`desktopLaunchArgs` is set as the first statement of `main` (before `acquireSingleInstance`, which
already reads `dataDir`). A pointer equal to the default path is reported as `DEFAULT`, so the reset
row disappears once the user is back on the default. The pointer is written through a temporary file
and a move; `null` deletes it.

### Switching (`DesktopStorageSection.kt`, `DataDirActions.kt`)

- `checkDataDirMove` rejects the same folder, a folder nested in the current one, a parent of it, and
  a non-empty folder, each with its own message.
- The app asks "copy data / use empty folder". Copying keeps the source untouched and excludes
  `simplex.started` (the running instance's lock) plus the `simplex.show` signals; the pointer is
  written only after the copy succeeds, so an interrupted copy leaves the next start on the current
  folder.
- When the folder came from `--data-dir`, the argument wins on every start; the app explains that
  instead of writing a pointer the next start would ignore.

### Download folder (`DownloadDir.kt`)

- `downloadDir` (`"DesktopDownloadDir"`) is the save dialog's initial folder; `null` keeps the
  chooser's own last location. A configured folder that disappeared (unmounted volume) falls back to
  the platform default instead of failing every save.
- `saveWithoutAsking` (`"DesktopSaveWithoutAsking"`, off by default) saves chat attachments directly;
  it requires a configured folder, because the platform default alone should not silently change where
  files go. `silentSaveTarget` picks a numeric suffix when the name is taken, by a file or a folder.
- Only attachments are silent: `FileChooserLauncher.attachmentSave` is set by `rememberSaveFileLauncher`.
  The database archive and theme export keep their dialogs.

None of this is in `AppSettings`: both values are machine-specific paths (same reasoning as the
desktop Enter-key bindings).

## 5. Files changed

| File | Change |
|---|---|
| `common/src/desktopMain/.../platform/DataDir.kt` | New: argument parsing, pointer file, resolution, move checks, copy |
| `common/src/desktopMain/.../platform/DownloadDir.kt` | New: download folder resolution, silent save target |
| `common/src/desktopMain/.../platform/Files.desktop.kt` | `dataDir` from `resolveDataDir`; `attachmentSave`; dialog `initialDir`; silent save |
| `common/src/desktopMain/.../views/usersettings/DesktopStorageSection.kt` | New: storage settings block |
| `common/src/desktopMain/.../views/usersettings/DataDirActions.kt` | New: validation, copy confirmation, pointer write, restart notice |
| `common/src/desktopMain/.../views/usersettings/SettingsView.desktop.kt` | (actual `DesktopStorageSection` lives in its own file) |
| `common/src/commonMain/.../views/usersettings/SettingsView.kt` | `expect fun DesktopStorageSection()`, rendered after the message-sending block |
| `common/src/androidMain/.../views/usersettings/SettingsView.android.kt` | Empty actual |
| `common/src/commonMain/.../platform/Files.kt` | `FileChooserLauncher.attachmentSave` |
| `common/src/androidMain/.../platform/Files.android.kt` | Android actual for the new property |
| `common/src/commonMain/.../views/chat/item/CIFileView.kt` | `rememberSaveFileLauncher` marks the launcher as an attachment save |
| `common/src/desktopMain/.../DesktopApp.kt` | `DialogParams.initialDir` |
| `common/src/desktopMain/.../views/helpers/DefaultDialog.desktop.kt` | Both choosers honour `initialDir` |
| `common/src/commonMain/.../model/SimpleXAPI.kt` | `downloadDir`, `saveWithoutAsking` |
| `common/src/desktopMain/.../AppLinks.kt` | `linkFromArgs` strips `--data-dir` |
| `desktop/src/jvmMain/.../desktop/Main.kt` | `desktopLaunchArgs = args` before any `dataDir` read |
| `common/src/commonMain/moko-resources/{base,zh-rCN}/strings.xml` | Storage strings |

## 6. Tests

`common/src/desktopTest/kotlin/chat/simplex/app/DataDirTest.kt`, 12 cases: both argument forms, missing
values, last-wins and value-skipping, argument stripping for link detection, priority of argument over
pointer over default, pointer equal to default, blank/missing pointer, pointer round-trip and reset
(no leftover `.tmp`), the four rejection reasons, copying a tree without the instance lock, and silent
save naming for free/taken/folder/blank names.

Full `:common:desktopTest`: 48 classes, 450 tests, 0 failures (desktop + Android compilations also pass).

## 7. Not done / deliberate limits

- No automatic restart: restarting the app from inside itself is platform-specific and risky, so the
  app asks the user (consistent with the existing database import flows).
- The config folder is not customisable; that would need a bootstrap file outside both folders.
- Migrating does not delete the old folder: keeping it is the safety net if the user changes their mind.
