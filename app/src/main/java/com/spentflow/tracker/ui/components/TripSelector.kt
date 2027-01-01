package com.spentflow.tracker.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.spentflow.tracker.data.model.Trip

/**
 * Material 3 exposed dropdown menu allowing the user to assign an expense to a business [Trip]
 * or leave it unassigned as a general expense (`null`).
 *
 * @param trips Available [Trip] options listed in the dropdown menu.
 * @param selectedTripId ID of the currently assigned trip, or `null` for a general expense.
 * @param onTripSelected Callback invoked with the selected trip ID, or `null` when `"None (General Expense)"` is chosen.
 * @param modifier [Modifier] applied to the root [ExposedDropdownMenuBox].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripSelector(
    trips: List<Trip>,
    selectedTripId: Long?,
    onTripSelected: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val selectedTrip = trips.find { it.id == selectedTripId }
    val displayText = selectedTrip?.destination ?: "None (General Expense)"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = displayText,
            onValueChange = {},
            readOnly = true,
            label = { Text("Assign to Business Trip") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("None (General Expense)") },
                onClick = {
                    onTripSelected(null)
                    expanded = false
                }
            )

            trips.forEach { trip ->
                DropdownMenuItem(
                    text = { Text("${trip.destination} (${trip.purpose})") },
                    onClick = {
                        onTripSelected(trip.id)
                        expanded = false
                    }
                )
            }
        }
    }
}
