package com.aarsht7.motamot.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aarsht7.motamot.model.TENSES
import com.aarsht7.motamot.model.Word

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConjugationSheet(word: Word, onDismiss: () -> Unit) {
    val tenses = TENSES.filter { it in word.conjugations }
    var tense by remember(word.id) { mutableStateOf(tenses.firstOrNull().orEmpty()) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Eyebrow("Verb · ${word.english}")
                Spacer(Modifier.height(8.dp))
                Text(word.french, style = MaterialTheme.typography.headlineMedium)
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tenses) { label -> MotFilterChip(label == tense, { tense = label }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp)) }
                }
            }
            item { Text(if(tense == "Subjonctif") "Forms follow « que »." else "Subject + verb form", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
            val persons = listOf("je / j’", "tu", "il / elle / on", "nous", "vous", "ils / elles")
            items(persons.indices.toList()) { index ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(persons[index], Modifier.weight(0.9f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(word.conjugations[tense]?.getOrNull(index).orEmpty(), Modifier.weight(1.3f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            item {
                Text("Compound tenses show masculine agreement. With être, agree the past participle with the subject: allé → allée, allés, allées. Other agreement depends on the sentence.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).motFocusRing()) { Text("Back to the card") } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomeSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 28.dp), verticalArrangement = Arrangement.spacedBy(22.dp),
            contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                Eyebrow("Bienvenue")
                Spacer(Modifier.height(8.dp))
                Text("A small daily ritual.", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text("Think of the meaning, reveal it, then make one simple choice.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { Instruction("01", "Tap to reveal", "Try to recall the word, then tap the eye or card to check its meaning.") }
            item { Instruction("02", "Swipe left to review again", "Missed words return sooner. A slip is easy to undo.") }
            item { Instruction("03", "Swipe right when you know it", "Slow recall stays in Learning. There is no visible timer or pressure.") }
            item { Text("With review buttons enabled, the cross means Again and the checkmark means Know it. The widget uses the same icons, plus undo and refresh arrows.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { Text("Verbs have conjugation tables at the top. Nouns show gender. Listening or checking conjugations counts as help, so the word stays in Learning.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).motFocusRing()) { Text("Let's learn") } }
        }
    }
}

@Composable
private fun Instruction(number: String, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(number, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
