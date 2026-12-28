package com.example.videodownloader.ui.books

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BookReaderSettingsSheet(
  settings: BookReaderSettings,
  effectivePageMode: ReaderPageMode,
  isReflowableText: Boolean,
  isFixedLayout: Boolean,
  isTtsSpeaking: Boolean,
  onSettingsChange: (BookReaderSettings) -> Unit,
  onPageModeChange: (ReaderPageMode) -> Unit,
  onToggleTts: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(max = 580.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = stringResource(R.string.reader_settings_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )

      // Color theme selector (Follow App Theme / Day / Sepia / Twilight / Night)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.reader_theme_label),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        ReaderSwitchRow(
          title = stringResource(R.string.reader_theme_follow_app),
          subtitle = null,
          checked = settings.followAppTheme,
          onCheckedChange = { onSettingsChange(settings.copy(followAppTheme = it)) },
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(
            Triple(ReadingTheme.DAY, R.string.reader_theme_day, Color(0xFFFFFFFF) to Color(0xFF222222)),
            Triple(ReadingTheme.SEPIA, R.string.reader_theme_sepia, Color(0xFFF4ECD8) to Color(0xFF433422)),
            Triple(ReadingTheme.TWILIGHT, R.string.reader_theme_twilight, Color(0xFF2B2735) to Color(0xFFDCD6E4)),
            Triple(ReadingTheme.NIGHT, R.string.reader_theme_night, Color(0xFF101014) to Color(0xFFCCCCCC)),
          ).forEach { (theme, labelRes, colors) ->
            val selected = !settings.followAppTheme && settings.theme == theme
            Surface(
              color = colors.first,
              shape = RoundedCornerShape(14.dp),
              border =
                BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
              onClick = { onSettingsChange(settings.copy(followAppTheme = false, theme = theme)) },
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = stringResource(labelRes),
                color = colors.second,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
              )
            }
          }
        }
      }

      // Page mode (LTR / RTL Manga / Webtoon Vertical Scroll)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = stringResource(R.string.reader_page_mode_label),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf(
            ReaderPageMode.PAGED_LTR to R.string.reader_mode_ltr,
            ReaderPageMode.PAGED_RTL to R.string.reader_mode_rtl,
            ReaderPageMode.VERTICAL_SCROLL to R.string.reader_mode_vertical,
          ).forEach { (mode, labelRes) ->
            FilterChip(
              selected = effectivePageMode == mode,
              onClick = { onPageModeChange(mode) },
              label = { Text(stringResource(labelRes)) },
            )
          }
        }
      }

      if (isFixedLayout) {
        ReaderSwitchRow(
          title = stringResource(R.string.reader_fit_width_title),
          subtitle = stringResource(R.string.reader_fit_width_desc),
          checked = settings.fitPageWidth,
          onCheckedChange = { onSettingsChange(settings.copy(fitPageWidth = it)) },
        )
        ReaderSwitchRow(
          title = stringResource(R.string.reader_lock_zoom_title),
          subtitle = stringResource(R.string.reader_lock_zoom_desc),
          checked = settings.lockZoomAcrossPages,
          onCheckedChange = { onSettingsChange(settings.copy(lockZoomAcrossPages = it)) },
        )
        ReaderSwitchRow(
          title = stringResource(R.string.reader_auto_crop_title),
          subtitle = stringResource(R.string.reader_auto_crop_desc),
          checked = settings.autoCropMargins,
          onCheckedChange = { onSettingsChange(settings.copy(autoCropMargins = it)) },
        )
        ReaderSwitchRow(
          title = stringResource(R.string.reader_invert_pdf_title),
          subtitle = stringResource(R.string.reader_invert_pdf_desc),
          checked = settings.invertPdfInNightMode,
          onCheckedChange = { onSettingsChange(settings.copy(invertPdfInNightMode = it)) },
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.reader_auto_scroll_speed, settings.autoScrollSpeedDpPerSec.roundToInt()),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.width(148.dp),
        )
        Slider(
          value = settings.autoScrollSpeedDpPerSec,
          onValueChange = {
            onSettingsChange(
              settings.copy(
                autoScrollSpeedDpPerSec = BookReaderSettings.sanitizeAutoScrollSpeed(it),
              ),
            )
          },
          valueRange =
            BookReaderSettings.MIN_AUTO_SCROLL_SPEED_DP..BookReaderSettings.MAX_AUTO_SCROLL_SPEED_DP,
          modifier = Modifier.weight(1f),
        )
      }

      if (isReflowableText) {
        HorizontalDivider()
        Text(
          text = stringResource(R.string.reader_text_section),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(R.string.reader_font_size, settings.fontSizeSp),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(120.dp),
          )
          Slider(
            value = settings.fontSizeSp.toFloat(),
            onValueChange = { onSettingsChange(settings.copy(fontSizeSp = it.roundToInt().coerceIn(12, 32))) },
            valueRange = 12f..32f,
            steps = 19,
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(R.string.reader_line_spacing, String.format(Locale.US, "%.2fx", settings.lineHeightMultiplier)),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(120.dp),
          )
          Slider(
            value = settings.lineHeightMultiplier,
            onValueChange = { onSettingsChange(settings.copy(lineHeightMultiplier = it.coerceIn(1.15f, 2.1f))) },
            valueRange = 1.15f..2.1f,
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(R.string.reader_margins_dp, settings.horizontalMarginDp),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(120.dp),
          )
          Slider(
            value = settings.horizontalMarginDp.toFloat(),
            onValueChange = { onSettingsChange(settings.copy(horizontalMarginDp = it.roundToInt().coerceIn(6, 40))) },
            valueRange = 6f..40f,
            modifier = Modifier.weight(1f),
          )
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf(
            ReaderFontFamily.DEFAULT to R.string.reader_font_default,
            ReaderFontFamily.SERIF to R.string.reader_font_serif,
            ReaderFontFamily.SANS to R.string.reader_font_sans,
            ReaderFontFamily.MONO to R.string.reader_font_mono,
          ).forEach { (family, labelRes) ->
            FilterChip(
              selected = settings.fontFamily == family,
              onClick = { onSettingsChange(settings.copy(fontFamily = family)) },
              label = { Text(stringResource(labelRes)) },
            )
          }
        }
        ReaderSwitchRow(
          title = stringResource(R.string.reader_bold_text),
          subtitle = null,
          checked = settings.boldText,
          onCheckedChange = { onSettingsChange(settings.copy(boldText = it)) },
        )
        // ReadEra-style Read Aloud (system TTS)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onToggleTts,
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = if (isTtsSpeaking) Icons.Default.Stop else Icons.Default.RecordVoiceOver,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              stringResource(
                if (isTtsSpeaking) R.string.reader_tts_stop else R.string.reader_tts_start,
              ),
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(R.string.reader_tts_speed, String.format(Locale.US, "%.1fx", settings.ttsSpeed)),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(120.dp),
          )
          Slider(
            value = settings.ttsSpeed,
            onValueChange = { onSettingsChange(settings.copy(ttsSpeed = it.coerceIn(0.6f, 2.2f))) },
            valueRange = 0.6f..2.2f,
            modifier = Modifier.weight(1f),
          )
        }
      }

      HorizontalDivider()
      // Brightness override
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val usingSystem = settings.brightnessOverride < 0f
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text =
              if (usingSystem) {
                stringResource(R.string.reader_brightness_system)
              } else {
                stringResource(R.string.reader_brightness_pct, (settings.brightnessOverride * 100f).toInt())
              },
            style = MaterialTheme.typography.bodyMedium,
          )
          if (!usingSystem) {
            TextButton(onClick = { onSettingsChange(settings.copy(brightnessOverride = -1f)) }) {
              Text(stringResource(R.string.reader_brightness_reset))
            }
          }
        }
        Slider(
          value = if (usingSystem) 0.5f else settings.brightnessOverride.coerceIn(0.05f, 1f),
          onValueChange = { onSettingsChange(settings.copy(brightnessOverride = it.coerceIn(0.05f, 1f))) },
          valueRange = 0.05f..1f,
        )
      }

      // Orientation lock
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = stringResource(R.string.reader_orientation_label),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf(
            ReaderOrientationMode.AUTO to R.string.reader_orient_auto,
            ReaderOrientationMode.PORTRAIT to R.string.reader_orient_portrait,
            ReaderOrientationMode.LANDSCAPE to R.string.reader_orient_landscape,
          ).forEach { (mode, labelRes) ->
            FilterChip(
              selected = settings.orientationMode == mode,
              onClick = { onSettingsChange(settings.copy(orientationMode = mode)) },
              label = { Text(stringResource(labelRes)) },
            )
          }
        }
      }

      ReaderSwitchRow(
        title = stringResource(R.string.reader_volume_keys_title),
        subtitle = null,
        checked = settings.volumeKeysFlip,
        onCheckedChange = { onSettingsChange(settings.copy(volumeKeysFlip = it)) },
      )
      ReaderSwitchRow(
        title = stringResource(R.string.reader_keep_screen_on),
        subtitle = null,
        checked = settings.keepScreenOn,
        onCheckedChange = { onSettingsChange(settings.copy(keepScreenOn = it)) },
      )
      ReaderSwitchRow(
        title = stringResource(R.string.reader_manga_rtl_default),
        subtitle = null,
        checked = settings.mangaDefaultRtl,
        onCheckedChange = { onSettingsChange(settings.copy(mangaDefaultRtl = it)) },
      )
      Spacer(modifier = Modifier.size(16.dp))
    }
  }
}

@Composable
private fun ReaderSwitchRow(
  title: String,
  subtitle: String?,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyMedium)
      if (!subtitle.isNullOrBlank()) {
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookTocAndBookmarksSheet(
  toc: List<BookTocEntry>,
  bookmarks: List<BookBookmark>,
  currentPage: Int,
  onJumpToPage: (Int) -> Unit,
  onAddBookmark: () -> Unit,
  onDeleteBookmark: (BookBookmark) -> Unit,
  onDismiss: () -> Unit,
) {
  var showTocTab by remember(toc) { mutableStateOf(toc.isNotEmpty()) }
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = showTocTab,
          onClick = { showTocTab = true },
          label = { Text(stringResource(R.string.reader_tab_toc, toc.size)) },
        )
        FilterChip(
          selected = !showTocTab,
          onClick = { showTocTab = false },
          label = { Text(stringResource(R.string.reader_tab_bookmarks, bookmarks.size)) },
        )
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = onAddBookmark) {
          Icon(
            imageVector = Icons.Default.BookmarkAdd,
            contentDescription = stringResource(R.string.reader_add_bookmark),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
      if (showTocTab) {
        if (toc.isEmpty()) {
          Text(
            text = stringResource(R.string.reader_toc_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 24.dp),
          )
        } else {
          LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            itemsIndexed(toc) { idx, entry ->
              val nextStart = toc.getOrNull(idx + 1)?.pageIndex ?: Int.MAX_VALUE
              val active = currentPage >= entry.pageIndex && currentPage < nextStart
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable {
                      onJumpToPage(entry.pageIndex)
                      onDismiss()
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = entry.title,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                  color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = (entry.pageIndex + 1).toString(),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
          }
        }
      } else {
        if (bookmarks.isEmpty()) {
          Text(
            text = stringResource(R.string.reader_bookmarks_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 24.dp),
          )
        } else {
          LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(bookmarks, key = { it.id }) { bm ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable {
                      onJumpToPage(bm.pageIndex)
                      onDismiss()
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Bookmark,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text =
                      if (bm.chapterTitle.isNotBlank()) {
                        "${bm.chapterTitle} • ${stringResource(R.string.reader_page_short, bm.pageIndex + 1)}"
                      } else {
                        stringResource(R.string.reader_page_short, bm.pageIndex + 1)
                      },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (bm.note.isNotBlank()) {
                    Text(
                      text = bm.note,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 3,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                IconButton(onClick = { onDeleteBookmark(bm) }) {
                  Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.size(12.dp))
    }
  }
}

@Composable
internal fun AddBookBookmarkDialog(
  pageNumber: Int,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var note by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.reader_add_bookmark_title, pageNumber)) },
    text = {
      OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text(stringResource(R.string.reader_bookmark_note_hint)) },
        maxLines = 4,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(onClick = { onSave(note) }) {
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

@Composable
internal fun JumpToPageDialog(
  currentPage: Int,
  totalPages: Int,
  onJump: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var input by remember { mutableStateOf((currentPage + 1).toString()) }
  val parsed = input.toIntOrNull()
  val isValid = parsed != null && parsed in 1..totalPages.coerceAtLeast(1)
  val submit: () -> Unit = {
    if (parsed != null && parsed in 1..totalPages.coerceAtLeast(1)) {
      onJump(parsed - 1)
    }
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.reader_jump_page_title, totalPages)) },
    text = {
      OutlinedTextField(
        value = input,
        onValueChange = { input = it.filter(Char::isDigit).take(6) },
        singleLine = true,
        isError = input.isNotEmpty() && !isValid,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        label = { Text(stringResource(R.string.reader_page_number_hint)) },
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(
        onClick = submit,
        enabled = isValid,
      ) {
        Text(stringResource(R.string.reader_go))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
internal fun EditBookCollectionDialog(
  currentCollection: String,
  existingCollections: List<String>,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var value by remember { mutableStateOf(currentCollection) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.books_collection_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = value,
          onValueChange = { value = it },
          label = { Text(stringResource(R.string.books_collection_hint)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (existingCollections.isNotEmpty()) {
          @OptIn(ExperimentalLayoutApi::class)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            existingCollections.forEach { coll ->
              FilterChip(
                selected = value.equals(coll, ignoreCase = true),
                onClick = { value = if (value.equals(coll, ignoreCase = true)) "" else coll },
                label = { Text(coll) },
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = { onSave(value.trim()) }) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlobalBookBookmarksSheet(
  bookmarks: List<GlobalBookBookmark>,
  onOpenBookmark: (GlobalBookBookmark) -> Unit,
  onDeleteBookmark: (GlobalBookBookmark) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(R.string.books_all_bookmarks_title, bookmarks.size),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      if (bookmarks.isEmpty()) {
        Text(
          text = stringResource(R.string.reader_bookmarks_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 24.dp),
        )
      } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          items(bookmarks, key = { "${it.bookKey}:${it.bookmark.id}" }) { entry ->
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clickable {
                    onOpenBookmark(entry)
                    onDismiss()
                  }
                  .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Bookmark,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = entry.bookTitle,
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    if (entry.bookmark.chapterTitle.isNotBlank()) {
                      "${entry.bookmark.chapterTitle} • ${stringResource(R.string.reader_page_short, entry.bookmark.pageIndex + 1)}"
                    } else {
                      stringResource(R.string.reader_page_short, entry.bookmark.pageIndex + 1)
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                if (entry.bookmark.note.isNotBlank()) {
                  Text(
                    text = entry.bookmark.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              IconButton(onClick = { onDeleteBookmark(entry) }) {
                Icon(
                  imageVector = Icons.Default.Delete,
                  contentDescription = stringResource(R.string.action_delete),
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
          }
        }
      }
      Spacer(modifier = Modifier.size(12.dp))
    }
  }
}
