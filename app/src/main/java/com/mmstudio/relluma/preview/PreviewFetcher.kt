package com.mmstudio.relluma.preview

import android.content.Context
import android.text.Html
import com.mmstudio.relluma.data.Source
import com.mmstudio.relluma.util.UrlUtils
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset

/** Reads a page's title, caption and thumbnail (Open Graph tags). */
object PreviewFetcher {

    data class Preview(val title: String?, val description: String?, val image: String?)

    const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val UA = BROWSER_UA

    /** Sites that hide previews from simple requests; these also get the hidden-browser fallback. */
    private val HARD_SOURCES = setOf(Source.INSTAGRAM, Source.FACEBOOK, Source.TIKTOK, Source.X, Source.LINKEDIN)

    private val META = Regex("""<meta\s[^>]*>""", RegexOption.IGNORE_CASE)
    private val ATTR = Regex("""([a-zA-Z:_-]+)\s*=\s*("([^"]*)"|'([^']*)')""")
    private val TITLE = Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
    private val CHARSET = Regex("""charset=([\w-]+)""", RegexOption.IGNORE_CASE)

    /** Titles that are really login walls, not the content. */
    private val GENERIC = com.mmstudio.relluma.data.Item.JUNK_TITLES

    /**
     * Best-effort preview:
     *  1. YouTube → oEmbed + thumbnail
     *  2. Instagram post/reel → public embed page (no login needed)
     *  3. Open Graph tags from the page
     *  4. For Instagram/Facebook/TikTok/X/LinkedIn, or when 3 found no image:
     *     an invisible built-in browser reads the page after its scripts run
     */
    suspend fun fetch(ctx: Context, url: String): Preview? {
        UrlUtils.youtubeId(url)?.let { return youtube(it) }
        val source = UrlUtils.sourceOf(url)

        if (source == Source.INSTAGRAM) {
            instagramCode(url)?.let { code ->
                val embed = "https://www.instagram.com/p/$code/embed/captioned/"
                runCatching { instagramEmbed(embed) }.getOrNull()?.let { return it }
                WebPreview.extract(ctx, embed)?.toPreview()?.takeIf { it.image != null }?.let { return it }
            }
        }

        val http = runCatching { openGraph(url) }.getOrNull()
        if (http?.image != null) return http

        if (source in HARD_SOURCES || http == null) {
            val web = WebPreview.extract(ctx, url)?.toPreview()
            if (web != null) {
                return Preview(
                    title = http?.title ?: web.title,
                    description = http?.description ?: web.description,
                    image = web.image,
                )
            }
        }
        return http
    }

    private fun WebPreview.Result.toPreview(): Preview? {
        val t = title?.trim()?.takeIf { it.isNotEmpty() && it.lowercase() !in GENERIC }
        val d = description?.trim()?.takeIf { it.isNotEmpty() && it != t }
        val img = image?.takeIf { it.startsWith("http") }
        if (t == null && d == null && img == null) return null
        return Preview(t?.take(300), d?.take(1000), img)
    }

    /** The post code from instagram.com/p/CODE, /reel/CODE, /reels/CODE, /tv/CODE or /user/p/CODE. */
    fun instagramCode(url: String): String? {
        val seg = runCatching { android.net.Uri.parse(url).pathSegments }.getOrNull() ?: return null
        val i = seg.indexOfFirst { it in setOf("p", "reel", "reels", "tv") }
        return seg.getOrNull(i + 1)?.takeIf { i >= 0 && it.matches(Regex("[A-Za-z0-9_-]{5,40}")) }
    }

    private val IG_IMG_1 = Regex("""<img[^>]*class="[^"]*EmbeddedMediaImage[^"]*"[^>]*\ssrc="([^"]+)"""")
    private val IG_IMG_2 = Regex("""<img[^>]*\ssrc="([^"]+)"[^>]*class="[^"]*EmbeddedMediaImage""")
    private val IG_JSON_IMG = Regex(""""(?:display_url|thumbnail_src)"\s*:\s*"([^"]+)"""")
    private val IG_CAPTION = Regex("""<div class="Caption">([\s\S]*?)<div class="CaptionComments""")
    private val IG_CAPTION_USER = Regex("""<a[^>]*class="CaptionUsername"[\s\S]*?</a>""")
    private val IG_USER = Regex("""class="UsernameText">([^<]+)<""")

    /** Reads Instagram's public embed page (works without logging in). */
    private fun instagramEmbed(embedUrl: String): Preview? {
        val (html, _) = download(embedUrl) ?: return null
        val img = (IG_IMG_1.find(html) ?: IG_IMG_2.find(html))?.groupValues?.get(1)?.let { decode(it) }
            ?: IG_JSON_IMG.find(html)?.groupValues?.get(1)
                ?.replace("\\/", "/")?.replace("\\u0026", "&")
        val user = IG_USER.find(html)?.groupValues?.get(1)?.trim()
        val caption = IG_CAPTION.find(html)?.groupValues?.get(1)
            ?.let { IG_CAPTION_USER.replace(it, "") }
            ?.replace(Regex("(?i)<br\\s*/?>"), "\n")
            ?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString().trim() }
            ?.takeIf { it.isNotEmpty() }
        if (img == null) return null
        val title = caption?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }?.take(140)
            ?: user?.let { "@$it" }
        val desc = listOfNotNull(user?.let { "@$it" }, caption).joinToString(" · ").ifBlank { null }
        return Preview(title, desc?.take(1000), img)
    }

    private fun openGraph(url: String): Preview? {
        val (html, finalUrl) = download(url) ?: return null

        val metas = HashMap<String, String>()
        META.findAll(html).forEach { m ->
            val attrs = HashMap<String, String>()
            ATTR.findAll(m.value).forEach { a ->
                attrs[a.groupValues[1].lowercase()] = a.groupValues[3].ifEmpty { a.groupValues[4] }
            }
            val key = (attrs["property"] ?: attrs["name"] ?: attrs["itemprop"])?.lowercase() ?: return@forEach
            val content = attrs["content"] ?: return@forEach
            if (content.isNotBlank() && key !in metas) metas[key] = decode(content)
        }

        val title = (metas["og:title"] ?: metas["twitter:title"] ?: TITLE.find(html)?.groupValues?.get(1)?.let { decode(it) })
            ?.trim()?.takeIf { it.isNotEmpty() && it.lowercase() !in GENERIC }
        val desc = (metas["og:description"] ?: metas["twitter:description"] ?: metas["description"])
            ?.trim()?.takeIf { it.isNotEmpty() && it != title }
        val image = (metas["og:image"] ?: metas["og:image:url"] ?: metas["twitter:image"] ?: metas["twitter:image:src"])
            ?.let { resolve(finalUrl, it) }

        if (title == null && image == null && desc == null) return null
        return Preview(title?.take(300), desc?.take(1000), image)
    }

    private fun youtube(id: String): Preview {
        val thumb = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        val watch = URLEncoder.encode("https://www.youtube.com/watch?v=$id", "UTF-8")
        val json = runCatching { download("https://www.youtube.com/oembed?format=json&url=$watch")?.first }.getOrNull()
        val obj = json?.let { runCatching { JSONObject(it) }.getOrNull() }
        val title = obj?.optString("title")?.takeIf { it.isNotBlank() }
        val author = obj?.optString("author_name")?.takeIf { it.isNotBlank() }
        return Preview(title, author?.let { "by $it" }, thumb)
    }

    private fun decode(s: String): String =
        Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString().replace(Regex("\\s+"), " ").trim()

    private fun resolve(base: String, img: String): String? =
        runCatching { URL(URL(base), img.trim()).toString() }.getOrNull()

    /** Returns (body, final URL) after following up to 6 redirects, or null. */
    private fun download(start: String, maxBytes: Int = 700_000): Pair<String, String>? {
        var current = if (start.startsWith("http://")) "https://" + start.removePrefix("http://") else start
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: return null
                    var next = URL(URL(current), loc).toString()
                    if (next.startsWith("http://")) next = "https://" + next.removePrefix("http://")
                    current = next
                    return@repeat
                }
                if (code !in 200..299) return null
                val cs = conn.contentType?.let { CHARSET.find(it)?.groupValues?.get(1) } ?: "UTF-8"
                val bytes = conn.inputStream.use { readLimited(it, maxBytes) }
                val charset = runCatching { Charset.forName(cs) }.getOrDefault(Charsets.UTF_8)
                return String(bytes, charset) to current
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    private fun readLimited(input: InputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (out.size() < max) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
