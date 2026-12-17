package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mmstudio.relluma.RellumaApp
import com.mmstudio.relluma.data.AppTheme
import com.mmstudio.relluma.i18n.AppLanguage
import com.mmstudio.relluma.i18n.I18n
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.ThemeMode
import com.mmstudio.relluma.data.Prefs
import com.mmstudio.relluma.data.Repository
import com.mmstudio.relluma.data.SortMode
import com.mmstudio.relluma.data.Source
import com.mmstudio.relluma.data.CollectionRow
import com.mmstudio.relluma.data.Status
import com.mmstudio.relluma.data.TagRow
import com.mmstudio.relluma.data.ViewMode
import com.mmstudio.relluma.importer.ImportManager
import com.mmstudio.relluma.importer.MessageConverter
import com.mmstudio.relluma.backup.BackupManager
import com.mmstudio.relluma.preview.ThumbCache
import com.mmstudio.relluma.share.ShareUtil
import com.mmstudio.relluma.util.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random

data class DateRange(val label: String, val from: Long, val to: Long)

enum class DatePreset(private val en: String) {
    TODAY("Today"), WEEK("Last 7 days"), MONTH("Last 30 days"), YEAR("This year");

    val label: String get() = tr(en)
}

data class Filters(
    val query: String = "",
    val sources: Set<Source> = emptySet(),
    val tag: String? = null,
    val status: Status? = null,
    val dateRange: DateRange? = null,
    val duplicatesOnly: Boolean = false,
    /** Only items with no tags. */
    val untagged: Boolean = false,
    val favorites: Boolean = false,
    /** Only items in this collection. */
    val collectionId: Long? = null,
    /** Only items marked Watched or Done. */
    val finished: Boolean = false,
) {
    val active: Boolean
        get() = query.isNotBlank() || sources.isNotEmpty() || tag != null || status != null ||
            dateRange != null || duplicatesOnly || untagged || favorites || collectionId != null || finished
}

/** A collection with its item count and up to four items for the cover. */
data class CollectionInfo(val id: Long, val name: String, val count: Int, val cover: List<Item>)

/** Tags and collections, combined so the screen state needs only one extra flow. */
private data class Meta(
    val tags: List<TagRow>,
    val collections: List<CollectionRow>,
    val memberships: Map<Long, List<Long>>,
)

/** A tag with its colour and how many items use it. */
data class TagInfo(val name: String, val color: Long, val count: Int)

sealed interface GridRow {
    data class Header(val key: String, val title: String) : GridRow
    data class Entry(val item: Item, val dupCount: Int) : GridRow
}

data class UiState(
    val rows: List<GridRow> = emptyList(),
    val total: Int = 0,
    val shown: Int = 0,
    val tags: List<Pair<String, Int>> = emptyList(),
    val sourceCounts: Map<Source, Int> = emptyMap(),
    val dupCounts: Map<String, Int> = emptyMap(),
    val failedPreviews: Int = 0,
    val loaded: Boolean = false,
    /** Every tag (including ones no item uses yet), alphabetical. */
    val tagInfos: List<TagInfo> = emptyList(),
    val untaggedCount: Int = 0,
    /** Tag colour by lower-case name. */
    val tagColors: Map<String, Long> = emptyMap(),
    val collections: List<CollectionInfo> = emptyList(),
    /** item id -> ids of the collections it is in. */
    val itemCollections: Map<Long, Set<Long>> = emptyMap(),
    val watchLaterCount: Int = 0,
)

sealed interface Screen {
    data object Home : Screen
    data class Detail(val id: Long) : Screen
    data object Settings : Screen
    data object Tags : Screen
    data object Collections : Screen
    data object Queue : Screen
    data object Dashboard : Screen
}

val Item.primaryTag: String? get() = tags.minByOrNull { it.lowercase() }

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val relluma = application as RellumaApp
    val repo: Repository = relluma.repo
    val prefs: Prefs = relluma.prefs

    val filters = MutableStateFlow(Filters())
    val sort = MutableStateFlow(prefs.sortMode)
    val viewMode = MutableStateFlow(prefs.viewMode)
    val theme = MutableStateFlow(prefs.theme)
    val themeMode = MutableStateFlow(prefs.themeMode)
    val selection = MutableStateFlow<Set<Long>>(emptySet())
    val importing = MutableStateFlow(false)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val previewProgress: StateFlow<Pair<Int, Int>?> = relluma.previews.progress
    private val shuffle = MutableStateFlow(0)

    var screen: Screen by mutableStateOf(Screen.Home)
        private set

    val ui: StateFlow<UiState> =
        combine(
            repo.items, filters, sort, repo.loaded,
            combine(repo.tags, repo.collections, repo.memberships) { t, c, m -> Meta(t, c, m) },
        ) { items, f, s, loaded, meta ->
            buildState(items, f, s, loaded, meta)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, UiState())

    val rediscover: StateFlow<Item?> =
        combine(repo.items, shuffle) { items, n -> pickRediscover(items, n) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        relluma.previews.start()
    }

    // ---------- navigation ----------
    fun openDetail(id: Long) { screen = Screen.Detail(id) }
    fun openSettings() { screen = Screen.Settings }
    fun openTags() { screen = Screen.Tags }
    fun openCollections() { screen = Screen.Collections }
    fun back() { screen = Screen.Home }

    /** True when Home is showing items opened from the Dashboard, so Back returns there. */
    var returnToDashboard: Boolean by mutableStateOf(false)
        private set

    fun openDashboard() {
        returnToDashboard = false
        screen = Screen.Dashboard
    }

    /** Opens Home showing only the items behind a Dashboard bar, month, tag or card. */
    fun showFromDashboard(f: Filters) {
        filters.value = f
        clearSelection()
        returnToDashboard = true
        screen = Screen.Home
    }

    fun backToDashboard() {
        filters.value = Filters()
        clearSelection()
        returnToDashboard = false
        screen = Screen.Dashboard
    }

    fun toast(msg: String) { messages.tryEmit(msg) }

    /** First-launch welcome; can be shown again from Settings. */
    var showOnboarding: Boolean by mutableStateOf(!prefs.onboarded)
        private set

    fun finishOnboarding() {
        prefs.onboarded = true
        showOnboarding = false
    }

    fun replayOnboarding() { showOnboarding = true }

    /** Bumped to move the cursor into the Home search box (widget's search button). */
    var searchFocus: Int by mutableStateOf(0)
        private set

    fun requestSearchFocus() { searchFocus++ }

    // ---------- filters / sort / view ----------
    fun setQuery(q: String) = filters.update { it.copy(query = q) }
    fun toggleSource(s: Source) = filters.update {
        it.copy(sources = if (s in it.sources) it.sources - s else it.sources + s)
    }
    fun clearSources() = filters.update { it.copy(sources = emptySet()) }
    fun setTag(t: String?) = filters.update { it.copy(tag = t, untagged = false) }
    fun setUntagged() = filters.update { it.copy(tag = null, untagged = true) }
    fun toggleFavorites() = filters.update { it.copy(favorites = !it.favorites) }
    fun setStatus(s: Status?) = filters.update { it.copy(status = s) }
    fun toggleDuplicates() = filters.update { it.copy(duplicatesOnly = !it.duplicatesOnly) }
    fun clearFilters() {
        filters.value = Filters()
        returnToDashboard = false
    }
    fun clearFinished() = filters.update { it.copy(finished = false) }

    fun showUntagged() {
        filters.value = Filters(untagged = true)
        screen = Screen.Home
    }

    fun showTag(tag: String) {
        filters.value = Filters(tag = tag)
        screen = Screen.Home
    }

    fun setDatePreset(p: DatePreset?) {
        if (p == null) {
            filters.update { it.copy(dateRange = null) }
            return
        }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val start = when (p) {
            DatePreset.TODAY -> today
            DatePreset.WEEK -> today.minusDays(6)
            DatePreset.MONTH -> today.minusDays(29)
            DatePreset.YEAR -> today.withDayOfYear(1)
        }
        val from = start.atStartOfDay(zone).toInstant().toEpochMilli()
        filters.update { it.copy(dateRange = DateRange(p.label, from, Long.MAX_VALUE)) }
    }

    /** Takes the UTC-midnight millis returned by the Material date range picker. */
    fun setCustomRange(startUtc: Long, endUtc: Long) {
        val zone = ZoneId.systemDefault()
        val s = Instant.ofEpochMilli(startUtc).atZone(ZoneOffset.UTC).toLocalDate()
        val e = Instant.ofEpochMilli(endUtc).atZone(ZoneOffset.UTC).toLocalDate()
        val from = s.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = e.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val label = if (s == e) Fmt.day(from) else "${Fmt.day(from)} – ${Fmt.day(to)}"
        filters.update { it.copy(dateRange = DateRange(label, from, to)) }
    }

    fun setSort(s: SortMode) {
        sort.value = s
        prefs.sortMode = s
    }

    fun setTheme(t: AppTheme) {
        theme.value = t
        prefs.theme = t
    }

    /** Saves the language; the caller recreates the screen so every text is redrawn. */
    fun setLanguage(lang: AppLanguage) {
        prefs.language = lang
        I18n.init(relluma, lang)
    }

    fun setThemeMode(m: ThemeMode) {
        themeMode.value = m
        prefs.themeMode = m
    }

    fun setViewMode(m: ViewMode) {
        viewMode.value = m
        prefs.viewMode = m
    }

    fun shuffleRediscover() = shuffle.update { it + 1 }

    // ---------- selection ----------
    fun toggleSelect(id: Long) = selection.update { if (id in it) it - id else it + id }
    fun clearSelection() { selection.value = emptySet() }
    fun selectAll() {
        selection.value = ui.value.rows.filterIsInstance<GridRow.Entry>().map { it.item.id }.toSet()
    }
    private fun selectedItems(): List<Item> {
        val sel = selection.value
        return repo.items.value.filter { it.id in sel }.sortedByDescending { it.savedAt }
    }

    // ---------- edits ----------
    fun update(item: Item) = viewModelScope.launch { repo.update(item) }

    fun setReminder(item: Item, at: Long?) = viewModelScope.launch {
        repo.update(item.copy(reminderAt = at))
        toast(if (at == null) tr("Reminder removed") else tr("Reminder set for {0}", Fmt.full(at)))
    }

    fun setPinned(ids: Collection<Long>, pinned: Boolean) = viewModelScope.launch {
        val set = ids.toSet()
        repo.updateAll(repo.items.value.filter { it.id in set }.map { it.copy(pinned = pinned) })
        toast(if (pinned) tr("Pinned to top") else tr("Unpinned"))
    }

    fun setFavorite(ids: Collection<Long>, favorite: Boolean) = viewModelScope.launch {
        val set = ids.toSet()
        repo.updateAll(repo.items.value.filter { it.id in set }.map { it.copy(favorite = favorite) })
        toast(if (favorite) tr("Added to favourites") else tr("Removed from favourites"))
    }

    fun setStatusFor(ids: Collection<Long>, status: Status) = viewModelScope.launch {
        val set = ids.toSet()
        repo.updateAll(repo.items.value.filter { it.id in set }.map { it.copy(status = status) })
    }

    fun addTags(ids: Collection<Long>, tags: List<String>) = viewModelScope.launch {
        val set = ids.toSet()
        val changed = repo.items.value.filter { it.id in set }.map { item ->
            val merged = item.tags.toMutableList()
            tags.forEach { t -> if (merged.none { it.equals(t, ignoreCase = true) }) merged += t }
            item.copy(tags = merged)
        }
        repo.updateAll(changed)
        toast(if (changed.size == 1) tr("Tagged 1 item") else tr("Tagged {0} items", changed.size))
    }

    fun removeTag(ids: Collection<Long>, tag: String) = viewModelScope.launch {
        val set = ids.toSet()
        repo.updateAll(repo.items.value.filter { it.id in set && tag in it.tags }.map { it.copy(tags = it.tags - tag) })
    }

    fun delete(ids: Collection<Long>) = viewModelScope.launch {
        val set = ids.toSet()
        repo.delete(set)
        selection.update { it - set }
        val s = screen
        if (s is Screen.Detail && s.id in set) screen = Screen.Home
        toast(if (set.size == 1) tr("Deleted") else tr("Deleted {0} items", set.size))
    }

    fun deleteEverything() = viewModelScope.launch {
        repo.deleteEverything()
        clearSelection()
        toast(tr("Everything deleted"))
    }

    // ---------- sharing ----------
    fun share(ctx: Context, items: List<Item>) = ShareUtil.share(ctx, items)
    fun shareSelected(ctx: Context) = ShareUtil.share(ctx, selectedItems())

    // ---------- adding ----------
    fun importUris(uris: List<Uri>) {
        if (importing.value || uris.isEmpty()) return
        importing.value = true
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { ImportManager(relluma, relluma.db).import(uris) }
                repo.reload()
                toast(r.summary())
                relluma.previews.start()
            } catch (e: Exception) {
                toast(e.message ?: tr("Import failed"))
            } finally {
                importing.value = false
            }
        }
    }

    fun addManual(text: String) = viewModelScope.launch {
        val r = MessageConverter.convert(text.trim(), System.currentTimeMillis(), Item.ORIGIN_MANUAL)
        val n = repo.addAll(r.items)
        toast(if (n == 1) tr("Saved") else tr("Saved {0} items", n))
        relluma.previews.start()
    }

    fun fetchPreviews() = relluma.previews.start()

    // ---------- backup & restore ----------
    val backupBusy = MutableStateFlow(false)

    fun backup(out: Uri) {
        if (backupBusy.value) return
        backupBusy.value = true
        viewModelScope.launch {
            try {
                val n = withContext(Dispatchers.IO) { BackupManager.backup(relluma, relluma.db, prefs, out) }
                toast(tr("Backup saved: {0} items", n))
            } catch (e: Exception) {
                toast(tr("Backup failed: {0}", e.message ?: tr("unknown error")))
            } finally {
                backupBusy.value = false
            }
        }
    }

    fun restore(uri: Uri) {
        if (backupBusy.value) return
        backupBusy.value = true
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { BackupManager.restore(relluma, relluma.db, prefs, uri) }
                repo.reload()
                // Settings may have come from the backup.
                theme.value = prefs.theme
                themeMode.value = prefs.themeMode
                viewMode.value = prefs.viewMode
                sort.value = prefs.sortMode
                toast(r.summary())
                relluma.previews.start()
            } catch (e: Exception) {
                toast(e.message ?: tr("Restore failed"))
            } finally {
                backupBusy.value = false
            }
        }
    }

    fun refreshPreview(item: Item) = viewModelScope.launch {
        withContext(Dispatchers.IO) { ThumbCache.delete(item.thumbnail) }
        repo.update(
            item.copy(
                title = if (item.titleByUser) item.title else null,
                description = null,
                thumbnail = null,
                previewState = Item.PREVIEW_PENDING,
            )
        )
        relluma.previews.start()
        toast(tr("Refreshing preview…"))
    }

    // ---------- tag management ----------
    val tagsGrid = MutableStateFlow(prefs.tagsGrid)
    val tagsByCount = MutableStateFlow(prefs.tagsByCount)

    fun setTagsGrid(grid: Boolean) {
        tagsGrid.value = grid
        prefs.tagsGrid = grid
    }

    fun setTagsByCount(byCount: Boolean) {
        tagsByCount.value = byCount
        prefs.tagsByCount = byCount
    }

    private fun tagExists(name: String, except: String? = null) =
        repo.tags.value.any { it.name.equals(name, ignoreCase = true) && !it.name.equals(except, ignoreCase = true) }

    fun createTag(raw: String, color: Long) = viewModelScope.launch {
        val name = Item.cleanTag(raw)
        if (name.isEmpty()) return@launch
        if (repo.addTag(name, color)) toast(tr("Tag \"{0}\" created", name)) else toast(tr("\"{0}\" already exists", name))
    }

    fun renameTag(old: String, raw: String) = viewModelScope.launch {
        val name = Item.cleanTag(raw)
        if (name.isEmpty() || name == old) return@launch
        val merging = tagExists(name, except = old)
        val n = repo.mergeTags(listOf(old), name)
        if (filters.value.tag.equals(old, ignoreCase = true)) setTag(name)
        toast(if (merging) tr("Merged into \"{0}\" · {1} items", name, n) else tr("Renamed · {0} items updated", n))
    }

    fun mergeTags(sources: List<String>, rawTarget: String) = viewModelScope.launch {
        val target = Item.cleanTag(rawTarget)
        if (target.isEmpty() || sources.isEmpty()) return@launch
        val n = repo.mergeTags(sources, target)
        if (sources.any { it.equals(filters.value.tag, ignoreCase = true) }) setTag(target)
        toast(tr("Merged {0} tags into \"{1}\" · {2} items", sources.size, target, n))
    }

    fun deleteTags(names: Collection<String>) = viewModelScope.launch {
        val n = repo.deleteTags(names)
        if (names.any { it.equals(filters.value.tag, ignoreCase = true) }) setTag(null)
        toast(if (names.size == 1) tr("Tag deleted · removed from {0} items", n) else tr("{0} tags deleted · {1} items updated", names.size, n))
    }

    fun setTagColor(name: String, color: Long) = viewModelScope.launch { repo.setTagColor(name, color) }

    // ---------- collections ----------
    fun showCollection(id: Long) {
        filters.value = Filters(collectionId = id)
        screen = Screen.Home
    }

    fun clearCollectionFilter() = filters.update { it.copy(collectionId = null) }

    fun createCollection(raw: String, itemIds: Collection<Long> = emptyList()) = viewModelScope.launch {
        val name = raw.trim().take(60)
        if (name.isEmpty()) return@launch
        repo.createCollection(name, itemIds)
        toast(if (itemIds.isEmpty()) tr("Collection \"{0}\" created", name) else tr("Added to \"{0}\"", name))
    }

    fun renameCollection(id: Long, raw: String) = viewModelScope.launch {
        val name = raw.trim().take(60)
        if (name.isNotEmpty()) repo.renameCollection(id, name)
    }

    fun deleteCollection(id: Long) = viewModelScope.launch {
        repo.deleteCollection(id)
        if (filters.value.collectionId == id) clearCollectionFilter()
        toast(tr("Collection deleted · items kept"))
    }

    fun setInCollection(itemIds: Collection<Long>, collectionId: Long, add: Boolean) = viewModelScope.launch {
        repo.setInCollection(itemIds, collectionId, add)
    }

    // ---------- watch-later queue ----------
    /** Item ids in the queue, fixed when the queue is opened (oldest saved first). */
    var queue: List<Long> by mutableStateOf(emptyList())
        private set
    var queuePos: Int by mutableStateOf(0)
        private set

    fun openQueue() {
        queue = repo.items.value.filter { it.status == Status.WATCH_LATER }.sortedBy { it.savedAt }.map { it.id }
        queuePos = 0
        screen = Screen.Queue
    }

    fun queueNext() {
        if (queuePos < queue.size) queuePos++
    }

    fun queuePrevious() {
        if (queuePos > 0) queuePos--
    }

    fun setStatusQuietly(id: Long, status: Status) = viewModelScope.launch {
        repo.items.value.firstOrNull { it.id == id }?.let { repo.update(it.copy(status = status)) }
    }

    fun retryFailedPreviews() = viewModelScope.launch {
        val n = withContext(Dispatchers.IO) { relluma.db.resetFailedPreviews() }
        toast(tr("Retrying {0} previews", n))
        relluma.previews.start()
    }
}

// ---------- pure helpers ----------

private fun haystack(i: Item): String =
    listOfNotNull(i.title, i.description, i.note, i.rawText, i.url, i.source.label, i.tags.joinToString(" "))
        .joinToString(" ").lowercase()

private fun buildState(
    items: List<Item>,
    f: Filters,
    s: SortMode,
    loaded: Boolean,
    meta: Meta,
): UiState {
    val tagRows = meta.tags
    val inCollection: Set<Long>? = f.collectionId?.let { meta.memberships[it].orEmpty().toSet() }
    val dup = items.mapNotNull { it.normUrl }.groupingBy { it }.eachCount().filterValues { it > 1 }
    val countByTag = items.flatMap { it.tags.map { t -> t.lowercase() } }.groupingBy { it }.eachCount()
    val tagInfos = tagRows
        .map { TagInfo(it.name, it.color, countByTag[it.name.lowercase()] ?: 0) }
        .sortedBy { it.name.lowercase() }
    val tagCounts = tagInfos.map { it.name to it.count }
    val sourceCounts = items.groupingBy { it.source }.eachCount()
    val terms = f.query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val tag = f.tag
    val status = f.status
    val range = f.dateRange

    val filtered = items.filter { item ->
        (f.sources.isEmpty() || item.source in f.sources) &&
            (tag == null || item.tags.any { it.equals(tag, ignoreCase = true) }) &&
            (!f.untagged || item.tags.isEmpty()) &&
            (!f.favorites || item.favorite) &&
            (inCollection == null || item.id in inCollection) &&
            (status == null || item.status == status) &&
            (!f.finished || item.status == Status.WATCHED || item.status == Status.DONE) &&
            (range == null || item.savedAt in range.from..range.to) &&
            (!f.duplicatesOnly || (item.normUrl != null && dup.containsKey(item.normUrl))) &&
            (terms.isEmpty() || haystack(item).let { h -> terms.all { t -> h.contains(t) } })
    }

    val sorted = when (s) {
        SortMode.NEWEST -> filtered.sortedByDescending { it.savedAt }
        SortMode.OLDEST -> filtered.sortedBy { it.savedAt }
        SortMode.AZ -> filtered.sortedWith(compareBy<Item, String>(String.CASE_INSENSITIVE_ORDER) { it.displayTitle })
        SortMode.ZA -> filtered.sortedWith(compareByDescending<Item, String>(String.CASE_INSENSITIVE_ORDER) { it.displayTitle })
        SortMode.TAG -> filtered.sortedWith(
            compareBy<Item>({ it.primaryTag == null }, { it.primaryTag?.lowercase() })
                .thenByDescending { it.savedAt }
        )
    }

    val rows = ArrayList<GridRow>(sorted.size + 24)
    // With no filters, pinned items sit in their own section at the very top.
    val pinnedFirst = !f.active && sorted.any { it.pinned }
    if (pinnedFirst) {
        rows.add(GridRow.Header("pinned", tr("Pinned")))
        sorted.filter { it.pinned }.forEach { rows.add(GridRow.Entry(it, it.normUrl?.let { n -> dup[n] } ?: 1)) }
    }
    var lastHeader: String? = null
    var headerIndex = 0
    for (item in sorted) {
        if (pinnedFirst && item.pinned) continue
        val header = when (s) {
            SortMode.NEWEST, SortMode.OLDEST -> Fmt.month(item.savedAt)
            SortMode.TAG -> item.primaryTag ?: tr("Untagged")
            SortMode.AZ, SortMode.ZA -> null
        }
        if (header != null && header != lastHeader) {
            rows.add(GridRow.Header("h${headerIndex++}", header))
            lastHeader = header
        }
        rows.add(GridRow.Entry(item, item.normUrl?.let { dup[it] } ?: 1))
    }

    return UiState(
        rows = rows,
        total = items.size,
        shown = sorted.size,
        tags = tagCounts,
        sourceCounts = sourceCounts,
        dupCounts = dup,
        failedPreviews = items.count { it.previewState == Item.PREVIEW_FAILED },
        loaded = loaded,
        tagInfos = tagInfos,
        untaggedCount = items.count { it.tags.isEmpty() },
        tagColors = tagRows.associate { it.name.lowercase() to it.color },
        collections = run {
            val byId = items.associateBy { it.id }
            meta.collections.sortedBy { it.name.lowercase() }.map { c ->
                val members = meta.memberships[c.id].orEmpty().mapNotNull { byId[it] }
                CollectionInfo(c.id, c.name, members.size, members.take(4))
            }
        },
        itemCollections = HashMap<Long, MutableSet<Long>>().also { map ->
            meta.memberships.forEach { (cid, ids) -> ids.forEach { map.getOrPut(it) { HashSet() }.add(cid) } }
        },
        watchLaterCount = items.count { it.status == Status.WATCH_LATER },
    )
}

private fun pickRediscover(items: List<Item>, n: Int): Item? {
    if (items.isEmpty()) return null
    val pool = items.filter { it.status != Status.DONE }.ifEmpty { items }.sortedBy { it.id }
    val seed = LocalDate.now().toEpochDay() * 1_000 + n
    return pool[Random(seed).nextInt(pool.size)]
}
