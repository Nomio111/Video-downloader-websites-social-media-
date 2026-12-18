package com.example.videodownloader.data

import android.content.Context
import android.content.SharedPreferences
import android.system.Os
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

/**
 * Validates and repairs extracted `youtubedl-android` native runtime packages (`python`, `ffmpeg`, `yt-dlp`)
 * in `noBackupFilesDir` so `libpython.so` can always resolve `libandroid-support.so` and Python stdlib.
 */
object NativeRuntimeRepair {
  private const val YOUTUBEDL_PREFS_NAME = "youtubedl-android"
  private const val KEY_PYTHON_LIB_VERSION = "pythonLibVersion"
  private const val KEY_FFMPEG_LIB_VERSION = "ffmpegLibVersion"
  private const val BASE_DIR_NAME = YoutubeDL.baseName
  private const val PACKAGES_DIR_NAME = "packages"
  private const val PYTHON_DIR_NAME = "python"
  private const val FFMPEG_DIR_NAME = "ffmpeg"
  private const val YTDLP_DIR_NAME = YoutubeDL.ytdlpDirName
  private const val PYTHON_ZIP_NAME = "libpython.zip.so"
  private const val FFMPEG_ZIP_NAME = "libffmpeg.zip.so"

  private val repairLock = Any()

  fun isPythonRuntimeHealthy(noBackupFilesDir: File): Boolean {
    val pythonDir = pythonPackageDir(noBackupFilesDir)
    val usrLib = File(pythonDir, "usr/lib")
    if (!usrLib.isDirectory) return false
    val supportLib = File(usrLib, "libandroid-support.so")
    val pythonSharedLib = File(usrLib, "libpython3.12.so.1.0")
    val pythonSymlink = File(usrLib, "libpython3.12.so")
    val stdlibDir = File(usrLib, "python3.12")
    return supportLib.isFile &&
      supportLib.length() > 0L &&
      pythonSharedLib.isFile &&
      pythonSharedLib.length() > 0L &&
      pythonSymlink.exists() &&
      stdlibDir.isDirectory
  }

  fun isFfmpegRuntimeHealthy(noBackupFilesDir: File): Boolean {
    val ffmpegDir = ffmpegPackageDir(noBackupFilesDir)
    val usrLib = File(ffmpegDir, "usr/lib")
    if (!usrLib.isDirectory) return false
    return usrLib.listFiles()?.any { file -> file.exists() && (file.isFile && file.length() > 0L) } == true
  }

  /**
   * Cleans up incomplete/corrupted extracted packages and stale SharedPreferences version markers
   * before [YoutubeDL.init] and [com.yausername.ffmpeg.FFmpeg.init] run.
   */
  fun prepareBeforeInit(context: Context) {
    val noBackupDir = context.noBackupFilesDir ?: return
    val prefs = context.getSharedPreferences(YOUTUBEDL_PREFS_NAME, Context.MODE_PRIVATE)
    prepareBeforeInit(
      noBackupFilesDir = noBackupDir,
      hasVersionPref = { key -> !prefs.getString(key, null).isNullOrBlank() },
      clearVersionPref = { key -> prefs.edit().remove(key).commit() },
    )
  }

  internal fun prepareBeforeInit(
    noBackupFilesDir: File,
    hasVersionPref: (String) -> Boolean,
    clearVersionPref: (String) -> Unit,
  ) {
    val pythonDir = pythonPackageDir(noBackupFilesDir)
    if ((pythonDir.exists() || hasVersionPref(KEY_PYTHON_LIB_VERSION)) &&
      !isPythonRuntimeHealthy(noBackupFilesDir)
    ) {
      pythonDir.deleteRecursively()
      clearVersionPref(KEY_PYTHON_LIB_VERSION)
    }

    val ffmpegDir = ffmpegPackageDir(noBackupFilesDir)
    if ((ffmpegDir.exists() || hasVersionPref(KEY_FFMPEG_LIB_VERSION)) &&
      !isFfmpegRuntimeHealthy(noBackupFilesDir)
    ) {
      ffmpegDir.deleteRecursively()
      clearVersionPref(KEY_FFMPEG_LIB_VERSION)
    }

    val ytdlpDir = File(File(noBackupFilesDir, BASE_DIR_NAME), YTDLP_DIR_NAME)
    val ytdlpBin = File(ytdlpDir, YoutubeDL.ytdlpBin)
    if (ytdlpBin.exists() && ytdlpBin.length() == 0L) {
      ytdlpDir.deleteRecursively()
    }
  }

  /**
   * Verifies that `libandroid-support.so` and Python stdlib exist after engine init,
   * performing fallback extraction from `nativeLibraryDir` or the APK if needed.
   */
  fun verifyAndRepairAfterInit(context: Context) {
    synchronized(repairLock) {
      val noBackupDir = context.noBackupFilesDir ?: error("noBackupFilesDir is unavailable")
      val binDir = context.applicationInfo.nativeLibraryDir?.let(::File)
      val sourceApk = context.applicationInfo.sourceDir?.let(::File)
      val prefs = context.getSharedPreferences(YOUTUBEDL_PREFS_NAME, Context.MODE_PRIVATE)

      if (!isPythonRuntimeHealthy(noBackupDir)) {
        repairPackageFromArchive(
          packageDir = pythonPackageDir(noBackupDir),
          archiveName = PYTHON_ZIP_NAME,
          nativeLibDir = binDir,
          sourceApk = sourceApk,
          cacheDir = context.cacheDir,
          prefs = prefs,
          prefKey = KEY_PYTHON_LIB_VERSION,
          unzipper = { archive, target -> unzipWithSymlinks(archive, target) },
        )
      }
      ensureUsrLibPermissions(pythonPackageDir(noBackupDir))

      if (!isFfmpegRuntimeHealthy(noBackupDir)) {
        runCatching {
          repairPackageFromArchive(
            packageDir = ffmpegPackageDir(noBackupDir),
            archiveName = FFMPEG_ZIP_NAME,
            nativeLibDir = binDir,
            sourceApk = sourceApk,
            cacheDir = context.cacheDir,
            prefs = prefs,
            prefKey = KEY_FFMPEG_LIB_VERSION,
            unzipper = { archive, target -> unzipWithSymlinks(archive, target) },
          )
        }
      }
      ensureUsrLibPermissions(ffmpegPackageDir(noBackupDir))

      check(isPythonRuntimeHealthy(noBackupDir)) {
        val pythonLibFile = binDir?.let { File(it, PYTHON_ZIP_NAME) }
        val libDirInfo =
          if (pythonLibFile == null) {
            "nativeLibraryDir=null"
          } else {
            "libpython.zip.so exists=${pythonLibFile.exists()} len=${pythonLibFile.length()}"
          }
        "Python runtime libraries missing (libandroid-support.so not extracted; $libDirInfo)"
      }
    }
  }

  /**
   * Fast guard before running `libpython.so` / `yt-dlp`: returns immediately when healthy,
   * otherwise repairs the extracted Python package in place.
   */
  fun ensurePythonRuntimeBeforeExecute(context: Context) {
    val noBackupDir = context.noBackupFilesDir ?: return
    if (isPythonRuntimeHealthy(noBackupDir)) return
    verifyAndRepairAfterInit(context)
  }

  /**
   * Forces clean re-extraction of the Python runtime package after a dynamic-linker failure.
   */
  fun forceReinstallPythonRuntime(context: Context) {
    synchronized(repairLock) {
      val noBackupDir = context.noBackupFilesDir ?: return
      val prefs = context.getSharedPreferences(YOUTUBEDL_PREFS_NAME, Context.MODE_PRIVATE)
      pythonPackageDir(noBackupDir).deleteRecursively()
      prefs.edit().remove(KEY_PYTHON_LIB_VERSION).commit()
      verifyAndRepairAfterInit(context)
    }
  }

  fun isNativeLinkError(error: Throwable): Boolean {
    val msg = error.message?.lowercase().orEmpty()
    return msg.contains("cannot link executable") ||
      msg.contains("libandroid-support.so") ||
      msg.contains("libpython3.12.so")
  }

  internal fun repairPackageFromArchive(
    packageDir: File,
    archiveName: String,
    nativeLibDir: File?,
    sourceApk: File?,
    cacheDir: File,
    prefs: SharedPreferences?,
    prefKey: String,
    unzipper: (archiveFile: File, targetDir: File) -> Unit,
  ) {
    val directArchive = nativeLibDir?.let { File(it, archiveName) }?.takeIf { it.isFile && it.length() > 0L }
    var tempStagedArchive: File? = null
    val archiveFile =
      directArchive ?: extractArchiveFromApk(sourceApk, archiveName, cacheDir)?.also { tempStagedArchive = it }
      ?: return

    try {
      packageDir.deleteRecursively()
      packageDir.mkdirs()
      unzipper(archiveFile, packageDir)
      val prefSize = (directArchive ?: archiveFile).length().toString()
      prefs?.edit()?.putString(prefKey, prefSize)?.commit()
    } catch (e: Exception) {
      packageDir.deleteRecursively()
      throw e
    } finally {
      tempStagedArchive?.delete()
    }
  }

  internal fun extractArchiveFromApk(
    sourceApk: File?,
    archiveName: String,
    cacheDir: File,
  ): File? {
    if (sourceApk == null || !sourceApk.isFile) return null
    return runCatching {
      ZipFile(sourceApk).use { apkZip ->
        val entry =
          apkZip.getEntry("lib/arm64-v8a/$archiveName")
            ?: apkZip.entries().asSequence().firstOrNull { !it.isDirectory && it.name.endsWith("/$archiveName") }
            ?: return@use null
        cacheDir.mkdirs()
        val tempFile = File.createTempFile("repair_", "_$archiveName", cacheDir)
        try {
          apkZip.getInputStream(entry).use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
          }
          if (tempFile.length() > 0L) tempFile else {
            tempFile.delete()
            null
          }
        } catch (e: Exception) {
          tempFile.delete()
          throw e
        }
      }
    }.getOrNull()
  }

  internal fun unzipWithSymlinks(
    archiveFile: File,
    targetDir: File,
    symlinkCreator: (target: String, linkPath: String) -> Unit = { target, linkPath -> Os.symlink(target, linkPath) },
  ) {
    val targetRoot = targetDir.canonicalFile
    val targetPrefix = "${targetRoot.path}${File.separator}"
    val symlinkEntries = readUnixSymlinkEntryNames(archiveFile)
    ZipFile(archiveFile).use { zip ->
      val entries = zip.entries().asSequence().toList()
      // Create directories and regular files first so symlink targets and parent dirs exist
      for (entry in entries) {
        val dest = File(targetRoot, entry.name)
        val canonicalDest = dest.canonicalPath
        if (canonicalDest != targetRoot.path && !canonicalDest.startsWith(targetPrefix)) {
          throw IllegalAccessException("Entry is outside of target dir: ${entry.name}")
        }
        if (entry.isDirectory) {
          dest.mkdirs()
        } else if (entry.name !in symlinkEntries) {
          dest.parentFile?.mkdirs()
          zip.getInputStream(entry).use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
          }
        }
      }
      for (entry in entries) {
        if (entry.isDirectory || entry.name !in symlinkEntries) continue
        val dest = File(targetRoot, entry.name)
        dest.parentFile?.mkdirs()
        if (dest.exists()) {
          dest.delete()
        }
        val linkTarget = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
        symlinkCreator(linkTarget, dest.absolutePath)
      }
    }
  }

  /**
   * Reads ZIP central-directory Unix file attributes (`S_IFLNK = 0xA000`) without requiring Apache Commons Compress.
   */
  internal fun readUnixSymlinkEntryNames(archiveFile: File): Set<String> {
    if (!archiveFile.isFile || archiveFile.length() < 22L) return emptySet()
    val symlinks = hashSetOf<String>()
    RandomAccessFile(archiveFile, "r").use { raf ->
      val fileLen = raf.length()
      val searchStart = (fileLen - 65_557L).coerceAtLeast(0L)
      val tailSize = (fileLen - searchStart).toInt()
      val tail = ByteArray(tailSize)
      raf.seek(searchStart)
      raf.readFully(tail)

      var eocdRelOffset = -1
      for (i in tailSize - 22 downTo 0) {
        if (tail[i] == 0x50.toByte() &&
          tail[i + 1] == 0x4b.toByte() &&
          tail[i + 2] == 0x05.toByte() &&
          tail[i + 3] == 0x06.toByte()
        ) {
          eocdRelOffset = i
          break
        }
      }
      if (eocdRelOffset < 0) return emptySet()

      val eocdBuf =
        ByteBuffer.wrap(tail, eocdRelOffset, tailSize - eocdRelOffset)
          .slice()
          .order(ByteOrder.LITTLE_ENDIAN)
      val totalEntries = eocdBuf.getShort(10).toInt() and 0xffff
      val cdOffset = eocdBuf.getInt(16).toLong() and 0xffffffffL
      if (cdOffset >= fileLen) return emptySet()

      raf.seek(cdOffset)
      val header = ByteArray(46)
      repeat(totalEntries) {
        if (raf.filePointer + 46L > fileLen) return@repeat
        raf.readFully(header)
        val hb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        if (hb.getInt(0) != 0x02014b50) return@repeat
        val versionMadeBy = hb.getShort(4).toInt() and 0xffff
        val platform = (versionMadeBy ushr 8) and 0xff
        val nameLen = hb.getShort(28).toInt() and 0xffff
        val extraLen = hb.getShort(30).toInt() and 0xffff
        val commentLen = hb.getShort(32).toInt() and 0xffff
        val externalAttr = hb.getInt(38).toLong() and 0xffffffffL
        val unixMode = ((externalAttr ushr 16) and 0xffffL).toInt()

        val nameBytes = ByteArray(nameLen)
        raf.readFully(nameBytes)
        if (platform == 3 && (unixMode and 0xf000) == 0xa000) {
          symlinks += nameBytes.toString(Charsets.UTF_8)
        }
        val skipBytes = extraLen + commentLen
        if (skipBytes > 0) {
          raf.seek(raf.filePointer + skipBytes)
        }
      }
    }
    return symlinks
  }

  internal fun ensureUsrLibPermissions(packageDir: File) {
    val usrLib = File(packageDir, "usr/lib")
    if (!usrLib.isDirectory) return
    usrLib.setReadable(true, true)
    usrLib.setExecutable(true, true)
    usrLib.walkTopDown().forEach { entry ->
      if (entry.isDirectory) {
        entry.setReadable(true, true)
        entry.setExecutable(true, true)
      } else if (entry.isFile) {
        entry.setReadable(true, true)
        if (entry.name.endsWith(".so") || entry.name.contains(".so.")) {
          entry.setExecutable(true, true)
        }
      }
    }
  }

  private fun pythonPackageDir(noBackupFilesDir: File): File =
    File(File(File(noBackupFilesDir, BASE_DIR_NAME), PACKAGES_DIR_NAME), PYTHON_DIR_NAME)

  private fun ffmpegPackageDir(noBackupFilesDir: File): File =
    File(File(File(noBackupFilesDir, BASE_DIR_NAME), PACKAGES_DIR_NAME), FFMPEG_DIR_NAME)
}
