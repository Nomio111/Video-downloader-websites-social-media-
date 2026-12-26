package com.example.videodownloader

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.videodownloader.data.AppLanguage
import com.example.videodownloader.data.AppThemeMode
import com.example.videodownloader.ui.books.BookReaderShortcutHelper
import com.example.videodownloader.ui.player.ExternalMediaHelper
import com.example.videodownloader.ui.player.IncomingExternalMedia
import com.example.videodownloader.ui.player.PlayerShortcutHelper
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import java.util.Locale

private class LocalizedActivityContext(
  base: Context,
  private val localizedResources: Resources,
) : ContextWrapper(base) {
  override fun getResources(): Resources = localizedResources
}

open class MainActivity : ComponentActivity() {
  protected open val forceStandalonePlayerMode: Boolean = false
  private var incomingSharedText by mutableStateOf<String?>(null)
  private var incomingExternalMedia by mutableStateOf<IncomingExternalMedia?>(null)
  private var launchState by mutableStateOf(MainActivityLaunchState())
  internal var onUserLeaveHintHandler: (() -> Unit)? = null

  protected open fun applyLocalizedTaskDescription(label: String) = Unit

  protected open fun onSwitchToDownloaderFromStandalone() {
    launchState = launchState.switchToDownloader()
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (!forceStandalonePlayerMode && savedInstanceState == null && PlayerShortcutHelper.isPlayerShortcutIntent(intent)) {
      forwardToStandalonePlayer(intent)
      finish()
      return
    }
    if (savedInstanceState == null) {
      if (forceStandalonePlayerMode) {
        launchState =
          MainActivityLaunchState(
            launchStandalonePlayer = true,
            pendingOpenPlayerHub = true,
          )
      }
      handleShareIntent(intent, isWarmLaunch = false)
    } else {
      launchState = MainActivityLaunchState.restoreFromBundle(savedInstanceState)
      if (forceStandalonePlayerMode && !launchState.launchStandalonePlayer) {
        launchState = launchState.copy(launchStandalonePlayer = true)
      }
    }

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
        PlayerShortcutHelper.syncDynamicPlayerShortcut(localizedContext)
        BookReaderShortcutHelper.syncDynamicReaderShortcut(localizedContext)
        if (forceStandalonePlayerMode) {
          applyLocalizedTaskDescription(localizedContext.getString(R.string.player_shortcut_label))
        }
      }

      CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalResources provides localizedContext.resources,
      ) {
        VideoDownloaderTheme(
          darkTheme = isDark,
          dynamicColor = dynamicColor,
        ) {
          Surface(
            modifier = Modifier.fillMaxSize(),
            color = if (launchState.launchStandalonePlayer) Color(0xFF141414) else MaterialTheme.colorScheme.background,
          ) {
            MainNavigation(
              sharedText = incomingSharedText,
              onSharedTextConsumed = { incomingSharedText = null },
              externalMedia = incomingExternalMedia,
              onExternalMediaConsumed = { incomingExternalMedia = null },
              standalonePlayerMode = launchState.launchStandalonePlayer,
              pendingOpenPlayerHub = launchState.pendingOpenPlayerHub,
              onPlayerShortcutConsumed = { launchState = launchState.consumeOpenPlayerHub() },
              pendingCloseStandalonePlayer = launchState.pendingCloseStandalonePlayer,
              onCloseStandalonePlayerConsumed = {
                launchState = launchState.consumeCloseStandalonePlayer()
              },
              onExitStandalonePlayer = {
                val (next, action) = launchState.onExitStandalonePlayer()
                launchState = next
                if (action == StandaloneExitAction.FINISH_ACTIVITY) {
                  finish()
                }
              },
              onSwitchFromStandaloneToDownloader = {
                onSwitchToDownloaderFromStandalone()
              },
            )
          }
        }
      }
    }
  }

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    onUserLeaveHintHandler?.invoke()
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    launchState.writeToBundle(outState)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    if (!forceStandalonePlayerMode && PlayerShortcutHelper.isPlayerShortcutIntent(intent)) {
      forwardToStandalonePlayer(intent)
      return
    }
    setIntent(intent)
    handleShareIntent(intent, isWarmLaunch = true)
  }

  private fun forwardToStandalonePlayer(source: Intent?) {
    val target =
      Intent(this, StandalonePlayerActivity::class.java).apply {
        action = PlayerShortcutHelper.ACTION_OPEN_PLAYER
        data = source?.data
        source?.extras?.let { putExtras(it) }
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
    startActivity(target)
  }

  private fun handleShareIntent(intent: Intent?, isWarmLaunch: Boolean) {
    val sharedText =
      if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
        intent.getStringExtra(Intent.EXTRA_TEXT)
      } else {
        null
      }
    val outcome =
      launchState.applyIntent(
        action = intent?.action,
        componentClassName = intent?.component?.className,
        mimeType = intent?.type,
        sharedText = sharedText,
        isWarmLaunch = isWarmLaunch,
      )
    launchState = outcome.state
    if (!outcome.shouldHandleMediaOrShareIntent) return
    when (intent?.action) {
      Intent.ACTION_SEND -> {
        if (!sharedText.isNullOrBlank()) {
          incomingSharedText = sharedText
        }
      }
      Intent.ACTION_VIEW -> {
        val data = intent.data ?: return
        val resolvedType = intent.type ?: runCatching { contentResolver.getType(data) }.getOrNull()
        if (ExternalMediaHelper.isSupportedExternalMedia(resolvedType, data.toString())) {
          incomingExternalMedia = IncomingExternalMedia(uri = data, mimeType = resolvedType)
        }
      }
    }
  }
}

internal fun createLocalizedContext(base: Context, language: AppLanguage): Context {
  val tag = language.languageTag ?: return base
  val locale = Locale.forLanguageTag(tag)
  val config = Configuration(base.resources.configuration)
  config.setLocale(locale)
  val resContext = base.createConfigurationContext(config)
  return LocalizedActivityContext(base, resContext.resources)
}
