@file:OptIn(ExperimentalMaterial3Api::class)

package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun CollectionsScreen(vm: MainViewModel, snackbar: SnackbarHostState) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<CollectionInfo?>(null) }
    var deleting by remember { mutableStateOf<CollectionInfo?>(null) }
    BackHandler { vm.back() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = vm::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                title = {
                    Column {
                        Text(tr("Collections"), fontWeight = FontWeight.Bold)
                        Text(
                            "${ui.collections.size} collections",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = { IconButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, tr("New collection")) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (ui.collections.isEmpty()) {
            Column(
                Modifier.padding(padding).fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.CollectionsBookmark, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                Spacer(Modifier.height(12.dp))
                Text(tr("Start your first collection"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("Group saves into boards like \"Edinburgh trip\" or \"Side income ideas\". ") +
                        tr("Add items from their long-press menu."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = { creating = true }) { Text(tr("Create collection")) }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(ui.collections, key = { it.id }) { c ->
                    CollectionCard(
                        c,
                        onClick = { vm.showCollection(c.id) },
                        onRename = { renaming = c },
                        onDelete = { deleting = c },
                    )
                }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = tr("New collection"),
            initial = "",
            confirm = tr("Create"),
            onDismiss = { creating = false },
            onSave = { vm.createCollection(it); creating = false },
        )
    }
    renaming?.let { c ->
        NameDialog(
            title = tr("Rename collection"),
            initial = c.name,
            confirm = tr("Save"),
            onDismiss = { renaming = null },
            onSave = { vm.renameCollection(c.id, it); renaming = null },
        )
    }
    deleting?.let { c ->
        ConfirmDialog(
            title = tr("Delete \"{0}\"?", c.name),
            message = tr("Only the collection is removed. Its {0} items stay in Relluma.", c.count),
            confirmLabel = tr("Delete"),
            onDismiss = { deleting = null },
            onConfirm = { vm.deleteCollection(c.id); deleting = null },
        )
    }
}

@Composable
private fun CollectionCard(c: CollectionInfo, onClick: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    var menu by remember { mutableStateOf(false) }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clip(shape).clickable(onClick = onClick),
    ) {
        Column {
            // 2 x 2 cover from the newest items
            Column(Modifier.fillMaxWidth().aspectRatio(1.4f)) {
                for (row in 0 until 2) {
                    Row(Modifier.weight(1f)) {
                        for (col in 0 until 2) {
                            val item = c.cover.getOrNull(row * 2 + col)
                            Box(Modifier.weight(1f).fillMaxSize().padding(1.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                                if (item != null) Thumb(item, Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (c.count == 1) tr("1 item") else "${c.count} items",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("Options for {0}", c.name)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(tr("Rename")) }, leadingIcon = { Icon(Icons.Filled.Edit, null) },
                            onClick = { menu = false; onRename() })
                        DropdownMenuItem(
                            text = { Text(tr("Delete"), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; onDelete() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text(tr("Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

/**
 * Tick the collections the items should be in. Changes apply straight away.
 * With several items, a collection is ticked when all of them are in it.
 */
@Composable
fun AddToCollectionDialog(
    itemIds: List<Long>,
    collections: List<CollectionInfo>,
    itemCollections: Map<Long, Set<Long>>,
    onToggle: (collectionId: Long, add: Boolean) -> Unit,
    onCreate: (name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (itemIds.size == 1) tr("Add to collection") else tr("Add {0} items to collection", itemIds.size)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (collections.isEmpty()) {
                    Text(
                        tr("No collections yet. Create one below."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                collections.forEach { c ->
                    val inIt = itemIds.isNotEmpty() && itemIds.all { c.id in itemCollections[it].orEmpty() }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onToggle(c.id, !inIt) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = inIt, onCheckedChange = { onToggle(c.id, it) })
                        Text(c.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${c.count}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.size(8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName, onValueChange = { newName = it },
                        label = { Text(tr("New collection")) }, singleLine = true, modifier = Modifier.weight(1f),
                    )
                    TextButton(enabled = newName.isNotBlank(), onClick = { onCreate(newName); newName = "" }) { Text(tr("Create")) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done")) } },
    )
}

/** Small "In collection" chip row, used on the item page. */
@Composable
fun CollectionMarker(name: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.clip(RoundedCornerShape(50)).border(0.dp, MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(50)).clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CollectionsBookmark, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.size(6.dp))
            Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}
