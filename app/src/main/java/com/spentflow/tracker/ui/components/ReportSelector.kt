package com.spentflow.tracker.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spentflow.tracker.data.model.Report

/**
 * Material 3 exposed dropdown menu allowing the user to assign an expense to an existing [Report]
 * or leave it unassigned (`null`).
 *
 * @param reports Available [Report] options listed in the dropdown menu.
 * @param selectedReportId ID of the currently assigned report, or `null` if unassigned.
 * @param onReportSelected Callback invoked with the chosen report ID, or `null` when `"No Report (Unassigned)"` is picked.
 * @param modifier [Modifier] applied to the root [ExposedDropdownMenuBox].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSelector(
    reports: List<Report>,
    selectedReportId: Long?,
    onReportSelected: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedReport = reports.find { it.id == selectedReportId }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedReport?.title ?: "No Report (Unassigned)",
            onValueChange = {},
            readOnly = true,
            label = { Text("Assign to Expense Report") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp)
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("No Report (Unassigned)") },
                onClick = {
                    onReportSelected(null)
                    expanded = false
                }
            )

            reports.forEach { report ->
                DropdownMenuItem(
                    text = { Text(report.title, fontWeight = FontWeight.Bold) },
                    onClick = {
                        onReportSelected(report.id)
                        expanded = false
                    }
                )
            }
        }
    }
}
