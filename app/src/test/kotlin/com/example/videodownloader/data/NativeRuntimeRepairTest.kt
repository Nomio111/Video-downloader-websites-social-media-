package com.example.videodownloader.data

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeRuntimeRepairTest {
  @Test
  fun healthyRuntimePassesAndIsNotDeleted() {
    val root = Files.createTempDirectory("native_repair_healthy").toFile()
    try {
      val pythonUsrLib = File(root, "youtubedl-android/packages/python/usr/lib").apply { mkdirs() }
      File(pythonUsrLib, "libandroid-support.so").writeBytes(byteArrayOf(1, 2, 3))
      File(pythonUsrLib, "libpython3.12.so.1.0").writeBytes(byteArrayOf(4, 5, 6))
      File(pythonUsrLib, "libpython3.12.so").writeBytes(byteArrayOf(7, 8))
      File(pythonUsrLib, "python3.12").mkdirs()

      val ffmpegUsrLib = File(root, "youtubedl-android/packages/ffmpeg/usr/lib").apply { mkdirs() }
      File(ffmpegUsrLib, "libavcodec.so").writeBytes(byteArrayOf(9, 10))

      assertTrue(NativeRuntimeRepair.isPythonRuntimeHealthy(root))
      assertTrue(NativeRuntimeRepair.isFfmpegRuntimeHealthy(root))

      val clearedKeys = mutableListOf<String>()
      NativeRuntimeRepair.prepareBeforeInit(
        noBackupFilesDir = root,
        hasVersionPref = { true },
        clearVersionPref = { clearedKeys += it },
      )

      assertTrue(clearedKeys.isEmpty())
      assertTrue(File(pythonUsrLib, "libandroid-support.so").exists())
      assertTrue(File(ffmpegUsrLib, "libavcodec.so").exists())
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun incompletePythonAndFfmpegDirsAreCleanedAndVersionPrefsCleared() {
    val root = Files.createTempDirectory("native_repair_broken").toFile()
    try {
      // Simulate a stale/broken python dir missing libandroid-support.so while prefs still say installed
      val pythonUsrLib = File(root, "youtubedl-android/packages/python/usr/lib").apply { mkdirs() }
      File(pythonUsrLib, "libpython3.12.so.1.0").writeBytes(byteArrayOf(1, 2, 3))

      // Empty ffmpeg usr/lib
      File(root, "youtubedl-android/packages/ffmpeg/usr/lib").mkdirs()

      // Zero-byte yt-dlp
      val ytdlpDir = File(root, "youtubedl-android/yt-dlp").apply { mkdirs() }
      File(ytdlpDir, "yt-dlp").writeBytes(ByteArray(0))

      assertFalse(NativeRuntimeRepair.isPythonRuntimeHealthy(root))
      assertFalse(NativeRuntimeRepair.isFfmpegRuntimeHealthy(root))

      val clearedKeys = mutableSetOf<String>()
      NativeRuntimeRepair.prepareBeforeInit(
        noBackupFilesDir = root,
        hasVersionPref = { true },
        clearVersionPref = { clearedKeys += it },
      )

      assertEquals(setOf("pythonLibVersion", "ffmpegLibVersion"), clearedKeys)
      assertFalse(File(root, "youtubedl-android/packages/python").exists())
      assertFalse(File(root, "youtubedl-android/packages/ffmpeg").exists())
      assertFalse(File(ytdlpDir, "yt-dlp").exists())
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun repairPackageFromArchiveFallsBackToApkWhenNativeLibDirMissingArchive() {
    val root = Files.createTempDirectory("native_repair_apk_fallback").toFile()
    try {
      val apkFile = File(root, "base.apk")
      ZipOutputStream(apkFile.outputStream()).use { zos ->
        zos.putNextEntry(ZipEntry("lib/arm64-v8a/libpython.zip.so"))
        zos.write(byteArrayOf(11, 22, 33, 44))
        zos.closeEntry()
      }
      val cacheDir = File(root, "cache")
      val extracted = NativeRuntimeRepair.extractArchiveFromApk(apkFile, "libpython.zip.so", cacheDir)
      assertNotNull(extracted)
      assertEquals(4L, extracted!!.length())
      extracted.delete()

      val missing = NativeRuntimeRepair.extractArchiveFromApk(apkFile, "nonexistent.so", cacheDir)
      assertNull(missing)
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun detectsDynamicLinkerErrorsReliably() {
    assertTrue(
      NativeRuntimeRepair.isNativeLinkError(
        RuntimeException(
          "CANNOT LINK EXECUTABLE \"/data/app/.../lib/arm64/libpython.so\": " +
            "library \"libandroid-support.so\" not found: needed by main executable",
        ),
      ),
    )
    assertFalse(NativeRuntimeRepair.isNativeLinkError(RuntimeException("HTTP Error 403: Forbidden")))
  }

  @Test
  fun unzipWithSymlinksDetectsUnixSymlinkEntriesAndExtractsFiles() {
    val root = Files.createTempDirectory("native_repair_symlink_zip").toFile()
    try {
      val zipFile = File(root, "pkg.zip")
      ZipOutputStream(zipFile.outputStream()).use { zos ->
        zos.putNextEntry(ZipEntry("usr/lib/libandroid-support.so"))
        zos.write(byteArrayOf(7, 8, 9))
        zos.closeEntry()
        zos.putNextEntry(ZipEntry("usr/lib/libpython3.12.so"))
        zos.write("libpython3.12.so.1.0".toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
      // Patch the second central-directory header in-place with Unix platform (3) and S_IFLNK (0xA1FF)
      val bytes = zipFile.readBytes()
      val cdSignature = byteArrayOf(0x50, 0x4b, 0x01, 0x02)
      val cdPositions =
        (0..bytes.size - 4).filter { idx ->
          bytes[idx] == cdSignature[0] &&
            bytes[idx + 1] == cdSignature[1] &&
            bytes[idx + 2] == cdSignature[2] &&
            bytes[idx + 3] == cdSignature[3]
        }
      assertEquals(2, cdPositions.size)
      val secondCd = cdPositions[1]
      bytes[secondCd + 5] = 0x03 // versionMadeBy high byte = UNIX
      bytes[secondCd + 40] = 0xFF.toByte()
      bytes[secondCd + 41] = 0xA1.toByte() // S_IFLNK | 0777
      zipFile.writeBytes(bytes)

      val symlinks = NativeRuntimeRepair.readUnixSymlinkEntryNames(zipFile)
      assertEquals(setOf("usr/lib/libpython3.12.so"), symlinks)

      val outDir = File(root, "out")
      val recordedLinks = mutableListOf<Pair<String, String>>()
      NativeRuntimeRepair.unzipWithSymlinks(zipFile, outDir) { target, linkPath ->
        recordedLinks += target to File(linkPath).name
        File(linkPath).writeText("link:$target")
      }

      assertTrue(File(outDir, "usr/lib/libandroid-support.so").isFile)
      assertEquals(listOf("libpython3.12.so.1.0" to "libpython3.12.so"), recordedLinks)
    } finally {
      root.deleteRecursively()
    }
  }
}
