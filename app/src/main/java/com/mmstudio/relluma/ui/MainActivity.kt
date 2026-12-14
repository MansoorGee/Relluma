package com.mmstudio.relluma.ui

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

    private fun handleIntent(i: Intent?) {
        val id = i?.getLongExtra(EXTRA_ITEM_ID, -1L) ?: -1L
        if (id > 0) vm.openDetail(id)
    }

    companion object {
        const val EXTRA_ITEM_ID = "open_item_id"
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
    CompositionLocalProvider(LocalTagColors provides ui.tagColors) {
        when (val s = vm.screen) {
            Screen.Home -> HomeScreen(vm, gridState, snackbar)
            is Screen.Detail -> DetailScreen(vm, s.id, snackbar)
            Screen.Settings -> SettingsScreen(vm, snackbar)
            Screen.Tags -> TagsScreen(vm, snackbar)
            Screen.Collections -> CollectionsScreen(vm, snackbar)
            Screen.Queue -> QueueScreen(vm, snackbar)
        }
    }
}
