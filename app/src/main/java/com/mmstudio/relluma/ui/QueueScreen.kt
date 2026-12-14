@file:OptIn(ExperimentalMaterial3Api::class)

package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmstudio.relluma.data.Status
import com.mmstudio.relluma.share.ShareUtil
import com.mmstudio.relluma.util.Fmt
import kotlinx.coroutines.launch

/**
 * Plays through "Watch later" items one by one (oldest first).
 * Open takes you to Instagram/YouTube…; when you come back, the item is
 * marked as watched and the next one is shown.
 */
@Composable
fun QueueScreen(vm: MainViewModel, snackbar: SnackbarHostState) {
    val items by vm.repo.items.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var openedId by remember { mutableStateOf<Long?>(null) }
    BackHandler { vm.back() }

    val queue = vm.queue
    val pos = vm.queuePos
    val current = queue.getOrNull(pos)?.let { id -> items.firstOrNull { it.id == id } }

    fun markWatched(id: Long) {
        vm.setStatusQuietly(id, Status.WATCHED)
        vm.queueNext()
        scope.launch {
            val r = snackbar.showSnackbar(tr("Marked as watched"), actionLabel = tr("Undo"), duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) {
                vm.setStatusQuietly(id, Status.WATCH_LATER)
                vm.queuePrevious()
            }
        }
    }

    // Back from the other app: count it as watched and move on.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        openedId?.let { id ->
            openedId = null
            markWatched(id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = vm::back) { Icon(Icons.Filled.Close, tr("Close queue")) } },
                title = { Text(tr("Watch later"), fontWeight = FontWeight.Bold) },
                actions = {
                    if (queue.isNotEmpty() && current != null) {
                        Text(
                            "${pos + 1} of ${queue.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 16.dp),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (current == null) {
            Column(
                Modifier.padding(padding).fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.DoneAll, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    if (queue.isEmpty()) tr("Nothing to watch later") else tr("You're all caught up"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (queue.isEmpty()) tr("Mark items as \"Watch later\" from their long-press menu or when you share them.")
                    else tr("Every item in this queue has been opened or skipped."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = vm::back) { Text(tr("Back to Relluma")) }
            }
            return@Scaffold
        }

        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            LinearProgressIndicator(
                progress = { if (queue.isEmpty()) 0f else pos.toFloat() / queue.size },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Thumb(current, Modifier.fillMaxWidth().aspectRatio(1.25f).clip(RoundedCornerShape(18.dp)))
            Spacer(Modifier.height(14.dp))
            Text(current.displayTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 3)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceBadge(current.source)
                Spacer(Modifier.width(8.dp))
                Text(
                    tr("Saved {0}", Fmt.full(current.savedAt)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            current.summary?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4)
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { vm.queueNext() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.SkipNext, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Skip"))
                }
                Button(
                    onClick = {
                        openedId = current.id
                        ShareUtil.open(context, current)
                    },
                    modifier = Modifier.weight(1.4f),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Open"))
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (pos > 0) {
                    TextButton(onClick = { vm.queuePrevious() }) {
                        Icon(Icons.Filled.SkipPrevious, null, Modifier.size(18.dp))
                        Text(tr("Previous"))
                    }
                }
                TextButton(onClick = { markWatched(current.id) }) { Text(tr("Mark watched")) }
                TextButton(onClick = {
                    vm.setStatusQuietly(current.id, Status.NONE)
                    vm.queueNext()
                }) { Text(tr("Remove from queue")) }
            }
            Text(
                tr("After you open an item and come back, it's marked as watched."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
