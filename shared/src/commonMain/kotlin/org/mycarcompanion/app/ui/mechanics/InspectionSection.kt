package org.mycarcompanion.app.ui.mechanics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import org.koin.compose.koinInject
import org.mycarcompanion.app.data.models.InspectionPackage
import org.mycarcompanion.app.data.models.JobInspection
import org.mycarcompanion.app.data.models.JobInspectionItem
import org.mycarcompanion.app.data.models.JobInspectionItemUpdate
import org.mycarcompanion.app.data.models.MechanicJobMedia
import org.mycarcompanion.app.data.repository.InspectionRepository
import org.mycarcompanion.app.data.repository.MechanicJobMediaRepository
import org.mycarcompanion.app.data.repository.ProfileRepository
import org.mycarcompanion.app.platform.rememberBinaryFilePickerLauncher

private val statusColors = linkedMapOf(
    "green" to Color(0xFF2E7D32),
    "yellow" to Color(0xFFF9A825),
    "red" to Color(0xFFC62828),
)
private val statusLabels = mapOf("green" to "Good", "yellow" to "Soon", "red" to "Fix now")

/**
 * Mechanic Pro: run one of the shop's inspection packages on this job and mark each item.
 * [onChanged] lets the job screen pick up the fee line and new photos.
 */
@Composable
fun InspectionSection(jobId: String, onManagePackages: () -> Unit, onUpgrade: () -> Unit, onChanged: () -> Unit) {
    val repo: InspectionRepository = koinInject()
    val mediaRepo: MechanicJobMediaRepository = koinInject()
    val profileRepo: ProfileRepository = koinInject()
    val scope = rememberCoroutineScope()
    var isPro by remember { mutableStateOf(false) }
    var inspection by remember { mutableStateOf<JobInspection?>(null) }
    var items by remember { mutableStateOf<List<JobInspectionItem>>(emptyList()) }
    var packages by remember { mutableStateOf<List<InspectionPackage>>(emptyList()) }
    var media by remember { mutableStateOf<Map<String, MechanicJobMedia>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var photoFor by remember { mutableStateOf<JobInspectionItem?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            val found = repo.getInspection(jobId).getOrNull()
            inspection = found
            items = found?.let { repo.getItems(it.id).getOrNull() }.orEmpty()
            media = mediaRepo.getMediaForJob(jobId).getOrNull().orEmpty().associateBy { it.id }
            if (found == null) packages = repo.getPackages().getOrNull().orEmpty()
            loaded = true
        }
    }

    fun act(notifyJob: Boolean = false, action: suspend () -> Result<*>) {
        scope.launch {
            busy = true
            action().onSuccess { error = null; reload(); if (notifyJob) onChanged() }
                .onFailure { error = it.message ?: "Something went wrong" }
            busy = false
        }
    }

    fun mark(item: JobInspectionItem, status: String?, note: String? = item.note, mediaId: String? = item.mediaId) {
        val needsDetail = status == "yellow" || status == "red"
        // optimistic, so tapping down a long checklist doesn't wait on the network
        val update = JobInspectionItemUpdate(status, note.takeIf { needsDetail }?.trim()?.ifBlank { null }, mediaId.takeIf { needsDetail })
        items = items.map { if (it.id == item.id) it.copy(status = update.status, note = update.note, mediaId = update.mediaId) else it }
        scope.launch { repo.updateItem(item.id, update).onFailure { error = it.message; reload() } }
    }

    val picker = rememberBinaryFilePickerLauncher { fileName, base64, mimeType ->
        val item = photoFor ?: return@rememberBinaryFilePickerLauncher
        photoFor = null
        act(notifyJob = true) {
            mediaRepo.uploadMedia(jobId, "insp-${item.id.take(8)}-${Clock.System.now().toEpochMilliseconds()}-$fileName", base64, mimeType, item.label, "inspection")
                .mapCatching { m -> repo.updateItem(item.id, JobInspectionItemUpdate(item.status, item.note, m.id)).getOrThrow() }
        }
    }

    LaunchedEffect(jobId) {
        isPro = profileRepo.getMyProfile().getOrNull()?.isMechanicPro == true
        reload()
    }
    if (!loaded) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val current = inspection
        Text(current?.packageName ?: "Inspection", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        when {
            current == null && !isPro -> {
                Text(
                    "Sell inspections with your own packages and prices. Mark items green, yellow or red with notes and photos, " +
                        "and the customer gets a report with the invoice. Part of Mechanic Pro.",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = onUpgrade) { Text("See Mechanic Pro") }
            }
            current == null && packages.isEmpty() -> {
                Text("Set up the inspection packages you sell, then run one on this job.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = onManagePackages) { Text("Set up packages") }
            }
            current == null -> {
                Text("Run an inspection on this job. Its price is added to the invoice.", style = MaterialTheme.typography.bodySmall)
                packages.forEach { p ->
                    OutlinedButton(onClick = { act(notifyJob = true) { repo.start(jobId, p.id) } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("${p.name} · $${p.price.toString().removeSuffix(".0")}")
                    }
                }
            }
            else -> {
                val counts = items.groupingBy { it.status }.eachCount()
                Text(
                    listOf("red", "yellow", "green").joinToString(" · ") { "${counts[it] ?: 0} ${statusLabels[it]!!.lowercase()}" } +
                        ((counts[null] ?: 0).takeIf { it > 0 }?.let { " · $it not checked" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                items.groupBy { it.section }.forEach { (section, rows) ->
                    if (section.isNotBlank()) Text(section, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    rows.forEach { item ->
                        InspectionItemRow(
                            item = item,
                            photoUrl = item.mediaId?.let { media[it] }?.let { mediaRepo.publicUrl(it.storagePath) },
                            onStatus = { mark(item, it) },
                            onNote = { mark(item, item.status, note = it) },
                            onAddPhoto = { photoFor = item; picker.launch() },
                            onRemovePhoto = { mark(item, item.status, mediaId = null) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = current.completedAt != null,
                        onCheckedChange = { done -> act { repo.setCompleted(current.id, if (done) Clock.System.now().toString() else null) } },
                        enabled = !busy,
                    )
                    Text("Inspection finished (shows on the invoice as complete)", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { confirmRemove = true }, enabled = !busy) { Text("Remove inspection") }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove this inspection?") },
            text = { Text("Every mark, note and photo link on it is deleted. Its fee stays on the invoice; remove that line yourself if it shouldn't be charged.") },
            confirmButton = {
                TextButton(onClick = { confirmRemove = false; inspection?.let { i -> act { repo.remove(i.id) } } }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun InspectionItemRow(
    item: JobInspectionItem,
    photoUrl: String?,
    onStatus: (String?) -> Unit,
    onNote: (String) -> Unit,
    onAddPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
) {
    var note by remember(item.id, item.note) { mutableStateOf(item.note.orEmpty()) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                statusColors.forEach { (status, color) ->
                    FilterChip(
                        selected = item.status == status,
                        // tapping the selected one again clears it
                        onClick = { onStatus(if (item.status == status) null else status) },
                        label = { Text(statusLabels[status]!!) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = color, selectedLabelColor = Color.White),
                    )
                }
            }
            if (item.status == "yellow" || item.status == "red") {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(1000) },
                    label = { Text("Note for the customer, e.g. \"Ball joint boot torn\"") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (note.trim() != item.note.orEmpty()) Button(onClick = { onNote(note) }) { Text("Save note") }
                    if (photoUrl != null) {
                        AsyncImage(model = photoUrl, contentDescription = "Photo of ${item.label}", modifier = Modifier.size(64.dp))
                        TextButton(onClick = onRemovePhoto) { Text("Remove photo") }
                    } else {
                        OutlinedButton(onClick = onAddPhoto) { Text("Add photo") }
                    }
                }
            }
        }
    }
}
