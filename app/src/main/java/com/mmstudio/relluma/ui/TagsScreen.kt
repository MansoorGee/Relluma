@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LabelOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.TagColors

private const val CELL_NEW = "__new__"
private const val CELL_UNTAGGED = "__untagged__"

@Composable
fun TagsScreen(vm: MainViewModel, snackbar: SnackbarHostState) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val grid by vm.tagsGrid.collectAsStateWithLifecycle()
    val byCount by vm.tagsByCount.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var selection by remember { mutableStateOf(setOf<String>()) }
    var showNew by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<TagInfo?>(null) }
    var colouring by remember { mutableStateOf<TagInfo?>(null) }
    var deleting by remember { mutableStateOf<List<String>?>(null) }
    var merging by remember { mutableStateOf<List<String>?>(null) }

    val selecting = selection.isNotEmpty()
    BackHandler { if (selecting) selection = emptySet() else vm.back() }

    val tags = remember(ui.tagInfos, query, byCount) {
        ui.tagInfos
            .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
            .let { list ->
                if (byCount) list.sortedWith(compareByDescending<TagInfo> { it.count }.thenBy { it.name.lowercase() })
                else list.sortedBy { it.name.lowercase() }
            }
    }
    val counts = ui.tagInfos.associate { it.name to it.count }
    fun toggle(name: String) {
        selection = if (name in selection) selection - name else selection + name
    }

    Scaffold(
        topBar = {
            if (selecting) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    navigationIcon = { IconButton(onClick = { selection = emptySet() }) { Icon(Icons.Filled.Close, tr("Cancel selection")) } },
                    title = { Text("${selection.size} selected") },
                    actions = {
                        IconButton(onClick = { selection = tags.map { it.name }.toSet() }) { Icon(Icons.Filled.SelectAll, tr("Select all")) }
                        IconButton(onClick = { merging = selection.toList() }, enabled = selection.size >= 2) {
                            Icon(Icons.Filled.CallMerge, tr("Merge"))
                        }
                        IconButton(onClick = { deleting = selection.toList() }) { Icon(Icons.Filled.Delete, tr("Delete")) }
                    },
                )
            } else {
                TopAppBar(
                    navigationIcon = { IconButton(onClick = vm::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                    title = {
                        Column {
                            Text(tr("Tags"), fontWeight = FontWeight.Bold)
                            Text(
                                tr("{0} tags · {1} items", ui.tagInfos.size, ui.total),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { vm.setTagsGrid(!grid) }) {
                            Icon(
                                if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                                if (grid) tr("Show as list") else tr("Show as grid"),
                            )
                        }
                        Box {
                            var open by remember { mutableStateOf(false) }
                            IconButton(onClick = { open = true }) { Icon(Icons.AutoMirrored.Filled.Sort, tr("Sort tags")) }
                            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                                DropdownMenuItem(
                                    text = { Text(tr("Most used")) },
                                    trailingIcon = { if (byCount) Icon(Icons.Filled.Check, null) },
                                    onClick = { vm.setTagsByCount(true); open = false },
                                )
                                DropdownMenuItem(
                                    text = { Text("A → Z") },
                                    trailingIcon = { if (!byCount) Icon(Icons.Filled.Check, null) },
                                    onClick = { vm.setTagsByCount(false); open = false },
                                )
                            }
                        }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = { Text(tr("Search tags")) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, tr("Clear search")) }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
            )
            val cells: List<String> = buildList {
                if (!selecting && query.isBlank()) add(CELL_NEW)
                tags.forEach { add(it.name) }
                if (!selecting && query.isBlank()) add(CELL_UNTAGGED)
            }
            val byName = tags.associateBy { it.name }
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (grid) 2 else 1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(if (grid) 10.dp else 6.dp),
            ) {
                items(cells, key = { it }) { cell ->
                    when (cell) {
                        CELL_NEW -> NewTagCell(grid) { showNew = true }
                        CELL_UNTAGGED -> UntaggedCell(grid, ui.untaggedCount) { vm.showUntagged() }
                        else -> {
                            val t = byName[cell] ?: return@items
                            TagCell(
                                tag = t,
                                grid = grid,
                                selected = t.name in selection,
                                onClick = { if (selecting) toggle(t.name) else vm.showTag(t.name) },
                                onLong = { toggle(t.name) },
                                onRename = { renaming = t },
                                onColour = { colouring = t },
                                onMerge = { merging = listOf(t.name) },
                                onDelete = { deleting = listOf(t.name) },
                            )
                        }
                    }
                }
            }
        }
    }

    // ---------------- dialogs ----------------
    if (showNew) {
        NewTagDialog(
            existing = ui.tagInfos.map { it.name },
            onDismiss = { showNew = false },
            onCreate = { name, colour -> vm.createTag(name, colour); showNew = false },
        )
    }
    renaming?.let { t ->
        RenameTagDialog(
            tag = t,
            existing = ui.tagInfos.map { it.name },
            onDismiss = { renaming = null },
            onSave = { newName -> vm.renameTag(t.name, newName); renaming = null },
        )
    }
    colouring?.let { t ->
        AlertDialog(
            onDismissRequest = { colouring = null },
            title = { Text(tr("Colour for #{0}", t.name)) },
            text = {
                ColourPicker(selected = t.color) { c ->
                    vm.setTagColor(t.name, c)
                    colouring = null
                }
            },
            confirmButton = { TextButton(onClick = { colouring = null }) { Text(tr("Close")) } },
        )
    }
    deleting?.let { names ->
        val affected = names.sumOf { counts[it] ?: 0 }
        ConfirmDialog(
            title = if (names.size == 1) tr("Delete \"{0}\"?", names[0]) else tr("Delete {0} tags?", names.size),
            message = if (affected == 0) if (names.size == 1) tr("No items use this tag.") else tr("No items use these tags.")
            else if (affected == 1) tr("Removed from 1 item. The items stay.") else tr("Removed from {0} items. The items stay.", affected),
            confirmLabel = tr("Delete"),
            onDismiss = { deleting = null },
            onConfirm = {
                vm.deleteTags(names)
                deleting = null
                selection = emptySet()
            },
        )
    }
    merging?.let { sources ->
        MergeTagsDialog(
            sources = sources,
            allTags = ui.tagInfos,
            onDismiss = { merging = null },
            onMerge = { target ->
                val from = if (sources.size == 1) sources else sources.filterNot { it.equals(target, ignoreCase = true) } + target
                vm.mergeTags(from.distinct(), target)
                merging = null
                selection = emptySet()
            },
        )
    }
}

// ---------------- cells ----------------

@Composable
private fun NewTagCell(grid: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val mod = Modifier
        .fillMaxWidth()
        .heightIn(min = if (grid) 104.dp else 52.dp)
        .clip(shape)
        .border(1.dp, MaterialTheme.colorScheme.outline, shape)
        .clickable(onClick = onClick)
    if (grid) {
        Column(mod, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Text(tr("New tag"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        Row(mod.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(tr("New tag"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun UntaggedCell(grid: Boolean, count: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().heightIn(min = if (grid) 104.dp else 52.dp).clip(shape).clickable(onClick = onClick),
    ) {
        if (grid) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Icon(Icons.Filled.LabelOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(18.dp))
                Text(tr("Untagged"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("$count items", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LabelOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Text(tr("Untagged"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                CountPill(count, MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TagCell(
    tag: TagInfo,
    grid: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLong: () -> Unit,
    onRename: () -> Unit,
    onColour: () -> Unit,
    onMerge: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = Color(tag.color)
    val dark = MaterialTheme.colorScheme.background.luminanceIsDark()
    val bg = if (dark) lerp(MaterialTheme.colorScheme.background, c, 0.28f) else lerp(Color.White, c, 0.16f)
    val fg = if (dark) lerp(Color.White, c, 0.15f) else lerp(Color.Black, c, 0.45f)
    val shape = RoundedCornerShape(14.dp)
    var menu by remember { mutableStateOf(false) }

    Surface(
        shape = shape,
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (grid) 104.dp else 52.dp)
            .clip(shape)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLong),
    ) {
        val menuButton: @Composable () -> Unit = {
            Box {
                if (selected) {
                    Icon(Icons.Filled.CheckCircle, tr("Selected"), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(8.dp))
                } else {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("Options for {0}", tag.name), tint = fg) }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(tr("Rename")) }, leadingIcon = { Icon(Icons.Filled.Edit, null) },
                        onClick = { menu = false; onRename() })
                    DropdownMenuItem(text = { Text(tr("Change colour")) }, leadingIcon = { Icon(Icons.Filled.Palette, null) },
                        onClick = { menu = false; onColour() })
                    DropdownMenuItem(text = { Text(tr("Merge into…")) }, leadingIcon = { Icon(Icons.Filled.CallMerge, null) },
                        onClick = { menu = false; onMerge() })
                    DropdownMenuItem(
                        text = { Text(tr("Delete"), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
        if (grid) {
            Column(Modifier.padding(start = 12.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.padding(top = 12.dp).size(34.dp).background(c, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Label, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    menuButton()
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "#${tag.name}", color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 12.dp),
                )
                Text(
                    if (tag.count == 1) tr("1 item") else "${tag.count} items",
                    color = fg, style = MaterialTheme.typography.labelMedium,
                )
            }
        } else {
            Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).background(c, CircleShape))
                Spacer(Modifier.width(12.dp))
                Text(
                    "#${tag.name}", color = fg, style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                CountPill(tag.count, fg)
                menuButton()
            }
        }
    }
}

@Composable
private fun CountPill(count: Int, color: Color) {
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.14f)) {
        Text("$count", color = color, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp))
    }
}

private fun Color.luminanceIsDark(): Boolean = (0.299f * red + 0.587f * green + 0.114f * blue) < 0.5f

// ---------------- dialogs ----------------

@Composable
fun ColourPicker(selected: Long, onPick: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TagColors.PALETTE.forEach { col ->
            val isSel = col == selected
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(col))
                    .then(if (isSel) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                    .clickable { onPick(col) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSel) Icon(Icons.Filled.Check, tr("Selected"), tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun NewTagDialog(existing: List<String>, onDismiss: () -> Unit, onCreate: (String, Long) -> Unit) {
    var name by remember { mutableStateOf("") }
    val clean = Item.cleanTag(name)
    var colour by remember { mutableStateOf<Long?>(null) }
    val shownColour = colour ?: TagColors.auto(clean.ifEmpty { "tag" })
    val exists = clean.isNotEmpty() && existing.any { it.equals(clean, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("New tag")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text(tr("Tag name")) }, singleLine = true, isError = exists,
                    supportingText = { if (exists) Text(tr("This tag already exists")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(tr("Colour"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                ColourPicker(shownColour) { colour = it }
            }
        },
        confirmButton = {
            TextButton(enabled = clean.isNotEmpty() && !exists, onClick = { onCreate(clean, shownColour) }) { Text(tr("Create")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

@Composable
private fun RenameTagDialog(tag: TagInfo, existing: List<String>, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(tag.name) }
    val clean = Item.cleanTag(name)
    val mergeWith = existing.firstOrNull { it.equals(clean, ignoreCase = true) && !it.equals(tag.name, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Rename tag")) },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text(tr("Tag name")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        mergeWith != null -> tr("\"{0}\" already exists. Saving merges both tags into one.", mergeWith)
                        tag.count == 1 -> tr("Updates 1 item.")
                        else -> tr("Updates {0} items.", tag.count)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (mergeWith != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = clean.isNotEmpty() && clean != tag.name, onClick = { onSave(clean) }) {
                Text(if (mergeWith != null) tr("Merge") else tr("Save"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

/**
 * Several selected tags: pick which one to keep (or type a new name).
 * One tag ("Merge into…"): pick the tag to merge it into.
 */
@Composable
private fun MergeTagsDialog(sources: List<String>, allTags: List<TagInfo>, onDismiss: () -> Unit, onMerge: (String) -> Unit) {
    val choices = if (sources.size > 1) allTags.filter { t -> sources.any { it.equals(t.name, ignoreCase = true) } }
    else allTags.filterNot { it.name.equals(sources[0], ignoreCase = true) }
    var picked by remember { mutableStateOf(choices.firstOrNull()?.name) }
    var custom by remember { mutableStateOf("") }
    val target = Item.cleanTag(custom).ifEmpty { picked ?: "" }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (sources.size > 1) tr("Merge {0} tags", sources.size) else tr("Merge #{0} into…", sources[0])) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (sources.size > 1) tr("Keep one name. Every item with any of these tags gets it.")
                    else tr("Items tagged #{0} get the tag you pick, and #{1} is removed.", sources[0], sources[0]),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                choices.forEach { t ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { picked = t.name; custom = "" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = custom.isBlank() && picked == t.name, onClick = { picked = t.name; custom = "" })
                        Box(Modifier.size(10.dp).background(Color(t.color), CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text("#${t.name}", modifier = Modifier.weight(1f))
                        Text("${t.count}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = custom, onValueChange = { custom = it },
                    label = { Text(tr("Or a new name")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = target.isNotEmpty(), onClick = { onMerge(target) }) { Text(tr("Merge")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}
