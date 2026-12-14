package com.mmstudio.relluma.data

import com.mmstudio.relluma.i18n.tr
import com.mmstudio.relluma.util.UrlUtils
import java.io.File

enum class Source(private val en: String) {
    INSTAGRAM("Instagram"),
    YOUTUBE("YouTube"),
    FACEBOOK("Facebook"),
    TIKTOK("TikTok"),
    X("X"),
    LINKEDIN("LinkedIn"),
    WEB("Website"),
    IMAGE("Image"),
    VIDEO("Video"),
    FILE("File"),
    NOTE("Note");

    val label: String get() = tr(en)
}

enum class Status(private val en: String) {
    NONE("No status"),
    WATCH_LATER("Watch later"),
    WATCHED("Watched"),
    DONE("Done");

    val label: String get() = tr(en)
}

/** One saved thing: a link, a media file or a text note. */
data class Item(
    val id: Long = 0,
    val url: String? = null,
    val normUrl: String? = null,
    val title: String? = null,
    val description: String? = null,
    val thumbnail: String? = null,
    val localPath: String? = null,
    val source: Source = Source.NOTE,
    /** The user's own summary / note. */
    val note: String? = null,
    val tags: List<String> = emptyList(),
    val status: Status = Status.NONE,
    /** When it was shared or saved (the WhatsApp message time for imports). */
    val savedAt: Long,
    val addedAt: Long = System.currentTimeMillis(),
    val reminderAt: Long? = null,
    val previewState: Int = PREVIEW_PENDING,
    val origin: String = ORIGIN_IMPORT,
    /** The original message text. */
    val rawText: String? = null,
    /** True once the user typed their own title; previews never replace it. */
    val titleByUser: Boolean = false,
    /** Shown at the top of Home. */
    val pinned: Boolean = false,
    val favorite: Boolean = false,
) {
    val displayTitle: String
        get() {
            title?.trim()?.takeIf { it.isNotEmpty() && (titleByUser || !isJunkTitle(it)) }?.let { return it }
            if (source == Source.NOTE) {
                (note ?: rawText)?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }
                    ?.let { return it.take(140) }
            }
            url?.let { return UrlUtils.pretty(it) }
            localPath?.let { return File(it).name }
            return tr("Untitled")
        }

    /** The summary shown under the title: the user's note, otherwise the page caption. */
    val summary: String?
        get() {
            val n = note?.trim()?.takeIf { it.isNotEmpty() && it != displayTitle }
            return n ?: description?.trim()?.takeIf { it.isNotEmpty() && it != displayTitle }
        }

    val isLocalImage: Boolean get() = localPath != null && source == Source.IMAGE

    companion object {
        const val PREVIEW_PENDING = 0
        const val PREVIEW_DONE = 1
        const val PREVIEW_FAILED = 2

        const val ORIGIN_IMPORT = "import"
        const val ORIGIN_SHARE = "share"
        const val ORIGIN_MANUAL = "manual"
        const val ORIGIN_NOTIFICATION = "notification"

        /** Titles that come from error or login pages, never real content. */
        val JUNK_TITLES = setOf(
            "webpage not available", "web page not available", "this page isn't available", "sorry, this page isn't available", "this site can't be reached", "this page isn't working", "something went wrong", "page not found", "error", "instagram", "login • instagram", "log in • instagram", "facebook", "log in to facebook", "log into facebook", "youtube", "tiktok - make your day", "x", "twitter", "linkedin", "access denied", "just a moment...", "403 forbidden", "404 not found",
        )

        fun isJunkTitle(t: String?): Boolean = t == null || t.trim().lowercase() in JUNK_TITLES

        fun cleanTag(raw: String): String =
            raw.replace(',', ' ').replace(Regex("\\s+"), " ").trim().removePrefix("#").take(40)
    }
}
