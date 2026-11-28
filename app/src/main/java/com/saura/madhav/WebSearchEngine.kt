package com.saura.madhav

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

data class WebSearchResult(
    val title: String,
    val snippet: String,
    val url: String,
    val sourceName: String,
    val publishedDate: String? = null
)

object WebSearchEngine {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val TIME_SENSITIVE_KEYWORDS = listOf(
        "today", "tonight", "yesterday", "tomorrow", "now", "live", "latest",
        "current", "currently", "recent", "score", "match", "playing", "streaming",
        "watch", "telecast", "broadcast", "channel", "platform", "weather",
        "forecast", "temperature", "news", "price", "stock", "rate", "schedule",
        "fixture", "standings", "points table", "result", "winner", "election",
        "release date", "aaj", "abhi", "live score", "2026", "2027"
    )

    fun isTimeSensitiveQuery(query: String): Boolean {
        val lower = query.lowercase(Locale.getDefault())
        return TIME_SENSITIVE_KEYWORDS.any { lower.contains(it) }
    }

    fun shouldSearchWeb(query: String): Boolean {
        val clean = query.lowercase(Locale.getDefault())
            .replace(Regex("""[?!.,]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (clean.length < 3) return false

        val pureGreetings = setOf(
            "hi", "hello", "hey", "hii", "hlo", "hola", "namaste",
            "good morning", "good afternoon", "good evening", "good night",
            "how are you", "how r u", "whats up", "what's up",
            "thank you", "thanks", "ok", "okay", "bye", "goodbye",
            "who are you", "what is your name", "what's your name"
        )
        if (clean in pureGreetings) return false
        if (isFounderQuery(clean)) return false

        // Skip web search for explicit pure grammar-only requests
        if (clean.startsWith("check grammar") ||
            clean.startsWith("fix grammar") ||
            clean.startsWith("correct this sentence") ||
            clean.startsWith("correct my grammar")
        ) {
            return false
        }

        // Skip web search for pure symbolic arithmetic/calculus expressions unless asking about real-world data
        val isPureMath = isMathQuery(clean) && !isTimeSensitiveQuery(clean) &&
            !clean.startsWith("who ") && !clean.startsWith("where ") &&
            !clean.startsWith("which ") && !clean.startsWith("when ")
        if (isPureMath) return false

        return true
    }

    fun cleanSearchQuery(rawQuery: String): String {
        var clean = rawQuery.trim()
        val fillers = listOf(
            "hey madhav", "ok madhav", "hi madhav", "madhav",
            "please tell me", "can you tell me", "could you tell me",
            "tell me", "please", "search google for", "google search",
            "search on google", "search for", "look up"
        )
        var changed = true
        while (changed) {
            changed = false
            for (f in fillers) {
                if (clean.startsWith(f, ignoreCase = true)) {
                    clean = clean.substring(f.length).trim().trimStart(',', ':', '-', ' ')
                    changed = true
                }
            }
        }
        return clean.ifBlank { rawQuery.trim() }
    }

    suspend fun searchWeb(rawQuery: String): List<WebSearchResult> = withContext(Dispatchers.IO) {
        val searchQuery = cleanSearchQuery(rawQuery)
        if (searchQuery.isBlank()) return@withContext emptyList()

        val collected = withTimeoutOrNull(4500L) {
            coroutineScope {
                val yahooDeferred = async { fetchYahooResults(searchQuery) }
                val googleNewsDeferred = async { fetchGoogleNewsResults(searchQuery) }
                val wikiDeferred = async { fetchWikipediaResults(searchQuery) }
                val ddgInstantDeferred = async { fetchDuckDuckGoInstant(searchQuery) }

                val yahoo = yahooDeferred.await()
                val googleNews = googleNewsDeferred.await()
                val wiki = wikiDeferred.await()
                val ddgInstant = ddgInstantDeferred.await()

                val combined = mutableListOf<WebSearchResult>()
                // Prioritize rich web snippets (Yahoo + DDG instant), then fresh Google News, then Wikipedia
                combined.addAll(ddgInstant)
                combined.addAll(yahoo)
                combined.addAll(googleNews)
                combined.addAll(wiki)

                // Fallback to DuckDuckGo HTML if primary web & news results are sparse
                if (yahoo.isEmpty() && googleNews.size < 2) {
                    combined.addAll(fetchDuckDuckGoHtml(searchQuery))
                }
                combined
            }
        } ?: emptyList()

        // Deduplicate by normalized URL or title
        val seenKeys = HashSet<String>()
        val deduped = mutableListOf<WebSearchResult>()
        for (item in collected) {
            val urlKey = item.url.lowercase(Locale.getDefault()).substringBefore("#").trimEnd('/')
            val titleKey = item.title.lowercase(Locale.getDefault()).take(50)
            if (urlKey.isNotBlank() && seenKeys.add(urlKey) && seenKeys.add(titleKey)) {
                deduped.add(item)
            }
            if (deduped.size >= 10) break
        }
        deduped
    }

    fun formatForPrompt(results: List<WebSearchResult>): String {
        if (results.isEmpty()) return ""
        return buildString {
            append("\nLIVE WEB SEARCH RESULTS (collected in real time from Google News, Web Search & Knowledge Sources):\n")
            results.take(8).forEachIndexed { idx, r ->
                append("${idx + 1}. [${r.sourceName}] ${r.title}")
                if (!r.publishedDate.isNullOrBlank()) {
                    append(" (${r.publishedDate})")
                }
                append("\n")
                if (r.snippet.isNotBlank()) {
                    append("   Summary: ${r.snippet}\n")
                }
                append("   URL: ${r.url}\n")
            }
            append(
                "\nSEARCH GROUNDING INSTRUCTIONS:\n" +
                    "- Synthesize a direct, crystal-clear, instant answer using the LIVE WEB SEARCH RESULTS above.\n" +
                    "- Explicitly mention specific platforms, channels, dates, timings, names, prices, or facts found in the results.\n" +
                    "- If multiple sources agree or give complementary details (e.g. TV channel + OTT streaming app + match timing), include all key details concisely.\n" +
                    "- Do NOT say you don't have internet access or real-time information when search results are provided above.\n"
            )
        }
    }

    fun buildFallbackResponse(query: String, results: List<WebSearchResult>): MadhavResponse? {
        if (results.isEmpty()) return null
        val topWithSnippet = results.firstOrNull { it.snippet.length > 35 } ?: results.first()
        val spoken = buildString {
            append("Here is what I found for you, my friend: ")
            val firstText = topWithSnippet.snippet.ifBlank { topWithSnippet.title }
            append(firstText.take(220))
        }
        val display = buildString {
            append("Here is what I found from live sources for \"${query.trim()}\":\n\n")
            results.take(4).forEachIndexed { i, item ->
                append("${i + 1}. ${item.title}")
                if (!item.publishedDate.isNullOrBlank()) {
                    append(" (${item.publishedDate})")
                }
                append("\n")
                if (item.snippet.isNotBlank()) {
                    append("   ${item.snippet}\n")
                }
                append("   Source: ${item.sourceName}\n\n")
            }
        }.trim()

        return MadhavResponse(
            spokenText = spoken,
            displayText = display,
            grammarTip = null,
            isMath = false,
            sources = results.take(5)
        )
    }

    private fun fetchGoogleNewsResults(query: String): List<WebSearchResult> {
        val out = mutableListOf<WebSearchResult>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://news.google.com/rss/search?q=$encoded&hl=en-IN&gl=IN&ceid=IN:en"
            val xml = httpGet(url, timeoutMs = 3000) ?: return out

            val itemRegex = Regex("""(?s)<item>(.*?)</item>""")
            val titleRegex = Regex("""(?s)<title>(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?</title>""")
            val linkRegex = Regex("""(?s)<link>(.*?)</link>""")
            val pubDateRegex = Regex("""(?s)<pubDate>(.*?)</pubDate>""")
            val sourceRegex = Regex("""(?s)<source[^>]*>(.*?)</source>""")
            val descRegex = Regex("""(?s)<description>(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?</description>""")

            for (m in itemRegex.findAll(xml).take(4)) {
                val block = m.groupValues[1]
                val rawTitle = titleRegex.find(block)?.groupValues?.get(1)?.let { cleanHtmlText(it) }.orEmpty()
                val link = linkRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty()
                val pubDate = pubDateRegex.find(block)?.groupValues?.get(1)?.trim()
                    ?.replace(Regex("""\s*\d{2}:\d{2}:\d{2}\s*GMT"""), "")
                val source = sourceRegex.find(block)?.groupValues?.get(1)?.let { cleanHtmlText(it) }
                    ?.ifBlank { "Google News" } ?: "Google News"
                val desc = descRegex.find(block)?.groupValues?.get(1)?.let { cleanHtmlText(it) }.orEmpty()

                val cleanSnippet = if (desc.isNotBlank() && !desc.equals(rawTitle, ignoreCase = true)) {
                    desc.take(260)
                } else {
                    ""
                }

                if (rawTitle.isNotBlank() && link.isNotBlank()) {
                    out.add(
                        WebSearchResult(
                            title = rawTitle,
                            snippet = cleanSnippet,
                            url = link,
                            sourceName = "Google News · $source",
                            publishedDate = pubDate
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun fetchYahooResults(query: String): List<WebSearchResult> {
        val out = mutableListOf<WebSearchResult>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://search.yahoo.com/search?p=$encoded"
            val html = httpGet(url, timeoutMs = 3200) ?: return out

            val blockRegex = Regex(
                """(?s)<div class="compTitle[^"]*">.*?<a[^>]*href="([^"]*)"[^>]*>(.*?)</a>.*?<div class="compText[^"]*"[^>]*>(.*?)</div>"""
            )
            for (m in blockRegex.findAll(html).take(5)) {
                val rawHref = unescapeHtml(m.groupValues[1])
                val resolvedUrl = resolveYahooUrl(rawHref)
                val rawTitle = cleanHtmlText(m.groupValues[2])
                val snippet = cleanHtmlText(m.groupValues[3])

                if (rawTitle.isNotBlank() && resolvedUrl.startsWith("http")) {
                    val host = extractHost(resolvedUrl)
                    val cleanTitle = rawTitle.replace(Regex("""^https?://[^\s]+\s*›[^\n]*"""), "").trim()
                        .ifBlank { rawTitle }
                    out.add(
                        WebSearchResult(
                            title = cleanTitle.take(140),
                            snippet = snippet.take(320),
                            url = resolvedUrl,
                            sourceName = host.ifBlank { "Web Search" }
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun fetchDuckDuckGoInstant(query: String): List<WebSearchResult> {
        val out = mutableListOf<WebSearchResult>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            val raw = httpGet(url, timeoutMs = 2200) ?: return out
            val json = JSONObject(raw)

            val answer = json.optString("Answer", "").trim()
            val abstractText = json.optString("AbstractText", "").trim()
            val heading = json.optString("Heading", "").trim()
            val abstractUrl = json.optString("AbstractURL", "").trim()
            val abstractSource = json.optString("AbstractSource", "").trim().ifBlank { "DuckDuckGo" }

            if (answer.isNotBlank()) {
                out.add(
                    WebSearchResult(
                        title = heading.ifBlank { query },
                        snippet = answer,
                        url = abstractUrl.ifBlank { "https://duckduckgo.com/?q=$encoded" },
                        sourceName = "Instant Answer"
                    )
                )
            }
            if (abstractText.isNotBlank()) {
                out.add(
                    WebSearchResult(
                        title = heading.ifBlank { query },
                        snippet = abstractText.take(350),
                        url = abstractUrl.ifBlank { "https://duckduckgo.com/?q=$encoded" },
                        sourceName = abstractSource
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun fetchWikipediaResults(query: String): List<WebSearchResult> {
        val out = mutableListOf<WebSearchResult>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url =
                "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=2"
            val raw = httpGet(url, timeoutMs = 2500) ?: return out
            val json = JSONObject(raw)
            val arr = json.optJSONObject("query")?.optJSONArray("search") ?: return out
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                val snippet = cleanHtmlText(obj.optString("snippet", ""))
                if (title.isNotBlank()) {
                    val wikiUrl = "https://en.wikipedia.org/wiki/" + URLEncoder.encode(title.replace(" ", "_"), "UTF-8")
                    out.add(
                        WebSearchResult(
                            title = title,
                            snippet = snippet.take(300),
                            url = wikiUrl,
                            sourceName = "Wikipedia"
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun fetchDuckDuckGoHtml(query: String): List<WebSearchResult> {
        val out = mutableListOf<WebSearchResult>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://html.duckduckgo.com/html/?q=$encoded"
            val html = httpGet(url, timeoutMs = 2500) ?: return out
            val regex = Regex(
                """(?s)class="result__a"[^>]*href="([^"]*)"[^>]*>(.*?)</a>.*?class="result__snippet"[^>]*>(.*?)</(?:a|div|span)>"""
            )
            for (m in regex.findAll(html).take(4)) {
                val rawUrl = unescapeHtml(m.groupValues[1])
                val resolvedUrl = resolveDuckDuckGoUrl(rawUrl)
                val title = cleanHtmlText(m.groupValues[2])
                val snippet = cleanHtmlText(m.groupValues[3])
                if (title.isNotBlank() && resolvedUrl.startsWith("http")) {
                    out.add(
                        WebSearchResult(
                            title = title,
                            snippet = snippet.take(300),
                            url = resolvedUrl,
                            sourceName = extractHost(resolvedUrl).ifBlank { "DuckDuckGo" }
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun httpGet(urlStr: String, timeoutMs: Int): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml,application/json;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en-IN,en;q=0.9")
                setRequestProperty("Accept-Encoding", "gzip, deflate")
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            if (code !in 200..299) return null
            val stream = conn.inputStream ?: return null
            val encoding = conn.contentEncoding
            if ("gzip".equals(encoding, ignoreCase = true)) {
                java.util.zip.GZIPInputStream(stream).bufferedReader(Charsets.UTF_8).readText()
            } else {
                stream.bufferedReader(Charsets.UTF_8).readText()
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveYahooUrl(rawUrl: String): String {
        return try {
            val ruMatch = Regex("""/RU=([^/]+)/""").find(rawUrl)
            if (ruMatch != null) {
                URLDecoder.decode(ruMatch.groupValues[1], "UTF-8")
            } else if (rawUrl.startsWith("http")) {
                rawUrl
            } else {
                ""
            }
        } catch (_: Exception) {
            rawUrl
        }
    }

    private fun resolveDuckDuckGoUrl(rawUrl: String): String {
        return try {
            val uddgMatch = Regex("""[?&]uddg=([^&]+)""").find(rawUrl)
            if (uddgMatch != null) {
                URLDecoder.decode(uddgMatch.groupValues[1], "UTF-8")
            } else if (rawUrl.startsWith("//")) {
                "https:$rawUrl"
            } else {
                rawUrl
            }
        } catch (_: Exception) {
            rawUrl
        }
    }

    private fun extractHost(url: String): String {
        return try {
            URL(url).host.removePrefix("www.")
        } catch (_: Exception) {
            ""
        }
    }

    private fun unescapeHtml(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&#0183;", "·")
            .replace("&#x27;", "'")
            .replace("&#x2F;", "/")
    }

    private fun cleanHtmlText(input: String): String {
        val withoutTags = input.replace(Regex("""<[^>]+>"""), " ")
        return unescapeHtml(withoutTags)
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
