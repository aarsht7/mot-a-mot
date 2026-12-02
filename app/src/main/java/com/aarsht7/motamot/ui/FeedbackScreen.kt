package com.aarsht7.motamot.ui

import android.content.Intent
import android.net.Uri
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aarsht7.motamot.feedback.FeedbackLoadState
import com.aarsht7.motamot.feedback.FeedbackWebView
import kotlinx.coroutines.launch

@Composable
fun FeedbackScreen(formUri: Uri, onBack: () -> Unit, openBrowser: (Uri) -> Boolean) {
    var loadState by remember { mutableStateOf(FeedbackLoadState.LOADING) }
    var generation by remember { mutableIntStateOf(0) }
    var webView by remember { mutableStateOf<FeedbackWebView?>(null) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    fun message(text: String) { scope.launch { snackbar.showSnackbar(text) } }
    fun browse(uri: Uri) {
        if (!openBrowser(uri)) message("No browser is available to open this link.")
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        webView?.finishFileSelection(result.resultCode, result.data)
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, webView) {
        val current = webView
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> current?.onPause()
                Lifecycle.Event.ON_RESUME -> current?.onResume()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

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
                IconButton(onClick = { browse(formUri) }, modifier = Modifier.size(48.dp).motFocusRing()) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Open feedback in browser")
                }
            }
        }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.Center) {
            if (loadState != FeedbackLoadState.RENDERER_GONE) key(generation) {
                AndroidView(
                    factory = { context ->
                        FeedbackWebView(context, formUri,
                            onState = { loadState = it },
                            openExternal = ::browse,
                            chooseFiles = { intent: Intent -> runCatching { picker.launch(intent) }.isSuccess },
                            onPickerUnavailable = { message("Couldn't open the file picker. Try attaching your screenshot in a browser.") }
                        ).also { webView = it; it.start() }
                    },
                    modifier = Modifier.fillMaxSize().testTag("feedback-form"),
                    onReset = null,
                    update = { it.visibility = if (loadState == FeedbackLoadState.READY) View.VISIBLE else View.INVISIBLE },
                    onRelease = { it.release(); if (webView === it) webView = null },
                )
            }
            when (loadState) {
                FeedbackLoadState.LOADING -> Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    CircularProgressIndicator()
                    Text("Opening feedback…", style = MaterialTheme.typography.bodyMedium)
                }
                FeedbackLoadState.FAILED, FeedbackLoadState.RENDERER_GONE -> Column(Modifier.widthIn(max = 440.dp).fillMaxHeight()
                    .verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
                    Text("Couldn't open the form", style = MaterialTheme.typography.titleLarge)
                    Text("Feedback needs an internet connection. Check your connection and try again, or open the form in your browser.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { loadState = FeedbackLoadState.LOADING; generation++ },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing().testTag("retry-feedback")) { Text("Try again") }
                    OutlinedButton(onClick = { browse(formUri) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing()) {
                        Text("Open in browser")
                    }
                }
                FeedbackLoadState.READY -> Unit
            }
        }
    }
}
