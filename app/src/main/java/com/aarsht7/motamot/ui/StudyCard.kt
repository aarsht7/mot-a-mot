package com.aarsht7.motamot.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aarsht7.motamot.model.Word
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** Drag follows the finger exactly. Release velocity projects intent and drives the settle spring. */
@Composable
fun SwipeCard(word: Word, revealed: Boolean, reverse: Boolean, reducedMotion: Boolean,
              onReveal: () -> Unit, onRate: (Boolean, Long?) -> Unit, onRecallTime: () -> Long, onConjugate: () -> Unit,
              modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val position = remember(word.id) { Animatable(0f) }
    var dragPosition by remember(word.id) { mutableFloatStateOf(0f) }
    var dragging by remember(word.id) { mutableStateOf(false) }
    var committed by remember(word.id) { mutableStateOf(false) }
    var motion: Job? by remember(word.id) { mutableStateOf(null) }
    val latestRate by rememberUpdatedState(onRate)
    val latestRecallTime by rememberUpdatedState(onRecallTime)
    val latestReveal by rememberUpdatedState(onReveal)
    val currentOffset = if(dragging) dragPosition else position.value
    val shape = RoundedCornerShape(30.dp)
    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val slop = with(density) { 10.dp.toPx() }
        val gesture = Modifier.pointerInput(word.id, reducedMotion, widthPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                motion?.cancel()
                dragPosition = position.value
                dragging = true
                val startX = down.position.x
                val startY = down.position.y
                val origin = dragPosition
                val velocity = VelocityTracker()
                velocity.addPosition(down.uptimeMillis, down.position)
                var horizontal = false
                var cancelled = false
                var released = false
                do {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if(change.isConsumed) { cancelled = true; break }
                    val dx = change.position.x - startX
                    val dy = change.position.y - startY
                    velocity.addPosition(change.uptimeMillis, change.position)
                    if(!horizontal && (abs(dx) > slop || abs(dy) > slop)) {
                        if(abs(dy) > abs(dx)) { cancelled = true; break }
                        horizontal = true
                    }
                    if(horizontal) { dragPosition = origin + dx; change.consume() }
                    if(!change.pressed) { released = true; break }
                } while(true)
                val releasedAt = dragPosition
                val speed = if(horizontal && !cancelled) velocity.calculateVelocity().x else 0f
                val projected = releasedAt + (speed / 1000f) * 0.998f / (1 - 0.998f)
                val commit = released && !cancelled && horizontal && abs(projected) > widthPx * 0.36f
                val direction = sign(projected)
                val recallAtRelease = latestRecallTime()
                motion = scope.launch {
                    position.snapTo(releasedAt)
                    dragging = false
                    if(commit && !committed) {
                        // Keep this card interruptible until it has physically crossed the edge.
                        if(!reducedMotion) position.animateTo(direction * widthPx * 1.35f,
                            spring(dampingRatio = 0.85f, stiffness = 550f), initialVelocity = speed)
                        committed = true
                        latestRate(direction > 0, recallAtRelease)
                    } else {
                        if(reducedMotion) position.snapTo(0f)
                        else position.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = 650f), initialVelocity = speed)
                    }
                }
            }
        }
        Surface(Modifier.matchParentSize().graphicsLayer { translationY = 13.dp.toPx(); scaleX = 0.93f; rotationZ = 2f },
            shape = shape, color = MaterialTheme.colorScheme.surfaceVariant) {}
        Surface(Modifier.matchParentSize().graphicsLayer { translationY = 7.dp.toPx(); scaleX = 0.97f; rotationZ = -1f },
            shape = shape, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {}
        Surface(Modifier.fillMaxWidth().heightIn(min = minHeight).testTag("study-card")
            .graphicsLayer {
                translationX = if(reducedMotion) 0f else currentOffset
                rotationZ = if(reducedMotion) 0f else (currentOffset / widthPx * 12f).coerceIn(-16f, 16f)
                alpha = if(reducedMotion) 1f else (1f - abs(currentOffset) / (widthPx * 4f)).coerceIn(0.55f, 1f)
            }.then(gesture).semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Review again") { latestRate(false, null); true },
                    CustomAccessibilityAction("I know it") { latestRate(true, null); true },
                )
            }, shape = shape, shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column(Modifier.heightIn(min = 48.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                        Eyebrow((if(word.kind == "noun") "${word.kind} · ${when(word.gender){ "m" -> "masculine"; "f" -> "feminine"; else -> "masc. / fem." }}" else word.kind) +
                            word.level?.let { " · ${it.name}" }.orEmpty())
                        if (word.informal) InformalTag()
                    }
                    if(word.kind == "verb") TextButton(onClick = onConjugate,
                        contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.heightIn(min = 48.dp).motFocusRing()) {
                        Icon(Icons.Outlined.AutoStories, null, Modifier.size(16.dp), tint = MaterialTheme.motColors.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("Conjugate", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp).motFocusRing(RoundedCornerShape(18.dp)).clickable(onClickLabel = "Reveal meaning", onClick = latestReveal)
                    .testTag("reveal-area"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    AdaptiveCardText(if(reverse) word.english else word.french,
                        MaterialTheme.typography.headlineLarge.copy(fontFamily = if(reverse) FontFamily.SansSerif else FontFamily.Serif,
                            letterSpacing = (-0.8).sp, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center),
                        minSp = 20, maxSp = 44, preferredLines = 3, modifier = Modifier.testTag("card-prompt"))
                    Spacer(Modifier.height(18.dp))
                    if(revealed) AdaptiveCardText(if(reverse) word.french else word.english,
                        MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center),
                        minSp = 18, maxSp = 21, preferredLines = 2, modifier = Modifier.testTag("translation"))
                    else FilledTonalIconButton(onClick = latestReveal,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                        modifier = Modifier.size(48.dp).motFocusRing().testTag("reveal-button")) {
                        Icon(Icons.Outlined.Visibility, "Reveal meaning", Modifier.size(23.dp))
                    }
                }
                if(revealed) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(15.dp))
                    Text(word.example, Modifier.testTag("card-example"), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(5.dp))
                    Text(word.exampleEnglish, Modifier.testTag("card-example-english"), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if(word.note.isNotEmpty()) Text(word.note, Modifier.padding(top = 8.dp).testTag("card-note"), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Eyebrow(if(reverse) "English" else "French")
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Eyebrow(if(reverse) "French" else "English")
                }
                Spacer(Modifier.height(5.dp))
            }
        }
        val swipeColors = if(currentOffset > 0) MaterialTheme.motColors.known else MaterialTheme.motColors.unknown
        if(abs(currentOffset) > slop * 2) Surface(modifier = Modifier.align(Alignment.TopCenter).padding(top = 70.dp)
            .graphicsLayer { alpha = (abs(currentOffset) / (widthPx * 0.22f)).coerceIn(0f, 1f) },
            color = swipeColors.container,
            shape = RoundedCornerShape(14.dp), shadowElevation = 2.dp) {
            Text(if(currentOffset > 0) "I KNOW IT" else "REVIEW AGAIN", Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                style = MaterialTheme.typography.labelLarge, color = swipeColors.content)
        }
    }
}
