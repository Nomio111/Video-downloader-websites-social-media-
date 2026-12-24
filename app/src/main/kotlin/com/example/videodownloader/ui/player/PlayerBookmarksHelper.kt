package com.example.videodownloader.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.videodownloader.R
import java.util.UUID

data class VideoBookmark(
  val id: String,
  val positionMs: Long,
  val label: String,
  val createdAtMs: Long = 0L,
)

object VideoBookmarkHelper {
  const val MAX_BOOKMARKS_PER_VIDEO = 50

  fun addBookmark(
    existing: List<VideoBookmark>,
    positionMs: Long,
    label: String,
    id: String = UUID.randomUUID().toString(),
    nowMs: Long = System.currentTimeMillis(),
  ): List<VideoBookmark> {
    val safePos = positionMs.coerceAtLeast(0L)
    val entry =
      VideoBookmark(
        id = id,
        positionMs = safePos,
        label = label.trim().take(60),
        createdAtMs = nowMs,
      )
    return (existing + entry)
      .sortedBy { it.positionMs }
      .take(MAX_BOOKMARKS_PER_VIDEO)
  }

  fun removeBookmark(existing: List<VideoBookmark>, id: String): List<VideoBookmark> =
    existing.filterNot { it.id == id }
}

@Composable
internal fun PlayerBookmarksDialog(
  bookmarks: List<VideoBookmark>,
  currentPositionMs: Long,
  onAddBookmark: (positionMs: Long, label: String) -> Unit,
  onJumpTo: (VideoBookmark) -> Unit,
  onDelete: (VideoBookmark) -> Unit,
  onDismiss: () -> Unit,
) {
  var noteInput by remember { mutableStateOf("") }
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = Color(0xFF1A1C20),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(0.9f).heightIn(max = 480.dp),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.player_bookmarks_title),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it.take(60) },
            placeholder = {
              Text(
                stringResource(R.string.player_bookmark_note_hint),
                color = Color.White.copy(alpha = 0.5f),
              )
            },
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
              ),
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = {
              onAddBookmark(currentPositionMs, noteInput)
              noteInput = ""
            },
          ) {
            Text(PlayerFormatHelper.formatPlayerTimeMs(currentPositionMs))
          }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        if (bookmarks.isEmpty()) {
          Text(
            text = stringResource(R.string.player_bookmarks_empty),
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = 12.dp),
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(bookmarks, key = { it.id }) { bm ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable {
                      onJumpTo(bm)
                      onDismiss()
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    text = PlayerFormatHelper.formatPlayerTimeMs(bm.positionMs),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
                Text(
                  text = bm.label.ifBlank { stringResource(R.string.player_bookmark_default_label) },
                  color = Color.White,
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onDelete(bm) }, modifier = Modifier.size(32.dp)) {
                  Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_close), color = Color.White.copy(alpha = 0.85f))
          }
        }
      }
    }
  }
}
