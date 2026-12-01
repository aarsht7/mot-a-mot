package com.aarsht7.motamot.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aarsht7.motamot.model.*

@Composable
fun RoundAction(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Icon(icon, label, Modifier.size(21.dp))
    }
}

@Composable
fun PageTitle(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.displaySmall)
    Spacer(Modifier.height(6.dp))
    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun StatusPill(knowledge: Knowledge) {
    val label = when(knowledge) { Knowledge.NEW -> "New word"; Knowledge.AGAIN -> "Review again"; Knowledge.LEARNING -> "Learning"; Knowledge.KNOWN -> "Known" }
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
        Text(label, Modifier.padding(horizontal = 11.dp, vertical = 5.dp), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
fun BottomBar(selected: Destination, onSelect: (Destination) -> Unit) {
    Surface(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp).widthIn(max = 540.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        shadowElevation = 12.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Destination.entries.forEach { destination ->
                val icon = when(destination) {
                    Destination.STUDY -> Icons.Outlined.Style
                    Destination.WORDS -> Icons.Outlined.MenuBook
                    Destination.PROGRESS -> Icons.Outlined.BarChart
                    Destination.SETTINGS -> Icons.Outlined.Tune
                }
                val current = destination == selected
                TextButton(onClick = { onSelect(destination) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).semantics { this.selected = current; role = Role.Tab },
                    shape = RoundedCornerShape(23.dp), contentPadding = PaddingValues(vertical = 7.dp, horizontal = 2.dp),
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = if(current) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                        contentColor = if(current) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(icon, null, Modifier.size(21.dp))
                        Text(destination.title, style = MaterialTheme.typography.bodySmall, fontWeight = if(current) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyState(title: String, detail: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(15.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Icon(Icons.Outlined.DoneAll, null, Modifier.padding(22.dp).size(28.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(detail, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if(action != null) OutlinedButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(action) }
    }
}
