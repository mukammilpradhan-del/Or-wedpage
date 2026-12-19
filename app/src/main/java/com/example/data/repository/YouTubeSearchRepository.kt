package com.example.data.repository

import android.util.Log
import com.example.data.model.VideoRecommendation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.Collections
import java.util.concurrent.TimeUnit

class YouTubeSearchRepository(
    cacheDir: File? = null
) {

    private data class CachedVideoResult(
        val videos: List<VideoRecommendation>,
        val cachedAtMs: Long
    )

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder().apply {
            connectTimeout(5, TimeUnit.SECONDS)
            readTimeout(6, TimeUnit.SECONDS)
            callTimeout(8, TimeUnit.SECONDS)
            followRedirects(true)
            if (cacheDir != null) {
                val httpCacheDir = File(cacheDir, "yt_http_cache")
                cache(Cache(httpCacheDir, HTTP_CACHE_SIZE_BYTES))
            }
        }.build()
    }

    private val queryCache: MutableMap<String, CachedVideoResult> = Collections.synchronizedMap(
        object : LinkedHashMap<String, CachedVideoResult>(48, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedVideoResult>?): Boolean {
                return size > MAX_MEMORY_CACHE_ENTRIES
            }
        }
    )

    suspend fun searchEducationalVideos(
        query: String,
        maxResults: Int = 2
    ): List<VideoRecommendation> = withContext(Dispatchers.IO) {
        val cleanQuery = buildSearchQuery(query)
        val cacheKey = "${cleanQuery.lowercase()}|$maxResults"
        val now = System.currentTimeMillis()
        synchronized(queryCache) {
            val hit = queryCache[cacheKey]
            if (hit != null && (now - hit.cachedAtMs) <= MEMORY_CACHE_TTL_MS) {
                return@withContext hit.videos
            }
        }

        val results = searchYouTubeHtml(cleanQuery, maxResults)
            .ifEmpty { searchViaDuckDuckGoAndOEmbed(cleanQuery, maxResults) }
            .take(maxResults)

        if (results.isNotEmpty()) {
            queryCache[cacheKey] = CachedVideoResult(videos = results, cachedAtMs = now)
        }
        return@withContext results
    }

    internal fun buildSearchQuery(rawQuery: String): String {
        val trimmed = rawQuery.trim()
            .replace(NEWLINE_REGEX, " ")
            .take(120)
        val lower = trimmed.lowercase()
        val hasIslamicContext = ISLAMIC_CONTEXT_KEYWORDS.any { lower.contains(it) }
        return if (hasIslamicContext) {
            "$trimmed islamic explanation lecture"
        } else {
            "$trimmed islamic bayan quran sunnah"
        }
    }

    private fun searchYouTubeHtml(query: String, maxResults: Int): List<VideoRecommendation> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.youtube.com/results?search_query=$encoded&hl=en&gl=US"
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                )
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header(
                    "Cookie",
                    "SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg; CONSENT=YES+cb.20210328-17-p0.en+FX+678"
                )
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val html = readBoundedBody(response.body) ?: return emptyList()
                val initialJson = extractYtInitialDataJson(html) ?: return emptyList()
                parseYtInitialData(initialJson, maxResults)
            }
        } catch (e: Exception) {
            Log.w(TAG, "YouTube web search parse failed: ${e.javaClass.simpleName}")
            emptyList()
        }
    }

    private fun extractYtInitialDataJson(html: String): JSONObject? {
        var startIdx = -1
        for (marker in YT_DATA_MARKERS) {
            val idx = html.indexOf(marker)
            if (idx != -1) {
                startIdx = html.indexOf('{', idx + marker.length)
                if (startIdx != -1) break
            }
        }
        if (startIdx == -1) return null

        val scriptEnd = html.indexOf("</script>", startIdx)
        if (scriptEnd != -1) {
            val braceEnd = html.lastIndexOf('}', scriptEnd)
            if (braceEnd > startIdx) {
                runCatching {
                    return JSONObject(html.substring(startIdx, braceEnd + 1))
                }
            }
        }

        var depth = 0
        var inString = false
        var escaped = false
        for (i in startIdx until html.length) {
            val ch = html[i]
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
                continue
            }
            if (!inString) {
                if (ch == '{') depth++
                else if (ch == '}') {
                    depth--
                    if (depth == 0) {
                        val jsonStr = html.substring(startIdx, i + 1)
                        return JSONObject(jsonStr)
                    }
                }
            }
        }
        return null
    }

    internal fun parseYtInitialData(root: JSONObject, maxResults: Int): List<VideoRecommendation> {
        val candidates = mutableListOf<Pair<Int, VideoRecommendation>>()
        val seenIds = mutableSetOf<String>()
        collectVideoCandidates(root, candidates, seenIds, depth = 0)
        return selectOneLongAndOneShort(candidates, maxResults)
    }

    private fun collectVideoCandidates(
        node: Any?,
        candidates: MutableList<Pair<Int, VideoRecommendation>>,
        seenIds: MutableSet<String>,
        depth: Int
    ) {
        if (node == null || candidates.size >= 24 || depth > 18) return
        when (node) {
            is JSONObject -> {
                val videoRenderer = node.optJSONObject("videoRenderer")
                    ?: node.optJSONObject("compactVideoRenderer")
                    ?: node.optJSONObject("gridVideoRenderer")
                if (videoRenderer != null) {
                    parseClassicVideoRenderer(videoRenderer, seenIds)?.let { rec ->
                        candidates.add(scoreVideoRelevance(rec.title, rec.channelName) to rec)
                    }
                }
                val lockup = node.optJSONObject("lockupViewModel")
                if (lockup != null) {
                    parseLockupViewModel(lockup, seenIds)?.let { rec ->
                        candidates.add(scoreVideoRelevance(rec.title, rec.channelName) to rec)
                    }
                }
                val keys = node.keys()
                while (keys.hasNext() && candidates.size < 24) {
                    val key = keys.next()
                    if (key == "videoRenderer" || key == "compactVideoRenderer" ||
                        key == "gridVideoRenderer" || key == "lockupViewModel"
                    ) {
                        continue
                    }
                    collectVideoCandidates(node.opt(key), candidates, seenIds, depth + 1)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (candidates.size >= 24) break
                    collectVideoCandidates(node.opt(i), candidates, seenIds, depth + 1)
                }
            }
        }
    }

    private fun parseClassicVideoRenderer(
        renderer: JSONObject,
        seenIds: MutableSet<String>
    ): VideoRecommendation? {
        val videoId = renderer.optString("videoId", "")
        if (!VIDEO_ID_REGEX.matches(videoId) || !seenIds.add(videoId)) return null

        val navUrl = renderer.optJSONObject("navigationEndpoint")
            ?.optJSONObject("commandMetadata")
            ?.optJSONObject("webCommandMetadata")
            ?.optString("url", "") ?: ""
        if (navUrl.startsWith("/shorts/")) return null

        val title = extractRunsOrSimpleText(renderer.optJSONObject("title"))
        if (title.isBlank()) return null

        val channelName = extractRunsOrSimpleText(renderer.optJSONObject("ownerText"))
            .ifBlank { extractRunsOrSimpleText(renderer.optJSONObject("longBylineText")) }
            .ifBlank { extractRunsOrSimpleText(renderer.optJSONObject("shortBylineText")) }
            .ifBlank { "YouTube" }

        val duration = extractVideoDuration(renderer).ifBlank { "Video" }
        return VideoRecommendation(
            videoId = videoId,
            title = title,
            channelName = channelName,
            duration = duration,
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            videoUrl = "https://www.youtube.com/watch?v=$videoId"
        )
    }

    private fun parseLockupViewModel(
        lockup: JSONObject,
        seenIds: MutableSet<String>
    ): VideoRecommendation? {
        val contentType = lockup.optString("contentType", "")
        if (contentType.isNotBlank() && contentType != "LOCKUP_CONTENT_TYPE_VIDEO") return null

        val videoId = lockup.optString("contentId", "")
        if (!VIDEO_ID_REGEX.matches(videoId) || !seenIds.add(videoId)) return null

        val metadataVm = lockup.optJSONObject("metadata")
            ?.optJSONObject("lockupMetadataViewModel") ?: return null
        val title = metadataVm.optJSONObject("title")
            ?.optString("content", "")
            ?.trim()
            .orEmpty()
        if (title.isBlank()) return null

        val channelName = metadataVm.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
            ?.optJSONObject(0)
            ?.optJSONArray("metadataParts")
            ?.optJSONObject(0)
            ?.optJSONObject("text")
            ?.optString("content", "")
            ?.trim()
            .orEmpty()
            .ifBlank { "YouTube" }

        val duration = extractLockupDuration(lockup).ifBlank { "Video" }
        return VideoRecommendation(
            videoId = videoId,
            title = title,
            channelName = channelName,
            duration = duration,
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            videoUrl = "https://www.youtube.com/watch?v=$videoId"
        )
    }

    private fun extractLockupDuration(lockup: JSONObject): String {
        val overlays = lockup.optJSONObject("contentImage")
            ?.optJSONObject("thumbnailViewModel")
            ?.optJSONArray("overlays") ?: return ""
        for (i in 0 until overlays.length()) {
            val overlay = overlays.optJSONObject(i) ?: continue
            val badges = overlay.optJSONObject("thumbnailOverlayBadgeViewModel")
                ?.optJSONArray("thumbnailBadges")
                ?: overlay.optJSONObject("thumbnailBottomOverlayViewModel")
                    ?.optJSONArray("badges")
                ?: continue
            for (j in 0 until badges.length()) {
                val text = badges.optJSONObject(j)
                    ?.optJSONObject("thumbnailBadgeViewModel")
                    ?.optString("text", "")
                    ?.trim()
                    .orEmpty()
                if (parseDurationSeconds(text) > 0) return text
            }
        }
        return ""
    }

    internal fun selectOneLongAndOneShort(
        scoredCandidates: List<Pair<Int, VideoRecommendation>>,
        maxResults: Int = 2
    ): List<VideoRecommendation> {
        if (scoredCandidates.isEmpty() || maxResults <= 0) return emptyList()
        if (maxResults == 1) {
            return listOf(scoredCandidates.maxByOrNull { it.first }!!.second)
        }

        val withDuration = scoredCandidates.map { (score, rec) ->
            Triple(score, parseDurationSeconds(rec.duration), rec)
        }

        // 1. Pick 1 Long Video (>= 5 minutes / 300s preferred, else longest)
        val longPick = withDuration
            .filter { it.second >= 300 }
            .maxWithOrNull(
                compareBy<Triple<Int, Int, VideoRecommendation>> { it.first }
                    .thenByDescending { it.second }
            )
            ?: withDuration.maxWithOrNull(
                compareBy<Triple<Int, Int, VideoRecommendation>> { it.second }
                    .thenBy { it.first }
            )

        // 2. Pick 1 Short Video / YouTube Short (< 60 seconds preferred)
        val shortPick = withDuration
            .filter { it.third.videoId != longPick?.third?.videoId && it.second in 1..59 }
            .maxWithOrNull(
                compareBy<Triple<Int, Int, VideoRecommendation>> { it.first }
                    .thenBy { it.second }
            )
            ?: withDuration
                .filter { it.third.videoId != longPick?.third?.videoId && it.second in 1..180 }
                .minWithOrNull(
                    compareBy<Triple<Int, Int, VideoRecommendation>> {
                        if (it.second > 0) it.second else Int.MAX_VALUE
                    }.thenByDescending { it.first }
                )
            ?: withDuration
                .filter { it.third.videoId != longPick?.third?.videoId }
                .minWithOrNull(
                    compareBy<Triple<Int, Int, VideoRecommendation>> {
                        if (it.second > 0) it.second else Int.MAX_VALUE
                    }.thenByDescending { it.first }
                )

        return listOfNotNull(shortPick?.third, longPick?.third).take(maxResults)
    }

    private fun scoreVideoRelevance(title: String, channelName: String): Int {
        var score = 0
        val lowerChannel = channelName.lowercase()
        val lowerTitle = title.lowercase()
        if (TRUSTED_ISLAMIC_CHANNELS.any { lowerChannel.contains(it) }) score += 10
        if (POSITIVE_TITLE_KEYWORDS.any { lowerTitle.contains(it) }) score += 3
        if (NEGATIVE_TITLE_KEYWORDS.any { lowerTitle.contains(it) }) score -= 10
        return score
    }

    private fun extractVideoDuration(renderer: JSONObject): String {
        val fromLength = extractRunsOrSimpleText(renderer.optJSONObject("lengthText"))
        if (fromLength.isNotBlank()) return fromLength
        val overlays = renderer.optJSONArray("thumbnailOverlays") ?: return ""
        for (k in 0 until overlays.length()) {
            val timeRenderer = overlays.optJSONObject(k)
                ?.optJSONObject("thumbnailOverlayTimeStatusRenderer")
            val text = extractRunsOrSimpleText(timeRenderer?.optJSONObject("text"))
            if (text.isNotBlank()) return text
        }
        return ""
    }

    private fun extractRunsOrSimpleText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText", "")
        if (simple.isNotBlank()) return simple
        val runs: JSONArray = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
        }
        return sb.toString().trim()
    }

    private suspend fun searchViaDuckDuckGoAndOEmbed(
        query: String,
        maxResults: Int
    ): List<VideoRecommendation> {
        return try {
            val encoded = URLEncoder.encode("site:youtube.com/watch $query", "UTF-8")
            val videoIds = mutableListOf<String>()
            val endpoints = listOf(
                "https://html.duckduckgo.com/html/?q=$encoded",
                "https://lite.duckduckgo.com/lite/?q=$encoded"
            )
            for (endpoint in endpoints) {
                if (videoIds.isNotEmpty()) break
                val ddgRequest = Request.Builder()
                    .url(endpoint)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                    )
                    .build()
                runCatching {
                    client.newCall(ddgRequest).execute().use { response ->
                        if (!response.isSuccessful) return@use
                        val html = readBoundedBody(response.body) ?: return@use
                        DUCKDUCKGO_VIDEO_REGEX.findAll(html).forEach { match ->
                            val id = match.groupValues[1]
                            if (VIDEO_ID_REGEX.matches(id) && id !in videoIds) {
                                videoIds.add(id)
                                if (videoIds.size >= maxResults + 2) return@forEach
                            }
                        }
                    }
                }
            }

            if (videoIds.isEmpty()) return emptyList()
            coroutineScope {
                videoIds.take(maxResults + 1)
                    .map { id -> async { verifyViaOEmbed(id) } }
                    .awaitAll()
                    .filterNotNull()
                    .take(maxResults)
            }
        } catch (e: Exception) {
            Log.w(TAG, "DuckDuckGo fallback YouTube search failed: ${e.javaClass.simpleName}")
            emptyList()
        }
    }

    private fun verifyViaOEmbed(videoId: String): VideoRecommendation? {
        if (!VIDEO_ID_REGEX.matches(videoId)) return null
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        return try {
            val encodedWatch = URLEncoder.encode(watchUrl, "UTF-8")
            val request = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encodedWatch&format=json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bodyText = readBoundedBody(response.body, maxBytes = 64 * 1024L) ?: return null
                val json = JSONObject(bodyText)
                val title = json.optString("title", "").trim()
                val author = json.optString("author_name", "YouTube").trim()
                if (title.isBlank()) return null
                VideoRecommendation(
                    videoId = videoId,
                    title = title,
                    channelName = author,
                    duration = "Video",
                    thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                    videoUrl = watchUrl
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readBoundedBody(
        body: okhttp3.ResponseBody?,
        maxBytes: Long = MAX_RESPONSE_BYTES
    ): String? {
        if (body == null) return null
        val contentLength = body.contentLength()
        if (contentLength > maxBytes) {
            Log.w(TAG, "Blocked oversized HTTP response body ($contentLength bytes)")
            return null
        }
        val source = body.source()
        source.request(maxBytes + 1)
        val buffer = source.buffer
        if (buffer.size > maxBytes) {
            Log.w(TAG, "Blocked streamed HTTP response exceeding $maxBytes bytes")
            return null
        }
        return buffer.clone().readUtf8()
    }

    companion object {
        private const val TAG = "YouTubeSearchRepo"
        private const val MAX_RESPONSE_BYTES = 6 * 1024 * 1024L // 6 MB cap for ytInitialData HTML
        private const val HTTP_CACHE_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB OkHttp disk cache
        private const val MAX_MEMORY_CACHE_ENTRIES = 40
        private const val MEMORY_CACHE_TTL_MS = 15L * 60L * 1000L // 15 minutes

        private val NEWLINE_REGEX = Regex("[\\r\\n]+")
        private val VIDEO_ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")
        private val DUCKDUCKGO_VIDEO_REGEX = Regex("""youtube\.com(?:%2F|/)watch(?:%3F|\?)v(?:%3D|=)([a-zA-Z0-9_-]{11})""")
        private val YT_DATA_MARKERS = listOf(
            "var ytInitialData = ",
            "window[\"ytInitialData\"] = ",
            "ytInitialData = "
        )
        private val ISLAMIC_CONTEXT_KEYWORDS = listOf(
            "islam", "islamic", "quran", "hadith", "namaz", "salah",
            "roza", "fasting", "ramadan", "zakat", "hajj", "umrah",
            "prophet", "sunnah", "dua", "halal", "haram", "muslim", "allah", "wudu",
            "surah", "ayah", "ayat", "tafsir", "seerah", "nabi", "rasool", "rasul",
            "muhammad", "sahaba", "fiqh", "masjid", "eid", "jummah", "taraweeh",
            "tahajjud", "istikhara", "nikah", "talaq", "janazah", "qibla", "azan",
            "adhan", "kalima", "tauhid", "tawheed", "shirk", "jannah", "jahannam",
            "deen", "iman", "taqwa", "sabr", "shukr", "istighfar", "zikr", "dhikr",
            "masnoon", "ibadat", "ibadah"
        )
        private val TRUSTED_ISLAMIC_CHANNELS = listOf(
            "yaqeen", "bayyinah", "nouman ali khan", "mufti menk", "omar suleiman",
            "yasir qadhi", "seekersguidance", "onepath", "mercifulservant",
            "muslim central", "islamic guidance", "assim al hakeem", "bilal assad",
            "the daily reminder", "ilmfeed", "quran", "sunnah", "islamicity",
            "freequraneducation", "amau", "sapience", "zaytuna", "almaghrib"
        )
        private val POSITIVE_TITLE_KEYWORDS = listOf(
            "explained", "guide", "step by step", "tafsir", "lecture", "tutorial", "reminder", "story"
        )
        private val NEGATIVE_TITLE_KEYWORDS = listOf("#shorts", "reaction", "prank", "tiktok")

        fun isSafeYouTubeUrl(url: String): Boolean {
            return url.startsWith("https://www.youtube.com/watch?v=") &&
                VIDEO_ID_REGEX.matches(url.removePrefix("https://www.youtube.com/watch?v="))
        }

        fun parseDurationSeconds(duration: String): Int {
            val s = duration.trim()
            if (s.isEmpty()) return -1
            val firstColon = s.indexOf(':')
            if (firstColon <= 0) return -1
            val secondColon = s.indexOf(':', firstColon + 1)
            return if (secondColon == -1) {
                val mins = s.substring(0, firstColon).toIntOrNull() ?: return -1
                val secs = s.substring(firstColon + 1).toIntOrNull() ?: return -1
                mins * 60 + secs
            } else {
                if (s.indexOf(':', secondColon + 1) != -1) return -1
                val hrs = s.substring(0, firstColon).toIntOrNull() ?: return -1
                val mins = s.substring(firstColon + 1, secondColon).toIntOrNull() ?: return -1
                val secs = s.substring(secondColon + 1).toIntOrNull() ?: return -1
                hrs * 3600 + mins * 60 + secs
            }
        }
    }
}
