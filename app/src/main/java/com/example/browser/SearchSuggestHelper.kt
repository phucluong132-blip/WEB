package com.example.browser

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object SearchSuggestHelper {

    suspend fun fetchSuggestions(
        query: String,
        searchEngine: SearchEngine
    ): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2 || !UrlUtils.isLikelyQuery(trimmed)) {
            return@withContext emptyList()
        }
        val encoded = runCatching { URLEncoder.encode(trimmed, "UTF-8") }.getOrNull() ?: return@withContext emptyList()
        val endpoint = when (searchEngine) {
            SearchEngine.GOOGLE -> "https://suggestqueries.google.com/complete/search?client=firefox&hl=vi&q=$encoded"
            SearchEngine.DUCKDUCKGO -> "https://duckduckgo.com/ac/?q=$encoded&type=list"
            SearchEngine.BING -> "https://api.bing.com/osjson.aspx?query=$encoded"
        }

        runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 1500
                readTimeout = 1500
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    parseOpenSearchSuggestJson(body, trimmed)
                } else {
                    emptyList()
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyList())
    }

    fun parseOpenSearchSuggestJson(rawJson: String, originalQuery: String = ""): List<String> {
        val trimmed = rawJson.trim().removePrefix("\uFEFF")
        if (!trimmed.startsWith("[")) return emptyList()
        return runCatching {
            val root = JSONArray(trimmed)
            val listArray = root.optJSONArray(1) ?: return@runCatching emptyList()
            val results = ArrayList<String>(6)
            for (i in 0 until listArray.length()) {
                val item = listArray.optString(i).trim()
                if (item.isNotBlank() && !item.equals(originalQuery.trim(), ignoreCase = true)) {
                    results.add(item)
                }
                if (results.size >= 6) break
            }
            results
        }.getOrDefault(emptyList())
    }
}
