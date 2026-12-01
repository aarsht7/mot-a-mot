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
                onListen: () -> Unit, onRefresh: () -> Unit) {
    val context = LocalContext.current
    val spokenControls = (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager).isTouchExplorationEnabled
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cardHeight = (maxHeight - 337.dp).coerceIn(340.dp, 430.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.fillMaxWidth()) { PageTitle("One word closer.", "A little French, every day.") }
            Spacer(Modifier.height(20.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                StudyMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(selected = state.mode == mode, onClick = { onMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, StudyMode.entries.size), icon = {},
                        modifier = Modifier.heightIn(min = 48.dp).motFocusRing(SegmentedButtonDefaults.itemShape(index, StudyMode.entries.size)),
                        label = { Text(mode.title, style = MaterialTheme.typography.labelLarge) })
                }
            }
            Spacer(Modifier.height(17.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                StatusPill(state.current?.let { state.data.reviews[it.id]?.knowledge } ?: Knowledge.NEW)
                Text("${state.today} / ${state.data.preferences.goal} today", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(14.dp))
            val word = state.current
            if(word != null) {
                key(word.id) {
                    SwipeCard(word, state.revealed, state.data.preferences.reverse, state.data.preferences.reducedMotion,
                        onReveal, onRate, onRecallTime, onConjugate, Modifier.fillMaxWidth().height(cardHeight))
                }
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    RoundAction("Undo last swipe", Icons.AutoMirrored.Outlined.Undo, state.canUndo, onUndo)
                    Text("${state.queue.size} ${if(state.queue.size == 1) "word" else "words"} in this mix", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    RoundAction("Listen in French", Icons.AutoMirrored.Outlined.VolumeUp, onClick = onListen)
                }
                Spacer(Modifier.height(13.dp))
                if(state.data.preferences.showRatingButtons || spokenControls) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { onRate(false, null) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.motColors.unknown.content),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.motColors.unknown.content),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).motFocusRing().testTag("rate-again")) { Text("Review again") }
                        Button(onClick = { onRate(true, null) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.motColors.known.content,
                                contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).motFocusRing().testTag("rate-known")) { Text("I know it") }
                    }
                } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("←  Review again", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("I know it  →", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Box(Modifier.fillMaxWidth().heightIn(min = cardHeight), contentAlignment = Alignment.Center) {
                    EmptyState(if(state.sessionCount > 0) "A little further along." else "You're all caught up.",
                        if(state.mode == StudyMode.LEARNING) "Words you miss or recall slowly will appear here."
                        else "Your next reviews will appear when they're due. You can explore All words anytime.",
                        "Check for due words", onRefresh)
                }
                if(state.canUndo) TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 48.dp).motFocusRing()) { Text("Undo last swipe") }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
