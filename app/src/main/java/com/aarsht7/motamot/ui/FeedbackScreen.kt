package com.aarsht7.motamot.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Shown only if Android cannot launch a browser for the hosted feedback form. */
@Composable
fun FeedbackScreen(onBack: () -> Unit, onRetry: () -> Unit) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Row(Modifier.statusBarsPadding().fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).motFocusRing()) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to Settings")
                }
                Text("Feedback", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
            }
        }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 440.dp).fillMaxHeight()
                .verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
                Text("Couldn't open feedback", style = MaterialTheme.typography.titleLarge)
                Text("A browser is needed to open the form. Enable or install one and try again. Feedback needs an internet connection.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onRetry,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing().testTag("retry-feedback")) {
                    Text("Try again")
                }
                OutlinedButton(onClick = onBack,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing()) {
                    Text("Back to Settings")
                }
            }
        }
    }
}
