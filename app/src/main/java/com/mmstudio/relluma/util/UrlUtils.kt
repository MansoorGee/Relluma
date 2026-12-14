package com.mmstudio.relluma.util

import android.net.Uri
import com.mmstudio.relluma.data.Source

object UrlUtils {

    private val URL_REGEX = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"'`]+""")

    private val TRACKING_PARAMS = setOf(
        "igsh", "igshid", "si", "fbclid", "gclid", "mibextid", "rdid", "feature",
        "ref", "ref_src", "ref_url", "sfnsn", "wtsid", "xmt", "_rdc", "_rdr", "share_id",
    )

    /** All links in a piece of text, cleaned of trailing punctuation. */
    fun extract(text: String): List<String> =
        URL_REGEX.findAll(text).map { clean(it.value) }.filter { it.length > 10 }.distinct().toList()

    fun stripUrls(text: String): String = URL_REGEX.replace(text, " ")

    private fun clean(raw: String): String {
        var u = raw
        while (u.isNotEmpty() && u.last() in ".,;:!?*_'\"]}>") u = u.dropLast(1)
        if (u.endsWith(")") && !u.contains("(")) u = u.dropLast(1)
        if (u.startsWith("www.", ignoreCase = true)) u = "https://$u"
        return u
    }

    fun host(url: String): String {
        val h = (runCatching { Uri.parse(url).host }.getOrNull() ?: "").lowercase()
        return listOf("www.", "m.", "mobile.", "web.").fold(h) { acc, p -> acc.removePrefix(p) }
    }

    fun sourceOf(url: String): Source {
        val h = host(url)
        return when {
            h.endsWith("instagram.com") || h == "instagr.am" -> Source.INSTAGRAM
            h.endsWith("youtube.com") || h == "youtu.be" -> Source.YOUTUBE
            h.endsWith("facebook.com") || h == "fb.watch" || h == "fb.com" || h == "fb.me" -> Source.FACEBOOK
            h.endsWith("tiktok.com") -> Source.TIKTOK
            h == "x.com" || h.endsWith("twitter.com") || h == "t.co" -> Source.X
            h.endsWith("linkedin.com") || h == "lnkd.in" -> Source.LINKEDIN
            else -> Source.WEB
        }
    }

    private val YT_ID = Regex("[A-Za-z0-9_-]{6,20}")

    fun youtubeId(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val h = host(url)
        val id = try {
            when {
                h == "youtu.be" -> uri.pathSegments.firstOrNull()
                h.endsWith("youtube.com") -> {
                    val seg = uri.pathSegments
                    val v = uri.getQueryParameter("v")
                    when {
                        v != null -> v
                        seg.size >= 2 && seg[0] in setOf("shorts", "embed", "live", "v") -> seg[1]
                        else -> null
                    }
                }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
        return id?.takeIf { YT_ID.matches(it) }
    }

    /**
     * A canonical form used to spot the same link saved twice:
     * no scheme, no www/m., no tracking parameters, no trailing slash.
     */
    fun normalize(url: String): String {
        youtubeId(url)?.let { return "youtube.com/watch?v=$it" }
        return try {
            val uri = Uri.parse(url)
            val h = host(url)
            val path = (uri.encodedPath ?: "").trimEnd('/')
            val dropAllQuery = h == "x.com" || h.endsWith("twitter.com") ||
                h.endsWith("instagram.com") || h.endsWith("tiktok.com")
            val query = if (dropAllQuery) emptyList() else
                uri.queryParameterNames
                    .filter { n -> !n.startsWith("utm_") && n.lowercase() !in TRACKING_PARAMS }
                    .sorted()
                    .map { n -> "$n=${uri.getQueryParameter(n) ?: ""}" }
            val hostN = if (h == "twitter.com") "x.com" else h
            buildString {
                append(hostN)
                append(path)
                if (query.isNotEmpty()) append("?").append(query.joinToString("&"))
            }
        } catch (e: Exception) {
            url.lowercase()
        }
    }

    /** Short readable form, e.g. instagram.com/reel/ABC123 */
    fun pretty(url: String): String {
        val h = host(url)
        val path = runCatching { Uri.parse(url).path }.getOrNull().orEmpty().trimEnd('/')
        val s = if (h.isEmpty()) url else h + path
        return if (s.length > 70) s.take(67) + "…" else s
    }
}
