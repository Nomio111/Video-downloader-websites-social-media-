package com.example.videodownloader.ui.common

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.videodownloader.R
import com.example.videodownloader.data.MediaBookmark
import com.example.videodownloader.data.SavedMediaKind

/** Renders active download progress, paused state, or queue error in secondary search tabs. */
@Composable
fun QueueStatusSummaryCard(
  isQueueDownloading: Boolean,
  isQueuePaused: Boolean,
  activeTrackLabel: String?,
  queueProgressPercent: Float,
  queueStatusMessage: String?,
  queueErrorMessage: String?,
  onOpenDownloaderTab: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (isQueueDownloading || isQueuePaused) {
    Card(modifier = modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text =
              if (isQueuePaused) {
                stringResource(R.string.queue_summary_paused, queueProgressPercent.toInt())
              } else {
                stringResource(R.string.queue_summary_downloading, queueProgressPercent.toInt())
              },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          TextButton(onClick = onOpenDownloaderTab) {
            Text(stringResource(R.string.queue_view_btn))
          }
        }
        activeTrackLabel?.takeIf { it.isNotBlank() }?.let { label ->
          Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        LinearProgressIndicator(
          progress = { (queueProgressPercent / 100f).coerceIn(0f, 1f) },
          modifier = Modifier.fillMaxWidth(),
        )
        queueStatusMessage?.takeIf { it.isNotBlank() }?.let { status ->
          Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  } else if (!queueErrorMessage.isNullOrBlank()) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
      modifier = modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = queueErrorMessage,
          color = MaterialTheme.colorScheme.onErrorContainer,
          style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onOpenDownloaderTab) {
          Text(stringResource(R.string.queue_open_details))
        }
      }
    }
  }
}

/** Downloads, downsamples, and caches a remote thumbnail bitmap via [RemoteImageCache]. */
suspend fun loadRemoteImageBitmap(imageUrl: String, context: Context? = null): ImageBitmap? =
  RemoteImageCache.load(url = imageUrl, context = context)

fun readClipboardTextOrNull(context: Context): String? {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
  val clip = clipboard?.primaryClip ?: return null
  if (clip.itemCount <= 0) return null
  return clip.getItemAt(0)?.coerceToText(context)?.toString()
}

/** Collapsible saved bookmarks section ("Read / Watch Later") with update-check support. */
@Composable
fun BookmarksSectionCard(
  title: String,
  bookmarks: List<MediaBookmark>,
  expanded: Boolean,
  onToggleExpanded: () -> Unit,
  isCheckingUpdates: Boolean,
  updateStatusMessage: String?,
  canCheckUpdates: Boolean,
  onCheckUpdates: () -> Unit,
  onOpenBookmark: (MediaBookmark) -> Unit,
  onOpenInBrowser: (MediaBookmark) -> Unit,
  onRemoveBookmark: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (bookmarks.isEmpty() && updateStatusMessage.isNullOrBlank()) return
  val totalNew = bookmarks.sumOf { it.newUpdatesCount }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleExpanded),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Bookmarks,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "$title (${bookmarks.size})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.weight(1f),
        )
        if (totalNew > 0) {
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(10.dp),
          ) {
            Text(
              text = stringResource(R.string.bookmarks_new_badge, totalNew),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
        Icon(
          imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = if (expanded) "Collapse" else "Expand",
        )
      }

      if (expanded) {
        if (canCheckUpdates) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            TextButton(
              onClick = onCheckUpdates,
              enabled = !isCheckingUpdates && bookmarks.isNotEmpty(),
            ) {
              if (isCheckingUpdates) {
                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.bookmarks_checking))
              } else {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.bookmarks_check_updates))
              }
            }
          }
        }

        updateStatusMessage?.takeIf { it.isNotBlank() }?.let { status ->
          Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        bookmarks.forEachIndexed { idx, b ->
          if (idx > 0) HorizontalDivider()
          val countText =
            when {
              b.lastKnownCount > 0 && b.kind == SavedMediaKind.MANGA -> "${b.lastKnownCount} ch."
              b.lastKnownCount > 0 && b.kind == SavedMediaKind.AUDIOBOOK -> "${b.lastKnownCount} ch."
              b.lastKnownCount > 0 && b.kind == SavedMediaKind.MOVIE -> "${b.lastKnownCount} ep."
              else -> null
            }
          val metaParts =
            listOfNotNull(
              b.subtitle,
              countText,
              b.latestUpdateLabel?.let { "New: $it" } ?: b.latestReleaseLabel,
            )
          Row(
            modifier = Modifier.fillMaxWidth().clickable { onOpenBookmark(b) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = b.title,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (b.newUpdatesCount > 0) {
                  Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(6.dp),
                  ) {
                    Text(
                      text = "+${b.newUpdatesCount}",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onTertiaryContainer,
                      modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                  }
                }
              }
              if (metaParts.isNotEmpty()) {
                Text(
                  text = metaParts.joinToString(" • "),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            IconButton(onClick = { onOpenBookmark(b) }) {
              Icon(
                imageVector =
                  if (b.kind == SavedMediaKind.BOOK) {
                    Icons.Default.Download
                  } else {
                    Icons.AutoMirrored.Filled.List
                  },
                contentDescription = "Open ${b.title}",
              )
            }
            IconButton(onClick = { onOpenInBrowser(b) }) {
              Icon(
                imageVector = Icons.Default.Language,
                contentDescription = "Open in Browser",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { onRemoveBookmark(b.id) }) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove bookmark",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

/** Modal sheet displaying saved bookmarks and update-check actions on demand. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksBottomSheet(
  title: String,
  bookmarks: List<MediaBookmark>,
  isCheckingUpdates: Boolean,
  updateStatusMessage: String?,
  canCheckUpdates: Boolean,
  onDismiss: () -> Unit,
  onCheckUpdates: () -> Unit,
  onOpenBookmark: (MediaBookmark) -> Unit,
  onOpenInBrowser: (MediaBookmark) -> Unit,
  onRemoveBookmark: (String) -> Unit,
) {
  val totalNew = bookmarks.sumOf { it.newUpdatesCount }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Bookmarks,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "$title (${bookmarks.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.weight(1f),
        )
        if (totalNew > 0) {
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(10.dp),
          ) {
            Text(
              text = stringResource(R.string.bookmarks_new_badge, totalNew),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
      }

      if (canCheckUpdates && bookmarks.isNotEmpty()) {
        TextButton(
          onClick = onCheckUpdates,
          enabled = !isCheckingUpdates,
        ) {
          if (isCheckingUpdates) {
            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.bookmarks_checking))
          } else {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.bookmarks_check_updates))
          }
        }
      }

      updateStatusMessage?.takeIf { it.isNotBlank() }?.let { status ->
        Text(
          text = status,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (bookmarks.isEmpty()) {
        Text(
          text = stringResource(R.string.bookmarks_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 8.dp),
        )
      } else {
        bookmarks.forEachIndexed { idx, b ->
          if (idx > 0) HorizontalDivider()
          val countText =
            when {
              b.lastKnownCount > 0 && b.kind == SavedMediaKind.MANGA -> "${b.lastKnownCount} ch."
              b.lastKnownCount > 0 && b.kind == SavedMediaKind.AUDIOBOOK -> "${b.lastKnownCount} ch."
              b.lastKnownCount > 0 && b.kind == SavedMediaKind.MOVIE -> "${b.lastKnownCount} ep."
              else -> null
            }
          val metaParts =
            listOfNotNull(
              b.subtitle,
              countText,
              b.latestUpdateLabel?.let { "New: $it" } ?: b.latestReleaseLabel,
            )
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clickable {
                  onDismiss()
                  onOpenBookmark(b)
                }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = b.title,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (b.newUpdatesCount > 0) {
                  Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(6.dp),
                  ) {
                    Text(
                      text = "+${b.newUpdatesCount}",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onTertiaryContainer,
                      modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                  }
                }
              }
              if (metaParts.isNotEmpty()) {
                Text(
                  text = metaParts.joinToString(" • "),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            IconButton(
              onClick = {
                onDismiss()
                onOpenBookmark(b)
              },
            ) {
              Icon(
                imageVector =
                  if (b.kind == SavedMediaKind.BOOK) {
                    Icons.Default.Download
                  } else {
                    Icons.AutoMirrored.Filled.List
                  },
                contentDescription = "Open ${b.title}",
              )
            }
            IconButton(
              onClick = {
                onDismiss()
                onOpenInBrowser(b)
              },
            ) {
              Icon(
                imageVector = Icons.Default.Language,
                contentDescription = "Open in Browser",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { onRemoveBookmark(b.id) }) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove bookmark",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

/**
 * Horizontally scrollable chip row that signals overflow with soft edge fading and a subtle
 * clickable right-chevron badge (`›`) that disappears once scrolled to the end.
 */
private object BlockHorizontalPagerScrollConnection : NestedScrollConnection {
  override fun onPostScroll(
    consumed: Offset,
    available: Offset,
    source: NestedScrollSource,
  ): Offset = Offset(x = available.x, y = 0f)

  override suspend fun onPostFling(
    consumed: Velocity,
    available: Velocity,
  ): Velocity = Velocity(x = available.x, y = 0f)
}

/**
 * Prevents horizontal drags, overscroll, and flings inside horizontal chip rows or lists from
 * leaking into an ancestor [androidx.compose.foundation.pager.HorizontalPager] and switching tabs.
 *
 * Apply this modifier **before** `.horizontalScroll(...)` (or directly on a `LazyRow`).
 */
fun Modifier.blockParentHorizontalPager(): Modifier =
  this
    .nestedScroll(BlockHorizontalPagerScrollConnection)
    .pointerInput(Unit) {
      val touchSlop = viewConfiguration.touchSlop
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var totalX = 0f
        var totalY = 0f
        var lockHorizontal = false
        var lockVertical = false
        while (true) {
          val event = awaitPointerEvent(PointerEventPass.Main)
          val change = event.changes.firstOrNull { it.id == down.id } ?: break
          if (!change.pressed) break
          if (change.isConsumed) continue
          val delta = change.positionChange()
          totalX += delta.x
          totalY += delta.y
          if (!lockHorizontal && !lockVertical) {
            val absX = kotlin.math.abs(totalX)
            val absY = kotlin.math.abs(totalY)
            if (absX > touchSlop || absY > touchSlop) {
              if (absX > absY) {
                lockHorizontal = true
              } else {
                lockVertical = true
              }
            }
          }
          if (lockHorizontal) {
            change.consume()
          }
        }
      }
    }

@Composable
fun ScrollableChipRow(
  modifier: Modifier = Modifier,
  horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val scrollState = rememberScrollState()
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val scrollStepPx = remember(density) { with(density) { 140.dp.roundToPx() } }

  Box(
    modifier = modifier.fillMaxWidth(),
    contentAlignment = Alignment.CenterEnd,
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .blockParentHorizontalPager()
          .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
          .drawWithContent {
            drawContent()
            if (scrollState.canScrollBackward) {
              val leftFadePx = 20.dp.toPx().coerceAtMost(size.width / 3f)
              drawRect(
                brush =
                  Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startX = 0f,
                    endX = leftFadePx,
                  ),
                topLeft = Offset.Zero,
                size = Size(leftFadePx, size.height),
                blendMode = BlendMode.DstIn,
              )
            }
            if (scrollState.canScrollForward) {
              val rightFadePx = 40.dp.toPx().coerceAtMost(size.width / 2f)
              val startX = (size.width - rightFadePx).coerceAtLeast(0f)
              drawRect(
                brush =
                  Brush.horizontalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startX = startX,
                    endX = size.width,
                  ),
                topLeft = Offset(startX, 0f),
                size = Size(rightFadePx, size.height),
                blendMode = BlendMode.DstIn,
              )
            }
          }
          .horizontalScroll(scrollState),
      horizontalArrangement = horizontalArrangement,
      verticalAlignment = Alignment.CenterVertically,
      content = content,
    )

    AnimatedVisibility(
      visible = scrollState.canScrollForward,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.CenterEnd),
    ) {
      Surface(
        onClick = {
          scope.launch {
            scrollState.animateScrollTo(
              (scrollState.value + scrollStepPx).coerceAtMost(scrollState.maxValue),
            )
          }
        },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.size(22.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = "Scroll options right",
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

/** Shared corner shape for every vertical DropdownMenu across the app. */
val AppDropdownShape = RoundedCornerShape(16.dp)

/**
 * Shared styled vertical DropdownMenuItem with consistent checkmark, primary highlight,
 * optional 1-line subtitle, and right-aligned tabular trailing label (e.g. file size).
 */
@Composable
fun StyledDropdownMenuItem(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  trailingText: String? = null,
  leadingIcon: ImageVector? = null,
  reserveLeadingSpace: Boolean = true,
  minContentWidth: Dp = Dp.Unspecified,
) {
  DropdownMenuItem(
    modifier = modifier,
    text = {
      val rowMod =
        if (minContentWidth != Dp.Unspecified) {
          Modifier.widthIn(min = minContentWidth)
        } else {
          Modifier.fillMaxWidth()
        }
      Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(
          modifier =
            if (trailingText != null) {
              Modifier.weight(1f, fill = true)
            } else {
              Modifier
            },
        ) {
          Text(
            text = label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (!subtitle.isNullOrBlank()) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        if (!trailingText.isNullOrBlank()) {
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = trailingText,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    },
    leadingIcon =
      if (selected || leadingIcon != null || reserveLeadingSpace) {
        {
          when {
            selected ->
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            leadingIcon != null ->
              Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            else -> Spacer(modifier = Modifier.size(18.dp))
          }
        }
      } else {
        null
      },
    onClick = onClick,
  )
}

/**
 * Unified compact selector / dropdown pill button shared across every tab in the app so all
 * filter, quality, format, source, and mode pills share identical height, radius, border, and type.
 */
@Composable
fun CompactSelectorPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  showChevron: Boolean = false,
  expanded: Boolean = false,
  chevronContentDescription: String? = null,
  horizontalPadding: Dp = 9.dp,
) {
  val haptic = LocalHapticFeedback.current
  CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
    Surface(
      color =
        if (selected) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.surfaceContainerLow
        },
      contentColor =
        if (selected) {
          MaterialTheme.colorScheme.onPrimary
        } else {
          MaterialTheme.colorScheme.onSurface
        },
      shape = RoundedCornerShape(12.dp),
      border =
        BorderStroke(
          width = 1.dp,
          color =
            if (selected) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            },
        ),
      onClick = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
      },
      modifier = modifier.height(32.dp),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        if (leadingIcon != null) {
          Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
          )
        }
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
        )
        if (showChevron) {
          Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = chevronContentDescription,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }
  }
}

/**
 * Applies a subtle GPU-only fade & scale transition to pages inside a [HorizontalPager].
 * Reads [PagerState.currentPageOffsetFraction] inside `graphicsLayer` to avoid recompositions.
 */
fun Modifier.smoothPagerPageTransition(
  pagerState: PagerState,
  page: Int,
  minAlpha: Float = 0.80f,
  minScale: Float = 0.975f,
): Modifier =
  this.graphicsLayer {
    val pageOffset =
      ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
    val fraction = 1f - kotlin.math.abs(pageOffset)
    alpha = minAlpha + (1f - minAlpha) * fraction
    val scale = minScale + (1f - minScale) * fraction
    scaleX = scale
    scaleY = scale
  }

/**
 * Renders a unified compact dropdown toggle pill with an expand/collapse chevron for collapsible
 * option pickers across Main, Cinema, Music, Books, and Browser tabs.
 */
@Composable
fun ExpandableToggleChip(
  label: String,
  selected: Boolean,
  expanded: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentDescription: String? = null,
) {
  CompactSelectorPill(
    label = label,
    selected = selected,
    onClick = onClick,
    modifier = modifier,
    showChevron = true,
    expanded = expanded,
    chevronContentDescription = contentDescription ?: if (expanded) "Hide options" else "Show options",
  )
}

/**
 * Animates a wrapped grid of secondary option chips beneath a collapsible toggle row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpandableOptionsFlowRow(
  visible: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  AnimatedVisibility(visible = visible, modifier = modifier) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      content()
    }
  }
}

/**
 * Collapses the source selector into a single `Source: <selected>` toggle chip that expands all
 * available sources (including `Auto`) right underneath so search screens stay compact.
 */
@Composable
fun <T> ExpandableSourceSelector(
  autoSource: T,
  additionalSources: List<T>,
  selectedSource: T,
  labelOf: @Composable (T) -> String,
  onSourceSelected: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by rememberSaveable { mutableStateOf(false) }
  val allSources = remember(autoSource, additionalSources) {
    (listOf(autoSource) + additionalSources).distinct()
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (allSources.size <= 1) {
      FilterChip(
        selected = true,
        onClick = { onSourceSelected(autoSource) },
        label = { Text(stringResource(R.string.source_chip_label, labelOf(autoSource))) },
      )
    } else {
      ExpandableToggleChip(
        label = stringResource(R.string.source_chip_label, labelOf(selectedSource)),
        selected = true,
        expanded = expanded,
        onClick = { expanded = !expanded },
        contentDescription = if (expanded) "Hide source options" else "Show source options",
      )

      ExpandableOptionsFlowRow(visible = expanded) {
        allSources.forEach { source ->
          FilterChip(
            selected = selectedSource == source,
            onClick = { onSourceSelected(source) },
            label = { Text(labelOf(source)) },
          )
        }
      }
    }
  }
}
