package com.spentflow.tracker.ui.screens.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spentflow.tracker.ui.components.CurrencyDropdown
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.CityAutocomplete

@Composable
fun CreateTripDialog(
    homeCurrency: String,
    onDismiss: () -> Unit,
    onCreateTrip: (destination: String, purpose: String, startDate: Long, endDate: Long, currency: String, customExchangeRate: Double?) -> Unit
) {
    var destination by remember { mutableStateOf("") }
    var showSuggestions by remember { mutableStateOf(false) }
    val citySuggestions = remember(destination) { CityAutocomplete.searchLocalCities(destination) }

    var purpose by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(homeCurrency) }
    var durationDaysText by remember { mutableStateOf("3") }
    var customRateText by remember { mutableStateOf("") }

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
                        label = { Text("Destination (City/Country)") },
                        placeholder = { Text("e.g. Paris, Tokyo, London") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    DropdownMenu(
                        expanded = showSuggestions && citySuggestions.isNotEmpty(),
                        onDismissRequest = { showSuggestions = false },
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
                                        Text(text = suggestion.currencyCode, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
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
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = durationDaysText,
                    onValueChange = { durationDaysText = it },
                    label = { Text("Trip Duration (Days)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = customRateText,
                    onValueChange = { customRateText = it },
                    label = { Text("Custom Rate to $homeCurrency (Optional)") },
                    placeholder = { Text("e.g. 1.08 (Leave blank for live rate)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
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
                    if (destination.isNotBlank()) {
                        val days = durationDaysText.toIntOrNull() ?: 3
                        val start = System.currentTimeMillis()
                        val end = start + (86400000L * days)
                        val customRate = customRateText.toDoubleOrNull()
                        onCreateTrip(destination.trim(), purpose.trim(), start, end, currency, customRate)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                enabled = destination.isNotBlank()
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
