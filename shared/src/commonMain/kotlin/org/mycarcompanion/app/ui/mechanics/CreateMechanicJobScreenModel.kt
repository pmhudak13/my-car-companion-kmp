package org.mycarcompanion.app.ui.mechanics

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mycarcompanion.app.data.models.JobLineItemInsert
import org.mycarcompanion.app.data.models.MechanicJob
import org.mycarcompanion.app.data.models.MechanicJobInsert
import org.mycarcompanion.app.data.repository.JobLineItemRepository
import org.mycarcompanion.app.data.repository.MechanicJobRepository

data class CreateJobForm(
    val clientName: String = "",
    val clientEmail: String = "",
    val vehicleMake: String = "",
    val vehicleModel: String = "",
    val vehicleYear: String = "",
    val vehicleVin: String = "",
    val vehicleColor: String = "",
    val vehicleLicensePlate: String = "",
    val mileageIn: String = "",
    val diagnosticFee: String = "",
    val description: String = "",
    val notes: String = "",
)

data class CreateMechanicJobState(
    val form: CreateJobForm = CreateJobForm(),
    val isSaving: Boolean = false,
    val error: String? = null,
    val createdJob: MechanicJob? = null,
    /** Hours and rate from a Labor Guide result, added as the first labor line once the job exists. */
    val laborHours: Double? = null,
    val laborRate: Double? = null,
    val step: CreateJobStep = CreateJobStep.CUSTOMER,
    /** This mechanic's past jobs, newest first; the source for recent customers and their cars. */
    val pastJobs: List<MechanicJob> = emptyList(),
    /** Set once the mechanic picks a car or scans one, so the manual make/model fields can stay folded. */
    val carChosen: Boolean = false,
)

enum class CreateJobStep(val label: String) { CUSTOMER("Customer"), CAR("Car"), CHECK_IN("Check-in") }

data class PastCustomer(val name: String, val email: String?, val lastCar: String, val lastDate: String)

data class PastCar(
    val year: Int,
    val make: String,
    val model: String,
    val color: String?,
    val plate: String?,
    val vin: String?,
    val lastMileage: Int?,
) {
    val title get() = "$year $make $model"
}

private fun customerKey(name: String, email: String?) = email?.trim()?.lowercase()?.ifBlank { null } ?: name.trim().lowercase()

/** One entry per customer (email when known, else name), most recent visit first. */
fun recentCustomers(jobs: List<MechanicJob>, query: String): List<PastCustomer> {
    val q = query.trim().lowercase()
    return jobs.asSequence()
        .filter { it.clientName.isNotBlank() }
        .distinctBy { customerKey(it.clientName, it.clientEmail) }
        .filter { j ->
            q.isEmpty() || listOfNotNull(j.clientName, j.clientEmail, j.vehicleLicensePlate, j.vehicleMake, j.vehicleModel)
                .any { it.lowercase().contains(q) }
        }
        .map { PastCustomer(it.clientName, it.clientEmail, "${it.vehicleYear} ${it.vehicleMake} ${it.vehicleModel}", it.createdAt) }
        .toList()
}

/** The customer's cars from past jobs, one per VIN (or plate, or year/make/model), with the highest mileage seen. */
fun carsForCustomer(jobs: List<MechanicJob>, name: String, email: String?): List<PastCar> {
    val key = customerKey(name, email)
    return jobs.filter { customerKey(it.clientName, it.clientEmail) == key }
        .groupBy { it.vehicleVin?.uppercase()?.ifBlank { null } ?: it.vehicleLicensePlate?.uppercase()?.ifBlank { null } ?: "${it.vehicleYear}|${it.vehicleMake}|${it.vehicleModel}".lowercase() }
        .values
        .map { g ->
            val j = g.first()
            PastCar(j.vehicleYear, j.vehicleMake, j.vehicleModel, j.vehicleColor, j.vehicleLicensePlate, j.vehicleVin, g.mapNotNull { it.mileageIn }.maxOrNull())
        }
}

class CreateMechanicJobScreenModel(
    private val jobRepository: MechanicJobRepository,
    private val lineItemRepository: JobLineItemRepository,
) : ScreenModel {

    private val _state = MutableStateFlow(CreateMechanicJobState())
    val state: StateFlow<CreateMechanicJobState> = _state.asStateFlow()
    private var prefilled = false

    /** Runs once per screen so returning to it (or rotating) never overwrites what the mechanic typed. */
    fun prefill(form: CreateJobForm, laborHours: Double?, laborRate: Double?) {
        if (prefilled) return
        prefilled = true
        _state.value = _state.value.copy(form = form, laborHours = laborHours, laborRate = laborRate)
    }

    fun updateForm(form: CreateJobForm) {
        _state.value = _state.value.copy(form = form, error = null)
    }

    fun loadPastJobs() {
        screenModelScope.launch {
            // shortcut: no recent list if this fails; the mechanic can still type a new customer
            jobRepository.getMyJobs().onSuccess { _state.value = _state.value.copy(pastJobs = it) }
        }
    }

    fun pickCustomer(c: PastCustomer) {
        val form = _state.value.form.copy(clientName = c.name, clientEmail = c.email.orEmpty())
        _state.value = _state.value.copy(form = form, error = null, step = CreateJobStep.CAR)
    }

    fun pickCar(car: PastCar) {
        val form = _state.value.form.copy(
            vehicleYear = car.year.toString(),
            vehicleMake = car.make,
            vehicleModel = car.model,
            vehicleColor = car.color.orEmpty(),
            vehicleLicensePlate = car.plate.orEmpty(),
            vehicleVin = car.vin.orEmpty(),
        )
        _state.value = _state.value.copy(form = form, error = null, carChosen = true)
    }

    fun showCarFields() {
        _state.value = _state.value.copy(carChosen = true)
    }

    fun next() {
        val s = _state.value
        val error = when (s.step) {
            CreateJobStep.CUSTOMER -> customerError(s.form)
            CreateJobStep.CAR -> carError(s.form)
            CreateJobStep.CHECK_IN -> null
        }
        if (error != null) {
            _state.value = s.copy(error = error)
            return
        }
        when (s.step) {
            CreateJobStep.CUSTOMER -> _state.value = s.copy(step = CreateJobStep.CAR, error = null)
            CreateJobStep.CAR -> _state.value = s.copy(step = CreateJobStep.CHECK_IN, error = null)
            CreateJobStep.CHECK_IN -> save()
        }
    }

    /** Returns false when already on the first step, so the screen pops instead. */
    fun back(): Boolean {
        val s = _state.value
        val prev = CreateJobStep.entries.getOrNull(s.step.ordinal - 1) ?: return false
        _state.value = s.copy(step = prev, error = null)
        return true
    }

    private fun customerError(form: CreateJobForm) =
        if (form.clientName.isBlank()) "Enter the customer's name" else null

    private fun carError(form: CreateJobForm): String? {
        if (form.vehicleMake.isBlank() || form.vehicleModel.isBlank()) return "Vehicle make and model are required"
        val year = form.vehicleYear.toIntOrNull()
        if (year == null || year < 1900 || year > 2100) return "Enter a valid vehicle year"
        if (form.mileageIn.toIntOrNull() == null) return "Mileage in is required for the invoice"
        return null
    }

    fun save() {
        val form = _state.value.form
        val stepError = customerError(form) ?: carError(form)
        if (stepError != null) {
            // send the mechanic back to the step that holds the bad field
            val step = if (customerError(form) != null) CreateJobStep.CUSTOMER else CreateJobStep.CAR
            _state.value = _state.value.copy(error = stepError, step = step)
            return
        }
        val year = form.vehicleYear.toInt()
        val mileageIn = form.mileageIn.toInt()
        val diagnosticFee = form.diagnosticFee.trim().ifBlank { "0" }.toDoubleOrNull()
        if (diagnosticFee == null || diagnosticFee < 0) {
            _state.value = _state.value.copy(error = "Enter the diagnostic fee as a number, or leave it blank")
            return
        }

        screenModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            val insert = MechanicJobInsert(
                mechanicUserId = "",
                clientName = form.clientName.trim(),
                clientEmail = form.clientEmail.trim().ifBlank { null },
                vehicleMake = form.vehicleMake.trim(),
                vehicleModel = form.vehicleModel.trim(),
                vehicleYear = year,
                vehicleVin = form.vehicleVin.trim().ifBlank { null },
                vehicleColor = form.vehicleColor.trim().ifBlank { null },
                vehicleLicensePlate = form.vehicleLicensePlate.trim().ifBlank { null },
                mileageIn = mileageIn,
                description = form.description.trim().ifBlank { null },
                notes = form.notes.trim().ifBlank { null },
            )
            jobRepository.createJob(insert)
                .onSuccess { job ->
                    val vin = form.vehicleVin.trim()
                    if (vin.isNotBlank()) {
                        jobRepository.linkJobByVin(job.id, vin)
                    }
                    if (diagnosticFee > 0) {
                        // same as the labor line below: the job exists, so a failed line can be re-added on the job
                        lineItemRepository.add(JobLineItemInsert(job.id, "", "fee", "Diagnostic fee", 1.0, diagnosticFee))
                    }
                    val hours = _state.value.laborHours
                    val rate = _state.value.laborRate
                    if (hours != null && rate != null && rate > 0) {
                        // the job already exists; if this line fails the mechanic can still tap Suggest hours on the job
                        lineItemRepository.add(
                            JobLineItemInsert(job.id, "", "labor", form.description.trim().ifBlank { "Labor" }, hours, rate),
                        )
                    }
                    _state.value = _state.value.copy(isSaving = false, createdJob = job)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isSaving = false,
                        error = e.message ?: "Failed to create job",
                    )
                }
        }
    }
}
