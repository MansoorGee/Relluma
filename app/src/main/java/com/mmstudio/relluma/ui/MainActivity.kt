package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            val theme by vm.theme.collectAsStateWithLifecycle()
            val mode by vm.themeMode.collectAsStateWithLifecycle()
            RellumaTheme(theme, mode) { RellumaRoot(vm) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Set by the widget's "Paste link"; the clipboard can only be read once the window has focus. */
    private var pendingPaste = false

    private fun handleIntent(i: Intent?) {
        val id = i?.getLongExtra(EXTRA_ITEM_ID, -1L) ?: -1L
        if (id > 0) vm.openDetail(id)
        when (i?.getStringExtra(EXTRA_ACTION)) {
            ACTION_PASTE -> {
                pendingPaste = true
                i.removeExtra(EXTRA_ACTION)
            }
            ACTION_SEARCH -> {
                vm.back()
                vm.requestSearchFocus()
                i.removeExtra(EXTRA_ACTION)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && pendingPaste) {
            pendingPaste = false
            val cm = getSystemService(ClipboardManager::class.java)
            val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
            if (text.isNullOrEmpty()) {
                vm.toast(tr("Copy a link first, then tap Paste link"))
            } else {
                vm.back()
                vm.addManual(text)
            }
        }
    }

    companion object {
        const val EXTRA_ITEM_ID = "open_item_id"
        const val EXTRA_ACTION = "relluma_action"
        const val ACTION_PASTE = "paste"
        const val ACTION_SEARCH = "search"
    }
}

@Composable
fun RellumaRoot(vm: MainViewModel) {
    val gridState = rememberLazyGridState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }
    val ui by vm.ui.collectAsStateWithLifecycle()
    if (vm.showOnboarding) {
        OnboardingScreen(vm)
        return
    }
    CompositionLocalProvider(LocalTagColors provides ui.tagColors) {
        when (val s = vm.screen) {
            Screen.Home -> HomeScreen(vm, gridState, snackbar)
            is Screen.Detail -> DetailScreen(vm, s.id, snackbar)
            Screen.Settings -> SettingsScreen(vm, snackbar)
            Screen.Tags -> TagsScreen(vm, snackbar)
            Screen.Collections -> CollectionsScreen(vm, snackbar)
            Screen.Queue -> QueueScreen(vm, snackbar)
            Screen.Dashboard -> DashboardScreen(vm)
        }
    }
}
