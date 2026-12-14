package com.mmstudio.relluma.share

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.mmstudio.relluma.RellumaApp
import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.backup.BackupManager
import com.mmstudio.relluma.importer.ImportManager
import com.mmstudio.relluma.importer.MessageConverter
import com.mmstudio.relluma.ui.RellumaTheme
import com.mmstudio.relluma.util.MediaFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Save to Relluma" in the share sheet.
 *  - Links / text / images from Instagram, YouTube, Facebook, browsers… are saved instantly.
 *  - A WhatsApp "Export chat" shared here is imported in full.
 */
class ShareReceiverActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as RellumaApp
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        val streams: List<Uri> = when (intent.action) {
            Intent.ACTION_SEND ->
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> emptyList()
        }
        val names = streams.map { MediaFiles.displayName(this, it).orEmpty() }

        // A Relluma backup shared here gets restored.
        if (streams.size == 1 && BackupManager.isBackup(this, streams[0])) {
            setContent { RellumaTheme(app.prefs.theme, app.prefs.themeMode) { ImportOverlay("Restoring your backup…") } }
            lifecycleScope.launch {
                val msg = try {
                    val r = withContext(Dispatchers.IO) { BackupManager.restore(app, app.db, app.prefs, streams[0]) }
                    app.repo.reload()
                    app.previews.start()
                    r.summary() + ". Reopen Relluma to see your theme."
                } catch (e: Exception) {
                    e.message ?: "Restore failed"
                }
                Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show()
                finish()
            }
            return
        }
        val isExport = streams.isNotEmpty() && (
            subject?.contains("WhatsApp Chat", ignoreCase = true) == true ||
                names.any {
                    it.endsWith(".zip", ignoreCase = true) ||
                        (it.startsWith("WhatsApp Chat", ignoreCase = true) && it.endsWith(".txt", ignoreCase = true))
                }
            )

        if (isExport) {
            setContent { RellumaTheme(app.prefs.theme, app.prefs.themeMode) { ImportOverlay("Importing your WhatsApp chat…") } }
            lifecycleScope.launch {
                val msg = try {
                    val r = withContext(Dispatchers.IO) { ImportManager(app, app.db).import(streams) }
                    app.repo.reload()
                    app.previews.start()
                    r.summary()
                } catch (e: Exception) {
                    e.message ?: "Import failed"
                }
                Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show()
                finish()
            }
        } else {
            lifecycleScope.launch {
                val n = withContext(Dispatchers.IO) { saveShared(app, text, subject, streams) }
                Toast.makeText(
                    applicationContext,
                    if (n > 0) "Saved to Relluma" else "Nothing to save",
                    Toast.LENGTH_SHORT
                ).show()
                if (n > 0) app.previews.start()
                finish()
            }
        }
    }

    private suspend fun saveShared(app: RellumaApp, text: String?, subject: String?, streams: List<Uri>): Int {
        val now = System.currentTimeMillis()
        val body = text?.trim().orEmpty()
        val items = ArrayList<Item>()
        val copied = streams.mapNotNull { MediaFiles.copyUri(app, it) }
        var hasLinks = false
        if (body.isNotEmpty()) {
            val title = subject?.trim()?.takeIf { it.isNotEmpty() && !body.contains(it) }
            val r = MessageConverter.convert(body, now, Item.ORIGIN_SHARE, title = title)
            hasLinks = r.items.any { it.url != null }
            if (copied.isEmpty() || hasLinks) items += r.items
        }
        copied.forEach { f ->
            items += Item(
                localPath = f.absolutePath,
                source = MediaFiles.sourceOf(f.name),
                note = if (!hasLinks) body.ifBlank { null } else null,
                savedAt = now,
                previewState = Item.PREVIEW_DONE,
                origin = Item.ORIGIN_SHARE,
                rawText = text,
            )
        }
        return app.repo.addAll(items)
    }
}

@Composable
private fun ImportOverlay(message: String) {
    Box(
        Modifier.fillMaxSize().background(Color(0x66000000)),
        contentAlignment = Alignment.Center
    ) {
        Card {
            Row(
                Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(Modifier.size(28.dp))
                Text(message)
            }
        }
    }
}
