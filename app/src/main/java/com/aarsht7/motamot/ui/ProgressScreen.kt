package com.aarsht7.motamot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aarsht7.motamot.StudyState
import com.aarsht7.motamot.model.*
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ProgressScreen(state: StudyState) {
    val words = state.deck?.words.orEmpty()
    val counts = Knowledge.entries.associateWith { knowledge -> words.count { (state.data.reviews[it.id]?.knowledge ?: Knowledge.NEW) == knowledge } }
    val today = LocalDate.now()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageTitle("Look how far.", "Small moments. Lasting progress.")
        Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow("Today's practice", color = MaterialTheme.colorScheme.onPrimaryContainer)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${state.today}", fontSize = 48.sp, lineHeight = 52.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(" / ${state.data.preferences.goal} reviews", Modifier.padding(bottom = 5.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                LinearProgressIndicator(progress = { (state.today.toFloat() / state.data.preferences.goal).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp), trackColor = MaterialTheme.colorScheme.secondaryContainer)
                Text("${ReviewEngine.streak(state.data.dailyCounts, today)} day streak", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("This week", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth().height(114.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    (6 downTo 0).forEach { offset ->
                        val day = today.minusDays(offset.toLong())
                        val count = state.data.dailyCounts[day.toString()] ?: 0
                        val label = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH)
                        Column(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = "$day: $count reviews" },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.fillMaxWidth().height((5 + 65 * (count.toFloat() / state.data.preferences.goal).coerceIn(0f, 1f)).dp)
                                    .background(if(count == 0) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)))
                            }
                            Text(label, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Text("A growing vocabulary", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(Triple("Known", counts.getValue(Knowledge.KNOWN), Knowledge.KNOWN),
                Triple("Learning", counts.getValue(Knowledge.LEARNING) + counts.getValue(Knowledge.AGAIN), Knowledge.LEARNING)).forEach { (label, count, knowledge) ->
                val colors = MaterialTheme.motColors.knowledge(knowledge)
                Surface(Modifier.weight(1f), shape = RoundedCornerShape(22.dp), color = colors.container) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("$count", style = MaterialTheme.typography.headlineMedium, color = colors.content)
                        Text(label, color = colors.content, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Text("${counts.getValue(Knowledge.NEW)} new words to discover. “Known” means recalled confidently; future reviews keep that knowledge fresh.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
    }
}
