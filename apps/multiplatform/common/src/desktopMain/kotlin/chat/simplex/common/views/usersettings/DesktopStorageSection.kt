package chat.simplex.common.views.usersettings

import SectionDividerSpaced
import SectionItemView
import SectionTextFooter
import SectionView
import TextIconSpaced
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.ui.Modifier
import androidx.compose.runtime.*
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.*
import chat.simplex.common.views.helpers.*
import chat.simplex.res.*
import dev.icerock.moko.resources.compose.painterResource
import dev.icerock.moko.resources.compose.stringResource
import java.io.File
import java.net.URI

/**
* Desktop-only "Storage" section: where the data lives and where files are saved.
* Spec: product/views/settings.md#storage-section-desktop-only
* */
@Composable
actual fun DesktopStorageSection() {
  val currentDataDir = remember { dataDir }
  val source = remember { dataDirSource() }
  val downloadDir = remember { appPrefs.downloadDir.state }
  val chooseDataDir = rememberFileChooserLauncher(false) { to: URI? ->
    if (to != null) changeDataDir(File(to.toFile().absolutePath), currentDataDir)
  }
  val chooseDownloadDir = rememberFileChooserLauncher(false) { to: URI? ->
    if (to != null) setDownloadDir(File(to.toFile().absolutePath))
  }

  SectionDividerSpaced()
  SectionView(stringResource(MR.strings.settings_desktop_storage)) {
    SectionItemView({
      withLongRunningApi { chooseDataDir.launchDirectory() }
    }) {
      Icon(painterResource(MR.images.ic_folder_open), null, tint = MaterialTheme.colors.secondary)
      TextIconSpaced()
      Column(Modifier.weight(1f)) {
        Text(stringResource(MR.strings.data_directory))
        Text(
          currentDataDir.path,
          color = MaterialTheme.colors.secondary,
          style = MaterialTheme.typography.caption,
          maxLines = 2
        )
      }
    }
    if (source != DataDirSource.DEFAULT) {
      SectionItemView({ resetDataDir() }) {
        Text(stringResource(MR.strings.data_directory_reset), color = MaterialTheme.colors.secondary)
      }
    }
    SectionTextFooter(stringResource(MR.strings.data_directory_footer))

    SectionItemView({
      withLongRunningApi { chooseDownloadDir.launchDirectory() }
    }) {
      Icon(painterResource(MR.images.ic_folder_open), null, tint = MaterialTheme.colors.secondary)
      TextIconSpaced()
      Column(Modifier.weight(1f)) {
        Text(stringResource(MR.strings.download_directory))
        Text(
          downloadDir.value ?: downloadDirOrDefault().path,
          color = MaterialTheme.colors.secondary,
          style = MaterialTheme.typography.caption,
          maxLines = 2
        )
      }
    }
    if (downloadDir.value != null) {
      SectionItemView({ appPrefs.downloadDir.set(null) }) {
        Text(stringResource(MR.strings.download_directory_reset), color = MaterialTheme.colors.secondary)
      }
    }
    SectionTextFooter(stringResource(MR.strings.download_directory_footer))

    SettingsPreferenceItem(
      painterResource(MR.images.ic_download),
      stringResource(MR.strings.save_without_asking),
      appPrefs.saveWithoutAsking
    )
    SectionTextFooter(stringResource(MR.strings.save_without_asking_footer))
  }
}
