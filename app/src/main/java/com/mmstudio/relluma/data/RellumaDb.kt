package com.mmstudio.relluma.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class RellumaDb(context: Context) : SQLiteOpenHelper(context, "relluma.db", null, 6) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $T (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                url TEXT,
                norm_url TEXT,
                title TEXT,
                description TEXT,
                thumbnail TEXT,
                local_path TEXT,
                source TEXT NOT NULL,
                note TEXT,
                tags TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL,
                saved_at INTEGER NOT NULL,
                added_at INTEGER NOT NULL,
                reminder_at INTEGER,
                preview_state INTEGER NOT NULL DEFAULT 0,
                origin TEXT NOT NULL,
                raw_text TEXT,
                title_by_user INTEGER NOT NULL DEFAULT 0,
                pinned INTEGER NOT NULL DEFAULT 0,
                favorite INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_items_norm ON $T(norm_url)")
        db.execSQL("CREATE INDEX idx_items_saved ON $T(saved_at)")
        createTagsTable(db)
        createCollectionTables(db)
    }

    private fun createCollectionTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS $COLS (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $COL_ITEMS (collection_id INTEGER NOT NULL, item_id INTEGER NOT NULL, " +
                "added_at INTEGER NOT NULL, PRIMARY KEY (collection_id, item_id))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_col_items_item ON $COL_ITEMS(item_id)")
    }

    /** Tags live in their own table so they can exist before any item uses them, and keep a colour. */
    private fun createTagsTable(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TAGS (name TEXT PRIMARY KEY COLLATE NOCASE, color INTEGER NOT NULL, created_at INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // v2 has much better Instagram/Facebook previews: retry every link that has no picture yet.
            db.execSQL("UPDATE $T SET preview_state=${Item.PREVIEW_PENDING} WHERE url IS NOT NULL AND (preview_state=${Item.PREVIEW_FAILED} OR thumbnail IS NULL)")
            db.execSQL("UPDATE $T SET preview_state=${Item.PREVIEW_PENDING}, thumbnail=NULL WHERE url IS NOT NULL AND source IN ('INSTAGRAM','FACEBOOK','TIKTOK','X','LINKEDIN') AND (thumbnail IS NULL OR thumbnail NOT LIKE '/%')")
        }
        if (oldVersion < 3) upgradeTo3(db)
        if (oldVersion < 4) createTagsTable(db) // filled from existing items by syncTags()
        if (oldVersion < 6) createCollectionTables(db)
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE $T ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE $T ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
        }
    }

    private fun upgradeTo3(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE $T ADD COLUMN title_by_user INTEGER NOT NULL DEFAULT 0")
        // Remove titles that came from error/login pages and fetch those previews again.
        val list = Item.JUNK_TITLES.joinToString(",") { "'" + it.replace("'", "''") + "'" }
        db.execSQL("UPDATE $T SET title=NULL, preview_state=${Item.PREVIEW_PENDING} WHERE url IS NOT NULL AND LOWER(TRIM(title)) IN ($list)")
    }

    fun all(): List<Item> =
        readableDatabase.rawQuery("SELECT * FROM $T", null).use { c ->
            val out = ArrayList<Item>(c.count)
            while (c.moveToNext()) out.add(c.toItem())
            out
        }

    fun get(id: Long): Item? =
        readableDatabase.rawQuery("SELECT * FROM $T WHERE id=?", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.toItem() else null
        }

    fun insert(item: Item): Long = writableDatabase.insert(T, null, item.toValues())

    /** Inserts and returns the new ids (skipping any that failed). */
    fun insertAllReturningIds(items: List<Item>): List<Long> {
        if (items.isEmpty()) return emptyList()
        val db = writableDatabase
        val ids = ArrayList<Long>(items.size)
        db.beginTransaction()
        try {
            for (i in items) db.insert(T, null, i.toValues()).takeIf { it != -1L }?.let { ids += it }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return ids
    }

    fun insertAll(items: List<Item>): Int {
        if (items.isEmpty()) return 0
        val db = writableDatabase
        var n = 0
        db.beginTransaction()
        try {
            for (i in items) if (db.insert(T, null, i.toValues()) != -1L) n++
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return n
    }

    fun update(item: Item) {
        writableDatabase.update(T, item.toValues(), "id=?", arrayOf(item.id.toString()))
    }

    fun updateAll(items: List<Item>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (i in items) db.update(T, i.toValues(), "id=?", arrayOf(i.id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun delete(ids: Collection<Long>) {
        ids.chunked(500).forEach { chunk ->
            val ph = chunk.joinToString(",") { "?" }
            val args = chunk.map { it.toString() }.toTypedArray()
            writableDatabase.delete(T, "id IN ($ph)", args)
            writableDatabase.delete(COL_ITEMS, "item_id IN ($ph)", args)
        }
    }

    fun deleteEverything() {
        writableDatabase.delete(T, null, null)
        writableDatabase.delete(TAGS, null, null)
        writableDatabase.delete(COLS, null, null)
        writableDatabase.delete(COL_ITEMS, null, null)
    }

    /**
     * True if an item with the same link (or, for notes and files, the same message text)
     * was saved within [windowMs] of [time].
     */
    fun existsNear(normUrl: String?, rawText: String?, time: Long, windowMs: Long = 0): Boolean {
        val from = (time - windowMs).toString()
        val to = (time + windowMs).toString()
        val cursor = when {
            normUrl != null -> readableDatabase.rawQuery(
                "SELECT 1 FROM $T WHERE norm_url=? AND saved_at BETWEEN ? AND ? LIMIT 1",
                arrayOf(normUrl, from, to)
            )
            rawText != null -> readableDatabase.rawQuery(
                "SELECT 1 FROM $T WHERE url IS NULL AND raw_text=? AND saved_at BETWEEN ? AND ? LIMIT 1",
                arrayOf(rawText, from, to)
            )
            else -> return false
        }
        return cursor.use { it.moveToFirst() }
    }

    /** Id of the item with this link (or message text) saved at exactly [time], if any. */
    fun findId(normUrl: String?, rawText: String?, time: Long): Long? {
        val cursor = when {
            normUrl != null -> readableDatabase.rawQuery(
                "SELECT id FROM $T WHERE norm_url=? AND saved_at=? LIMIT 1", arrayOf(normUrl, time.toString())
            )
            rawText != null -> readableDatabase.rawQuery(
                "SELECT id FROM $T WHERE url IS NULL AND raw_text=? AND saved_at=? LIMIT 1", arrayOf(rawText, time.toString())
            )
            else -> return null
        }
        return cursor.use { if (it.moveToFirst()) it.getLong(0) else null }
    }

    /**
     * After a restore from Android's Google backup the database comes back without the
     * thumbnail files. Clear those paths so the previews are fetched again.
     */
    fun repairMissingThumbs(): Int {
        val broken = all().filter { it.thumbnail?.startsWith("/") == true && !java.io.File(it.thumbnail!!).isFile }
        if (broken.isEmpty()) return 0
        updateAll(broken.map { it.copy(thumbnail = null, previewState = if (it.url != null) Item.PREVIEW_PENDING else it.previewState) })
        return broken.size
    }

    fun pendingPreviews(): List<Item> =
        readableDatabase.rawQuery(
            "SELECT * FROM $T WHERE preview_state=${Item.PREVIEW_PENDING} AND url IS NOT NULL ORDER BY saved_at DESC",
            null
        ).use { c ->
            val out = ArrayList<Item>()
            while (c.moveToNext()) out.add(c.toItem())
            out
        }

    fun resetFailedPreviews(): Int {
        val v = ContentValues().apply { put("preview_state", Item.PREVIEW_PENDING) }
        return writableDatabase.update(T, v, "preview_state=?", arrayOf(Item.PREVIEW_FAILED.toString()))
    }

    // ------------------------------------------------------------------ tags

    fun allTags(): List<TagRow> =
        readableDatabase.rawQuery("SELECT name, color FROM $TAGS", null).use { c ->
            val out = ArrayList<TagRow>(c.count)
            while (c.moveToNext()) out.add(TagRow(c.getString(0), c.getLong(1)))
            out
        }

    private fun tagValues(name: String, color: Long) = ContentValues().apply {
        put("name", name)
        put("color", color)
        put("created_at", System.currentTimeMillis())
    }

    /** Adds every tag used by an item that isn't in the tag list yet (auto colour). */
    fun syncTags() {
        val known = allTags().map { it.name.lowercase() }.toHashSet()
        val missing = LinkedHashMap<String, String>()
        all().forEach { i -> i.tags.forEach { t -> if (t.lowercase() !in known) missing.putIfAbsent(t.lowercase(), t) } }
        if (missing.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            missing.values.forEach { t ->
                db.insertWithOnConflict(TAGS, null, tagValues(t, TagColors.auto(t)), SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** False if a tag with that name (any letter case) already exists. */
    fun addTag(name: String, color: Long): Boolean =
        writableDatabase.insertWithOnConflict(TAGS, null, tagValues(name, color), SQLiteDatabase.CONFLICT_IGNORE) != -1L

    /** Adds tags (from a backup) without touching existing ones. */
    fun addTagsIfMissing(tags: List<TagRow>) {
        tags.forEach { addTag(it.name, it.color) }
    }

    fun setTagColor(name: String, color: Long) {
        writableDatabase.update(TAGS, ContentValues().apply { put("color", color) }, "name=?", arrayOf(name))
    }

    /**
     * Replaces every tag in [sources] with [target] on all items, then keeps only
     * [target] in the tag list. Used for rename (one source) and merge (several).
     * Returns the number of items changed.
     */
    fun mergeTags(sources: List<String>, target: String): Int {
        val src = sources.map { it.lowercase() }.toSet()
        val known = allTags().associateBy { it.name.lowercase() }
        val color = known[target.lowercase()]?.color
            ?: sources.firstNotNullOfOrNull { known[it.lowercase()]?.color }
            ?: TagColors.auto(target)
        val db = writableDatabase
        var changed = 0
        db.beginTransaction()
        try {
            for (i in all()) {
                if (i.tags.none { it.lowercase() in src }) continue
                val kept = i.tags.filterNot { it.lowercase() in src || it.equals(target, ignoreCase = true) }
                db.update(T, i.copy(tags = kept + target).toValues(), "id=?", arrayOf(i.id.toString()))
                changed++
            }
            src.forEach { db.delete(TAGS, "name=?", arrayOf(it)) }
            db.delete(TAGS, "name=?", arrayOf(target))
            db.insert(TAGS, null, tagValues(target, color))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return changed
    }

    /** Removes the tags from every item and from the tag list. Items are kept. */
    fun deleteTags(names: Collection<String>): Int {
        val del = names.map { it.lowercase() }.toSet()
        val db = writableDatabase
        var changed = 0
        db.beginTransaction()
        try {
            for (i in all()) {
                if (i.tags.none { it.lowercase() in del }) continue
                db.update(T, i.copy(tags = i.tags.filterNot { it.lowercase() in del }).toValues(), "id=?", arrayOf(i.id.toString()))
                changed++
            }
            del.forEach { db.delete(TAGS, "name=?", arrayOf(it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return changed
    }

    // ------------------------------------------------------------ collections

    fun allCollections(): List<CollectionRow> =
        readableDatabase.rawQuery("SELECT id, name, created_at FROM $COLS", null).use { c ->
            val out = ArrayList<CollectionRow>(c.count)
            while (c.moveToNext()) out.add(CollectionRow(c.getLong(0), c.getString(1), c.getLong(2)))
            out
        }

    /** collection id -> item ids, newest additions first. */
    fun allMemberships(): Map<Long, List<Long>> {
        val out = LinkedHashMap<Long, MutableList<Long>>()
        readableDatabase.rawQuery("SELECT collection_id, item_id FROM $COL_ITEMS ORDER BY added_at DESC", null).use { c ->
            while (c.moveToNext()) out.getOrPut(c.getLong(0)) { ArrayList() }.add(c.getLong(1))
        }
        return out
    }

    fun createCollection(name: String): Long =
        writableDatabase.insert(COLS, null, ContentValues().apply {
            put("name", name)
            put("created_at", System.currentTimeMillis())
        })

    fun renameCollection(id: Long, name: String) {
        writableDatabase.update(COLS, ContentValues().apply { put("name", name) }, "id=?", arrayOf(id.toString()))
    }

    /** Deletes the collection only; its items stay. */
    fun deleteCollection(id: Long) {
        writableDatabase.delete(COL_ITEMS, "collection_id=?", arrayOf(id.toString()))
        writableDatabase.delete(COLS, "id=?", arrayOf(id.toString()))
    }

    fun setInCollection(itemIds: Collection<Long>, collectionId: Long, add: Boolean) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            for (id in itemIds) {
                if (add) {
                    db.insertWithOnConflict(COL_ITEMS, null, ContentValues().apply {
                        put("collection_id", collectionId)
                        put("item_id", id)
                        put("added_at", now)
                    }, SQLiteDatabase.CONFLICT_IGNORE)
                } else {
                    db.delete(COL_ITEMS, "collection_id=? AND item_id=?", arrayOf(collectionId.toString(), id.toString()))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun Item.toValues() = ContentValues().apply {
        put("url", url)
        put("norm_url", normUrl)
        put("title", title)
        put("description", description)
        put("thumbnail", thumbnail)
        put("local_path", localPath)
        put("source", source.name)
        put("note", note)
        put("tags", tags.joinToString(","))
        put("status", status.name)
        put("saved_at", savedAt)
        put("added_at", addedAt)
        if (reminderAt != null) put("reminder_at", reminderAt) else putNull("reminder_at")
        put("preview_state", previewState)
        put("origin", origin)
        put("raw_text", rawText)
        put("title_by_user", if (titleByUser) 1 else 0)
        put("pinned", if (pinned) 1 else 0)
        put("favorite", if (favorite) 1 else 0)
    }

    private fun Cursor.str(name: String): String? {
        val i = getColumnIndexOrThrow(name)
        return if (isNull(i)) null else getString(i)
    }

    private fun Cursor.lng(name: String): Long? {
        val i = getColumnIndexOrThrow(name)
        return if (isNull(i)) null else getLong(i)
    }

    private fun Cursor.toItem() = Item(
        id = lng("id") ?: 0L,
        url = str("url"),
        normUrl = str("norm_url"),
        title = str("title"),
        description = str("description"),
        thumbnail = str("thumbnail"),
        localPath = str("local_path"),
        source = runCatching { Source.valueOf(str("source")!!) }.getOrDefault(Source.WEB),
        note = str("note"),
        tags = str("tags").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() },
        status = runCatching { Status.valueOf(str("status")!!) }.getOrDefault(Status.NONE),
        savedAt = lng("saved_at") ?: 0L,
        addedAt = lng("added_at") ?: 0L,
        reminderAt = lng("reminder_at"),
        previewState = (lng("preview_state") ?: 0L).toInt(),
        origin = str("origin") ?: Item.ORIGIN_IMPORT,
        rawText = str("raw_text"),
        titleByUser = (lng("title_by_user") ?: 0L) == 1L,
        pinned = (lng("pinned") ?: 0L) == 1L,
        favorite = (lng("favorite") ?: 0L) == 1L,
    )

    private companion object {
        const val T = "items"
        const val TAGS = "tags"
        const val COLS = "collections"
        const val COL_ITEMS = "collection_items"
    }
}
