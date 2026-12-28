package com.example.videodownloader.ui.network

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import java.util.EnumSet
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** SMB2/SMB3 directory lister and random-access stream opener backed by SMBJ. */
object SmbClient {
  private fun createClient(): SMBClient {
    val cfg =
      SmbConfig.builder()
        .withTimeout(15, TimeUnit.SECONDS)
        .withSoTimeout(20, TimeUnit.SECONDS)
        .build()
    return SMBClient(cfg)
  }

  private fun authContext(config: NetworkServerConfig): AuthenticationContext =
    if (config.username.isBlank()) {
      AuthenticationContext.guest()
    } else {
      val userParts = config.username.split('\\', limit = 2)
      if (userParts.size == 2) {
        AuthenticationContext(userParts[1], config.password.toCharArray(), userParts[0])
      } else {
        AuthenticationContext(config.username, config.password.toCharArray(), "")
      }
    }

  private fun resolveShareAndSubPath(config: NetworkServerConfig, relativePath: String): Pair<String, String> {
    val base = NetworkMediaHelper.normalizePath(config.shareOrPath)
    val share = base.substringBefore('/').trim()
    require(share.isNotEmpty()) { "SMB share name is required" }
    val baseSub = base.substringAfter('/', "").trim('/')
    val rel = NetworkMediaHelper.normalizePath(relativePath)
    val combined = listOf(baseSub, rel).filter { it.isNotEmpty() }.joinToString("/")
    return share to combined
  }

  suspend fun listDirectory(
    config: NetworkServerConfig,
    relativePath: String,
  ): Result<List<NetworkMediaEntry>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val (shareName, subPath) = resolveShareAndSubPath(config, relativePath)
        val smbPath = subPath.replace('/', '\\')
        val client = createClient()
        client.use { c ->
          val port = if (config.port > 0) config.port else NetworkProtocol.SMB.defaultPort
          val connection = c.connect(config.host.trim(), port)
          connection.use { conn ->
            val session = conn.authenticate(authContext(config))
            session.use { s ->
              val share = s.connectShare(shareName) as? DiskShare ?: error("Not a disk share: $shareName")
              share.use { disk ->
                val entries = mutableListOf<NetworkMediaEntry>()
                for (info in disk.list(smbPath)) {
                  val name = info.fileName
                  if (name == "." || name == ".." || name.startsWith('.')) continue
                  val isDir =
                    (info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                  if (!isDir && !NetworkMediaHelper.isPlayableMedia(name)) continue
                  val childRel =
                    listOf(NetworkMediaHelper.normalizePath(relativePath), name)
                      .filter { it.isNotEmpty() }
                      .joinToString("/")
                  entries +=
                    NetworkMediaEntry(
                      name = name,
                      fullPath = childRel,
                      isDirectory = isDir,
                      sizeBytes = if (isDir) 0L else info.endOfFile,
                      mimeType = if (isDir) "" else NetworkMediaHelper.resolveMimeType(name),
                    )
                }
                entries.sortedWith(compareBy<NetworkMediaEntry>({ !it.isDirectory }, { it.name.lowercase() }))
              }
            }
          }
        }
      }
    }

  /** Opens an SMB file session for streaming range reads; caller MUST call close(). */
  internal class SmbOpenStream(
    private val client: SMBClient,
    private val connection: com.hierynomus.smbj.connection.Connection,
    private val session: com.hierynomus.smbj.session.Session,
    private val share: DiskShare,
    val file: File,
    val sizeBytes: Long,
  ) : java.io.Closeable {
    override fun close() {
      runCatching { file.close() }
      runCatching { share.close() }
      runCatching { session.close() }
      runCatching { connection.close() }
      runCatching { client.close() }
    }
  }

  internal fun openFileForRead(config: NetworkServerConfig, relativePath: String): SmbOpenStream {
    val (shareName, subPath) = resolveShareAndSubPath(config, relativePath)
    val smbPath = subPath.replace('/', '\\')
    val client = createClient()
    var connection: com.hierynomus.smbj.connection.Connection? = null
    var session: com.hierynomus.smbj.session.Session? = null
    var share: DiskShare? = null
    var file: File? = null
    try {
      val port = if (config.port > 0) config.port else NetworkProtocol.SMB.defaultPort
      connection = client.connect(config.host.trim(), port)
      session = connection.authenticate(authContext(config))
      share = session.connectShare(shareName) as? DiskShare ?: error("Not a disk share: $shareName")
      file =
        share.openFile(
          smbPath,
          EnumSet.of(AccessMask.GENERIC_READ),
          null,
          SMB2ShareAccess.ALL,
          SMB2CreateDisposition.FILE_OPEN,
          null,
        )
      val size = runCatching { file.fileInformation.standardInformation.endOfFile }.getOrDefault(0L)
      return SmbOpenStream(client, connection, session, share, file, size)
    } catch (e: Throwable) {
      runCatching { file?.close() }
      runCatching { share?.close() }
      runCatching { session?.close() }
      runCatching { connection?.close() }
      runCatching { client.close() }
      throw e
    }
  }
}
