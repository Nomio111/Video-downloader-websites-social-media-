package com.example.videodownloader.ui.browser

import com.example.videodownloader.data.BrowserAdBlocker
import com.example.videodownloader.data.DetectedMedia
import com.example.videodownloader.data.MediaSniffer
import java.net.URI

data class DomMediaCandidate(
  val url: String,
  val mime: String? = null,
  val width: Int? = null,
  val height: Int? = null,
  val durationSeconds: Int? = null,
  val isAutoLoopMuted: Boolean = false,
  val hasAdHint: Boolean = false,
  val title: String? = null,
)

data class DomEmbedCandidate(
  val url: String,
  val width: Int? = null,
  val height: Int? = null,
)

data class DomScanOutput(
  val media: List<DomMediaCandidate> = emptyList(),
  val embeds: List<DomEmbedCandidate> = emptyList(),
)

/**
 * JavaScript snippet and pure-Kotlin parser for extracting HTML5 video/meta sources from a page,
 * including nested same-origin iframes, open Shadow DOM roots, and cross-origin iframe players.
 */
object BrowserDomScanner {
  val networkHookScript: String =
    """
    (function() {
      if (window.__vdHookInstalled) return;
      window.__vdHookInstalled = true;
      window.__vdCapturedUrls = window.__vdCapturedUrls || [];
      function recordUrl(raw) {
        if (!raw || typeof raw !== 'string') return;
        var u = raw.trim();
        if (!u || u.indexOf('blob:') === 0 || u.indexOf('data:') === 0) return;
        var lower = u.toLowerCase();
        if (/(?:\.m3u8|\.mpd|\.mp4|\.webm|\.mp3|\.m4a|\.aac|\.opus|\.flac|\/manifest|\/master|\/videoplayback|mime=video|mime=audio)/.test(lower)) {
          try { u = new URL(u, window.location.href).href; } catch (e) {}
          if (window.__vdCapturedUrls.indexOf(u) < 0 && window.__vdCapturedUrls.length < 60) {
            window.__vdCapturedUrls.push(u);
          }
        }
      }
      if (typeof window.fetch === 'function') {
        var origFetch = window.fetch;
        window.fetch = function(input) {
          try {
            var url = (typeof input === 'string') ? input : (input && input.url);
            recordUrl(url);
          } catch (e) {}
          return origFetch.apply(this, arguments);
        };
      }
      if (window.XMLHttpRequest && XMLHttpRequest.prototype && XMLHttpRequest.prototype.open) {
        var origOpen = XMLHttpRequest.prototype.open;
        XMLHttpRequest.prototype.open = function(method, url) {
          try { recordUrl(url); } catch (e) {}
          return origOpen.apply(this, arguments);
        };
      }
    })();
    """.trimIndent()

  val extractionScript: String =
    """
    (function() {
      var results = [];
      var seenMedia = {};
      var seenFrames = {};
      var visitedRoots = [];
      function hasAdMarker(el) {
        var cur = el;
        var depth = 0;
        while (cur && depth < 4) {
          var cls = ((cur.id || '') + ' ' + (typeof cur.className === 'string' ? cur.className : '')).toLowerCase();
          if (/(^|[\s_-])(preroll|midroll|ad-player|ad-video|ad_container|sponsored|reklama|adv|banner)([\s_-]|$)/.test(cls)) {
            return true;
          }
          cur = cur.parentElement;
          depth++;
        }
        return false;
      }
      function resolveHttpUrl(rawUrl, baseUri) {
        if (!rawUrl || typeof rawUrl !== 'string') return '';
        var trimmed = rawUrl.trim();
        if (!trimmed || trimmed.indexOf('blob:') === 0 || trimmed.indexOf('data:') === 0 || trimmed.indexOf('javascript:') === 0 || trimmed === 'about:blank') {
          return '';
        }
        try {
          var resolved = new URL(trimmed, baseUri || window.location.href).href;
          if (resolved.indexOf('http://') === 0 || resolved.indexOf('https://') === 0) {
            return resolved;
          }
        } catch (e) {}
        return (trimmed.indexOf('http://') === 0 || trimmed.indexOf('https://') === 0) ? trimmed : '';
      }
      function addMedia(url, mime, w, h, d, autoLoopMuted, adHint, baseUri, title) {
        var resolved = resolveHttpUrl(url, baseUri);
        if (!resolved || seenMedia[resolved]) return;
        seenMedia[resolved] = true;
        results.push({
          kind: 'media',
          url: resolved,
          mime: mime || '',
          width: Math.round(w || 0),
          height: Math.round(h || 0),
          duration: (isFinite(d) && d > 0) ? Math.round(d) : 0,
          autoLoopMuted: autoLoopMuted ? 1 : 0,
          adHint: adHint ? 1 : 0,
          title: title || ''
        });
      }
      function inferDocumentMime(url, attrType) {
        var lower = String(url || '').toLowerCase();
        var pathOnly = lower.split('?')[0].split('#')[0];
        if (/\.epub$/.test(pathOnly) || /(?:^|[&?])(?:format|type|ext)=epub(?:&|$)/.test(lower)) return 'application/epub+zip';
        if (/\.pdf$/.test(pathOnly) || /(?:^|[&?])(?:format|type|ext)=pdf(?:&|$)/.test(lower)) return 'application/pdf';
        if (/\.fb2$/.test(pathOnly) || /(?:^|[&?])(?:format|type|ext)=fb2(?:&|$)/.test(lower)) return 'application/x-fictionbook+xml';
        if (/\.cbz$/.test(pathOnly) || /(?:^|[&?])(?:format|type|ext)=cbz(?:&|$)/.test(lower)) return 'application/vnd.comicbook+zip';
        if (/\.torrent$/.test(pathOnly) || /(?:^|[&?])(?:format|type|ext)=torrent(?:&|$)/.test(lower)) return 'application/x-bittorrent';
        var t = String(attrType || '').toLowerCase();
        if (t.indexOf('epub') >= 0 || t.indexOf('pdf') >= 0 || t.indexOf('fictionbook') >= 0 || t.indexOf('comicbook') >= 0 || t.indexOf('bittorrent') >= 0) return t;
        return '';
      }
      function inferAudioMime(url, attrType) {
        var lower = String(url || '').toLowerCase();
        var pathOnly = lower.split('?')[0].split('#')[0];
        if (/\.mp3$/.test(pathOnly) || /(?:^|[&?])(?:format|type|ext)=mp3(?:&|$)/.test(lower)) return 'audio/mpeg';
        if (/\.m4b$/.test(pathOnly) || /\.m4a$/.test(pathOnly)) return 'audio/mp4';
        if (/\.ogg$/.test(pathOnly) || /\.oga$/.test(pathOnly) || /\.opus$/.test(pathOnly)) return 'audio/ogg';
        if (/\.flac$/.test(pathOnly)) return 'audio/flac';
        if (/\.aac$/.test(pathOnly)) return 'audio/aac';
        if (/\.wav$/.test(pathOnly)) return 'audio/wav';
        var t = String(attrType || '').toLowerCase();
        if (t.indexOf('audio/') === 0) return t;
        return '';
      }
      function inferGifMime(url, attrType) {
        var lower = String(url || '').toLowerCase();
        var pathOnly = lower.split('?')[0].split('#')[0];
        if (/\.gif$/.test(pathOnly) || /(?:^|[&?])(?:format|type|ext)=gif(?:&|$)/.test(lower) || /mime=image(?:%2f|\/)gif/.test(lower)) {
          return 'image/gif';
        }
        var t = String(attrType || '').toLowerCase();
        if (t.indexOf('image/gif') === 0) return 'image/gif';
        return '';
      }
      function pickGifFromSrcset(rawSrcset, attrType) {
        if (!rawSrcset || typeof rawSrcset !== 'string') return '';
        var parts = rawSrcset.split(',');
        var chosen = '';
        for (var i = 0; i < parts.length; i++) {
          var token = parts[i].trim().split(/\s+/)[0];
          if (token && inferGifMime(token, attrType || '')) {
            chosen = token;
          }
        }
        return chosen;
      }
      function addEmbed(url, w, h, baseUri) {
        var resolved = resolveHttpUrl(url, baseUri);
        if (!resolved || seenFrames[resolved]) return;
        seenFrames[resolved] = true;
        results.push({
          kind: 'iframe',
          url: resolved,
          width: Math.round(w || 0),
          height: Math.round(h || 0)
        });
      }
      function parseHeightHint(raw) {
        if (!raw) return 0;
        var m = String(raw).match(/(2160|1440|1080|720|540|480|360|240)/);
        return m ? parseInt(m[1], 10) : 0;
      }
      function looksLikeVideoFrameUrl(url) {
        var lower = url.toLowerCase();
        return /(embed|player|video_ext|videoembed|kodik|alloha|hdvb|bazon|rutube|vk\.com|vkvideo|vimeo|dailymotion|youtube|twitch|ok\.ru)/.test(lower);
      }
      function walkRoot(root, baseUri, depth) {
        if (!root || depth > 5 || results.length >= 60) return;
        for (var vIdx = 0; vIdx < visitedRoots.length; vIdx++) {
          if (visitedRoots[vIdx] === root) return;
        }
        visitedRoots.push(root);

        var videos = root.querySelectorAll('video');
        for (var i = 0; i < videos.length && results.length < 60; i++) {
          var v = videos[i];
          var w = v.videoWidth || 0;
          var h = v.videoHeight || 0;
          var d = v.duration || 0;
          var alm = !!(v.loop && v.muted);
          var ah = hasAdMarker(v);
          addMedia(v.currentSrc, '', w, h, d, alm, ah, baseUri);
          addMedia(v.src, '', w, h, d, alm, ah, baseUri);
          addMedia(v.getAttribute('data-src') || v.getAttribute('data-video') || v.getAttribute('data-hls'), '', w, h, d, alm, ah, baseUri);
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
            var sSrc = s.src || s.getAttribute('data-src') || '';
            var isCurrent = sSrc && v.currentSrc && sSrc === v.currentSrc;
            var sh = qHint > 0 ? qHint : ((isCurrent || sources.length === 1) ? h : 0);
            var sw = (isCurrent || sources.length === 1) ? w : 0;
            addMedia(sSrc, s.type || '', sw, sh, d, alm, ah, baseUri);
          }
        }

        if (typeof root.querySelectorAll === 'function') {
          var metas = root.querySelectorAll('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"], meta[name="twitter:player:stream"]');
          for (var m = 0; m < metas.length && results.length < 60; m++) {
            addMedia(metas[m].getAttribute('content'), '', 0, 0, 0, false, false, baseUri, '');
          }
          var gifMetas = root.querySelectorAll('meta[property="og:image"], meta[property="og:image:url"], meta[property="og:image:secure_url"], meta[name="twitter:image"]');
          for (var gm = 0; gm < gifMetas.length && results.length < 60; gm++) {
            var gmUrl = gifMetas[gm].getAttribute('content');
            if (inferGifMime(gmUrl, '')) {
              addMedia(gmUrl, 'image/gif', 0, 0, 0, true, false, baseUri, '');
            }
          }

          var allEls = root.querySelectorAll('*');
          var elLimit = Math.min(allEls.length, 3500);
          for (var k = 0; k < elLimit && results.length < 60; k++) {
            if (allEls[k].shadowRoot) {
              walkRoot(allEls[k].shadowRoot, baseUri, depth);
            }
          }

          var frames = root.querySelectorAll('iframe, frame');
          for (var f = 0; f < frames.length && results.length < 60; f++) {
            var frame = frames[f];
            var enteredSameOrigin = false;
            try {
              var childDoc = frame.contentDocument || (frame.contentWindow && frame.contentWindow.document);
              if (childDoc && childDoc.location) {
                enteredSameOrigin = true;
                walkRoot(childDoc, childDoc.baseURI || frame.src || baseUri, depth + 1);
              }
            } catch (e) {}

            var rawFrameUrl = frame.src || frame.getAttribute('data-src') || frame.getAttribute('data-lazy-src') || frame.getAttribute('data-frame') || '';
            if (rawFrameUrl && !hasAdMarker(frame)) {
              var rect = frame.getBoundingClientRect ? frame.getBoundingClientRect() : null;
              var fw = Math.round((rect && rect.width) || parseInt(frame.getAttribute('width') || '0', 10) || 0);
              var fh = Math.round((rect && rect.height) || parseInt(frame.getAttribute('height') || '0', 10) || 0);
              var largeEnough = (fw >= 160 && fh >= 90);
              var zeroSizeKnownPlayer = (fw === 0 && fh === 0 && looksLikeVideoFrameUrl(rawFrameUrl));
              if ((!enteredSameOrigin || looksLikeVideoFrameUrl(rawFrameUrl)) && (largeEnough || zeroSizeKnownPlayer)) {
                addEmbed(rawFrameUrl, fw, fh, baseUri);
              }
            }
          }

          var audios = root.querySelectorAll('audio');
          for (var ai = 0; ai < audios.length && results.length < 60; ai++) {
            var a = audios[ai];
            var adur = a.duration || 0;
            var aTitle = (a.getAttribute('title') || a.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim().slice(0, 80);
            var aAd = hasAdMarker(a);
            addMedia(a.currentSrc, 'audio/mpeg', 0, 0, adur, false, aAd, baseUri, aTitle);
            addMedia(a.src, 'audio/mpeg', 0, 0, adur, false, aAd, baseUri, aTitle);
            addMedia(a.getAttribute('data-src'), 'audio/mpeg', 0, 0, adur, false, aAd, baseUri, aTitle);
            var asources = a.querySelectorAll('source');
            for (var aj = 0; aj < asources.length; aj++) {
              var asrc = asources[aj];
              addMedia(asrc.src || asrc.getAttribute('data-src') || '', asrc.type || 'audio/mpeg', 0, 0, adur, false, aAd, baseUri, aTitle);
            }
          }

          var imgs = root.querySelectorAll('img');
          var imgLimit = Math.min(imgs.length, 300);
          for (var ii = 0; ii < imgLimit && results.length < 60; ii++) {
            var img = imgs[ii];
            var iw = img.naturalWidth || img.width || 0;
            var ih = img.naturalHeight || img.height || 0;
            if (img.complete && ((iw > 0 && iw <= 64) || (ih > 0 && ih <= 64))) continue;
            var iTitle = (img.getAttribute('alt') || img.getAttribute('title') || img.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim().slice(0, 80);
            var iAd = hasAdMarker(img);
            var imgCandidates = [
              img.currentSrc,
              img.src,
              img.getAttribute('data-gif'),
              img.getAttribute('data-src'),
              img.getAttribute('data-original'),
              img.getAttribute('data-lazy-src'),
              pickGifFromSrcset(img.getAttribute('srcset'))
            ];
            if (img.parentElement && img.parentElement.tagName && img.parentElement.tagName.toLowerCase() === 'picture') {
              var picSources = img.parentElement.querySelectorAll('source');
              for (var ps = 0; ps < picSources.length && results.length < 60; ps++) {
                var psEl = picSources[ps];
                var psType = psEl.getAttribute('type') || '';
                var psSrc = psEl.getAttribute('src') || pickGifFromSrcset(psEl.getAttribute('srcset'), psType);
                if (psSrc && inferGifMime(psSrc, psType)) {
                  addMedia(psSrc, 'image/gif', iw, ih, 0, true, iAd, baseUri, iTitle);
                }
              }
            }
            for (var ic = 0; ic < imgCandidates.length && results.length < 60; ic++) {
              var cand = imgCandidates[ic];
              if (cand && inferGifMime(cand, '')) {
                addMedia(cand, 'image/gif', iw, ih, 0, true, iAd, baseUri, iTitle);
              }
            }
          }

          var links = root.querySelectorAll('a[href]');
          var linkLimit = Math.min(links.length, 300);
          for (var li = 0; li < linkLimit && results.length < 60; li++) {
            var aEl = links[li];
            var href = aEl.href || aEl.getAttribute('href') || '';
            var docOrAudioMime =
              inferDocumentMime(href, aEl.getAttribute('type')) ||
              inferAudioMime(href, aEl.getAttribute('type')) ||
              inferGifMime(href, aEl.getAttribute('type'));
            if (docOrAudioMime) {
              var labelText = (aEl.textContent || aEl.getAttribute('title') || aEl.getAttribute('download') || '').replace(/\s+/g, ' ').trim().slice(0, 80);
              addMedia(href, docOrAudioMime, 0, 0, 0, false, hasAdMarker(aEl), baseUri, labelText);
            }
          }
        }
      }
      try {
        walkRoot(document, document.baseURI || window.location.href, 0);
        if (window.__vdCapturedUrls && window.__vdCapturedUrls.length) {
          for (var cu = 0; cu < window.__vdCapturedUrls.length && results.length < 60; cu++) {
            addMedia(window.__vdCapturedUrls[cu], '', 0, 0, 0, false, false, document.baseURI || window.location.href, '');
          }
        }
      } catch (e) {}
      return JSON.stringify(results);
    })();
    """.trimIndent()

  fun parseScriptResult(rawJsResult: String?): List<DomMediaCandidate> =
    parseScanOutput(rawJsResult).media

  /**
   * Parses the JSON string returned by `WebView.evaluateJavascript` into both discovered direct
   * `<video>` sources and nested/cross-origin `<iframe>` player candidates without Android `org.json`.
   */
  fun parseScanOutput(
    rawJsResult: String?,
    pageUrl: String? = null,
  ): DomScanOutput {
    val unwrapped = unwrapEvaluateJavascriptString(rawJsResult) ?: return DomScanOutput()
    if (!unwrapped.startsWith("[")) return DomScanOutput()

    val media = mutableListOf<DomMediaCandidate>()
    val embeds = mutableListOf<DomEmbedCandidate>()
    var idx = 1
    while (idx < unwrapped.length) {
      val objStart = unwrapped.indexOf('{', idx)
      if (objStart < 0) break
      val objEnd = findObjectEnd(unwrapped, objStart)
      if (objEnd < 0) break
      val objBody = unwrapped.substring(objStart + 1, objEnd)
      val fields = parseRawFields(objBody)
      if (fields != null) {
        val kind = fields["kind"] ?: "media"
        if (kind == "iframe") {
          toEmbedCandidate(fields, pageUrl)?.let { embeds += it }
        } else {
          toMediaCandidate(fields)?.let { media += it }
        }
      }
      idx = objEnd + 1
    }

    val sortedEmbeds =
      embeds
        .distinctBy { it.url }
        .sortedByDescending { videoFrameScore(it.url) }

    return DomScanOutput(media = media, embeds = sortedEmbeds)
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
        linkTitle = c.title,
        nowMs = nowMs,
      )
    }

  private fun toMediaCandidate(fields: Map<String, String>): DomMediaCandidate? {
    val url = fields["url"]?.takeIf { it.isNotBlank() } ?: return null
    return DomMediaCandidate(
      url = url,
      mime = fields["mime"]?.takeIf { it.isNotBlank() },
      width = fields["width"]?.toIntOrNull(),
      height = fields["height"]?.toIntOrNull(),
      durationSeconds = fields["duration"]?.toIntOrNull(),
      isAutoLoopMuted = fields["autoLoopMuted"] == "1",
      hasAdHint = fields["adHint"] == "1",
      title = fields["title"]?.takeIf { it.isNotBlank() },
    )
  }

  private fun toEmbedCandidate(
    fields: Map<String, String>,
    pageUrl: String?,
  ): DomEmbedCandidate? {
    val url = fields["url"]?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val uri =
      runCatching { URI(url) }.getOrNull()
        ?.takeIf { it.scheme.equals("http", true) || it.scheme.equals("https", true) }
        ?: return null
    if (pageUrl != null && url == pageUrl) return null
    if (BrowserAdBlocker.shouldBlockSubresource(url, pageUrl)) return null

    val host = uri.host?.lowercase().orEmpty()
    val path = uri.path?.lowercase().orEmpty()
    val lower = "$host$path"
    if (
      IGNORED_FRAME_MARKERS.any { marker -> lower.contains(marker) }
    ) {
      return null
    }

    val width = fields["width"]?.toIntOrNull()?.takeIf { it > 0 }
    val height = fields["height"]?.toIntOrNull()?.takeIf { it > 0 }
    return DomEmbedCandidate(url = url, width = width, height = height)
  }

  private fun videoFrameScore(url: String): Int {
    val lower = url.lowercase()
    return VIDEO_FRAME_HINTS.count { hint -> lower.contains(hint) }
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

  private fun parseRawFields(body: String): Map<String, String>? {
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
    return fields.takeIf { !it["url"].isNullOrBlank() }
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

  private val VIDEO_FRAME_HINTS =
    listOf(
      "embed",
      "player",
      "video_ext",
      "videoembed",
      "youtube",
      "youtu.be",
      "vk.com",
      "vkvideo",
      "rutube",
      "vimeo",
      "dailymotion",
      "ok.ru",
      "twitch",
      "kodik",
      "alloha",
      "hdvb",
    )

  private val IGNORED_FRAME_MARKERS =
    listOf(
      "recaptcha",
      "hcaptcha",
      "challenges.cloudflare.com",
      "turnstile",
      "accounts.google.com",
      "disqus.com",
      "facebook.com/plugins/like",
      "facebook.com/plugins/comments",
      "platform.twitter.com/widgets",
    )
}
