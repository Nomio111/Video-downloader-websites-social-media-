package com.example.videodownloader.ui.browser

import com.example.videodownloader.data.DetectedMedia
import com.example.videodownloader.data.MediaSniffer

data class DomMediaCandidate(
  val url: String,
  val mime: String? = null,
  val width: Int? = null,
  val height: Int? = null,
  val durationSeconds: Int? = null,
  val isAutoLoopMuted: Boolean = false,
  val hasAdHint: Boolean = false,
)

/** JavaScript snippet and pure-Kotlin parser for extracting HTML5 video/meta sources from a page. */
object BrowserDomScanner {
  val extractionScript: String =
    """
    (function() {
      var results = [];
      var seen = {};
      function hasAdMarker(el) {
        var cur = el;
        var depth = 0;
        while (cur && depth < 4) {
          var cls = ((cur.id || '') + ' ' + (typeof cur.className === 'string' ? cur.className : '')).toLowerCase();
          if (/(^|[\s_-])(preroll|midroll|ad-player|ad-video|ad_container|sponsored|reklama)([\s_-]|$)/.test(cls)) {
            return true;
          }
          cur = cur.parentElement;
          depth++;
        }
        return false;
      }
      function add(url, mime, w, h, d, autoLoopMuted, adHint) {
        if (!url || typeof url !== 'string') return;
        url = url.trim();
        if (!url || url.indexOf('blob:') === 0 || url.indexOf('data:') === 0) return;
        if (seen[url]) return;
        seen[url] = true;
        results.push({
          url: url,
          mime: mime || '',
          width: Math.round(w || 0),
          height: Math.round(h || 0),
          duration: (isFinite(d) && d > 0) ? Math.round(d) : 0,
          autoLoopMuted: autoLoopMuted ? 1 : 0,
          adHint: adHint ? 1 : 0
        });
      }
      function parseHeightHint(raw) {
        if (!raw) return 0;
        var m = String(raw).match(/(2160|1440|1080|720|540|480|360|240)/);
        return m ? parseInt(m[1], 10) : 0;
      }
      function scanDoc(doc) {
        if (!doc) return;
        var videos = doc.querySelectorAll('video');
        for (var i = 0; i < videos.length && results.length < 40; i++) {
          var v = videos[i];
          var w = v.videoWidth || 0;
          var h = v.videoHeight || 0;
          var d = v.duration || 0;
          var alm = !!(v.loop && v.muted);
          var ah = hasAdMarker(v);
          if (v.currentSrc) add(v.currentSrc, '', w, h, d, alm, ah);
          if (v.src) add(v.src, '', w, h, d, alm, ah);
          var sources = v.querySelectorAll('source');
          for (var j = 0; j < sources.length; j++) {
            var s = sources[j];
            var qHint = parseHeightHint(
              s.getAttribute('size') ||
                s.getAttribute('label') ||
                s.getAttribute('res') ||
                s.getAttribute('data-quality') ||
                s.getAttribute('title')
            );
            var isCurrent = s.src && v.currentSrc && s.src === v.currentSrc;
            var sh = qHint > 0 ? qHint : ((isCurrent || sources.length === 1) ? h : 0);
            var sw = (isCurrent || sources.length === 1) ? w : 0;
            add(s.src, s.type || '', sw, sh, d, alm, ah);
          }
        }
        var metas = doc.querySelectorAll('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"], meta[name="twitter:player:stream"]');
        for (var m = 0; m < metas.length && results.length < 40; m++) {
          add(metas[m].getAttribute('content'), '', 0, 0, 0, false, false);
        }
      }
      try {
        scanDoc(document);
        var frames = document.querySelectorAll('iframe');
        for (var f = 0; f < frames.length && results.length < 40; f++) {
          try {
            if (frames[f].contentDocument) scanDoc(frames[f].contentDocument);
          } catch (e) {}
        }
      } catch (e) {}
      return JSON.stringify(results);
    })();
    """.trimIndent()

  /**
   * Parses the JSON string returned by `WebView.evaluateJavascript` (which may be a JSON-encoded
   * string literal wrapping the JSON array) without relying on Android `org.json` stubs.
   */
  fun parseScriptResult(rawJsResult: String?): List<DomMediaCandidate> {
    val unwrapped = unwrapEvaluateJavascriptString(rawJsResult) ?: return emptyList()
    if (!unwrapped.startsWith("[")) return emptyList()

    val candidates = mutableListOf<DomMediaCandidate>()
    var idx = 1
    while (idx < unwrapped.length) {
      val objStart = unwrapped.indexOf('{', idx)
      if (objStart < 0) break
      val objEnd = findObjectEnd(unwrapped, objStart)
      if (objEnd < 0) break
      val objBody = unwrapped.substring(objStart + 1, objEnd)
      parseObjectFields(objBody)?.let { candidates += it }
      idx = objEnd + 1
    }
    return candidates
  }

  fun toDetectedMedia(
    candidates: List<DomMediaCandidate>,
    pageUrl: String?,
    pageTitle: String?,
    userAgent: String?,
    nowMs: Long = System.currentTimeMillis(),
  ): List<DetectedMedia> =
    candidates.mapNotNull { c ->
      MediaSniffer.fromDomCandidate(
        url = c.url,
        mimeType = c.mime,
        pageUrl = pageUrl,
        pageTitle = pageTitle,
        width = c.width,
        height = c.height,
        durationSeconds = c.durationSeconds,
        isAutoLoopMuted = c.isAutoLoopMuted,
        hasAdHint = c.hasAdHint,
        userAgent = userAgent,
        nowMs = nowMs,
      )
    }

  private fun unwrapEvaluateJavascriptString(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed == "null") return null
    if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2) {
      return decodeJsonString(trimmed.substring(1, trimmed.length - 1))
    }
    return trimmed
  }

  private fun findObjectEnd(text: String, start: Int): Int {
    var inString = false
    var escaped = false
    for (i in start + 1 until text.length) {
      val ch = text[i]
      if (escaped) {
        escaped = false
        continue
      }
      if (ch == '\\' && inString) {
        escaped = true
        continue
      }
      if (ch == '"') {
        inString = !inString
      } else if (ch == '}' && !inString) {
        return i
      }
    }
    return -1
  }

  private fun parseObjectFields(body: String): DomMediaCandidate? {
    val fields = mutableMapOf<String, String>()
    var i = 0
    while (i < body.length) {
      while (i < body.length && (body[i].isWhitespace() || body[i] == ',')) i++
      if (i >= body.length || body[i] != '"') break
      val keyEnd = findStringEnd(body, i + 1)
      if (keyEnd < 0) break
      val key = decodeJsonString(body.substring(i + 1, keyEnd))
      i = keyEnd + 1
      while (i < body.length && (body[i].isWhitespace() || body[i] == ':')) i++
      if (i >= body.length) break
      if (body[i] == '"') {
        val valEnd = findStringEnd(body, i + 1)
        if (valEnd < 0) break
        fields[key] = decodeJsonString(body.substring(i + 1, valEnd))
        i = valEnd + 1
      } else {
        val valStart = i
        while (i < body.length && body[i] != ',') i++
        fields[key] = body.substring(valStart, i).trim()
      }
    }

    val url = fields["url"]?.takeIf { it.isNotBlank() } ?: return null
    return DomMediaCandidate(
      url = url,
      mime = fields["mime"]?.takeIf { it.isNotBlank() },
      width = fields["width"]?.toIntOrNull(),
      height = fields["height"]?.toIntOrNull(),
      durationSeconds = fields["duration"]?.toIntOrNull(),
      isAutoLoopMuted = fields["autoLoopMuted"] == "1",
      hasAdHint = fields["adHint"] == "1",
    )
  }

  private fun findStringEnd(text: String, start: Int): Int {
    var escaped = false
    for (i in start until text.length) {
      val ch = text[i]
      if (escaped) {
        escaped = false
        continue
      }
      if (ch == '\\') {
        escaped = true
      } else if (ch == '"') {
        return i
      }
    }
    return -1
  }

  private fun decodeJsonString(raw: String): String {
    if (!raw.contains('\\')) return raw
    val sb = StringBuilder(raw.length)
    var i = 0
    while (i < raw.length) {
      val ch = raw[i]
      if (ch == '\\' && i + 1 < raw.length) {
        val next = raw[i + 1]
        when (next) {
          '"' -> { sb.append('"'); i += 2 }
          '\\' -> { sb.append('\\'); i += 2 }
          '/' -> { sb.append('/'); i += 2 }
          'n' -> { sb.append('\n'); i += 2 }
          'r' -> { sb.append('\r'); i += 2 }
          't' -> { sb.append('\t'); i += 2 }
          'u' -> {
            if (i + 5 < raw.length) {
              val hex = raw.substring(i + 2, i + 6).toIntOrNull(16)
              if (hex != null) {
                sb.append(hex.toChar())
                i += 6
              } else {
                sb.append(ch); i++
              }
            } else {
              sb.append(ch); i++
            }
          }
          else -> { sb.append(next); i += 2 }
        }
      } else {
        sb.append(ch)
        i++
      }
    }
    return sb.toString()
  }
}
