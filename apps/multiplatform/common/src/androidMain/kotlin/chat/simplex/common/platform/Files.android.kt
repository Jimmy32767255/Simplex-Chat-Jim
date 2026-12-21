package chat.simplex.common.platform

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import chat.simplex.common.helpers.toURI
import chat.simplex.common.helpers.toUri
import java.io.*
import java.net.URI

actual val dataDir: File = androidAppContext.dataDir
actual val tmpDir: File = androidAppContext.getDir("temp", Application.MODE_PRIVATE)
actual val filesDir: File = File(dataDir.absolutePath + File.separator + "files")
actual val appFilesDir: File = File(filesDir.absolutePath + File.separator + "app_files")
actual val wallpapersDir: File = File(filesDir.absolutePath + File.separator + "assets" + File.separator + "wallpapers").also { it.mkdirs() }
actual val coreTmpDir: File = File(filesDir.absolutePath + File.separator + "temp_files")
actual val dbAbsolutePrefixPath: String = dataDir.absolutePath + File.separator + "files"
actual val preferencesDir = File(dataDir.absolutePath + File.separator + "shared_prefs")
actual val preferencesTmpDir = File(tmpDir, "prefs_tmp")
  .also { it.deleteRecursively() }

actual val chatDatabaseFileName: String = "files_chat.db"
actual val agentDatabaseFileName: String = "files_agent.db"

actual val databaseExportDir: File = androidAppContext.cacheDir

actual val remoteHostsDir: File = File(tmpDir.absolutePath + File.separator + "remote_hosts")

actual fun desktopOpenDatabaseDir() {}

actual fun desktopOpenDir(dir: File) {}

@Composable
actual fun rememberFileChooserLauncher(getContent: Boolean, rememberedValue: Any?, onResult: (URI?) -> Unit): FileChooserLauncher {
  val launcher = rememberLauncherForActivityResult(
    contract = if (getContent) ActivityResultContracts.GetContent() else ActivityResultContracts.CreateDocument(),
    onResult = { onResult(it?.toURI()) }
  )
  return FileChooserLauncher(launcher)
}

@Composable
actual fun rememberFileChooserMultipleLauncher(onResult: (List<URI>) -> Unit): FileChooserMultipleLauncher {
  val launcher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetMultipleContents(),
    onResult = { onResult(it.map { it.toURI() }) }
  )
  return FileChooserMultipleLauncher(launcher)
}

actual class FileChooserLauncher actual constructor() {
  private lateinit var launcher: ManagedActivityResultLauncher<String, Uri?>
  // Desktop-only: Android always uses the system create-document dialog.
  actual var attachmentSave: Boolean = false
  actual var chooseDirectory: Boolean = false

  constructor(launcher: ManagedActivityResultLauncher<String, Uri?>): this() {
    this.launcher = launcher
  }

  actual suspend fun launch(input: String) {
    launcher.launch(input)
  }
}

actual class FileChooserMultipleLauncher actual constructor() {
  private lateinit var launcher: ManagedActivityResultLauncher<String, List<Uri>>

  constructor(launcher: ManagedActivityResultLauncher<String, List<Uri>>): this() {
    this.launcher = launcher
  }

  actual suspend fun launch(input: String) {
    launcher.launch(input)
  }
}

actual fun URI.inputStream(): InputStream? = androidAppContext.contentResolver.openInputStream(toUri())
actual fun URI.outputStream(): OutputStream = androidAppContext.contentResolver.openOutputStream(toUri())!!

/**
 * Writes into a folder the user picked with the Storage Access Framework. `DocumentsContract` is part
 * of the platform, so no extra dependency is needed; each file is created with `createDocument`, which
 * returns the document uri the content resolver then opens for writing.
 *
 * The tree uri carries the folder's document id as its last path segment, which is what `createDocument`
 * expects as the parent.
 */
actual class ExportDir actual constructor() {
  var treeUri: Uri? = null

  actual fun writeAll(files: List<Pair<String, String>>): Int {
    val tree = treeUri ?: return 0
    val resolver = androidAppContext.contentResolver
    var written = 0
    val parentId = DocumentsContract.getTreeDocumentId(tree)
    val parentUri = DocumentsContract.buildDocumentUriUsingTree(tree, parentId)
    for ((name, text) in files) {
      try {
        val child = DocumentsContract.createDocument(resolver, parentUri, "text/plain", name) ?: continue
        resolver.openOutputStream(child)?.use { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
        written++
      } catch (e: Throwable) {
        Log.e(TAG, "ExportDir.writeAll failed for $name: ${e.stackTraceToString()}")
      }
    }
    return written
  }
}

actual class ExportDirLauncher actual constructor() {
  private lateinit var launcher: ManagedActivityResultLauncher<Uri?, Uri?>
  lateinit var onResult: (ExportDir?) -> Unit

  constructor(launcher: ManagedActivityResultLauncher<Uri?, Uri?>) : this() {
    this.launcher = launcher
  }

  actual suspend fun launch(input: String) {
    launcher.launch(null)
  }
}

@Composable
actual fun rememberExportDirLauncher(onResult: (ExportDir?) -> Unit): ExportDirLauncher {
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    if (uri != null) {
      // Ask for write permission for the whole tree, otherwise the created documents cannot be opened.
      runCatching {
        androidAppContext.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
      }
      onResult(ExportDir().also { it.treeUri = uri })
    } else {
      onResult(null)
    }
  }
  val result = remember { ExportDirLauncher(launcher).also { it.onResult = onResult } }
  return result
}
