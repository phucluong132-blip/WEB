package com.example.browser

import org.json.JSONArray
import org.json.JSONObject

sealed interface ReaderBlock {
    data class Paragraph(val text: String) : ReaderBlock
    data class ImageItem(val url: String, val caption: String = "") : ReaderBlock
}

data class ReaderArticle(
    val title: String,
    val byline: String,
    val url: String,
    val blocks: List<ReaderBlock>
)

object ReaderExtractor {

    const val EXTRACTION_JS: String = """
        (function() {
            try {
                var root = document.querySelector('article, main, [role="main"], .post-content, .article-content, .entry-content') || document.body;
                var titleEl = document.querySelector('h1') || document.querySelector('title');
                var title = titleEl ? (titleEl.innerText || titleEl.textContent || '').trim() : (document.title || '');
                var authorEl = document.querySelector('[rel="author"], .author, .byline, meta[name="author"]');
                var byline = authorEl ? (authorEl.getAttribute('content') || authorEl.innerText || '').trim() : '';
                var seenText = {};
                var seenImg = {};
                var blocks = [];
                var nodes = root.querySelectorAll('h1, h2, h3, p, li, blockquote, img');
                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el.closest('nav, header, footer, aside, .ads, .adsbygoogle, .cookie-banner')) continue;
                    var tag = el.tagName.toLowerCase();
                    if (tag === 'img') {
                        var src = el.currentSrc || el.getAttribute('src') || el.getAttribute('data-src') || '';
                        if (!src || src.indexOf('http') !== 0) continue;
                        var w = el.naturalWidth || parseInt(el.getAttribute('width') || '0', 10);
                        var h = el.naturalHeight || parseInt(el.getAttribute('height') || '0', 10);
                        if ((w > 0 && w < 90) || (h > 0 && h < 70)) continue;
                        if (seenImg[src]) continue;
                        seenImg[src] = true;
                        var alt = (el.getAttribute('alt') || '').trim();
                        blocks.push({ type: 'img', url: src, caption: alt });
                    } else {
                        var txt = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
                        if (!txt || txt.length < 24) continue;
                        if (txt === title) continue;
                        if (seenText[txt]) continue;
                        seenText[txt] = true;
                        var prefix = (tag === 'h2' || tag === 'h3') ? '## ' : '';
                        blocks.push({ type: 'text', text: prefix + txt });
                    }
                    if (blocks.length >= 160) break;
                }
                return JSON.stringify({
                    title: title,
                    byline: byline,
                    url: location.href,
                    blocks: blocks
                });
            } catch (e) {
                return JSON.stringify({ title: document.title || '', byline: '', url: location.href, blocks: [] });
            }
        })();
    """

    fun parseExtractedJson(rawEvalResult: String?): ReaderArticle? {
        if (rawEvalResult.isNullOrBlank() || rawEvalResult == "null") return null
        val unquoted = unquoteJsResult(rawEvalResult)
        return runCatching {
            val json = JSONObject(unquoted)
            val title = json.optString("title").trim().ifBlank { "Bài viết" }
            val byline = json.optString("byline").trim()
            val url = json.optString("url").trim()
            val blocksJson = json.optJSONArray("blocks") ?: JSONArray()
            val blocks = ArrayList<ReaderBlock>(blocksJson.length())
            for (i in 0 until blocksJson.length()) {
                val obj = blocksJson.optJSONObject(i) ?: continue
                when (obj.optString("type")) {
                    "img" -> {
                        val imgUrl = obj.optString("url").trim()
                        if (imgUrl.startsWith("http://", true) || imgUrl.startsWith("https://", true)) {
                            blocks.add(ReaderBlock.ImageItem(url = imgUrl, caption = obj.optString("caption").trim()))
                        }
                    }
                    else -> {
                        val text = obj.optString("text").trim()
                        if (text.isNotBlank()) {
                            blocks.add(ReaderBlock.Paragraph(text))
                        }
                    }
                }
            }
            if (blocks.isEmpty()) {
                val fallbackParagraphs = json.optJSONArray("paragraphs")
                if (fallbackParagraphs != null) {
                    for (i in 0 until fallbackParagraphs.length()) {
                        val p = fallbackParagraphs.optString(i).trim()
                        if (p.isNotBlank()) blocks.add(ReaderBlock.Paragraph(p))
                    }
                }
            }
            ReaderArticle(title = title, byline = byline, url = url, blocks = blocks)
        }.getOrNull()
    }

    private fun unquoteJsResult(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2) {
            return runCatching { JSONArray("[$trimmed]").getString(0) }.getOrDefault(trimmed)
        }
        return trimmed
    }
}
