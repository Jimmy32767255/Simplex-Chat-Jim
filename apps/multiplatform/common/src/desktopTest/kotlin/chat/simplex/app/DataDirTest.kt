package chat.simplex.app

import chat.simplex.common.platform.DataDirMoveCheck
import chat.simplex.common.platform.DataDirSource
import chat.simplex.common.platform.argsWithoutDataDir
import chat.simplex.common.platform.checkDataDirMove
import chat.simplex.common.platform.copyDataDir
import chat.simplex.common.platform.dataDirCopyExclusions
import chat.simplex.common.platform.parseDataDirArg
import chat.simplex.common.platform.readDataDirPointer
import chat.simplex.common.platform.resolveDataDir
import chat.simplex.common.platform.silentSaveTarget
import chat.simplex.common.platform.writeDataDirPointer
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DataDirTest {
  @Test
  fun parsesArgumentInBothForms() {
    assertEquals("/data/simplex", parseDataDirArg(arrayOf("--data-dir", "/data/simplex")))
    assertEquals("/data/simplex", parseDataDirArg(arrayOf("--data-dir=/data/simplex")))
  }

  @Test
  fun ignoresArgumentWithoutValueOrWithAnotherFlag() {
    assertNull(parseDataDirArg(arrayOf()))
    assertNull(parseDataDirArg(arrayOf("--data-dir")))
    assertNull(parseDataDirArg(arrayOf("--data-dir", "--other")))
    assertNull(parseDataDirArg(arrayOf("--data-dir=")))
    assertNull(parseDataDirArg(arrayOf("--data-dir", " ")))
  }

  @Test
  fun keepsTheLastWinningArgument() {
    assertEquals("/b", parseDataDirArg(arrayOf("--data-dir", "/a", "--data-dir=/b")))
    // skipped values are not re-read as flags
    assertNull(parseDataDirArg(arrayOf("--data-dir", "--data-dir=/b")))
  }

  @Test
  fun stripsTheArgumentFromLinkDetection() {
    val link = "simplex:/contact#/?v=2-7"
    assertEquals(listOf(link), argsWithoutDataDir(arrayOf("--data-dir", "/data", link)).toList())
    assertEquals(listOf(link), argsWithoutDataDir(arrayOf("--data-dir=/data", link)).toList())
    assertEquals(emptyList(), argsWithoutDataDir(arrayOf("--data-dir", "/data")).toList())
    assertEquals(listOf(link), argsWithoutDataDir(arrayOf(link)).toList())
  }

  @Test
  fun argumentWinsOverPointerAndDefault() = withTempDir { dir ->
    val pointer = File(dir.toFile(), "data_dir")
    pointer.writeText("/from/pointer\n")
    val defaultDir = File(dir.toFile(), "default")

    val byArg = resolveDataDir(defaultDir, arrayOf("--data-dir", "/from/arg"), pointer)
    assertEquals(DataDirSource.ARGUMENT, byArg.source)
    assertEquals("/from/arg", byArg.dir.path)

    val byPointer = resolveDataDir(defaultDir, arrayOf(), pointer)
    assertEquals(DataDirSource.POINTER, byPointer.source)
    assertEquals("/from/pointer", byPointer.dir.path)
  }

  @Test
  fun pointerEqualToDefaultIsReportedAsDefault() = withTempDir { dir ->
    val defaultDir = File(dir.toFile(), "default")
    val pointer = File(dir.toFile(), "data_dir")
    pointer.writeText(defaultDir.path + "\n")
    assertEquals(DataDirSource.DEFAULT, resolveDataDir(defaultDir, arrayOf(), pointer).source)
  }

  @Test
  fun missingOrBlankPointerFallsBackToDefault() = withTempDir { dir ->
    val defaultDir = File(dir.toFile(), "default")
    val pointer = File(dir.toFile(), "data_dir")
    assertEquals(DataDirSource.DEFAULT, resolveDataDir(defaultDir, arrayOf(), pointer).source)
    pointer.writeText("   \n")
    assertEquals(DataDirSource.DEFAULT, resolveDataDir(defaultDir, arrayOf(), pointer).source)
    assertNull(readDataDirPointer(pointer))
  }

  @Test
  fun pointerRoundTripAndReset() = withTempDir { dir ->
    val pointer = File(dir.toFile(), "data_dir")
    assertTrue(writeDataDirPointer(pointer, "/some/where"))
    assertEquals("/some/where", readDataDirPointer(pointer))
    assertTrue(writeDataDirPointer(pointer, "/other"))
    assertEquals("/other", readDataDirPointer(pointer))
    assertTrue(writeDataDirPointer(pointer, null))
    assertNull(readDataDirPointer(pointer))
    assertEquals(emptyList(), dir.toFile().list()!!.filter { it.endsWith(".tmp") })
  }

  @Test
  fun rejectsUnusableTargets() {
    val source = File("/data/simplex")
    assertEquals(DataDirMoveCheck.SAME_DIRECTORY, checkDataDirMove(source, File("/data/simplex"), emptyList()))
    assertEquals(DataDirMoveCheck.TARGET_INSIDE_SOURCE, checkDataDirMove(source, File("/data/simplex/new"), emptyList()))
    assertEquals(DataDirMoveCheck.SOURCE_INSIDE_TARGET, checkDataDirMove(source, File("/data"), emptyList()))
    assertEquals(DataDirMoveCheck.TARGET_NOT_EMPTY, checkDataDirMove(source, File("/new"), listOf("something")))
    assertEquals(DataDirMoveCheck.OK, checkDataDirMove(source, File("/new"), emptyList()))
  }

  @Test
  fun copiesTreeButNotTheInstanceLock() = withTempDir { dir ->
    val source = File(dir.toFile(), "source")
    val target = File(dir.toFile(), "target")
    File(source, "simplex_v1_files/nested").mkdirs()
    File(source, "simplex_v1_chat.db").writeText("db")
    File(source, "simplex_v1_files/nested/file.bin").writeText("payload")
    File(source, "simplex.started").writeText("lock")

    copyDataDir(source, target)

    assertEquals("db", File(target, "simplex_v1_chat.db").readText())
    assertEquals("payload", File(target, "simplex_v1_files/nested/file.bin").readText())
    assertTrue(!File(target, "simplex.started").exists())
    assertTrue("simplex.started" in dataDirCopyExclusions)
    // the source is left untouched, so a failed switch keeps working
    assertTrue(File(source, "simplex.started").exists())
  }

  @Test
  fun silentSaveNeverOverwrites() = withTempDir { dir ->
    val folder = dir.toFile()
    assertEquals(File(folder, "report.pdf"), silentSaveTarget(folder, "report.pdf"), "free name is used as is")

    File(folder, "report.pdf").writeText("first")
    val second = silentSaveTarget(folder, "report.pdf")
    assertEquals(File(folder, "report_1.pdf"), second)
    File(folder, "report_1.pdf").writeText("second")
    assertEquals(File(folder, "report_2.pdf"), silentSaveTarget(folder, "report.pdf"))
  }

  @Test
  fun silentSaveAvoidsFoldersAndBlankNames() = withTempDir { dir ->
    val folder = dir.toFile()
    File(folder, "taken").mkdirs()
    assertEquals(File(folder, "taken_1"), silentSaveTarget(folder, "taken"))

    assertEquals(File(folder, "file"), silentSaveTarget(folder, "   "), "blank names fall back to a literal name")
    File(folder, "file").writeText("x")
    assertEquals(File(folder, "file_1"), silentSaveTarget(folder, "   "))
  }
}
