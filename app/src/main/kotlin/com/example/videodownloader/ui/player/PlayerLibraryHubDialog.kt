package com.example.videodownloader.ui.player

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.videodownloader.R
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.formatFileSize
import java.util.UUID

private val HubBg = Color(0xFF141414)
private val HubBarBg = Color(0xFF1B1B1B)
private val HubChipBg = Color(0xFF282828)
private val HubCardBg = Color(0xFF202020)
private val HubGreen = Color(0xFF22C55E)
private val HubNewRed = Color(0xFFDC2626)
private val HubFolderGray = Color(0xFF6E6E73)
private val HubMuted = Color(0xFF8E8E93)

private enum class PlayerHubTab {
  VIDEO,
  MUSIC,
  PLAYLISTS,
}

private sealed interface PlayerHubView {
  data object Root : PlayerHubView
  data class AllItems(val isAudio: Boolean) : PlayerHubView
  data class RecentItems(val isAudio: Boolean) : PlayerHubView
  data class FolderDetail(val folderKey: String, val folderName: String, val isAudio: Boolean) : PlayerHubView
  data class PlaylistDetail(val title: String, val playlistId: String?, val items: List<DeviceMediaItem>) : PlayerHubView
}

/**
 * Full-screen dark media library hub inspired by MX Player / XPlayer:
 * - Bottom tabs: Video / Music / Playlists
 * - Quick pill chips: All Videos / Downloader / Open File
 * - Continue-watching thumbnail with duration & green progress bar
 * - Device media folders with counts, red NEW badge, Recent row & sort toggle
 */
@Composable
fun PlayerLibraryHubDialog(
  appDownloadedItems: List<DownloadedItem>,
  refreshTrigger: Int = 0,
  onPlayItem: (item: DownloadedItem, playlist: List<DownloadedItem>) -> Unit,
  onOpenDeviceFile: () -> Unit,
  onShareItem: (DownloadedItem) -> Unit,
  onOpenExternalItem: (DownloadedItem) -> Unit,
  onDismiss: () -> Unit,
  onOpenDownloader: () -> Unit = onDismiss,
) {
  val context = LocalContext.current
  val prefsStore = remember(context) { PlaybackPreferencesStore(context) }

  var selectedTab by remember { mutableStateOf(PlayerHubTab.VIDEO) }
  var activeView by remember { mutableStateOf<PlayerHubView>(PlayerHubView.Root) }
  var sortOrder by remember { mutableStateOf(PlayerFolderSortOrder.NAME_ASC) }
  var isSearchVisible by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var refreshTick by remember { mutableIntStateOf(0) }
  var showTopMenu by remember { mutableStateOf(false) }

  var hasVideoPermission by remember { mutableStateOf(DeviceMediaLibraryScanner.hasVideoReadPermission(context)) }
  var hasAudioPermission by remember { mutableStateOf(DeviceMediaLibraryScanner.hasAudioReadPermission(context)) }
  var isScanning by remember { mutableStateOf(true) }
  var allVideos by remember { mutableStateOf<List<DeviceMediaItem>>(emptyList()) }
  var allAudio by remember { mutableStateOf<List<DeviceMediaItem>>(emptyList()) }
  var savedPositions by remember { mutableStateOf(prefsStore.loadPositionMap()) }
  var lastWatchedUri by remember { mutableStateOf(prefsStore.loadLastWatchedUri()) }
  var userPlaylists by remember { mutableStateOf(prefsStore.loadPlaylists()) }
  var recentExternals by remember { mutableStateOf(prefsStore.loadRecentExternals()) }

  // Playlist creation / add-to-playlist / rename dialogs
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }
  var pendingAddUrisToPlaylist by remember { mutableStateOf<List<String>?>(null) }
  var pendingRenamePlaylist by remember { mutableStateOf<UserMediaPlaylist?>(null) }

  val mediaPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      hasVideoPermission = DeviceMediaLibraryScanner.hasVideoReadPermission(context)
      hasAudioPermission = DeviceMediaLibraryScanner.hasAudioReadPermission(context)
      refreshTick++
    }

  val fallbackVideoFolder = stringResource(R.string.app_name)
  val fallbackMusicFolder = stringResource(R.string.player_hub_tab_music)

  LaunchedEffect(appDownloadedItems, hasVideoPermission, hasAudioPermission, refreshTick, refreshTrigger) {
    isScanning = true
    allVideos = DeviceMediaLibraryScanner.scanVideos(context, appDownloadedItems, fallbackVideoFolder)
    allAudio = DeviceMediaLibraryScanner.scanAudio(context, appDownloadedItems, fallbackMusicFolder)
    savedPositions = prefsStore.loadPositionMap()
    lastWatchedUri = prefsStore.loadLastWatchedUri()
    recentExternals = prefsStore.loadRecentExternals()
    isScanning = false
  }

  val nowMs = remember(refreshTick, allVideos.size, allAudio.size) { System.currentTimeMillis() }
  val videoFolders = remember(allVideos, nowMs, sortOrder, searchQuery) {
    DeviceMediaLibraryHelper.groupByFolder(allVideos, nowMs, sortOrder, searchQuery)
  }
  val audioFolders = remember(allAudio, nowMs, sortOrder, searchQuery) {
    DeviceMediaLibraryHelper.groupByFolder(allAudio, nowMs, sortOrder, searchQuery)
  }
  val recentVideos = remember(allVideos, nowMs) {
    DeviceMediaLibraryHelper.recentItems(allVideos, nowMs)
  }
  val recentAudio = remember(allAudio, nowMs) {
    DeviceMediaLibraryHelper.recentItems(allAudio, nowMs)
  }
  val allMediaByUri = remember(allVideos, allAudio) {
    (allVideos + allAudio).associateBy { it.contentUri }
  }

  val continueWatchingVideo =
    remember(allVideos, lastWatchedUri, savedPositions) {
      allVideos.firstOrNull { it.contentUri == lastWatchedUri }
        ?: allVideos.firstOrNull { (savedPositions[it.contentUri] ?: 0L) > 0L }
        ?: allVideos.firstOrNull()
    }

  fun playDeviceMediaList(target: DeviceMediaItem, list: List<DeviceMediaItem>) {
    prefsStore.saveLastWatchedUri(target.contentUri)
    lastWatchedUri = target.contentUri
    onPlayItem(target.toDownloadedItem(), list.map { it.toDownloadedItem() })
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    BackHandler {
      if (isSearchVisible) {
        isSearchVisible = false
        searchQuery = ""
      } else if (activeView !is PlayerHubView.Root) {
        activeView = PlayerHubView.Root
      } else {
        onDismiss()
      }
    }

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .background(HubBg)
          .safeDrawingPadding(),
    ) {
      // Top Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = {
            if (activeView !is PlayerHubView.Root) {
              activeView = PlayerHubView.Root
            } else {
              onDismiss()
            }
          },
        ) {
          Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.action_close),
            tint = Color.White,
          )
        }
        if (isSearchVisible) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
              Text(stringResource(R.string.player_hub_search_hint), color = HubMuted, maxLines = 1)
            },
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = HubGreen,
                unfocusedBorderColor = HubChipBg,
                cursorColor = HubGreen,
              ),
            modifier = Modifier.weight(1f).padding(end = 4.dp),
          )
          IconButton(onClick = {
            isSearchVisible = false
            searchQuery = ""
          }) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
          }
        } else {
          val headerTitle =
            when (val v = activeView) {
              PlayerHubView.Root ->
                when (selectedTab) {
                  PlayerHubTab.VIDEO -> stringResource(R.string.player_hub_tab_video)
                  PlayerHubTab.MUSIC -> stringResource(R.string.player_hub_tab_music)
                  PlayerHubTab.PLAYLISTS -> stringResource(R.string.player_hub_tab_playlists)
                }
              is PlayerHubView.AllItems ->
                if (v.isAudio) stringResource(R.string.player_hub_all_music) else stringResource(R.string.player_hub_all_videos)
              is PlayerHubView.RecentItems -> stringResource(R.string.player_hub_recent)
              is PlayerHubView.FolderDetail -> v.folderName
              is PlayerHubView.PlaylistDetail -> v.title
            }
          Text(
            text = headerTitle,
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
          )
          IconButton(onClick = { isSearchVisible = true }) {
            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.player_hub_search), tint = Color.White)
          }
          IconButton(onClick = onOpenDeviceFile) {
            Icon(Icons.Default.FolderOpen, contentDescription = stringResource(R.string.player_open_device_file), tint = Color.White)
          }
          Box {
            IconButton(onClick = { showTopMenu = true }) {
              Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.White)
            }
            DropdownMenu(
              expanded = showTopMenu,
              onDismissRequest = { showTopMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_refresh)) },
                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                onClick = {
                  showTopMenu = false
                  refreshTick++
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_new_playlist)) },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = {
                  showTopMenu = false
                  showCreatePlaylistDialog = true
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_add_shortcut)) },
                leadingIcon = { Icon(Icons.Default.AddToHomeScreen, contentDescription = null) },
                onClick = {
                  showTopMenu = false
                  val result = PlayerShortcutHelper.requestPinPlayerShortcut(context)
                  val msgRes =
                    when (result) {
                      PinPlayerShortcutResult.REQUESTED -> R.string.player_shortcut_pin_requested
                      PinPlayerShortcutResult.UNSUPPORTED,
                      PinPlayerShortcutResult.FAILED,
                      -> R.string.player_shortcut_pin_unsupported
                    }
                  Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_LONG).show()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_downloader_chip)) },
                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                onClick = {
                  showTopMenu = false
                  onOpenDownloader()
                },
              )
            }
          }
        }
      }

      // Main Content Body
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (val view = activeView) {
          PlayerHubView.Root -> {
            when (selectedTab) {
              PlayerHubTab.VIDEO,
              PlayerHubTab.MUSIC,
              -> {
                val isAudioTab = selectedTab == PlayerHubTab.MUSIC
                val folders = if (isAudioTab) audioFolders else videoFolders
                val recentList = if (isAudioTab) recentAudio else recentVideos
                val hasPerm = if (isAudioTab) hasAudioPermission else hasVideoPermission

                LazyColumn(
                  modifier = Modifier.fillMaxSize(),
                  contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                  // Pill Chips Row (All Videos / Downloader / Open File)
                  item(key = "quick_pills") {
                    Row(
                      modifier =
                        Modifier
                          .fillMaxWidth()
                          .horizontalScroll(rememberScrollState())
                          .padding(horizontal = 14.dp, vertical = 6.dp),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      HubPillChip(
                        icon = if (isAudioTab) Icons.Default.MusicNote else Icons.Default.SmartDisplay,
                        label =
                          if (isAudioTab) {
                            stringResource(R.string.player_hub_all_music)
                          } else {
                            stringResource(R.string.player_hub_all_videos)
                          },
                        onClick = { activeView = PlayerHubView.AllItems(isAudio = isAudioTab) },
                      )
                      HubPillChip(
                        icon = Icons.Default.Download,
                        label = stringResource(R.string.player_hub_downloader_chip),
                        onClick = onOpenDownloader,
                      )
                      HubPillChip(
                        icon = Icons.Default.FolderOpen,
                        label = stringResource(R.string.player_open_device_file),
                        onClick = onOpenDeviceFile,
                      )
                    }
                  }

                  // Continue Watching Thumbnail Strip (Video tab)
                  if (!isAudioTab && continueWatchingVideo != null) {
                    item(key = "continue_strip") {
                      val savedPos = savedPositions[continueWatchingVideo.contentUri] ?: 0L
                      val progress = DeviceMediaLibraryHelper.computeResumeProgressFraction(savedPos, continueWatchingVideo.durationMs)
                      Row(
                        modifier =
                          Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        ContinueWatchingCard(
                          item = continueWatchingVideo,
                          progressFraction = progress,
                          onClick = { playDeviceMediaList(continueWatchingVideo, allVideos) },
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = { activeView = PlayerHubView.RecentItems(isAudio = false) }) {
                          Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.player_hub_recent),
                            tint = HubMuted,
                            modifier = Modifier.size(28.dp),
                          )
                        }
                      }
                    }
                  }

                  // Permission prompt card if device media access not granted yet
                  if (!hasPerm) {
                    item(key = "perm_card") {
                      Surface(
                        color = HubCardBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                      ) {
                        Row(
                          modifier = Modifier.padding(14.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                          Text(
                            text = stringResource(R.string.player_hub_permission_hint),
                            color = Color.White.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                          )
                          Button(
                            onClick = { mediaPermissionLauncher.launch(DeviceMediaLibraryScanner.requiredMediaPermissions()) },
                            colors = ButtonDefaults.buttonColors(containerColor = HubGreen, contentColor = Color.Black),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                          ) {
                            Text(stringResource(R.string.player_hub_grant_permission), fontWeight = FontWeight.SemiBold)
                          }
                        }
                      }
                    }
                  }

                  // Folder Header ("10 ПАПКИ" + Sort icon)
                  item(key = "folders_header") {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = stringResource(R.string.player_hub_folders_count, folders.size),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.weight(1f),
                      )
                      IconButton(
                        onClick = { sortOrder = sortOrder.next() },
                        modifier = Modifier.size(36.dp),
                      ) {
                        Icon(
                          Icons.Default.SwapVert,
                          contentDescription = stringResource(R.string.player_hub_sort),
                          tint = Color.White,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                    }
                  }

                  if (isScanning && folders.isEmpty()) {
                    item(key = "loading") {
                      Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = HubGreen)
                      }
                    }
                  } else {
                    // Special "Недавние" row
                    if (recentList.isNotEmpty() && searchQuery.isBlank()) {
                      item(key = "recent_row") {
                        Row(
                          modifier =
                            Modifier
                              .fillMaxWidth()
                              .clickable { activeView = PlayerHubView.RecentItems(isAudio = isAudioTab) }
                              .padding(horizontal = 16.dp, vertical = 12.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                          Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Icon(
                              imageVector = Icons.Default.Folder,
                              contentDescription = null,
                              tint = HubFolderGray,
                              modifier = Modifier.size(42.dp),
                            )
                            Icon(
                              imageVector = Icons.Default.History,
                              contentDescription = null,
                              tint = HubBg,
                              modifier = Modifier.size(16.dp).padding(top = 3.dp),
                            )
                          }
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                          ) {
                            Text(
                              text = stringResource(R.string.player_hub_recent),
                              color = Color.White,
                              fontSize = 17.sp,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                              text =
                                if (isAudioTab) {
                                  stringResource(R.string.player_hub_added_audio, recentList.size)
                                } else {
                                  stringResource(R.string.player_hub_added_videos, recentList.size)
                                },
                              color = HubGreen,
                              fontSize = 14.sp,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                          }
                        }
                      }
                    }

                    // Device Media Folders
                    items(folders, key = { "${selectedTab}_${it.folderKey}" }) { folder ->
                      FolderListRow(
                        folder = folder,
                        onClick = {
                          activeView = PlayerHubView.FolderDetail(folder.folderKey, folder.displayName, isAudioTab)
                        },
                        onPlayAll = {
                          folder.items.firstOrNull()?.let { first -> playDeviceMediaList(first, folder.items) }
                        },
                        onAddToPlaylist = {
                          pendingAddUrisToPlaylist = folder.items.map { it.contentUri }
                        },
                      )
                    }

                    if (folders.isEmpty()) {
                      item(key = "empty_folders") {
                        Text(
                          text = stringResource(R.string.player_empty_library),
                          color = HubMuted,
                          style = MaterialTheme.typography.bodyMedium,
                          modifier = Modifier.padding(horizontal = 20.dp, vertical = 32.dp),
                        )
                      }
                    }
                  }
                }
              }

              PlayerHubTab.PLAYLISTS -> {
                PlaylistsHubTab(
                  userPlaylists = userPlaylists,
                  appDownloadedItems = appDownloadedItems,
                  recentExternals = recentExternals,
                  allMediaByUri = allMediaByUri,
                  onCreatePlaylist = { showCreatePlaylistDialog = true },
                  onOpenPlaylist = { title, playlistId, items ->
                    activeView = PlayerHubView.PlaylistDetail(title, playlistId, items)
                  },
                  onPlayPlaylist = { items ->
                    items.firstOrNull()?.let { first -> playDeviceMediaList(first, items) }
                  },
                  onRenamePlaylist = { pl -> pendingRenamePlaylist = pl },
                  onDeletePlaylist = { pl ->
                    val updated = DeviceMediaLibraryHelper.deletePlaylist(userPlaylists, pl.id)
                    userPlaylists = updated
                    prefsStore.savePlaylists(updated)
                  },
                )
              }
            }
          }

          is PlayerHubView.AllItems -> {
            val source = if (view.isAudio) allAudio else allVideos
            val filtered = filterItemsByQuery(source, searchQuery)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
            )
          }

          is PlayerHubView.RecentItems -> {
            val source = if (view.isAudio) recentAudio else recentVideos
            val filtered = filterItemsByQuery(source, searchQuery)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
            )
          }

          is PlayerHubView.FolderDetail -> {
            val source =
              (if (view.isAudio) allAudio else allVideos)
                .filter { it.folderKey == view.folderKey }
            val filtered = filterItemsByQuery(source, searchQuery)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
            )
          }

          is PlayerHubView.PlaylistDetail -> {
            val liveItems =
              if (view.playlistId != null) {
                val pl = userPlaylists.firstOrNull { it.id == view.playlistId }
                pl?.itemUris?.mapNotNull { allMediaByUri[it] }.orEmpty()
              } else {
                view.items
              }
            val filtered = filterItemsByQuery(liveItems, searchQuery)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onRemoveFromPlaylist =
                if (view.playlistId != null) {
                  { chosen ->
                    val updated = DeviceMediaLibraryHelper.removeItemFromPlaylist(userPlaylists, view.playlistId, chosen.contentUri)
                    userPlaylists = updated
                    prefsStore.savePlaylists(updated)
                  }
                } else {
                  null
                },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
            )
          }
        }
      }

      // Bottom Navigation Bar (Video / Music / Playlists with vibrant green active state)
      HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
      Row(
        modifier = Modifier.fillMaxWidth().background(HubBarBg).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        HubBottomNavItem(
          icon = Icons.Default.Movie,
          label = stringResource(R.string.player_hub_tab_video),
          selected = selectedTab == PlayerHubTab.VIDEO,
          onClick = {
            selectedTab = PlayerHubTab.VIDEO
            activeView = PlayerHubView.Root
          },
        )
        HubBottomNavItem(
          icon = Icons.Default.MusicNote,
          label = stringResource(R.string.player_hub_tab_music),
          selected = selectedTab == PlayerHubTab.MUSIC,
          onClick = {
            selectedTab = PlayerHubTab.MUSIC
            activeView = PlayerHubView.Root
          },
        )
        HubBottomNavItem(
          icon = Icons.AutoMirrored.Filled.PlaylistPlay,
          label = stringResource(R.string.player_hub_tab_playlists),
          selected = selectedTab == PlayerHubTab.PLAYLISTS,
          onClick = {
            selectedTab = PlayerHubTab.PLAYLISTS
            activeView = PlayerHubView.Root
          },
        )
      }
    }

    if (showCreatePlaylistDialog) {
      PlaylistNameInputDialog(
        title = stringResource(R.string.player_hub_new_playlist),
        initialName = "",
        onConfirm = { name ->
          val updated =
            DeviceMediaLibraryHelper.createPlaylist(
              existing = userPlaylists,
              name = name,
              id = UUID.randomUUID().toString(),
              nowMs = System.currentTimeMillis(),
            )
          userPlaylists = updated
          prefsStore.savePlaylists(updated)
          showCreatePlaylistDialog = false
        },
        onDismiss = { showCreatePlaylistDialog = false },
      )
    }

    pendingRenamePlaylist?.let { targetPl ->
      PlaylistNameInputDialog(
        title = stringResource(R.string.player_hub_rename),
        initialName = targetPl.name,
        onConfirm = { newName ->
          val updated = DeviceMediaLibraryHelper.renamePlaylist(userPlaylists, targetPl.id, newName)
          userPlaylists = updated
          prefsStore.savePlaylists(updated)
          pendingRenamePlaylist = null
        },
        onDismiss = { pendingRenamePlaylist = null },
      )
    }

    pendingAddUrisToPlaylist?.let { urisToAdd ->
      AddToPlaylistDialog(
        playlists = userPlaylists,
        onSelectPlaylist = { pl ->
          val updated = DeviceMediaLibraryHelper.addItemsToPlaylist(userPlaylists, pl.id, urisToAdd)
          userPlaylists = updated
          prefsStore.savePlaylists(updated)
          pendingAddUrisToPlaylist = null
        },
        onCreateNewAndAdd = { name ->
          val updated =
            DeviceMediaLibraryHelper.createPlaylist(
              existing = userPlaylists,
              name = name,
              initialUris = urisToAdd,
              id = UUID.randomUUID().toString(),
              nowMs = System.currentTimeMillis(),
            )
          userPlaylists = updated
          prefsStore.savePlaylists(updated)
          pendingAddUrisToPlaylist = null
        },
        onDismiss = { pendingAddUrisToPlaylist = null },
      )
    }
  }
}

private fun filterItemsByQuery(items: List<DeviceMediaItem>, query: String): List<DeviceMediaItem> {
  val q = query.trim().lowercase()
  if (q.isEmpty()) return items
  return items.filter { it.title.lowercase().contains(q) || it.folderName.lowercase().contains(q) }
}

@Composable
private fun HubPillChip(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
) {
  Surface(
    color = HubChipBg,
    shape = RoundedCornerShape(22.dp),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(17.dp))
      Text(label, color = Color.White.copy(alpha = 0.92f), fontSize = 14.sp, maxLines = 1)
    }
  }
}

@Composable
private fun ContinueWatchingCard(
  item: DeviceMediaItem,
  progressFraction: Float,
  onClick: () -> Unit,
) {
  val context = LocalContext.current
  var thumb by remember(item.contentUri) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(item.contentUri) {
    thumb = DeviceMediaLibraryScanner.loadVideoThumbnail(context, item.contentUri)
  }

  Box(
    modifier =
      Modifier
        .width(164.dp)
        .height(94.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(HubCardBg)
        .clickable(onClick = onClick),
  ) {
    val bmp = thumb
    if (bmp != null) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = item.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Icon(
        Icons.Default.Movie,
        contentDescription = null,
        tint = HubMuted,
        modifier = Modifier.align(Alignment.Center).size(34.dp),
      )
    }

    if (item.durationMs > 0L) {
      Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 7.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
          Text(
            text = PlayerFormatHelper.formatPlayerTimeMs(item.durationMs),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }

    // Thin bright green progress bar along the bottom edge
    val displayFrac = if (progressFraction > 0f) progressFraction.coerceIn(0.06f, 1f) else 0.08f
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(3.dp)
          .align(Alignment.BottomStart)
          .background(Color.White.copy(alpha = 0.22f)),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth(displayFrac)
            .height(3.dp)
            .background(HubGreen),
      )
    }
  }
}

@Composable
private fun FolderListRow(
  folder: MediaFolderSummary,
  onClick: () -> Unit,
  onPlayAll: () -> Unit,
  onAddToPlaylist: () -> Unit,
) {
  var showMenu by remember { mutableStateOf(false) }
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = Icons.Default.Folder,
      contentDescription = null,
      tint = HubFolderGray,
      modifier = Modifier.size(42.dp),
    )
    Spacer(modifier = Modifier.width(16.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.weight(1f),
    ) {
      Text(
        text = folder.displayName,
        color = Color.White,
        fontSize = 17.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      Text(
        text = "${folder.items.size}",
        color = HubMuted,
        fontSize = 15.sp,
      )
      if (folder.hasNewItems) {
        Surface(
          color = HubNewRed,
          shape = RoundedCornerShape(4.dp),
        ) {
          Text(
            text = stringResource(R.string.player_hub_new_badge),
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
    }
    Box {
      IconButton(onClick = { showMenu = true }, modifier = Modifier.size(38.dp)) {
        Icon(Icons.Default.MoreVert, contentDescription = null, tint = HubMuted, modifier = Modifier.size(20.dp))
      }
      DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
        DropdownMenuItem(
          text = { Text(stringResource(R.string.player_hub_play_folder)) },
          onClick = {
            showMenu = false
            onPlayAll()
          },
        )
        DropdownMenuItem(
          text = { Text(stringResource(R.string.player_hub_add_to_playlist)) },
          onClick = {
            showMenu = false
            onAddToPlaylist()
          },
        )
      }
    }
  }
}

@Composable
private fun MediaItemsListView(
  items: List<DeviceMediaItem>,
  savedPositions: Map<String, Long>,
  onPlay: (DeviceMediaItem) -> Unit,
  onAddToPlaylist: (DeviceMediaItem) -> Unit,
  onRemoveFromPlaylist: ((DeviceMediaItem) -> Unit)? = null,
  onShare: (DeviceMediaItem) -> Unit,
  onOpenExternal: (DeviceMediaItem) -> Unit,
) {
  if (items.isEmpty()) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text(stringResource(R.string.player_empty_library), color = HubMuted)
    }
    return
  }
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(vertical = 6.dp),
  ) {
    items(items, key = { it.contentUri }) { media ->
      var showMenu by remember { mutableStateOf(false) }
      val savedPos = savedPositions[media.contentUri] ?: 0L
      val progress = DeviceMediaLibraryHelper.computeResumeProgressFraction(savedPos, media.durationMs)
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable { onPlay(media) }
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (media.isAudio) {
          Surface(
            color = HubCardBg,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(50.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.MusicNote, contentDescription = null, tint = HubGreen, modifier = Modifier.size(26.dp))
            }
          }
        } else {
          val context = LocalContext.current
          var thumb by remember(media.contentUri) { mutableStateOf<Bitmap?>(null) }
          LaunchedEffect(media.contentUri) {
            thumb = DeviceMediaLibraryScanner.loadVideoThumbnail(context, media.contentUri)
          }
          Box(
            modifier =
              Modifier
                .width(116.dp)
                .height(66.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(HubCardBg),
          ) {
            val bmp = thumb
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Icon(Icons.Default.Movie, contentDescription = null, tint = HubMuted, modifier = Modifier.align(Alignment.Center))
            }
            if (media.durationMs > 0L) {
              Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
              ) {
                Text(
                  text = PlayerFormatHelper.formatPlayerTimeMs(media.durationMs),
                  color = Color.White,
                  fontSize = 11.sp,
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
              }
            }
            if (progress > 0f) {
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .align(Alignment.BottomStart)
                    .background(Color.White.copy(alpha = 0.2f)),
              ) {
                Box(modifier = Modifier.fillMaxWidth(progress).height(2.5.dp).background(HubGreen))
              }
            }
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = media.title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          val meta =
            listOfNotNull(
              if (media.isAudio && media.durationMs > 0L) PlayerFormatHelper.formatPlayerTimeMs(media.durationMs) else null,
              if (media.sizeBytes > 0L) formatFileSize(media.sizeBytes) else null,
              media.folderName.takeIf { it.isNotBlank() },
            ).joinToString(" • ")
          if (meta.isNotEmpty()) {
            Text(text = meta, color = HubMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
        Box {
          IconButton(onClick = { showMenu = true }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = HubMuted, modifier = Modifier.size(18.dp))
          }
          DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.player_hub_add_to_playlist)) },
              onClick = {
                showMenu = false
                onAddToPlaylist(media)
              },
            )
            if (onRemoveFromPlaylist != null) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_remove)) },
                onClick = {
                  showMenu = false
                  onRemoveFromPlaylist(media)
                },
              )
            }
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_share)) },
              onClick = {
                showMenu = false
                onShare(media)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_open_external_player)) },
              onClick = {
                showMenu = false
                onOpenExternal(media)
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PlaylistsHubTab(
  userPlaylists: List<UserMediaPlaylist>,
  appDownloadedItems: List<DownloadedItem>,
  recentExternals: List<DownloadedItem>,
  allMediaByUri: Map<String, DeviceMediaItem>,
  onCreatePlaylist: () -> Unit,
  onOpenPlaylist: (title: String, playlistId: String?, items: List<DeviceMediaItem>) -> Unit,
  onPlayPlaylist: (List<DeviceMediaItem>) -> Unit,
  onRenamePlaylist: (UserMediaPlaylist) -> Unit,
  onDeletePlaylist: (UserMediaPlaylist) -> Unit,
) {
  val downloadedMedia =
    remember(appDownloadedItems, allMediaByUri) {
      appDownloadedItems
        .filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) }
        .map { item ->
          allMediaByUri[item.contentUri]
            ?: DeviceMediaItem(
              id = item.id,
              title = item.fileName,
              contentUri = item.contentUri,
              mimeType = item.mimeType,
              sizeBytes = item.sizeBytes,
              durationMs = 0L,
              dateAddedMs = item.dateAddedMs,
              folderName = item.savedLocation,
              folderKey = item.savedLocation.lowercase(),
              isAudio = item.mimeType.startsWith("audio/", ignoreCase = true),
            )
        }
    }
  val recentExternalMedia =
    remember(recentExternals, allMediaByUri) {
      recentExternals
        .filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) }
        .map { item ->
          allMediaByUri[item.contentUri]
            ?: DeviceMediaItem(
              id = item.id,
              title = item.fileName,
              contentUri = item.contentUri,
              mimeType = item.mimeType,
              sizeBytes = item.sizeBytes,
              durationMs = 0L,
              dateAddedMs = item.dateAddedMs,
              folderName = "",
              folderKey = "",
              isAudio = item.mimeType.startsWith("audio/", ignoreCase = true),
            )
        }
    }

  val downloadedTitle = stringResource(R.string.player_hub_downloaded)
  val recentExtTitle = stringResource(R.string.player_recent_external_title)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    item(key = "create_pl") {
      Surface(
        color = HubChipBg,
        shape = RoundedCornerShape(14.dp),
        onClick = onCreatePlaylist,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(color = HubGreen.copy(alpha = 0.2f), shape = CircleShape, modifier = Modifier.size(36.dp)) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.Add, contentDescription = null, tint = HubGreen)
            }
          }
          Text(stringResource(R.string.player_hub_new_playlist), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
      }
    }

    item(key = "smart_downloaded") {
      PlaylistCardRow(
        title = downloadedTitle,
        count = downloadedMedia.size,
        onClick = { onOpenPlaylist(downloadedTitle, null, downloadedMedia) },
        onPlay = { onPlayPlaylist(downloadedMedia) },
      )
    }

    if (recentExternalMedia.isNotEmpty()) {
      item(key = "smart_recent_ext") {
        PlaylistCardRow(
          title = recentExtTitle,
          count = recentExternalMedia.size,
          onClick = { onOpenPlaylist(recentExtTitle, null, recentExternalMedia) },
          onPlay = { onPlayPlaylist(recentExternalMedia) },
        )
      }
    }

    items(userPlaylists, key = { it.id }) { pl ->
      val resolvedItems = pl.itemUris.mapNotNull { allMediaByUri[it] }
      PlaylistCardRow(
        title = pl.name,
        count = resolvedItems.size,
        onClick = { onOpenPlaylist(pl.name, pl.id, resolvedItems) },
        onPlay = { onPlayPlaylist(resolvedItems) },
        onRename = { onRenamePlaylist(pl) },
        onDelete = { onDeletePlaylist(pl) },
      )
    }
  }
}

@Composable
private fun PlaylistCardRow(
  title: String,
  count: Int,
  onClick: () -> Unit,
  onPlay: () -> Unit,
  onRename: (() -> Unit)? = null,
  onDelete: (() -> Unit)? = null,
) {
  var showMenu by remember { mutableStateOf(false) }
  Surface(
    color = HubCardBg,
    shape = RoundedCornerShape(14.dp),
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null, tint = HubGreen, modifier = Modifier.size(30.dp))
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("$count", color = HubMuted, fontSize = 12.sp)
      }
      if (count > 0) {
        IconButton(onClick = onPlay, modifier = Modifier.size(36.dp)) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
        }
      }
      if (onRename != null || onDelete != null) {
        Box {
          IconButton(onClick = { showMenu = true }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = HubMuted, modifier = Modifier.size(18.dp))
          }
          DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            if (onRename != null) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_rename)) },
                onClick = {
                  showMenu = false
                  onRename()
                },
              )
            }
            if (onDelete != null) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete)) },
                onClick = {
                  showMenu = false
                  onDelete()
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HubBottomNavItem(
  icon: ImageVector,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val tint = if (selected) HubGreen else HubMuted
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 4.dp),
  ) {
    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
    Spacer(modifier = Modifier.height(2.dp))
    Text(label, color = tint, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
  }
}

@Composable
private fun PlaylistNameInputDialog(
  title: String,
  initialName: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var text by remember(initialName) { mutableStateOf(initialName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        placeholder = { Text(stringResource(R.string.player_hub_playlist_name_hint)) },
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      TextButton(
        enabled = text.trim().isNotEmpty(),
        onClick = { onConfirm(text.trim()) },
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
private fun AddToPlaylistDialog(
  playlists: List<UserMediaPlaylist>,
  onSelectPlaylist: (UserMediaPlaylist) -> Unit,
  onCreateNewAndAdd: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var newName by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.player_hub_add_to_playlist)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        playlists.forEach { pl ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            onClick = { onSelectPlaylist(pl) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(pl.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text("${pl.itemUris.size}", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          singleLine = true,
          placeholder = { Text(stringResource(R.string.player_hub_new_playlist)) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        enabled = newName.trim().isNotEmpty(),
        onClick = { onCreateNewAndAdd(newName.trim()) },
      ) {
        Text(stringResource(R.string.player_hub_create_and_add))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}
