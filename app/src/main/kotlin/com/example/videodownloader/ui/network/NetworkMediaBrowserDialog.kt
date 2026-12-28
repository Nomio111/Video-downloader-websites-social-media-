package com.example.videodownloader.ui.network

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.formatFileSize
import kotlinx.coroutines.launch

/** Dialog to manage SMB/WebDAV servers, browse folders over Wi-Fi, and stream media into the player. */
@Composable
internal fun NetworkMediaBrowserDialog(
  onPlayItem: (DownloadedItem) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val store = remember(context) { NetworkServerStore(context) }
  val scope = rememberCoroutineScope()

  var servers by remember { mutableStateOf(store.loadServers()) }
  var editingServer by remember { mutableStateOf<NetworkServerConfig?>(null) }
  var showEditor by remember { mutableStateOf(false) }

  var activeServer by remember { mutableStateOf<NetworkServerConfig?>(null) }
  var currentPath by remember { mutableStateOf("") }
  var entries by remember { mutableStateOf<List<NetworkMediaEntry>>(emptyList()) }
  var isLoading by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var reloadTick by remember { mutableStateOf(0) }

  LaunchedEffect(activeServer?.id, currentPath, reloadTick) {
    val srv = activeServer ?: return@LaunchedEffect
    isLoading = true
    errorText = null
    val result =
      when (srv.protocol) {
        NetworkProtocol.WEBDAV -> WebDavClient.listDirectory(srv, currentPath)
        NetworkProtocol.SMB -> SmbClient.listDirectory(srv, currentPath)
      }
    isLoading = false
    result
      .onSuccess { entries = it }
      .onFailure { e ->
        entries = emptyList()
        errorText = e.message ?: context.getString(R.string.network_error_connect)
      }
  }

  if (showEditor) {
    NetworkServerEditorDialog(
      initial = editingServer,
      onSave = { config ->
        servers = store.upsertServer(config)
        showEditor = false
        editingServer = null
      },
      onDismiss = {
        showEditor = false
        editingServer = null
      },
    )
    return
  }

  val stepUpOrClose: () -> Unit = {
    if (activeServer != null) {
      val parent = NetworkMediaHelper.parentPath(currentPath)
      if (parent == null) {
        activeServer = null
        currentPath = ""
        entries = emptyList()
        errorText = null
      } else {
        currentPath = parent
      }
    } else {
      onDismiss()
    }
  }

  AlertDialog(
    onDismissRequest = stepUpOrClose,
    shape = RoundedCornerShape(22.dp),
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (activeServer != null) {
            IconButton(
              onClick = stepUpOrClose,
              modifier = Modifier.size(32.dp),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
          } else {
            Icon(Icons.Default.Lan, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = activeServer?.name ?: stringResource(R.string.network_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (activeServer != null) {
              Text(
                text = "/${currentPath}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
        if (activeServer != null) {
          IconButton(onClick = { reloadTick++ }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.player_hub_refresh))
          }
        } else {
          IconButton(
            onClick = {
              editingServer = null
              showEditor = true
            },
            modifier = Modifier.size(32.dp),
          ) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.network_add_server))
          }
        }
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 420.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (activeServer == null) {
          if (servers.isEmpty()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = stringResource(R.string.network_empty_servers),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = {
                  editingServer = null
                  showEditor = true
                },
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  ${stringResource(R.string.network_add_server)}")
              }
            }
          } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              items(servers, key = { it.id }) { srv ->
                Surface(
                  color = MaterialTheme.colorScheme.surfaceContainerHigh,
                  shape = RoundedCornerShape(14.dp),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable {
                        activeServer = srv
                        currentPath = ""
                      },
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = srv.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${srv.protocol.label} • ${srv.host}:${srv.port}${if (srv.shareOrPath.isNotBlank()) "/${NetworkMediaHelper.normalizePath(srv.shareOrPath)}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Row {
                      IconButton(
                        onClick = {
                          editingServer = srv
                          showEditor = true
                        },
                        modifier = Modifier.size(34.dp),
                      ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                      }
                      IconButton(
                        onClick = { servers = store.deleteServer(srv.id) },
                        modifier = Modifier.size(34.dp),
                      ) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), modifier = Modifier.size(18.dp))
                      }
                    }
                  }
                }
              }
            }
          }
        } else {
          when {
            isLoading -> {
              Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
              }
            }
            !errorText.isNullOrBlank() -> {
              Text(
                text = errorText.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            entries.isEmpty() -> {
              Text(
                text = stringResource(R.string.network_empty_folder),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 20.dp),
              )
            }
            else -> {
              LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(entries, key = { "${it.isDirectory}|${it.fullPath}" }) { entry ->
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clickable {
                          if (entry.isDirectory) {
                            currentPath = entry.fullPath
                          } else {
                            val srv = activeServer ?: return@clickable
                            scope.launch {
                              val streamUrl = NetworkMediaStreamProxy.startStreamUrl(srv, entry)
                              val item =
                                DownloadedItem(
                                  id = "net_${srv.id}_${entry.fullPath.hashCode()}",
                                  fileName = entry.name,
                                  contentUri = streamUrl,
                                  mimeType = entry.mimeType.ifBlank { NetworkMediaHelper.resolveMimeType(entry.name) },
                                  sizeBytes = entry.sizeBytes,
                                  savedLocation = "${srv.protocol.label}: ${srv.name}",
                                  dateAddedMs = System.currentTimeMillis(),
                                )
                              onPlayItem(item)
                              onDismiss()
                            }
                          }
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    val isAudio = entry.mimeType.startsWith("audio/")
                    Icon(
                      imageVector =
                        when {
                          entry.isDirectory -> Icons.Default.Folder
                          isAudio -> Icons.Default.MusicNote
                          else -> Icons.Default.Movie
                        },
                      contentDescription = null,
                      tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = entry.name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                      if (!entry.isDirectory && entry.sizeBytes > 0L) {
                        Text(
                          text = formatFileSize(entry.sizeBytes),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    },
  )
}

@Composable
private fun NetworkServerEditorDialog(
  initial: NetworkServerConfig?,
  onSave: (NetworkServerConfig) -> Unit,
  onDismiss: () -> Unit,
) {
  var protocol by remember { mutableStateOf(initial?.protocol ?: NetworkProtocol.SMB) }
  var name by remember { mutableStateOf(initial?.name.orEmpty()) }
  var host by remember { mutableStateOf(initial?.host.orEmpty()) }
  var portText by remember { mutableStateOf((initial?.port ?: protocol.defaultPort).toString()) }
  var shareOrPath by remember { mutableStateOf(initial?.shareOrPath.orEmpty()) }
  var username by remember { mutableStateOf(initial?.username.orEmpty()) }
  var password by remember { mutableStateOf(initial?.password.orEmpty()) }
  var useHttps by remember { mutableStateOf(initial?.useHttps ?: true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(22.dp),
    title = {
      Text(
        text = stringResource(if (initial == null) R.string.network_add_server else R.string.network_edit_server),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          NetworkProtocol.entries.forEach { p ->
            FilterChip(
              selected = protocol == p,
              onClick = {
                protocol = p
                if (portText in setOf("445", "443", "80", "")) {
                  portText = if (p == NetworkProtocol.SMB) "445" else if (useHttps) "443" else "80"
                }
              },
              label = { Text(p.label) },
            )
          }
        }
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.network_field_name)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedTextField(
            value = host,
            onValueChange = { host = it },
            label = { Text(stringResource(R.string.network_field_host)) },
            singleLine = true,
            modifier = Modifier.weight(0.7f),
          )
          OutlinedTextField(
            value = portText,
            onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
            label = { Text(stringResource(R.string.network_field_port)) },
            singleLine = true,
            modifier = Modifier.weight(0.3f),
          )
        }
        OutlinedTextField(
          value = shareOrPath,
          onValueChange = { shareOrPath = it },
          label = {
            Text(
              stringResource(
                if (protocol == NetworkProtocol.SMB) R.string.network_field_share else R.string.network_field_path,
              ),
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (protocol == NetworkProtocol.WEBDAV) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = "HTTPS", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = useHttps,
              onCheckedChange = {
                useHttps = it
                if (portText == "443" || portText == "80") {
                  portText = if (it) "443" else "80"
                }
              },
            )
          }
        }
        OutlinedTextField(
          value = username,
          onValueChange = { username = it },
          label = { Text(stringResource(R.string.network_field_user)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(stringResource(R.string.network_field_password)) },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val cleanHost = host.trim()
          if (cleanHost.isEmpty()) return@Button
          val resolvedPort = portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: protocol.defaultPort
          val cfg =
            NetworkServerConfig(
              id = initial?.id ?: java.util.UUID.randomUUID().toString(),
              name = name.trim().ifBlank { cleanHost },
              protocol = protocol,
              host = cleanHost,
              port = resolvedPort,
              shareOrPath = shareOrPath.trim(),
              username = username.trim(),
              password = password,
              useHttps = useHttps,
            )
          onSave(cfg)
        },
        enabled = host.isNotBlank() && (protocol != NetworkProtocol.SMB || shareOrPath.isNotBlank()),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}
