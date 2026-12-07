package org.mycarcompanion.app.ui.mechanics

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import org.mycarcompanion.app.ui.formatDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Groups
import androidx.compose.foundation.clickable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.mycarcompanion.app.data.models.CommonLine
import org.mycarcompanion.app.data.models.JobLineItem
import org.mycarcompanion.app.data.models.LaborGuidePart
import org.mycarcompanion.app.data.models.LaborGuideResult
import org.mycarcompanion.app.data.models.MechanicJob
import org.mycarcompanion.app.data.models.MechanicJobIssue
import org.mycarcompanion.app.data.models.approvalMethodLabels
import org.mycarcompanion.app.data.models.authorizedTotal
import org.mycarcompanion.app.data.models.jobTotal
import org.mycarcompanion.app.data.models.subtotal
import org.mycarcompanion.app.data.models.taxAmount
import org.mycarcompanion.app.data.models.stage
import org.mycarcompanion.app.ui.formatUsd

private val lineKinds = listOf("labor" to "Labor", "part" to "Part", "fee" to "Fee")

/** Mechanic view: line items, running total, and the customer's approval record. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EstimateCard(
    job: MechanicJob,
    lineItems: List<JobLineItem>,
    issues: List<MechanicJobIssue>,
    form: LineItemForm,
    isSaving: Boolean,
    error: String?,
    isApproving: Boolean,
    taxRateInput: String,
    isSavingTaxRate: Boolean,
    onFormChange: (LineItemForm) -> Unit,
    onTaxRateChange: (String) -> Unit,
    onSaveTaxRate: () -> Unit,
    onAdd: () -> Unit,
    onDelete: (String) -> Unit,
    onApprove: () -> Unit,
    onUseSavedJob: () -> Unit,
    onSaveAsJob: () -> Unit,
    laborGuide: LaborGuideResult?,
    isLookingUpLabor: Boolean,
    onSuggestLabor: () -> Unit,
    laborNeedsPro: Boolean,
    onSeePro: () -> Unit,
    suggestedParts: List<LaborGuidePart>,
    onUseSuggestedPart: (LaborGuidePart) -> Unit,
    lineSuggestions: List<JobLineItem>,
    onUseLineSuggestion: (JobLineItem) -> Unit,
    vehicleSuggestions: List<CommonLine>,
    lastCharged: JobLineItem?,
    onUseLastCharged: () -> Unit,
    onCopyPastJob: () -> Unit,
    onSendEstimate: (() -> Unit)?,
) {
    val editable = job.status == "open"
    var addingLine by rememberSaveable(job.id) { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Estimate", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(job.stage, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            LineItemList(lineItems, job.taxRate, onDelete = onDelete.takeIf { editable })

            if (editable) {
                Row {
                    TextButton(onClick = onUseSavedJob) { Text("Use saved job") }
                    TextButton(onClick = onCopyPastJob) { Text("Copy past job") }
                    if (lineItems.isNotEmpty()) TextButton(onClick = onSaveAsJob) { Text("Save as job") }
                }
                // He missed the always-open form (it read like settings), so adding a line is one clear button
                Button(onClick = { addingLine = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add a line: labor, part or fee")
                }
                // Tax is per job and rarely changes, so it sits apart from line entry
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedTextField(
                        value = taxRateInput,
                        onValueChange = onTaxRateChange,
                        label = { Text("Sales tax % on parts") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    if (isSavingTaxRate) CircularProgressIndicator(Modifier.size(24.dp))
                    else TextButton(onClick = onSaveTaxRate, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save rate") }
                }
                // Saved jobs, suggested parts and the timer fill the form, so the sheet opens whenever it has something
                if (addingLine || form != LineItemForm()) {
                    ModalBottomSheet(onDismissRequest = { addingLine = false; onFormChange(LineItemForm()) }) {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Add a line", style = MaterialTheme.typography.titleLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                lineKinds.forEach { (kind, label) ->
                                    FilterChip(
                                        selected = form.kind == kind,
                                        onClick = { onFormChange(form.copy(kind = kind)) },
                                        label = { Text(label) },
                                    )
                        }
                    }
                    OutlinedTextField(
                        value = form.description,
                        onValueChange = { onFormChange(form.copy(description = it)) },
                        label = { Text(if (form.kind == "part") "Part needed" else "Description") },
                        supportingText = when (form.kind) {
                            "part" -> { { Text("Add each part as its own line") } }
                            "labor" -> { { Text("Name the repair. Hours fill in from the Labor Guide when you pause typing.") } }
                            else -> null
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Names the mechanic used before, so "oil filter" brings back their exact brand and part number
                    lineSuggestions.forEach { line ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clickable(onClickLabel = "Use this line") { onUseLineSuggestion(line) },
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            Text(line.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                "${formatQty(line.quantity)} × ${formatUsd(line.unitPrice)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (vehicleSuggestions.isNotEmpty()) {
                        Text("Other shops on this ${job.vehicleMake} ${job.vehicleModel}", style = MaterialTheme.typography.labelMedium)
                        vehicleSuggestions.forEach { line ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .clickable(onClickLabel = "Use this name") { onFormChange(form.copy(description = line.description)) },
                            ) {
                                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                Text(line.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(
                                    "${line.shopCount} shops",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    lastCharged?.let { last ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Last charged: ${formatQty(last.quantity)} × ${formatUsd(last.unitPrice)} for \"${last.description}\" on ${formatDate(last.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onUseLastCharged) { Text("Use") }
                        }
                    }
                    if (form.kind == "labor") {
                        OutlinedButton(
                            onClick = onSuggestLabor,
                            enabled = !isLookingUpLabor,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isLookingUpLabor) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Looking up hours…")
                            } else {
                                Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Suggest hours from Labor Guide")
                            }
                        }
                        laborGuide?.let {
                            Text(
                                "${formatQty(it.hours)} hrs filled in below. ${it.sourceLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (laborNeedsPro) TextButton(onClick = onSeePro) { Text("See Mechanic Pro") }
                    }
                    if (suggestedParts.isNotEmpty()) {
                        Text("Parts usually needed", style = MaterialTheme.typography.labelMedium)
                        suggestedParts.forEach { part ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${part.name}: ${formatUsd(part.low)} to ${formatUsd(part.high)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { onUseSuggestedPart(part) }) { Text("Use") }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = form.quantity,
                            onValueChange = { onFormChange(form.copy(quantity = it)) },
                            label = { Text(if (form.kind == "labor") "Hours" else "Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = form.unitPrice,
                            onValueChange = { onFormChange(form.copy(unitPrice = it)) },
                            label = { Text(when (form.kind) { "labor" -> "Rate"; "part" -> "Price per part"; else -> "Price" }) },
                            leadingIcon = { Text("$") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                    if (isSaving) CircularProgressIndicator(Modifier.size(32.dp))
                    else Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Add line") }
                    Text(
                        "For a discount, add a Fee line with a negative price.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                        }
                    }
                }
            }

            ApprovalStatus(job, issues)
            if (editable && job.totalCost != null && needsApproval(job, issues)) {
                Spacer(Modifier.height(8.dp))
                if (onSendEstimate != null) {
                    OutlinedButton(onClick = onSendEstimate, modifier = Modifier.fillMaxWidth()) {
                        Text("Send estimate to customer")
                    }
                }
                if (isApproving) CircularProgressIndicator(Modifier.size(24.dp))
                else Button(onClick = onApprove, modifier = Modifier.fillMaxWidth()) {
                    Text("Customer approved ${formatUsd(job.totalCost)}")
                }
                Text(
                    "Tap once the customer OKs this amount in person, by phone, or by text. Linked owners can approve in their app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Owner view: what the mechanic quoted, plus an approve button while it's awaiting approval. */
@Composable
fun OwnerEstimateSection(
    job: MechanicJob,
    lineItems: List<JobLineItem>,
    issues: List<MechanicJobIssue>,
    isApproving: Boolean,
    onApprove: (signedName: String) -> Unit,
    fairPrice: FairPriceState = FairPriceState(),
    onCheckFairPrice: (() -> Unit)? = null,
) {
    if (lineItems.isEmpty() && job.totalCost == null) return
    var signedName by rememberSaveable(job.id) { mutableStateOf("") }
    var authorized by rememberSaveable(job.id) { mutableStateOf(false) }
    Column {
        Text("Estimate · ${job.stage}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        LineItemList(lineItems, job.taxRate, onDelete = null, typicalHours = fairPrice.typicalHours)
        if (onCheckFairPrice != null && lineItems.any { it.kind == "labor" }) {
            when {
                fairPrice.isChecking -> CircularProgressIndicator(Modifier.size(20.dp))
                fairPrice.typicalHours.isEmpty() -> OutlinedButton(onClick = onCheckFairPrice, modifier = Modifier.heightIn(min = 48.dp)) { Text("Check fair price") }
            }
            fairPrice.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ApprovalStatus(job, issues)
        if (job.status == "open" && job.totalCost != null && needsApproval(job, issues)) {
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = signedName,
                onValueChange = { signedName = it.take(100) },
                label = { Text("Your full name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(formatUsd(job.totalCost), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(value = authorized, role = Role.Checkbox, onValueChange = { authorized = it }),
            ) {
                Checkbox(checked = authorized, onCheckedChange = null)
                Text(
                    "I authorize this work up to ${formatUsd(job.totalCost)}.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (isApproving) CircularProgressIndicator(Modifier.size(24.dp))
            else Button(
                onClick = { onApprove(signedName.trim()) },
                enabled = authorized && signedName.trim().length >= 2,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Sign and approve ${formatUsd(job.totalCost)}")
            }
        }
    }
}

/** Owner-side fair-price check: typical labor hours per labor line, keyed by line item id. */
data class FairPriceState(
    val isChecking: Boolean = false,
    val typicalHours: Map<String, LaborGuideResult> = emptyMap(),
    val message: String? = null,
)

/** Mitchell "Recommendations": work the customer declined on earlier visits to this car. */
@Composable
fun PreviouslyDeclinedCard(issues: List<MechanicJobIssue>, onReflag: (MechanicJobIssue) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Declined on earlier visits (${issues.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            issues.forEach { issue ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(issue.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            listOfNotNull(
                                formatDate(issue.createdAt),
                                issue.estimatedCost?.let { "${formatUsd(it)}" },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onReflag(issue) }) { Text("Re-flag") }
                }
            }
        }
    }
}

@Composable
private fun LineItemList(
    items: List<JobLineItem>,
    taxRate: Double,
    onDelete: ((String) -> Unit)?,
    typicalHours: Map<String, LaborGuideResult> = emptyMap(),
) {
    if (items.isEmpty()) {
        Text("No line items yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    items.forEach { item ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.description, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${item.kind.replaceFirstChar { it.uppercase() }} · ${formatQty(item.quantity)} × ${formatUsd(item.unitPrice)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                typicalHours[item.id]?.let { typical ->
                    // ponytail: 25% over typical is the flag; tune if owners see too many false alarms
                    val high = item.quantity > typical.hours * 1.25
                    Text(
                        "Typical: ${formatQty(typical.hours)} h" +
                            (if (typical.source == "mechanics") " (median of ${typical.jobCount} jobs)" else " (AI estimate)") +
                            (if (high) " · higher than usual, worth asking why" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (high) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text("${formatUsd(item.lineTotal)}", style = MaterialTheme.typography.bodyMedium)
            if (onDelete != null) {
                IconButton(onClick = { onDelete(item.id) }) { Icon(Icons.Default.Delete, contentDescription = "Remove line") }
            }
        }
    }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    val tax = items.taxAmount(taxRate)
    if (tax != 0.0) {
        TotalRow("Subtotal", items.subtotal(), bold = false)
        TotalRow("Sales tax ($taxRate% on parts)", tax, bold = false)
    }
    TotalRow("Total", items.jobTotal(taxRate) ?: 0.0, bold = true)
}

@Composable
internal fun TotalRow(label: String, amount: Double, bold: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodyMedium)
        Text(
            "${formatUsd(amount)}",
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ApprovalStatus(job: MechanicJob, issues: List<MechanicJobIssue>) {
    val approvedAt = job.estimateApprovedAt ?: return
    val authorized = job.authorizedTotal(issues)
    Spacer(Modifier.height(4.dp))
    Text(
        "Approved ${formatUsd(authorized)} on ${formatDate(approvedAt)}" +
            (job.estimateApprovalMethod?.let { " · ${approvalMethodLabels[it] ?: it}" } ?: "") +
            (job.estimateSignedName?.let { " · signed by $it" } ?: ""),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (needsApproval(job, issues)) {
        Text(
            "Total is now over the approved amount. Get approval before doing the extra work.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

// ponytail: 1-cent tolerance for float sums; switch money to Long cents if rounding ever bites
private fun needsApproval(job: MechanicJob, issues: List<MechanicJobIssue>): Boolean =
    job.estimateApprovedAt == null || (job.totalCost ?: 0.0) > job.authorizedTotal(issues) + 0.01

internal fun formatQty(q: Double): String = if (q % 1.0 == 0.0) q.toLong().toString() else q.toString()
