package com.mmstudio.relluma.share

import com.mmstudio.relluma.i18n.tr

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.util.MediaFiles
import java.io.File

object ShareUtil {

    fun shareText(item: Item): String = buildString {
        if (item.source == com.mmstudio.relluma.data.Source.NOTE && item.url == null) {
            append(item.note ?: item.rawText ?: item.displayTitle)
            return@buildString
        }
        append(item.displayTitle)
        item.url?.let { if (it != item.displayTitle) append("\n").append(it) }
        item.summary?.let { append("\n").append(it) }
    }

    /** Opens the Android share sheet for one or more items (links as text, files attached). */
    fun share(ctx: Context, items: List<Item>) {
        if (items.isEmpty()) return
        val text = items.joinToString("\n\n") { shareText(it) }
        val files = items.mapNotNull { i -> i.localPath?.let { File(it) }?.takeIf { it.exists() } }
        val uris = ArrayList<Uri>(files.map { MediaFiles.uriFor(ctx, it) })

        val intent = when {
            uris.isEmpty() -> Intent(Intent.ACTION_SEND).setType("text/plain")
            uris.size == 1 -> Intent(Intent.ACTION_SEND)
                .setType(MediaFiles.mimeOf(files[0]))
                .putExtra(Intent.EXTRA_STREAM, uris[0])
            else -> Intent(Intent.ACTION_SEND_MULTIPLE)
                .setType("*/*")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        intent.putExtra(Intent.EXTRA_TEXT, text)
        if (uris.isNotEmpty()) {
            val clip = ClipData.newRawUri("", uris[0])
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            intent.clipData = clip
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, if (items.size == 1) tr("Share") else tr("Share {0} items", items.size))
        if (ctx !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(chooser)
    }

    /** Opens the link in its app (Instagram, YouTube…) or the file in a viewer. */
    fun open(ctx: Context, item: Item) {
        try {
            val url = item.url
            val path = item.localPath
            when {
                url != null -> ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                path != null -> {
                    val f = File(path)
                    val i = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(MediaFiles.uriFor(ctx, f), MediaFiles.mimeOf(f))
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(i)
                }
            }
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, tr("No app can open this"), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(ctx, tr("Couldn't open: {0}", e.message), Toast.LENGTH_SHORT).show()
        }
    }
}
