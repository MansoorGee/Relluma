@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.LabelOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.InputChip
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Insights
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.SortMode
import com.mmstudio.relluma.data.Source
import com.mmstudio.relluma.data.Status
import com.mmstudio.relluma.data.ViewMode
import com.mmstudio.relluma.share.ShareUtil
import com.mmstudio.relluma.util.Fmt

private val IMPORT_TYPES = arrayOf("text/plain", "application/zip", "*/*")

@Composable
fun HomeScreen(vm: MainViewModel, gridState: LazyGridState, snackbar: SnackbarHostState) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val viewMode by vm.viewMode.collectAsStateWithLifecycle()
    val selection by vm.selection.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    val progress by vm.previewProgress.collectAsStateWithLifecycle()
    val rediscover by vm.rediscover.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showAdd by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showBulkTag by remember { mutableStateOf(false) }
    var showRangePicker by remember { mutableStateOf(false) }
    var menuId by remember { mutableStateOf<Long?>(null) }
    var editId by remember { mutableStateOf<Long?>(null) }
    var deleteId by remember { mutableStateOf<Long?>(null) }
    var collectionFor by remember { mutableStateOf<List<Long>?>(null) }

    // Tap = open the link (Instagram, YouTube…). Notes have no link, so they open their page.
    val openItem: (Item) -> Unit = { item ->
        if (item.url != null || item.localPath != null) ShareUtil.open(context, item) else vm.openDetail(item.id)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.importUris(uris)
    }
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(vm.searchFocus) {
        if (vm.searchFocus > 0) runCatching { searchFocus.requestFocus() }
    }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { vm.setQuery(it) }
    }
    val selecting = selection.isNotEmpty()
    BackHandler(enabled = selecting) { vm.clearSelection() }
    BackHandler(enabled = !selecting && vm.returnToDashboard) { vm.backToDashboard() }

    Scaffold(
        topBar = {
            if (selecting) {
                SelectionBar(
                    count = selection.size,
                    onClose = vm::clearSelection,
                    onSelectAll = vm::selectAll,
                    onTag = { showBulkTag = true },
                    onShare = { vm.shareSelected(context) },
                    onDelete = { confirmDelete = true },
                    onStatus = { s -> vm.setStatusFor(selection, s) },
                    onPin = { on -> vm.setPinned(selection, on) },
                    onFavorite = { on -> vm.setFavorite(selection, on) },
                    onCollection = { collectionFor = selection.toList() },
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(tr("Relluma"), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            Text(
                                if (filters.active) tr("{0} of {1} items", ui.shown, ui.total) else "${ui.total} items",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    },
                    actions = {
                        BarButton(Icons.Filled.Insights, tr("Dashboard"), vm::openDashboard)
                        BarButton(Icons.Filled.CollectionsBookmark, tr("Collections"), vm::openCollections)
                        BarButton(Icons.AutoMirrored.Filled.Label, tr("Tags"), vm::openTags)
                        ViewSortMenu(viewMode, vm::setViewMode, sort, vm::setSort, vm::openSettings)
                    },
                )
            }
        },
        floatingActionButton = {
            if (!selecting) {
                ExtendedFloatingActionButton(
                    text = { Text(tr("Add")) },
                    icon = { Icon(Icons.Filled.Add, null) },
                    onClick = { showAdd = true },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SearchField(filters.query, vm::setQuery, onVoice = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, tr("Search Relluma"))
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, com.mmstudio.relluma.i18n.I18n.locale.toLanguageTag())
                try {
                    voiceLauncher.launch(intent)
                } catch (e: ActivityNotFoundException) {
                    vm.toast(tr("Voice search isn't available on this phone"))
                }
            }, focus = searchFocus)
            FilterRow(
                ui = ui,
                filters = filters,
                vm = vm,
                onCustomRange = { showRangePicker = true },
            )
            if (importing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            progress?.let { (done, total) ->
                Text(
                    tr("Fetching previews… {0} / {1}", done, total),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            when {
                !ui.loaded -> Unit
                ui.total == 0 -> EmptyState(
                    onImport = { picker.launch(IMPORT_TYPES) },
                    onAdd = { showAdd = true },
                )
                ui.rows.isEmpty() -> NoResults(onClear = vm::clearFilters)
                else -> ItemGrid(
                    vm = vm,
                    ui = ui,
                    viewMode = viewMode,
                    gridState = gridState,
                    selection = selection,
                    rediscover = if (!filters.active && !selecting) rediscover else null,
                    onOpen = openItem,
                    onMenu = { menuId = it.id },
                )
            }
        }
    }

    if (showAdd) {
        AddDialog(
            onDismiss = { showAdd = false },
            onSave = { vm.addManual(it); showAdd = false },
            onImport = { showAdd = false; picker.launch(IMPORT_TYPES) },
        )
    }
    if (confirmDelete) {
        val n = selection.size
        ConfirmDialog(
            title = if (n == 1) tr("Delete 1 item?") else tr("Delete {0} items?", n),
            message = tr("They'll be removed from Relluma. Your WhatsApp chat isn't touched."),
            confirmLabel = tr("Delete"),
            onDismiss = { confirmDelete = false },
            onConfirm = { vm.delete(selection); confirmDelete = false },
        )
    }
    if (showBulkTag) {
        val sel = selection
        val existing = vm.repo.items.value.filter { it.id in sel }.flatMap { it.tags }.distinct().sorted()
        BulkTagDialog(
            count = sel.size,
            existingOnSelection = existing,
            allTags = ui.tags.map { it.first },
            onDismiss = { showBulkTag = false },
            onAdd = { vm.addTags(sel, it); showBulkTag = false },
            onRemove = { vm.removeTag(sel, it) },
        )
    }
    val allItems by vm.repo.items.collectAsStateWithLifecycle()
    menuId?.let { id ->
        val item = allItems.firstOrNull { it.id == id }
        if (item == null) {
            menuId = null
        } else {
            ItemActionsSheet(
                item = item,
                onDismiss = { menuId = null },
                onOpen = { menuId = null; openItem(item) },
                onEdit = { menuId = null; editId = item.id },
                onDetails = { menuId = null; vm.openDetail(item.id) },
                onCollection = { menuId = null; collectionFor = listOf(item.id) },
                onShare = { menuId = null; vm.share(context, listOf(item)) },
                onStatus = { s -> vm.update(item.copy(status = s)) },
                onPin = { menuId = null; vm.setPinned(listOf(item.id), !item.pinned) },
                onFavorite = { menuId = null; vm.setFavorite(listOf(item.id), !item.favorite) },
                onSelect = { menuId = null; vm.toggleSelect(item.id) },
                onDelete = { menuId = null; deleteId = item.id },
            )
        }
    }
    editId?.let { id ->
        val item = allItems.firstOrNull { it.id == id }
        if (item == null) {
            editId = null
        } else {
            EditItemDialog(
                item = item,
                allTags = ui.tags.map { it.first },
                onDismiss = { editId = null },
                onSave = { vm.update(it); editId = null },
            )
        }
    }
    collectionFor?.let { ids ->
        AddToCollectionDialog(
            itemIds = ids,
            collections = ui.collections,
            itemCollections = ui.itemCollections,
            onToggle = { cid, add -> vm.setInCollection(ids, cid, add) },
            onCreate = { name -> vm.createCollection(name, ids) },
            onDismiss = { collectionFor = null },
        )
    }
    deleteId?.let { id ->
        ConfirmDialog(
            title = tr("Delete this item?"),
            message = tr("It will be removed from Relluma. Your WhatsApp chat isn't touched."),
            confirmLabel = tr("Delete"),
            onDismiss = { deleteId = null },
            onConfirm = { deleteId = null; vm.delete(listOf(id)) },
        )
    }

    if (showRangePicker) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedStartDateMillis != null,
                    onClick = {
                        val s = state.selectedStartDateMillis
                        if (s != null) vm.setCustomRange(s, state.selectedEndDateMillis ?: s)
                        showRangePicker = false
                    },
                ) { Text(tr("Apply")) }
            },
            dismissButton = { TextButton(onClick = { showRangePicker = false }) { Text(tr("Cancel")) } },
        ) {
            DateRangePicker(state = state, modifier = Modifier.weight(1f), title = {
                Text(tr("Saved between"), Modifier.padding(start = 24.dp, top = 16.dp))
            })
        }
    }
}

// ---------------- top bars ----------------

@Composable
private fun SelectionBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onTag: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onStatus: (Status) -> Unit,
    onPin: (Boolean) -> Unit,
    onFavorite: (Boolean) -> Unit,
    onCollection: () -> Unit,
) {
    var more by remember { mutableStateOf(false) }
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, tr("Cancel selection")) } },
        title = { Text("$count selected") },
        actions = {
            IconButton(onClick = onSelectAll) { Icon(Icons.Filled.SelectAll, tr("Select all")) }
            IconButton(onClick = onTag) { Icon(Icons.AutoMirrored.Filled.Label, tr("Tag")) }
            IconButton(onClick = onShare) { Icon(Icons.Filled.Share, tr("Share")) }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, tr("Delete")) }
            Box {
                IconButton(onClick = { more = true }) { Icon(Icons.Filled.MoreVert, tr("More")) }
                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    Status.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(if (s == Status.NONE) tr("Clear status") else tr("Mark as {0}", s.label)) },
                            leadingIcon = { s.icon()?.let { Icon(it, null) } },
                            onClick = { onStatus(s); more = false },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text(tr("Pin to top")) }, leadingIcon = { Icon(Icons.Filled.PushPin, null) },
                        onClick = { onPin(true); more = false })
                    DropdownMenuItem(text = { Text(tr("Unpin")) }, leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                        onClick = { onPin(false); more = false })
                    DropdownMenuItem(text = { Text(tr("Add to favourites")) }, leadingIcon = { Icon(Icons.Filled.Star, null) },
                        onClick = { onFavorite(true); more = false })
                    DropdownMenuItem(text = { Text(tr("Remove from favourites")) }, leadingIcon = { Icon(Icons.Outlined.StarBorder, null) },
                        onClick = { onFavorite(false); more = false })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text(tr("Add to collection…")) }, leadingIcon = { Icon(Icons.Filled.CollectionsBookmark, null) },
                        onClick = { onCollection(); more = false })
                }
            }
        },
    )
}

/** A top-bar button with Android's standard 48dp touch target and 24dp icon. */
@Composable
private fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, label) }
}

/** The "⋮" menu: how items are shown (list or grid), how they're sorted, and Settings. */
@Composable
private fun ViewSortMenu(
    mode: ViewMode,
    onView: (ViewMode) -> Unit,
    sort: SortMode,
    onSort: (SortMode) -> Unit,
    onSettings: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        BarButton(Icons.Filled.MoreVert, tr("More options")) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuHeading(tr("View"))
            ViewMode.entries.forEach { m ->
                DropdownMenuItem(
                    text = { Text(m.label) },
                    leadingIcon = { Icon(m.icon(), null) },
                    trailingIcon = { if (m == mode) Icon(Icons.Filled.Check, null) },
                    onClick = { onView(m); open = false },
                )
            }
            HorizontalDivider()
            MenuHeading(tr("Sort by"))
            SortMode.entries.forEach { s ->
                DropdownMenuItem(
                    text = { Text(s.label) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, null) },
                    trailingIcon = { if (s == sort) Icon(Icons.Filled.Check, null) },
                    onClick = { onSort(s); open = false },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(tr("Settings")) },
                leadingIcon = { Icon(Icons.Filled.Settings, null) },
                onClick = { open = false; onSettings() },
            )
        }
    }
}

@Composable
private fun MenuHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

// ---------------- search & filters ----------------

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, onVoice: () -> Unit, focus: FocusRequester) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(focus),
        placeholder = { Text(tr("Search titles, captions, notes, tags")) },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Close, tr("Clear search")) }
            } else {
                IconButton(onClick = onVoice) { Icon(Icons.Filled.Mic, tr("Voice search"), tint = MaterialTheme.colorScheme.primary) }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
    )
}

@Composable
private fun DropChip(label: String, selected: Boolean, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { open = true },
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp)) },
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.heightIn(max = 420.dp),
        ) {
            content(this) { open = false }
        }
    }
}

@Composable
private fun FilterRow(ui: UiState, filters: Filters, vm: MainViewModel, onCustomRange: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Active collection
        filters.collectionId?.let { cid ->
            val name = ui.collections.firstOrNull { it.id == cid }?.name ?: tr("Collection")
            InputChip(
                selected = true,
                onClick = vm::clearCollectionFilter,
                label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.CollectionsBookmark, null, Modifier.size(16.dp)) },
                trailingIcon = { Icon(Icons.Filled.Close, tr("Leave collection"), Modifier.size(16.dp)) },
            )
        }

        // Watched or done (opened from the Dashboard)
        if (filters.finished) {
            InputChip(
                selected = true,
                onClick = vm::clearFinished,
                label = { Text(tr("Watched or done")) },
                leadingIcon = { Icon(Icons.Filled.DoneAll, null, Modifier.size(16.dp)) },
                trailingIcon = { Icon(Icons.Filled.Close, tr("Clear"), Modifier.size(16.dp)) },
            )
        }

        // Watch-later queue
        if (ui.watchLaterCount > 0) {
            AssistChip(
                onClick = vm::openQueue,
                label = { Text(tr("Watch later ({0})", ui.watchLaterCount)) },
                leadingIcon = { Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp)) },
            )
        }

        // Source
        val srcLabel = when (filters.sources.size) {
            0 -> tr("Source")
            1 -> filters.sources.first().label
            else -> "${filters.sources.size} sources"
        }
        DropChip(srcLabel, filters.sources.isNotEmpty()) { close ->
            DropdownMenuItem(text = { Text(tr("All sources")) }, onClick = { vm.clearSources(); close() })
            HorizontalDivider()
            Source.entries.filter { (ui.sourceCounts[it] ?: 0) > 0 }.forEach { s ->
                DropdownMenuItem(
                    text = { Text("${s.label}  (${ui.sourceCounts[s] ?: 0})") },
                    leadingIcon = { Icon(s.icon(), null, tint = s.color()) },
                    trailingIcon = { if (s in filters.sources) Icon(Icons.Filled.Check, null) },
                    onClick = { vm.toggleSource(s) },
                )
            }
        }

        // Tag
        val tagLabel = when {
            filters.untagged -> tr("Untagged")
            filters.tag != null -> "#${filters.tag}"
            else -> tr("Tag")
        }
        DropChip(tagLabel, filters.tag != null || filters.untagged) { close ->
            DropdownMenuItem(
                text = { Text(tr("Any tag")) },
                trailingIcon = { if (filters.tag == null && !filters.untagged) Icon(Icons.Filled.Check, null) },
                onClick = { vm.setTag(null); close() },
            )
            DropdownMenuItem(
                text = { Text(tr("Untagged  ({0})", ui.untaggedCount)) },
                leadingIcon = { Icon(Icons.Filled.LabelOff, null) },
                trailingIcon = { if (filters.untagged) Icon(Icons.Filled.Check, null) },
                onClick = { vm.setUntagged(); close() },
            )
            HorizontalDivider()
            if (ui.tagInfos.isEmpty()) {
                Text(
                    tr("No tags yet. Long-press items to tag them."),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            ui.tagInfos.forEach { t ->
                DropdownMenuItem(
                    text = { Text("#${t.name}  (${t.count})") },
                    leadingIcon = {
                        Box(Modifier.size(10.dp).background(Color(t.color), RoundedCornerShape(50)))
                    },
                    trailingIcon = { if (t.name.equals(filters.tag, ignoreCase = true)) Icon(Icons.Filled.Check, null) },
                    onClick = { vm.setTag(t.name); close() },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(tr("Manage tags…")) },
                leadingIcon = { Icon(Icons.Filled.Tune, null) },
                onClick = { close(); vm.openTags() },
            )
        }

        // Status
        DropChip(filters.status?.label ?: tr("Status"), filters.status != null) { close ->
            DropdownMenuItem(text = { Text(tr("Any status")) }, onClick = { vm.setStatus(null); close() })
            Status.entries.forEach { s ->
                DropdownMenuItem(
                    text = { Text(s.label) },
                    leadingIcon = { s.icon()?.let { Icon(it, null) } },
                    trailingIcon = { if (s == filters.status) Icon(Icons.Filled.Check, null) },
                    onClick = { vm.setStatus(s); close() },
                )
            }
        }

        // Date
        DropChip(filters.dateRange?.label ?: tr("Date saved"), filters.dateRange != null) { close ->
            DropdownMenuItem(text = { Text(tr("Any time")) }, onClick = { vm.setDatePreset(null); close() })
            DatePreset.entries.forEach { p ->
                DropdownMenuItem(
                    text = { Text(p.label) },
                    trailingIcon = { if (filters.dateRange?.label == p.label) Icon(Icons.Filled.Check, null) },
                    onClick = { vm.setDatePreset(p); close() },
                )
            }
            DropdownMenuItem(text = { Text(tr("Custom range…")) }, onClick = { close(); onCustomRange() })
        }

        // Favourites
        FilterChip(
            selected = filters.favorites,
            onClick = vm::toggleFavorites,
            label = { Text(tr("Favourites")) },
            leadingIcon = { Icon(if (filters.favorites) Icons.Filled.Star else Icons.Outlined.StarBorder, null, Modifier.size(16.dp)) },
        )

        // Duplicates
        if (ui.dupCounts.isNotEmpty() || filters.duplicatesOnly) {
            FilterChip(
                selected = filters.duplicatesOnly,
                onClick = vm::toggleDuplicates,
                label = { Text(tr("Duplicates")) },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp)) },
            )
        }

        if (filters.active) {
            TextButton(onClick = vm::clearFilters) { Text(tr("Clear all")) }
        }
    }
}

// ---------------- grid / list ----------------

@Composable
private fun ItemGrid(
    vm: MainViewModel,
    ui: UiState,
    viewMode: ViewMode,
    gridState: LazyGridState,
    selection: Set<Long>,
    rediscover: Item?,
    onOpen: (Item) -> Unit,
    onMenu: (Item) -> Unit,
) {
    val selecting = selection.isNotEmpty()
    LazyVerticalGrid(
        columns = GridCells.Fixed(viewMode.columns),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 100.dp),
        horizontalArrangement = Arrangement.spacedBy(if (viewMode == ViewMode.GRID4) 6.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (viewMode == ViewMode.LIST) 8.dp else 10.dp),
    ) {
        if (rediscover != null) {
            item(key = "rediscover", span = { GridItemSpan(maxLineSpan) }) {
                RediscoverCard(
                    item = rediscover,
                    onOpen = { onOpen(rediscover) },
                    onLong = { onMenu(rediscover) },
                    onShuffle = vm::shuffleRediscover,
                )
            }
        }
        items(
            ui.rows,
            key = { r ->
                when (r) {
                    is GridRow.Header -> r.key
                    is GridRow.Entry -> r.item.id
                }
            },
            span = { r -> if (r is GridRow.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { r -> if (r is GridRow.Header) 0 else 1 },
        ) { r ->
            when (r) {
                is GridRow.Header -> SectionHeader(r.title)
                is GridRow.Entry -> {
                    val item = r.item
                    val id = item.id
                    val selected = id in selection
                    val onClick = { if (selecting) vm.toggleSelect(id) else onOpen(item) }
                    val onLong = { if (selecting) vm.toggleSelect(id) else onMenu(item) }
                    if (viewMode == ViewMode.LIST) {
                        ListRow(r.item, r.dupCount, selected, onClick, onLong)
                    } else {
                        GridTile(r.item, r.dupCount, selected, viewMode.columns, onClick, onLong)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun ListRow(
    item: Item,
    dupCount: Int,
    selected: Boolean,
    onClick: () -> Unit,
    onLong: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clip(shape).combinedClickable(onClick = onClick, onLongClick = onLong),
    ) {
        Row(Modifier.padding(10.dp)) {
            Box(Modifier.size(78.dp).clip(RoundedCornerShape(10.dp))) {
                Thumb(item, Modifier.fillMaxSize())
                if (selected) SelectedMark(Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                item.summary?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SourceBadge(item.source)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        Fmt.full(item.savedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.pinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.PushPin, tr("Pinned"), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    }
                    if (item.favorite) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.Star, tr("Favourite"), tint = Color(0xFFF5B700), modifier = Modifier.size(15.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                ItemPills(item, dupCount)
            }
        }
    }
}

@Composable
private fun GridTile(
    item: Item,
    dupCount: Int,
    selected: Boolean,
    columns: Int,
    onClick: () -> Unit,
    onLong: () -> Unit,
) {
    val small = columns >= 4
    val shape = RoundedCornerShape(if (small) 8.dp else 12.dp)
    Column(Modifier.clip(shape).combinedClickable(onClick = onClick, onLongClick = onLong)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(shape)) {
            Thumb(item, Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.TopStart).padding(4.dp)) {
                SourceDot(item.source, if (small) 16.dp else 20.dp)
            }
            if (dupCount > 1) {
                Text(
                    "×$dupCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .background(Color(0xCC000000), RoundedCornerShape(50))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            val statusIcon = item.status.icon()
            if (statusIcon != null || item.tags.isNotEmpty() || item.favorite || item.pinned) {
                Row(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color(0xCC000000), RoundedCornerShape(50))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.pinned) Icon(Icons.Filled.PushPin, tr("Pinned"), tint = Color.White, modifier = Modifier.size(12.dp))
                    if (item.favorite) Icon(Icons.Filled.Star, tr("Favourite"), tint = Color(0xFFF5B700), modifier = Modifier.size(12.dp))
                    if (statusIcon != null) Icon(statusIcon, item.status.label, tint = Color.White, modifier = Modifier.size(12.dp))
                    if (item.tags.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Label, null, tint = Color.White, modifier = Modifier.size(12.dp))
                        if (!small) Text(" ${item.tags.size}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
            if (selected) SelectedMark(Modifier.fillMaxSize())
        }
        Text(
            item.displayTitle,
            style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
        Text(
            if (small) Fmt.short(item.savedAt) else Fmt.shortTime(item.savedAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 2.dp),
        )
    }
}

@Composable
private fun RediscoverCard(item: Item, onOpen: () -> Unit, onLong: () -> Unit, onShuffle: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth().clip(shape).combinedClickable(onClick = onOpen, onLongClick = onLong),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(item, Modifier.size(60.dp).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "REDISCOVER",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    item.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    tr("Saved {0}", Fmt.full(item.savedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.75f),
                )
            }
            IconButton(onClick = onShuffle) {
                Icon(Icons.Filled.Shuffle, tr("Show another"), tint = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
    }
}

// ---------------- empty states ----------------

@Composable
private fun EmptyState(onImport: () -> Unit, onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.Bookmarks, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text(tr("Welcome to Relluma"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            tr("Rediscover what matters."),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            tr("1. In WhatsApp, open your chat with yourself\n") +
                tr("2. Tap ⋮ → More → Export chat\n") +
                tr("3. Choose \"Save to Relluma\" in the share list\n") +
                tr("    (or save the file and tap Import below)\n\n") +
                tr("From now on, use Share → Save to Relluma in Instagram, YouTube or Facebook.\n\n") +
                tr("Tip: tap an item to open it, long-press it to edit, tag, share or delete."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onImport) {
            Icon(Icons.Filled.UploadFile, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(tr("Import WhatsApp export"))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onAdd) { Text(tr("Add a link or note")) }
    }
}

@Composable
private fun NoResults(onClear: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(tr("Nothing matches"), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            tr("Try other words or remove a filter."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onClear) { Text(tr("Clear filters")) }
    }
}
