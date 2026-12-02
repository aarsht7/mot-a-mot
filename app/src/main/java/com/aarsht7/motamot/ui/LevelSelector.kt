package com.aarsht7.motamot.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aarsht7.motamot.model.*

@Composable
fun LevelSelector(words: List<Word>, selected: CefrLevel?, onSelect: (CefrLevel?) -> Unit,
                  includeInformal: Boolean, onIncludeInformal: (Boolean) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Practice level", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box {
                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)
                    .motFocusRing().testTag("practice-level-picker")) {
                    Text(selected?.name ?: "All levels")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp))
                }
                DropdownMenu(expanded, onDismissRequest = { expanded = false },
                    modifier = Modifier.widthIn(min = 250.dp, max = 320.dp).heightIn(max = 420.dp)) {
                    val options: List<CefrLevel?> = listOf(null) + CefrLevel.entries
                    options.forEach { level ->
                        val count = words.count { it.matchesPractice(level, includeInformal) }
                        DropdownMenuItem(text = {
                            Column {
                                Text(if (level == null) "All levels" else "${level.name} · ${level.description}")
                                Text("$count ${if (count == 1) "word" else "words"}", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }, onClick = { expanded = false; onSelect(level) },
                            trailingIcon = { if (selected == level) Icon(Icons.Outlined.Check, "Selected", Modifier.size(20.dp)) },
                            modifier = Modifier.heightIn(min = 56.dp).testTag("practice-level-${level?.name ?: "all"}"))
                    }
                    HorizontalDivider()
                    Text("Suggested word difficulty. Changing filters starts a fresh widget deck; your reviews are kept.",
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.width(IntrinsicSize.Max).heightIn(min = 48.dp).motFocusRing(RoundedCornerShape(14.dp))
                .toggleable(value = includeInformal, role = Role.Checkbox, onValueChange = onIncludeInformal)
                .padding(end = 8.dp).testTag("include-informal"), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = includeInformal, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
                Text("Include informal", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
