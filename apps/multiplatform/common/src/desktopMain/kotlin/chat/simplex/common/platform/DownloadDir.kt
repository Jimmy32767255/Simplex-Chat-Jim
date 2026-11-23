package chat.simplex.common.platform

import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.views.helpers.uniqueCombine
import java.io.File

// Spec: spec/services/files.md#downloadDir
internal fun defaultDownloadDir(): File = File(System.getProperty("user.home"), "Downloads")

internal fun configuredDownloadDir(): File? =
  appPrefs.downloadDir.get()?.takeIf { it.isNotBlank() }?.let(::File)

// Falls back to the platform default when the configured folder is gone (a removed or unmounted
// volume), so saving keeps working instead of failing on every file.
internal fun downloadDirOrDefault(): File {
  val configured = configuredDownloadDir()
  if (configured != null && (configured.isDirectory || configured.mkdirs())) return configured
  return defaultDownloadDir().also { it.mkdirs() }
}

// Saving without a dialog needs a folder the user chose, so the default folder alone is not enough.
internal fun silentSaveDir(): File? =
  if (appPrefs.saveWithoutAsking.get() && configuredDownloadDir() != null) downloadDirOrDefault() else null

/**
* Silent saves must never overwrite: a name already taken (by a file or a folder) gets a numeric
* suffix.
* */
internal fun silentSaveTarget(dir: File, fileName: String): File {
  val name = fileName.trim().ifEmpty { "file" }
  return if (File(dir, name).exists()) File(dir, uniqueCombine(name, dir)) else File(dir, name)
}
