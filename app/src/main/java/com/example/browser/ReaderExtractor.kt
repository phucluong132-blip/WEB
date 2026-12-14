package com.example.browser

import org.json.JSONObject

object ReaderExtractor {

    /**
     * Lightweight, dependency-free DOM readability extractor.
     * Extracts main article title, byline, and clean text blocks in O(n) DOM traversal.
     */
    const val EXTRACT_ARTICLE_JS: String = """
        (function() {
            try {
                var title = '';
                var h1 = document.querySelector('article h1, main h1, h1');
                if (h1 && h1.innerText) {
                    title = h1.innerText.trim();
                }
                if (!title) {
                    title = document.title || '';
                }

                var byline = '';
                var metaAuthor = document.querySelector('meta[name="author"], meta[property="article:author"]');
                if (metaAuthor && metaAuthor.content) {
                    byline = metaAuthor.content.trim();
                } else {
                    var authorEl = document.querySelector('[rel="author"], .author, .byline');
                    if (authorEl && authorEl.innerText) {
                        byline = authorEl.innerText.trim().slice(0, 80);
                    }
                }

                var container = document.querySelector('article') ||
                                document.querySelector('main') ||
                                document.querySelector('[role="main"]') ||
                                document.body;

                var paragraphs = [];
                if (container) {
                    var nodes = container.querySelectorAll('p, h2, h3, blockquote, li');
                    for (var i = 0; i < nodes.length; i++) {
                        var node = nodes[i];
                        if (node.closest('nav, header, footer, aside, .ad, .ads, [class*="comment"], [id*="comment"], script, style')) {
                            continue;
                        }
                        var text = (node.innerText || '').replace(/\s+/g, ' ').trim();
                        if (text.length >= 25 && paragraphs.indexOf(text) === -1) {
                            var tag = node.tagName.toLowerCase();
                            if (tag === 'h2' || tag === 'h3') {
                                paragraphs.push('## ' + text);
                            } else if (tag === 'blockquote') {
                                paragraphs.push('> ' + text);
                            } else {
                                paragraphs.push(text);
                            }
                        }
                    }
                }

                if (paragraphs.length === 0 && document.body && document.body.innerText) {
                    var fallbackLines = document.body.innerText.split('\n');
                    for (var j = 0; j < fallbackLines.length; j++) {
                        var line = fallbackLines[j].trim();
                        if (line.length >= 40) {
                            paragraphs.push(line);
                        }
                        if (paragraphs.length >= 40) break;
                    }
                }

                return JSON.stringify({
                    title: title,
                    byline: byline,
                    url: window.location.href,
                    paragraphs: paragraphs.slice(0, 120)
                });
            } catch (e) {
                return JSON.stringify({ title: document.title || '', byline: '', url: window.location.href, paragraphs: [] });
            }
        })();
    """

    fun parseExtractedJson(rawEvalResult: String?): ReaderArticle? {
        if (rawEvalResult.isNullOrBlank() || rawEvalResult == "null") return null
        return runCatching {
            // WebView.evaluateJavascript wraps returned string in JSON quotes
            val unwrapped = if (rawEvalResult.startsWith("\"") && rawEvalResult.endsWith("\"")) {
                org.json.JSONTokener(rawEvalResult).nextValue() as? String ?: rawEvalResult
            } else {
                rawEvalResult
            }
            val json = JSONObject(unwrapped)
            val title = json.optString("title").trim()
            val byline = json.optString("byline").trim()
            val url = json.optString("url").trim()
            val array = json.optJSONArray("paragraphs")
            val paragraphs = mutableListOf<String>()
            if (array != null) {
                for (i in 0 until array.length()) {
                    val item = array.optString(i).trim()
                    if (item.isNotEmpty()) paragraphs.add(item)
                }
            }
            val words = paragraphs.sumOf { it.split(Regex("\\s+")).size }
            ReaderArticle(
                title = title.ifBlank { "Chế độ Đọc sách" },
                byline = byline,
                url = url,
                paragraphs = paragraphs,
                wordCount = words
            )
        }.getOrNull()
    }
}
