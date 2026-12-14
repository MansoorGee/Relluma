@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.Source
import com.mmstudio.relluma.data.Status
import com.mmstudio.relluma.reminder.Reminders
import com.mmstudio.relluma.share.ShareUtil
import com.mmstudio.relluma.util.Fmt
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

@Composable
fun DetailScreen(vm: MainViewModel, id: Long, snackbar: SnackbarHostState) {
    val items by vm.repo.items.collectAsStateWithLifecycle()
    val loaded by vm.repo.loaded.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    BackHandler { vm.back() }

    val item = items.firstOrNull { it.id == id }
    if (item == null) {
        LaunchedEffect(loaded) { if (loaded) vm.back() }
        return
    }
    val dupes = item.normUrl?.let { n -> items.filter { it.normUrl == n }.sortedByDescending { it.savedAt } }.orEmpty()

    var editing by remember { mutableStateOf(false) }
    var pickCollections by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var reminderMenu by remember { mutableStateOf(false) }
    var pendingReminder by remember { mutableStateOf<Long?>(null) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingReminder?.let { vm.setReminder(item, it) }
        pendingReminder = null
        if (!granted) vm.toast(tr("Notifications are off, so the reminder can't pop up. Allow them in Settings."))
    }
    fun remind(at: Long) {
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(context)) {
            pendingReminder = at
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setReminder(item, at)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = vm::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                title = { Text(item.source.label) },
                actions = {
                    IconButton(onClick = { vm.setFavorite(listOf(item.id), !item.favorite) }) {
                        Icon(
                            if (item.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            if (item.favorite) tr("Remove from favourites") else tr("Add to favourites"),
                            tint = if (item.favorite) androidx.compose.ui.graphics.Color(0xFFF5B700) else androidx.compose.material3.LocalContentColor.current,
                        )
                    }
                    IconButton(onClick = { vm.setPinned(listOf(item.id), !item.pinned) }) {
                        Icon(if (item.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, if (item.pinned) tr("Unpin") else tr("Pin to top"))
                    }
                    IconButton(onClick = { ShareUtil.share(context, listOf(item)) }) { Icon(Icons.Filled.Share, tr("Share")) }
                    IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, tr("Edit")) }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Delete")) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (item.thumbnail != null || item.isLocalImage) {
                Thumb(
                    item,
                    Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(16.dp)),
                    contentScale = if (item.isLocalImage) ContentScale.Fit else ContentScale.Crop,
                )
                Spacer(Modifier.height(14.dp))
            }

            SelectionContainer {
                Text(item.displayTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceBadge(item.source)
                Spacer(Modifier.width(8.dp))
                Text(
                    tr("Saved {0}", Fmt.full(item.savedAt)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                when (item.origin) {
                    Item.ORIGIN_IMPORT -> tr("From your WhatsApp export")
                    Item.ORIGIN_SHARE -> tr("Shared to Relluma")
                    Item.ORIGIN_NOTIFICATION -> tr("Auto-captured from WhatsApp")
                    else -> tr("Added in Relluma")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.url != null || item.localPath != null) {
                    Button(onClick = { ShareUtil.open(context, item) }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (item.url != null) tr("Open") else tr("View file"))
                    }
                }
                item.url?.let { url ->
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(url))
                        vm.toast(tr("Link copied"))
                    }) {
                        Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Copy link"))
                    }
                }
            }

            if (dupes.size > 1) {
                Spacer(Modifier.height(14.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            tr("You saved this {0} times", dupes.size),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        dupes.forEach { d ->
                            TextButton(onClick = { if (d.id != item.id) vm.openDetail(d.id) }) {
                                Text(
                                    Fmt.full(d.savedAt) + if (d.id == item.id) tr("  (this one)") else "",
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                        TextButton(onClick = { vm.delete(dupes.filter { it.id != item.id }.map { it.id }) }) {
                            Text(tr("Keep this one, delete the other copies"), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            SectionTitle(tr("Summary"))
            val userNote = item.note?.trim()?.takeIf { it.isNotEmpty() }
            if (userNote != null) {
                SelectionContainer { Text(userNote, style = MaterialTheme.typography.bodyLarge) }
            } else {
                TextButton(onClick = { editing = true }) { Text(tr("Add a summary or note")) }
            }

            val caption = item.description?.trim()?.takeIf { it.isNotEmpty() && it != userNote }
            if (caption != null && item.source != Source.NOTE) {
                SectionTitle(tr("Caption from the page"))
                SelectionContainer {
                    Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            SectionTitle(tr("Collections"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val mine = ui.itemCollections[item.id].orEmpty()
                ui.collections.filter { it.id in mine }.forEach { c ->
                    CollectionMarker(c.name) { vm.showCollection(c.id) }
                }
                AssistChip(
                    onClick = { pickCollections = true },
                    label = { Text(if (mine.isEmpty()) tr("Add to collection") else tr("Change")) },
                    leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(16.dp)) },
                )
            }

            SectionTitle(tr("Tags"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item.tags.forEach { t ->
                    AssistChip(
                        onClick = { vm.showTag(t) },
                        label = { Text("#$t") },
                        leadingIcon = {
                            androidx.compose.foundation.layout.Box(
                                Modifier.size(10.dp).background(tagColor(t), RoundedCornerShape(50))
                            )
                        },
                    )
                }
                AssistChip(
                    onClick = { editing = true },
                    label = { Text(if (item.tags.isEmpty()) tr("Add tags") else tr("Edit")) },
                    leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(16.dp)) },
                )
            }

            SectionTitle(tr("Status"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Status.entries.forEach { s ->
                    FilterChip(
                        selected = item.status == s,
                        onClick = { vm.update(item.copy(status = s)) },
                        label = { Text(s.label) },
                        leadingIcon = { s.icon()?.let { ic -> Icon(ic, null, Modifier.size(16.dp)) } },
                    )
                }
            }

            SectionTitle(tr("Reminder"))
            val reminderAt = item.reminderAt
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (reminderAt != null) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (reminderAt != null) tr("Remind me {0}", Fmt.full(reminderAt)) else tr("No reminder"),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.foundation.layout.Box {
                    TextButton(onClick = { reminderMenu = true }) { Text(if (reminderAt != null) tr("Change") else tr("Set")) }
                    DropdownMenu(expanded = reminderMenu, onDismissRequest = { reminderMenu = false }) {
                        reminderPresets().forEach { (label, at) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { reminderMenu = false; remind(at) })
                        }
                        DropdownMenuItem(
                            text = { Text(tr("Pick date & time…")) },
                            onClick = {
                                reminderMenu = false
                                pickDateTime(context, reminderAt) { remind(it) }
                            },
                        )
                    }
                }
                if (reminderAt != null) {
                    TextButton(onClick = { vm.setReminder(item, null) }) { Text(tr("Remove")) }
                }
            }

            item.url?.let { url ->
                SectionTitle(tr("Link"))
                SelectionContainer {
                    Text(url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                TextButton(onClick = { vm.refreshPreview(item) }) {
                    Text(if (item.previewState == Item.PREVIEW_PENDING) tr("Fetching preview…") else tr("Refresh preview"))
                }
            }
            item.localPath?.let { path ->
                SectionTitle(tr("File"))
                Text(java.io.File(path).name, style = MaterialTheme.typography.bodySmall)
            }

            val raw = item.rawText?.trim()
            if (!raw.isNullOrEmpty() && raw != item.url && raw != userNote) {
                SectionTitle(tr("Original message"))
                SelectionContainer {
                    Text(raw, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (pickCollections) {
        AddToCollectionDialog(
            itemIds = listOf(item.id),
            collections = ui.collections,
            itemCollections = ui.itemCollections,
            onToggle = { cid, add -> vm.setInCollection(listOf(item.id), cid, add) },
            onCreate = { name -> vm.createCollection(name, listOf(item.id)) },
            onDismiss = { pickCollections = false },
        )
    }
    if (editing) {
        EditItemDialog(
            item = item,
            allTags = ui.tags.map { it.first },
            onDismiss = { editing = false },
            onSave = { vm.update(it); editing = false },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = tr("Delete this item?"),
            message = tr("It will be removed from Relluma. Your WhatsApp chat isn't touched."),
            confirmLabel = tr("Delete"),
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; vm.delete(listOf(item.id)) },
        )
    }
}

private fun reminderPresets(): List<Pair<String, Long>> {
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val tomorrow9 = LocalDate.now(zone).plusDays(1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
    val friday = LocalDate.now(zone).with(TemporalAdjusters.next(DayOfWeek.FRIDAY))
        .atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    return listOf(
        tr("In 3 hours") to now + 3 * 60 * 60 * 1000L,
        tr("Tomorrow, 9:00 AM") to tomorrow9,
        tr("Friday, 10:00 AM") to friday,
        tr("In a week") to now + 7 * 24 * 60 * 60 * 1000L,
    )
}
