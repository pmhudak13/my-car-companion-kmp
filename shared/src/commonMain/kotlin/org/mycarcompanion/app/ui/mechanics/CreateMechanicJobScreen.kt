package org.mycarcompanion.app.ui.mechanics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.draw.clip
import org.mycarcompanion.app.platform.scaffoldContentWindowInsets
import org.mycarcompanion.app.platform.topBarWindowInsets
import org.mycarcompanion.app.ui.formatDate
import org.mycarcompanion.app.ui.formatOdometer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import org.mycarcompanion.app.platform.CommonParcelable
import org.mycarcompanion.app.ui.components.VehicleIdFields
import org.mycarcompanion.app.ui.formatUsd

/** Optional prefill comes from a Labor Guide result: the car, the repair, and its hours as the first labor line. */
data class CreateMechanicJobScreen(
    val vehicleYear: Int? = null,
    val vehicleMake: String = "",
    val vehicleModel: String = "",
    val repair: String = "",
    val laborHours: Double? = null,
    val laborRate: Double? = null,
) : Screen, CommonParcelable {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model: CreateMechanicJobScreenModel = koinScreenModel()
        val state by model.state.collectAsState()

        LaunchedEffect(Unit) {
            if (vehicleMake.isNotBlank()) {
                model.prefill(
                    CreateJobForm(
                        vehicleMake = vehicleMake,
                        vehicleModel = vehicleModel,
                        vehicleYear = vehicleYear?.toString().orEmpty(),
                        description = repair,
                    ),
                    laborHours = laborHours,
                    laborRate = laborRate,
                )
            }
        }

        LaunchedEffect(Unit) { model.loadPastJobs() }

        LaunchedEffect(state.createdJob) {
            state.createdJob?.let { job ->
                navigator.replace(MechanicJobDetailScreen(jobId = job.id))
            }
        }

        val goBack = { if (!model.back()) navigator.pop() }

        Scaffold(
            contentWindowInsets = scaffoldContentWindowInsets(),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("New job")
                            Text(
                                "Step ${state.step.ordinal + 1} of 3 · ${state.step.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = goBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                    },
                    windowInsets = topBarWindowInsets(),
                )
            },
            bottomBar = {
                Surface(tonalElevation = 2.dp) {
                    Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                        state.error?.let { error ->
                            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (state.step != CreateJobStep.CUSTOMER) {
                                OutlinedButton(onClick = goBack, modifier = Modifier.weight(1f).height(56.dp)) { Text("Back") }
                            }
                            Button(
                                onClick = model::next,
                                enabled = !state.isSaving,
                                modifier = Modifier.weight(2f).height(56.dp),
                            ) {
                                if (state.isSaving) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        when (state.step) {
                                            CreateJobStep.CUSTOMER -> "Next: the car"
                                            CreateJobStep.CAR -> "Next: check-in"
                                            CreateJobStep.CHECK_IN -> "Create job"
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            },
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StepBar(state.step)
                when (state.step) {
                    CreateJobStep.CUSTOMER -> CustomerStep(state, model)
                    CreateJobStep.CAR -> CarStep(state, model)
                    CreateJobStep.CHECK_IN -> CheckInStep(state, model)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StepBar(step: CreateJobStep) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CreateJobStep.entries.forEach {
            Box(
                Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(
                    if (it.ordinal <= step.ordinal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }
    }
}

@Composable
private fun StepLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CustomerStep(state: CreateMechanicJobState, model: CreateMechanicJobScreenModel) {
    var query by remember { mutableStateOf("") }
    val customers = remember(state.pastJobs, query) { recentCustomers(state.pastJobs, query).take(6) }
    if (state.pastJobs.isNotEmpty()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search past customers or plates") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (customers.isNotEmpty()) {
            StepLabel(if (query.isBlank()) "Recent customers" else "Matches")
            OutlinedCard(Modifier.fillMaxWidth()) {
                customers.forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListItem(
                        headlineContent = { Text(c.name, fontWeight = FontWeight.Medium) },
                        supportingContent = { Text("${c.lastCar} · ${formatDate(c.lastDate)}") },
                        leadingContent = {
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    c.name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() },
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        },
                        trailingContent = { Icon(Icons.Default.KeyboardArrowRight, contentDescription = null) },
                        modifier = Modifier.clickable { model.pickCustomer(c) },
                    )
                }
            }
        }
        Text(
            "Or a new customer",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    OutlinedTextField(
        value = state.form.clientName,
        onValueChange = { model.updateForm(state.form.copy(clientName = it)) },
        label = { Text("Customer name *") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = state.form.clientEmail,
        onValueChange = { model.updateForm(state.form.copy(clientEmail = it)) },
        label = { Text("Email") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        supportingText = { Text("For the estimate and an invite to the app") },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CarStep(state: CreateMechanicJobState, model: CreateMechanicJobScreenModel) {
    val form = state.form
    val cars = remember(state.pastJobs, form.clientName, form.clientEmail) {
        carsForCustomer(state.pastJobs, form.clientName, form.clientEmail.ifBlank { null })
    }
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.size(10.dp))
            Text(form.clientName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onPrimaryContainer)
            TextButton(onClick = { model.back() }) { Text("Change") }
        }
    }
    if (cars.isNotEmpty()) {
        StepLabel("${form.clientName.substringBefore(" ")}'s cars")
        cars.forEach { car ->
            val selected = form.vehicleMake == car.make && form.vehicleModel == car.model && form.vehicleYear == car.year.toString() &&
                form.vehicleVin == car.vin.orEmpty() && form.vehicleLicensePlate == car.plate.orEmpty()
            OutlinedCard(
                onClick = { model.pickCar(car) },
                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected, onClick = null)
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text(listOfNotNull(car.title, car.color).joinToString(" · "), style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOfNotNull(car.plate, car.lastMileage?.let { "last in at ${formatOdometer(it)}" }).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        StepLabel("A different car? Scan it")
    } else {
        StepLabel("Scan the VIN or a photo of the plate")
    }
    VehicleIdFields(
        vin = form.vehicleVin,
        plate = form.vehicleLicensePlate,
        onVinChange = { model.updateForm(model.state.value.form.copy(vehicleVin = it)) },
        onPlateChange = { model.updateForm(model.state.value.form.copy(vehicleLicensePlate = it)) },
        onDecoded = { d ->
            val f = model.state.value.form
            model.updateForm(
                f.copy(
                    vehicleYear = d.year?.toString() ?: f.vehicleYear,
                    vehicleMake = d.make,
                    vehicleModel = d.model.ifBlank { f.vehicleModel },
                ),
            )
            model.showCarFields()
        },
    )
    if (!state.carChosen && form.vehicleMake.isBlank()) {
        TextButton(onClick = model::showCarFields, modifier = Modifier.heightIn(min = 48.dp)) { Text("Type the car in instead") }
    } else {
        MakeModelFields(
            make = form.vehicleMake,
            model = form.vehicleModel,
            onMakeChange = { model.updateForm(form.copy(vehicleMake = it, vehicleModel = "")) },
            onModelChange = { model.updateForm(form.copy(vehicleModel = it)) },
            required = true,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = form.vehicleYear,
                onValueChange = { model.updateForm(form.copy(vehicleYear = it)) },
                label = { Text("Year *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = form.vehicleColor,
                onValueChange = { model.updateForm(form.copy(vehicleColor = it)) },
                label = { Text("Color") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.weight(1f),
            )
        }
    }
    val lastMileage = cars.firstOrNull { it.make == form.vehicleMake && it.model == form.vehicleModel && it.year.toString() == form.vehicleYear }?.lastMileage
    OutlinedTextField(
        value = form.mileageIn,
        onValueChange = { model.updateForm(form.copy(mileageIn = it.filter(Char::isDigit))) },
        label = { Text("Mileage in *") },
        supportingText = {
            Text(
                listOfNotNull(lastMileage?.let { "Last visit: ${formatOdometer(it)}." }, "Shown on the invoice.").joinToString(" "),
            )
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

private val complaintChips = listOf("Brakes", "Check engine light", "Oil change", "Noise", "A/C", "Won't start")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckInStep(state: CreateMechanicJobState, model: CreateMechanicJobScreenModel) {
    val form = state.form
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                listOfNotNull("${form.vehicleYear} ${form.vehicleMake} ${form.vehicleModel}", form.vehicleColor.ifBlank { null }).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                listOfNotNull(form.clientName, form.vehicleLicensePlate.ifBlank { null }, form.mileageIn.toIntOrNull()?.let { "${formatOdometer(it)} in" }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    OutlinedTextField(
        value = form.description,
        onValueChange = { model.updateForm(form.copy(description = it)) },
        label = { Text("What does the customer say?") },
        placeholder = { Text("e.g. Grinding noise when braking") },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        complaintChips.forEach { chip ->
            SuggestionChip(
                onClick = {
                    val d = form.description.trim()
                    if (!d.contains(chip, ignoreCase = true)) {
                        model.updateForm(form.copy(description = if (d.isEmpty()) chip else "$d, ${chip.lowercase()}"))
                    }
                },
                label = { Text(chip) },
                modifier = Modifier.heightIn(min = 40.dp),
            )
        }
    }
    OutlinedTextField(
        value = form.diagnosticFee,
        onValueChange = { model.updateForm(form.copy(diagnosticFee = it)) },
        label = { Text("Diagnostic fee (optional)") },
        leadingIcon = { Text("$") },
        supportingText = { Text("Added to the estimate as a fee line. You can remove it later.") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
    val laborHours = state.laborHours
    val laborRate = state.laborRate
    if (laborHours != null) {
        Text(
            if (laborRate != null && laborRate > 0) {
                "From the Labor Guide: ${formatQty(laborHours)} hrs at ${formatUsd(laborRate)}/hr will be added to the estimate."
            } else {
                "From the Labor Guide: ${formatQty(laborHours)} hrs. Set your hourly rate in your profile to add it to the estimate automatically."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    OutlinedTextField(
        value = form.notes,
        onValueChange = { model.updateForm(form.copy(notes = it)) },
        label = { Text("Notes (optional)") },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        "Add check-in photos and scans on the job once it's created.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
