@file:OptIn(ExperimentalFoundationApi::class)

package com.mmstudio.relluma.ui

import com.mmstudio.relluma.i18n.tr

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private class OnboardingPage(val icon: ImageVector, val title: String, val body: String)

/** Three-step welcome shown on first launch (and from Settings). */
@Composable
fun OnboardingScreen(vm: MainViewModel) {
    val pages = listOf(
        OnboardingPage(
            Icons.Filled.UploadFile,
            tr("Bring in your WhatsApp saves"),
            tr("Open your chat with yourself in WhatsApp, tap ⋮ → More → Export chat, ") +
                tr("then choose Save to Relluma. Every link, note and photo comes in with its date."),
        ),
        OnboardingPage(
            Icons.Filled.Share,
            tr("Save from any app"),
            tr("In Instagram, YouTube, Facebook or Chrome, tap Share and choose Save to Relluma. ") +
                tr("Add a tag or a note in the popup, or just let it close."),
        ),
        OnboardingPage(
            Icons.AutoMirrored.Filled.Label,
            tr("Find it again"),
            tr("Search, tag, pin and group saves into collections. Rediscover shows you an old save every day, ") +
                tr("and Watch later lines up what you meant to watch."),
        ),
    )
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            vm.importUris(uris)
            vm.finishOnboarding()
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { vm.finishOnboarding() }) { Text(tr("Skip")) }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i ->
                val p = pages[i]
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier.size(120.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(p.icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(56.dp))
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(
                        p.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        p.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (i == 0) {
                        Spacer(Modifier.height(20.dp))
                        OutlinedButton(onClick = { picker.launch(arrayOf("text/plain", "application/zip", "*/*")) }) {
                            Text(tr("I already have an export file"))
                        }
                    }
                }
            }
            // Page dots
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) {
                repeat(pages.size) { i ->
                    val on = pager.currentPage == i
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(if (on) 22.dp else 8.dp)
                            .background(
                                if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(4.dp),
                            )
                    )
                }
            }
            val last = pager.currentPage == pages.size - 1
            Button(
                onClick = {
                    if (last) vm.finishOnboarding()
                    else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (last) tr("Get started") else tr("Next")) }
        }
    }
}
