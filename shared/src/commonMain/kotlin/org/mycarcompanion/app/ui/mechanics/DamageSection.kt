package org.mycarcompanion.app.ui.mechanics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import org.koin.compose.koinInject
import org.mycarcompanion.app.data.models.DamageCheckin
import org.mycarcompanion.app.data.models.DamageMark
import org.mycarcompanion.app.data.models.MechanicJobMedia
import org.mycarcompanion.app.data.models.approvalMethodLabels
import org.mycarcompanion.app.data.models.carPanelLabels
import org.mycarcompanion.app.data.models.damageTypeLabels
import org.mycarcompanion.app.data.repository.DamageRepository
import org.mycarcompanion.app.data.repository.MechanicJobMediaRepository
import org.mycarcompanion.app.data.repository.MechanicJobRepository
import org.mycarcompanion.app.platform.rememberBinaryFilePickerLauncher
import org.mycarcompanion.app.ui.formatDate

/**
 * Pre-existing damage walkaround for one job. Mechanic view marks panels on the car diagram and
 * records the customer's sign-off; owner view ([isMechanic] false) reads it and signs in the app.
 * Once signed, the server refuses any change to the marks or their photos.
 * [notifyEmail]: the customer's email when they can get a push (job linked to their car).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DamageSection(jobId: String, isMechanic: Boolean, notifyEmail: String? = null, onChanged: () -> Unit = {}) {
    val repo: DamageRepository = koinInject()
    val mediaRepo: MechanicJobMediaRepository = koinInject()
    val jobRepo: MechanicJobRepository = koinInject()
    val scope = rememberCoroutineScope()
    var marks by remember { mutableStateOf<List<DamageMark>>(emptyList()) }
    var checkin by remember { mutableStateOf<DamageCheckin?>(null) }
    var media by remember { mutableStateOf<Map<String, MechanicJobMedia>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var openPanel by remember { mutableStateOf<String?>(null) }
    var photoFor by remember { mutableStateOf<DamageMark?>(null) }
    var showSignDialog by remember { mutableStateOf(false) }
    var showDiagram by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            marks = repo.getMarks(jobId).getOrNull().orEmpty()
            checkin = repo.getCheckin(jobId).getOrNull()
            val ids = marks.mapNotNull { it.mediaId }.toSet()
            media = if (ids.isEmpty()) emptyMap()
            else mediaRepo.getMediaForJob(jobId).getOrNull().orEmpty().filter { it.id in ids }.associateBy { it.id }
            loaded = true
        }
    }

    fun act(touchesMedia: Boolean = false, action: suspend () -> Result<*>) {
        scope.launch {
            busy = true
            action().onSuccess { error = null; reload(); if (touchesMedia) onChanged() }
                .onFailure { error = it.message ?: "Something went wrong" }
            busy = false
        }
    }

    val picker = rememberBinaryFilePickerLauncher { fileName, base64, mimeType ->
        val mark = photoFor ?: return@rememberBinaryFilePickerLauncher
        photoFor = null
        act(touchesMedia = true) {
            val caption = "${carPanelLabels[mark.panel]}: ${damageTypeLabels[mark.damageType]?.lowercase()}"
            mediaRepo.uploadMedia(jobId, "damage-${mark.id.take(8)}-${Clock.System.now().toEpochMilliseconds()}-$fileName", base64, mimeType, caption, "pre_existing")
                .mapCatching { m -> repo.setMarkPhoto(mark.id, m.id).getOrThrow() }
        }
    }

    /** Unlink first (the foreign key holds the photo), then delete the file. */
    suspend fun dropPhoto(mark: DamageMark): Result<Unit> = runCatching {
        val m = mark.mediaId?.let { media[it] }
        repo.setMarkPhoto(mark.id, null).getOrThrow()
        if (m != null) mediaRepo.deleteMedia(m).getOrThrow()
    }

    LaunchedEffect(jobId) { reload() }
    if (!loaded) return
    val signed = checkin?.signedAt != null
    val noDamage = checkin?.noDamage == true && marks.isEmpty()
    // owners only see it once the mechanic has recorded something
    if (!isMechanic && marks.isEmpty() && !noDamage && !signed) return
    val editable = isMechanic && !signed

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pre-existing damage", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            if (isMechanic) "Walk around the car before you start. Tap each spot with damage you're not fixing and add a photo. " +
                "Once the customer signs off it's locked: your proof if they later say the shop did it."
            else "Damage your mechanic found on your car before starting the work. Tap a highlighted area for details.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // once signed it folds away so it doesn't push the rest of the job down
        if (!signed || showDiagram) CarDiagram(counts = marks.groupingBy { it.panel }.eachCount(), onPanel = { openPanel = it })
        if (signed && marks.isNotEmpty()) TextButton(onClick = { showDiagram = !showDiagram }) { Text(if (showDiagram) "Hide diagram" else "Show diagram") }

        if (marks.isNotEmpty()) {
            marks.forEach { mark ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    mark.mediaId?.let { media[it] }?.let {
                        AsyncImage(model = mediaRepo.publicUrl(it.storagePath), contentDescription = "Photo: ${carPanelLabels[mark.panel]}", modifier = Modifier.size(48.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("${carPanelLabels[mark.panel]} · ${damageTypeLabels[mark.damageType]}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        mark.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        } else if (noDamage) {
            Text("No pre-existing damage found.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }

        val c = checkin
        when {
            signed && c != null -> {
                val who = c.signedName ?: "the customer"
                Text(
                    "✓ Confirmed by $who ${approvalMethodLabels[c.signMethod]?.lowercase().orEmpty()} on ${formatDate(c.signedAt!!)}. This record is locked.",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (isMechanic) Text(
                    "Missed something? Add a note below; the customer acknowledges it separately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            isMechanic -> {
                if (marks.isEmpty()) {
                    if (noDamage) TextButton(onClick = { act { repo.setNoDamage(jobId, false, exists = true) } }, enabled = !busy) { Text("Undo: there is damage") }
                    else OutlinedButton(
                        onClick = { act { repo.setNoDamage(jobId, true, exists = c != null) } },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("No damage found") }
                }
                if (marks.isNotEmpty() || noDamage) {
                    Button(onClick = { showSignDialog = true }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Record customer sign-off")
                    }
                    if (notifyEmail != null) TextButton(
                        onClick = {
                            scope.launch {
                                jobRepo.triggerJobUpdatePushPublic(notifyEmail, "Please confirm your car's condition", "Your mechanic noted the condition of your car before starting. Open the app to review and sign.")
                                info = "Sent. The customer can sign in their app."
                            }
                        },
                        enabled = !busy,
                    ) { Text("Ask the customer to sign in their app") }
                }
            }
            else -> OwnerSignOff(busy = busy, noDamage = noDamage) { name -> act { repo.signOff(jobId, "in_app", name) } }
        }
        info?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }

    openPanel?.let { panel ->
        ModalBottomSheet(onDismissRequest = { openPanel = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            PanelSheet(
                panel = panel,
                marks = marks.filter { it.panel == panel },
                photoUrl = { m -> m.mediaId?.let { media[it] }?.let { mediaRepo.publicUrl(it.storagePath) } },
                editable = editable,
                busy = busy,
                onAdd = { type, note -> act { repo.addMark(jobId, panel, type, note) } },
                onAddPhoto = { photoFor = it; picker.launch() },
                onRemovePhoto = { act(touchesMedia = true) { dropPhoto(it) } },
                onRemove = { mark -> act(touchesMedia = mark.mediaId != null) { dropPhoto(mark).mapCatching { repo.removeMark(mark.id).getOrThrow() } } },
            )
        }
    }

    if (showSignDialog) {
        MechanicSignOffDialog(
            onDismiss = { showSignDialog = false },
            onSign = { method, name -> showSignDialog = false; act { repo.signOff(jobId, method, name) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelSheet(
    panel: String,
    marks: List<DamageMark>,
    photoUrl: (DamageMark) -> String?,
    editable: Boolean,
    busy: Boolean,
    onAdd: (type: String, note: String) -> Unit,
    onAddPhoto: (DamageMark) -> Unit,
    onRemovePhoto: (DamageMark) -> Unit,
    onRemove: (DamageMark) -> Unit,
) {
    var type by remember(panel) { mutableStateOf<String?>(null) }
    var note by remember(panel) { mutableStateOf("") }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(carPanelLabels[panel] ?: panel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (marks.isEmpty() && !editable) Text("No damage noted here.", style = MaterialTheme.typography.bodyMedium)
        marks.forEach { mark ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(damageTypeLabels[mark.damageType] ?: mark.damageType, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    mark.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    photoUrl(mark)?.let { AsyncImage(model = it, contentDescription = "Photo of the damage", modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) }
                    if (editable) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (mark.mediaId == null) OutlinedButton(onClick = { onAddPhoto(mark) }, enabled = !busy) { Text("Add photo") }
                        else TextButton(onClick = { onRemovePhoto(mark) }, enabled = !busy) { Text("Remove photo") }
                        TextButton(onClick = { onRemove(mark) }, enabled = !busy) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        if (editable) {
            Text(if (marks.isEmpty()) "What's there?" else "Add more damage here", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                damageTypeLabels.forEach { (key, label) ->
                    FilterChip(selected = type == key, onClick = { type = key }, label = { Text(label) })
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(500) },
                label = { Text("Note (optional), e.g. \"3 in. scratch by handle\"") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { type?.let { onAdd(it, note) }; type = null; note = "" },
                enabled = !busy && type != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Add damage") }
            Text("Add the photo after saving.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** In person the customer types their name on the mechanic's phone; by phone or text the name is optional. */
@Composable
private fun MechanicSignOffDialog(onDismiss: () -> Unit, onSign: (method: String, name: String) -> Unit) {
    var method by remember { mutableStateOf("in_person") }
    var name by remember { mutableStateOf("") }
    var agreed by remember { mutableStateOf(false) }
    val inPerson = method == "in_person"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customer sign-off") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How did the customer confirm?", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    approvalMethodLabels.filterKeys { it != "in_app" }.forEach { (key, label) ->
                        FilterChip(selected = method == key, onClick = { method = key }, label = { Text(label) })
                    }
                }
                if (inPerson) Text("Hand the phone to the customer.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text(if (inPerson) "Customer's full name" else "Customer's name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (inPerson) AgreeRow(agreed, "I agree this damage was on my car before the work.") { agreed = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSign(method, name.trim()) },
                enabled = if (inPerson) agreed && name.trim().length >= 2 else true,
            ) { Text(if (inPerson) "Sign" else "Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun OwnerSignOff(busy: Boolean, noDamage: Boolean, onSign: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var agreed by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(100) },
            label = { Text("Your full name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        AgreeRow(agreed, if (noDamage) "I agree my car had no damage before the work." else "I agree this damage was on my car before the work.") { agreed = it }
        Button(
            onClick = { onSign(name.trim()) },
            enabled = !busy && agreed && name.trim().length >= 2,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Sign and confirm") }
    }
}

@Composable
private fun AgreeRow(checked: Boolean, text: String, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
