@file:OptIn(ExperimentalLayoutApi::class)

package com.mmstudio.relluma.share

import com.mmstudio.relluma.i18n.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.ui.color
import com.mmstudio.relluma.ui.icon
import kotlinx.coroutines.delay

/** What the user picked in the quick-tag popup. */
data class QuickTagResult(val tags: List<String>, val note: String?, val watchLater: Boolean)

/**
 * Shown right after something is shared to Relluma. The item is already saved;
 * this only adds tags, a note or "Watch later". It closes by itself after a few
 * seconds unless touched.
 */
@Composable
fun QuickTagSheet(
    items: List<Item>,
    /** All tags with their colours, most used first. */
    tags: List<Pair<String, Long>>,
    onFinish: (QuickTagResult) -> Unit,
) {
    var selected by remember { mutableStateOf(listOf<String>()) }
    var extra by remember { mutableStateOf(listOf<String>()) }
    var adding by remember { mutableStateOf(false) }
    var newTag by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var watchLater by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(8) }
    var finished by remember { mutableStateOf(false) }

    fun finish() {
        if (finished) return
        finished = true
        onFinish(QuickTagResult(selected, note.trim().ifBlank { null }, watchLater))
    }

    LaunchedEffect(touched) {
        if (touched) return@LaunchedEffect
        while (secondsLeft > 0) {
            delay(1_000)
            if (touched) return@LaunchedEffect
            secondsLeft--
        }
        finish()
    }

    fun addNewTag() {
        val t = Item.cleanTag(newTag)
        if (t.isNotEmpty()) {
            if ((tags.map { it.first } + extra).none { it.equals(t, ignoreCase = true) }) extra = extra + t
            val existing = (tags.map { it.first } + extra).first { it.equals(t, ignoreCase = true) }
            if (selected.none { it.equals(existing, ignoreCase = true) }) selected = selected + existing
        }
        newTag = ""
        adding = false
    }

    val first = items.first()
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Card(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { touched = true }
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).background(first.source.color().copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(first.source.icon(), null, tint = first.source.color())
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("Saved to Relluma"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (items.size == 1) first.displayTitle else "${items.size} items",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF1D9E75))
                }

                Spacer(Modifier.height(16.dp))
                Text(tr("Add tags"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val shown = tags.take(12).map { it.first } + extra
                    val colours = tags.toMap()
                    shown.forEach { t ->
                        val on = selected.any { it.equals(t, ignoreCase = true) }
                        FilterChip(
                            selected = on,
                            onClick = {
                                touched = true
                                selected = if (on) selected.filterNot { it.equals(t, ignoreCase = true) } else selected + t
                            },
                            label = { Text("#$t") },
                            leadingIcon = {
                                Box(Modifier.size(9.dp).background(colours[t]?.let { Color(it) } ?: MaterialTheme.colorScheme.secondary, CircleShape))
                            },
                        )
                    }
                    if (!adding) {
                        FilterChip(
                            selected = false,
                            onClick = { touched = true; adding = true },
                            label = { Text(tr("New")) },
                            leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(16.dp)) },
                        )
                    }
                }
                if (adding) {
                    OutlinedTextField(
                        value = newTag,
                        onValueChange = { touched = true; newTag = it },
                        label = { Text(tr("New tag")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { addNewTag() }),
                        trailingIcon = {
                            androidx.compose.material3.TextButton(onClick = { addNewTag() }) { Text(tr("Add")) }
                        },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) touched = true },
                    )
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { touched = true; note = it },
                    placeholder = { Text(tr("Add a note (optional)")) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) touched = true },
                )

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (touched) "" else tr("Closes in {0}s", secondsLeft),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = watchLater,
                        onClick = { touched = true; watchLater = !watchLater },
                        label = { Text(tr("Watch later")) },
                        leadingIcon = { Icon(Icons.Filled.WatchLater, null, Modifier.size(16.dp)) },
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { finish() }) { Text(tr("Done")) }
                }
            }
        }
    }
}
