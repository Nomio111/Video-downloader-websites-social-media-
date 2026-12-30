package com.example.videodownloader.ui.books

import android.graphics.Bitmap
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

enum class OcrScript(val code: Int, val isRightToLeftColumns: Boolean) {
  LATIN(0, false),
  JAPANESE(1, true),
  KOREAN(2, false),
  CHINESE(3, false);

  companion object {
    fun fromCode(code: Int): OcrScript = entries.firstOrNull { it.code == code } ?: LATIN
  }
}

data class RecognizedOcrBlock(
  val text: String,
  val left: Int,
  val top: Int,
  val right: Int,
  val bottom: Int,
)

/** Pure Kotlin helpers for OCR reading-order sorting and ML Kit language mapping. */
object MlKitReaderLogic {
  fun sortAndJoinBlocks(blocks: List<RecognizedOcrBlock>, script: OcrScript): String {
    val cleaned = blocks.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }
    if (cleaned.isEmpty()) return ""
    val sorted =
      if (script.isRightToLeftColumns) {
        // Manga reading order: top band first, then right-to-left within the band.
        cleaned.sortedWith(
          compareBy<RecognizedOcrBlock>({ it.top / 160 }, { -it.right }),
        )
      } else {
        cleaned.sortedWith(
          compareBy<RecognizedOcrBlock>({ it.top / 80 }, { it.left }),
        )
      }
    return sorted.joinToString("\n\n") { it.text }
  }

  fun mapToMlKitLangTag(code: String): String? =
    when (code.trim().lowercase()) {
      "en" -> "en"
      "ru" -> "ru"
      "uk" -> "uk"
      "ja" -> "ja"
      "ko" -> "ko"
      "zh" -> "zh"
      "de" -> "de"
      "fr" -> "fr"
      "es" -> "es"
      else -> null
    }
}

/** On-device Google ML Kit OCR (Latin / Japanese / Korean / Chinese) + offline translation. */
object MlKitReaderHelper {
  private const val MAX_OCR_DIMENSION = 2048

  private fun prepareSafeArgbBitmap(source: Bitmap): Pair<Bitmap, Boolean>? {
    if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
    val maxSide = maxOf(source.width, source.height)
    val working = source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
    if (maxSide <= MAX_OCR_DIMENSION) return working to true

    val ratio = MAX_OCR_DIMENSION.toFloat() / maxSide.toFloat()
    val targetW = (working.width * ratio).toInt().coerceAtLeast(1)
    val targetH = (working.height * ratio).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(working, targetW, targetH, true)
    if (scaled !== working) {
      working.recycle()
    }
    return scaled to true
  }

  suspend fun recognizeText(bitmap: Bitmap, script: OcrScript): Result<String> {
    // Copy to an owned ARGB_8888 bitmap on the caller thread before switching to IO so
    // RGB_565 / HARDWARE manga pages work and cache eviction cannot recycle the bitmap mid-OCR.
    val prepared =
      try {
        prepareSafeArgbBitmap(bitmap)
      } catch (t: Throwable) {
        return Result.failure(t)
      } ?: return Result.failure(IllegalStateException("Page bitmap unavailable"))
    val (safeBitmap, ownsBitmap) = prepared

    return withContext(Dispatchers.IO) {
      var recognizer: com.google.mlkit.vision.text.TextRecognizer? = null
      try {
        recognizer =
          when (script) {
            OcrScript.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            OcrScript.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
            OcrScript.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
            OcrScript.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
          }
        val activeRecognizer = recognizer
        val image = InputImage.fromBitmap(safeBitmap, 0)
        suspendCancellableCoroutine { cont ->
          activeRecognizer.process(image)
            .addOnSuccessListener { result ->
              val blocks =
                result.textBlocks.mapNotNull { block ->
                  val rect = block.boundingBox
                  val text = block.text.trim()
                  if (text.isEmpty()) {
                    null
                  } else {
                    RecognizedOcrBlock(
                      text = text,
                      left = rect?.left ?: 0,
                      top = rect?.top ?: 0,
                      right = rect?.right ?: 0,
                      bottom = rect?.bottom ?: 0,
                    )
                  }
                }
              val joined = MlKitReaderLogic.sortAndJoinBlocks(blocks, script)
              if (cont.isActive) cont.resume(Result.success(joined))
            }
            .addOnFailureListener { err ->
              if (cont.isActive) cont.resume(Result.failure(err))
            }
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        Result.failure(t)
      } finally {
        runCatching { recognizer?.close() }
        if (ownsBitmap && !safeBitmap.isRecycled) {
          runCatching { safeBitmap.recycle() }
        }
      }
    }
  }

  suspend fun translateOffline(
    text: String,
    sourceLang: String,
    targetLang: String,
  ): BookTranslationOutcome =
    withContext(Dispatchers.IO) {
      val clean = text.trim()
      if (clean.isEmpty()) return@withContext BookTranslationOutcome.EmptyInput

      val resolvedSource =
        if (sourceLang.isBlank() || sourceLang.equals("auto", ignoreCase = true)) {
          BookTranslatorHelper.guessSourceLanguage(clean, targetLang)
        } else {
          sourceLang
        }
      val srcTag = MlKitReaderLogic.mapToMlKitLangTag(resolvedSource)?.let(TranslateLanguage::fromLanguageTag)
      val tgtTag = MlKitReaderLogic.mapToMlKitLangTag(targetLang)?.let(TranslateLanguage::fromLanguageTag)
      if (srcTag == null || tgtTag == null) {
        return@withContext BookTranslationOutcome.Error("Unsupported language pair: $resolvedSource → $targetLang")
      }
      if (srcTag == tgtTag) {
        return@withContext BookTranslationOutcome.Success(clean)
      }

      var translator: com.google.mlkit.nl.translate.Translator? = null
      try {
        val options =
          TranslatorOptions.Builder()
            .setSourceLanguage(srcTag)
            .setTargetLanguage(tgtTag)
            .build()
        translator = Translation.getClient(options)
        val activeTranslator = translator
        val conditions = DownloadConditions.Builder().build()
        val downloadOk =
          suspendCancellableCoroutine<Result<Unit>> { cont ->
            activeTranslator.downloadModelIfNeeded(conditions)
              .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
              .addOnFailureListener { err -> if (cont.isActive) cont.resume(Result.failure(err)) }
          }
        downloadOk.getOrElse { err ->
          return@withContext BookTranslationOutcome.Error(err.message ?: "Model download failed")
        }
        val translatedResult =
          suspendCancellableCoroutine<Result<String>> { cont ->
            activeTranslator.translate(clean)
              .addOnSuccessListener { out -> if (cont.isActive) cont.resume(Result.success(out)) }
              .addOnFailureListener { err -> if (cont.isActive) cont.resume(Result.failure(err)) }
          }
        translatedResult.fold(
          onSuccess = { BookTranslationOutcome.Success(it) },
          onFailure = { err -> BookTranslationOutcome.Error(err.message ?: "Offline translation failed") },
        )
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        BookTranslationOutcome.Error(t.message ?: t.javaClass.simpleName)
      } finally {
        runCatching { translator?.close() }
      }
    }
}
