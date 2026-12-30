package com.example.videodownloader.ui.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.videodownloader.R
import kotlinx.coroutines.launch

@Composable
internal fun PlayerTvCastDialog(
  title: String,
  browserUrl: String?,
  activeDevice: DlnaRendererDevice?,
  currentPositionMs: Long,
  serverStarting: Boolean = false,
  serverError: Boolean = false,
  onStartCasting: (DlnaRendererDevice) -> Unit,
  onStopCasting: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isScanning by remember { mutableStateOf(false) }
  var devices by remember { mutableStateOf<List<DlnaRendererDevice>>(emptyList()) }
  val castState by TvCastSessionManager.state.collectAsState()
  val isTvPlaying = castState.isPlaying
  val copiedMsg = stringResource(R.string.player_tv_cast_copied)

  fun scan() {
    if (isScanning) return
    scope.launch {
      isScanning = true
      devices = DlnaCastClient.discoverRenderers(context)
      isScanning = false
    }
  }

  LaunchedEffect(Unit) {
    scan()
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = Color(0xFF1A1C20),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 560.dp),
    ) {
      Column(modifier = Modifier.padding(vertical = 12.dp)) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            if (activeDevice != null) Icons.Default.CastConnected else Icons.Default.Cast,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.player_tv_cast_title),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { scan() }, enabled = !isScanning, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.player_tv_cast_refresh), tint = Color.White)
          }
          IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
          }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = title,
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )

          // Active cast remote control card
          if (activeDevice != null) {
            val posMs = if (castState.isActive) castState.positionMs else currentPositionMs
            val durMs = if (castState.isActive) castState.durationMs else 0L
            val castProgress =
              if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
            val positionLabel =
              if (durMs > 0L) {
                "${PlayerFormatHelper.formatPlayerTimeMs(posMs)} / ${PlayerFormatHelper.formatPlayerTimeMs(durMs)}"
              } else {
                PlayerFormatHelper.formatPlayerTimeMs(posMs)
              }
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = stringResource(R.string.player_tv_cast_active, activeDevice.friendlyName),
                  color = Color.White,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = positionLabel,
                  color = Color.White.copy(alpha = 0.85f),
                  style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                )
              }
              if (durMs > 0L) {
                Box(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .height(4.dp)
                      .clip(RoundedCornerShape(2.dp))
                      .background(Color.White.copy(alpha = 0.16f)),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .fillMaxWidth(castProgress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary),
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  onClick = { TvCastSessionManager.seekBy(-TvCastSessionManager.SEEK_STEP_MS) },
                ) {
                  Text(
                    text = "-15",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
                IconButton(
                  onClick = { TvCastSessionManager.togglePlayPause() },
                ) {
                  Icon(
                    if (isTvPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                  )
                }
                IconButton(
                  onClick = { TvCastSessionManager.seekBy(TvCastSessionManager.SEEK_STEP_MS) },
                ) {
                  Text(
                    text = "+15",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
              OutlinedButton(
                onClick = onStopCasting,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.player_tv_cast_stop))
              }
            }
          }

          // Browser / VLC direct streaming link card
          if (browserUrl != null) {
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color.White.copy(alpha = 0.06f))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(R.string.player_tv_cast_browser_title),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = stringResource(R.string.player_tv_cast_browser_hint),
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelSmall,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = browserUrl,
                  color = Color.White,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Button(
                  onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cb?.setPrimaryClip(ClipData.newPlainText("TV Cast URL", browserUrl))
                    Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                  },
                ) {
                  Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.player_tv_cast_copy_link))
                }
              }
            }
          } else if (serverError) {
            Text(
              text = stringResource(R.string.player_tv_cast_server_error),
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          } else if (serverStarting) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              Text(
                text = stringResource(R.string.player_tv_cast_browser_title),
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }

          HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

          if (isScanning) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(vertical = 8.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text(
                text = stringResource(R.string.player_tv_cast_scanning),
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall,
              )
            }
          } else if (devices.isEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(R.string.player_tv_cast_no_devices),
              color = Color.White.copy(alpha = 0.65f),
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }

        if (devices.isNotEmpty()) {
          LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
            items(devices, key = { it.controlUrl }) { device ->
              val isSelected = activeDevice?.controlUrl == device.controlUrl
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable(enabled = browserUrl != null) { onStartCasting(device) }
                    .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  Icons.Default.Tv,
                  contentDescription = null,
                  tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                  modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = device.friendlyName,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val subtitle =
                    listOfNotNull(
                      device.modelName.takeIf { it.isNotBlank() },
                      device.hostAddress.takeIf { it.isNotBlank() },
                    ).joinToString(" • ")
                  if (subtitle.isNotEmpty()) {
                    Text(
                      text = subtitle,
                      color = Color.White.copy(alpha = 0.6f),
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
