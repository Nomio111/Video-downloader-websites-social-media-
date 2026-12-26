package com.example.videodownloader

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.videodownloader.data.AppThemeMode
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.ui.books.BookCoverExtractor
import com.example.videodownloader.ui.books.BookReaderDialog
import com.example.videodownloader.ui.books.BookReaderFormat
import com.example.videodownloader.ui.books.BookReaderShortcutHelper
import com.example.videodownloader.ui.books.BookReaderStore
import com.example.videodownloader.ui.books.BookShelfHelper
import com.example.videodownloader.ui.books.BookReaderShelfHeader
import com.example.videodownloader.ui.books.ImportedLocalBook
import com.example.videodownloader.ui.books.MyBooksShelfSection
import com.example.videodownloader.ui.main.openMediaItem
import com.example.videodownloader.ui.main.shareMediaItem
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated top-level Activity for the standalone Book Reader shortcut & launcher icon
 * (mirroring [StandalonePlayerActivity]). Follows the main app's theme automatically,
 * provides a proper back arrow, home-screen shortcut pin action, and handles ACTION_VIEW.
 */
class StandaloneBookReaderActivity : ComponentActivity() {
  private var incomingViewBook by mutableStateOf<DownloadedItem?>(null)
  private var openedFromApp by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    applyReaderTaskDescription(this)
    openedFromApp =
      savedInstanceState?.getBoolean(KEY_OPENED_FROM_APP)
        ?: intent?.getBooleanExtra(BookReaderShortcutHelper.EXTRA_OPENED_FROM_APP, false)
        ?: false
    if (savedInstanceState == null) {
      incomingViewBook = resolveIncomingBookIntent(this, intent)
    }
    BookCoverExtractor.cleanupTempFiles(this)

    enableEdgeToEdge()
    setContent {
      val app = applicationContext as VideoDownloaderApp
      val themeMode by app.preferences.themeModeFlow.collectAsStateWithLifecycle()
      val dynamicColor by app.preferences.dynamicColorFlow.collectAsStateWithLifecycle()
      val appLanguage by app.preferences.languageFlow.collectAsStateWithLifecycle()

      val isDark =
        when (themeMode) {
          AppThemeMode.SYSTEM -> isSystemInDarkTheme()
          AppThemeMode.LIGHT -> false
          AppThemeMode.DARK -> true
        }

      val baseContext = LocalContext.current
      val localizedContext =
        remember(baseContext, appLanguage) {
          createLocalizedContext(baseContext, appLanguage)
        }
      val localizedConfig =
        remember(localizedContext) { localizedContext.resources.configuration }

      LaunchedEffect(localizedContext) {
        BookReaderShortcutHelper.syncDynamicReaderShortcut(localizedContext)
        applyReaderTaskDescription(
          this@StandaloneBookReaderActivity,
          localizedContext.getString(R.string.reader_shortcut_label),
        )
      }

      CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
      ) {
        VideoDownloaderTheme(darkTheme = isDark, dynamicColor = dynamicColor) {
          val scope = rememberCoroutineScope()
          val readerStore = remember(localizedContext) { BookReaderStore(localizedContext) }
          val readerRevision by readerStore.revision.collectAsStateWithLifecycle()
          val progressMap = remember(readerStore, readerRevision) { readerStore.loadAllProgress() }
          val globalBookmarks = remember(readerStore, readerRevision) { readerStore.loadAllGlobalBookmarks() }
          val importedLocalBooks = remember(readerStore, readerRevision) { readerStore.loadImportedLocalBooks() }

          var launcherIconEnabled by remember {
            mutableStateOf(BookReaderShortcutHelper.isReaderLauncherAliasEnabled(localizedContext))
          }
          var showMoreMenu by remember { mutableStateOf(false) }

          var downloadedBooks by remember { mutableStateOf<List<DownloadedItem>>(emptyList()) }
          var refreshTick by remember { mutableIntStateOf(0) }
          val lifecycleOwner = LocalLifecycleOwner.current

          DisposableEffect(lifecycleOwner) {
            val observer =
              LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) refreshTick++
              }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
          }

          LaunchedEffect(refreshTick) {
            downloadedBooks =
              withContext(Dispatchers.IO) {
                try {
                  app.repository.loadSavedItems().filter(BookReaderFormat::isBookLikeItem)
                } catch (ce: CancellationException) {
                  throw ce
                } catch (_: Throwable) {
                  emptyList()
                }
              }
          }

          val allShelfBooks =
            remember(downloadedBooks, importedLocalBooks) {
              val downloadedUris = downloadedBooks.mapTo(HashSet()) { it.contentUri }
              val importedItems =
                importedLocalBooks
                  .filterNot { it.uri in downloadedUris }
                  .map { local ->
                    DownloadedItem(
                      id = "local_book:${local.uri}",
                      fileName = local.fileName,
                      contentUri = local.uri,
                      mimeType = local.mimeType,
                      sizeBytes = local.sizeBytes,
                      dateAddedMs = local.addedAtMs,
                    )
                  }
              importedItems + downloadedBooks
            }

          var activeReaderBook by remember { mutableStateOf<Pair<DownloadedItem, Int?>?>(null) }

          val goBackToDownloader: () -> Unit = {
            if (openedFromApp) {
              val backIntent =
                Intent(this@StandaloneBookReaderActivity, MainActivity::class.java).apply {
                  action = Intent.ACTION_MAIN
                  addCategory(Intent.CATEGORY_LAUNCHER)
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
              startActivity(backIntent)
              finish()
            } else {
              // Launched from home-screen shortcut, launcher icon, or external file viewer: return there.
              finish()
            }
          }

          LaunchedEffect(incomingViewBook) {
            val book = incomingViewBook ?: return@LaunchedEffect
            incomingViewBook = null
            if (BookReaderFormat.isReadableItem(book)) {
              val persisted =
                runCatching {
                  contentResolver.takePersistableUriPermission(
                    Uri.parse(book.contentUri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                  )
                  true
                }.getOrDefault(false)
              if (persisted) {
                readerStore.addImportedLocalBook(
                  ImportedLocalBook(
                    uri = book.contentUri,
                    fileName = book.fileName,
                    mimeType = book.mimeType,
                    sizeBytes = book.sizeBytes,
                    addedAtMs = System.currentTimeMillis(),
                  ),
                )
              }
              activeReaderBook = book to null
            } else {
              openMediaItem(this@StandaloneBookReaderActivity, book)
            }
          }

          val pickLocalBookLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
              if (uri != null) {
                val persisted =
                  runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    true
                  }.getOrDefault(false)
                val item = queryDocumentAsBookItem(this@StandaloneBookReaderActivity, uri)
                if (persisted) {
                  readerStore.addImportedLocalBook(
                    ImportedLocalBook(
                      uri = item.contentUri,
                      fileName = item.fileName,
                      mimeType = item.mimeType,
                      sizeBytes = item.sizeBytes,
                      addedAtMs = item.dateAddedMs,
                    ),
                  )
                }
                activeReaderBook = item to null
              }
            }

          Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
              BookReaderShelfHeader(
                totalBooks = allShelfBooks.size,
                launcherIconEnabled = launcherIconEnabled,
                onBack = goBackToDownloader,
                onPinShortcut = { BookReaderShortcutHelper.requestPinReaderShortcutWithToast(localizedContext) },
                onToggleLauncherIcon = {
                  val next = !launcherIconEnabled
                  if (BookReaderShortcutHelper.setReaderLauncherAliasEnabled(localizedContext, next)) {
                    launcherIconEnabled = next
                    val msgRes =
                      if (next) R.string.reader_launcher_icon_enabled else R.string.reader_launcher_icon_disabled
                    Toast.makeText(localizedContext, localizedContext.getString(msgRes), Toast.LENGTH_SHORT).show()
                  } else {
                    Toast.makeText(
                      localizedContext,
                      localizedContext.getString(R.string.reader_launcher_icon_failed),
                      Toast.LENGTH_LONG,
                    ).show()
                  }
                },
              )
            },
          ) { innerPadding ->
            Box(
              modifier =
                Modifier
                  .fillMaxSize()
                  .padding(innerPadding)
                  .padding(horizontal = 16.dp),
            ) {
              MyBooksShelfSection(
                items = allShelfBooks,
                progressMap = progressMap,
                globalBookmarks = globalBookmarks,
                onOpenBook = { book, pageOverride ->
                  if (BookReaderFormat.isReadableItem(book)) {
                    activeReaderBook = book to pageOverride
                  } else {
                    openMediaItem(this@StandaloneBookReaderActivity, book)
                  }
                },
                onOpenExternal = { book -> openMediaItem(this@StandaloneBookReaderActivity, book) },
                onShareBook = { book -> shareMediaItem(this@StandaloneBookReaderActivity, book) },
                onDeleteBook = { book ->
                  val key = BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)
                  if (book.id.startsWith("local_book:")) {
                    runCatching {
                      contentResolver.releasePersistableUriPermission(
                        Uri.parse(book.contentUri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                      )
                    }
                    readerStore.removeImportedLocalBook(book.contentUri, removeAssociatedProgress = true)
                  } else {
                    scope.launch {
                      val deleted = withContext(Dispatchers.IO) {
                        runCatching { app.repository.deleteSavedItem(book) }.getOrDefault(false)
                      }
                      if (deleted) {
                        readerStore.removeProgress(key)
                        refreshTick++
                      }
                    }
                  }
                },
                onToggleFavorite = { book ->
                  val key = BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)
                  readerStore.toggleFavorite(key, book.fileName, book.contentUri)
                },
                onSetStatus = { book, status ->
                  val key = BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)
                  readerStore.setStatus(key, book.fileName, book.contentUri, status)
                },
                onSetCollection = { book, collection ->
                  val key = BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)
                  readerStore.setCollection(key, book.fileName, book.contentUri, collection)
                },
                onRemoveGlobalBookmark = { gb ->
                  readerStore.removeBookmark(gb.bookKey, gb.bookmark.id)
                },
                onPickLocalBook = {
                  pickLocalBookLauncher.launch(
                    arrayOf(
                      "application/pdf",
                      "application/epub+zip",
                      "application/vnd.comicbook+zip",
                      "application/x-cbz",
                      "application/x-fictionbook+xml",
                      "application/zip",
                      "text/plain",
                      "application/octet-stream",
                    ),
                  )
                },
                onSwitchToSearch = goBackToDownloader,
              )
            }
          }

          activeReaderBook?.let { (book, pageOverride) ->
            key(BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)) {
              BookReaderDialog(
                item = book,
                store = readerStore,
                initialPageOverride = pageOverride,
                onOpenExternal = { openMediaItem(this@StandaloneBookReaderActivity, book) },
                onDismiss = { activeReaderBook = null },
              )
            }
          }
        }
      }
    }
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putBoolean(KEY_OPENED_FROM_APP, openedFromApp)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    openedFromApp = intent.getBooleanExtra(BookReaderShortcutHelper.EXTRA_OPENED_FROM_APP, false)
    resolveIncomingBookIntent(this, intent)?.let { incomingViewBook = it }
  }

  companion object {
    private const val READER_TASK_COLOR = 0xFF231F2B.toInt()
    private const val KEY_OPENED_FROM_APP = "reader_opened_from_app"

    private fun resolveIncomingBookIntent(context: Context, intent: Intent?): DownloadedItem? {
      if (intent?.action != Intent.ACTION_VIEW) return null
      val uri = intent.data ?: return null
      return queryDocumentAsBookItem(context, uri, intent.type)
    }

    private fun queryDocumentAsBookItem(
      context: Context,
      uri: Uri,
      fallbackMime: String? = null,
    ): DownloadedItem {
      var displayName = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "book" }
      var sizeBytes = 0L
      runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
          if (c.moveToFirst()) {
            c.getString(0)?.takeIf { it.isNotBlank() }?.let { displayName = it }
            if (!c.isNull(1)) sizeBytes = c.getLong(1)
          }
        }
      }
      val mime = context.contentResolver.getType(uri).orEmpty().ifBlank { fallbackMime.orEmpty() }
      return DownloadedItem(
        id = "local_book:$uri",
        fileName = displayName,
        contentUri = uri.toString(),
        mimeType = mime,
        sizeBytes = sizeBytes,
        dateAddedMs = System.currentTimeMillis(),
      )
    }

    @Suppress("DEPRECATION")
    private fun applyReaderTaskDescription(
      activity: ComponentActivity,
      labelOverride: String? = null,
    ) {
      val label = labelOverride ?: activity.getString(R.string.reader_shortcut_label)
      val desc =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          ActivityManager.TaskDescription.Builder()
            .setLabel(label)
            .setIcon(R.drawable.ic_book_reader_shortcut)
            .setPrimaryColor(READER_TASK_COLOR)
            .build()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          ActivityManager.TaskDescription(label, R.drawable.ic_book_reader_shortcut, READER_TASK_COLOR)
        } else {
          val bmp =
            runCatching {
              val drawable = ContextCompat.getDrawable(activity, R.drawable.ic_book_reader_shortcut) ?: return@runCatching null
              val size = 96
              val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
              val c = Canvas(b)
              drawable.setBounds(0, 0, size, size)
              drawable.draw(c)
              b
            }.getOrNull()
          ActivityManager.TaskDescription(label, bmp, READER_TASK_COLOR)
        }
      runCatching { activity.setTaskDescription(desc) }
    }
  }
}
