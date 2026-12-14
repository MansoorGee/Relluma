package com.mmstudio.relluma.preview

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Saves thumbnails on the phone. Instagram and Facebook image links expire
 * after a few days, so we keep our own copy.
 */
object ThumbCache {

    private const val MAX_BYTES = 4 * 1024 * 1024

    fun dir(ctx: Context): File = File(ctx.filesDir, "thumbs").apply { mkdirs() }

    fun isLocal(path: String?): Boolean = path != null && path.startsWith("/")

    /** Downloads [imageUrl] and returns the local file path, or null on failure. */
    fun save(ctx: Context, id: Long, imageUrl: String): String? {
        var current = imageUrl
        repeat(4) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", PreviewFetcher.BROWSER_UA)
                setRequestProperty("Accept", "image/avif,image/webp,image/*,*/*;q=0.8")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    current = URL(URL(current), conn.getHeaderField("Location") ?: return null).toString()
                    return@repeat
                }
                if (code !in 200..299) return null
                val type = conn.contentType.orEmpty()
                if (type.isNotEmpty() && !type.startsWith("image")) return null
                val out = File(dir(ctx), "$id.img")
                var total = 0
                conn.inputStream.use { input ->
                    out.outputStream().use { o ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_BYTES) {
                                o.close()
                                out.delete()
                                return null
                            }
                            o.write(buf, 0, n)
                        }
                    }
                }
                return if (total > 0) out.absolutePath else null
            } catch (e: Exception) {
                return null
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    fun delete(path: String?) {
        if (isLocal(path)) File(path!!).delete()
    }
}
