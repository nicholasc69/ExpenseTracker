package com.spentflow.tracker.ui.screens.trips

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spentflow.tracker.ui.theme.EmeraldPrimary

/**
 * Modal dialog for setting, updating, or clearing a trip's custom currency conversion rate.
 *
 * Accepts either a blank input (which saves `null` to revert to live market rates) or a finite
 * positive rate strictly less than 1,000,000. When [currentRate] is non-`null`, also presents a
 * quick-reset button to clear the custom rate directly.
 *
 * @param currentRate Existing custom exchange rate for the trip, or `null` when using live rates.
 * @param tripCurrency ISO 4217 currency code of the trip's expenses.
 * @param homeCurrency ISO 4217 home currency code that trip expenses convert into.
 * @param onDismiss Invoked when the user cancels or dismisses the dialog.
 * @param onSaveRate Invoked with the validated positive rate, or `null` to use live market rates.
 */
@Composable
fun EditTripExchangeRateDialog(
    currentRate: Double?,
    tripCurrency: String,
    homeCurrency: String,
    onDismiss: () -> Unit,
    onSaveRate: (Double?) -> Unit
) {
    var rateText by rememberSaveable { mutableStateOf(currentRate?.toString() ?: "") }
    val trimmed = rateText.trim()
    val parsed = if (trimmed.isEmpty()) null else trimmed.toDoubleOrNull()
    val isValid = trimmed.isEmpty() || (parsed != null && parsed.isFinite() && parsed > 0.0 && parsed < 1_000_000.0)
    val isError = trimmed.isNotEmpty() && !isValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Set Custom Exchange Rate",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Specify custom conversion rate for receipts in $tripCurrency to $homeCurrency (e.g. 1 $tripCurrency = X $homeCurrency):",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("Rate (1 $tripCurrency = X $homeCurrency)") },
                    placeholder = { Text("e.g. 1.08") },
                    isError = isError,
                    supportingText = if (isError) {
                        { Text("Enter a valid positive number or leave blank for live rate") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                if (currentRate != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { onSaveRate(null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Reset to Live Market Rate")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid) {
                        onSaveRate(parsed)
                    }
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("Save Rate", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
