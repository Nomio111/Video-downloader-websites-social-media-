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
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.example.videodownloader.ui.books.ImportedLocalBook
import com.example.videodownloader.ui.books.MyBooksShelfSection
import com.example.videodownloader.ui.common.KawaiiSectionHeader
import com.example.videodownloader.ui.main.openMediaItem
import com.example.videodownloader.ui.main.shareMediaItem
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated top-level Activity for the standalone Book Reader shortcut & launcher icon
 * (mirroring [StandalonePlayerActivity]). Has its own Recents card, taskAffinity, and
 * handles ACTION_VIEW for PDF / CBZ / EPUB / FB2 / TXT files directly.
 */
class StandaloneBookReaderActivity : ComponentActivity() {
  private var incomingViewBook by mutableStateOf<DownloadedItem?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    applyReaderTaskDescription(this)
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
        applyReaderTaskDescription(this@StandaloneBookReaderActivity, localizedContext.getString(R.string.reader_shortcut_label))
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

          LaunchedEffect(incomingViewBook) {
            val book = incomingViewBook ?: return@LaunchedEffect
            incomingViewBook = null
            if (BookReaderFormat.isReadableItem(book)) {
              // Persist on the shelf only when the sender actually granted persistable read access.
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
            topBar = {
              KawaiiSectionHeader(
                title = stringResource(R.string.reader_shortcut_label),
                icon = Icons.AutoMirrored.Filled.MenuBook,
                actions = {
                  IconButton(
                    modifier = androidx.compose.ui.Modifier.size(40.dp),
                    onClick = {
                      val intent =
                        Intent(this@StandaloneBookReaderActivity, MainActivity::class.java).apply {
                          action = Intent.ACTION_MAIN
                          addCategory(Intent.CATEGORY_LAUNCHER)
                          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                      startActivity(intent)
                      finish()
                    },
                  ) {
                    Icon(
                      imageVector = Icons.Default.Download,
                      contentDescription = stringResource(R.string.tab_downloader),
                      modifier = androidx.compose.ui.Modifier.size(22.dp),
                    )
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
                onSwitchToSearch = {
                  val intent =
                    Intent(this@StandaloneBookReaderActivity, MainActivity::class.java).apply {
                      action = Intent.ACTION_MAIN
                      addCategory(Intent.CATEGORY_LAUNCHER)
                      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                  startActivity(intent)
                  finish()
                },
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

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    resolveIncomingBookIntent(this, intent)?.let { incomingViewBook = it }
  }

  companion object {
    private const val READER_TASK_COLOR = 0xFF231F2B.toInt()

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
