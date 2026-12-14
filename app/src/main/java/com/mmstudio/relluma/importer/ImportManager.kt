package com.mmstudio.relluma.importer

import com.mmstudio.relluma.i18n.tr

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.RellumaDb
import com.mmstudio.relluma.util.MediaFiles
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Imports a WhatsApp export. Accepts any mix of:
 *  - the chat .txt file
 *  - a .zip (export "with media" saved to Files)
 *  - individual media files shared alongside the .txt
 * Items already in the database are skipped, so the same chat can be re-imported safely.
 */
class ImportManager(private val ctx: Context, private val db: RellumaDb) {

    data class Result(val messages: Int, val added: Int, val duplicates: Int, val missingMedia: Int) {
        fun summary(): String = buildString {
            append(if (added == 1) tr("Imported 1 new item") else tr("Imported {0} new items", added))
            append(tr(" from {0} messages", messages))
            if (duplicates > 0) append(tr(" · {0} already saved", duplicates))
            if (missingMedia > 0) append(tr(" · {0} media not in export", missingMedia))
        }
    }

    private class Src(val uri: Uri, val name: String, val isZip: Boolean)

    fun import(uris: List<Uri>): Result {
        val cr = ctx.contentResolver
        val srcs = uris.map { u ->
            val n = MediaFiles.displayName(ctx, u) ?: "file"
            Src(u, n, isZip(cr, u))
        }

        // 1. Find the chat text.
        var chat: String? = null
        for (s in srcs) if (s.isZip) {
            chat = readZipChat(cr, s.uri)
            if (chat != null) break
        }
        if (chat == null) {
            val txt = srcs.firstOrNull { !it.isZip && it.name.endsWith(".txt", ignoreCase = true) }
                ?: srcs.singleOrNull()?.takeIf { !it.isZip }
            chat = txt?.let { s -> cr.openInputStream(s.uri)?.use { String(it.readBytes(), Charsets.UTF_8) } }
        }
        if (chat == null) throw IllegalArgumentException(tr("No WhatsApp chat text found. Pick the .txt or .zip from Export chat."))

        val messages = WhatsAppParser.parse(chat.removePrefix("﻿"))
        if (messages.isEmpty()) throw IllegalArgumentException(tr("This file doesn't look like a WhatsApp chat export."))

        // 2. Copy only the media files the chat actually refers to.
        val wanted = messages.flatMap { MessageConverter.attachmentNames(it.text) }.toSet()
        val media = HashMap<String, File>()
        if (wanted.isNotEmpty()) {
            for (s in srcs) {
                if (s.isZip) copyZipMedia(cr, s.uri, wanted, media)
                else if (s.name in wanted && s.name !in media) {
                    MediaFiles.copyUri(ctx, s.uri, s.name)?.let { media[s.name] = it }
                }
            }
        }

        // 3. Convert and de-duplicate.
        val seen = HashSet<String>()
        val newItems = ArrayList<Item>()
        var dups = 0
        var missing = 0
        for (m in messages) {
            val r = MessageConverter.convert(m.text, m.time, Item.ORIGIN_IMPORT, media)
            missing += r.missingMedia
            for (item in r.items) {
                val key = if (item.normUrl != null) "u|${item.normUrl}|${item.savedAt}"
                else "t|${item.localPath?.let { File(it).name } ?: ""}|${item.rawText}|${item.savedAt}"
                val inDb = db.existsNear(item.normUrl, if (item.normUrl == null) item.rawText else null, item.savedAt)
                if (!seen.add(key) || inDb) {
                    dups++
                    continue
                }
                newItems += item
            }
        }
        val added = db.insertAll(newItems)

        // Remove media copies that ended up unused (duplicates).
        val used = newItems.mapNotNull { it.localPath }.toSet()
        media.values.filter { it.absolutePath !in used }.forEach { it.delete() }

        return Result(messages.size, added, dups, missing)
    }

    private fun isZip(cr: ContentResolver, uri: Uri): Boolean = runCatching {
        cr.openInputStream(uri)?.use { s ->
            val b = ByteArray(2)
            s.read(b) == 2 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()
        } ?: false
    }.getOrDefault(false)

    private fun readZipChat(cr: ContentResolver, uri: Uri): String? {
        val input = cr.openInputStream(uri) ?: return null
        ZipInputStream(input).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                if (!e.isDirectory && e.name.endsWith(".txt", ignoreCase = true)) {
                    return String(zis.readBytes(), Charsets.UTF_8)
                }
                e = zis.nextEntry
            }
        }
        return null
    }

    private fun copyZipMedia(cr: ContentResolver, uri: Uri, wanted: Set<String>, media: MutableMap<String, File>) {
        val input = cr.openInputStream(uri) ?: return
        ZipInputStream(input).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                val base = e.name.substringAfterLast('/')
                if (!e.isDirectory && base in wanted && base !in media) {
                    val f = MediaFiles.uniqueFile(ctx, base)
                    f.outputStream().use { zis.copyTo(it) }
                    media[base] = f
                }
                e = zis.nextEntry
            }
        }
    }
}
