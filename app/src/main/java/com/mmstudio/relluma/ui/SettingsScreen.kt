@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import com.mmstudio.relluma.backup.AutoBackup
import com.mmstudio.relluma.backup.BackupManager
import com.mmstudio.relluma.data.AppTheme
import com.mmstudio.relluma.i18n.AppLanguage
import com.mmstudio.relluma.data.ThemeMode
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmstudio.relluma.util.Fmt
import com.mmstudio.relluma.util.MediaFiles

@Composable
fun SettingsScreen(vm: MainViewModel, snackbar: SnackbarHostState) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    val progress by vm.previewProgress.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val context = LocalContext.current
    BackHandler { vm.back() }

    var listenerOn by remember { mutableStateOf(false) }
    var mediaSize by remember { mutableStateOf(0L) }
    var autoOn by remember { mutableStateOf(vm.prefs.autoBackupEnabled) }
    var autoFolder by remember { mutableStateOf(vm.prefs.autoBackupFolder) }
    var autoDays by remember { mutableStateOf(vm.prefs.autoBackupDays) }
    var lastAuto by remember { mutableStateOf(vm.prefs.lastAutoBackupAt) }
    var lastAutoError by remember { mutableStateOf(vm.prefs.lastAutoBackupError) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        listenerOn = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        mediaSize = MediaFiles.totalSize(context)
        lastAuto = vm.prefs.lastAutoBackupAt
        lastAutoError = vm.prefs.lastAutoBackupError
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            vm.prefs.autoBackupFolder = uri.toString()
            vm.prefs.autoBackupEnabled = true
            autoFolder = uri.toString()
            autoOn = true
            AutoBackup.schedule(context)
            AutoBackup.runNow(context)
            vm.toast(tr("Automatic backup is on. The first backup is being made now."))
        }
    }
    var captureEnabled by remember { mutableStateOf(vm.prefs.captureEnabled) }
    var chats by remember { mutableStateOf(vm.prefs.captureChats) }
    var confirmWipe by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.importUris(uris)
    }
    val backupBusy by vm.backupBusy.collectAsStateWithLifecycle()
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.backup(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.restore(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = vm::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                title = { Text(tr("Settings")) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            SectionTitle(tr("Dashboard"))
            Body(tr("See how much you've saved, where it comes from, your top tags and your saving streak."))
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { vm.openDashboard() }) {
                Icon(Icons.Filled.Insights, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Open dashboard"))
            }

            SectionTitle(tr("Appearance"))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppTheme.entries
                    .filter { it != AppTheme.DYNAMIC || Build.VERSION.SDK_INT >= 31 }
                    .forEach { t -> ThemeSwatch(t, selected = t == theme) { vm.setTheme(t) } }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(selected = m == themeMode, onClick = { vm.setThemeMode(m) }, label = { Text(m.label) })
                }
            }

            SectionTitle(tr("Tags"))
            Body(tr("Rename, recolour, merge or delete your tags, and create new ones."))
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { vm.openTags() }) {
                Icon(Icons.AutoMirrored.Filled.Label, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Manage tags"))
            }

            SectionTitle(tr("Language"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val current = vm.prefs.language
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = lang == current,
                        onClick = {
                            if (lang != current) {
                                vm.setLanguage(lang)
                                (context as? android.app.Activity)?.recreate()
                            }
                        },
                        label = { Text(if (lang == AppLanguage.SYSTEM) tr("Follow phone") else lang.nativeName) },
                    )
                }
            }

            SectionTitle(tr("Import from WhatsApp"))
            Body(
                tr("1. Open your chat with yourself in WhatsApp\n") +
                    tr("2. Tap ⋮ → More → Export chat\n") +
                    tr("3. Pick \"Without media\" (links only, fast) or \"Include media\" (also your photos and videos)\n") +
                    tr("4. Choose \"Save to Relluma\" in the share list, or save the file and import it here.\n\n") +
                    tr("You can import again any time. Items you already have are skipped, so only new ones are added.")
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { picker.launch(arrayOf("text/plain", "application/zip", "*/*")) }, enabled = !importing) {
                Icon(Icons.Filled.UploadFile, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (importing) tr("Importing…") else tr("Choose export file"))
            }

            SectionTitle(tr("Backup & restore"))
            Body(
                tr("Save everything to one file: links, titles, notes, tags, statuses, reminders, thumbnails, ") +
                    tr("imported photos and your settings. Keep it in Downloads, Google Drive or send it to yourself.\n\n") +
                    tr("Restoring adds the items from a backup and skips ones you already have, so nothing is overwritten.")
            )
            Spacer(Modifier.height(8.dp))
            if (backupBusy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { backupLauncher.launch(BackupManager.suggestedName()) }, enabled = !backupBusy) {
                    Icon(Icons.Filled.Backup, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Back up now"))
                }
                OutlinedButton(
                    onClick = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    enabled = !backupBusy,
                ) {
                    Icon(Icons.Filled.Restore, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Restore"))
                }
            }

            SectionTitle(tr("Automatic backup"))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Back up automatically"), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = autoOn, onCheckedChange = { on ->
                    if (on && autoFolder == null) {
                        folderLauncher.launch(null)
                    } else {
                        autoOn = on
                        vm.prefs.autoBackupEnabled = on
                        AutoBackup.schedule(context)
                    }
                })
            }
            Body(
                tr("Saves a backup file into a folder you choose and keeps the {0} newest. ", AutoBackup.KEEP) +
                    tr("Pick a folder like Documents/Relluma. Copy it to your computer or Drive now and then for safety.")
            )
            Spacer(Modifier.height(8.dp))
            Text(
                tr("Folder: ") + (AutoBackup.folderName(context, autoFolder) ?: tr("not chosen")),
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = autoDays == 1, onClick = {
                    autoDays = 1; vm.prefs.autoBackupDays = 1; AutoBackup.schedule(context)
                }, label = { Text(tr("Daily")) })
                FilterChip(selected = autoDays == 7, onClick = {
                    autoDays = 7; vm.prefs.autoBackupDays = 7; AutoBackup.schedule(context)
                }, label = { Text(tr("Weekly")) })
                TextButton(onClick = { folderLauncher.launch(null) }) { Text(if (autoFolder == null) tr("Choose folder") else tr("Change folder")) }
            }
            if (autoFolder != null) {
                TextButton(onClick = { AutoBackup.runNow(context); vm.toast(tr("Backing up to your folder…")) }) { Text(tr("Back up to folder now")) }
            }
            Text(
                when {
                    lastAutoError != null -> tr("Last automatic backup failed: {0}", lastAutoError)
                    lastAuto > 0 -> tr("Last automatic backup: {0}", Fmt.full(lastAuto))
                    else -> tr("No automatic backup yet.")
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (lastAutoError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Body(
                tr("Relluma is also part of your phone's own Google backup (phone Settings → Google → Backup), ") +
                    tr("which brings back your items, tags, collections and settings on a new phone. Pictures are fetched again.")
            )

            SectionTitle(tr("Link previews"))
            Body(
                tr("Relluma looks up each link's title, caption and thumbnail and keeps a copy on your phone. ") +
                    tr("Instagram and Facebook are read through a hidden built-in browser, so they take a few seconds each. ") +
                    tr("Private or deleted posts can't show a preview.")
            )
            progress?.let { (done, total) ->
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { if (total == 0) 0f else done.toFloat() / total },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("$done / $total", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.fetchPreviews() }) { Text(tr("Fetch missing")) }
                OutlinedButton(onClick = { vm.retryFailedPreviews() }, enabled = ui.failedPreviews > 0) {
                    Text(tr("Retry failed ({0})", ui.failedPreviews))
                }
            }

            SectionTitle(tr("Auto-capture from WhatsApp notifications"))
            Body(
                tr("Saves links from WhatsApp messages as their notifications arrive, for example links friends send you. ") +
                    tr("Messages you send to yourself don't create a notification, so for those use Share → Save to Relluma, ") +
                    tr("or re-import your export now and then.")
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Capture links"), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = captureEnabled, onCheckedChange = {
                    captureEnabled = it
                    vm.prefs.captureEnabled = it
                })
            }
            Text(
                if (listenerOn) tr("Notification access: allowed") else tr("Notification access: not allowed yet"),
                style = MaterialTheme.typography.labelMedium,
                color = if (listenerOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }) { Text(if (listenerOn) tr("Manage notification access") else tr("Allow notification access")) }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = chats,
                onValueChange = {
                    chats = it
                    vm.prefs.captureChats = it
                },
                label = { Text(tr("Only these chats (optional)")) },
                supportingText = { Text(tr("Comma-separated chat names. Leave blank to capture links from every chat.")) },
                modifier = Modifier.fillMaxWidth(),
            )

            SectionTitle(tr("About"))
            val version = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
            }
            Text(tr("Relluma {0}", version), style = MaterialTheme.typography.titleMedium)
            Text(
                tr("Rediscover what matters."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Body(tr("Save links, reels, videos, photos and notes. Find them anytime."))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { vm.replayOnboarding() }) { Text(tr("Show welcome guide")) }
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(PRIVACY_POLICY_URL)))
                    }
                }) { Text(tr("Privacy policy")) }
            }

            SectionTitle(tr("Storage"))
            Body(tr("{0} items · media files use {1}", ui.total, Fmt.bytes(mediaSize)))
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { confirmWipe = true }) {
                Text(tr("Delete everything in Relluma"), color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (confirmWipe) {
        ConfirmDialog(
            title = tr("Delete everything?"),
            message = tr("All {0} items, tags, notes and saved media will be removed from Relluma. Your WhatsApp chat isn't touched.", ui.total),
            confirmLabel = tr("Delete all"),
            onDismiss = { confirmWipe = false },
            onConfirm = {
                confirmWipe = false
                vm.deleteEverything()
                mediaSize = 0
            },
        )
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ThemeSwatch(theme: AppTheme, selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(72.dp).clickable(onClick = onClick),
    ) {
        val ring = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent
        Box(
            Modifier
                .size(52.dp)
                .border(3.dp, ring, CircleShape)
                .padding(5.dp)
                .background(
                    if (theme == AppTheme.DYNAMIC) MaterialTheme.colorScheme.primary else theme.swatch(),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(Icons.Filled.Check, tr("Selected"), tint = Color(0xFF111111))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            theme.label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** Public privacy-policy page, served by GitHub Pages from privacy/index.html in this repository. */
const val PRIVACY_POLICY_URL = "https://mansoorgee.github.io/Relluma/privacy/"
