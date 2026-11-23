package chat.simplex.common.views.usersettings

import androidx.compose.foundation.layout.Row
import androidx.compose.material.*
import androidx.compose.runtime.*
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.*
import chat.simplex.common.views.helpers.*
import chat.simplex.res.*
import dev.icerock.moko.resources.StringResource
import java.io.File
import java.io.IOException

internal suspend fun FileChooserLauncher.launchDirectory() {
  chooseDirectory = true
  launch("")
}

internal fun dataDirSource(): DataDirSource =
  resolveDataDir(File(desktopPlatform.dataPath), desktopLaunchArgs, dataDirPointerFile).source

/**
* Validates the picked folder before touching anything: copying into a nested folder or into an
* already used one would either loop or mix two profiles. A launch argument wins over the pointer,
* so switching from it is refused instead of silently doing nothing on the next start.
* */
internal fun changeDataDir(target: File, currentDataDir: File) {
  val check = checkDataDirMove(currentDataDir, target, dataDirEntries(target))
  when (check) {
    DataDirMoveCheck.SAME_DIRECTORY -> toast(MR.strings.data_directory_same)
    DataDirMoveCheck.TARGET_INSIDE_SOURCE -> toast(MR.strings.data_directory_inside_source)
    DataDirMoveCheck.SOURCE_INSIDE_TARGET -> toast(MR.strings.data_directory_source_inside_target)
    DataDirMoveCheck.TARGET_NOT_EMPTY -> toast(MR.strings.data_directory_not_empty)
    DataDirMoveCheck.OK -> {
      if (parseDataDirArg(desktopLaunchArgs) != null) {
        // A stored pointer would be ignored while the argument is passed, so say it instead of
        // writing a setting that appears to have no effect.
        AlertManager.shared.showAlertDialog(
          title = generalGetString(MR.strings.data_directory),
          text = generalGetString(MR.strings.data_directory_arg_overrides),
        )
        return
      }
      askMoveDataDir(target, currentDataDir)
    }
  }
}

private fun toast(res: StringResource) =
  AlertManager.shared.showAlertMsg(generalGetString(MR.strings.data_directory), generalGetString(res))

private fun askMoveDataDir(target: File, currentDataDir: File) {
  AlertManager.shared.showAlertDialogButtons(
    title = generalGetString(MR.strings.data_directory_move_title),
    text = generalGetString(MR.strings.data_directory_move_text),
  ) {
    Row {
      TextButton({ AlertManager.shared.hideAlert(); applyDataDir(target, currentDataDir, copyData = false) }) {
        Text(generalGetString(MR.strings.data_directory_move_empty))
      }
      TextButton({ AlertManager.shared.hideAlert(); applyDataDir(target, currentDataDir, copyData = true) }) {
        Text(generalGetString(MR.strings.data_directory_move_copy))
      }
    }
  }
}

/**
* The pointer is written only after a successful copy, so a failed or interrupted copy leaves the
* app on the current folder on the next start.
* */
private fun applyDataDir(target: File, currentDataDir: File, copyData: Boolean) {
  withLongRunningApi {
    try {
      target.mkdirs()
      if (!target.isDirectory) {
        AlertManager.shared.showAlertMsg(
          generalGetString(MR.strings.data_directory),
          generalGetString(MR.strings.data_directory_cannot_create).format(target.path)
        )
        return@withLongRunningApi
      }
      if (copyData) {
        copyDataDir(currentDataDir, target)
      }
      if (writeDataDirPointer(dataDirPointerFile, target.path)) {
        if (copyData) {
          AlertManager.shared.showAlertMsg(
            generalGetString(MR.strings.data_directory_move_title),
            generalGetString(MR.strings.data_directory_copied).format(target.path) + "\n\n" +
              generalGetString(MR.strings.data_directory_restart_required)
          )
        } else {
          AlertManager.shared.showAlertMsg(
            generalGetString(MR.strings.data_directory),
            generalGetString(MR.strings.data_directory_restart_required)
          )
        }
      }
    } catch (e: IOException) {
      Log.e(TAG, "data dir: switch failed: ${e.stackTraceToString()}")
      AlertManager.shared.showAlertMsg(
        generalGetString(MR.strings.data_directory),
        generalGetString(MR.strings.data_directory_copy_failed).format(e.message ?: e.toString())
      )
    }
  }
}

internal fun resetDataDir() {
  if (writeDataDirPointer(dataDirPointerFile, null)) {
    AlertManager.shared.showAlertMsg(
      generalGetString(MR.strings.data_directory),
      generalGetString(MR.strings.data_directory_restart_required)
    )
  }
}

internal fun setDownloadDir(dir: File) {
  if (dir.isDirectory || dir.mkdirs()) {
    appPrefs.downloadDir.set(dir.path)
  } else {
    AlertManager.shared.showAlertMsg(
      generalGetString(MR.strings.download_directory),
      generalGetString(MR.strings.data_directory_cannot_create).format(dir.path)
    )
  }
}
