package com.example.videodownloader.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import java.io.File
import java.net.HttpURLConnection
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal fun buildVideoFormatSelector(
  quality: VideoQuality,
  audioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
): String {
  val heightFilter = quality.maxHeight?.let { "[height<=$it]" } ?: ""
  val defaultSelector =
    "bestvideo$heightFilter[ext=mp4]+bestaudio[ext=m4a]/" +
      "bestvideo$heightFilter+bestaudio/" +
      "best$heightFilter[ext=mp4]/best$heightFilter/best"
  val audioLangFilter =
    when (audioLanguage) {
      MediaLanguagePreference.AUTO -> return defaultSelector
      MediaLanguagePreference.RU -> "[language^=ru]"
      MediaLanguagePreference.EN -> "[language^=en]"
      MediaLanguagePreference.ORIGINAL -> "[format_note*=original]"
    }
  val preferredPart =
    "bestvideo$heightFilter[ext=mp4]+bestaudio$audioLangFilter/" +
      "bestvideo$heightFilter+bestaudio$audioLangFilter/"
  val originalFallback =
    if (audioLanguage == MediaLanguagePreference.ORIGINAL) {
      "bestvideo$heightFilter[ext=mp4]+bestaudio[language_preference>0]/" +
        "bestvideo$heightFilter+bestaudio[language_preference>0]/"
    } else {
      ""
    }
  return "$preferredPart$originalFallback$defaultSelector"
}

internal fun buildAudioOnlyFormatSelector(
  audioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
): String? =
  when (audioLanguage) {
    MediaLanguagePreference.AUTO -> null
    MediaLanguagePreference.RU -> "bestaudio[language^=ru]/bestaudio[ext=m4a]/bestaudio/best"
    MediaLanguagePreference.EN -> "bestaudio[language^=en]/bestaudio[ext=m4a]/bestaudio/best"
    MediaLanguagePreference.ORIGINAL ->
      "bestaudio[format_note*=original]/bestaudio[language_preference>0]/bestaudio[ext=m4a]/bestaudio/best"
  }

internal fun resolveSubtitleLangsArg(
  subtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
): String =
  when (subtitleLanguage) {
    MediaLanguagePreference.AUTO -> "ru.*,en.*,ru,en"
    MediaLanguagePreference.RU -> "ru.*,ru"
    MediaLanguagePreference.EN -> "en.*,en"
    MediaLanguagePreference.ORIGINAL -> "orig.*,orig"
  }
