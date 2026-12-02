package com.aarsht7.motamot.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aarsht7.motamot.model.*
import com.aarsht7.motamot.R

@Composable
fun InformalTag() {
    Surface(modifier = Modifier.width(IntrinsicSize.Max), color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shape = RoundedCornerShape(8.dp)) {
        Text(stringResource(R.string.informal_tag), Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).testTag("informal-tag"),
            style = MaterialTheme.typography.labelLarge)
    }
}

/** A solid focus boundary stays visible independently of subtle decorative borders. */
fun Modifier.motFocusRing(shape: Shape = CircleShape): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val ring = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.motColors.transparent
    val gap = if (focused) MaterialTheme.colorScheme.surface else MaterialTheme.motColors.transparent
    onFocusChanged { focused = it.isFocused }.border(2.dp, ring, shape).border(4.dp, gap, shape)
}

@Composable
fun MotFilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    FilterChip(selected = selected, onClick = onClick, label = label,
        modifier = modifier.motFocusRing(RoundedCornerShape(8.dp)),
        border = BorderStroke(1.dp, if (selected) colors.secondary else colors.outline),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.motColors.transparent, labelColor = colors.onSurface,
            selectedContainerColor = colors.secondaryContainer, selectedLabelColor = colors.onSecondaryContainer,
        ))
}

@Composable
fun RoundAction(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp).motFocusRing(),
        border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
        colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary)) {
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
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = color)
}

@Composable
fun StatusPill(knowledge: Knowledge) {
    val label = when(knowledge) { Knowledge.NEW -> "New word"; Knowledge.AGAIN -> "Review again"; Knowledge.LEARNING -> "Learning"; Knowledge.KNOWN -> "Known" }
    val colors = MaterialTheme.motColors.knowledge(knowledge)
    Surface(color = colors.container, shape = CircleShape,
        border = if (knowledge == Knowledge.LEARNING) BorderStroke(1.dp, MaterialTheme.motColors.cappuccino) else null) {
        Text(label, Modifier.padding(horizontal = 11.dp, vertical = 5.dp), style = MaterialTheme.typography.bodySmall,
            color = colors.content)
    }
}

@Composable
fun BottomBar(selected: Destination, onSelect: (Destination) -> Unit) {
    Surface(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp).widthIn(max = 540.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp), color = MaterialTheme.motColors.navigation,
        shadowElevation = 4.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Destination.entries.forEach { destination ->
                val icon = when(destination) {
                    Destination.STUDY -> Icons.Outlined.Style
                    Destination.WORDS -> Icons.Outlined.MenuBook
                    Destination.PROGRESS -> Icons.Outlined.BarChart
                    Destination.SETTINGS -> Icons.Outlined.Tune
                }
                val current = destination == selected
                TextButton(onClick = { onSelect(destination) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                    .motFocusRing(RoundedCornerShape(23.dp)).semantics { this.selected = current; role = Role.Tab },
                    shape = RoundedCornerShape(23.dp), contentPadding = PaddingValues(vertical = 7.dp, horizontal = 2.dp),
                    border = if (current) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = if(current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.motColors.transparent,
                        contentColor = if(current) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)) {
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
        if(action != null) OutlinedButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp).motFocusRing()) { Text(action) }
    }
}
