package org.mycarcompanion.app.ui.mechanics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.mycarcompanion.app.data.models.carMakes
import org.mycarcompanion.app.data.models.carModelsByMake

/** Make and model with autocomplete from CarData; free text still allowed for anything not listed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MakeModelFields(
    make: String,
    model: String,
    onMakeChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    required: Boolean,
) {
    var makeExpanded by remember { mutableStateOf(false) }
    var modelExpanded by remember { mutableStateOf(false) }
    val filteredMakes = remember(make) {
        val query = make.trim().lowercase()
        if (query.isEmpty()) carMakes else carMakes.filter { it.lowercase().contains(query) }
    }
    val availableModels = remember(make) { carModelsByMake[make] ?: emptyList() }
    val filteredModels = remember(model, availableModels) {
        val query = model.trim().lowercase()
        if (query.isEmpty()) availableModels else availableModels.filter { it.lowercase().contains(query) }
    }
    val suffix = if (required) " *" else ""

    Column {
        ExposedDropdownMenuBox(
            expanded = makeExpanded && filteredMakes.isNotEmpty(),
            onExpandedChange = { makeExpanded = it },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = make,
                onValueChange = {
                    onMakeChange(it)
                    makeExpanded = true
                },
                label = { Text("Make$suffix") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = makeExpanded) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().menuAnchor(),
            )
            ExposedDropdownMenu(
                expanded = makeExpanded && filteredMakes.isNotEmpty(),
                onDismissRequest = { makeExpanded = false },
            ) {
                filteredMakes.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onMakeChange(option)
                            makeExpanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        ExposedDropdownMenuBox(
            expanded = modelExpanded && filteredModels.isNotEmpty(),
            onExpandedChange = { modelExpanded = it },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = model,
                onValueChange = {
                    onModelChange(it)
                    modelExpanded = true
                },
                label = { Text("Model$suffix") },
                trailingIcon = {
                    if (availableModels.isNotEmpty()) {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelExpanded)
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().menuAnchor(),
            )
            ExposedDropdownMenu(
                expanded = modelExpanded && filteredModels.isNotEmpty(),
                onDismissRequest = { modelExpanded = false },
            ) {
                filteredModels.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onModelChange(option)
                            modelExpanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }
    }
}
