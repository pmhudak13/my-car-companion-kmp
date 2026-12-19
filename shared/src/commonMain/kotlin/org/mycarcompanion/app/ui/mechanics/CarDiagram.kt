package org.mycarcompanion.app.ui.mechanics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.mycarcompanion.app.data.models.carPanelLabels

// Top-down car, front at the top. Each column's weights add up to the same total (6.6) so rows line up.
private val leftWheels = listOf(null to 1.0f, "left_front_wheel" to 1.1f, null to 2.6f, "left_rear_wheel" to 1.1f, null to 0.8f)
private val leftSide = listOf("left_front_fender" to 2.0f, "left_front_door" to 1.5f, "left_rear_door" to 1.5f, "left_rear_quarter" to 1.6f)
private val center = listOf(
    "front_bumper" to 0.8f, "hood" to 1.2f, "windshield" to 0.7f, "roof" to 1.6f,
    "rear_window" to 0.7f, "trunk" to 0.8f, "rear_bumper" to 0.8f,
)
private val rightSide = leftSide.map { (k, w) -> k.replace("left_", "right_") to w }
private val rightWheels = leftWheels.map { (k, w) -> k?.replace("left_", "right_") to w }

private val shortLabels = mapOf(
    "front_bumper" to "Front bumper", "hood" to "Hood", "windshield" to "Windshield", "roof" to "Roof",
    "rear_window" to "Rear glass", "trunk" to "Trunk", "rear_bumper" to "Rear bumper",
    "left_front_fender" to "Fender", "left_front_door" to "Front door", "left_rear_door" to "Rear door", "left_rear_quarter" to "Quarter",
    "right_front_fender" to "Fender", "right_front_door" to "Front door", "right_rear_door" to "Rear door", "right_rear_quarter" to "Quarter",
)

/**
 * Tappable top-down car. [counts] = marks per panel key; marked panels are filled in the error color.
 * Interior and other/underbody sit under the drawing as buttons.
 */
@Composable
fun CarDiagram(counts: Map<String, Int>, onPanel: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Driver side ◀   FRONT   ▶ Passenger side", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().height(440.dp).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            PanelColumn(leftWheels, 0.55f, counts, onPanel)
            PanelColumn(leftSide, 1f, counts, onPanel)
            PanelColumn(center, 1.5f, counts, onPanel)
            PanelColumn(rightSide, 1f, counts, onPanel)
            PanelColumn(rightWheels, 0.55f, counts, onPanel)
        }
        Text("REAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("interior", "other").forEach { key ->
                val n = counts[key] ?: 0
                OutlinedButton(onClick = { onPanel(key) }, modifier = Modifier.weight(1f)) {
                    Text(carPanelLabels[key]!! + if (n > 0) " ($n)" else "")
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.PanelColumn(
    cells: List<Pair<String?, Float>>,
    width: Float,
    counts: Map<String, Int>,
    onPanel: (String) -> Unit,
) {
    Column(Modifier.weight(width).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        cells.forEach { (key, w) ->
            if (key == null) Spacer(Modifier.weight(w)) else PanelCell(key, w, counts[key] ?: 0, onPanel)
        }
    }
}

@Composable
private fun ColumnScope.PanelCell(key: String, weight: Float, count: Int, onPanel: (String) -> Unit) {
    val marked = count > 0
    val isWheel = key.endsWith("_wheel")
    val isGlass = key in setOf("windshield", "rear_window")
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = { onPanel(key) },
        shape = RoundedCornerShape(if (isWheel) 10.dp else 6.dp),
        color = when {
            marked -> colors.error
            isWheel -> colors.onSurfaceVariant.copy(alpha = 0.35f)
            isGlass -> colors.primaryContainer.copy(alpha = 0.5f)
            else -> colors.surfaceVariant
        },
        border = BorderStroke(1.dp, if (marked) colors.error else colors.outline),
        modifier = Modifier.weight(weight).fillMaxWidth().semantics {
            contentDescription = carPanelLabels[key]!! + if (marked) ", $count marked" else ", no damage marked"
        },
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(2.dp)) {
            val text = when {
                marked && isWheel -> "$count"
                isWheel -> ""
                marked -> "${shortLabels[key]} · $count"
                else -> shortLabels[key] ?: ""
            }
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (marked) FontWeight.Bold else FontWeight.Normal,
                color = if (marked) colors.onError else colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
