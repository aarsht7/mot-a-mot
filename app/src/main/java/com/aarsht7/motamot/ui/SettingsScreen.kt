package com.aarsht7.motamot.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aarsht7.motamot.BuildConfig
import com.aarsht7.motamot.StudyState
import com.aarsht7.motamot.model.*

@Composable
private fun SettingGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Eyebrow(title, Modifier.padding(start = 4.dp))
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
        }
    }
}

@Composable
private fun SwitchSetting(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().motFocusRing(RoundedCornerShape(14.dp))
        .toggleable(value = checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
fun SettingsScreen(state: StudyState, onPreferences: ((Preferences) -> Preferences) -> Unit,
                   onExport: () -> Unit, onImport: () -> Unit, onWordsUpdate: () -> Unit,
                   onAppUpdate: () -> Unit, onRelease: () -> Unit, onSource: () -> Unit, onHelp: () -> Unit,
                   onAddWidget: () -> Unit, onFeedback: () -> Unit, onPrivacy: () -> Unit) {
    val p = state.data.preferences
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)) {
        PageTitle("Make it yours.", "A comfortable place to keep learning.")
        SettingGroup("Appearance") {
            Text("Theme", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { theme ->
                    MotFilterChip(theme == p.theme, { onPreferences { it.copy(theme = theme) } },
                        label = { Text(theme.name.lowercase().replaceFirstChar(Char::titlecase)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            SwitchSetting("Gentler motion", "Use less movement when swiping cards.", p.reducedMotion) { value -> onPreferences { it.copy(reducedMotion = value) } }
            SwitchSetting("Haptic feedback", "A small tap when a review is saved.", p.haptics) { value -> onPreferences { it.copy(haptics = value) } }
        }
        SettingGroup("Your practice") {
            LevelSelector(state.deck?.words.orEmpty(), p.practiceLevel, { level -> onPreferences { it.copy(practiceLevel = level) } },
                p.includeInformal, { include -> onPreferences { it.copy(includeInformal = include) } })
            Text("Daily goal", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 15, 30).forEach { goal ->
                    MotFilterChip(goal == p.goal, { onPreferences { it.copy(goal = goal) } }, label = { Text("$goal / day") }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Text("A goal counts reviews, including another look at the same word.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Comfortable recall time", style = MaterialTheme.typography.titleMedium)
            Text("A right swipe after this time stays in Learning. There is no countdown to race.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(8, 12, 20, 30).forEach { seconds ->
                    MotFilterChip(seconds == p.recallSeconds, { onPreferences { it.copy(recallSeconds = seconds) } },
                        label = { Text("${seconds}s") }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            SwitchSetting("English → French", "Practise producing the French word.", p.reverse) { value -> onPreferences { it.copy(reverse = value) } }
            SwitchSetting("Show review buttons", "An alternative to swiping. Also shown with TalkBack.", p.showRatingButtons) { value -> onPreferences { it.copy(showRatingButtons = value) } }
        }
        SettingGroup("Home-screen practice") {
            Text("One small deck at a time", style = MaterialTheme.typography.titleMedium)
            Text("Practise 15 words and short sentences without opening the app. Your next deck becomes available an hour after you finish, or sooner with New deck now.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onAddWidget, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing()) {
                Text("Add practice widget")
            }
        }
        SettingGroup("Your progress") {
            Text("Saved on this device", style = MaterialTheme.typography.titleMedium)
            Text("No account or tracking. Export a backup before moving phones or uninstalling the app. A backup includes your settings and study history.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onExport, modifier = Modifier.weight(1f).heightIn(min = 48.dp).motFocusRing()) { Text("Export backup") }
                OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f).heightIn(min = 48.dp).motFocusRing()) { Text("Restore") }
            }
        }
        SettingGroup("Updates") {
            Text("Word deck · v${state.deck?.version ?: 1}", style = MaterialTheme.typography.titleMedium)
            Text("${state.deck?.words?.size ?: 0} words available offline. New word decks keep your existing progress.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onWordsUpdate, enabled = !state.updating, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing()) {
                Text(if(state.updating) "Checking updates…" else "Update words")
            }
            Text("App · ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Text("App downloads open on GitHub. Android asks you to approve installation.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onAppUpdate, enabled = !state.updating, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing()) { Text("Check app updates") }
            if(state.releaseUrl != null) Button(onClick = onRelease, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing()) {
                Text("View update"); Spacer(Modifier.width(8.dp)); Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp))
            }
        }
        SettingGroup("Help & feedback") {
            Text("Help shape Mot à Mot", style = MaterialTheme.typography.titleMedium)
            Text("Report a problem, suggest words or share an idea. No account needed. The feedback form uses Tally and needs an internet connection.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onFeedback, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing().testTag("open-feedback")) {
                Text("Send feedback")
            }
            TextButton(onClick = onPrivacy, modifier = Modifier.heightIn(min = 48.dp).motFocusRing().testTag("privacy-policy")) {
                Text("Privacy policy")
            }
        }
        SettingGroup("Mot à Mot") {
            Text("Word by word.", style = MaterialTheme.typography.titleLarge)
            Text("An independent, open source French learning app. No ads. No analytics. Pronunciation uses your phone’s speech service; offline French voices can be installed in Android settings.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onHelp, modifier = Modifier.heightIn(min = 48.dp).motFocusRing()) { Text("How to practise") }
            TextButton(onClick = onSource, modifier = Modifier.heightIn(min = 48.dp).motFocusRing()) { Text("Source code & word corrections ↗") }
        }
        Spacer(Modifier.height(6.dp))
    }
}
