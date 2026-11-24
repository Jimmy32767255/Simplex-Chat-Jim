package chat.simplex.common.platform

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

// Spec: spec/services/files.md#dataDirResolution
internal const val DATA_DIR_ARG = "--data-dir"
internal const val DATA_DIR_POINTER_FILE = "data_dir"

/**
* Pickers write the chosen folder here, so the pointer survives moving the data itself: the config
* folder must not depend on the data folder, otherwise moving the data would lose the pointer.
* */
internal val dataDirPointerFile: File get() = File(desktopPlatform.configPath, DATA_DIR_POINTER_FILE)

// Set from main before anything reads `dataDir`; the data folder is fixed for the whole process.
internal var desktopLaunchArgs: Array<String> = emptyArray()

// The desktop app module is a separate Gradle module, so it cannot see the `internal` variable above.
// This is the only supported way to set it, and it must stay the first thing `main` does.
fun initDesktopLaunchArgs(args: Array<String>) {
  desktopLaunchArgs = args
}

internal enum class DataDirSource { ARGUMENT, POINTER, DEFAULT }

internal data class ResolvedDataDir(val dir: File, val source: DataDirSource)

internal fun parseDataDirArg(args: Array<String>): String? {
  var result: String? = null
  var i = 0
  while (i < args.size) {
    val arg = args[i]
    when {
      arg == DATA_DIR_ARG -> {
        // A missing value would otherwise silently make the next flag the folder.
        result = args.getOrNull(i + 1)?.takeIf { it.isNotBlank() && !it.startsWith("--") }
        i += 2
      }
      arg.startsWith("$DATA_DIR_ARG=") -> {
        result = arg.removePrefix("$DATA_DIR_ARG=").takeIf { it.isNotBlank() }
        i++
      }
      else -> i++
    }
  }
  return result
}

// The launch link is the only argument that is not a flag, so it has to be picked out of the rest.
internal fun argsWithoutDataDir(args: Array<String>): Array<String> {
  val result = ArrayList<String>(args.size)
  var i = 0
  while (i < args.size) {
    val arg = args[i]
    when {
      arg == DATA_DIR_ARG -> i += 2
      arg.startsWith("$DATA_DIR_ARG=") -> i++
      else -> {
        result.add(arg)
        i++
      }
    }
  }
  return result.toTypedArray()
}

internal fun readDataDirPointer(pointerFile: File): String? =
  try {
    if (pointerFile.isFile) pointerFile.readText().trim().ifEmpty { null } else null
  } catch (e: IOException) {
    Log.w(TAG, "data dir: cannot read pointer: ${e.message}")
    null
  }

internal fun resolveDataDir(defaultDir: File, args: Array<String>, pointerFile: File): ResolvedDataDir {
  parseDataDirArg(args)?.let { return ResolvedDataDir(File(it).absoluteFile, DataDirSource.ARGUMENT) }
  val pointer = readDataDirPointer(pointerFile)?.let { File(it).absoluteFile }
  if (pointer != null && pointer.path != defaultDir.absoluteFile.path) {
    return ResolvedDataDir(pointer, DataDirSource.POINTER)
  }
  return ResolvedDataDir(defaultDir.absoluteFile, DataDirSource.DEFAULT)
}

/**
* Stored with a temporary file and a move so a crash cannot leave a half-written path that reads as
* a different folder. Passing null removes the pointer and returns to the platform default.
* */
internal fun writeDataDirPointer(pointerFile: File, path: String?): Boolean =
  try {
    pointerFile.parentFile.mkdirs()
    if (path == null) {
      pointerFile.delete()
    } else {
      val tmp = File(pointerFile.parentFile, "${pointerFile.name}.tmp")
      tmp.writeText(path + "\n")
      Files.move(tmp.toPath(), pointerFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
    true
  } catch (e: IOException) {
    Log.e(TAG, "data dir: cannot write pointer: ${e.message}")
    false
  }

internal enum class DataDirMoveCheck { OK, SAME_DIRECTORY, TARGET_NOT_EMPTY, TARGET_INSIDE_SOURCE, SOURCE_INSIDE_TARGET }

/**
* [targetEntries] is passed instead of listing the folder here, so the rules are testable without
* touching the disk.
* */
internal fun checkDataDirMove(from: File, to: File, targetEntries: List<String>): DataDirMoveCheck {
  val source = from.absoluteFile
  val target = to.absoluteFile
  return when {
    source.path == target.path -> DataDirMoveCheck.SAME_DIRECTORY
    target.startsWith(source) -> DataDirMoveCheck.TARGET_INSIDE_SOURCE
    source.startsWith(target) -> DataDirMoveCheck.SOURCE_INSIDE_TARGET
    targetEntries.isNotEmpty() -> DataDirMoveCheck.TARGET_NOT_EMPTY
    else -> DataDirMoveCheck.OK
  }
}

// The lock and the show signals describe this run only, a copy would make a second instance misbehave.
internal val dataDirCopyExclusions: Set<String> = setOf("simplex.started")

internal fun copyDataDir(from: File, to: File, onCopied: (File) -> Unit = {}) {
  val source = from.absoluteFile
  val target = to.absoluteFile
  source.walkTopDown().forEach { file ->
    if (file == source) return@forEach
    val relative = file.relativeTo(source).path
    if (relative in dataDirCopyExclusions || relative.substringAfterLast(File.separator) in dataDirCopyExclusions) return@forEach
    val dest = File(target, relative)
    if (file.isDirectory) {
      dest.mkdirs()
    } else if (file.isFile) {
      dest.parentFile?.mkdirs()
      Files.copy(file.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES)
      onCopied(file)
    }
  }
}

internal fun dataDirEntries(dir: File): List<String> =
  try {
    dir.list()?.toList() ?: emptyList()
  } catch (e: SecurityException) {
    emptyList()
  }
