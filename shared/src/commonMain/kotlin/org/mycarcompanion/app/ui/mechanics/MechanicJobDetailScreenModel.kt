package org.mycarcompanion.app.ui.mechanics

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mycarcompanion.app.data.models.CannedJob
import org.mycarcompanion.app.data.models.CannedLine
import org.mycarcompanion.app.data.models.LaborGuidePart
import org.mycarcompanion.app.data.models.LaborGuideResult
import org.mycarcompanion.app.data.models.LaborGuideUpgradeRequired
import org.mycarcompanion.app.data.models.CommonLine
import org.mycarcompanion.app.data.models.JobLineItem
import org.mycarcompanion.app.data.models.JobLineItemInsert
import org.mycarcompanion.app.data.models.MaintenanceFormData
import org.mycarcompanion.app.data.models.MechanicJob
import kotlinx.datetime.Clock
import org.mycarcompanion.app.data.models.MechanicJobIssue
import org.mycarcompanion.app.data.models.MechanicJobIssueInsert
import org.mycarcompanion.app.data.models.MechanicJobLog
import org.mycarcompanion.app.data.models.MechanicJobLogInsert
import org.mycarcompanion.app.data.models.MechanicJobMedia
import org.mycarcompanion.app.data.repository.AuthRepository
import org.mycarcompanion.app.data.repository.JobLineItemRepository
import org.mycarcompanion.app.data.repository.MechanicJobIssueRepository
import org.mycarcompanion.app.data.repository.MechanicJobMediaRepository
import org.mycarcompanion.app.data.repository.MechanicJobRepository
import org.mycarcompanion.app.data.repository.ProfileRepository
import org.mycarcompanion.app.ui.formatUsd

data class IssueForm(
    val title: String = "",
    val description: String = "",
    val estimatedCost: String = "",
)

data class LineItemForm(
    val kind: String = "labor",
    val description: String = "",
    val quantity: String = "1",
    val unitPrice: String = "",
)

/** What the "how did the customer approve?" dialog is recording. */
sealed interface ApprovalPrompt {
    data object Estimate : ApprovalPrompt
    data class Issue(val issueId: String, val approved: Boolean) : ApprovalPrompt
}

data class MechanicJobDetailState(
    val job: MechanicJob? = null,
    val logs: List<MechanicJobLog> = emptyList(),
    val issues: List<MechanicJobIssue> = emptyList(),
    val mediaItems: List<MechanicJobMedia> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    // completing
    val isCompleting: Boolean = false,
    val completed: Boolean = false,
    // progress
    val progressPercent: Int = 0,
    val isSavingProgress: Boolean = false,
    // service log add/edit
    val showAddLog: Boolean = false,
    val logForm: MaintenanceFormData = MaintenanceFormData(),
    val isSavingLog: Boolean = false,
    val logError: String? = null,
    val editingLog: MechanicJobLog? = null,
    val editLogForm: MaintenanceFormData = MaintenanceFormData(),
    val isUpdatingLog: Boolean = false,
    val editLogError: String? = null,
    // issue form
    val showIssueForm: Boolean = false,
    val issueForm: IssueForm = IssueForm(),
    val isSavingIssue: Boolean = false,
    val issueError: String? = null,
    // media upload
    val isUploadingMedia: Boolean = false,
    val mediaError: String? = null,
    // payment
    val totalCostInput: String = "",
    val isSavingPayment: Boolean = false,
    // invite
    val isSendingInvite: Boolean = false,
    val isEmailingInvoice: Boolean = false,
    val inviteMessage: String? = null,
    val mechanicShopName: String? = null,
    // line items + estimate approval
    val lineItems: List<JobLineItem> = emptyList(),
    val lineItemForm: LineItemForm = LineItemForm(),
    val isSavingLineItem: Boolean = false,
    val lineItemError: String? = null,
    val isApproving: Boolean = false,
    // declined issues from earlier jobs on this car (Mitchell "Recommendations")
    val previouslyDeclined: List<MechanicJobIssue> = emptyList(),
    // approval method prompt + canned jobs
    val approvalPrompt: ApprovalPrompt? = null,
    val cannedJobs: List<CannedJob> = emptyList(),
    val showCannedPicker: Boolean = false,
    val showSaveCanned: Boolean = false,
    val taxRateInput: String = "",
    val isSavingTaxRate: Boolean = false,
    // labor guide
    val mechanicHourlyRate: Double? = null,
    val laborGuide: LaborGuideResult? = null,
    /** Parts from the last AI labor lookup; outlive the labor line so they can be added after it. */
    val suggestedParts: List<LaborGuidePart> = emptyList(),
    val isLookingUpLabor: Boolean = false,
    val laborNeedsPro: Boolean = false,
    // past work: the mechanic's own lines (newest first) and jobs they can copy from
    val lineHistory: List<JobLineItem> = emptyList(),
    val pastJobs: List<PastJob> = emptyList(),
    /** What other shops put on this make/model. */
    val vehicleCommonLines: List<CommonLine> = emptyList(),
    val showPastJobPicker: Boolean = false,
) {
    val lastCharged: JobLineItem? get() = lineHistory.lastCharged(lineItemForm.kind, lineItemForm.description)
    val lineSuggestions: List<JobLineItem> get() = lineHistory.lineSuggestions(lineItemForm.kind, lineItemForm.description)
    val vehicleSuggestions: List<CommonLine> get() =
        vehicleCommonLines.vehicleSuggestions(lineItemForm.kind, lineItemForm.description, lineSuggestions)
    val pendingIssueCount: Int get() = issues.count { it.status == "pending" }
    val canComplete: Boolean get() = pendingIssueCount == 0 && job?.status == "open"
}

class MechanicJobDetailScreenModel(
    private val jobRepository: MechanicJobRepository,
    private val issueRepository: MechanicJobIssueRepository,
    private val mediaRepository: MechanicJobMediaRepository,
    private val profileRepository: ProfileRepository,
    private val authRepository: AuthRepository,
    private val lineItemRepository: JobLineItemRepository,
) : ScreenModel {

    private val _state = MutableStateFlow(MechanicJobDetailState())
    val state: StateFlow<MechanicJobDetailState> = _state.asStateFlow()

    fun load(jobId: String) {
        screenModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val jobDeferred = async { jobRepository.getJobById(jobId) }
            val profileDeferred = async { profileRepository.getMyMechanicProfile() }
            val issuesDeferred = async { issueRepository.getIssuesForJob(jobId) }
            val mediaDeferred = async { mediaRepository.getMediaForJob(jobId) }
            val lineItemsDeferred = async { lineItemRepository.getForJobs(listOf(jobId)) }
            val cannedDeferred = async { lineItemRepository.getCannedJobs() }
            val historyDeferred = async { lineItemRepository.getMyLineHistory() }
            val myJobsDeferred = async { jobRepository.getMyJobs() }

            val job = jobDeferred.await().getOrNull()
            val profile = profileDeferred.await().getOrNull()
            val issues = issuesDeferred.await().getOrNull() ?: emptyList()
            val media = mediaDeferred.await().getOrNull() ?: emptyList()
            val lineItems = lineItemsDeferred.await().getOrNull() ?: emptyList()
            val cannedJobs = cannedDeferred.await().getOrNull() ?: emptyList()
            val history = historyDeferred.await().getOrNull() ?: emptyList()
            val myJobs = myJobsDeferred.await().getOrNull() ?: emptyList()

            if (job == null) {
                _state.value = _state.value.copy(isLoading = false, error = "Job not found")
                return@launch
            }

            val logsResult = jobRepository.getLogsForJob(jobId)
            _state.value = _state.value.copy(
                job = job,
                logs = logsResult.getOrNull() ?: emptyList(),
                issues = issues,
                mediaItems = media,
                progressPercent = job.progressPercent,
                totalCostInput = job.totalCost?.toString()?.removeSuffix(".0") ?: "",
                taxRateInput = job.taxRate.toString().removeSuffix(".0"),
                isLoading = false,
                mechanicShopName = profile?.shopName,
                mechanicHourlyRate = profile?.hourlyRate,
                lineItems = lineItems,
                cannedJobs = cannedJobs,
                lineHistory = history,
                pastJobs = pastJobs(myJobs, history, jobId),
                previouslyDeclined = loadPreviouslyDeclined(job, issues),
            )
            if (job.vehicleMake.isNotBlank() && job.vehicleModel.isNotBlank()) {
                val common = lineItemRepository.getVehicleCommonLines(job.vehicleMake, job.vehicleModel, job.vehicleYear).getOrNull()
                _state.value = _state.value.copy(vehicleCommonLines = common.orEmpty())
            }
        }
    }

    private suspend fun loadPreviouslyDeclined(job: MechanicJob, currentIssues: List<MechanicJobIssue>): List<MechanicJobIssue> {
        val otherJobIds = jobRepository.getMyJobsForSameVehicle(job.vehicleId, job.vehicleVin).getOrNull()
            ?.map { it.id }?.filter { it != job.id } ?: return emptyList()
        // ponytail: dedupe by title; a re-flagged or repeat-declined item collapses to its newest entry
        val onThisJob = currentIssues.map { it.title.lowercase() }.toSet()
        return issueRepository.getIssuesForVehicleJobs(otherJobIds).getOrNull().orEmpty()
            .filter { it.status == "declined" && it.title.lowercase() !in onThisJob }
            .distinctBy { it.title.lowercase() }
    }

    // ── Line items ───────────────────────────────────────────────────────────────

    fun updateLineItemForm(form: LineItemForm) {
        val old = _state.value.lineItemForm
        // a suggestion is for one repair; drop it once the mechanic changes what it was for
        val guide = _state.value.laborGuide.takeIf { form.kind == old.kind && form.description == old.description }
        _state.value = _state.value.copy(lineItemForm = form, lineItemError = null, laborGuide = guide)

        // Fill hours as he types: look up once he pauses, unless he set hours himself or has his own price history
        autoLaborLookup?.cancel()
        val untouchedHours = form.quantity.isBlank() || form.quantity == LineItemForm().quantity
        if (form.kind == "labor" && form.description != old.description && form.description.trim().length >= 6 &&
            untouchedHours && _state.value.lastCharged == null
        ) {
            // shortcut: each pause can be a fresh AI lookup against the monthly cap; repeats are cached server-side
            autoLaborLookup = screenModelScope.launch {
                delay(1500)
                suggestLaborTime(quiet = true)
            }
        }
    }

    private var autoLaborLookup: kotlinx.coroutines.Job? = null

    /** quiet = started by typing: failures (no data, needs Pro) stay silent instead of showing an error. */
    fun suggestLaborTime(quiet: Boolean = false) {
        val job = _state.value.job ?: return
        val form = _state.value.lineItemForm
        if (quiet && _state.value.isLookingUpLabor) return
        if (form.description.isBlank()) {
            _state.value = _state.value.copy(lineItemError = "Describe the repair first, e.g. \"Front brake pads and rotors\"")
            return
        }
        screenModelScope.launch {
            _state.value = _state.value.copy(isLookingUpLabor = true, lineItemError = null, laborGuide = null, suggestedParts = emptyList(), laborNeedsPro = false)
            lineItemRepository.lookupLaborTime(job.vehicleYear, job.vehicleMake, job.vehicleModel, form.description.trim())
                .onSuccess { result ->
                    // He kept typing during the lookup; this answer is for an older description
                    if (_state.value.lineItemForm.description != form.description) {
                        _state.value = _state.value.copy(isLookingUpLabor = false)
                        return@onSuccess
                    }
                    val rate = form.unitPrice.ifBlank { _state.value.mechanicHourlyRate?.let(::formatQty).orEmpty() }
                    _state.value = _state.value.copy(
                        isLookingUpLabor = false,
                        laborGuide = result,
                        suggestedParts = result.parts,
                        lineItemForm = form.copy(kind = "labor", quantity = formatQty(result.hours), unitPrice = rate),
                    )
                }
                .onFailure { e ->
                    _state.value = if (quiet) {
                        _state.value.copy(isLookingUpLabor = false)
                    } else {
                        _state.value.copy(
                            isLookingUpLabor = false,
                            lineItemError = e.message ?: "Labor lookup failed",
                            laborNeedsPro = e is LaborGuideUpgradeRequired,
                        )
                    }
                }
        }
    }

    /** Fills the form with a suggested part; the mechanic still enters their own price. */
    fun useSuggestedPart(part: LaborGuidePart) {
        updateLineItemForm(LineItemForm(kind = "part", description = part.name))
        _state.value = _state.value.copy(suggestedParts = _state.value.suggestedParts - part)
    }

    fun addLineItem() {
        val job = _state.value.job ?: return
        val form = _state.value.lineItemForm
        val qty = form.quantity.trim().toDoubleOrNull()
        val price = form.unitPrice.trim().toDoubleOrNull()
        if (form.description.isBlank() || qty == null || qty <= 0 || price == null || price < 0) {
            _state.value = _state.value.copy(lineItemError = "Description, a quantity above 0, and a price are required")
            return
        }
        screenModelScope.launch {
            _state.value = _state.value.copy(isSavingLineItem = true, lineItemError = null)
            lineItemRepository.add(JobLineItemInsert(job.id, "", form.kind, form.description.trim(), qty, price))
                .onSuccess { item ->
                    setLineItems(_state.value.lineItems + item)
                    _state.value = _state.value.copy(
                        isSavingLineItem = false,
                        lineItemForm = LineItemForm(kind = form.kind),
                        laborGuide = null,
                        lineHistory = listOf(item) + _state.value.lineHistory,
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(isSavingLineItem = false, lineItemError = e.message ?: "Failed to add line")
                }
        }
    }

    fun deleteLineItem(id: String) {
        screenModelScope.launch {
            lineItemRepository.delete(id)
                .onSuccess { setLineItems(_state.value.lineItems.filter { it.id != id }) }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message ?: "Failed to delete line") }
        }
    }

    fun setTaxRateInput(value: String) {
        _state.value = _state.value.copy(taxRateInput = value)
    }

    // ── Job timer (stored on the job so it survives leaving the screen or switching devices) ──

    fun startTimer() = saveTimer { job -> Clock.System.now().toString() to job.timerLoggedSeconds }

    fun stopTimer() = saveTimer { job -> null to timerSeconds(job, Clock.System.now()) }

    fun resetTimer() = saveTimer { null to 0L }

    private fun saveTimer(next: (MechanicJob) -> Pair<String?, Long>) {
        val job = _state.value.job ?: return
        val (startedAt, logged) = next(job)
        screenModelScope.launch {
            jobRepository.setJobTimer(job.id, startedAt, logged)
                .onSuccess {
                    _state.value = _state.value.copy(job = _state.value.job?.copy(timerStartedAt = startedAt, timerLoggedSeconds = logged))
                }
                .onFailure { e -> _state.value = _state.value.copy(lineItemError = e.message ?: "Failed to save the timer") }
        }
    }

    fun useTimerForLabor(hours: Double) {
        val form = _state.value.lineItemForm
        updateLineItemForm(
            form.copy(
                kind = "labor",
                quantity = formatQty(hours),
                unitPrice = form.unitPrice.ifBlank { _state.value.mechanicHourlyRate?.let(::formatQty).orEmpty() },
            ),
        )
    }

    fun saveTaxRate() {
        val job = _state.value.job ?: return
        val rate = _state.value.taxRateInput.trim().ifBlank { "0" }.toDoubleOrNull()
        if (rate == null || rate < 0 || rate > 20) {
            _state.value = _state.value.copy(lineItemError = "Tax rate must be between 0 and 20")
            return
        }
        screenModelScope.launch {
            _state.value = _state.value.copy(isSavingTaxRate = true, lineItemError = null)
            jobRepository.updateTaxRate(job.id, rate)
                .onSuccess {
                    _state.value = _state.value.copy(isSavingTaxRate = false)
                    setLineItems(_state.value.lineItems)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(isSavingTaxRate = false, lineItemError = e.message ?: "Failed to save tax rate")
                }
        }
    }

    /** The DB computes total_cost (lines + tax), so read it back rather than recomputing it here. */
    private suspend fun setLineItems(items: List<JobLineItem>) {
        _state.value = _state.value.copy(lineItems = items)
        val jobId = _state.value.job?.id ?: return
        val refreshed = jobRepository.getJobById(jobId).getOrNull() ?: return
        _state.value = _state.value.copy(
            job = refreshed,
            totalCostInput = refreshed.totalCost?.toString()?.removeSuffix(".0") ?: "",
        )
    }

    /** After the inspection section added its fee line or a photo, without a full reload. */
    fun refreshLinesAndMedia(jobId: String) {
        screenModelScope.launch {
            mediaRepository.getMediaForJob(jobId).onSuccess { _state.value = _state.value.copy(mediaItems = it) }
            lineItemRepository.getForJobs(listOf(jobId)).onSuccess { setLineItems(it) }
        }
    }

    fun promptApproval(prompt: ApprovalPrompt?) {
        _state.value = _state.value.copy(approvalPrompt = prompt)
    }

    /** Records the answer the approval dialog was opened for, with how the customer gave it. */
    fun recordApproval(method: String) {
        when (val prompt = _state.value.approvalPrompt) {
            ApprovalPrompt.Estimate -> approveEstimate(method)
            is ApprovalPrompt.Issue -> respondToIssue(prompt.issueId, prompt.approved, method)
            null -> Unit
        }
        _state.value = _state.value.copy(approvalPrompt = null)
    }

    private fun respondToIssue(issueId: String, approved: Boolean, method: String) {
        screenModelScope.launch {
            issueRepository.respondToIssue(issueId, approved, ownerResponse = null, method = method)
                .onSuccess { updated ->
                    _state.value = _state.value.copy(issues = _state.value.issues.map { if (it.id == issueId) updated else it })
                }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message ?: "Failed to record response") }
        }
    }

    private fun approveEstimate(method: String) {
        val job = _state.value.job ?: return
        screenModelScope.launch {
            _state.value = _state.value.copy(isApproving = true)
            jobRepository.approveEstimate(job.id, method)
                .onSuccess {
                    val refreshed = jobRepository.getJobById(job.id).getOrNull()
                    _state.value = _state.value.copy(isApproving = false, job = refreshed ?: _state.value.job)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(isApproving = false, error = e.message ?: "Failed to record approval")
                }
        }
    }

    fun sendEstimate() {
        val job = _state.value.job ?: return
        val email = job.clientEmail?.takeIf { it.isNotBlank() } ?: return
        val total = job.totalCost ?: return
        screenModelScope.launch {
            val sent = jobRepository.sendEstimateToClient(
                job.id,
                email,
                "Your mechanic sent an estimate of ${formatUsd(total)} for your ${job.vehicleYear} ${job.vehicleMake} ${job.vehicleModel}. Open My Car Companion to review and approve it.",
            )
            _state.value = _state.value.copy(
                inviteMessage = if (sent) "Estimate sent to $email"
                else "Estimate not emailed. $email has job emails turned off, or the send failed. Get approval in person or by phone.",
            )
        }
    }

    fun emailInvoice() {
        val job = _state.value.job ?: return
        screenModelScope.launch {
            _state.value = _state.value.copy(isEmailingInvoice = true)
            val result = jobRepository.emailInvoice(job.id)
            _state.value = _state.value.copy(
                isEmailingInvoice = false,
                inviteMessage = result.fold({ "Invoice sent to ${job.clientEmail}" }, { it.message ?: "Could not send the invoice" }),
            )
        }
    }

    /** Fills the price (and hours, for labor) from what the mechanic charged last time. */
    fun useLastCharged() {
        val last = _state.value.lastCharged ?: return
        val form = _state.value.lineItemForm
        _state.value = _state.value.copy(
            lineItemForm = form.copy(
                description = form.description.ifBlank { last.description },
                quantity = if (last.kind == "labor") formatQty(last.quantity) else form.quantity,
                unitPrice = formatQty(last.unitPrice),
            ),
        )
    }

    /** Fills the whole line from a past one the mechanic picked while typing. */
    fun useLineSuggestion(line: JobLineItem) {
        _state.value = _state.value.copy(
            lineItemForm = _state.value.lineItemForm.copy(
                description = line.description,
                quantity = formatQty(line.quantity),
                unitPrice = formatQty(line.unitPrice),
            ),
        )
    }

    // ── Copy from a past job ─────────────────────────────────────────────────────

    fun showPastJobPicker(show: Boolean) {
        _state.value = _state.value.copy(showPastJobPicker = show)
    }

    fun copyPastJob(past: PastJob) {
        val job = _state.value.job ?: return
        _state.value = _state.value.copy(showPastJobPicker = false)
        screenModelScope.launch {
            lineItemRepository.addAll(
                past.lines.map { JobLineItemInsert(job.id, "", it.kind, it.description, it.quantity, it.unitPrice) },
            )
                .onSuccess { added -> setLineItems(_state.value.lineItems + added) }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message ?: "Failed to copy past job") }
        }
    }

    // ── Canned jobs ──────────────────────────────────────────────────────────────

    fun showCannedPicker(show: Boolean) {
        _state.value = _state.value.copy(showCannedPicker = show)
    }

    fun showSaveCanned(show: Boolean) {
        _state.value = _state.value.copy(showSaveCanned = show)
    }

    fun applyCannedJob(canned: CannedJob) {
        val job = _state.value.job ?: return
        _state.value = _state.value.copy(showCannedPicker = false)
        screenModelScope.launch {
            lineItemRepository.addAll(
                canned.lines.map { JobLineItemInsert(job.id, "", it.kind, it.description, it.quantity, it.unitPrice) },
            )
                .onSuccess { added -> setLineItems(_state.value.lineItems + added) }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message ?: "Failed to add saved job") }
        }
    }

    fun saveCannedJob(name: String) {
        val lines = _state.value.lineItems.map { CannedLine(it.kind, it.description, it.quantity, it.unitPrice) }
        if (name.isBlank() || lines.isEmpty()) return
        _state.value = _state.value.copy(showSaveCanned = false)
        screenModelScope.launch {
            lineItemRepository.saveCannedJob(name.trim(), lines)
                .onSuccess { saved ->
                    _state.value = _state.value.copy(cannedJobs = (_state.value.cannedJobs + saved).sortedBy { it.name.lowercase() })
                }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message ?: "Failed to save job") }
        }
    }

    fun deleteCannedJob(id: String) {
        screenModelScope.launch {
            lineItemRepository.deleteCannedJob(id)
                .onSuccess { _state.value = _state.value.copy(cannedJobs = _state.value.cannedJobs.filter { it.id != id }) }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message ?: "Failed to delete saved job") }
        }
    }

    /** Opens the issue form pre-filled from a previously declined issue. */
    fun reflagIssue(issue: MechanicJobIssue) {
        _state.value = _state.value.copy(
            showIssueForm = true,
            issueError = null,
            issueForm = IssueForm(
                title = issue.title,
                description = issue.description.orEmpty(),
                estimatedCost = issue.estimatedCost?.toString()?.removeSuffix(".0").orEmpty(),
            ),
        )
    }

    // ── Progress ────────────────────────────────────────────────────────────────

    fun setProgressPercent(value: Int) {
        _state.value = _state.value.copy(progressPercent = value)
    }

    fun saveProgress() {
        val job = _state.value.job ?: return
        val percent = _state.value.progressPercent
        screenModelScope.launch {
            _state.value = _state.value.copy(isSavingProgress = true)
            jobRepository.updateProgress(job.id, percent)
                .onSuccess {
                    _state.value = _state.value.copy(
                        isSavingProgress = false,
                        job = _state.value.job?.copy(progressPercent = percent),
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isSavingProgress = false,
                        error = e.message ?: "Failed to save progress",
                    )
                }
        }
    }

    // ── Payment ──────────────────────────────────────────────────────────────────

    fun setTotalCostInput(value: String) {
        _state.value = _state.value.copy(totalCostInput = value)
    }

    fun savePayment(paymentReceived: Boolean) {
        val job = _state.value.job ?: return
        val cost = _state.value.totalCostInput.trim().toDoubleOrNull()
        screenModelScope.launch {
            _state.value = _state.value.copy(isSavingPayment = true)
            jobRepository.updatePayment(job.id, cost, paymentReceived)
                .onSuccess {
                    _state.value = _state.value.copy(
                        isSavingPayment = false,
                        job = _state.value.job?.copy(totalCost = cost, paymentReceived = paymentReceived),
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isSavingPayment = false,
                        error = e.message ?: "Failed to save payment info",
                    )
                }
        }
    }

    // ── Complete ─────────────────────────────────────────────────────────────────

    fun completeJob(jobId: String) {
        if (!_state.value.canComplete) {
            _state.value = _state.value.copy(
                error = "Resolve all pending issues before completing this job.",
            )
            return
        }
        screenModelScope.launch {
            _state.value = _state.value.copy(isCompleting = true)
            jobRepository.completeJob(jobId, _state.value.job?.clientEmail)
                .onSuccess {
                    // Stay on the job: the payment step opens once it's marked complete
                    _state.value = _state.value.copy(
                        isCompleting = false,
                        completed = true,
                        job = _state.value.job?.copy(status = "completed"),
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isCompleting = false,
                        error = e.message ?: "Failed to complete job",
                    )
                }
        }
    }

    // ── Service Logs ─────────────────────────────────────────────────────────────

    fun showAddLog() {
        _state.value = _state.value.copy(showAddLog = true, logForm = MaintenanceFormData(), logError = null)
    }

    fun hideAddLog() {
        _state.value = _state.value.copy(showAddLog = false, logError = null)
    }

    fun updateLogForm(form: MaintenanceFormData) {
        _state.value = _state.value.copy(logForm = form, logError = null)
    }

    fun saveLog(jobId: String) {
        val form = _state.value.logForm
        if (form.category.isBlank() || form.description.isBlank() || form.date.isBlank()) {
            _state.value = _state.value.copy(logError = "Category, description, and date are required")
            return
        }
        val mileage = form.mileage.toIntOrNull()
        if (mileage == null) {
            _state.value = _state.value.copy(logError = "Mileage must be a number")
            return
        }
        screenModelScope.launch {
            val userId = authRepository.getCurrentUserId()
            if (userId == null) {
                _state.value = _state.value.copy(logError = "Not authenticated — please sign in again")
                return@launch
            }
            _state.value = _state.value.copy(isSavingLog = true, logError = null)
            val insert = MechanicJobLogInsert(
                mechanicJobId = jobId,
                mechanicUserId = userId,
                category = form.category,
                description = form.description.trim(),
                date = form.date.trim(),
                mileage = mileage,
                cost = form.cost.toDoubleOrNull(),
                notes = form.notes.trim().ifBlank { null },
            )
            jobRepository.addLog(insert, _state.value.job?.clientEmail)
                .onSuccess { log ->
                    _state.value = _state.value.copy(
                        isSavingLog = false,
                        showAddLog = false,
                        logs = listOf(log) + _state.value.logs,
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isSavingLog = false,
                        logError = e.message ?: "Failed to save log",
                    )
                }
        }
    }

    fun deleteLog(logId: String) {
        screenModelScope.launch {
            jobRepository.deleteLog(logId)
                .onSuccess {
                    _state.value = _state.value.copy(
                        logs = _state.value.logs.filter { it.id != logId },
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(error = e.message ?: "Failed to delete log")
                }
        }
    }

    fun showEditLog(log: MechanicJobLog) {
        _state.value = _state.value.copy(
            editingLog = log,
            editLogForm = MaintenanceFormData(
                category = log.category,
                description = log.description,
                date = log.date,
                mileage = log.mileage.toString(),
                cost = log.cost?.toString() ?: "",
                notes = log.notes ?: "",
            ),
            editLogError = null,
        )
    }

    fun hideEditLog() {
        _state.value = _state.value.copy(editingLog = null, editLogError = null)
    }

    fun updateEditLogForm(form: MaintenanceFormData) {
        _state.value = _state.value.copy(editLogForm = form, editLogError = null)
    }

    fun saveEditLog(jobId: String) {
        val oldLog = _state.value.editingLog ?: return
        val form = _state.value.editLogForm
        if (form.category.isBlank() || form.description.isBlank() || form.date.isBlank()) {
            _state.value = _state.value.copy(editLogError = "Category, description, and date are required")
            return
        }
        val mileage = form.mileage.toIntOrNull()
        if (mileage == null) {
            _state.value = _state.value.copy(editLogError = "Mileage must be a number")
            return
        }
        val editNotes = buildEditNotes(oldLog, form, mileage)
        screenModelScope.launch {
            _state.value = _state.value.copy(isUpdatingLog = true, editLogError = null)
            jobRepository.updateLog(
                logId = oldLog.id,
                category = form.category,
                description = form.description.trim(),
                date = form.date.trim(),
                mileage = mileage,
                cost = form.cost.toDoubleOrNull(),
                notes = form.notes.trim().ifBlank { null },
                editNotes = editNotes,
                clientEmail = _state.value.job?.clientEmail,
            )
                .onSuccess { updatedLog ->
                    _state.value = _state.value.copy(
                        isUpdatingLog = false,
                        editingLog = null,
                        logs = _state.value.logs.map { if (it.id == oldLog.id) updatedLog else it },
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isUpdatingLog = false,
                        editLogError = e.message ?: "Failed to update log",
                    )
                }
        }
    }

    // ── Issues ───────────────────────────────────────────────────────────────────

    fun showIssueForm() {
        _state.value = _state.value.copy(showIssueForm = true, issueForm = IssueForm(), issueError = null)
    }

    fun hideIssueForm() {
        _state.value = _state.value.copy(showIssueForm = false, issueError = null)
    }

    fun updateIssueForm(form: IssueForm) {
        _state.value = _state.value.copy(issueForm = form, issueError = null)
    }

    fun saveIssue(jobId: String) {
        val form = _state.value.issueForm
        if (form.title.isBlank()) {
            _state.value = _state.value.copy(issueError = "Issue title is required")
            return
        }
        screenModelScope.launch {
            val userId = authRepository.getCurrentUserId()
            if (userId == null) {
                _state.value = _state.value.copy(issueError = "Not authenticated")
                return@launch
            }
            _state.value = _state.value.copy(isSavingIssue = true, issueError = null)
            val insert = MechanicJobIssueInsert(
                mechanicJobId = jobId,
                mechanicUserId = userId,
                title = form.title.trim(),
                description = form.description.trim().ifBlank { null },
                estimatedCost = form.estimatedCost.toDoubleOrNull(),
            )
            issueRepository.addIssue(insert)
                .onSuccess { issue ->
                    val clientEmail = _state.value.job?.clientEmail
                    notifyClientOfIssue(clientEmail, form.title)
                    _state.value = _state.value.copy(
                        isSavingIssue = false,
                        showIssueForm = false,
                        issues = listOf(issue) + _state.value.issues,
                        previouslyDeclined = _state.value.previouslyDeclined
                            .filter { !it.title.equals(issue.title, ignoreCase = true) },
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isSavingIssue = false,
                        issueError = e.message ?: "Failed to flag issue",
                    )
                }
        }
    }

    fun deleteIssue(issueId: String) {
        screenModelScope.launch {
            issueRepository.deleteIssue(issueId)
                .onSuccess {
                    _state.value = _state.value.copy(
                        issues = _state.value.issues.filter { it.id != issueId },
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(error = e.message ?: "Failed to delete issue")
                }
        }
    }

    private fun notifyClientOfIssue(clientEmail: String?, issueTitle: String) {
        if (clientEmail == null) return
        screenModelScope.launch {
            try {
                jobRepository.triggerJobUpdatePushPublic(
                    clientEmail,
                    "Issue Found on Your Vehicle",
                    "Your mechanic flagged a potential issue: $issueTitle — your approval is needed.",
                )
            } catch (_: Exception) {}
        }
    }

    // ── Media ────────────────────────────────────────────────────────────────────

    fun uploadMedia(
        jobId: String,
        fileName: String,
        base64Data: String,
        mimeType: String,
        caption: String? = null,
        category: String = "general",
    ) {
        screenModelScope.launch {
            _state.value = _state.value.copy(isUploadingMedia = true, mediaError = null)
            mediaRepository.uploadMedia(jobId, fileName, base64Data, mimeType, caption, category)
                .onSuccess { media ->
                    _state.value = _state.value.copy(
                        isUploadingMedia = false,
                        mediaItems = listOf(media) + _state.value.mediaItems,
                    )
                    _state.value.job?.clientEmail?.let { email ->
                        try {
                            jobRepository.triggerJobUpdatePushPublic(
                                email,
                                "New Photo Added",
                                "Your mechanic uploaded a new photo to your job.",
                            )
                        } catch (_: Exception) {}
                    }
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isUploadingMedia = false,
                        mediaError = e.message ?: "Failed to upload media",
                    )
                }
        }
    }

    fun deleteMedia(media: MechanicJobMedia) {
        screenModelScope.launch {
            mediaRepository.deleteMedia(media)
                .onSuccess {
                    _state.value = _state.value.copy(
                        mediaItems = _state.value.mediaItems.filter { it.id != media.id },
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(mediaError = e.message ?: "Failed to delete media")
                }
        }
    }

    // ── Invite ───────────────────────────────────────────────────────────────────

    fun sendInvite() {
        val job = _state.value.job ?: return
        val email = job.clientEmail ?: return
        val mechanicName = _state.value.mechanicShopName ?: "Your Mechanic"
        val vehicleInfo = "${job.vehicleYear} ${job.vehicleMake} ${job.vehicleModel}"
        screenModelScope.launch {
            _state.value = _state.value.copy(isSendingInvite = true, inviteMessage = null)
            jobRepository.sendInvite(
                jobId = job.id,
                clientEmail = email,
                clientName = job.clientName,
                mechanicName = mechanicName,
                vehicleInfo = vehicleInfo,
            )
                .onSuccess {
                    _state.value = _state.value.copy(
                        isSendingInvite = false,
                        inviteMessage = "Invite sent to $email",
                        job = _state.value.job?.copy(inviteSent = true),
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isSendingInvite = false,
                        inviteMessage = "Failed to send invite: ${e.message}",
                    )
                }
        }
    }

    fun updateClientEmail(email: String) {
        val job = _state.value.job ?: return
        screenModelScope.launch {
            jobRepository.updateClientEmail(job.id, email)
                .onSuccess {
                    // re-read: the DB may have just linked the job to the customer's car
                    val refreshed = jobRepository.getJobById(job.id).getOrNull() ?: job.copy(clientEmail = email)
                    _state.value = _state.value.copy(job = refreshed, inviteMessage = "Client email saved")
                }
                .onFailure { e -> _state.value = _state.value.copy(inviteMessage = "Couldn't save email: ${e.message}") }
        }
    }

    fun clearInviteMessage() {
        _state.value = _state.value.copy(inviteMessage = null)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    // ── Helpers ──────────────────────────────────────────────────────────────────

    private fun buildEditNotes(old: MechanicJobLog, form: MaintenanceFormData, newMileage: Int): String? {
        val changes = mutableListOf<String>()
        if (old.category != form.category) changes.add("category: \"${old.category}\" → \"${form.category}\"")
        if (old.description != form.description.trim()) changes.add("description updated")
        if (old.date != form.date.trim()) changes.add("date: ${old.date} → ${form.date.trim()}")
        if (old.mileage != newMileage) changes.add("mileage: ${old.mileage} → $newMileage")
        val newCost = form.cost.toDoubleOrNull()
        if (old.cost != newCost) {
            val oldStr = old.cost?.let { "\$${it}" } ?: "none"
            val newStr = newCost?.let { "\$${it}" } ?: "none"
            changes.add("cost: $oldStr → $newStr")
        }
        val newNotes = form.notes.trim().ifBlank { null }
        if (old.notes != newNotes) changes.add("notes updated")
        return changes.takeIf { it.isNotEmpty() }?.joinToString("; ")
    }
}
