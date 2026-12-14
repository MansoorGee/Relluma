package com.mmstudio.relluma.data

import android.content.Context
import com.mmstudio.relluma.preview.ThumbCache
import com.mmstudio.relluma.reminder.Reminders
import com.mmstudio.relluma.util.MediaFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/** Holds every item in memory as a flow; all writes go through here. */
class Repository(private val context: Context, val db: RellumaDb) {

    private val _items = MutableStateFlow<List<Item>>(emptyList())
    val items: StateFlow<List<Item>> = _items.asStateFlow()

    private val _tags = MutableStateFlow<List<TagRow>>(emptyList())
    val tags: StateFlow<List<TagRow>> = _tags.asStateFlow()

    private val _collections = MutableStateFlow<List<CollectionRow>>(emptyList())
    val collections: StateFlow<List<CollectionRow>> = _collections.asStateFlow()

    /** collection id -> item ids (newest first). */
    private val _memberships = MutableStateFlow<Map<Long, List<Long>>>(emptyMap())
    val memberships: StateFlow<Map<Long, List<Long>>> = _memberships.asStateFlow()

    /** Called after every change (used to refresh the home-screen widget). */
    var onChanged: (() -> Unit)? = null

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    suspend fun reload() = withContext(Dispatchers.IO) {
        db.syncTags()
        _items.value = db.all()
        _tags.value = db.allTags()
        _collections.value = db.allCollections()
        _memberships.value = db.allMemberships()
        onChanged?.invoke()
        _loaded.value = true
    }

    fun get(id: Long): Item? = _items.value.firstOrNull { it.id == id }

    suspend fun addAll(items: List<Item>): Int = withContext(Dispatchers.IO) {
        val n = db.insertAll(items)
        reload()
        n
    }

    suspend fun addAllReturningIds(items: List<Item>): List<Long> = withContext(Dispatchers.IO) {
        val ids = db.insertAllReturningIds(items)
        reload()
        ids
    }

    suspend fun update(item: Item) = withContext(Dispatchers.IO) {
        db.update(item)
        Reminders.schedule(context, item)
        reload()
    }

    suspend fun updateAll(items: List<Item>) = withContext(Dispatchers.IO) {
        db.updateAll(items)
        reload()
    }

    suspend fun delete(ids: Collection<Long>) = withContext(Dispatchers.IO) {
        val idSet = ids.toSet()
        val doomed = db.all().filter { it.id in idSet }
        doomed.forEach { Reminders.cancel(context, it.id) }
        db.delete(idSet)
        val stillUsed = db.all().mapNotNull { it.localPath }.toSet()
        doomed.mapNotNull { it.localPath }.filter { it !in stillUsed }.forEach { File(it).delete() }
        doomed.forEach { ThumbCache.delete(it.thumbnail) }
        reload()
    }

    // ---------- tags ----------
    suspend fun addTag(name: String, color: Long): Boolean = withContext(Dispatchers.IO) {
        val ok = db.addTag(name, color)
        reload()
        ok
    }

    suspend fun setTagColor(name: String, color: Long) = withContext(Dispatchers.IO) {
        db.setTagColor(name, color)
        reload()
    }

    suspend fun mergeTags(sources: List<String>, target: String): Int = withContext(Dispatchers.IO) {
        val n = db.mergeTags(sources, target)
        reload()
        n
    }

    suspend fun deleteTags(names: Collection<String>): Int = withContext(Dispatchers.IO) {
        val n = db.deleteTags(names)
        reload()
        n
    }

    // ---------- collections ----------
    suspend fun createCollection(name: String, itemIds: Collection<Long> = emptyList()): Long = withContext(Dispatchers.IO) {
        val id = db.createCollection(name)
        if (itemIds.isNotEmpty()) db.setInCollection(itemIds, id, true)
        reload()
        id
    }

    suspend fun renameCollection(id: Long, name: String) = withContext(Dispatchers.IO) {
        db.renameCollection(id, name)
        reload()
    }

    suspend fun deleteCollection(id: Long) = withContext(Dispatchers.IO) {
        db.deleteCollection(id)
        reload()
    }

    suspend fun setInCollection(itemIds: Collection<Long>, collectionId: Long, add: Boolean) = withContext(Dispatchers.IO) {
        db.setInCollection(itemIds, collectionId, add)
        reload()
    }

    suspend fun deleteEverything() = withContext(Dispatchers.IO) {
        db.all().forEach { Reminders.cancel(context, it.id) }
        db.deleteEverything()
        MediaFiles.dir(context).deleteRecursively()
        ThumbCache.dir(context).deleteRecursively()
        reload()
    }
}
