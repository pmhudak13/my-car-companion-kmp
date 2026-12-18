package org.mycarcompanion.app.ui.mechanics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.mycarcompanion.app.data.models.ChecklistEntry
import org.mycarcompanion.app.data.models.InspectionPackage
import org.mycarcompanion.app.data.models.InspectionPackageWrite
import org.mycarcompanion.app.data.models.InspectionTemplates
import org.mycarcompanion.app.data.repository.InspectionRepository
import org.mycarcompanion.app.data.repository.ProfileRepository
import org.mycarcompanion.app.platform.scaffoldContentWindowInsets
import org.mycarcompanion.app.platform.topBarWindowInsets
import org.mycarcompanion.app.ui.subscription.SubscribeScreen

/** Mechanic Pro: the inspection packages a shop sells, each with its own name, price and checklist. */
@OptIn(ExperimentalMaterial3Api::class)
class InspectionPackagesScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val repo: InspectionRepository = koinInject()
        val profileRepo: ProfileRepository = koinInject()
        val scope = rememberCoroutineScope()
        var isPro by remember { mutableStateOf<Boolean?>(null) }
        var packages by remember { mutableStateOf<List<InspectionPackage>>(emptyList()) }
        // null = list view; a package with empty id = new
        var editing by remember { mutableStateOf<InspectionPackage?>(null) }
        var error by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }

        fun reload() {
            scope.launch { packages = repo.getPackages().getOrNull().orEmpty() }
        }

        fun act(action: suspend () -> Result<*>) {
            scope.launch {
                busy = true
                action().onSuccess { error = null; editing = null; reload() }
                    .onFailure { error = it.message ?: "Something went wrong" }
                busy = false
            }
        }

        LaunchedEffect(Unit) {
            isPro = profileRepo.getMyProfile().getOrNull()?.isMechanicPro == true
            reload()
        }

        Scaffold(
            contentWindowInsets = scaffoldContentWindowInsets(),
            topBar = {
                TopAppBar(
                    windowInsets = topBarWindowInsets(),
                    title = { Text(if (editing == null) "Inspection packages" else "Edit package") },
                    navigationIcon = {
                        IconButton(onClick = { if (editing != null) editing = null else navigator.pop() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                )
            },
        ) { padding ->
            val pkg = editing
            when {
                isPro == null -> Row(Modifier.fillMaxSize().padding(padding), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(Modifier.padding(32.dp))
                }
                isPro == false -> Column(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Sell inspections", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Set your own inspection packages and prices, mark each item green, yellow or red with notes and photos, " +
                            "and send the customer a report that turns yellow and red items into your next jobs. Part of Mechanic Pro.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = { navigator.push(SubscribeScreen()) }) { Text("See Mechanic Pro") }
                }
                pkg != null -> PackageEditor(
                    initial = pkg,
                    busy = busy,
                    error = error,
                    contentPadding = padding,
                    onSave = { write -> act { repo.savePackage(pkg.id.ifEmpty { null }, write) } },
                    onDelete = { act { repo.deletePackage(pkg.id) } },
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Text(
                            "Run a package on any job from the job's Work step. Its price goes on the invoice, and the customer gets the report with it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    itemsIndexed(packages, key = { _, p -> p.id }) { _, p ->
                        Card(modifier = Modifier.fillMaxWidth().clickable { error = null; editing = p }) {
                            Column(Modifier.padding(16.dp)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${formatPrice(p.price)} · ${p.checklist.size} items", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                error = null
                                editing = InspectionPackage(name = "", price = 0.0, checklist = InspectionTemplates.multiPoint)
                            }) { Text("Add package") }
                            if (packages.isEmpty()) {
                                OutlinedButton(onClick = {
                                    act {
                                        runCatching {
                                            InspectionTemplates.all.forEach { (name, price, list) ->
                                                repo.savePackage(null, InspectionPackageWrite(name, price, list)).getOrThrow()
                                            }
                                        }
                                    }
                                }, enabled = !busy) { Text("Add the 3 standard ones") }
                            }
                        }
                    }
                    error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
                }
            }
        }
    }
}

private fun formatPrice(p: Double): String {
    val cents = kotlin.math.round(p * 100).toLong()
    return "$" + (cents / 100) + "." + (cents % 100).toString().padStart(2, '0')
}

@Composable
private fun PackageEditor(
    initial: InspectionPackage,
    busy: Boolean,
    error: String?,
    contentPadding: PaddingValues,
    onSave: (InspectionPackageWrite) -> Unit,
    onDelete: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var price by remember { mutableStateOf(if (initial.id.isEmpty()) "" else initial.price.toString().removeSuffix(".0")) }
    val items = remember { mutableStateListOf<ChecklistEntry>().apply { addAll(initial.checklist) } }
    var newSection by remember { mutableStateOf("") }
    var newLabel by remember { mutableStateOf("") }
    val priceValue = price.toDoubleOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding).imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            OutlinedTextField(name, { name = it.take(80) }, label = { Text("Package name, e.g. Multi-point") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(
                price,
                { v -> price = v.filter { it.isDigit() || it == '.' }.take(8) },
                label = { Text("Price ($)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Text("Checklist (${items.size} items)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("Start from a standard list, then rename, remove or add items.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InspectionTemplates.all.forEach { (label, _, list) ->
                    AssistChip(onClick = { items.clear(); items.addAll(list) }, label = { Text(label.substringBefore(" (")) })
                }
            }
        }
        itemsIndexed(items) { index, entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = entry.label,
                    onValueChange = { items[index] = entry.copy(label = it.take(200)) },
                    label = { Text(entry.section.ifBlank { "Item" }) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { items.removeAt(index) }) {
                    Icon(Icons.Default.Close, contentDescription = "Remove ${entry.label}")
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(newSection, { newSection = it.take(80) }, label = { Text("Section, e.g. Brakes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(newLabel, { newLabel = it.take(200) }, label = { Text("New item") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = {
                            val entry = ChecklistEntry(newSection.trim(), newLabel.trim())
                            // keep sections together: add after the last item of the same section
                            val at = items.indexOfLast { it.section.equals(entry.section, ignoreCase = true) }
                            if (at >= 0) items.add(at + 1, entry.copy(section = items[at].section)) else items.add(entry)
                            newLabel = ""
                        },
                        enabled = newLabel.isNotBlank(),
                    ) { Text("Add item") }
                }
            }
        }
        item {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onSave(InspectionPackageWrite(name.trim(), priceValue ?: 0.0, items.filter { it.label.isNotBlank() })) },
                    enabled = !busy && name.isNotBlank() && priceValue != null && items.any { it.label.isNotBlank() },
                ) { Text("Save") }
                if (initial.id.isNotEmpty()) TextButton(onClick = onDelete, enabled = !busy) { Text("Delete package") }
            }
        }
    }
}
