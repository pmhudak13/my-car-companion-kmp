package org.mycarcompanion.app.ui.mechanics

import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import org.mycarcompanion.app.ui.formatOdometer
import org.mycarcompanion.app.ui.formatDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.mycarcompanion.app.data.models.MechanicJob
import org.mycarcompanion.app.data.models.JobLineItem
import org.mycarcompanion.app.data.models.jobTotal
import org.mycarcompanion.app.data.models.subtotal
import org.mycarcompanion.app.data.models.taxAmount
import org.mycarcompanion.app.data.models.approvalMethodLabels
import org.mycarcompanion.app.data.models.authorizedTotal
import org.mycarcompanion.app.data.models.stage
import org.mycarcompanion.app.data.models.MechanicJobIssue
import org.mycarcompanion.app.data.models.MechanicJobLog
import org.mycarcompanion.app.data.models.MechanicJobMedia
import org.mycarcompanion.app.data.models.mediaCategoryLabels
import org.mycarcompanion.app.data.models.maintenanceCategories
import org.mycarcompanion.app.platform.CommonParcelable
import org.mycarcompanion.app.platform.scaffoldContentWindowInsets
import org.mycarcompanion.app.ui.formatUsd
import org.mycarcompanion.app.platform.topBarWindowInsets
import org.mycarcompanion.app.platform.rememberBinaryFilePickerLauncher
import org.mycarcompanion.app.ui.components.DatePickerField
import org.mycarcompanion.app.ui.subscription.SubscribeScreen

data class MechanicJobDetailScreen(val jobId: String) : Screen, CommonParcelable {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model: MechanicJobDetailScreenModel = koinScreenModel()
        val state by model.state.collectAsState()
        val snackbarHostState = remember { SnackbarHostState() }
        val bottomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        // the mechanic picks what the photo/PDF is first, so it lands in the right invoice section
        var mediaCategory by remember { mutableStateOf("general") }
        var askMediaCategory by remember { mutableStateOf(false) }
        val mediaPicker = rememberBinaryFilePickerLauncher { fileName, base64, mimeType ->
            model.uploadMedia(jobId, fileName, base64, mimeType, category = mediaCategory)
        }

        LaunchedEffect(jobId) { model.load(jobId) }
        LaunchedEffect(state.inviteMessage) {
            state.inviteMessage?.let {
                snackbarHostState.showSnackbar(it)
                model.clearInviteMessage()
            }
        }
        LaunchedEffect(state.error) {
            state.error?.let {
                snackbarHostState.showSnackbar(it)
                model.clearError()
            }
        }

        Scaffold(
            contentWindowInsets = scaffoldContentWindowInsets(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        val job = state.job
                        Text(if (job != null) "${job.vehicleYear} ${job.vehicleMake} ${job.vehicleModel}" else "Job")
                    },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    },
                    windowInsets = topBarWindowInsets(),
                )
            },
        ) { paddingValues ->
            when {
                state.isLoading -> Box(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }

                state.job == null -> Box(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center,
                ) { Text(state.error ?: "Job not found", color = MaterialTheme.colorScheme.error) }

                else -> {
                    val job = state.job!!
                    // One required step open at a time; optional sections ride along with it
                    var skippedApproval by rememberSaveable(job.id) { mutableStateOf(false) }
                    val unlocked = unlockedStep(job, skippedApproval)
                    var openStep by rememberSaveable(job.id) { mutableStateOf(unlocked) }
                    // When a step gets filled in, the next one comes up on its own
                    LaunchedEffect(unlocked) { if (unlocked.ordinal > openStep.ordinal) openStep = unlocked }
                    val isDone = { step: JobStep -> isStepDone(step, job, skippedApproval) }
                    val listState = rememberLazyListState()
                    LaunchedEffect(openStep) { if (listState.firstVisibleItemIndex > 1) listState.animateScrollToItem(1) }
                    val uriHandler = LocalUriHandler.current

                    val issuesSection: LazyListScope.() -> Unit = {
                        item(key = "issues-header-${openStep.name}") {
                            IssuesSectionHeader(
                                issueCount = state.issues.size,
                                pendingCount = state.pendingIssueCount,
                                onFlagIssue = model::showIssueForm,
                            )
                        }
                        items(state.issues, key = { "issue-${openStep.name}-${it.id}" }) { issue ->
                            IssueCard(
                                issue = issue,
                                onDelete = { model.deleteIssue(issue.id) },
                                onRespond = { approved -> model.promptApproval(ApprovalPrompt.Issue(issue.id, approved)) },
                            )
                        }
                    }
                    val mediaSection: LazyListScope.() -> Unit = {
                        item(key = "media-${openStep.name}") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                MediaSectionHeader(
                                    count = state.mediaItems.size,
                                    isUploading = state.isUploadingMedia,
                                    onUpload = { askMediaCategory = true },
                                )
                                state.mediaError?.let { error ->
                                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (state.mediaItems.isNotEmpty()) {
                                    MediaGrid(items = state.mediaItems, onDelete = model::deleteMedia)
                                }
                            }
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().padding(paddingValues),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "info") { JobInfoCard(job) }

                        stickyHeader(key = "progress") {
                            StickyHeaderSurface {
                                JobStepper(open = openStep, unlocked = unlocked, isDone = isDone, onSelect = { openStep = it })
                                if (job.status == "open") {
                                    JobTimerBar(job = job, onStart = model::startTimer, onStop = model::stopTimer)
                                }
                            }
                        }

                        // ── Step 1: estimate and approval ──
                        item(key = "step-estimate") {
                            JobStepSection(
                                step = JobStep.ESTIMATE,
                                open = openStep == JobStep.ESTIMATE,
                                reached = true,
                                done = isDone(JobStep.ESTIMATE),
                                summary = when {
                                    job.estimateApprovedAt != null -> "Approved ${formatUsd(job.authorizedTotal(state.issues))}"
                                    skippedApproval -> "Continued without approval"
                                    job.totalCost != null -> "${formatUsd(job.totalCost)}, waiting on the customer"
                                    else -> "No lines yet"
                                },
                                onOpen = { openStep = JobStep.ESTIMATE },
                            ) {
                                // walkaround first, like a check-in sheet; customer pushes only reach a linked car's owner
                                DamageSection(
                                    jobId = job.id,
                                    isMechanic = true,
                                    notifyEmail = job.clientEmail?.takeIf { it.isNotBlank() && job.vehicleId != null },
                                    onChanged = { model.refreshLinesAndMedia(job.id) },
                                )
                                EstimateCard(
                                    job = job,
                                    lineItems = state.lineItems,
                                    issues = state.issues,
                                    form = state.lineItemForm,
                                    isSaving = state.isSavingLineItem,
                                    error = state.lineItemError,
                                    isApproving = state.isApproving,
                                    taxRateInput = state.taxRateInput,
                                    isSavingTaxRate = state.isSavingTaxRate,
                                    onFormChange = model::updateLineItemForm,
                                    onTaxRateChange = model::setTaxRateInput,
                                    onSaveTaxRate = model::saveTaxRate,
                                    onAdd = model::addLineItem,
                                    onDelete = model::deleteLineItem,
                                    onApprove = { model.promptApproval(ApprovalPrompt.Estimate) },
                                    onUseSavedJob = { model.showCannedPicker(true) },
                                    onSaveAsJob = { model.showSaveCanned(true) },
                                    laborGuide = state.laborGuide,
                                    isLookingUpLabor = state.isLookingUpLabor,
                                    onSuggestLabor = { model.suggestLaborTime() },
                                    laborNeedsPro = state.laborNeedsPro,
                                    onSeePro = { navigator.push(SubscribeScreen()) },
                                    suggestedParts = state.suggestedParts,
                                    onUseSuggestedPart = model::useSuggestedPart,
                                    lineSuggestions = state.lineSuggestions,
                                    onUseLineSuggestion = model::useLineSuggestion,
                                    vehicleSuggestions = state.vehicleSuggestions,
                                    lastCharged = state.lastCharged,
                                    onUseLastCharged = model::useLastCharged,
                                    onCopyPastJob = { model.showPastJobPicker(true) },
                                    onSendEstimate = if (job.clientEmail.isNullOrBlank()) null else model::sendEstimate,
                                )
                                if (job.status == "open" && job.estimateApprovedAt == null) {
                                    TextButton(
                                        onClick = { skippedApproval = true },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) { Text("Skip approval and start the work", style = MaterialTheme.typography.labelLarge) }
                                }
                                if (job.status == "open" && job.timerLoggedSeconds > 0 && job.timerStartedAt == null) {
                                    OptionalLabel("Billed time")
                                    JobTimerCard(
                                        job = job,
                                        onStart = model::startTimer,
                                        onStop = model::stopTimer,
                                        onReset = model::resetTimer,
                                        onUseAsLabor = model::useTimerForLabor,
                                    )
                                }
                                OptionalLabel("Customer")
                                InviteCard(
                                    job = job,
                                    isSending = state.isSendingInvite,
                                    onSend = model::sendInvite,
                                    onSaveEmail = model::updateClientEmail,
                                )
                                if (job.status == "open" && state.previouslyDeclined.isNotEmpty()) {
                                    PreviouslyDeclinedCard(state.previouslyDeclined, onReflag = model::reflagIssue)
                                }
                                OptionalLabel("Check-in photos and scans")
                            }
                        }
                        if (openStep == JobStep.ESTIMATE) {
                            mediaSection()
                            issuesSection()
                        }

                        // ── Step 2: do the work ──
                        item(key = "step-work") {
                            JobStepSection(
                                step = JobStep.WORK,
                                open = openStep == JobStep.WORK,
                                reached = unlocked.ordinal >= JobStep.WORK.ordinal,
                                done = isDone(JobStep.WORK),
                                summary = if (job.status == "completed") "Work complete" + (job.completedAt?.let { " · ${formatDate(it)}" } ?: "")
                                else "${state.logs.size} service log${if (state.logs.size == 1) "" else "s"}",
                                onOpen = { openStep = JobStep.WORK },
                            ) {
                                if (job.status == "open") {
                                    CompleteJobCard(
                                        canComplete = state.canComplete,
                                        pendingIssueCount = state.pendingIssueCount,
                                        isCompleting = state.isCompleting,
                                        onComplete = { model.completeJob(job.id) },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Service logs (${state.logs.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (job.status == "open") {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            FilledTonalIconButton(onClick = { navigator.push(RecordImportScreen(job)) }) {
                                                Icon(Icons.Default.Upload, contentDescription = "Import Records")
                                            }
                                            FilledTonalButton(onClick = model::showAddLog) { Text("Add log") }
                                        }
                                    }
                                }
                                if (state.logs.isEmpty()) {
                                    Text(
                                        "Optional. Log what you did so it shows on the invoice and the car's history.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                state.logs.forEach { log ->
                                    JobLogCard(
                                        log = log,
                                        editable = job.status == "open",
                                        onEdit = { model.showEditLog(log) },
                                        onDelete = { model.deleteLog(log.id) },
                                    )
                                }
                                OptionalLabel("Progress the customer sees")
                                ProgressSection(
                                    percent = state.progressPercent,
                                    isSaving = state.isSavingProgress,
                                    onValueChange = model::setProgressPercent,
                                    onSave = model::saveProgress,
                                )
                                OptionalLabel("Issues found and photos")
                            }
                        }
                        if (openStep == JobStep.WORK) {
                            issuesSection()
                            mediaSection()
                            item(key = "inspection") {
                                InspectionSection(
                                    jobId = job.id,
                                    onManagePackages = { navigator.push(InspectionPackagesScreen()) },
                                    onUpgrade = { navigator.push(SubscribeScreen()) },
                                    onChanged = { model.refreshLinesAndMedia(job.id) },
                                )
                            }
                        }

                        // ── Step 3: invoice and payment ──
                        item(key = "step-payment") {
                            JobStepSection(
                                step = JobStep.PAYMENT,
                                open = openStep == JobStep.PAYMENT,
                                reached = unlocked == JobStep.PAYMENT,
                                done = isDone(JobStep.PAYMENT),
                                summary = if (job.paymentReceived) "Paid" else "Waiting on payment",
                                onOpen = { openStep = JobStep.PAYMENT },
                            ) {
                                PaymentCard(
                                    job = job,
                                    costInput = state.totalCostInput,
                                    lineItems = state.lineItems,
                                    logsTotal = state.logs.mapNotNull { it.cost }.sum(),
                                    isSaving = state.isSavingPayment,
                                    onCostChange = model::setTotalCostInput,
                                    onSave = { model.savePayment(job.paymentReceived) },
                                    onPaymentReceivedChange = model::savePayment,
                                )
                                OptionalLabel("Invoice")
                                InvoiceActionsCard(
                                    hasEmail = !job.clientEmail.isNullOrBlank(),
                                    isEmailing = state.isEmailingInvoice,
                                    onPreview = { uriHandler.openUri(invoiceUrl(job)) },
                                    onEmail = model::emailInvoice,
                                    onSetUp = { navigator.push(InvoiceSettingsScreen()) },
                                )
                            }
                        }

                        // Notes and follow-ups apply at any step, so they sit below every step
                        item(key = "notes") { JobNotesSection(jobId = job.id, isMechanic = true, clientEmail = job.clientEmail) }
                    }
                }
            }

            // Add log sheet
            if (state.showAddLog) {
                ModalBottomSheet(onDismissRequest = model::hideAddLog, sheetState = bottomSheetState) {
                    JobLogSheet(
                        title = "Add Service Log",
                        form = state.logForm,
                        isSaving = state.isSavingLog,
                        error = state.logError,
                        onFormUpdate = model::updateLogForm,
                        onSave = { model.saveLog(jobId) },
                        onCancel = model::hideAddLog,
                    )
                }
            }

            // Edit log sheet
            if (state.editingLog != null) {
                ModalBottomSheet(
                    onDismissRequest = model::hideEditLog,
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                ) {
                    JobLogSheet(
                        title = "Edit Service Log",
                        form = state.editLogForm,
                        isSaving = state.isUpdatingLog,
                        error = state.editLogError,
                        onFormUpdate = model::updateEditLogForm,
                        onSave = { model.saveEditLog(jobId) },
                        onCancel = model::hideEditLog,
                    )
                }
            }

            if (askMediaCategory) {
                AlertDialog(
                    onDismissRequest = { askMediaCategory = false },
                    title = { Text("What are you adding?") },
                    text = {
                        Column {
                            Text(
                                "Scan reports get their own sections on the invoice and can be a PDF or a photo of the scanner. " +
                                    "For pre-existing damage, tap the spot on the car diagram instead.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            // damage photos go through the diagram so they're tied to a spot and the customer's sign-off
                            mediaCategoryLabels.filterKeys { it != "pre_existing" }.forEach { (key, label) ->
                                OutlinedButton(
                                    onClick = { mediaCategory = key; askMediaCategory = false; mediaPicker.launch() },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text(label) }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = { TextButton(onClick = { askMediaCategory = false }) { Text("Cancel") } },
                )
            }

            state.approvalPrompt?.let { prompt ->
                ApprovalMethodDialog(
                    title = when (prompt) {
                        ApprovalPrompt.Estimate -> "Record estimate approval"
                        is ApprovalPrompt.Issue -> if (prompt.approved) "Record approval" else "Record decline"
                    },
                    onPick = model::recordApproval,
                    onDismiss = { model.promptApproval(null) },
                )
            }
            if (state.showCannedPicker) {
                CannedJobPickerDialog(
                    jobs = state.cannedJobs,
                    onPick = model::applyCannedJob,
                    onDelete = model::deleteCannedJob,
                    onDismiss = { model.showCannedPicker(false) },
                )
            }
            if (state.showPastJobPicker) {
                PastJobPickerDialog(
                    jobs = state.pastJobs,
                    onPick = model::copyPastJob,
                    onDismiss = { model.showPastJobPicker(false) },
                )
            }
            if (state.showSaveCanned) {
                SaveCannedJobDialog(onSave = model::saveCannedJob, onDismiss = { model.showSaveCanned(false) })
            }

            // Flag issue sheet
            if (state.showIssueForm) {
                ModalBottomSheet(
                    onDismissRequest = model::hideIssueForm,
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                ) {
                    IssueFormSheet(
                        form = state.issueForm,
                        isSaving = state.isSavingIssue,
                        error = state.issueError,
                        onFormUpdate = model::updateIssueForm,
                        onSave = { model.saveIssue(jobId) },
                        onCancel = model::hideIssueForm,
                    )
                }
            }
        }
    }
}

private fun invoiceUrl(job: MechanicJob) = "https://www.mycarcompanion.org/invoice/?t=${job.invoiceToken}"

@Composable
private fun InvoiceActionsCard(
    hasEmail: Boolean,
    isEmailing: Boolean,
    onPreview: () -> Unit,
    onEmail: () -> Unit,
    onSetUp: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Invoice", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPreview, modifier = Modifier.weight(1f)) { Text("Preview / PDF") }
                if (isEmailing) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Button(onClick = onEmail, enabled = hasEmail, modifier = Modifier.weight(1f)) { Text("Email invoice") }
                }
            }
            Text(
                if (hasEmail) "The customer gets a link to view, pay and save the invoice. No app needed."
                else "Add the customer's email in the Estimate step to email the invoice.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onSetUp) { Text("Logo, payment methods and terms") }
        }
    }
}

// ── Job Info Card ─────────────────────────────────────────────────────────────

@Composable
private fun JobInfoCard(job: MechanicJob) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(job.clientName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Invoice #${job.invoiceNumber}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = job.stage,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (job.status == "open") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                )
            }
            job.clientEmail?.let {
                Spacer(modifier = Modifier.height(2.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("${job.vehicleYear} ${job.vehicleMake} ${job.vehicleModel}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            job.vehicleColor?.let { Text("Color: $it", style = MaterialTheme.typography.bodySmall) }
            job.vehicleLicensePlate?.let { Text("Plate: $it", style = MaterialTheme.typography.bodySmall) }
            job.vehicleVin?.let { Text("VIN: $it", style = MaterialTheme.typography.bodySmall) }
            job.mileageIn?.let { Text("Mileage in: $it", style = MaterialTheme.typography.bodySmall) }
            job.description?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Customer states", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("Created ${formatDate(job.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            job.completedAt?.let {
                Text("Completed ${formatDate(it)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ── Progress Section ──────────────────────────────────────────────────────────

@Composable
private fun ProgressSection(
    percent: Int,
    isSaving: Boolean,
    onValueChange: (Int) -> Unit,
    onSave: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Job Progress", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("$percent%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Slider(
                value = percent.toFloat(),
                onValueChange = { onValueChange(it.toInt()) },
                valueRange = 0f..100f,
                steps = 19,
                // saves when the mechanic lets go; no separate Save tap
                onValueChangeFinished = onSave,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ── Payment Card ──────────────────────────────────────────────────────────────

@Composable
private fun PaymentCard(
    job: MechanicJob,
    costInput: String,
    lineItems: List<JobLineItem>,
    logsTotal: Double,
    isSaving: Boolean,
    onCostChange: (String) -> Unit,
    onSave: () -> Unit,
    onPaymentReceivedChange: (Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Invoice Total", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            if (lineItems.isNotEmpty()) {
                // Line items own the total (DB mechanic_job_total()); a typed total only applies with no lines.
                TotalRow("Subtotal (labor, parts, fees)", lineItems.subtotal(), bold = false)
                TotalRow("Sales tax (${job.taxRate}% on parts)", lineItems.taxAmount(job.taxRate), bold = false)
                TotalRow("Total", lineItems.jobTotal(job.taxRate) ?: 0.0, bold = true)
                Text(
                    "Adds up every line on the Estimate tab. Edit the lines there to change it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    "No line items yet. Add lines on the Estimate tab to have the total add up for you, or type a flat total here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = costInput,
                        onValueChange = onCostChange,
                        label = { Text("Flat total") },
                        leadingIcon = { Text("$") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        FilledTonalButton(onClick = onSave) { Text("Save") }
                    }
                }
            }
            if (logsTotal > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Logged work totals ${formatUsd(logsTotal)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            when {
                isSaving -> CircularProgressIndicator(modifier = Modifier.size(32.dp))
                job.paymentReceived -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Spacer(Modifier.width(8.dp))
                            Text("Paid", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                    TextButton(onClick = { onPaymentReceivedChange(false) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Undo", style = MaterialTheme.typography.labelLarge)
                    }
                }
                job.status == "completed" -> BigActionButton("Mark as paid", onClick = { onPaymentReceivedChange(true) })
                else -> Text(
                    "You can mark it paid once the work is complete.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ── Complete Job Card ─────────────────────────────────────────────────────────

@Composable
private fun CompleteJobCard(
    canComplete: Boolean,
    pendingIssueCount: Int,
    isCompleting: Boolean,
    onComplete: () -> Unit,
) {
    var showConfirm by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (pendingIssueCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "$pendingIssueCount pending issue${if (pendingIssueCount != 1) "s" else ""} waiting for the customer's OK",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (isCompleting) {
                CircularProgressIndicator()
            } else {
                BigActionButton(
                    text = if (canComplete) "All work is done, mark complete" else "Waiting on the customer's OK",
                    onClick = { showConfirm = true },
                    enabled = canComplete,
                )
                Text(
                    "Locks the job and tells the customer the work is done. Then you send the invoice.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null) },
            title = { Text("Mark this job complete?") },
            text = {
                Text(
                    "Once you confirm, this job and its service logs are locked — " +
                        "you won't be able to add, edit, or delete them. " +
                        "The client will be notified the work is done.",
                )
            },
            confirmButton = {
                Button(onClick = {
                    showConfirm = false
                    onComplete()
                }) { Text("Yes, lock it") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Keep editing") }
            },
        )
    }
}

// ── Issues ────────────────────────────────────────────────────────────────────

@Composable
private fun IssuesSectionHeader(issueCount: Int, pendingCount: Int, onFlagIssue: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text("Issues ($issueCount)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (pendingCount > 0) {
                Text(
                    "$pendingCount waiting for the customer's OK",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        FilledTonalButton(onClick = onFlagIssue) {
            Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Flag Issue")
        }
    }
}

@Composable
private fun IssueCard(issue: MechanicJobIssue, onDelete: () -> Unit, onRespond: (approved: Boolean) -> Unit) {
    val (containerColor, labelColor, label) = when (issue.status) {
        "approved" -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            "Approved",
        )
        "declined" -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "Declined",
        )
        else -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            "Pending Approval",
        )
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(issue.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(label, style = MaterialTheme.typography.labelLarge, color = labelColor)
            }
            issue.description?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            issue.estimatedCost?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Est. cost: ${formatUsd(it)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
            issue.ownerResponse?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Owner: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (issue.status != "pending" && issue.respondedAt != null) {
                Text(
                    "${label} ${formatDate(issue.respondedAt)}" +
                        (issue.approvalMethod?.let { " · ${approvalMethodLabels[it] ?: it}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (issue.status == "pending") {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { onRespond(true) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Customer OK'd") }
                    OutlinedButton(onClick = { onRespond(false) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Declined") }
                }
                var confirmRemove by remember { mutableStateOf(false) }
                TextButton(onClick = { confirmRemove = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Remove this issue", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                }
                if (confirmRemove) {
                    AlertDialog(
                        onDismissRequest = { confirmRemove = false },
                        title = { Text("Remove this issue?") },
                        text = { Text("\"${issue.title}\" will be taken off the job.") },
                        confirmButton = { TextButton(onClick = { confirmRemove = false; onDelete() }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
                        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
                    )
                }
            }
        }
    }
}

// ── Media Section ─────────────────────────────────────────────────────────────

@Composable
private fun MediaSectionHeader(count: Int, isUploading: Boolean, onUpload: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Photos & videos ($count)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (isUploading) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
        } else {
            FilledTonalButton(onClick = onUpload) {
                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Upload")
            }
        }
    }
}

@Composable
private fun MediaGrid(
    items: List<MechanicJobMedia>,
    onDelete: (MechanicJobMedia) -> Unit,
) {
    var showThumbnails by rememberSaveable { mutableStateOf(true) }
    var pendingDelete by remember { mutableStateOf<MechanicJobMedia?>(null) }
    pendingDelete?.let { media ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete this file?") },
            text = { Text("${media.caption ?: media.fileName} will be removed from the job and the invoice. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { pendingDelete = null; onDelete(media) }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Keep it") } },
        )
    }

    Column {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            listOf("Thumbnails", "File list").forEachIndexed { i, label ->
                SegmentedButton(
                    selected = showThumbnails == (i == 0),
                    onClick = { showThumbnails = i == 0 },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(label) }
            }
        }

        if (showThumbnails) {
            // 3-column grid, fixed height so it doesn't fight LazyColumn
            val rows = (items.size + 2) / 3
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(rows) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0..2) {
                            val idx = row * 3 + col
                            if (idx < items.size) {
                                MediaThumbnailCard(
                                    media = items[idx],
                                    onDelete = { pendingDelete = items[idx] },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { media ->
                    MediaFileRow(media = media, onDelete = { pendingDelete = media })
                }
            }
        }
    }
}

@Composable
private fun MediaThumbnailCard(
    media: MechanicJobMedia,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val url = "${org.mycarcompanion.app.data.supabase.SupabaseConfig.url}/storage/v1/object/public/mechanic-job-media/${media.storagePath}"
    Card(modifier = modifier) {
        Box {
            if (media.mediaType == "document") {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                    Text("PDF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            } else {
                AsyncImage(
                    model = url,
                    contentDescription = media.caption ?: media.fileName,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                )
            }
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                // 48 dp target on a scrim so it reads on any photo; deleting still asks first
                IconButton(onClick = onDelete) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Delete ${media.caption ?: media.fileName}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(4.dp).size(18.dp),
                        )
                    }
                }
            }
        }
        (media.caption ?: mediaCategoryLabels[media.category]?.takeIf { media.category != "general" })?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(4.dp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MediaFileRow(media: MechanicJobMedia, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(media.fileName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1)
                media.caption?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Text(
                    "${mediaCategoryLabels[media.category] ?: media.mediaType} · ${formatDate(media.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Delete", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// ── Invite Card ───────────────────────────────────────────────────────────────

@Composable
private fun InviteCard(job: MechanicJob, isSending: Boolean, onSend: () -> Unit, onSaveEmail: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val hasEmail = !job.clientEmail.isNullOrBlank()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Invite to App", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (hasEmail) job.clientEmail!! else "No email yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    if (hasEmail) {
                        IconButton(onClick = { editing = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit client email", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                if (job.inviteSent) {
                    Text("Invite sent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            when {
                isSending -> CircularProgressIndicator()
                !hasEmail -> OutlinedButton(onClick = { editing = true }) { Text("Add Email") }
                else -> OutlinedButton(onClick = onSend) { Text(if (job.inviteSent) "Resend" else "Send Invite") }
            }
        }
    }

    if (editing) {
        var email by remember { mutableStateOf(job.clientEmail.orEmpty()) }
        val valid = email.trim().matches(Regex("""[^@\s]+@[^@\s]+\.[^@\s]+"""))
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(if (hasEmail) "Edit client email" else "Add client email") },
            text = {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Client email") },
                    singleLine = true,
                    isError = email.isNotBlank() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    supportingText = { Text("When they join with this email, this job's history shows on their car.") },
                )
            },
            confirmButton = {
                Button(enabled = valid, onClick = {
                    editing = false
                    onSaveEmail(email.trim())
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
}

// ── Service Log Cards / Sheet ─────────────────────────────────────────────────

@Composable
private fun JobLogCard(log: MechanicJobLog, editable: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val isEdited = log.updatedAt.isNotBlank() && log.updatedAt != log.createdAt
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(log.category, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatDate(log.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (editable) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            if (log.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(log.description, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row {
                    if (log.mileage > 0) Text(formatOdometer(log.mileage), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    log.cost?.let { cost ->
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("${formatUsd(cost)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (editable) {
                    TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Delete", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            log.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (isEdited) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Edited ${formatDate(log.updatedAt)}${if (!log.editNotes.isNullOrBlank()) " · ${log.editNotes}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JobLogSheet(
    title: String,
    form: org.mycarcompanion.app.data.models.MaintenanceFormData,
    isSaving: Boolean,
    error: String?,
    onFormUpdate: (org.mycarcompanion.app.data.models.MaintenanceFormData) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp).padding(bottom = 32.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text("Category *", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            maintenanceCategories.forEach { category ->
                FilterChip(
                    selected = form.category == category,
                    onClick = { onFormUpdate(form.copy(category = category)) },
                    label = { Text(category, style = MaterialTheme.typography.bodySmall) },
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(value = form.description, onValueChange = { onFormUpdate(form.copy(description = it)) }, label = { Text("Description *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        val todayDate = remember { Clock.System.now().toLocalDateTime(TimeZone.UTC).date }
        DatePickerField(value = form.date, onValueChange = { onFormUpdate(form.copy(date = it)) }, label = "Date *", maxDate = todayDate, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = form.mileage, onValueChange = { onFormUpdate(form.copy(mileage = it)) }, label = { Text("Mileage *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = form.cost, onValueChange = { onFormUpdate(form.copy(cost = it)) }, label = { Text("Cost") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = form.notes, onValueChange = { onFormUpdate(form.copy(notes = it)) }, label = { Text("Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        error?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onSave, enabled = !isSaving, modifier = Modifier.fillMaxWidth()) {
            if (isSaving) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
            else Text("Save Log")
        }
    }
}

// ── Issue Form Sheet ──────────────────────────────────────────────────────────

@Composable
private fun IssueFormSheet(
    form: IssueForm,
    isSaving: Boolean,
    error: String?,
    onFormUpdate: (IssueForm) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp).padding(bottom = 32.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Flag Potential Issue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Owner will be notified and must approve before the job can be marked complete.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(value = form.title, onValueChange = { onFormUpdate(form.copy(title = it)) }, label = { Text("Issue Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = form.description, onValueChange = { onFormUpdate(form.copy(description = it)) }, label = { Text("Description") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = form.estimatedCost, onValueChange = { onFormUpdate(form.copy(estimatedCost = it)) }, label = { Text("Estimated Cost") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth(), leadingIcon = { Text("$") })
        error?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onSave, enabled = !isSaving, modifier = Modifier.fillMaxWidth()) {
            if (isSaving) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
            else Text("Flag Issue & Notify Owner")
        }
    }
}

