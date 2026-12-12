package com.aarsht7.motamot

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.aarsht7.motamot.data.REPOSITORY_URL
import com.aarsht7.motamot.data.readLimited
import com.aarsht7.motamot.model.*
import com.aarsht7.motamot.ui.*
import com.aarsht7.motamot.widget.WidgetUpdates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val vm: StudyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            MotTheme(state.data.preferences.theme) { App(state) }
        }
    }

    private fun open(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { vm.message("No browser is available to open this link") }
    }

    @Composable
    private fun App(state: StudyState) {
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        var showHelp by rememberSaveable { mutableStateOf(false) }
        var conjugationId by rememberSaveable { mutableStateOf<String?>(null) }
        var pendingImport by remember { mutableStateOf<String?>(null) }
        var speechReady by remember { mutableStateOf(false) }
        var engine by remember { mutableStateOf<TextToSpeech?>(null) }
        val owner = LocalLifecycleOwner.current
        val view = LocalView.current
        val background = MaterialTheme.colorScheme.background
        val lightBar = background.red * 0.299f + background.green * 0.587f + background.blue * 0.114f > 0.5f
        SideEffect {
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = lightBar
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = lightBar
        }

        DisposableEffect(Unit) {
            engine = TextToSpeech(this@MainActivity) { status ->
                if(status == TextToSpeech.SUCCESS) {
                    val available = engine?.setLanguage(Locale.FRANCE)
                    speechReady = available != null && available != TextToSpeech.LANG_MISSING_DATA && available != TextToSpeech.LANG_NOT_SUPPORTED
                    engine?.setSpeechRate(0.87f)
                }
            }
            onDispose { engine?.stop(); engine?.shutdown(); engine = null }
        }
        val blocked = state.loading || !state.data.welcomed || showHelp || conjugationId != null || pendingImport != null
        DisposableEffect(owner, state.destination, blocked, state.current?.id) {
            fun sync() { vm.setActive(!blocked && state.destination == Destination.STUDY && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
            val observer = LifecycleEventObserver { _, _ -> sync(); if(!owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) engine?.stop() }
            owner.lifecycle.addObserver(observer)
            sync()
            onDispose { owner.lifecycle.removeObserver(observer); vm.setActive(false) }
        }

        val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if(uri != null) scope.launch {
                val data = vm.export()
                val success = withContext(Dispatchers.IO) { runCatching {
                    requireNotNull(contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(data) }
                }.isSuccess }
                vm.message(if(success) "Backup exported" else "Couldn't export the backup. Try another location.")
            }
        }
        val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if(uri != null) scope.launch {
                val data = withContext(Dispatchers.IO) { runCatching {
                    requireNotNull(contentResolver.openInputStream(uri)).use { it.readLimited(8 * 1024 * 1024) }
                }.getOrNull() }
                if(data != null) pendingImport = data else vm.message("Couldn't read the backup file")
            }
        }
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(state.notice) {
            val notice = state.notice
            if(notice != null) {
                snackbar.showSnackbar(notice, duration = SnackbarDuration.Short)
                vm.clearNotice()
            }
        }

        Scaffold(containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Box(Modifier.statusBarsPadding().fillMaxWidth().padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center) {
                    Image(painterResource(if (lightBar) R.drawable.brand_wordmark_light else R.drawable.brand_wordmark_dark),
                        contentDescription = "Mot à Mot", modifier = Modifier.width(84.dp).height(72.dp).testTag("brand-logo"))
                    if (state.destination == Destination.STUDY && state.canShuffle) {
                        Row(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.End) {
                            RoundAction("Shuffle deck", Icons.Outlined.Shuffle) {
                                engine?.stop()
                                vm.shuffle()
                            }
                        }
                    }
                }
            },
            bottomBar = { Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
                BottomBar(state.destination, vm::navigate)
            } },
            snackbarHost = { SnackbarHost(snackbar) }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                    when {
                        state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        state.error != null -> EmptyState("Couldn't open your words", state.error, "Try again", vm::load)
                        else -> when(state.destination) {
                            Destination.STUDY -> StudyScreen(state, vm::setMode, { vm.reveal() }, { knows, elapsed ->
                                if(state.data.preferences.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.rate(knows, elapsed)
                            }, vm::elapsedRecall, vm::undo, { vm.markAssisted(); conjugationId = state.current?.id }, {
                                if(speechReady) {
                                    // Hearing French reveals the answer in reverse practice.
                                    vm.markAssisted()
                                    engine?.speak(state.current?.french.orEmpty(), TextToSpeech.QUEUE_FLUSH, null, "word")
                                } else vm.message("Install a French voice in Android's Text-to-speech settings to listen")
                            }, vm::rebuild, vm::selectLevel, vm::includeInformal)
                            Destination.WORDS -> WordsScreen(state, vm::practice, vm::selectLevel, vm::includeInformal)
                            Destination.PROGRESS -> ProgressScreen(state)
                            Destination.SETTINGS -> SettingsScreen(state, vm::preferences,
                                { export.launch("mot-a-mot-backup.json") }, { restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                                vm::updateWords, vm::checkAppUpdate, { state.releaseUrl?.let(::open) }, { open(REPOSITORY_URL) }, { showHelp = true }, {
                                    val requested = runCatching { WidgetUpdates.requestPin(this@MainActivity) }.getOrDefault(false)
                                    if (!requested) vm.message("Long-press your home screen, choose Widgets, then Mot à Mot")
                                }, onFeedback = {
                                    startActivity(Intent(this@MainActivity, FeedbackActivity::class.java)
                                        .putExtra(FeedbackActivity.EXTRA_DECK_VERSION, state.deck?.version ?: 0))
                                }, onPrivacy = { open("$REPOSITORY_URL/blob/main/docs/privacy.md") })
                        }
                    }
                }
            }
        }
        if(!state.loading && state.error == null && (!state.data.welcomed || showHelp)) WelcomeSheet { vm.welcome(); showHelp = false }
        state.deck?.words?.firstOrNull { it.id == conjugationId }?.let { word -> ConjugationSheet(word) { conjugationId = null } }
        if(pendingImport != null) AlertDialog(onDismissRequest = { pendingImport = null },
            title = { Text("Restore this backup?") }, text = { Text("It will replace the progress and settings on this device. Export your current progress first if you'd like to keep it.") },
            confirmButton = { TextButton(onClick = { pendingImport?.let(vm::importBackup); pendingImport = null }, modifier = Modifier.motFocusRing()) { Text("Restore") } },
            dismissButton = { TextButton(onClick = { pendingImport = null }, modifier = Modifier.motFocusRing()) { Text("Cancel") } })
    }
}
