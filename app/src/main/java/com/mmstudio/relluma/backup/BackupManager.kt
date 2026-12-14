package com.mmstudio.relluma.backup

import com.mmstudio.relluma.i18n.tr

import android.content.Context
import android.net.Uri
import com.mmstudio.relluma.data.AppTheme
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.Prefs
import com.mmstudio.relluma.data.SortMode
import com.mmstudio.relluma.data.Source
import com.mmstudio.relluma.data.CollectionRow
import com.mmstudio.relluma.data.Status
import com.mmstudio.relluma.data.TagColors
import com.mmstudio.relluma.data.TagRow
import com.mmstudio.relluma.data.ThemeMode
import com.mmstudio.relluma.data.RellumaDb
import com.mmstudio.relluma.data.ViewMode
import com.mmstudio.relluma.preview.ThumbCache
import com.mmstudio.relluma.reminder.Reminders
import com.mmstudio.relluma.util.MediaFiles
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * One-file backup of everything: items (links, titles, notes, tags, status,
 * reminders), thumbnails, imported photos/videos and settings.
 *
 * The file is a .zip with `relluma-backup.json` first, then `media/…` and
 * `thumbs/…` files. Paths are stored relative to the app's storage, so a
 * backup restores into any version of the app, even under a new App ID.
 */
object BackupManager {

    private const val MANIFEST = "relluma-backup.json"
    private const val FORMAT = 1
    private const val LOCAL_PREFIX = "local:"

    data class Result(val added: Int, val skipped: Int, val files: Int) {
        fun summary(): String = buildString {
            append(if (added == 1) tr("Restored 1 item") else tr("Restored {0} items", added))
            if (skipped > 0) append(tr(" · {0} already here", skipped))
        }
    }

    fun suggestedName(): String = "Relluma-backup-${LocalDate.now()}.zip"

    // ------------------------------------------------------------------ backup

    /** Writes the backup to [out]. Returns the number of items saved. */
    fun backup(ctx: Context, db: RellumaDb, prefs: Prefs, out: Uri): Int {
        val items = db.all()
        val base = ctx.filesDir.absolutePath + "/"
        fun rel(path: String?): String? = path?.takeIf { it.startsWith(base) }?.removePrefix(base)

        val files = LinkedHashSet<String>()
        val arr = JSONArray()
        for (i in items) {
            val o = JSONObject()
            o.putOpt("url", i.url)
            o.putOpt("normUrl", i.normUrl)
            o.putOpt("title", i.title)
            o.putOpt("description", i.description)
            val thumbRel = if (ThumbCache.isLocal(i.thumbnail)) rel(i.thumbnail) else null
            when {
                thumbRel != null -> {
                    o.put("thumbnail", LOCAL_PREFIX + thumbRel)
                    files += thumbRel
                }
                !ThumbCache.isLocal(i.thumbnail) -> o.putOpt("thumbnail", i.thumbnail)
            }
            rel(i.localPath)?.let {
                o.put("localPath", it)
                files += it
            }
            o.put("source", i.source.name)
            o.putOpt("note", i.note)
            o.put("tags", JSONArray(i.tags))
            o.put("status", i.status.name)
            o.put("savedAt", i.savedAt)
            o.put("addedAt", i.addedAt)
            o.putOpt("reminderAt", i.reminderAt)
            o.put("previewState", i.previewState)
            o.put("origin", i.origin)
            o.putOpt("rawText", i.rawText)
            o.put("titleByUser", i.titleByUser)
            o.put("pinned", i.pinned)
            o.put("favorite", i.favorite)
            arr.put(o)
        }

        val settings = JSONObject()
            .put("theme", prefs.theme.name)
            .put("themeMode", prefs.themeMode.name)
            .put("viewMode", prefs.viewMode.name)
            .put("sortMode", prefs.sortMode.name)
            .put("captureEnabled", prefs.captureEnabled)
            .put("captureChats", prefs.captureChats)

        val root = JSONObject()
            .put("app", "Relluma")
            .put("format", FORMAT)
            .put("createdAt", System.currentTimeMillis())
            .put("settings", settings)
            .put("tags", JSONArray().apply {
                db.allTags().forEach { t -> put(JSONObject().put("name", t.name).put("color", t.color)) }
            })
            .put("items", arr)
            .put("collections", JSONArray().apply {
                val index = items.withIndex().associate { (k, it) -> it.id to k }
                val members = db.allMemberships()
                db.allCollections().forEach { c ->
                    val idx = JSONArray()
                    members[c.id].orEmpty().mapNotNull { index[it] }.forEach { idx.put(it) }
                    put(JSONObject().put("name", c.name).put("items", idx))
                }
            })

        val os = ctx.contentResolver.openOutputStream(out) ?: throw IOException(tr("Can't write the backup file"))
        ZipOutputStream(BufferedOutputStream(os)).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(root.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (r in files) {
                val f = File(ctx.filesDir, r)
                if (!f.isFile) continue
                zip.putNextEntry(ZipEntry(r))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return items.size
    }

    // ----------------------------------------------------------------- restore

    /** True if [uri] is a Relluma backup (its first zip entry is the manifest). */
    fun isBackup(ctx: Context, uri: Uri): Boolean = runCatching {
        ctx.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { it.nextEntry?.name == MANIFEST }
        } ?: false
    }.getOrDefault(false)

    /**
     * Adds the backup's items to this app. Items that are already here
     * (same link or message at the same time) are skipped, so restoring
     * twice is safe. Settings (theme, view, sort) are restored too.
     */
    fun restore(ctx: Context, db: RellumaDb, prefs: Prefs, uri: Uri): Result {
        val cr = ctx.contentResolver

        // 1. Read the manifest.
        var manifest: String? = null
        val input = cr.openInputStream(uri) ?: throw IOException(tr("Can't open the backup file"))
        ZipInputStream(input).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                if (e.name == MANIFEST) {
                    manifest = String(zis.readBytes(), Charsets.UTF_8)
                    break
                }
                e = zis.nextEntry
            }
        }
        val text = manifest ?: throw IllegalArgumentException(tr("This isn't a Relluma backup file."))
        val root = JSONObject(text)
        val arr = root.optJSONArray("items") ?: throw IllegalArgumentException("The backup file is damaged.")

        // 2. Decide which items are new and where their files will go.
        val stamp = System.currentTimeMillis()
        val fileTargets = HashMap<String, File>() // path inside zip -> new file
        val pending = ArrayList<Pair<Item, Pair<String?, String?>>>() // item, (mediaRel, thumbRel)
        val pendingIndex = ArrayList<Int>() // position of each pending item in the backup
        val existingIds = HashMap<Int, Long>() // backup position -> id of an item that was already here
        val seen = HashSet<String>()
        var skipped = 0
        for (k in 0 until arr.length()) {
            val o = arr.optJSONObject(k) ?: continue
            val item = parseItem(o) ?: continue
            val key = "${item.normUrl}|${item.rawText}|${item.localPath}|${item.savedAt}"
            val inDb = (item.normUrl != null || item.rawText != null) &&
                db.existsNear(item.normUrl, if (item.normUrl == null) item.rawText else null, item.savedAt)
            if (inDb || !seen.add(key)) {
                if (inDb) {
                    db.findId(item.normUrl, if (item.normUrl == null) item.rawText else null, item.savedAt)
                        ?.let { existingIds[k] = it }
                }
                skipped++
                continue
            }
            val mediaRel = item.localPath
            val thumbRel = item.thumbnail?.takeIf { it.startsWith(LOCAL_PREFIX) }?.removePrefix(LOCAL_PREFIX)
            if (mediaRel != null && mediaRel !in fileTargets) {
                fileTargets[mediaRel] = MediaFiles.uniqueFile(ctx, mediaRel.substringAfterLast('/'))
            }
            if (thumbRel != null && thumbRel !in fileTargets) {
                fileTargets[thumbRel] = File(ThumbCache.dir(ctx), "r${stamp}_${thumbRel.substringAfterLast('/')}")
            }
            pending += item to (mediaRel to thumbRel)
            pendingIndex += k
        }

        // 3. Copy the files those items need.
        var copied = 0
        if (fileTargets.isNotEmpty()) {
            val input2 = cr.openInputStream(uri) ?: throw IOException(tr("Can't open the backup file"))
            ZipInputStream(input2).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    val target = fileTargets[e.name]
                    if (target != null && !e.isDirectory) {
                        target.parentFile?.mkdirs()
                        target.outputStream().use { zis.copyTo(it) }
                        copied++
                    }
                    e = zis.nextEntry
                }
            }
        }

        // 4. Insert, pointing at the new file locations.
        val now = System.currentTimeMillis()
        val toInsert = pending.map { (item, refs) ->
            val (mediaRel, thumbRel) = refs
            val media = mediaRel?.let { fileTargets[it] }?.takeIf { it.isFile }
            val thumb = thumbRel?.let { fileTargets[it] }?.takeIf { it.isFile }
            val lostThumb = thumbRel != null && thumb == null
            item.copy(
                localPath = media?.absolutePath,
                thumbnail = when {
                    thumb != null -> thumb.absolutePath
                    lostThumb -> null
                    else -> item.thumbnail
                },
                previewState = if (lostThumb && item.url != null) Item.PREVIEW_PENDING else item.previewState,
                reminderAt = item.reminderAt?.takeIf { it > now },
            )
        }
        // Tags (with colours) first, so restored items keep their tag colours.
        root.optJSONArray("tags")?.let { ta ->
            val rows = (0 until ta.length()).mapNotNull { k ->
                val t = ta.optJSONObject(k) ?: return@mapNotNull null
                val name = t.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                TagRow(name, t.optLong("color", TagColors.auto(name)))
            }
            db.addTagsIfMissing(rows)
        }
        val newIds = db.insertAllReturningIds(toInsert)
        val added = newIds.size

        // Collections: re-create by name and add their items (new or already here).
        root.optJSONArray("collections")?.let { ca ->
            val idAt = HashMap<Int, Long>(existingIds)
            pendingIndex.zip(newIds).forEach { (k, id) -> idAt[k] = id }
            val byName = db.allCollections().associateBy { it.name.lowercase() }.toMutableMap()
            for (c in 0 until ca.length()) {
                val co = ca.optJSONObject(c) ?: continue
                val name = co.optString("name").trim().takeIf { it.isNotEmpty() } ?: continue
                val colId = byName[name.lowercase()]?.id ?: db.createCollection(name).also {
                    byName[name.lowercase()] = CollectionRow(it, name, now)
                }
                val idx = co.optJSONArray("items") ?: continue
                val ids = (0 until idx.length()).mapNotNull { idAt[idx.optInt(it, -1)] }
                if (ids.isNotEmpty()) db.setInCollection(ids, colId, true)
            }
        }

        // 5. Settings and reminders.
        root.optJSONObject("settings")?.let { s -> applySettings(prefs, s) }
        db.all().filter { (it.reminderAt ?: 0L) > now }.forEach { Reminders.schedule(ctx, it) }

        return Result(added, skipped, copied)
    }

    private fun parseItem(o: JSONObject): Item? {
        fun s(k: String): String? = if (o.isNull(k)) null else o.optString(k)
        fun l(k: String): Long? = if (o.isNull(k)) null else o.optLong(k)
        val savedAt = l("savedAt") ?: return null
        val tagsArr = o.optJSONArray("tags")
        val tags = if (tagsArr == null) emptyList() else
            (0 until tagsArr.length()).mapNotNull { tagsArr.optString(it).takeIf { t -> t.isNotBlank() } }
        return Item(
            url = s("url"),
            normUrl = s("normUrl"),
            title = s("title"),
            description = s("description"),
            thumbnail = s("thumbnail"),
            localPath = s("localPath"),
            source = runCatching { Source.valueOf(s("source")!!) }.getOrDefault(Source.WEB),
            note = s("note"),
            tags = tags,
            status = runCatching { Status.valueOf(s("status")!!) }.getOrDefault(Status.NONE),
            savedAt = savedAt,
            addedAt = l("addedAt") ?: savedAt,
            reminderAt = l("reminderAt"),
            previewState = (l("previewState") ?: Item.PREVIEW_PENDING.toLong()).toInt(),
            origin = s("origin") ?: Item.ORIGIN_IMPORT,
            rawText = s("rawText"),
            titleByUser = o.optBoolean("titleByUser", false),
            pinned = o.optBoolean("pinned", false),
            favorite = o.optBoolean("favorite", false),
        )
    }

    private fun applySettings(prefs: Prefs, s: JSONObject) {
        runCatching { prefs.theme = AppTheme.valueOf(s.getString("theme")) }
        runCatching { prefs.themeMode = ThemeMode.valueOf(s.getString("themeMode")) }
        runCatching { prefs.viewMode = ViewMode.valueOf(s.getString("viewMode")) }
        runCatching { prefs.sortMode = SortMode.valueOf(s.getString("sortMode")) }
        if (s.has("captureEnabled")) prefs.captureEnabled = s.optBoolean("captureEnabled", true)
        if (s.has("captureChats")) prefs.captureChats = s.optString("captureChats", "")
    }
}
