package com.mmstudio.relluma.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.mmstudio.relluma.data.Source
import java.io.File

/** Stores imported/shared media inside the app's private storage. */
object MediaFiles {

    private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp")
    private val VIDEO_EXT = setOf("mp4", "3gp", "mkv", "mov", "webm", "avi")

    fun dir(ctx: Context): File = File(ctx.filesDir, "media").apply { mkdirs() }

    fun sourceOf(name: String): Source {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            in IMAGE_EXT -> Source.IMAGE
            in VIDEO_EXT -> Source.VIDEO
            else -> Source.FILE
        }
    }

    fun mimeOf(file: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
            ?: "application/octet-stream"

    fun uriFor(ctx: Context, file: File): Uri =
        FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)

    fun displayName(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    fun uniqueFile(ctx: Context, name: String): File {
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifBlank { "file" }
        val base = safe.substringBeforeLast('.')
        val ext = safe.substringAfterLast('.', "")
        var f = File(dir(ctx), safe)
        var i = 1
        while (f.exists()) {
            f = File(dir(ctx), if (ext.isEmpty()) "${base}_$i" else "${base}_$i.$ext")
            i++
        }
        return f
    }

    /** Copies a shared/picked file into app storage. Returns null if it can't be read. */
    fun copyUri(ctx: Context, uri: Uri, nameHint: String? = null): File? {
        var name = nameHint ?: displayName(ctx, uri) ?: "shared_${System.currentTimeMillis()}"
        if (!name.contains('.')) {
            val ext = ctx.contentResolver.getType(uri)
                ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            if (ext != null) name = "$name.$ext"
        }
        val out = uniqueFile(ctx, name)
        return try {
            val input = ctx.contentResolver.openInputStream(uri) ?: return null
            input.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            out
        } catch (e: Exception) {
            out.delete()
            null
        }
    }

    fun totalSize(ctx: Context): Long =
        dir(ctx).listFiles()?.sumOf { it.length() } ?: 0L
}
