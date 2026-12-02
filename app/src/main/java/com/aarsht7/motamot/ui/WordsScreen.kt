package com.aarsht7.motamot.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aarsht7.motamot.StudyState
import com.aarsht7.motamot.model.*
import java.text.Normalizer
import java.util.Locale

private fun normalized(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(Regex("\\p{M}"), "").lowercase(Locale.ROOT)

@Composable
fun WordsScreen(state: StudyState, onWord: (Word) -> Unit, onLevel: (CefrLevel?) -> Unit,
                onIncludeInformal: (Boolean) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    val level = state.data.preferences.practiceLevel
    val includeInformal = state.data.preferences.includeInformal
    val matches = remember(state.deck, state.data.reviews, query, filter, level, includeInformal) {
        state.deck?.words.orEmpty().filter {
            val r = state.data.reviews[it.id]?.knowledge ?: Knowledge.NEW
            it.matchesPractice(level, includeInformal) && (filter == "All" || filter == "Verbs" && it.kind == "verb" || filter == "Nouns" && it.kind == "noun" ||
                filter == "Learning" && r in setOf(Knowledge.AGAIN, Knowledge.LEARNING) || filter == "Known" && r == Knowledge.KNOWN) &&
                normalized("${it.french} ${it.english} ${it.topic} ${if (it.informal) "informal" else ""}").contains(normalized(query.trim()))
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp)) {
        item { PageTitle("Your words.", "Make yourself at home in French.") }
        item { LevelSelector(state.deck?.words.orEmpty(), level, onLevel, includeInformal, onIncludeInformal) }
        item {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 10.dp),
                leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Find a word or meaning") },
                label = { Text("Search words") }, shape = RoundedCornerShape(18.dp), singleLine = true)
        }
        item {
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Verbs", "Nouns", "Learning", "Known")) { label ->
                    MotFilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }
        item { Eyebrow("${matches.size} ${if(matches.size == 1) "word" else "words"}", Modifier.padding(vertical = 5.dp)) }
        if(matches.isEmpty()) item { EmptyState("No words here yet.", "Try another search or filter.") }
        items(matches, key = { it.id }) { word ->
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().motFocusRing(RoundedCornerShape(20.dp)).clickable(onClickLabel = "Study ${word.french}") { onWord(word) }) {
                Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(word.french, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(word.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${word.kind}${word.gender?.let { " · $it" }.orEmpty()}${word.level?.let { " · ${it.name}" }.orEmpty()} · ${word.topic}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (word.informal) InformalTag()
                    }
                    StatusPill(state.data.reviews[word.id]?.knowledge ?: Knowledge.NEW)
                }
            }
        }
    }
}
