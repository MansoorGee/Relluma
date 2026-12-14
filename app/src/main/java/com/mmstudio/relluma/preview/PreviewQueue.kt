package com.mmstudio.relluma.preview

import android.content.Context
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.Repository
import com.mmstudio.relluma.data.RellumaDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

/** Fetches link previews in the background, 4 at a time. */
class PreviewQueue(
    private val ctx: Context,
    private val db: RellumaDb,
    private val repo: Repository,
    private val scope: CoroutineScope,
) {
    private val _progress = MutableStateFlow<Pair<Int, Int>?>(null)
    /** (done, total) while running, null when idle. */
    val progress: StateFlow<Pair<Int, Int>?> = _progress.asStateFlow()

    private var job: Job? = null

    @Synchronized
    fun start() {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            try {
                while (true) {
                    val pending = db.pendingPreviews()
                    if (pending.isEmpty()) break
                    val done = AtomicInteger(0)
                    _progress.value = 0 to pending.size
                    val sem = Semaphore(4)
                    coroutineScope {
                        pending.forEach { item ->
                            launch {
                                sem.withPermit { process(item) }
                                val d = done.incrementAndGet()
                                _progress.value = d to pending.size
                                if (d % 20 == 0) repo.reload()
                            }
                        }
                    }
                    repo.reload()
                }
            } finally {
                _progress.value = null
            }
        }
    }

    private suspend fun process(item: Item) {
        val url = item.url ?: return
        val p = try {
            PreviewFetcher.fetch(ctx, url)
        } catch (e: Exception) {
            null
        }
        // Keep our own copy of the image: Instagram/Facebook image links expire after a few days.
        val localThumb = p?.image?.let { ThumbCache.save(ctx, item.id, it) }
        val fresh = db.get(item.id) ?: return
        val updated = if (p == null) {
            fresh.copy(previewState = Item.PREVIEW_FAILED)
        } else {
            // Never overwrite anything the user typed.
            val autoTitle = p.title?.takeUnless { Item.isJunkTitle(it) }
            fresh.copy(
                title = if (fresh.titleByUser) fresh.title
                else autoTitle ?: fresh.title?.takeUnless { Item.isJunkTitle(it) },
                description = p.description ?: fresh.description,
                thumbnail = localThumb ?: fresh.thumbnail ?: p.image,
                previewState = if (p.image == null && fresh.thumbnail == null) Item.PREVIEW_FAILED else Item.PREVIEW_DONE,
            )
        }
        db.update(updated)
    }
}
