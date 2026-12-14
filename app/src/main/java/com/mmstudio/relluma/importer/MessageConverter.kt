package com.mmstudio.relluma.importer

import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.Source
import com.mmstudio.relluma.util.MediaFiles
import com.mmstudio.relluma.util.UrlUtils
import java.io.File

/** Turns one message (text + optional attachments) into saved items. */
object MessageConverter {

    private val ATTACH_ANDROID = Regex("""(?m)^\s*(.+?\.[A-Za-z0-9]{2,5})\s*\(file attached\)""")
    private val ATTACH_IOS = Regex("""<attached:\s*([^>]+?)\s*>""")
    private val OMITTED = Regex("""<media omitted>|<attached:[^>]*omitted>""", RegexOption.IGNORE_CASE)
    private val EDITED = Regex("""<this message was edited>""", RegexOption.IGNORE_CASE)
    private val JUNK = setOf(
        "this message was deleted", "you deleted this message", "null", "waiting for this message",
    )

    class Result(val items: List<Item>, val missingMedia: Int)

    fun attachmentNames(text: String): List<String> =
        ATTACH_ANDROID.findAll(text).map { it.groupValues[1].trim() }.toList() +
            ATTACH_IOS.findAll(text).map { it.groupValues[1].trim() }.toList()

    fun convert(
        text: String,
        time: Long,
        origin: String,
        media: Map<String, File> = emptyMap(),
        title: String? = null,
        extraNote: String? = null,
    ): Result {
        var missing = 0
        var body = EDITED.replace(text, "")
        if (OMITTED.containsMatchIn(body)) {
            missing++
            body = OMITTED.replace(body, "")
        }
        val names = attachmentNames(body)
        body = ATTACH_IOS.replace(ATTACH_ANDROID.replace(body, ""), "")
        val urls = UrlUtils.extract(body)
        var leftover = UrlUtils.stripUrls(body).lines().map { it.trim() }.filter { it.isNotEmpty() }
            .joinToString("\n").trim()
        if (leftover.lowercase() in JUNK) leftover = ""
        val note = listOfNotNull(leftover.ifBlank { null }, extraNote).joinToString("\n").ifBlank { null }

        val now = System.currentTimeMillis()
        val out = ArrayList<Item>()
        for (name in names) {
            val f = media[name]
            if (f == null) {
                missing++
                continue
            }
            out += Item(
                localPath = f.absolutePath,
                source = MediaFiles.sourceOf(name),
                note = note,
                savedAt = time,
                addedAt = now,
                previewState = Item.PREVIEW_DONE,
                origin = origin,
                rawText = text,
            )
        }
        for (u in urls) {
            out += Item(
                url = u,
                normUrl = UrlUtils.normalize(u),
                source = UrlUtils.sourceOf(u),
                title = if (urls.size == 1) title else null,
                note = note,
                savedAt = time,
                addedAt = now,
                previewState = Item.PREVIEW_PENDING,
                origin = origin,
                rawText = text,
            )
        }
        if (urls.isEmpty() && names.isEmpty() && leftover.isNotBlank()) {
            out += Item(
                source = Source.NOTE,
                title = title,
                note = note,
                savedAt = time,
                addedAt = now,
                previewState = Item.PREVIEW_DONE,
                origin = origin,
                rawText = text,
            )
        }
        return Result(out, missing)
    }
}
