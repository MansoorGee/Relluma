@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import android.widget.Toast
import com.mmstudio.relluma.util.Fmt
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.Source
import com.mmstudio.relluma.data.Status
import java.io.File
import java.util.Calendar

// ---------------- thumbnails & badges ----------------

@Composable
fun Thumb(item: Item, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val model: Any? = when {
        item.isLocalImage -> File(item.localPath!!)
        item.thumbnail != null -> if (item.thumbnail.startsWith("/")) File(item.thumbnail) else item.thumbnail
        else -> null
    }
    if (model == null) {
        Placeholder(item, modifier)
    } else {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(model).crossfade(true).build(),
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier,
            loading = { Placeholder(item, Modifier.fillMaxSize()) },
            error = { Placeholder(item, Modifier.fillMaxSize()) },
        )
    }
}

@Composable
fun Placeholder(item: Item, modifier: Modifier) {
    val c = item.source.color()
    Box(modifier.background(c.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        if (item.source == Source.NOTE) {
            Text(
                (item.note ?: item.rawText ?: "").trim(),
                fontSize = 10.sp,
                lineHeight = 12.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(6.dp),
            )
        } else {
            Icon(item.source.icon(), contentDescription = null, tint = c, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
fun SourceBadge(source: Source, compact: Boolean = false) {
    val c = source.color()
    Surface(shape = RoundedCornerShape(50), color = c.copy(alpha = 0.15f)) {
        Row(
            Modifier.padding(horizontal = if (compact) 4.dp else 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(source.icon(), null, tint = c, modifier = Modifier.size(12.dp))
            if (!compact) {
                Spacer(Modifier.width(3.dp))
                Text(source.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** Small coloured circle with the source icon, for grid tiles. */
@Composable
fun SourceDot(source: Source, size: Dp) {
    Box(
        Modifier.size(size).background(source.color(), RoundedCornerShape(50)),
        contentAlignment = Alignment.Center
    ) {
        Icon(source.icon(), null, tint = Color.White, modifier = Modifier.size(size * 0.62f))
    }
}

fun Status.icon(): ImageVector? = when (this) {
    Status.NONE -> null
    Status.WATCH_LATER -> Icons.Filled.WatchLater
    Status.WATCHED -> Icons.Filled.Visibility
    Status.DONE -> Icons.Filled.DoneAll
}

@Composable
fun Pill(text: String, color: Color, icon: ImageVector? = null) {
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f)) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = color, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(3.dp))
            }
            Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Tag colours (ARGB) by lower-case tag name, provided once at the top of the app. */
val LocalTagColors = androidx.compose.runtime.staticCompositionLocalOf<Map<String, Long>> { emptyMap() }

@Composable
fun tagColor(name: String): Color =
    LocalTagColors.current[name.lowercase()]?.let { Color(it) } ?: MaterialTheme.colorScheme.secondary

@Composable
fun ItemPills(item: Item, dupCount: Int, maxTags: Int = 3) {
    val hasAny = item.tags.isNotEmpty() || item.status != Status.NONE || dupCount > 1 || item.reminderAt != null
    if (!hasAny) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item.status.icon()?.let { Pill(item.status.label, MaterialTheme.colorScheme.primary, it) }
        if (dupCount > 1) Pill(tr("Saved ×{0}", dupCount), MaterialTheme.colorScheme.tertiary, Icons.Filled.ContentCopy)
        if (item.reminderAt != null) Pill(tr("Reminder"), MaterialTheme.colorScheme.tertiary, Icons.Filled.NotificationsActive)
        item.tags.take(maxTags).forEach { Pill("#$it", tagColor(it)) }
        if (item.tags.size > maxTags) Pill("+${item.tags.size - maxTags}", MaterialTheme.colorScheme.secondary)
    }
}

@Composable
fun SelectedMark(modifier: Modifier = Modifier) {
    Box(
        modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.CheckCircle, tr("Selected"), tint = Color.White, modifier = Modifier.size(30.dp))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = 20.dp, bottom = 6.dp),
    )
}

// ---------------- tag editing ----------------

@Composable
fun TagEditor(tags: List<String>, allTags: List<String>, onChange: (List<String>) -> Unit) {
    var input by remember { mutableStateOf("") }
    fun commit() {
        val t = Item.cleanTag(input)
        if (t.isNotEmpty() && tags.none { it.equals(t, ignoreCase = true) }) onChange(tags + t)
        input = ""
    }
    Column {
        if (tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { t ->
                    InputChip(
                        selected = true,
                        onClick = { onChange(tags - t) },
                        label = { Text(t) },
                        trailingIcon = { Icon(Icons.Filled.Close, tr("Remove {0}", t), Modifier.size(16.dp)) },
                    )
                }
            }
        }
        OutlinedTextField(
            value = input,
            onValueChange = { v ->
                if (v.endsWith(",") || v.endsWith("\n")) {
                    input = v.dropLast(1)
                    commit()
                } else {
                    input = v
                }
            },
            label = { Text(tr("Add a tag")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit() }),
            trailingIcon = {
                IconButton(onClick = { commit() }, enabled = input.isNotBlank()) { Icon(Icons.Filled.Add, tr("Add tag")) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        val suggestions = allTags.filter { s ->
            tags.none { it.equals(s, ignoreCase = true) } && (input.isBlank() || s.contains(input.trim(), ignoreCase = true))
        }.take(12)
        if (suggestions.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.forEach { s ->
                    SuggestionChip(onClick = { onChange(tags + s); input = "" }, label = { Text(s) })
                }
            }
        }
    }
}

// ---------------- dialogs ----------------

@Composable
fun EditItemDialog(item: Item, allTags: List<String>, onDismiss: () -> Unit, onSave: (Item) -> Unit) {
    var title by remember { mutableStateOf(item.title ?: "") }
    var summary by remember { mutableStateOf(item.note ?: item.description ?: "") }
    var tags by remember { mutableStateOf(item.tags) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Edit item")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text(tr("Title")) }, modifier = Modifier.fillMaxWidth(), maxLines = 3,
                    placeholder = { Text(item.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = summary, onValueChange = { summary = it },
                    label = { Text(tr("Summary / notes")) }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 8,
                )
                Spacer(Modifier.height(14.dp))
                Text(tr("Tags"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                TagEditor(tags, allTags) { tags = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val newTitle = title.trim().ifBlank { null }
                val titleChanged = newTitle != item.title?.trim()?.ifBlank { null }
                val newSummary = summary.trim()
                val summaryChanged = newSummary != (item.note ?: item.description ?: "").trim()
                onSave(
                    item.copy(
                        title = newTitle,
                        titleByUser = if (titleChanged) newTitle != null else item.titleByUser,
                        note = if (summaryChanged) newSummary.ifBlank { null } else item.note,
                        tags = tags,
                    )
                )
            }) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

@Composable
fun BulkTagDialog(
    count: Int,
    existingOnSelection: List<String>,
    allTags: List<String>,
    onDismiss: () -> Unit,
    onAdd: (List<String>) -> Unit,
    onRemove: (String) -> Unit,
) {
    var tags by remember { mutableStateOf(listOf<String>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (count == 1) tr("Tag 1 item") else tr("Tag {0} items", count)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TagEditor(tags, allTags) { tags = it }
                if (existingOnSelection.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(10.dp))
                    Text(tr("Tap to remove from the selected items"), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        existingOnSelection.forEach { t ->
                            InputChip(
                                selected = false,
                                onClick = { onRemove(t) },
                                label = { Text(t) },
                                trailingIcon = { Icon(Icons.Filled.Close, tr("Remove {0}", t), Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = tags.isNotEmpty(), onClick = { onAdd(tags) }) { Text(tr("Add tags")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } },
    )
}

@Composable
fun AddDialog(onDismiss: () -> Unit, onSave: (String) -> Unit, onImport: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Add to Relluma")) },
        text = {
            Column {
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text(tr("Paste a link or write a note")) },
                    minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.UploadFile, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Import WhatsApp chat export"))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("Pick the .txt or .zip made by WhatsApp's Export chat. Items you already have are skipped."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onSave(text) }) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

/** Android's own date then time pickers. */
fun pickDateTime(ctx: Context, initial: Long?, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance().apply {
        timeInMillis = initial ?: (System.currentTimeMillis() + 60 * 60 * 1000)
    }
    val dlg = DatePickerDialog(
        ctx,
        { _, y, m, d ->
            TimePickerDialog(
                ctx,
                { _, h, min ->
                    val c = Calendar.getInstance()
                    c.set(y, m, d, h, min, 0)
                    c.set(Calendar.MILLISECOND, 0)
                    onPicked(c.timeInMillis)
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                DateFormat.is24HourFormat(ctx),
            ).show()
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH),
    )
    dlg.datePicker.minDate = System.currentTimeMillis() - 1000
    dlg.show()
}

// ---------------- long-press menu ----------------

@Composable
fun ItemActionsSheet(
    item: Item,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDetails: () -> Unit,
    onCollection: () -> Unit,
    onShare: () -> Unit,
    onStatus: (Status) -> Unit,
    onPin: () -> Unit,
    onFavorite: () -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            // Header
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).background(Color.Transparent, RoundedCornerShape(12.dp))) {
                    Thumb(item, Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        item.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        tr("{0} · saved {1}", item.source.label, Fmt.full(item.savedAt)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            // Status
            Row(
                Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Status.entries.forEach { s ->
                    FilterChip(
                        selected = item.status == s,
                        onClick = { onStatus(s) },
                        label = { Text(s.label) },
                        leadingIcon = { s.icon()?.let { Icon(it, null, Modifier.size(16.dp)) } },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            if (item.url != null || item.localPath != null) {
                ListItem(
                    headlineContent = { Text(if (item.url != null) tr("Open link") else tr("Open file")) },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) },
                    colors = colors,
                    modifier = Modifier.clickable(onClick = onOpen),
                )
            }
            ListItem(
                headlineContent = { Text(if (item.favorite) tr("Remove from favourites") else tr("Add to favourites")) },
                leadingContent = {
                    Icon(
                        if (item.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder, null,
                        tint = if (item.favorite) Color(0xFFF5B700) else LocalContentColor.current,
                    )
                },
                colors = colors,
                modifier = Modifier.clickable(onClick = onFavorite),
            )
            ListItem(
                headlineContent = { Text(if (item.pinned) tr("Unpin") else tr("Pin to top")) },
                leadingContent = { Icon(if (item.pinned) Icons.Outlined.PushPin else Icons.Filled.PushPin, null) },
                colors = colors,
                modifier = Modifier.clickable(onClick = onPin),
            )
            ListItem(
                headlineContent = { Text(tr("Edit title, summary & tags")) },
                leadingContent = { Icon(Icons.Filled.Edit, null) },
                colors = colors,
                modifier = Modifier.clickable(onClick = onEdit),
            )
            ListItem(
                headlineContent = { Text(tr("Add to collection…")) },
                leadingContent = { Icon(Icons.Filled.CollectionsBookmark, null) },
                colors = colors,
                modifier = Modifier.clickable(onClick = onCollection),
            )
            ListItem(
                headlineContent = { Text(tr("Details & reminder")) },
                supportingContent = { Text(tr("Full caption, reminder, refresh preview")) },
                leadingContent = { Icon(Icons.Filled.Info, null) },
                colors = colors,
                modifier = Modifier.clickable(onClick = onDetails),
            )
            item.url?.let { url ->
                ListItem(
                    headlineContent = { Text(tr("Copy link")) },
                    leadingContent = { Icon(Icons.Filled.ContentCopy, null) },
                    colors = colors,
                    modifier = Modifier.clickable {
                        clipboard.setText(AnnotatedString(url))
                        Toast.makeText(context, tr("Link copied"), Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                )
            }
            ListItem(
                headlineContent = { Text(tr("Share")) },
                leadingContent = { Icon(Icons.Filled.Share, null) },
                colors = colors,
                modifier = Modifier.clickable(onClick = onShare),
            )
            ListItem(
                headlineContent = { Text(tr("Select multiple")) },
                supportingContent = { Text(tr("Tag, share or delete several at once")) },
                leadingContent = { Icon(Icons.Filled.CheckBox, null) },
                colors = colors,
                modifier = Modifier.clickable(onClick = onSelect),
            )
            ListItem(
                headlineContent = { Text(tr("Delete"), color = MaterialTheme.colorScheme.error) },
                leadingContent = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                colors = colors,
                modifier = Modifier.clickable(onClick = onDelete),
            )
        }
    }
}
