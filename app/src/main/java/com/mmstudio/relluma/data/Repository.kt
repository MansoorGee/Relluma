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

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    suspend fun reload() = withContext(Dispatchers.IO) {
        _items.value = db.all()
        _loaded.value = true
    }

    fun get(id: Long): Item? = _items.value.firstOrNull { it.id == id }

    suspend fun addAll(items: List<Item>): Int = withContext(Dispatchers.IO) {
        val n = db.insertAll(items)
        reload()
        n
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

    suspend fun deleteEverything() = withContext(Dispatchers.IO) {
        db.all().forEach { Reminders.cancel(context, it.id) }
        db.deleteEverything()
        MediaFiles.dir(context).deleteRecursively()
        ThumbCache.dir(context).deleteRecursively()
        reload()
    }
}
