package com.spentflow.tracker.ui.screens.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.spentflow.tracker.ui.components.CurrencyDropdown
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.CityAutocomplete

/**
 * Modal dialog for creating a new business trip with local city autocomplete, automatic currency
 * detection, duration validation, and an optional fixed exchange rate override.
 *
 * Validates that destination is non-blank, duration is between 1 and 365 days, and any custom
 * exchange rate is a finite positive number less than 1,000,000. On confirmation, computes the
 * trip start timestamp as `System.currentTimeMillis()` and end timestamp from the entered duration.
 *
 * @param homeCurrency User's ISO 4217 home currency code, used as the default trip currency and
 *   target currency label for optional custom exchange rates.
 * @param onDismiss Invoked when the dialog is cancelled or dismissed.
 * @param onCreateTrip Invoked with trimmed destination, trimmed purpose, start/end epoch
 *   milliseconds, selected currency code, and optional custom exchange rate when confirmed.
 */
@Composable
fun CreateTripDialog(
    homeCurrency: String,
    onDismiss: () -> Unit,
    onCreateTrip: (destination: String, purpose: String, startDate: Long, endDate: Long, currency: String, customExchangeRate: Double?) -> Unit
) {
    var destination by rememberSaveable { mutableStateOf("") }
    var showSuggestions by remember { mutableStateOf(false) }
    val citySuggestions = remember(destination) { CityAutocomplete.searchLocalCities(destination) }

    var purpose by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf(homeCurrency) }
    var durationDaysText by rememberSaveable { mutableStateOf("3") }
    var customRateText by rememberSaveable { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    val parsedDays = durationDaysText.trim().toIntOrNull()
    val isDaysValid = parsedDays != null && parsedDays in 1..365
    val daysError = durationDaysText.isNotBlank() && !isDaysValid

    val trimmedRate = customRateText.trim()
    val parsedRate = if (trimmedRate.isEmpty()) null else trimmedRate.toDoubleOrNull()
    val isRateValid = trimmedRate.isEmpty() || (parsedRate != null && parsedRate.isFinite() && parsedRate > 0.0 && parsedRate < 1_000_000.0)
    val rateError = trimmedRate.isNotEmpty() && !isRateValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Create Business Trip",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = destination,
                        onValueChange = {
                            destination = it
                            showSuggestions = true
                        },
                        label = { Text("Destination (City/Country) *") },
                        placeholder = { Text("e.g. Paris, Tokyo, London") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    // focusable = false prevents stealing keyboard focus while typing
                    DropdownMenu(
                        expanded = showSuggestions && citySuggestions.isNotEmpty(),
                        onDismissRequest = { showSuggestions = false },
                        properties = PopupProperties(focusable = false),
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        citySuggestions.forEach { suggestion ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = suggestion.displayName, fontWeight = FontWeight.Bold)
                                        Text(text = suggestion.currencyCode, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                },
                                onClick = {
                                    destination = suggestion.displayName
                                    currency = suggestion.currencyCode
                                    showSuggestions = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = purpose,
                    onValueChange = { purpose = it },
                    label = { Text("Trip Purpose / Description") },
                    placeholder = { Text("e.g. Client meetings & summit") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = durationDaysText,
                    onValueChange = { durationDaysText = it },
                    label = { Text("Trip Duration (Days)") },
                    isError = daysError,
                    supportingText = if (daysError) {
                        { Text("Enter between 1 and 365 days") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = customRateText,
                    onValueChange = { customRateText = it },
                    label = { Text("Custom Rate to $homeCurrency (Optional)") },
                    placeholder = { Text("e.g. 1.08 (Leave blank for live rate)") },
                    isError = rateError,
                    supportingText = if (rateError) {
                        { Text("Enter a valid positive rate") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Trip Currency (Auto-Detected):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                CurrencyDropdown(
                    selectedCurrencyCode = currency,
                    onCurrencySelected = { currency = it.code }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!isSubmitting && destination.isNotBlank() && isDaysValid && isRateValid) {
                        isSubmitting = true
                        val days = parsedDays
                        val start = System.currentTimeMillis()
                        val end = start + (86_400_000L * days)
                        onCreateTrip(destination.trim(), purpose.trim(), start, end, currency, parsedRate)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                enabled = !isSubmitting && destination.isNotBlank() && isDaysValid && isRateValid
            ) {
                Text("Create Trip", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
