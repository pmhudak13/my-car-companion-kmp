package org.mycarcompanion.app.ui.mechanics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import org.mycarcompanion.app.data.models.MechanicJob

/** The job's required path. Optional sections ride along with whichever step is open. */
enum class JobStep(val label: String, val title: String) {
    ESTIMATE("Estimate", "Build the estimate and get it approved"),
    WORK("Work", "Do the work"),
    PAYMENT("Payment", "Send the invoice and get paid"),
}

/** Furthest step the job's data has unlocked. */
fun unlockedStep(job: MechanicJob, skippedApproval: Boolean): JobStep = when {
    job.status == "completed" -> JobStep.PAYMENT
    job.estimateApprovedAt != null || skippedApproval -> JobStep.WORK
    else -> JobStep.ESTIMATE
}

fun isStepDone(step: JobStep, job: MechanicJob, skippedApproval: Boolean): Boolean = when (step) {
    JobStep.ESTIMATE -> job.estimateApprovedAt != null || skippedApproval || job.status == "completed"
    JobStep.WORK -> job.status == "completed"
    JobStep.PAYMENT -> job.paymentReceived
}

private val stepSpring = spring<androidx.compose.ui.unit.IntSize>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

/** Numbered 1-2-3 progress row; finished steps can be tapped to reopen them. */
@Composable
fun JobStepper(open: JobStep, unlocked: JobStep, isDone: (JobStep) -> Boolean, onSelect: (JobStep) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        JobStep.entries.forEachIndexed { index, step ->
            val reachable = step.ordinal <= unlocked.ordinal
            val done = isDone(step)
            val isOpen = step == open
            val circle by animateColorAsState(
                when {
                    isOpen -> MaterialTheme.colorScheme.primary
                    done -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(enabled = reachable && !isOpen) { onSelect(step) },
            ) {
                Box(
                    modifier = Modifier.size(32.dp).background(circle, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done && !isOpen) {
                        Icon(Icons.Default.Check, contentDescription = "Done", tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    } else {
                        Text(
                            "${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isOpen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    step.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isOpen) FontWeight.Bold else FontWeight.Medium,
                    color = if (reachable) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/** Big glanceable clock with one start/pause button that never moves. */
@Composable
fun JobTimerBar(job: MechanicJob, onStart: () -> Unit, onStop: () -> Unit) {
    var now by remember { mutableStateOf(Clock.System.now()) }
    LaunchedEffect(job.timerStartedAt) {
        now = Clock.System.now()
        while (job.timerStartedAt != null) {
            delay(1_000)
            now = Clock.System.now()
        }
    }
    val running = job.timerStartedAt != null
    val seconds = timerSeconds(job, now)
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (running) "Timer running" else "Job timer",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(timerClock(seconds), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        if (running) {
            OutlinedButton(onClick = onStop, modifier = Modifier.heightIn(min = 56.dp).width(140.dp)) {
                Icon(Icons.Default.Pause, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Pause", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Button(onClick = onStart, modifier = Modifier.heightIn(min = 56.dp).width(140.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (seconds == 0L) "Start" else "Resume", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/**
 * One step of the job. Open: its sections slide in. Finished and closed: a one-line summary
 * the mechanic can tap to reopen. Not reached yet: hidden, so only one question shows at a time.
 */
@Composable
fun JobStepSection(
    step: JobStep,
    open: Boolean,
    reached: Boolean,
    done: Boolean,
    summary: String,
    onOpen: () -> Unit,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = reached,
        enter = fadeIn() + expandVertically(stepSpring),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Column(modifier = Modifier.fillMaxWidth().animateContentSize(stepSpring)) {
            AnimatedVisibility(
                visible = !open,
                enter = fadeIn() + expandVertically(stepSpring),
                exit = fadeOut() + shrinkVertically(stepSpring),
            ) {
                Card(
                    onClick = onOpen,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (done) {
                            Icon(Icons.Default.Check, contentDescription = "Done", tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(step.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            if (summary.isNotBlank()) {
                                Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text("View", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            AnimatedVisibility(
                visible = open,
                enter = fadeIn() + expandVertically(stepSpring) + slideInVertically { it / 6 },
                exit = fadeOut() + shrinkVertically(stepSpring),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(step.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    content()
                }
            }
        }
    }
}

/** Header for a section that can be skipped, so required and optional read differently. */
@Composable
fun OptionalLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            "  $text · optional  ",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Full-width primary action, 56 dp tall for gloved or greasy thumbs. */
@Composable
fun BigActionButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/** Sticky header background so scrolled content doesn't show through. */
@Composable
fun StickyHeaderSurface(content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
        Column { content() }
    }
}
