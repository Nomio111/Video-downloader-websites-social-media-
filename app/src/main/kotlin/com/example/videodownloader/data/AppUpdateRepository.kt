package com.example.videodownloader.data

import android.content.Context
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

data class AppReleaseInfo(
  val tagName: String,
  val normalizedVersion: String,
  val title: String,
  val releaseNotes: String,
  val apkDownloadUrl: String,
  val apkFileName: String,
  val apkSizeBytes: Long,
  val releasePageUrl: String,
  val expectedSha256: String? = null,
)

sealed interface AppUpdateDownloadEvent {
  data class Progress(
    val percent: Float,
    val downloadedBytes: Long,
    val totalBytes: Long,
  ) : AppUpdateDownloadEvent

  data class Completed(val apkFile: File) : AppUpdateDownloadEvent
}

interface AppUpdateRepository {
  suspend fun fetchLatestRelease(): AppReleaseInfo?

  fun downloadUpdateApk(release: AppReleaseInfo): Flow<AppUpdateDownloadEvent>

  fun cancelApkDownload() = Unit
}

object AppVersionComparator {
  fun normalize(version: String): String =
    version.trim().removePrefix("v").removePrefix("V")

  fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
    val remote = parseSegments(remoteVersion)
    val current = parseSegments(currentVersion)
    val maxCount = maxOf(remote.numbers.size, current.numbers.size)
    for (i in 0 until maxCount) {
      val r = remote.numbers.getOrElse(i) { 0 }
      val c = current.numbers.getOrElse(i) { 0 }
      if (r != c) return r > c
    }
    // Stable release beats prerelease with same numeric core (e.g. 1.2 > 1.2-beta).
    if (remote.isPrerelease != current.isPrerelease) {
      return !remote.isPrerelease && current.isPrerelease
    }
    return false
  }

  private data class ParsedVersion(val numbers: List<Int>, val isPrerelease: Boolean)

  private fun parseSegments(raw: String): ParsedVersion {
    val cleaned = normalize(raw).substringBefore('+')
    val corePart = cleaned.substringBefore('-')
    val hasPrerelease = cleaned.contains('-')
    val numbers =
      corePart
        .split('.')
        .mapNotNull { part -> part.filter(Char::isDigit).toIntOrNull() }
        .ifEmpty { listOf(0) }
    return ParsedVersion(numbers = numbers, isPrerelease = hasPrerelease)
  }
}

/**
 * Parses GitHub Releases REST API JSON (`/releases/latest`) without relying on Android `org.json`
 * so all release parsing logic is unit-testable on JVM.
 */
object GitHubReleaseParser {
  fun parseLatestRelease(jsonText: String): AppReleaseInfo? {
    val trimmed = jsonText.trim()
    if (trimmed.isEmpty()) return null

    val root = PlaylistJsonParser.JsonScanner(trimmed).parseValue() as? PlaylistJsonParser.JsonValue.Obj
      ?: return null

    if (root.bool("draft") == true || root.bool("prerelease") == true) {
      return null
    }

    val tagName = root.string("tag_name")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val normalizedVersion = AppVersionComparator.normalize(tagName)
    val title =
      root.string("name")?.trim()?.takeIf { it.isNotEmpty() } ?: tagName
    val releaseNotes = formatReleaseNotes(root.string("body").orEmpty())
    val releasePageUrl = root.string("html_url")?.trim()?.takeIf(::isHttpUrl).orEmpty()

    val apkAssets =
      root.array("assets").mapNotNull { item ->
        val obj = item as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
        val name = obj.string("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        if (!name.endsWith(".apk", ignoreCase = true)) return@mapNotNull null
        val downloadUrl = obj.string("browser_download_url")?.trim()?.takeIf(::isHttpsUrl)
          ?: return@mapNotNull null
        val size = obj.long("size") ?: 0L
        Triple(name, downloadUrl, size)
      }

    val supportedAbis = runCatching { Build.SUPPORTED_ABIS.toList() }.getOrDefault(emptyList())
    val selectedApk =
      supportedAbis.firstNotNullOfOrNull { abi ->
        apkAssets.firstOrNull { (name, _, _) -> name.contains(abi, ignoreCase = true) }
      }
        ?: apkAssets.firstOrNull { (name, _, _) ->
          name.contains("arm64", ignoreCase = true) ||
            name.contains("release", ignoreCase = true) ||
            name.contains("video", ignoreCase = true)
        }
        ?: apkAssets.firstOrNull()
        ?: return null

    return AppReleaseInfo(
      tagName = tagName,
      normalizedVersion = normalizedVersion,
      title = title,
      releaseNotes = releaseNotes,
      apkDownloadUrl = selectedApk.second,
      apkFileName = selectedApk.first,
      apkSizeBytes = selectedApk.third.coerceAtLeast(0L),
      releasePageUrl = releasePageUrl,
      expectedSha256 = extractSha256(root.string("body").orEmpty()),
    )
  }

  private fun extractSha256(rawBody: String): String? =
    Regex("""(?:sha-?256|checksum)\s*[:=]\s*`?([a-fA-F0-9]{64})`?""", RegexOption.IGNORE_CASE)
      .find(rawBody)
      ?.groupValues
      ?.getOrNull(1)
      ?.lowercase()

  private fun formatReleaseNotes(rawBody: String): String {
    if (rawBody.isBlank()) return ""
    return rawBody
      .replace("\r\n", "\n")
      .lineSequence()
      .map { line ->
        line
          .replace(Regex("^#{1,6}\\s*"), "")
          .replace("**", "")
          .trimEnd()
      }
      .joinToString("\n")
      .trim()
  }

  private fun isHttpUrl(url: String): Boolean =
    runCatching {
      val uri = URI(url)
      val scheme = uri.scheme?.lowercase()
      (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }.getOrDefault(false)

  private fun isHttpsUrl(url: String): Boolean =
    runCatching {
      val uri = URI(url)
      uri.scheme?.lowercase() == "https" && !uri.host.isNullOrBlank()
    }.getOrDefault(false)
}

/** Fetches latest release metadata and downloads APK installers from GitHub Releases. */
class GitHubAppUpdateRepository(
  private val appContext: Context,
  private val currentVersionName: String,
  private val owner: String = DEFAULT_OWNER,
  private val repo: String = DEFAULT_REPO,
) : AppUpdateRepository {
  private val cancelledFlag = AtomicBoolean(false)
  private val activeConnectionRef = AtomicReference<HttpURLConnection?>(null)

  override suspend fun fetchLatestRelease(): AppReleaseInfo? =
    withContext(Dispatchers.IO) {
      val endpoint = "https://api.github.com/repos/$owner/$repo/releases/latest"
      var conn: HttpURLConnection? = null
      try {
        conn =
          NetworkProxyHelper.openConnection(endpoint).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "VideoDownloader-Android/$currentVersionName")
          }
        val code = conn.responseCode
        if (code == 404) return@withContext null
        if (code !in 200..299) {
          val msg = conn.responseMessage?.takeIf { it.isNotBlank() } ?: "Error"
          throw IllegalStateException("GitHub returned HTTP $code ($msg)")
        }
        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        GitHubReleaseParser.parseLatestRelease(body)
      } finally {
        conn?.disconnect()
      }
    }

  override fun downloadUpdateApk(release: AppReleaseInfo): Flow<AppUpdateDownloadEvent> =
    flow {
      val localCancel = AtomicBoolean(false)
      cancelledFlag.set(false)
      val updatesDir = File(appContext.cacheDir, "app_updates").apply { mkdirs() }

      val safeName =
        release.apkFileName
          .replace(Regex("[^a-zA-Z0-9._-]"), "_")
          .ifBlank { "update-${release.normalizedVersion}.apk" }
      val finalFile = File(updatesDir, safeName)
      val partFile = File(updatesDir, "$safeName.part")

      var currentUrl = release.apkDownloadUrl
      var conn: HttpURLConnection? = null
      try {
        for (hop in 0..MAX_REDIRECTS) {
          if (cancelledFlag.get() || localCancel.get()) throw CancellationException("APK download cancelled")
          if (!currentUrl.startsWith("https://", ignoreCase = true)) {
            throw SecurityException("Insecure APK download URL rejected: must use HTTPS")
          }
          val nextConn =
            NetworkProxyHelper.openConnection(currentUrl).apply {
              requestMethod = "GET"
              connectTimeout = 15_000
              readTimeout = 30_000
              instanceFollowRedirects = false
              setRequestProperty("User-Agent", "VideoDownloader-Android/$currentVersionName")
              setRequestProperty("Accept", "application/vnd.android.package-archive, */*")
            }
          activeConnectionRef.set(nextConn)
          conn = nextConn

          val code = nextConn.responseCode
          if (code in 300..399) {
            val location = nextConn.getHeaderField("Location")
            nextConn.disconnect()
            if (location.isNullOrBlank()) {
              throw IllegalStateException("Redirect ($code) without Location header")
            }
            val nextUrl = URL(URL(currentUrl), location).toString()
            if (!nextUrl.startsWith("https://", ignoreCase = true)) {
              throw SecurityException("Insecure redirect rejected for APK download")
            }
            currentUrl = nextUrl
            continue
          }

          if (code !in 200..299) {
            val msg = nextConn.responseMessage?.takeIf { it.isNotBlank() } ?: "Error"
            throw IllegalStateException("Failed to download APK (HTTP $code $msg)")
          }

          val totalBytes =
            nextConn.contentLengthLong.takeIf { it > 0L }
              ?: release.apkSizeBytes.takeIf { it > 0L }
              ?: -1L
          var downloaded = 0L
          var lastEmitMs = 0L
          val sha256Digest = release.expectedSha256?.let { MessageDigest.getInstance("SHA-256") }

          emit(AppUpdateDownloadEvent.Progress(0f, 0L, totalBytes))
          nextConn.inputStream.use { input ->
            FileOutputStream(partFile, false).use { output ->
              val buffer = ByteArray(64 * 1024)
              while (true) {
                if (cancelledFlag.get()) {
                  localCancel.set(true)
                  throw CancellationException("APK download cancelled")
                }
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                sha256Digest?.update(buffer, 0, read)
                downloaded += read
                val now = System.currentTimeMillis()
                if (now - lastEmitMs >= 150L) {
                  lastEmitMs = now
                  val pct =
                    if (totalBytes > 0L) (downloaded * 100f / totalBytes).coerceIn(0f, 100f) else 0f
                  emit(AppUpdateDownloadEvent.Progress(pct, downloaded, totalBytes))
                }
              }
              output.flush()
            }
          }

          if (cancelledFlag.get() || localCancel.get()) throw CancellationException("APK download cancelled")
          if (totalBytes > 0L && downloaded < totalBytes) {
            throw IOException("Incomplete APK download ($downloaded of $totalBytes bytes)")
          }
          val expectedSha = release.expectedSha256
          if (expectedSha != null && sha256Digest != null) {
            val actualHex = sha256Digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualHex.equals(expectedSha, ignoreCase = true)) {
              throw SecurityException("APK SHA-256 verification failed")
            }
          }
          if (finalFile.exists()) finalFile.delete()
          if (!partFile.renameTo(finalFile)) {
            partFile.copyTo(finalFile, overwrite = true)
            partFile.delete()
          }
          updatesDir.listFiles()?.forEach { old ->
            if (old != finalFile) runCatching { old.delete() }
          }
          emit(AppUpdateDownloadEvent.Progress(100f, downloaded, downloaded))
          emit(AppUpdateDownloadEvent.Completed(finalFile))
          return@flow
        }
        throw IllegalStateException("Too many redirects while downloading APK")
      } catch (e: Exception) {
        runCatching { partFile.delete() }
        if (cancelledFlag.get() || localCancel.get()) throw CancellationException("APK download cancelled", e)
        throw e
      } finally {
        conn?.let {
          activeConnectionRef.compareAndSet(it, null)
          runCatching { it.disconnect() }
        }
      }
    }.flowOn(Dispatchers.IO)

  override fun cancelApkDownload() {
    cancelledFlag.set(true)
    runCatching { activeConnectionRef.get()?.disconnect() }
  }

  companion object {
    const val DEFAULT_OWNER = "Nomio111"
    const val DEFAULT_REPO = "Video-downloader-websites-social-media-"
    private const val MAX_REDIRECTS = 6
  }
}
