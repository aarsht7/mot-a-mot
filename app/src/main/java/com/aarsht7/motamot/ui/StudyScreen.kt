package com.aarsht7.motamot.ui

import android.view.accessibility.AccessibilityManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.aarsht7.motamot.StudyState
import com.aarsht7.motamot.model.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(state: StudyState, onMode: (StudyMode) -> Unit, onReveal: () -> Unit,
                onRate: (Boolean, Long?) -> Unit, onRecallTime: () -> Long, onUndo: () -> Unit, onConjugate: () -> Unit,
                onListen: () -> Unit, onRefresh: () -> Unit, onLevel: (CefrLevel?) -> Unit,
                onIncludeInformal: (Boolean) -> Unit) {
    val context = LocalContext.current
    val spokenControls = (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager).isTouchExplorationEnabled
    val scroll = rememberScrollState()
    val level = state.data.preferences.practiceLevel
    val includeInformal = state.data.preferences.includeInformal
    val available = state.deck?.words.orEmpty().filter { it.matchesPractice(level, includeInformal) }
    LaunchedEffect(state.mode, state.singleWordPractice, level, includeInformal) { scroll.scrollTo(0) }
    val description = if (state.singleWordPractice) "Practising a selected word. Choose a mix to explore the deck." else when (state.mode) {
        StudyMode.DAILY -> "Due reviews and words you haven't studied yet."
        StudyMode.LEARNING -> "Another look at the words you're practising."
        StudyMode.ALL -> "Every word, including reviews scheduled for later."
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cardHeight = (maxHeight - 391.dp).coerceIn(320.dp, 430.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.fillMaxWidth()) { PageTitle("One word closer.", description) }
            Spacer(Modifier.height(20.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                StudyMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(selected = state.mode == mode && !state.singleWordPractice, onClick = { onMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, StudyMode.entries.size), icon = {},
                        modifier = Modifier.heightIn(min = 48.dp).motFocusRing(SegmentedButtonDefaults.itemShape(index, StudyMode.entries.size))
                            .testTag("study-mode-${mode.name.lowercase()}"),
                        label = { Text(mode.title, style = MaterialTheme.typography.labelLarge) })
                }
            }
            Spacer(Modifier.height(6.dp))
            LevelSelector(state.deck?.words.orEmpty(), level, onLevel, includeInformal, onIncludeInformal)
            Spacer(Modifier.height(11.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                StatusPill(state.current?.let { state.data.reviews[it.id]?.knowledge } ?: Knowledge.NEW)
                Text("${state.today} / ${state.data.preferences.goal} today", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(14.dp))
            val word = state.current
            if(word != null) {
                key(state.mode, state.singleWordPractice, level, includeInformal, word.id) {
                    SwipeCard(word, state.revealed, state.data.preferences.reverse, state.data.preferences.reducedMotion,
                        onReveal, onRate, onRecallTime, onConjugate, Modifier.fillMaxWidth().heightIn(min = cardHeight))
                }
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    RoundAction("Undo last swipe", Icons.AutoMirrored.Outlined.Undo, state.canUndo, onUndo)
                    Text(if (state.singleWordPractice) "Selected word" else "${state.queue.size} ${if(state.queue.size == 1) "word" else "words"} in ${state.mode.title}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    RoundAction("Listen in French", Icons.AutoMirrored.Outlined.VolumeUp, onClick = onListen)
                }
                Spacer(Modifier.height(13.dp))
                if(state.data.preferences.showRatingButtons || spokenControls) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedIconButton(onClick = { onRate(false, null) },
                            colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = MaterialTheme.motColors.unknown.content),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.motColors.unknown.content),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).motFocusRing().testTag("rate-again")) {
                            Icon(Icons.Outlined.Close, "Review again", Modifier.size(24.dp))
                        }
                        FilledIconButton(onClick = { onRate(true, null) },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.motColors.known.content,
                                contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).motFocusRing().testTag("rate-known")) {
                            Icon(Icons.Outlined.Check, "I know it", Modifier.size(24.dp))
                        }
                    }
                } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("←  Review again", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("I know it  →", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Box(Modifier.fillMaxWidth().heightIn(min = cardHeight), contentAlignment = Alignment.Center) {
                    EmptyState(when {
                        available.isEmpty() -> "No words match these filters."
                        state.singleWordPractice -> "Word reviewed."
                        state.mode == StudyMode.ALL -> "All words reviewed."
                        state.sessionCount > 0 -> "A little further along."
                        else -> "You're all caught up."
                    }, if (available.isEmpty()) "Try another level or include informal words. Your progress is kept."
                    else if (state.singleWordPractice) "Choose All words to keep practising the full deck." else when (state.mode) {
                        StudyMode.ALL -> "You've reached the end of the full deck. Start again whenever you like."
                        StudyMode.LEARNING -> "Words you miss or recall slowly will appear here."
                        StudyMode.DAILY -> "Your next reviews will appear when they're due. Explore the full deck with All words."
                    }, when {
                        available.isEmpty() -> "Show all words"
                        state.singleWordPractice -> "Explore all words"
                        state.mode == StudyMode.ALL -> "Start all words again"
                        else -> "Check for due words"
                    }, when {
                        available.isEmpty() -> ({ onLevel(null); onIncludeInformal(true) })
                        state.singleWordPractice -> ({ onMode(StudyMode.ALL) })
                        else -> onRefresh
                    })
                }
                if(state.canUndo) TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 48.dp).motFocusRing()) { Text("Undo last swipe") }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
